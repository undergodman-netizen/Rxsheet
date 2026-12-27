package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppThemePreference
import com.example.domain.model.UserPreferences
import com.example.domain.repository.UserPreferencesRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.rxSheetPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rxsheet_user_preferences"
)

/**
 * DataStore-backed [UserPreferencesRepository] living in `:data` with zero UI/Compose imports.
 * Preserves existing DataStore file name and preference keys for seamless user upgrades.
 */
class DataStoreUserPreferencesRepository(
    context: Context
) : UserPreferencesRepository {

    private val dataStore: DataStore<Preferences> = context.applicationContext.rxSheetPreferencesDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SHOW_QUICK_STAPLES = booleanPreferencesKey("show_quick_staples")
        val DEFAULT_ACTIVE_ONLY = booleanPreferencesKey("default_active_only")
        val CLINICIAN_NAME = stringPreferencesKey("clinician_name")
        val CLINIC_SUBTITLE = stringPreferencesKey("clinic_subtitle")
        val CLINICAL_DISCLAIMER_ACCEPTED = booleanPreferencesKey("clinical_disclaimer_accepted")
    }

    override val preferencesFlow: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val modeName = prefs[Keys.THEME_MODE]
            val parsedMode = AppThemePreference.entries.firstOrNull { it.name == modeName }
                ?: AppThemePreference.SYSTEM
            val showStaples = prefs[Keys.SHOW_QUICK_STAPLES] ?: true
            val clinicianName = prefs[Keys.CLINICIAN_NAME]
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: UserPreferences.DEFAULT_CLINICIAN_NAME
            val clinicSubtitle = prefs[Keys.CLINIC_SUBTITLE]
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: UserPreferences.DEFAULT_CLINIC_SUBTITLE

            val disclaimerAccepted = prefs[Keys.CLINICAL_DISCLAIMER_ACCEPTED] ?: false

            UserPreferences(
                themeMode = parsedMode,
                showQuickStaples = showStaples,
                activeOnlyDefault = true,
                clinicianName = clinicianName,
                clinicSubtitle = clinicSubtitle,
                clinicalDisclaimerAccepted = disclaimerAccepted
            )
        }

    override suspend fun setThemeMode(mode: AppThemePreference) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    override suspend fun setShowQuickStaples(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SHOW_QUICK_STAPLES] = enabled
        }
    }

    override suspend fun setActiveOnlyDefault(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_ACTIVE_ONLY] = enabled
        }
    }

    override suspend fun setClinicianIdentity(name: String, subtitle: String) {
        dataStore.edit { prefs ->
            val cleanName = name.trim()
            if (cleanName.isNotEmpty()) {
                prefs[Keys.CLINICIAN_NAME] = cleanName
            } else {
                prefs.remove(Keys.CLINICIAN_NAME)
            }
            val cleanSubtitle = subtitle.trim()
            if (cleanSubtitle.isNotEmpty()) {
                prefs[Keys.CLINIC_SUBTITLE] = cleanSubtitle
            } else {
                prefs.remove(Keys.CLINIC_SUBTITLE)
            }
        }
    }

    override suspend fun setClinicalDisclaimerAccepted(accepted: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.CLINICAL_DISCLAIMER_ACCEPTED] = accepted
        }
    }
}
