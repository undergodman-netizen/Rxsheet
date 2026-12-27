package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.clinical.DaycareDrip
import com.example.domain.clinical.GenericSafetyEvaluation
import com.example.domain.clinical.SafetySeverity
import com.example.domain.clinical.StatInjectable
import com.example.domain.clinical.TemplateDrug
import com.example.domain.clinical.engine.DosingQuantityCalculator
import com.example.domain.model.SuggestedGeneric
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxSpacing
import com.example.ui.theme.RxTheme
import java.util.Locale

/**
 * Unified 2-tab navigation shared by both Quick OPD protocols and BODHI disease profiles.
 */
enum class DiseaseViewTab {
    RX_PAD,
    CLINICAL_GUIDE
}

@Composable
fun RxPadTwoTabBar(
    activeTab: DiseaseViewTab,
    onSelectTab: (DiseaseViewTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = RxSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            RxPadTabItem(
                label = stringResource(R.string.rx_pad_tab_rx),
                selected = activeTab == DiseaseViewTab.RX_PAD,
                onClick = { onSelectTab(DiseaseViewTab.RX_PAD) },
                testTag = "disease_tab_rx_pad"
            )
            RxPadTabItem(
                label = stringResource(R.string.rx_pad_tab_guide),
                selected = activeTab == DiseaseViewTab.CLINICAL_GUIDE,
                onClick = { onSelectTab(DiseaseViewTab.CLINICAL_GUIDE) },
                testTag = "disease_tab_clinical_guide"
            )
        }
        HorizontalDivider(thickness = 1.dp, color = colorScheme.outlineVariant)
    }
}

@Composable
private fun RxPadTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended

    Column(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clickable(onClick = onClick)
            .padding(top = 10.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 14.sp
            ),
            color = if (selected) colorScheme.primary else ext.inkSecondary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                .background(if (selected) colorScheme.primary else Color.Transparent)
        )
    }
}

private val RX_BRAND_PREFIX_REGEX = Regex(
    "^(?:Inj\\.|Tab\\.|Cap\\.|Syp\\.|T\\.|Drops|Spray|Gel|Oint\\.|Neb\\.|MW|Lotion|Cream)\\s+",
    RegexOption.IGNORE_CASE
)
private val RX_VOLUME_EXTRACT_REGEX = Regex(
    "\\b(\\d+(?:\\.\\d+)?(?:\\s*[-–]\\s*\\d+(?:\\.\\d+)?)?\\s*(?:mL|ml|cc|L|mg|mcg|g|IU|units))\\b"
)
private val RX_TRAILING_ROUTE_REGEX = Regex(
    "(?:\\s*/\\s*\\d+\\s*mL)?\\s*(?:IM\\s*/\\s*IV|IV\\s*/\\s*IM|IM/|IV/|IV|IM|SC|Steam/Nebulization|Nebulization|Neb\\.?|Infusion)\\s*$",
    RegexOption.IGNORE_CASE
)
private val RX_LEADING_FORM_REGEX = Regex(
    "^(?:Inj\\.|Tab\\.|Cap\\.|Syp\\.|T\\.|Neb\\.|Gargle|MW|Drops|Spray|Cream|Oint\\.|Gel|Lotion|Inh\\.|Sachet)\\s+",
    RegexOption.IGNORE_CASE
)
private val RX_TRAILING_GARGLE_REGEX = Regex(
    "\\s+(?:Gargle|Mouthwash|Oral\\s+Rinse)$",
    RegexOption.IGNORE_CASE
)

@Immutable
data class ClinicRxDisplay(
    val prefix: String,
    val name: String,
    val volumeOrDose: String,
    val routeBadge: String,
    val brandText: String,
    val noteText: String
)

@Immutable
data class OralRxDisplay(
    val prefix: String,
    val name: String,
    val timingCode: String,
    val totalTabletCount: Int?,
    val fallbackDuration: String,
    val scheduleText: String,
    val brandText: String,
    val triggerText: String?,
    val pearlText: String
)

private fun cleanRxBrandList(raw: String, genericName: String): String {
    if (raw.isBlank()) return ""
    val cleaned = raw.split("/", "·")
        .map { it.trim().replace(RX_BRAND_PREFIX_REGEX, "").trim() }
        .filter { it.isNotEmpty() && !it.equals(genericName, ignoreCase = true) }
        .distinct()
    return cleaned.take(2).joinToString(" · ")
}

