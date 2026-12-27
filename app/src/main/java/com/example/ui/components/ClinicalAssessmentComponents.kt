package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.clinical.BiologicalSex
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.FollowUpAnswer
import com.example.domain.clinical.FollowUpQuestion
import com.example.domain.clinical.FollowUpQuestionKind
import com.example.domain.clinical.safety.DrugClassRegistry
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxTheme

/**
 * Minimal, compact header pill displaying patient safety context (e.g., `Patient` or `42y M · 1 alert`).
 * Fits directly inside the top bar to eliminate full-width stacked summary cards.
 */
@Composable
fun PatientContextPill(
    patientContext: ClinicalPatientContext,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    patientName: String = ""
) {
    val ext = RxTheme.extended
    val cleanName = patientName.trim()
    val hasContext = patientContext.hasAnySafetyContext || cleanName.isNotEmpty()
    val hasSafetyFlags = patientContext.knownAllergies.isNotEmpty() ||
        patientContext.isPregnant ||
        patientContext.hasRenalImpairment ||
        patientContext.chronicComorbidities.isNotEmpty()

    val compactLabel = remember(patientContext, cleanName) {
        if (!hasContext) {
            "Context"
        } else {
            val demo = buildList {
                patientContext.ageYears?.let { add("${it}y") }
                if (patientContext.sex != BiologicalSex.UNSPECIFIED) {
                    add(patientContext.sex.label.first().toString())
                }
            }.joinToString("")
            val flagCount = patientContext.knownAllergies.size +
                patientContext.chronicComorbidities.size +
                (if (patientContext.isPregnant) 1 else 0) +
                (if (patientContext.isLactating) 1 else 0)
            val shortName = if (cleanName.length > 10) "${cleanName.take(9)}…" else cleanName
            when {
                shortName.isNotEmpty() && demo.isNotEmpty() -> "$shortName · $demo"
                shortName.isNotEmpty() && flagCount > 0 -> "$shortName · $flagCount flag${if (flagCount > 1) "s" else ""}"
                shortName.isNotEmpty() -> shortName
                demo.isNotEmpty() && flagCount > 0 -> "$demo · $flagCount flag${if (flagCount > 1) "s" else ""}"
                demo.isNotEmpty() -> demo
                flagCount > 0 -> "$flagCount flag${if (flagCount > 1) "s" else ""}"
                patientContext.temperatureC != null -> "${patientContext.temperatureC}°C"
                patientContext.spo2Percent != null -> "SpO₂ ${patientContext.spo2Percent}%"
                else -> "Context"
            }
        }
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 34.dp)
            .testTag("patient_context_summary_bar"),
        shape = RoundedCornerShape(999.dp),
        color = when {
            hasSafetyFlags -> ext.amberContainer.copy(alpha = 0.72f)
            hasContext -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                hasSafetyFlags -> ext.amberAccent.copy(alpha = 0.45f)
                hasContext -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = "Patient Context",
                tint = if (hasSafetyFlags) ext.amberAccent else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = compactLabel,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = if (hasContext) JetBrainsMonoFamily else null,
                fontWeight = FontWeight.SemiBold,
                color = if (hasSafetyFlags) ext.amberAccent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Single-question compact inline follow-up prompt.
 * Shows only the highest-yield question at a time so Ranked Differentials remain visible right below.
 */
@Composable
fun CompactFollowUpPrompt(
    question: FollowUpQuestion,
    totalRemaining: Int,
    onAnswer: (FollowUpAnswer) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = RxTheme.extended
    val isRedFlag = question.kind == FollowUpQuestionKind.RED_FLAG_SYMPTOM

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RxCorners.Input)
            .background(
                if (isRedFlag) {
                    ext.dangerTint.copy(alpha = 0.48f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
                }
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("followup_question_${question.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (isRedFlag) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                )
                Text(
                    text = if (isRedFlag) "Red-flag check" else "Follow-up",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isRedFlag) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            if (totalRemaining > 1) {
                Text(
                    text = "1 of $totalRemaining",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = ext.inkMuted
                )
            }
        }

        Text(
            text = question.prompt,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { onAnswer(FollowUpAnswer.YES) },
                shape = RxCorners.SmallControl,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(36.dp)
                    .testTag("followup_yes_${question.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (question.kind == FollowUpQuestionKind.VITAL_CHECK) "Add vitals" else "Yes",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            if (question.kind != FollowUpQuestionKind.VITAL_CHECK) {
                Surface(
                    onClick = { onAnswer(FollowUpAnswer.NO) },
                    shape = RxCorners.SmallControl,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(36.dp)
                        .testTag("followup_no_${question.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = ext.inkSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "No",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            TextButton(
                onClick = { onAnswer(FollowUpAnswer.SKIP) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(36.dp)
            ) {
                Text(
                    text = "Skip",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.inkMuted
                )
            }
        }
    }
}

/**
 * Bottom sheet allowing clinicians to enter or edit patient age, sex, weight,
 * pregnancy/lactation flags, chronic comorbidities (including CKD), vitals, and drug allergies.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PatientContextBottomSheet(
    initialContext: ClinicalPatientContext,
    initialPatientName: String = "",
    onSave: (ClinicalPatientContext, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = RxTheme.extended

    var patientNameText by remember(initialPatientName) {
        mutableStateOf(initialPatientName)
    }
    var ageText by remember(initialContext) {
        mutableStateOf(initialContext.ageYears?.toString().orEmpty())
    }
    var selectedSex by remember(initialContext) {
        mutableStateOf(initialContext.sex)
    }
    var weightText by remember(initialContext) {
        mutableStateOf(initialContext.weightKg?.toString().orEmpty())
    }
    var isPregnant by remember(initialContext) {
        mutableStateOf(initialContext.isPregnant)
    }
    var isLactating by remember(initialContext) {
        mutableStateOf(initialContext.isLactating)
    }
    var tempText by remember(initialContext) {
        mutableStateOf(initialContext.temperatureC?.toString().orEmpty())
    }
    var spo2Text by remember(initialContext) {
        mutableStateOf(initialContext.spo2Percent?.toString().orEmpty())
    }
    var hrText by remember(initialContext) {
        mutableStateOf(initialContext.heartRateBpm?.toString().orEmpty())
    }
    var sbpText by remember(initialContext) {
        mutableStateOf(initialContext.systolicBp?.toString().orEmpty())
    }
    var dbpText by remember(initialContext) {
        mutableStateOf(initialContext.diastolicBp?.toString().orEmpty())
    }
    val allergies = remember(initialContext) {
        mutableStateListOf<String>().apply { addAll(initialContext.knownAllergies) }
    }
    val comorbidities = remember(initialContext) {
        mutableStateListOf<String>().apply {
            addAll(initialContext.chronicComorbidities)
            if (initialContext.hasRenalImpairment && none { it.contains("CKD", ignoreCase = true) || it.contains("Renal", ignoreCase = true) }) {
                add("CKD / Renal Disease")
            }
        }
    }
    var customAllergyText by remember { mutableStateOf("") }
    var vitalsExpanded by remember(initialContext) {
        mutableStateOf(initialContext.hasVitalsEntered)
    }

    val parsedAge = ageText.toIntOrNull()
    val isChildFlag = parsedAge != null && parsedAge < 12
    val isElderlyFlag = parsedAge != null && parsedAge >= 65
    val hasRenalFlag = comorbidities.any {
        it.contains("CKD", ignoreCase = true) || it.contains("Renal", ignoreCase = true)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .testTag("patient_context_bottom_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Patient Context",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "OPD identity, risk flags & allergy guardrails",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkMuted
                    )
                }
                TextButton(
                    onClick = {
                        patientNameText = ""
                        ageText = ""
                        selectedSex = BiologicalSex.UNSPECIFIED
                        weightText = ""
                        isPregnant = false
                        isLactating = false
                        tempText = ""
                        spo2Text = ""
                        hrText = ""
                        sbpText = ""
                        dbpText = ""
                        allergies.clear()
                        comorbidities.clear()
                    }
                ) {
                    Text("Reset")
                }
            }

            // Patient Name / OPD ID
            OutlinedTextField(
                value = patientNameText,
                onValueChange = { patientNameText = it },
                label = { Text("Patient Name / OPD ID (optional)") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = ext.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (patientNameText.isNotEmpty()) {
                        IconButton(onClick = { patientNameText = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Clear patient name",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RxCorners.Input,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("context_patient_name_input")
            )

            // Quick Triage Risk Flags (Child, Elderly, Pregnant, Lactating, Renal Caution)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Quick Triage Flags",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.inkSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = isChildFlag,
                        onClick = {
                            ageText = if (isChildFlag) "" else "6"
                        },
                        label = { Text("Child (<12y)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    FilterChip(
                        selected = isElderlyFlag,
                        onClick = {
                            ageText = if (isElderlyFlag) "" else "70"
                        },
                        label = { Text("Elderly (≥65y)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    FilterChip(
                        selected = isPregnant,
                        onClick = {
                            isPregnant = !isPregnant
                            if (isPregnant && selectedSex != BiologicalSex.FEMALE) {
                                selectedSex = BiologicalSex.FEMALE
                            }
                        },
                        label = { Text("Pregnant") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.amberContainer,
                            selectedLabelColor = ext.amberAccent
                        ),
                        modifier = Modifier.testTag("context_pregnant_chip")
                    )
                    FilterChip(
                        selected = isLactating,
                        onClick = { isLactating = !isLactating },
                        label = { Text("Lactating") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.amberContainer,
                            selectedLabelColor = ext.amberAccent
                        )
                    )
                    FilterChip(
                        selected = hasRenalFlag,
                        onClick = {
                            if (hasRenalFlag) {
                                comorbidities.removeAll {
                                    it.contains("CKD", ignoreCase = true) || it.contains("Renal", ignoreCase = true)
                                }
                            } else {
                                comorbidities.add("CKD / Renal Disease")
                            }
                        },
                        label = { Text("Renal Caution") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.amberContainer,
                            selectedLabelColor = ext.amberAccent
                        )
                    )
                }
            }

            // Demographics & Sex
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { ageText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Age (yrs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RxCorners.Input,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("context_age_input")
                )
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                    label = { Text("Weight (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RxCorners.Input,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("context_weight_input")
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(BiologicalSex.MALE, BiologicalSex.FEMALE, BiologicalSex.OTHER).forEach { sexOption ->
                    val isSelected = selectedSex == sexOption
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedSex = if (isSelected) BiologicalSex.UNSPECIFIED else sexOption
                        },
                        label = { Text(sexOption.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            // Chronic Comorbidities
            val otherComorbidities = DrugClassRegistry.COMMON_COMORBIDITIES.filterNot {
                it.contains("CKD", ignoreCase = true) || it.contains("Renal", ignoreCase = true)
            }
            if (otherComorbidities.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Comorbidities",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.inkSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        otherComorbidities.forEach { comorbidity ->
                            val isSelected = comorbidities.any { it.equals(comorbidity, ignoreCase = true) }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) {
                                        comorbidities.removeAll { it.equals(comorbidity, ignoreCase = true) }
                                    } else {
                                        comorbidities.add(comorbidity)
                                    }
                                },
                                label = { Text(comorbidity) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ext.amberContainer,
                                    selectedLabelColor = ext.amberAccent
                                )
                            )
                        }
                    }
                }
            }

            // Known Allergies
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Drug Allergies",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DrugClassRegistry.COMMON_ALLERGIES.forEach { chip ->
                        val isSelected = allergies.any { it.equals(chip, ignoreCase = true) }
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) {
                                    allergies.removeAll { it.equals(chip, ignoreCase = true) }
                                } else {
                                    allergies.add(chip)
                                }
                            },
                            label = { Text(chip) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.dangerTint,
                                selectedLabelColor = MaterialTheme.colorScheme.error
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customAllergyText,
                        onValueChange = { customAllergyText = it },
                        label = { Text("Add specific allergy") },
                        singleLine = true,
                        shape = RxCorners.Input,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val clean = customAllergyText.trim()
                            if (clean.isNotEmpty() && allergies.none { it.equals(clean, ignoreCase = true) }) {
                                allergies.add(clean)
                                customAllergyText = ""
                            }
                        },
                        shape = RxCorners.Input,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add allergy",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add")
                    }
                }

                val customAllergies = allergies.filter { a ->
                    DrugClassRegistry.COMMON_ALLERGIES.none { it.equals(a, ignoreCase = true) }
                }
                if (customAllergies.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        customAllergies.forEach { custom ->
                            FilterChip(
                                selected = true,
                                onClick = { allergies.remove(custom) },
                                label = { Text("$custom ✕") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ext.dangerTint,
                                    selectedLabelColor = MaterialTheme.colorScheme.error
                                )
                            )
                        }
                    }
                }
            }

            // Collapsible Vitals (Optional)
            Surface(
                shape = RxCorners.Input,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vitalsExpanded = !vitalsExpanded }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Vitals (Optional)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = ext.inkSecondary
                        )
                        Icon(
                            imageVector = if (vitalsExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = if (vitalsExpanded) "Collapse vitals" else "Expand vitals",
                            tint = ext.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(visible = vitalsExpanded) {
                        Column(
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = tempText,
                                    onValueChange = { tempText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(4) },
                                    label = { Text("Temp °C") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = spo2Text,
                                    onValueChange = { spo2Text = it.filter { ch -> ch.isDigit() }.take(3) },
                                    label = { Text("SpO₂ %") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = hrText,
                                    onValueChange = { hrText = it.filter { ch -> ch.isDigit() }.take(3) },
                                    label = { Text("Pulse") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = sbpText,
                                    onValueChange = { sbpText = it.filter { ch -> ch.isDigit() }.take(3) },
                                    label = { Text("Systolic BP") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = dbpText,
                                    onValueChange = { dbpText = it.filter { ch -> ch.isDigit() }.take(3) },
                                    label = { Text("Diastolic BP") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = {
                    val hasCkd = comorbidities.any {
                        it.contains("CKD", ignoreCase = true) || it.contains("Renal", ignoreCase = true)
                    }
                    onSave(
                        ClinicalPatientContext(
                            ageYears = ageText.toIntOrNull(),
                            sex = selectedSex,
                            weightKg = weightText.toDoubleOrNull(),
                            isPregnant = isPregnant,
                            isLactating = isLactating,
                            hasRenalImpairment = hasCkd,
                            knownAllergies = allergies.toList(),
                            chronicComorbidities = comorbidities.toList(),
                            temperatureC = tempText.toDoubleOrNull(),
                            spo2Percent = spo2Text.toIntOrNull(),
                            heartRateBpm = hrText.toIntOrNull(),
                            systolicBp = sbpText.toIntOrNull(),
                            diastolicBp = dbpText.toIntOrNull()
                        ),
                        patientNameText.trim()
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_patient_context_button"),
                shape = RxCorners.Input,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = "Apply Context",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
