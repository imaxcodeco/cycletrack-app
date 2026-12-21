package com.seuapp.cycletrack.domain.usecase.impl

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.seuapp.cycletrack.data.remote.firebase.FirebaseAuthRepository
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.repository.AuthRepository
import com.seuapp.cycletrack.domain.repository.ClinicalRepository
import com.seuapp.cycletrack.domain.repository.ContraceptiveRepository
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.PartnerRepository
import com.seuapp.cycletrack.domain.repository.PregnancyRepository
import com.seuapp.cycletrack.domain.repository.SymptomRepository
import com.seuapp.cycletrack.domain.repository.UserProfileRepository
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Valida DeleteAllUserDataUseCaseImpl: exclusão definitiva (não soft-delete) deve chamar
 * hardDeleteAllForUser em todos os repositórios de dados clínicos + deleteAccount, e deve
 * continuar tentando os demais repositórios mesmo que um falhe (best-effort).
 */
class DeleteAllUserDataUseCaseImplTest {

    private val cycleRepository = mockk<CycleRepository>(relaxed = true)
    private val symptomRepository = mockk<SymptomRepository>(relaxed = true)
    private val clinicalRepository = mockk<ClinicalRepository>(relaxed = true)
    private val contraceptiveRepository = mockk<ContraceptiveRepository>(relaxed = true)
    private val pregnancyRepository = mockk<PregnancyRepository>(relaxed = true)
    private val partnerRepository = mockk<PartnerRepository>(relaxed = true)
    private val userProfileRepository = mockk<UserProfileRepository>(relaxed = true)
    private val authRepository = mockk<AuthRepository>()
    private val userSession = mockk<UserSession>()

    private lateinit var useCase: DeleteAllUserDataUseCaseImpl

    private val userId = "user_123"

    @Before
    fun setup() {
        every { userSession.authenticatedUserId() } returns userId
        every { userSession.blockWrites(any()) } returns Unit
        coEvery { authRepository.deleteAccount(userId) } returns Result.success(Unit)

        useCase = DeleteAllUserDataUseCaseImpl(
            cycleRepository,
            symptomRepository,
            clinicalRepository,
            contraceptiveRepository,
            pregnancyRepository,
            partnerRepository,
            userProfileRepository,
            authRepository,
            userSession,
        )
    }

    @Test
    fun `exclui dados de todos os repositorios e a conta`() = runTest {
        val result = useCase()

        assertTrue(result.isSuccess)
        // Achado A01 da auditoria: bloqueia escritas com este userId antes de qualquer
        // exclusão, para que uma coroutine de gravação concorrente não ressuscite dados.
        coVerify { userSession.blockWrites(userId) }
        coVerify { cycleRepository.hardDeleteAllForUser(userId) }
        coVerify { symptomRepository.hardDeleteAllForUser(userId) }
        coVerify { clinicalRepository.hardDeleteAllForUser(userId) }
        coVerify { contraceptiveRepository.hardDeleteAllForUser(userId) }
        coVerify { pregnancyRepository.hardDeleteAllForUser(userId) }
        coVerify { partnerRepository.hardDeleteAllForUser(userId) }
        coVerify { userProfileRepository.hardDeleteProfile(userId) }
        coVerify { authRepository.deleteAccount(userId) }
    }

    @Test
    fun `falha ao excluir a conta de autenticacao ainda assim ja excluiu os dados clinicos`() = runTest {
        coEvery { authRepository.deleteAccount(userId) } returns Result.failure(Exception("sem sessão"))

        val result = useCase()

        assertTrue(result.exceptionOrNull()?.javaClass == AccountDeletionException::class.java)
        // Os dados clínicos (mais sensíveis que a conta de auth) já foram removidos antes
        // da tentativa de excluir a conta, mesmo que esta falhe.
        coVerify { cycleRepository.hardDeleteAllForUser(userId) }
        coVerify { symptomRepository.hardDeleteAllForUser(userId) }
        coVerify { clinicalRepository.hardDeleteAllForUser(userId) }
        coVerify { contraceptiveRepository.hardDeleteAllForUser(userId) }
    }

