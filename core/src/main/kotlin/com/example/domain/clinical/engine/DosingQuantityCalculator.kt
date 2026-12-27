package com.example.domain.clinical.engine

import com.example.domain.clinical.PrescriptionItem
import java.util.Locale

/**
 * Pure domain calculator for real-world Indian OPD prescription formatting:
 * - Resolves formulation display prefix (`Tablet`, `Capsule`, `Syrup`, `Sachet`, `Inj.`, `Neb.`, etc.)
 * - Computes total dispensing quantity (`12 tablets`, `4 tablets`, `3 sachets`, `1 bottle`, `1 tube`)
 *   from frequency (`1-0-1`, `1-0-0`, `1-1-1`, `0-0-1`, `SOS`, `WEEKLY`) and duration (`6 days`, `3-5 days`).
 * - Generates and synchronizes Indian OPD shorthand (`T. 1-0-1 AF x 6d`, `T. 1-0-0 BF x 4d`).
 */
object DosingQuantityCalculator {

    private val DAY_NUMBERS_REGEX = Regex("(\\d+)(?:\\s*[-–to]+\\s*(\\d+))?\\s*(day|days|d|week|weeks|wk|month|months|mo)?", RegexOption.IGNORE_CASE)

    enum class SchedulePreset(
        val code: String,
        val numericPattern: String,
        val dosesPerDay: Int,
        val displayFrequency: String
    ) {
        OD_MORNING("OD", "1-0-0", 1, "1-0-0 (OD)"),
        BD("BD", "1-0-1", 2, "1-0-1 (BID)"),
        TDS("TDS", "1-1-1", 3, "1-1-1 (TID)"),
        QID("QID", "1-1-1-1", 4, "1-1-1-1 (QID)"),
        HS("HS", "0-0-1", 1, "0-0-1 (HS)"),
        SOS("SOS", "SOS", 1, "SOS")
    }

    enum class MealTiming(val code: String, val label: String, val shortCode: String) {
        AFTER_FOOD("AF", "After Food", "AF"),
        BEFORE_FOOD("BF", "Before Breakfast", "BF"),
        ANYTIME("", "", "")
    }

    val QUICK_DAY_OPTIONS = listOf(3, 4, 5, 6, 7, 10, 14, 30)

    /**
     * Resolves the human-readable formulation prefix (e.g. `Tablet`, `Capsule`, `Syrup`, `Sachet`, `Inj.`)
     * and avoids duplicating it if [brandName] already begins with that word.
     */
    fun formatFormulationAndBrand(
        formulation: String,
        route: String = "",
        brandName: String,
        doseStrength: String = ""
    ): String {
        val cleanBrand = brandName.trim()
        val lowerBrand = cleanBrand.lowercase(Locale.ROOT)
        val hasPrefix = lowerBrand.startsWith("tab") ||
            lowerBrand.startsWith("cap") ||
            lowerBrand.startsWith("syp") ||
            lowerBrand.startsWith("syrup") ||
            lowerBrand.startsWith("inj") ||
            lowerBrand.startsWith("neb") ||
            lowerBrand.startsWith("sachet") ||
            lowerBrand.startsWith("cream") ||
            lowerBrand.startsWith("oint") ||
            lowerBrand.startsWith("gel") ||
            lowerBrand.startsWith("drop") ||
            lowerBrand.startsWith("inhaler")

        val base = if (hasPrefix) {
            cleanBrand
        } else {
            val prefix = resolveFormulationPrefix(formulation, route, cleanBrand)
            if (prefix.isNotEmpty()) "$prefix $cleanBrand" else cleanBrand
        }
        return base
    }

