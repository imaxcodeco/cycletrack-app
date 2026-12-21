package com.seuapp.cycletrack.presentation.viewmodel

import android.content.Context
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.AuthState
import com.seuapp.cycletrack.domain.model.User
import com.seuapp.cycletrack.domain.usecase.DeleteAllUserDataUseCase
import com.seuapp.cycletrack.domain.usecase.ObserveAuthStateUseCase
import com.seuapp.cycletrack.domain.usecase.SignInUseCase
import com.seuapp.cycletrack.domain.usecase.SignOutUseCase
import com.seuapp.cycletrack.domain.usecase.SignUpUseCase
import com.seuapp.cycletrack.domain.usecase.impl.AccountDeletionException
import com.seuapp.cycletrack.domain.usecase.impl.AccountDeletionRequiresReauthException
import com.seuapp.cycletrack.domain.usecase.impl.LocalDataDeletionException
import androidx.lifecycle.viewModelScope
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val signOut = mockk<SignOutUseCase>()
    private val deleteData = mockk<DeleteAllUserDataUseCase>()
    private val authenticated = AuthState.Authenticated(User("user", "user@example.com"))
    private val authStates = MutableStateFlow<AuthState>(authenticated)
    private val context = mockk<Context>()
    private lateinit var viewModel: AuthViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        val observe = mockk<ObserveAuthStateUseCase>()
        every { observe() } returns authStates
        every { context.getString(R.string.profile_delete_data_reauth_required) } returns "Login recente necessario"
        every { context.getString(R.string.profile_delete_account_error) } returns "Erro na conta"
        every { context.getString(R.string.profile_delete_local_data_error) } returns "Erro local"
        viewModel = AuthViewModel(mockk<SignUpUseCase>(), mockk<SignInUseCase>(), signOut, observe, deleteData, context)
    }

    @After
    fun cleanup() {
        viewModel.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun `signOut retorna verdadeiro somente quando a saida e confirmada`() = runTest(dispatcher) {
        coEvery { signOut() } returns Result.failure(IllegalStateException("falha"))
        assertFalse(viewModel.signOut())
        assertFalse(viewModel.isLoading.value)
        coEvery { signOut() } returns Result.success(Unit)
        assertTrue(viewModel.signOut())
        assertFalse(viewModel.isLoading.value)
    }

    @Test
    fun `estado de autenticacao acompanha as emissoes do observador`() = runTest(dispatcher) {
        runCurrent()
        assertEquals(authenticated, viewModel.authState.value)
        assertFalse(viewModel.isCheckingSession.value)

        authStates.value = AuthState.Unauthenticated
        runCurrent()
        assertEquals(AuthState.Unauthenticated, viewModel.authState.value)
        authStates.value = authenticated
        runCurrent()
        assertEquals(authenticated, viewModel.authState.value)
    }

    @Test
    fun `duas saidas concorrentes retornam o resultado de cada chamada`() = runTest(dispatcher) {
        val firstResult = CompletableDeferred<Result<Unit>>()
        coEvery { signOut() } coAnswers { firstResult.await() }
        val first = async { viewModel.signOut() }
        runCurrent()
        assertTrue(viewModel.isLoading.value)

        coEvery { signOut() } returns Result.success(Unit)
        val second = async { viewModel.signOut() }
        runCurrent()
        assertTrue(second.await())
        assertFalse(first.isCompleted)
        firstResult.complete(Result.failure(IllegalStateException("falha")))
        assertFalse(first.await())
        coVerify(exactly = 2) { signOut() }
    }

    @Test
    fun `exclusao que exige reautenticacao navega somente apos confirmar saida`() = runTest(dispatcher) {
        coEvery { deleteData() } returns Result.failure(AccountDeletionRequiresReauthException(Exception()))
        val signOutResult = CompletableDeferred<Result<Unit>>()
        coEvery { signOut() } coAnswers { signOutResult.await() }
        var departures = 0
        viewModel.deleteAllMyData { departures++ }
        runCurrent()
        assertEquals(0, departures)
        assertEquals(authenticated, viewModel.authState.value)
        assertTrue(viewModel.isDeletingAllData.value)

        signOutResult.complete(Result.success(Unit))
        advanceUntilIdle()
        assertEquals(1, departures)
        assertEquals(AuthState.Unauthenticated, viewModel.authState.value)
        assertEquals("Login recente necessario", viewModel.signInError.value)
        assertFalse(viewModel.isDeletingAllData.value)
    }

    @Test
    fun `reautenticacao com falha de saida preserva sessao e exibe erro`() = runTest(dispatcher) {
        coEvery { deleteData() } returns Result.failure(AccountDeletionRequiresReauthException(Exception()))
        coEvery { signOut() } returns Result.failure(IllegalStateException())
        var departures = 0
        viewModel.deleteAllMyData { departures++ }
        advanceUntilIdle()
        assertEquals(0, departures)
        assertEquals(authenticated, viewModel.authState.value)
        assertEquals("Login recente necessario", viewModel.deleteAllDataError.value)
        assertFalse(viewModel.isDeletingAllData.value)
    }

    @Test
    fun `falha local ou de conexao na exclusao nao encerra sessao`() = runTest(dispatcher) {
        var departures = 0
        for ((failure, message) in listOf(
            LocalDataDeletionException(Exception()) to "Erro local",
            AccountDeletionException(Exception("sem rede")) to "Erro na conta",
        )) {
            coEvery { deleteData() } returns Result.failure(failure)
            viewModel.deleteAllMyData { departures++ }
            advanceUntilIdle()
            assertEquals(message, viewModel.deleteAllDataError.value)
            assertEquals(authenticated, viewModel.authState.value)
        }
        assertEquals(0, departures)
        coVerify(exactly = 0) { signOut() }
    }

    @Test
    fun `exclusao integral navega uma vez mesmo com duas solicitacoes`() = runTest(dispatcher) {
        val result = CompletableDeferred<Result<Unit>>()
        coEvery { deleteData() } coAnswers { result.await() }
        var departures = 0
        viewModel.deleteAllMyData { departures++ }
        runCurrent()
        viewModel.deleteAllMyData { departures++ }
        assertEquals(0, departures)
        result.complete(Result.success(Unit))
        advanceUntilIdle()
        assertEquals(1, departures)
        assertEquals(AuthState.Unauthenticated, viewModel.authState.value)
        coVerify(exactly = 1) { deleteData() }
    }
}
