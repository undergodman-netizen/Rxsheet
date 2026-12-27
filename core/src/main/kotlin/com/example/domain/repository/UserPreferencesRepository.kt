package com.example.domain.repository

import com.example.domain.model.AppThemePreference
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface UserPreferencesRepository {
    val preferencesFlow: Flow<UserPreferences>

    suspend fun setThemeMode(mode: AppThemePreference)

    suspend fun setShowQuickStaples(enabled: Boolean)

    suspend fun setActiveOnlyDefault(enabled: Boolean)

    suspend fun setClinicianIdentity(name: String, subtitle: String)

    suspend fun setClinicalDisclaimerAccepted(accepted: Boolean)
}