    /**
     * Compact authentic Indian Rx prefix (`Tab.`, `Cap.`, `Syp.`, `Inj.`, `Neb.`, `Drops`, etc.)
     * for ultra-compact Rx pad table rows so long brand names never truncate.
     */
    fun formatCompactFormulationAndBrand(
        formulation: String,
        route: String = "",
        brandName: String
    ): String {
        val cleanBrand = brandName.trim()
        val lowerBrand = cleanBrand.lowercase(Locale.ROOT)
        val hasPrefix = lowerBrand.startsWith("tab") ||
            lowerBrand.startsWith("cap") ||
            lowerBrand.startsWith("syp") ||
            lowerBrand.startsWith("syrup") ||
            lowerBrand.startsWith("inj") ||
            lowerBrand.startsWith("neb") ||
            lowerBrand.startsWith("sachet") ||
            lowerBrand.startsWith("cream") ||
            lowerBrand.startsWith("oint") ||
            lowerBrand.startsWith("gel") ||
            lowerBrand.startsWith("drop") ||
            lowerBrand.startsWith("inhaler")

        if (hasPrefix) return cleanBrand

        val shortPrefix = when (resolveFormulationPrefix(formulation, route, cleanBrand)) {
            "Tablet" -> "Tab."
            "Capsule" -> "Cap."
            "Syrup" -> "Syp."
            "Ointment" -> "Oint."
            "Inhaler" -> "Inh."
            "Nasal Spray" -> "Spray"
            else -> resolveFormulationPrefix(formulation, route, cleanBrand)
        }
        return if (shortPrefix.isNotEmpty()) "$shortPrefix $cleanBrand" else cleanBrand
    }

    fun resolveFormulationPrefix(
        formulation: String,
        route: String = "",
        brandName: String = ""
    ): String {
        val combined = "$formulation $route $brandName".lowercase(Locale.ROOT)
        return when {
            "iv" in route.lowercase(Locale.ROOT) || "im" in route.lowercase(Locale.ROOT) || "sc" in route.lowercase(Locale.ROOT) || "inj" in combined -> "Inj."
            "neb" in combined || "respule" in combined -> "Neb."
            "inhaler" in combined || "mdi" in combined || "dpi" in combined || "rotacap" in combined -> "Inhaler"
            "nasal" in combined && "spray" in combined -> "Nasal Spray"
            "gargle" in combined || "mouthwash" in combined || "oral rinse" in combined -> "Gargle"
            "drop" in combined -> "Drops"
            "sachet" in combined || "powder" in combined || "ors" in combined -> "Sachet"
            "syrup" in combined || "suspension" in combined || "liquid" in combined || "solution" in combined -> "Syrup"
            "cream" in combined -> "Cream"
            "ointment" in combined -> "Ointment"
            "gel" in combined -> "Gel"
            "lotion" in combined -> "Lotion"
            "capsule" in combined || "cap " in combined -> "Capsule"
            else -> "Tablet"
        }
    }

    fun resolveShortPrefix(formulation: String, route: String = "", brandName: String = ""): String {
        return when (resolveFormulationPrefix(formulation, route, brandName)) {
            "Inj." -> "Inj."
            "Neb." -> "Neb."
            "Inhaler" -> "Inh."
            "Nasal Spray" -> "Spray"
            "Drops" -> "Drops"
            "Sachet" -> "Sachet"
            "Syrup" -> "Syp."
            "Cream", "Ointment", "Gel", "Lotion" -> "LA"
            "Gargle" -> "Gargle"
            "Capsule" -> "Cap."
            else -> "T."
        }
    }

    fun parseDurationDays(duration: String, indianShorthand: String = ""): Int {
        val clean = duration.trim().lowercase(Locale.ROOT)
        if ("stat" in clean || "single" in clean) return 1
        val match = DAY_NUMBERS_REGEX.find(clean)
            ?: DAY_NUMBERS_REGEX.find(indianShorthand.lowercase(Locale.ROOT))
            ?: return 5
        val firstNum = match.groupValues[1].toIntOrNull() ?: 5
        val secondNum = match.groupValues[2].toIntOrNull()
        val unit = match.groupValues[3].lowercase(Locale.ROOT)
        val base = secondNum ?: firstNum
        return when {
            unit.startsWith("week") || unit == "wk" -> base * 7
            unit.startsWith("month") || unit == "mo" -> base * 30
            else -> base.coerceIn(1, 180)
        }
    }

