package com.example.domain.format

import com.example.domain.model.Drug
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object PriceFormatter {
    private val indiaLocale = Locale.forLanguageTag("en-IN")

    fun formatInr(price: Double?): String {
        if (price == null) return "N/A"
        val rounded = (price * 100.0).roundToLong() / 100.0
        val whole = rounded.toLong()
        return if (abs(rounded - whole.toDouble()) < 0.005) {
            "₹$whole"
        } else {
            String.format(Locale.US, "₹%.2f", rounded)
        }
    }

    fun formatPriceDelta(candidatePrice: Double?, referencePrice: Double?): String? {
        if (candidatePrice == null || referencePrice == null) return null
        val diff = candidatePrice - referencePrice
        if (abs(diff) < 1.0) return null
        val absRounded = abs(diff).roundToLong()
        return if (diff < 0) "−₹$absRounded" else "+₹$absRounded"
    }

    fun formatCount(count: Int): String {
        return NumberFormat.getIntegerInstance(indiaLocale).format(count)
    }

    fun formatDuration(elapsedMs: Long): String {
        return when {
            elapsedMs < 1_000L -> "$elapsedMs ms"
            elapsedMs < 60_000L -> String.format(Locale.US, "%.1f s", elapsedMs / 1000.0)
            else -> {
                val mins = elapsedMs / 60_000L
                val secs = (elapsedMs % 60_000L) / 1_000L
                "${mins}m ${secs}s"
            }
        }
    }

    fun formatMegabytes(bytes: Long): String {
        val mb = (bytes.coerceAtLeast(0L)) / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }

    fun formatTransferProgress(bytesRead: Long, totalBytes: Long): String {
        return when {
            totalBytes > 0L -> {
                val readMb = (bytesRead.coerceAtLeast(0L)) / (1024.0 * 1024.0)
                val totalMb = totalBytes / (1024.0 * 1024.0)
                String.format(Locale.US, "%.1f / %.1f MB", readMb, totalMb)
            }
            bytesRead > 0L -> formatMegabytes(bytesRead)
            else -> ""
        }
    }

    fun formatRowsPerSecond(rowsImported: Int, elapsedMs: Long): String? {
        if (rowsImported <= 0 || elapsedMs < 400L) return null
        val rowsPerSec = ((rowsImported.toLong() * 1000L) / elapsedMs).toInt()
        if (rowsPerSec <= 0) return null
        return "${formatCount(rowsPerSec)} rows/s"
    }
}

object ClinicalDisplayFormatter {

    private val PACK_UNIT_REGEX = Regex(
        """(\d+(?:\.\d+)?)\s*(tablets?|tabs?|capsules?|caps?|softgels?|ml|gm|g|mdi|sachets?|vials?|ampoules?|injections?|injs?|drops?|lozenges?|patches?)\b""",
        RegexOption.IGNORE_CASE
    )