private fun cleanRxConditionTag(raw: String?): String? {
    val clean = raw?.trim()?.removePrefix("[")?.removeSuffix("]")?.trim()
    return clean?.takeIf { it.isNotEmpty() }
}

private fun cleanRxClinicalPearl(rawNote: String, timing: String): String {
    val note = rawNote.trim()
    if (note.isEmpty()) return ""
    val lower = note.lowercase(Locale.ROOT)
    if (timing == "BF" &&
        (lower == "30m before breakfast" || lower == "30m bf" || lower == "empty stomach" || lower == "before breakfast")
    ) {
        return ""
    }
    if (Regex("^1st[- ]line\\b.*", RegexOption.IGNORE_CASE).matches(lower)) {
        return ""
    }
    return note
}

fun buildInjectableRxDisplay(inj: StatInjectable): ClinicRxDisplay {
    val routeLower = inj.route.lowercase(Locale.ROOT)
    val nameLower = inj.genericName.lowercase(Locale.ROOT)
    val combined = "${inj.tier} $routeLower $nameLower ${inj.dilutionAndRate}".lowercase(Locale.ROOT)
    val isNeb = "neb" in combined || "steam" in combined || "respule" in combined
    val prefix = if (isNeb) "Neb." else "Inj."

    val hasIm = Regex("\\bim\\b").containsMatchIn("$routeLower $nameLower") || "im/" in "$routeLower $nameLower"
    val hasIv = Regex("\\biv\\b").containsMatchIn("$routeLower $nameLower") || "/iv" in "$routeLower $nameLower"
    val hasSc = Regex("\\bsc\\b").containsMatchIn("$routeLower $nameLower")

    val routeBadge = when {
        isNeb -> "Neb"
        hasIm && hasIv -> "IM/IV"
        hasIm -> "IM"
        hasSc -> "SC"
        hasIv -> "IV"
        "im" in combined -> "IM"
        "iv" in combined -> "IV"
        else -> inj.route.trim().take(5).ifBlank { "STAT" }
    }

    val cleanedName = inj.genericName.trim()
        .replace(RX_LEADING_FORM_REGEX, "")
        .replace(RX_TRAILING_ROUTE_REGEX, "")
        .trimEnd('/', ' ', '-')
        .ifBlank { inj.genericName.trim() }

    val volumeSource = inj.dilutionAndRate.ifBlank { inj.dose }
    val extractedVolume = RX_VOLUME_EXTRACT_REGEX.find(volumeSource)?.groupValues?.get(1)
        ?.replace(Regex("\\s+"), " ")
        ?: RX_VOLUME_EXTRACT_REGEX.find(inj.genericName)?.groupValues?.get(1)
            ?.replace(Regex("\\s+"), " ")
        ?: inj.dose.trim().take(12)

    return ClinicRxDisplay(
        prefix = prefix,
        name = cleanedName,
        volumeOrDose = extractedVolume,
        routeBadge = routeBadge,
        brandText = cleanRxBrandList(inj.brandSamples.joinToString("/"), inj.genericName),
        noteText = inj.indication.trim()
    )
}

fun buildDripRxDisplay(drip: DaycareDrip): ClinicRxDisplay {
    val cleanedName = drip.protocolName.trim()
        .replace(RX_LEADING_FORM_REGEX, "")
        .trim()
        .ifBlank { drip.protocolName.trim() }
    val extractedVolume = RX_VOLUME_EXTRACT_REGEX.find(drip.ivFluid)?.groupValues?.get(1)
        ?.replace(Regex("\\s+"), " ")
        ?: drip.ivFluid.trim().take(12)
    return ClinicRxDisplay(
        prefix = "IV",
        name = cleanedName,
        volumeOrDose = extractedVolume,
        routeBadge = "Drip",
        brandText = cleanRxBrandList(drip.additives.joinToString(" / "), drip.protocolName),
        noteText = drip.notes.trim()
    )
}

