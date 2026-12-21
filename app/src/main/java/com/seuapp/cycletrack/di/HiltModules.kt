package com.seuapp.cycletrack.di

import com.seuapp.cycletrack.data.local.realm.dao.*
import com.seuapp.cycletrack.data.repository.*
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.repository.*
import com.seuapp.cycletrack.domain.usecase.DeleteAllUserDataUseCase
import com.seuapp.cycletrack.domain.usecase.impl.DeleteAllUserDataUseCaseImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Provides
    @Singleton
    fun provideCycleRepository(cycleDao: CycleDao, userSession: UserSession): CycleRepository {
        return CycleRepositoryImpl(cycleDao, userSession)
    }

    @Provides
    @Singleton
    fun provideSymptomRepository(symptomDao: SymptomDao): SymptomRepository {
        return SymptomRepositoryImpl(symptomDao)
    }

    @Provides
    @Singleton
    fun provideUserProfileRepository(userProfileDao: UserProfileDao): UserProfileRepository {
        return UserProfileRepositoryImpl(userProfileDao)
    }

    @Provides
    @Singleton
    fun providePregnancyRepository(pregnancyDao: PregnancyDao): PregnancyRepository {
        return PregnancyRepositoryImpl(pregnancyDao)
    }

    @Provides
    @Singleton
    fun providePartnerRepository(partnerDao: PartnerDao): PartnerRepository {
        return PartnerRepositoryImpl(partnerDao)
    }

    @Provides
    @Singleton
    fun provideClinicalRepository(
        clinicalProfileDao: ClinicalProfileDao,
        medicationDao: MedicationDao,
    ): ClinicalRepository {
        return ClinicalRepositoryImpl(clinicalProfileDao, medicationDao)
    }

    @Provides
    @Singleton
    fun provideContraceptiveRepository(
        contraceptiveMethodDao: ContraceptiveMethodDao,
        contraceptiveEventDao: ContraceptiveEventDao,
        userSession: UserSession,
    ): ContraceptiveRepository {
        return ContraceptiveRepositoryImpl(contraceptiveMethodDao, contraceptiveEventDao, userSession)
    }

    @Provides
    @Singleton
    fun provideDeleteAllUserDataUseCase(
        cycleRepository: CycleRepository,
        symptomRepository: SymptomRepository,
        clinicalRepository: ClinicalRepository,
        contraceptiveRepository: ContraceptiveRepository,
        pregnancyRepository: PregnancyRepository,
        partnerRepository: PartnerRepository,
        userProfileRepository: UserProfileRepository,
        authRepository: AuthRepository,
        userSession: UserSession,
    ): DeleteAllUserDataUseCase {
        return DeleteAllUserDataUseCaseImpl(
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
}

@Module
@InstallIn(SingletonComponent::class)
object CoroutineModule {

    @Provides
    @Singleton
    @Named("io_dispatcher")
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    @Named("default_dispatcher")
    fun provideDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    @Singleton
    @Named("main_dispatcher")
    fun provideMainDispatcher(): CoroutineDispatcher = Dispatchers.Main
}