    private val EXTENDED_RELEASE_REGEX = Regex(
        """\b(sr|er|xr|cr|mr|pr|xl|od|tr|la|retard|continus|sustained|extended|controlled|modified)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DELAYED_RELEASE_REGEX = Regex(
        """\b(dr|ec|enteric|gastro[\s-]*resistant|delayed)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DISPERSIBLE_RELEASE_REGEX = Regex(
        """\b(dt|md|odt|kidtab|dispersible|mouth[\s-]*dissolving|orally[\s-]*disintegrating|chewable|effervescent)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DEPOT_RELEASE_REGEX = Regex(
        """\b(depot|depo|long[\s-]*acting)\b""",
        RegexOption.IGNORE_CASE
    )

    private val TRAILING_CORP_SUFFIX_REGEX = Regex(
        """[\s,&.\-]+(?:private|pvt|limited|ltd|incorporated|inc|llp|co|india|pharmaceuticals|pharmaceutical|pharma|laboratories|laboratory|labs|industries|healthcare|lifesciences|life\s+sciences|formulations|remedies|medicare|chemicals)\.?\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val KNOWN_MANUFACTURER_ALIASES: List<Pair<String, String>> = listOf(
        "glaxo smithkline" to "GSK",
        "glaxosmithkline" to "GSK",
        "sun pharmaceutical" to "Sun Pharma",
        "dr reddy" to "Dr. Reddy's",
        "dr. reddy" to "Dr. Reddy's",
        "jb chemicals" to "JB Chemicals",
        "torrent pharmaceutical" to "Torrent",
        "alembic pharmaceutical" to "Alembic",
        "aristo pharmaceutical" to "Aristo",
        "intas pharmaceutical" to "Intas",
        "glenmark pharmaceutical" to "Glenmark",
        "ipca laborator" to "Ipca",
        "alkem laborator" to "Alkem",
        "mankind pharma" to "Mankind",
        "micro labs" to "Micro Labs",
        "zydus cadila" to "Zydus",
        "zydus lifescience" to "Zydus",
        "zydus healthcare" to "Zydus",
        "cadila pharmaceutical" to "Cadila",
        "sanofi india" to "Sanofi",
        "haleon india" to "Haleon",
        "boehringer ingelheim" to "Boehringer",
        "astrazeneca" to "AstraZeneca",
        "macleods" to "Macleods",
        "wockhardt" to "Wockhardt",
        "abbott" to "Abbott",
        "pfizer" to "Pfizer",
        "cipla" to "Cipla",
        "lupin" to "Lupin",
        "novartis" to "Novartis",
        "eli lilly" to "Eli Lilly",
        "biocon" to "Biocon",
        "hetero" to "Hetero"
    )

    fun shortenManufacturer(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        val lower = trimmed.lowercase(Locale.ROOT)
        for ((needle, alias) in KNOWN_MANUFACTURER_ALIASES) {
            if (lower.contains(needle)) return alias
        }

        var shortened = trimmed
        repeat(4) {
            val next = TRAILING_CORP_SUFFIX_REGEX.replace(shortened, "").trimEnd(' ', ',', '.', '-', '&')
            if (next.length >= 2 && next != shortened) {
                shortened = next
            } else {
                return@repeat
            }
        }
        return if (shortened.length >= 2) shortened else trimmed
    }

    fun shortenPackLabel(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        val match = PACK_UNIT_REGEX.find(trimmed)
        if (match != null) {
            val numStr = match.groupValues[1]
            val count = numStr.toDoubleOrNull() ?: 0.0
            val rawUnit = match.groupValues[2].lowercase(Locale.ROOT)
            val compactUnit = when {
                rawUnit.startsWith("tab") -> if (count == 1.0) "tab" else "tabs"
                rawUnit.startsWith("cap") || rawUnit.startsWith("softgel") -> if (count == 1.0) "cap" else "caps"
                rawUnit.startsWith("inj") -> "inj"
                rawUnit.startsWith("amp") -> if (count == 1.0) "amp" else "amps"
                rawUnit.startsWith("sach") -> "sach"
                rawUnit.startsWith("vial") -> if (count == 1.0) "vial" else "vials"
                rawUnit.startsWith("loz") -> "loz"
                rawUnit.startsWith("drop") -> "drops"
                rawUnit.startsWith("patch") -> if (count == 1.0) "patch" else "patches"
                rawUnit == "g" -> "gm"
                else -> rawUnit
            }
            return "$numStr $compactUnit"
        }

        return trimmed
            .replace(Regex("^(strip|bottle|pack|packet|tube|box)\\s+of\\s+", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifEmpty { trimmed }
    }

    fun formatPerUnitPrice(priceInr: Double?, packSizeLabel: String): String? {
        if (priceInr == null || !priceInr.isFinite() || priceInr <= 0.0) return null
        if (packSizeLabel.isBlank()) return null

        val match = PACK_UNIT_REGEX.find(packSizeLabel) ?: return null
        val count = match.groupValues[1].toDoubleOrNull() ?: return null
        if (!count.isFinite() || count <= 1.0 || count > 5_000.0) return null

        val rawUnit = match.groupValues[2].lowercase(Locale.ROOT)
        val singularUnit = when {
            rawUnit.startsWith("tab") -> "tab"
            rawUnit.startsWith("cap") || rawUnit.startsWith("softgel") -> "cap"
            rawUnit == "ml" -> "ml"
            rawUnit == "gm" || rawUnit == "g" -> "gm"
            rawUnit == "mdi" -> "puff"
            rawUnit.startsWith("sach") -> "sachet"
            rawUnit.startsWith("vial") -> "vial"
            rawUnit.startsWith("amp") -> "amp"
            rawUnit.startsWith("loz") -> "lozenge"
            rawUnit.startsWith("patch") -> "patch"
            else -> return null
        }

        val perUnit = priceInr / count
        if (!perUnit.isFinite() || perUnit < 0.01) return null
        return String.format(Locale.US, "₹%.2f / %s", perUnit, singularUnit)
    }

    /**
     * Classifies release characteristics (Immediate/Standard vs SR/ER/XR vs DR/EC vs DT/MD)
     * from brand name and pack label so modified-release and standard-release brands are never
     * conflated as interchangeable.
     */
    fun classifyReleaseCharacteristic(name: String, packSizeLabel: String): ReleaseInfo {
        val text = "$name $packSizeLabel"
        return when {
            DEPOT_RELEASE_REGEX.containsMatchIn(text) -> ReleaseInfo(
                characteristic = ReleaseCharacteristic.DEPOT_LONG_ACTING,
                shortBadge = "Depot",
                displayLabel = "Depot / Long-Acting"
            )
            EXTENDED_RELEASE_REGEX.containsMatchIn(text) -> {
                val matchedToken = EXTENDED_RELEASE_REGEX.find(text)?.value?.uppercase(Locale.ROOT)
                val badge = when (matchedToken) {
                    "SR", "ER", "XR", "CR", "MR", "PR", "XL", "OD", "TR", "LA" -> matchedToken
                    else -> "SR/ER"
                }
                ReleaseInfo(
                    characteristic = ReleaseCharacteristic.EXTENDED_RELEASE,
                    shortBadge = badge,
                    displayLabel = "Modified Release ($badge)"
                )
            }
            DELAYED_RELEASE_REGEX.containsMatchIn(text) -> ReleaseInfo(
                characteristic = ReleaseCharacteristic.DELAYED_ENTERIC,
                shortBadge = "DR/EC",
                displayLabel = "Delayed / Enteric Coated"
            )
            DISPERSIBLE_RELEASE_REGEX.containsMatchIn(text) -> {
                val matchedToken = DISPERSIBLE_RELEASE_REGEX.find(text)?.value?.uppercase(Locale.ROOT)
                val badge = if (matchedToken in setOf("DT", "MD", "ODT")) matchedToken else "DT/MD"
                ReleaseInfo(
                    characteristic = ReleaseCharacteristic.DISPERSIBLE_FAST,
                    shortBadge = badge,
                    displayLabel = "Dispersible / Fast-Dissolving ($badge)"
                )
            }
            else -> ReleaseInfo(
                characteristic = ReleaseCharacteristic.STANDARD_IMMEDIATE,
                shortBadge = null,
                displayLabel = "Standard Immediate Release"
            )
        }
    }

    /**
     * Evaluates strict interchangeability criteria between a reference monograph drug and
     * a candidate brand: requires matching normalized salt+strength (`compositionKey`),
     * compatible dosage form & route, AND compatible release profile.
     */
    fun classifyAlternativeEquivalence(reference: Drug, candidate: Drug): AlternativeComparisonResult {
        if (reference.compositionKey.isBlank() ||
            candidate.compositionKey.isBlank() ||
            !reference.compositionKey.equals(candidate.compositionKey, ignoreCase = true)
        ) {
            return AlternativeComparisonResult(
                equivalence = AlternativeEquivalence.DIFFERENT_STRENGTH,
                reasonBadge = "Diff Strength",
                isDirectlyInterchangeable = false
            )
        }

        val refForm = classifyDosageForm(reference.name, reference.packSizeLabel)
        val candForm = classifyDosageForm(candidate.name, candidate.packSizeLabel)
        if (refForm.category != candForm.category) {
            return AlternativeComparisonResult(
                equivalence = AlternativeEquivalence.DIFFERENT_FORM_OR_ROUTE,
                reasonBadge = "${candForm.shortLabel} · ${candForm.routeLabel}",
                isDirectlyInterchangeable = false
            )
        }

        val refRelease = classifyReleaseCharacteristic(reference.name, reference.packSizeLabel)
        val candRelease = classifyReleaseCharacteristic(candidate.name, candidate.packSizeLabel)
        if (refRelease.characteristic != candRelease.characteristic) {
            val candLabel = candRelease.shortBadge ?: "Immediate"
            val refLabel = refRelease.shortBadge ?: "Immediate"
            return AlternativeComparisonResult(
                equivalence = AlternativeEquivalence.DIFFERENT_RELEASE,
                reasonBadge = "Release: $candLabel (vs $refLabel)",
                isDirectlyInterchangeable = false
            )
        }

        return AlternativeComparisonResult(
            equivalence = AlternativeEquivalence.SAME_FORM_AND_RELEASE,
            reasonBadge = candRelease.shortBadge ?: candForm.shortLabel,
            isDirectlyInterchangeable = true
        )
    }

    /**
     * Classifies dosage form and route from brand name and pack label so different routes
     * (e.g., oral tablet vs parenteral injection) are never implied to be interchangeable.
     */
    fun classifyDosageForm(name: String, packSizeLabel: String): DosageFormInfo {
        val combined = "$name $packSizeLabel".lowercase(Locale.ROOT)
        return when {
            combined.contains("injection") || combined.contains(" inj") || combined.endsWith("inj") ||
                combined.contains("ampoule") || combined.contains("vial") || combined.contains("infusion") ||
                combined.contains("prefilled syringe") -> DosageFormInfo(
                category = DosageFormCategory.INJECTION,
                shortLabel = "Injection",
                routeLabel = "Parenteral (IM / IV)"
            )
            combined.contains("inhaler") || combined.contains("rotacap") || combined.contains("respule") ||
                combined.contains("mdi") || combined.contains("nebul") || combined.contains("transhaler") -> DosageFormInfo(
                category = DosageFormCategory.INHALATION,
                shortLabel = "Inhalation",
                routeLabel = "Inhalation"
            )
            combined.contains("eye drop") || combined.contains("ophthalmic") || combined.contains("eye ointment") -> DosageFormInfo(
                category = DosageFormCategory.OPHTHALMIC_OTIC,
                shortLabel = "Eye Drops",
                routeLabel = "Ophthalmic"
            )
            combined.contains("ear drop") || combined.contains("otic") -> DosageFormInfo(
                category = DosageFormCategory.OPHTHALMIC_OTIC,
                shortLabel = "Ear Drops",
                routeLabel = "Otic"
            )
            combined.contains("nasal") -> DosageFormInfo(
                category = DosageFormCategory.NASAL,
                shortLabel = "Nasal Spray",
                routeLabel = "Intranasal"
            )
            combined.contains("cream") || combined.contains("ointment") || combined.contains("gel") ||
                combined.contains("lotion") || combined.contains("shampoo") || combined.contains("soap") ||
                combined.contains("powder") || combined.contains("dusting") || combined.contains("patch") ||
                combined.contains("mouthwash") || combined.contains("gargle") -> DosageFormInfo(
                category = DosageFormCategory.TOPICAL,
                shortLabel = when {
                    combined.contains("cream") -> "Cream"
                    combined.contains("ointment") -> "Ointment"
                    combined.contains("gel") -> "Gel"
                    combined.contains("lotion") -> "Lotion"
                    combined.contains("patch") -> "Patch"
                    else -> "Topical"
                },
                routeLabel = "Topical / External"
            )
            combined.contains("syrup") || combined.contains("suspension") || combined.contains("oral solution") ||
                combined.contains("oral drops") || combined.contains("drops") || combined.contains("elixir") ||
                combined.contains("liquid") || combined.contains("sachet") || combined.contains(" ml") -> DosageFormInfo(
                category = DosageFormCategory.ORAL_LIQUID,
                shortLabel = when {
                    combined.contains("syrup") -> "Syrup"
                    combined.contains("suspension") -> "Suspension"
                    combined.contains("drop") -> "Drops"
                    combined.contains("sachet") -> "Sachet"
                    else -> "Oral Liquid"
                },
                routeLabel = "Oral Liquid"
            )
            combined.contains("capsule") || combined.contains(" cap") || combined.endsWith("cap") ||
                combined.contains("softgel") -> DosageFormInfo(
                category = DosageFormCategory.ORAL_CAPSULE,
                shortLabel = "Capsule",
                routeLabel = "Oral (PO)"
            )
            combined.contains("tablet") || combined.contains(" tab") || combined.endsWith("tab") ||
                combined.contains("lozenge") || combined.contains("strip of") -> DosageFormInfo(
                category = DosageFormCategory.ORAL_TABLET,
                shortLabel = if (combined.contains("lozenge")) "Lozenge" else "Tablet",
                routeLabel = "Oral (PO)"
            )
            else -> DosageFormInfo(
                category = DosageFormCategory.OTHER,
                shortLabel = "Formulation",
                routeLabel = "Verify route"
            )
        }
    }
}

enum class DosageFormCategory {
    ORAL_TABLET,
    ORAL_CAPSULE,
    ORAL_LIQUID,
    INJECTION,
    TOPICAL,
    INHALATION,
    OPHTHALMIC_OTIC,
    NASAL,
    OTHER
}

data class DosageFormInfo(
    val category: DosageFormCategory,
    val shortLabel: String,
    val routeLabel: String
)

enum class ReleaseCharacteristic {
    STANDARD_IMMEDIATE,
    EXTENDED_RELEASE,
    DELAYED_ENTERIC,
    DISPERSIBLE_FAST,
    DEPOT_LONG_ACTING
}

data class ReleaseInfo(
    val characteristic: ReleaseCharacteristic,
    val shortBadge: String?,
    val displayLabel: String
)

enum class AlternativeEquivalence {
    SAME_FORM_AND_RELEASE,
    DIFFERENT_RELEASE,
    DIFFERENT_FORM_OR_ROUTE,
    DIFFERENT_STRENGTH
}

data class AlternativeComparisonResult(
    val equivalence: AlternativeEquivalence,
    val reasonBadge: String?,
    val isDirectlyInterchangeable: Boolean
)

object ClinicalFormatters {
    fun formatRupeeMrp(mrp: Double?): String = PriceFormatter.formatInr(mrp)

    fun formatUnitPrice(mrp: Double?, packSize: String): String? =
        ClinicalDisplayFormatter.formatPerUnitPrice(mrp, packSize)

    fun formatSavingsBadge(candidateMrp: Double?, referenceMrp: Double?): String? {
        if (candidateMrp == null || referenceMrp == null) return null
        if (candidateMrp <= 0.0 || referenceMrp <= 0.0 || candidateMrp >= referenceMrp) return null
        val pct = (((referenceMrp - candidateMrp) / referenceMrp) * 100.0).toInt()
        return if (pct >= 5) "Save $pct%" else null
    }
}

