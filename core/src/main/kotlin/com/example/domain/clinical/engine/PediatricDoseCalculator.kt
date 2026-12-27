package com.example.domain.clinical.engine

import com.example.domain.clinical.PrescriptionItem
import java.util.Locale

data class PediatricDrugPreset(
    val name: String,
    val genericName: String,
    val defaultMgPerKg: Double,
    val isPerDaySplit: Boolean,
    val defaultFrequency: String,
    val defaultDuration: String,
    val availableStrengthsMgPer5Ml: List<Double>
)

data class PediatricDoseCalculation(
    val preset: PediatricDrugPreset,
    val weightKg: Double,
    val mgPerKg: Double,
    val strengthMgPer5Ml: Double,
    val singleDoseMg: Double,
    val singleDoseMl: Double,
    val directionsText: String
)

/**
 * Pure Kotlin weight-based pediatric syrup/suspension dose calculator extracted out of Compose UI.
 */
object PediatricDoseCalculator {

    val PRESETS: List<PediatricDrugPreset> = listOf(
        PediatricDrugPreset(
            name = "Paracetamol",
            genericName = "Paracetamol Syrup",
            defaultMgPerKg = 15.0,
            isPerDaySplit = false,
            defaultFrequency = "TDS (SOS)",
            defaultDuration = "3 days",
            availableStrengthsMgPer5Ml = listOf(120.0, 250.0)
        ),
        PediatricDrugPreset(
            name = "Amoxicillin",
            genericName = "Amoxicillin Suspension",
            defaultMgPerKg = 45.0,
            isPerDaySplit = true,
            defaultFrequency = "BD",
            defaultDuration = "5 days",
            availableStrengthsMgPer5Ml = listOf(125.0, 250.0, 400.0)
        ),
        PediatricDrugPreset(
            name = "Amoxy-Clav",
            genericName = "Amoxicillin + Clavulanate Dry Syrup",
            defaultMgPerKg = 45.0,
            isPerDaySplit = true,
            defaultFrequency = "BD",
            defaultDuration = "5 days",
            availableStrengthsMgPer5Ml = listOf(228.5, 457.0)
        ),
        PediatricDrugPreset(
            name = "Ibuprofen",
            genericName = "Ibuprofen Suspension",
            defaultMgPerKg = 10.0,
            isPerDaySplit = false,
            defaultFrequency = "TDS (SOS)",
            defaultDuration = "3 days",
            availableStrengthsMgPer5Ml = listOf(100.0, 200.0)
        ),
        PediatricDrugPreset(
            name = "Azithromycin",
            genericName = "Azithromycin Oral Suspension",
            defaultMgPerKg = 10.0,
            isPerDaySplit = false,
            defaultFrequency = "OD",
            defaultDuration = "3 days",
            availableStrengthsMgPer5Ml = listOf(100.0, 200.0)
        ),
        PediatricDrugPreset(
            name = "Cefixime",
            genericName = "Cefixime Oral Suspension",
            defaultMgPerKg = 8.0,
            isPerDaySplit = true,
            defaultFrequency = "BD",
            defaultDuration = "5 days",
            availableStrengthsMgPer5Ml = listOf(50.0, 100.0)
        ),
        PediatricDrugPreset(
            name = "Ondansetron",
            genericName = "Ondansetron Syrup",
            defaultMgPerKg = 0.15,
            isPerDaySplit = false,
            defaultFrequency = "TDS (SOS)",
            defaultDuration = "2 days",
            availableStrengthsMgPer5Ml = listOf(2.0, 4.0)
        ),
        PediatricDrugPreset(
            name = "Cetirizine",
            genericName = "Cetirizine Syrup",
            defaultMgPerKg = 0.25,
            isPerDaySplit = false,
            defaultFrequency = "OD",
            defaultDuration = "3 days",
            availableStrengthsMgPer5Ml = listOf(5.0)
        )
    )

    fun calculate(
        preset: PediatricDrugPreset,
        weightKg: Double,
        mgPerKg: Double = preset.defaultMgPerKg,
        strengthMgPer5Ml: Double = preset.availableStrengthsMgPer5Ml.first()
    ): PediatricDoseCalculation {
        val safeWeight = weightKg.coerceAtLeast(0.0)
        val safeMgPerKg = mgPerKg.coerceAtLeast(0.0)
        val freqDivisor = frequencyDivisor(preset.defaultFrequency)
        val singleDoseMg = if (preset.isPerDaySplit) {
            (safeWeight * safeMgPerKg) / freqDivisor
        } else {
            safeWeight * safeMgPerKg
        }
        val singleDoseMl = if (strengthMgPer5Ml > 0.0) {
            (singleDoseMg / strengthMgPer5Ml) * 5.0
        } else {
            0.0
        }
        val directions = String.format(
            Locale.US,
            "Directions: Give %.1f mL (%.1f mg) %s for %s.",
            singleDoseMl,
            singleDoseMg,
            preset.defaultFrequency,
            preset.defaultDuration
        )
        return PediatricDoseCalculation(
            preset = preset,
            weightKg = safeWeight,
            mgPerKg = safeMgPerKg,
            strengthMgPer5Ml = strengthMgPer5Ml,
            singleDoseMg = singleDoseMg,
            singleDoseMl = singleDoseMl,
            directionsText = directions
        )
    }

    fun toPrescriptionItem(
        calculation: PediatricDoseCalculation,
        itemId: String = "dose_calc_${System.currentTimeMillis()}"
    ): PrescriptionItem {
        val mlLabel = String.format(Locale.US, "%.1f", calculation.singleDoseMl)
        return PrescriptionItem(
            id = itemId,
            genericName = calculation.preset.genericName,
            brandName = "${calculation.preset.name} Syrup",
            composition = calculation.preset.genericName,
            doseStrength = "$mlLabel mL (${calculation.strengthMgPer5Ml.toInt()} mg/5mL)",
            route = "PO",
            frequency = calculation.preset.defaultFrequency,
            duration = calculation.preset.defaultDuration,
            instructions = "After food",
            therapyRole = "Pediatric",
            isDoseVerifiedByClinician = true
        )
    }

    private fun frequencyDivisor(frequency: String): Double = when {
        frequency.contains("QDS", ignoreCase = true) -> 4.0
        frequency.contains("TDS", ignoreCase = true) || frequency.contains("8 hourly", ignoreCase = true) -> 3.0
        frequency.contains("BD", ignoreCase = true) || frequency.contains("12 hourly", ignoreCase = true) -> 2.0
        else -> 1.0
    }
}