    fun extractSchedulePattern(
        frequency: String,
        indianShorthand: String = ""
    ): String = resolveNumericPattern(
        frequency = frequency,
        timingCode = "",
        indianShorthand = indianShorthand
    )

    fun resolveNumericPattern(
        frequency: String,
        timingCode: String = "",
        indianShorthand: String = ""
    ): String {
        val combined = "$frequency $timingCode $indianShorthand".uppercase(Locale.ROOT)
        return when {
            "1-1-1-1" in combined || "QID" in combined || "Q6H" in combined -> "1-1-1-1"
            "1-1-1" in combined || "TDS" in combined || "TID" in combined || "Q8H" in combined -> "1-1-1"
            "1-0-1" in combined || "BD" in combined || "BID" in combined || "Q12H" in combined -> "1-0-1"
            "0-0-1" in combined || "HS" in combined || "BEDTIME" in combined || "NIGHT" in combined -> "0-0-1"
            "AD" in combined || "OD" in combined || "1-0-0" in combined || "ONCE" in combined -> "1-0-0"
            "WEEKLY" in combined || "ONCE WEEKLY" in combined -> "Once Weekly"
            "STAT" in combined || "SINGLE DOSE" in combined -> "STAT"
            "SOS" in combined || "PRN" in combined -> "SOS"
            else -> "1-0-0"
        }
    }

    fun resolveDosesPerDay(numericPattern: String): Int = when (numericPattern) {
        "1-1-1-1" -> 4
        "1-1-1" -> 3
        "1-0-1" -> 2
        "0-0-1", "1-0-0", "SOS", "STAT" -> 1
        else -> 1
    }

    fun resolveMealTiming(
        timingCode: String,
        instructions: String = "",
        indianShorthand: String = ""
    ): MealTiming {
        val upperCode = "$timingCode $indianShorthand".uppercase(Locale.ROOT)
        val lowerInstr = instructions.lowercase(Locale.ROOT)
        return when {
            "BF" in upperCode || "before breakfast" in lowerInstr || "empty stomach" in lowerInstr || "before food" in lowerInstr || "before meals" in lowerInstr ->
                MealTiming.BEFORE_FOOD
            "AF" in upperCode || "after food" in lowerInstr || "after meal" in lowerInstr || "with meal" in lowerInstr ->
                MealTiming.AFTER_FOOD
            else -> MealTiming.AFTER_FOOD
        }
    }

    /**
     * Computes the total dispensing count label (e.g., `12 tablets`, `4 tablets`, `6 capsules`,
     * `3 sachets`, `1 bottle`, `1 tube`, `1 ampoule/vial`).
     */
    fun calculateDispensingUnitsLabel(item: PrescriptionItem): String {
        val prefix = resolveFormulationPrefix(item.formulation, item.route, item.brandName)
        val pattern = resolveNumericPattern(item.frequency, item.timingCode, item.indianShorthand)
        val days = parseDurationDays(item.duration, item.indianShorthand)
        val dosesPerDay = resolveDosesPerDay(pattern)

        if (item.isStatInjectable || prefix == "Inj.") {
            return if (days <= 1 || pattern == "STAT") {
                "1 vial / ampoule (STAT)"
            } else {
                "${days * dosesPerDay} vials / ampoules"
            }
        }

        return when (prefix) {
            "Tablet" -> {
                val total = if (pattern == "Once Weekly") {
                    (days / 7).coerceAtLeast(1)
                } else {
                    (days * dosesPerDay).coerceAtLeast(1)
                }
                "$total ${if (total == 1) "tablet" else "tablets"}"
            }
            "Capsule" -> {
                val total = if (pattern == "Once Weekly") {
                    (days / 7).coerceAtLeast(1)
                } else {
                    (days * dosesPerDay).coerceAtLeast(1)
                }
                "$total ${if (total == 1) "capsule" else "capsules"}"
            }
            "Sachet" -> {
                val total = (days * dosesPerDay).coerceAtLeast(3)
                "$total ${if (total == 1) "sachet" else "sachets"}"
            }
            "Neb." -> {
                val total = (days * dosesPerDay).coerceAtLeast(1)
                "$total ${if (total == 1) "respule" else "respules"}"
            }
            "Syrup", "Gargle" -> "1 bottle"
            "Drops", "Nasal Spray", "Inhaler" -> "1 unit"
            "Cream", "Ointment", "Gel", "Lotion" -> "1 tube"
            else -> {
                val total = (days * dosesPerDay).coerceAtLeast(1)
                "$total units"
            }
        }
    }