fun buildOralRxDisplay(med: TemplateDrug): OralRxDisplay {
    val combinedForForm = "${med.formulation} ${med.route} ${med.genericName} ${med.indianShorthand}"
        .lowercase(Locale.ROOT)
    val fullPrefix = DosingQuantityCalculator.resolveFormulationPrefix(
        formulation = med.formulation,
        route = med.route,
        brandName = "${med.genericName} ${med.indianShorthand}"
    )
    val isMouthwash = "mouthwash" in combinedForForm || "oral rinse" in combinedForForm
    val shortPrefix = when (fullPrefix) {
        "Tablet" -> "T."
        "Capsule" -> "Cap."
        "Syrup" -> "Syp."
        "Gargle" -> if (isMouthwash) "MW" else "Gargle"
        "Drops" -> "Drops"
        "Nasal Spray" -> "Spray"
        "Inhaler" -> "Inh."
        "Sachet" -> "Sachet"
        "Cream", "Ointment", "Gel", "Lotion" -> "LA"
        "Neb." -> "Neb."
        "Inj." -> "Inj."
        else -> "T."
    }

    val rawGeneric = med.genericName.trim()
    val cleanGeneric = rawGeneric
        .replace(RX_LEADING_FORM_REGEX, "")
        .let { text ->
            if (fullPrefix == "Gargle") {
                text.replace(RX_TRAILING_GARGLE_REGEX, "").trim()
            } else {
                text
            }
        }
        .ifBlank { rawGeneric }

    val combinedTiming = "${med.timingCode} ${med.indianShorthand}".uppercase(Locale.ROOT)
    val lowerInstr = med.instructions.lowercase(Locale.ROOT)
    val isCountableOral = fullPrefix == "Tablet" || fullPrefix == "Capsule" || fullPrefix == "Sachet"

    // Only oral systemic tabs/caps/sachets/syrups carry AF/BF/HS meal codes (never mouthwashes/topicals)
    val timingCode = when {
        !isCountableOral && fullPrefix != "Syrup" -> ""
        "BF" in combinedTiming || "before breakfast" in lowerInstr || "empty stomach" in lowerInstr || "before food" in lowerInstr -> "BF"
        "AF" in combinedTiming || "after food" in lowerInstr || "after meal" in lowerInstr -> "AF"
        "HS" in combinedTiming || "bedtime" in lowerInstr -> "HS"
        else -> ""
    }

    val numericPattern = DosingQuantityCalculator.resolveNumericPattern(
        frequency = med.frequency,
        timingCode = med.timingCode,
        indianShorthand = med.indianShorthand
    )
    val days = DosingQuantityCalculator.parseDurationDays(med.duration, med.indianShorthand)

    val scheduleText = when {
        !isCountableOral && "QID" in combinedTiming -> "QID"
        !isCountableOral && ("TID" in combinedTiming || "TDS" in combinedTiming) -> "TID"
        !isCountableOral && ("BID" in combinedTiming || "BD" in combinedTiming) -> "BD"
        numericPattern == "Once Weekly" -> "1/wk"
        else -> numericPattern
    }

    val totalTablets: Int? = if (isCountableOral && numericPattern != "SOS" && numericPattern != "STAT") {
        val dosesPerDay = DosingQuantityCalculator.resolveDosesPerDay(numericPattern)
        if (numericPattern == "Once Weekly") {
            (days / 7).coerceAtLeast(1)
        } else {
            (days * dosesPerDay).coerceAtLeast(1)
        }
    } else {
        null
    }

    val fallbackDuration = if (totalTablets == null && days > 0) "${days}d" else ""
    val brandText = cleanRxBrandList(med.brandSampleFull.ifBlank { med.brandName }, med.genericName)
    val triggerText = cleanRxConditionTag(med.conditionalTag)
    val pearlText = cleanRxClinicalPearl(med.clinicalNote.ifBlank { med.clinicalRationale }, timingCode)

    return OralRxDisplay(
        prefix = shortPrefix,
        name = cleanGeneric,
        timingCode = timingCode,
        totalTabletCount = totalTablets,
        fallbackDuration = fallbackDuration,
        scheduleText = scheduleText,
        brandText = brandText,
        triggerText = triggerText,
        pearlText = pearlText
    )
}

