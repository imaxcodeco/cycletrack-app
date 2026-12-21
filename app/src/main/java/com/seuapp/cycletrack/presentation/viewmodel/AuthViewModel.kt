package com.seuapp.cycletrack.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.AuthState
import com.seuapp.cycletrack.domain.model.User
import com.seuapp.cycletrack.domain.usecase.DeleteAllUserDataUseCase
import com.seuapp.cycletrack.domain.usecase.impl.AccountDeletionRequiresReauthException
import com.seuapp.cycletrack.domain.usecase.impl.AccountDeletionException
import com.seuapp.cycletrack.domain.usecase.impl.LocalDataDeletionException
import com.seuapp.cycletrack.domain.usecase.ObserveAuthStateUseCase
import com.seuapp.cycletrack.domain.usecase.SignInUseCase
import com.seuapp.cycletrack.domain.usecase.SignInRequest
import com.seuapp.cycletrack.domain.usecase.SignOutUseCase
import com.seuapp.cycletrack.domain.usecase.SignUpUseCase
import com.seuapp.cycletrack.domain.usecase.SignUpRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val signUpUseCase: SignUpUseCase,
    private val signInUseCase: SignInUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val deleteAllUserDataUseCase: DeleteAllUserDataUseCase,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
    val authState: StateFlow<AuthState> = _authState

    private val _signUpError = MutableStateFlow<String?>(null)
    val signUpError: StateFlow<String?> = _signUpError

    private val _signInError = MutableStateFlow<String?>(null)
    val signInError: StateFlow<String?> = _signInError

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _isCheckingSession = MutableStateFlow(true)
    val isCheckingSession: StateFlow<Boolean> = _isCheckingSession

    private val _deleteAllDataError = MutableStateFlow<String?>(null)
    val deleteAllDataError: StateFlow<String?> = _deleteAllDataError

    private val _isDeletingAllData = MutableStateFlow(false)
    val isDeletingAllData: StateFlow<Boolean> = _isDeletingAllData

    init {
        // Achado A05 da auditoria: antes, o estado de autenticação da UI só mudava em
        // resposta a ações locais (signIn/signUp/signOut), nunca acompanhando o Firebase em
        // si — uma sessão invalidada remotamente (ex. token revogado, logout em outro
        // dispositivo) deixava a UI "autenticada" mesmo sem sessão real. Observar o fluxo do
        // Firebase diretamente mantém a UI alinhada à fonte de verdade a qualquer momento,
        // não só logo após uma ação explícita.
        viewModelScope.launch {
            observeAuthStateUseCase().collect { state ->
                _authState.value = state
                _isCheckingSession.value = false
            }
        }
    }

    fun signUp(email: String, password: String, name: String) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _signUpError.value = null

                val request = SignUpRequest(email, password, name)
                val result = signUpUseCase(request)

                result.onSuccess { user ->
                    _authState.value = AuthState.Authenticated(user)
                    Timber.d("Sign-up realizado com sucesso")
                }.onFailure { e ->
                    val errorMessage = e.message ?: context.getString(R.string.auth_error_create_account)
                    _signUpError.value = errorMessage
                    _authState.value = AuthState.Error(errorMessage)
                    Timber.e(e, "Erro no sign-up")
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _signInError.value = null

                val request = SignInRequest(email, password)
                val result = signInUseCase(request)

                result.onSuccess { user ->
                    _authState.value = AuthState.Authenticated(user)
                    Timber.d("Sign-in realizado com sucesso")
                }.onFailure { e ->
                    val errorMessage = e.message ?: context.getString(R.string.auth_error_sign_in)
                    _signInError.value = errorMessage
                    _authState.value = AuthState.Error(errorMessage)
                    Timber.e(e, "Erro no sign-in")
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Retorna true somente se o sign-out local do Firebase foi confirmado. A tela de
     * Perfil só deve navegar para fora da área autenticada quando o retorno for true (achado
     * A05 da auditoria: antes, a navegação acontecia incondicionalmente após chamar esta
     * função, mesmo que o sign-out tivesse falhado).
     */
    suspend fun signOut(): Boolean {
        return try {
            _isLoading.value = true
            val result = signOutUseCase()

            result.onSuccess {
                _signUpError.value = null
                _signInError.value = null
                Timber.d("Sign-out realizado com sucesso")
            }.onFailure { e ->
                Timber.e(e, "Erro no sign-out")
            }
            result.isSuccess
        } finally {
            _isLoading.value = false
        }
    }

    fun clearErrors() {
        _signUpError.value = null
        _signInError.value = null
    }

    /**
     * Exclusão definitiva e irreversível: todos os dados clínicos (ciclos, sintomas, perfil
     * clínico, medicações, métodos/eventos contraceptivos, parceiro, perfil) são removidos do
     * Realm local, e a conta de autenticação é excluída. Só deve ser chamada após
     * confirmação explícita da usuária na UI — ver [DeleteAllUserDataUseCase].
     */
    fun deleteAllMyData(onLeaveProfile: () -> Unit) {
        if (_isDeletingAllData.value) return
        _isDeletingAllData.value = true
        _deleteAllDataError.value = null

        viewModelScope.launch {
            try {
                val result = deleteAllUserDataUseCase()

                result.onSuccess {
                    _authState.value = AuthState.Unauthenticated
                    Timber.d("Exclusão de todos os dados concluída")
                    onLeaveProfile()
                }.onFailure { e ->
                    if (e is AccountDeletionRequiresReauthException) {
                        // Os dados clínicos já foram excluídos — só a conta de autenticação
                        // não pôde ser removida (o Firebase exige login recente para isso,
                        // FirebaseAuthRecentLoginRequiredException). Fazemos sign-out real
                        // (não só o estado local) para forçar um novo login: na próxima
                        // tentativa, a sessão estará "recente" e a exclusão da conta deve
                        // funcionar. Reportamos como falha (não dados perdidos sem aviso,
                        // mas a conta ainda existe e precisa ser excluída de novo depois).
                        val message = context.getString(R.string.profile_delete_data_reauth_required)
                        if (signOutUseCase().isSuccess) {
                            _signInError.value = message
                            _authState.value = AuthState.Unauthenticated
                            onLeaveProfile()
                        } else {
                            _deleteAllDataError.value = message
                        }
                    } else {
                        val messageRes = when (e) {
                            is LocalDataDeletionException -> R.string.profile_delete_local_data_error
                            is AccountDeletionException -> R.string.profile_delete_account_error
                            else -> R.string.profile_delete_data_error
                        }
                        _deleteAllDataError.value = context.getString(messageRes)
                    }
                }
            } finally {
                _isDeletingAllData.value = false
            }
        }
    }
}
