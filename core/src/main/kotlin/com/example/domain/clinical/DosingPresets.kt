package com.example.domain.clinical

/**
 * Shared OPD dosing shorthand presets used across prescription editors and calculators.
 */
object DosingPresets {
    val FREQUENCY_PRESETS: List<String> = listOf(
        "1-0-0 (OD)",
        "1-0-1 (BID)",
        "1-1-1 (TID)",
        "1-1-1-1 (QID)",
        "0-0-1 (HS)",
        "SOS"
    )

    val DURATION_PRESETS: List<String> = listOf(
        "3 days",
        "4 days",
        "5 days",
        "6 days",
        "7 days",
        "10 days",
        "14 days",
        "30 days"
    )

    val INSTRUCTION_PRESETS: List<String> = listOf(
        "After food",
        "Before breakfast",
        "With water",
        "At bedtime"
    )

    val QUICK_SCHEDULES: List<String> = listOf(
        "1-0-0",
        "1-0-1",
        "1-1-1",
        "0-0-1",
        "SOS"
    )

    val QUICK_DURATION_DAYS: List<Int> = listOf(3, 4, 5, 6, 7, 10, 14)
}
