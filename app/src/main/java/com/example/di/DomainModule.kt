package com.example.di

import com.example.domain.clinical.safety.PrescriptionSafetyEngine
import com.example.domain.repository.PrescriptionHistoryRepository
import com.example.domain.repository.QuickRxRepository
import com.example.domain.repository.UserPreferencesRepository
import com.example.ui.state.ActiveConsultationStore

/**
 * Pure domain & consultation session dependency module decoupling clinical engines and
 * shared session state from Room/Android context wiring. Uses lazy repository providers
 * so instantiating the session store on cold start never triggers Room initialization on Main.
 */
class DomainModule(
    quickRxRepositoryProvider: () -> QuickRxRepository,
    userPreferencesRepositoryProvider: () -> UserPreferencesRepository,
    prescriptionHistoryRepositoryProvider: () -> PrescriptionHistoryRepository
) {
    val safetyEngine: PrescriptionSafetyEngine = PrescriptionSafetyEngine.Default

    val clinicalSessionStore: ActiveConsultationStore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        ActiveConsultationStore(
            quickRxRepositoryProvider = quickRxRepositoryProvider,
            userPreferencesRepository = userPreferencesRepositoryProvider(),
            prescriptionHistoryRepositoryProvider = prescriptionHistoryRepositoryProvider,
            safetyEngine = safetyEngine
        )
    }
}
