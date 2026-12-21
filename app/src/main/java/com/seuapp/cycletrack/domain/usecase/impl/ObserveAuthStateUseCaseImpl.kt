package com.seuapp.cycletrack.domain.usecase.impl

import com.seuapp.cycletrack.domain.model.AuthState
import com.seuapp.cycletrack.domain.repository.AuthRepository
import com.seuapp.cycletrack.domain.usecase.ObserveAuthStateUseCase
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveAuthStateUseCaseImpl @Inject constructor(
    private val authRepository: AuthRepository,
) : ObserveAuthStateUseCase {
    override fun invoke(): Flow<AuthState> = authRepository.observeAuthState()
}