    @Test
    fun `quando so a conta falha o erro e sinalizado como exigindo reautenticacao`() = runTest {
        coEvery { authRepository.deleteAccount(userId) } returns Result.failure(
            mockk<FirebaseAuthRecentLoginRequiredException>(),
        )

        val result = useCase()

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is AccountDeletionRequiresReauthException)
    }

    @Test
    fun `quando um dado clinico falha o erro NAO e sinalizado como exigindo reautenticacao`() = runTest {
        coEvery { symptomRepository.hardDeleteAllForUser(userId) } throws RuntimeException("falha no Realm")

        val result = useCase()

        assertTrue(result.isFailure)
        // O erro relevante é o da exclusão de dados, não o de autenticação — não deve
        // mascarar uma falha real de exclusão de dados como um simples pedido de re-login.
        assertTrue(result.exceptionOrNull() is LocalDataDeletionException)
        coVerify(exactly = 0) { authRepository.deleteAccount(any()) }
    }

    @Test
    fun `falha num repositorio nao impede a tentativa nos demais`() = runTest {
        coEvery { symptomRepository.hardDeleteAllForUser(userId) } throws RuntimeException("falha no Realm")

        val result = useCase()

        assertTrue(result.isFailure)
        coVerify { cycleRepository.hardDeleteAllForUser(userId) }
        coVerify { symptomRepository.hardDeleteAllForUser(userId) }
        coVerify { clinicalRepository.hardDeleteAllForUser(userId) }
        coVerify { contraceptiveRepository.hardDeleteAllForUser(userId) }
        coVerify { pregnancyRepository.hardDeleteAllForUser(userId) }
        coVerify { partnerRepository.hardDeleteAllForUser(userId) }
        coVerify { userProfileRepository.hardDeleteProfile(userId) }
        coVerify(exactly = 0) { authRepository.deleteAccount(any()) }
    }

    @Test
    fun `troca de UID durante a exclusao preserva a nova conta`() = runTest {
        val original = mockk<FirebaseUser> { every { uid } returns userId }
        val other = mockk<FirebaseUser> { every { uid } returns "other_user" }
        val firebase = mockk<FirebaseAuth> { every { currentUser } returns original }
        every { userSession.authenticatedUserId() } answers { firebase.currentUser?.uid }
        coEvery { symptomRepository.hardDeleteAllForUser(userId) } coAnswers {
            every { firebase.currentUser } returns other
        }
        val useCaseWithFirebase = DeleteAllUserDataUseCaseImpl(
            cycleRepository, symptomRepository, clinicalRepository, contraceptiveRepository,
            pregnancyRepository, partnerRepository, userProfileRepository,
            FirebaseAuthRepository(firebase), userSession,
        )

        val result = useCaseWithFirebase()

        assertTrue(result.exceptionOrNull() is AccountDeletionException)
        assertTrue(result.exceptionOrNull()?.cause is IllegalStateException)
        coVerify(exactly = 1) {
            cycleRepository.hardDeleteAllForUser(userId)
            symptomRepository.hardDeleteAllForUser(userId)
            clinicalRepository.hardDeleteAllForUser(userId)
            contraceptiveRepository.hardDeleteAllForUser(userId)
            pregnancyRepository.hardDeleteAllForUser(userId)
            partnerRepository.hardDeleteAllForUser(userId)
            userProfileRepository.hardDeleteProfile(userId)
        }
        verify(exactly = 0) {
            original.delete()
            other.delete()
        }
    }

    @Test
    fun `mantem a conta disponivel para repetir a exclusao depois de uma falha parcial`() = runTest {
        coEvery { symptomRepository.hardDeleteAllForUser(userId) } throws IllegalStateException()

        assertTrue(useCase().isFailure)
        coVerify(exactly = 0) { authRepository.deleteAccount(any()) }

        coEvery { symptomRepository.hardDeleteAllForUser(userId) } returns Unit
        assertTrue(useCase().isSuccess)
        coVerify(exactly = 1) { authRepository.deleteAccount(userId) }
    }

    @Test
    fun `sem sessao nao remove registros nem contas`() = runTest {
        every { userSession.authenticatedUserId() } returns null

        assertTrue(useCase().isFailure)
        coVerify(exactly = 0) {
            cycleRepository.hardDeleteAllForUser(any())
            authRepository.deleteAccount(any())
        }
    }

}
