package com.seuapp.cycletrack.domain.usecase.impl

import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.repository.AuthRepository
import com.seuapp.cycletrack.domain.usecase.SignOutUseCase
import javax.inject.Inject

class SignOutUseCaseImpl @Inject constructor(
    private val authRepository: AuthRepository,
    private val userSession: UserSession,
) : SignOutUseCase {
    override suspend fun invoke(): Result<Unit> {
        // Captura o UID ANTES do signOut e bloqueia novas escritas com ele (achado A01 da
        // auditoria): uma coroutine de gravação iniciada antes do logout e ainda em
        // andamento (ex. aguardando I/O) não deve conseguir persistir dados depois que a
        // usuária já saiu da conta.
        val userId = userSession.authenticatedUserId()
        return try {
            val result = authRepository.signOut()
            if (userId != null) userSession.blockWrites(userId)
            result
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