    /**
     * Produces a compact tabular dispensing badge for 1-line Rx pad rows:
     * e.g. `15 tabs · 1-1-1 AF · 5d`, `7 tabs · 1-0-0 BF · 7d`, `1 bottle · 1-1-1 AF · 5d`.
     */
    fun formatCompactRxBadge(item: PrescriptionItem): String {
        if (item.isStatInjectable) {
            val dosePart = item.doseStrength.ifBlank { "STAT" }
            val routePart = item.route.ifBlank { "IV/IM" }
            return "$dosePart · $routePart"
        }
        val prefix = resolveFormulationPrefix(item.formulation, item.route, item.brandName)
        val pattern = resolveNumericPattern(item.frequency, item.timingCode, item.indianShorthand)
        val days = parseDurationDays(item.duration, item.indianShorthand)
        val dosesPerDay = resolveDosesPerDay(pattern)
        val meal = resolveMealTiming(item.timingCode, item.instructions, item.indianShorthand)

        val shortQty = when (prefix) {
            "Tablet" -> {
                val total = if (pattern == "Once Weekly") (days / 7).coerceAtLeast(1) else (days * dosesPerDay).coerceAtLeast(1)
                "${total}t"
            }
            "Capsule" -> {
                val total = if (pattern == "Once Weekly") (days / 7).coerceAtLeast(1) else (days * dosesPerDay).coerceAtLeast(1)
                "${total}c"
            }
            "Sachet" -> "${(days * dosesPerDay).coerceAtLeast(3)} sach"
            "Neb." -> "${(days * dosesPerDay).coerceAtLeast(1)} neb"
            "Syrup", "Gargle" -> "1 btl"
            "Cream", "Ointment", "Gel", "Lotion" -> "1 tube"
            else -> "1 unit"
        }
        val mealPart = if (meal.shortCode.isNotEmpty()) " ${meal.shortCode}" else ""
        return "$shortQty · $pattern$mealPart · ${days}d"
    }

    /**
     * Produces the real-world second line of an Indian prescription row:
     * e.g., `12 tablets · 1-0-1 After Food for 6 days`
     * or `4 tablets · 1-0-0 Before Breakfast for 4 days`
     */
    fun formatRealPrescriptionScheduleLine(item: PrescriptionItem): String {
        if (item.isStatInjectable) {
            val dosePart = item.doseStrength.ifBlank { "1 dose" }
            val routePart = item.route.ifBlank { "IV / IM" }
            return "$dosePart · $routePart · ${item.frequency.ifBlank { "STAT" }}"
        }
        val qtyLabel = calculateDispensingUnitsLabel(item)
        val pattern = resolveNumericPattern(item.frequency, item.timingCode, item.indianShorthand)
        val mealTiming = resolveMealTiming(item.timingCode, item.instructions, item.indianShorthand)
        val durationClean = item.duration.trim().ifBlank { "5 days" }
        val timingSuffix = if (mealTiming.label.isNotBlank()) " ${mealTiming.label}" else ""
        return "$qtyLabel · $pattern$timingSuffix for $durationClean"
    }

    /**
     * Generates a synchronized Indian shorthand badge (e.g., `T. 1-0-1 AF x 6d`).
     */
    fun buildIndianShorthand(
        formulation: String,
        route: String,
        brandName: String,
        numericPattern: String,
        mealTiming: MealTiming,
        durationDays: Int
    ): String {
        val shortPrefix = resolveShortPrefix(formulation, route, brandName)
        if (shortPrefix == "Inj." || numericPattern == "STAT") {
            return "$shortPrefix ${route.ifBlank { "IV/IM" }} STAT"
        }
        val mealToken = if (mealTiming.shortCode.isNotEmpty()) " ${mealTiming.shortCode}" else ""
        return "$shortPrefix $numericPattern$mealToken x ${durationDays}d"
    }

