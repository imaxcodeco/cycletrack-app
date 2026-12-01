package com.seuapp.cycletrack.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.domain.model.AuthState
import com.seuapp.cycletrack.domain.model.User
import com.seuapp.cycletrack.domain.usecase.DeleteAllUserDataUseCase
import com.seuapp.cycletrack.domain.usecase.impl.AccountDeletionRequiresReauthException
import com.seuapp.cycletrack.domain.usecase.GetCurrentUserUseCase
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
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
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
        checkCurrentUser()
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

    suspend fun signOut() {
        try {
            _isLoading.value = true
            val result = signOutUseCase()

            result.onSuccess {
                _authState.value = AuthState.Unauthenticated
                _signUpError.value = null
                _signInError.value = null
                Timber.d("Sign-out realizado com sucesso")
            }.onFailure { e ->
                Timber.e(e, "Erro no sign-out")
            }
        } finally {
            _isLoading.value = false
        }
    }

    private fun checkCurrentUser() {
        viewModelScope.launch {
            try {
                val user = getCurrentUserUseCase()
                if (user != null) {
                    _authState.value = AuthState.Authenticated(user)
                    Timber.d("Usuário já autenticado")
                } else {
                    _authState.value = AuthState.Unauthenticated
                }
            } catch (e: Exception) {
                Timber.e(e, "Erro ao verificar usuário atual")
                _authState.value = AuthState.Unauthenticated
            } finally {
                _isCheckingSession.value = false
            }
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
    fun deleteAllMyData(onComplete: (success: Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                _isDeletingAllData.value = true
                _deleteAllDataError.value = null

                val result = deleteAllUserDataUseCase()

                result.onSuccess {
                    _authState.value = AuthState.Unauthenticated
                    Timber.d("Exclusão de todos os dados concluída")
                    onComplete(true)
                }.onFailure { e ->
                    if (e is AccountDeletionRequiresReauthException) {
                        // Os dados clínicos já foram excluídos — só a conta de autenticação
                        // não pôde ser removida (o Firebase exige login recente para isso,
                        // FirebaseAuthRecentLoginRequiredException). Fazemos sign-out real
                        // (não só o estado local) para forçar um novo login: na próxima
                        // tentativa, a sessão estará "recente" e a exclusão da conta deve
                        // funcionar. Reportamos como falha (não dados perdidos sem aviso,
                        // mas a conta ainda existe e precisa ser excluída de novo depois).
                        signOutUseCase()
                        _authState.value = AuthState.Unauthenticated
                        _deleteAllDataError.value =
                            context.getString(R.string.profile_delete_data_reauth_required)
                        Timber.w(e, "Dados excluídos, mas a conta exigiu reautenticação")
                        onComplete(true)
                    } else {
                        _deleteAllDataError.value = e.message
                            ?: context.getString(R.string.profile_delete_data_error)
                        Timber.e(e, "Erro ao excluir todos os dados")
                        onComplete(false)
                    }
                }
            } finally {
                _isDeletingAllData.value = false
            }
        }
    }
}
