package com.example.ui.navigation

import com.example.ui.state.HomeWorkspaceDestination
import kotlinx.serialization.Serializable

/**
 * Strongly-typed Kotlinx Serialization destinations for Jetpack Navigation Compose.
 */
@Serializable
sealed interface AppDestination {
    @Serializable
    data object Hub : AppDestination

    @Serializable
    data class Formulary(
        val initialFilter: String? = null,
        val initialQuery: String? = null
    ) : AppDestination

    @Serializable
    data class Clinical(
        val initialMode: String = "symptoms",
        val conditionId: Long? = null
    ) : AppDestination

    @Serializable
    data class QuickRx(val templateId: Long? = null, val openBuilder: Boolean = false) : AppDestination

    @Serializable
    data class DrugDetail(val drugId: Long) : AppDestination

    @Serializable
    data class DiseaseDetail(val conditionId: Long) : AppDestination

    @Serializable
    data class RxBuilder(val templateId: Long? = null) : AppDestination

    @Serializable
    data object RxHistory : AppDestination

    @Serializable
    data class RxHistoryDetail(val rxId: String) : AppDestination

    @Serializable
    data object Templates : AppDestination

    @Serializable
    data object SafetyTools : AppDestination

    @Serializable
    data object PediatricCalc : AppDestination

    @Serializable
    data object Profile : AppDestination

    @Serializable
    data object AiChat : AppDestination
}

fun HomeWorkspaceDestination.toAppDestination(): AppDestination = when (this) {
    HomeWorkspaceDestination.HUB -> AppDestination.Hub
    HomeWorkspaceDestination.QUICK_OPD -> AppDestination.QuickRx()
    HomeWorkspaceDestination.THINK -> AppDestination.Clinical(initialMode = "symptoms")
    HomeWorkspaceDestination.PROTOCOLS -> AppDestination.Clinical(initialMode = "diagnosis")
    HomeWorkspaceDestination.DRUG_INDEX -> AppDestination.Formulary()
    HomeWorkspaceDestination.SAFETY_CHECK -> AppDestination.SafetyTools
    HomeWorkspaceDestination.MY_TEMPLATES -> AppDestination.Templates
    HomeWorkspaceDestination.DOSE_CALC -> AppDestination.PediatricCalc
    HomeWorkspaceDestination.RECENT_RX -> AppDestination.RxHistory
    HomeWorkspaceDestination.PROFILE -> AppDestination.Profile
    HomeWorkspaceDestination.AI_CHAT -> AppDestination.AiChat
}