    /**
     * Convenience overload taking raw strings from [PrescriptionItem] or [TemplateDrug].
     */
    fun buildIndianShorthand(
        formulation: String,
        frequency: String,
        timingCode: String,
        duration: String,
        route: String = "",
        brandName: String = ""
    ): String {
        val pattern = resolveNumericPattern(frequency, timingCode)
        val meal = resolveMealTiming(timingCode)
        val days = parseDurationDays(duration)
        return buildIndianShorthand(
            formulation = formulation,
            route = route,
            brandName = brandName,
            numericPattern = pattern,
            mealTiming = meal,
            durationDays = days
        )
    }

    fun applySchedulePattern(item: PrescriptionItem, pattern: String): PrescriptionItem {
        val preset = SchedulePreset.entries.find {
            it.numericPattern.equals(pattern, ignoreCase = true) ||
                it.code.equals(pattern, ignoreCase = true)
        } ?: SchedulePreset.BD
        return applySchedulePreset(item, preset)
    }

    fun applySchedulePreset(item: PrescriptionItem, preset: SchedulePreset): PrescriptionItem {
        val meal = resolveMealTiming(item.timingCode, item.instructions, item.indianShorthand)
        val days = parseDurationDays(item.duration, item.indianShorthand)
        val newTimingCode = meal.shortCode.ifEmpty { "AF" }
        val newShorthand = buildIndianShorthand(
            formulation = item.formulation,
            route = item.route,
            brandName = item.brandName,
            numericPattern = preset.numericPattern,
            mealTiming = meal,
            durationDays = days
        )
        return item.copy(
            frequency = preset.displayFrequency,
            timingCode = newTimingCode,
            indianShorthand = newShorthand
        )
    }

    fun applyTimingCode(item: PrescriptionItem, timingCode: String): PrescriptionItem {
        val targetMeal = if (timingCode.uppercase(Locale.ROOT).contains("BF")) {
            MealTiming.BEFORE_FOOD
        } else {
            MealTiming.AFTER_FOOD
        }
        val pattern = resolveNumericPattern(item.frequency, item.timingCode, item.indianShorthand)
        val days = parseDurationDays(item.duration, item.indianShorthand)
        val newShorthand = buildIndianShorthand(
            formulation = item.formulation,
            route = item.route,
            brandName = item.brandName,
            numericPattern = pattern,
            mealTiming = targetMeal,
            durationDays = days
        )
        val updatedInstructions = when (targetMeal) {
            MealTiming.BEFORE_FOOD ->
                if (item.instructions.contains("After food", ignoreCase = true) || item.instructions.isBlank()) {
                    "Before breakfast (empty stomach, 30 min prior to food)"
                } else item.instructions
            MealTiming.AFTER_FOOD ->
                if (item.instructions.contains("Before", ignoreCase = true) ||
                    item.instructions.contains("empty stomach", ignoreCase = true) ||
                    item.instructions.isBlank()
                ) {
                    "After food"
                } else item.instructions
            MealTiming.ANYTIME -> item.instructions
        }
        return item.copy(
            timingCode = targetMeal.shortCode,
            indianShorthand = newShorthand,
            instructions = updatedInstructions
        )
    }

    fun applyDurationDays(item: PrescriptionItem, days: Int): PrescriptionItem {
        val coerced = days.coerceIn(1, 180)
        val newDuration = if (coerced == 1) "1 day" else "$coerced days"
        val pattern = resolveNumericPattern(item.frequency, item.timingCode, item.indianShorthand)
        val meal = resolveMealTiming(item.timingCode, item.instructions, item.indianShorthand)
        val newShorthand = buildIndianShorthand(
            formulation = item.formulation,
            route = item.route,
            brandName = item.brandName,
            numericPattern = pattern,
            mealTiming = meal,
            durationDays = coerced
        )
        return item.copy(
            duration = newDuration,
            indianShorthand = newShorthand
        )
    }
}
