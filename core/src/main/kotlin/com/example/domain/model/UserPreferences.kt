package com.example.domain.model

enum class AppThemePreference(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

data class UserPreferences(
    val themeMode: AppThemePreference = AppThemePreference.SYSTEM,
    val showQuickStaples: Boolean = true,
    val activeOnlyDefault: Boolean = true,
    val clinicianName: String = DEFAULT_CLINICIAN_NAME,
    val clinicSubtitle: String = DEFAULT_CLINIC_SUBTITLE,
    val clinicalDisclaimerAccepted: Boolean = false
) {
    companion object {
        const val DEFAULT_CLINICIAN_NAME = "Dr. Clinician"
        const val DEFAULT_CLINIC_SUBTITLE = "General OPD Clinic"
    }
}
