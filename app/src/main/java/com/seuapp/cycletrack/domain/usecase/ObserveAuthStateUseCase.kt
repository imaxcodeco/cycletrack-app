package com.seuapp.cycletrack.domain.usecase

import com.seuapp.cycletrack.domain.model.AuthState
import kotlinx.coroutines.flow.Flow

interface ObserveAuthStateUseCase {
    operator fun invoke(): Flow<AuthState>
}