@Composable
fun RxPadColumnHeaderRow(
    modifier: Modifier = Modifier
) {
    val ext = RxTheme.extended
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RxSpacing.lg, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.rx_pad_section_take_home),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp
            ),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(24.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.rx_pad_col_qty),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = ext.inkMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(30.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.rx_pad_col_dose),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = ext.inkMuted,
            textAlign = TextAlign.End,
            modifier = Modifier.width(50.dp)
        )
    }
}

@Composable
fun ClinicRxPadRow(
    display: ClinicRxDisplay,
    isInDraft: Boolean,
    testTag: String,
    onInspect: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended

    val titleLine = remember(display.prefix, display.name, colorScheme.onSurface, ext.inkMuted) {
        buildAnnotatedString {
            if (display.prefix.isNotBlank()) {
                withStyle(
                    SpanStyle(
                        color = ext.inkMuted,
                        fontWeight = FontWeight.SemiBold
                    )
                ) {
                    append(display.prefix)
                    append(" ")
                }
            }
            withStyle(
                SpanStyle(
                    color = colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )
            ) {
                append(display.name)
            }
        }
    }

    val subtitleText = remember(display.brandText, display.noteText) {
        listOf(display.brandText, display.noteText)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
    }

    val rowModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 54.dp)
        .let { base -> if (onInspect != null) base.clickable(onClick = onInspect) else base }
        .padding(horizontal = RxSpacing.lg, vertical = 11.dp)
        .testTag(testTag)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isInDraft) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primary)
                    )
                }
                Text(
                    text = titleLine,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (subtitleText.isNotBlank()) {
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (display.volumeOrDose.isNotBlank()) {
            Text(
                text = display.volumeOrDose,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Medium
                ),
                color = ext.inkSecondary,
                maxLines = 1,
                textAlign = TextAlign.End
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        if (display.routeBadge.isNotBlank()) {
            Text(
                text = display.routeBadge,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorScheme.primary,
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.width(44.dp)
            )
        }
    }
}

@Composable
fun OralRxPadRow(
    med: TemplateDrug,
    isInDraft: Boolean,
    isOptional: Boolean,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val display = remember(med) { buildOralRxDisplay(med) }

    val primaryTextColor = if (isOptional) {
        colorScheme.onSurface.copy(alpha = 0.88f)
    } else {
        colorScheme.onSurface
    }

    val titleLine = remember(display.prefix, display.name, primaryTextColor, ext.inkMuted) {
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = ext.inkMuted,
                    fontWeight = FontWeight.SemiBold
                )
            ) {
                append(display.prefix)
                append(" ")
            }
            withStyle(
                SpanStyle(
                    color = primaryTextColor,
                    fontWeight = FontWeight.Medium
                )
            ) {
                append(display.name)
            }
        }
    }

    val subtitleLine = remember(
        display.brandText,
        display.triggerText,
        display.pearlText,
        ext.inkSecondary,
        ext.inkMuted,
        ext.amberAccent
    ) {
        buildAnnotatedString {
            if (display.brandText.isNotBlank()) {
                withStyle(SpanStyle(color = ext.inkSecondary)) {
                    append(display.brandText)
                }
            }
            if (!display.triggerText.isNullOrBlank()) {
                if (length > 0) {
                    withStyle(SpanStyle(color = ext.inkMuted)) { append(" · ") }
                }
                withStyle(SpanStyle(color = ext.amberAccent.copy(alpha = 0.9f), fontWeight = FontWeight.Medium)) {
                    append(display.triggerText)
                }
            }
            if (display.pearlText.isNotBlank()) {
                if (length > 0) {
                    withStyle(SpanStyle(color = ext.inkMuted)) { append(" · ") }
                }
                withStyle(SpanStyle(color = ext.inkMuted)) {
                    append(display.pearlText)
                }
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onInspect)
            .padding(horizontal = RxSpacing.lg, vertical = 11.dp)
            .testTag("regimen_drug_${med.genericName}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Col 1: Generic name + muted brands & concise clinical cue
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = titleLine,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitleLine.isNotEmpty()) {
                Text(
                    text = subtitleLine,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Col 2: Meal timing (AF / BF / HS)
        Text(
            text = display.timingCode,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp
            ),
            color = ext.inkMuted,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(24.dp)
        )

        Spacer(modifier = Modifier.width(6.dp))

        // Col 3: Circled total tablet count (or clean duration for liquids/gargles/topicals)
        Box(
            modifier = Modifier.width(30.dp),
            contentAlignment = Alignment.Center
        ) {
            val count = display.totalTabletCount
            if (count != null) {
                Surface(
                    shape = CircleShape,
                    color = if (isInDraft) colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isInDraft) colorScheme.primary.copy(alpha = 0.7f) else colorScheme.outline
                    ),
                    modifier = Modifier.size(if (count >= 100) 28.dp else 25.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (count >= 100) 9.5.sp else 11.sp
                            ),
                            color = if (isInDraft) colorScheme.primary else colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            } else if (display.fallbackDuration.isNotBlank()) {
                Text(
                    text = display.fallbackDuration,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp
                    ),
                    color = ext.inkMuted,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Col 4: Regimen schedule (1-0-1, 1-1-1, 1-0-0, QID)
        Text(
            text = display.scheduleText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            ),
            color = primaryTextColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(50.dp)
        )
    }
}

/**
 * Clean Rx Pad row for BODHI [SuggestedGeneric] entries — shares the exact flat editorial
 * rhythm of [OralRxPadRow] without dark cards, noisy badges, or truncated drug names.
 */
@Composable
fun BodhiRegimenRxRow(
    generic: SuggestedGeneric,
    isInDraft: Boolean,
    safetyEvaluation: GenericSafetyEvaluation?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val isContraindicated = safetyEvaluation?.severity == SafetySeverity.CONTRAINDICATION
    val shortLine = remember(generic.therapyLine) {
        when {
            generic.therapyLine.contains("First", ignoreCase = true) -> "1st line"
            generic.therapyLine.contains("Second", ignoreCase = true) -> "2nd line"
            generic.therapyLine.contains("Support", ignoreCase = true) -> "Supportive"
            generic.therapyLine.contains("Adjunct", ignoreCase = true) -> "Adjunct"
            else -> generic.therapyLine.trim()
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .background(
                when {
                    isContraindicated -> ext.dangerTint.copy(alpha = 0.16f)
                    safetyEvaluation != null -> ext.amberContainer.copy(alpha = 0.14f)
                    else -> colorScheme.surface
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = RxSpacing.lg, vertical = 12.dp)
            .testTag("generic_card_${generic.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isInDraft) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primary)
                    )
                }
                Text(
                    text = generic.genericName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 20.sp
                    ),
                    color = colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (generic.dosageNote.isNotBlank()) {
                Text(
                    text = generic.dosageNote,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    ),
                    color = ext.inkSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (safetyEvaluation != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = if (isContraindicated) colorScheme.error else ext.amberAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isContraindicated) {
                            "Avoid for active patient — tap for safe swap"
                        } else {
                            "Caution for active patient — tap for details"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (isContraindicated) colorScheme.error else ext.amberAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (shortLine.isNotBlank()) {
                Text(
                    text = shortLine,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = if (shortLine == "1st line") colorScheme.primary else ext.inkMuted,
                    maxLines = 1
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = ext.inkMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Calm editorial section block shared by both Clinical Guide tabs.
 */
@Composable
fun ClinicalGuideEditorialSection(
    title: String,
    modifier: Modifier = Modifier,
    titleColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RxSpacing.lg, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp
            ),
            color = titleColor
        )
        content()
    }
}

@Composable
fun ClinicalGuideBulletItem(
    text: String,
    modifier: Modifier = Modifier,
    dotColor: Color = RxTheme.extended.inkMuted,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(4.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.5.sp,
                lineHeight = 20.sp
            ),
            color = textColor,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun ClinicalGuideKeyValueLine(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val line = remember(label, value) {
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                append("$label: ")
            }
            append(value)
        }
    }
    Text(
        text = line,
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 13.5.sp,
            lineHeight = 20.sp
        ),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun ClinicalGuideAlertStrip(
    title: String,
    body: String,
    isCritical: Boolean,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ext = RxTheme.extended
    val accent = if (isCritical) colorScheme.error else ext.amberAccent
    val bg = if (isCritical) ext.dangerTint.copy(alpha = 0.25f) else ext.warningContainer.copy(alpha = 0.28f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(bg)
            .padding(horizontal = RxSpacing.lg, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = accent
            )
        }
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.5.sp,
                lineHeight = 20.sp
            ),
            color = colorScheme.onSurface
        )
    }
}
