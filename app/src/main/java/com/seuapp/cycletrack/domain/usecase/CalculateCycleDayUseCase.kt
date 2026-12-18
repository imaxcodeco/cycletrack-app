package com.seuapp.cycletrack.domain.usecase

interface CalculateCycleDayUseCase {
    /** Dia do ciclo (a partir de 1), ou null quando não é possível calculá-lo. */
    suspend operator fun invoke(userId: String): Int?
}
