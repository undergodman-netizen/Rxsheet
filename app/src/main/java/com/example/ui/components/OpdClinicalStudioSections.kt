package com.example.ui.components

import java.util.Locale
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Delete

import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.example.R
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.DosingPresets
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.clinical.PrescriptionItem
import com.example.domain.clinical.TemplateDrug
import com.example.domain.clinical.engine.DosingQuantityCalculator
import com.example.ui.designsystem.RxBottomSheet
import com.example.ui.designsystem.RxGlassCard
import com.example.ui.designsystem.RxStatusBadge
import com.example.ui.designsystem.RxStatusTone
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RxCorners
import com.example.ui.theme.RxTheme

private val QUICK_SCHEDULES get() = DosingPresets.QUICK_SCHEDULES
private val QUICK_DURATION_DAYS get() = DosingPresets.QUICK_DURATION_DAYS

enum class ClinicalHubTab(val label: String) {
    TRIAGE("Triage"),
    LABS("Labs"),
    SAFETY("Safety"),
    ADVICE("Advice"),
    ESCALATION("Escalation")
}

/**
 * 1. Ultra-Minimal Top Diagnosis Bar:
 * Keeps Diagnosis Name, ICD-10 badge, Confirmed pill, and Switch action in a single crisp row
 * so the Prescription Pad starts immediately at the top of the screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompactDiagnosisTopStrip(
    draft: OpdPrescriptionDraft,
    onToggleDiagnosisConfirmed: () -> Unit,
    onSwitchDiagnosis: (() -> Unit)?,
    onStartAddAnotherDiagnosis: (() -> Unit)?,
    onRemoveAdditionalDiagnosis: ((Long) -> Unit)?,
    modifier: Modifier = Modifier,
    clinicalRefBadgeCount: Int = 0,
    onOpenClinicalReference: (() -> Unit)? = null
) {
    val ext = RxTheme.extended
    val glass = RxTheme.glass

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(glass.elevatedSurface)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("diagnosis_confirmation_card"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (draft.icd10Code.isNotBlank()) {
                    RxStatusBadge(
                        text = draft.icd10Code,
                        tone = RxStatusTone.PRIMARY,
                        monospace = true
                    )
                }
                Text(
                    text = draft.conditionName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onToggleDiagnosisConfirmed,
                    shape = RoundedCornerShape(999.dp),
                    color = if (draft.isDiagnosisConfirmed) ext.verifiedMint else ext.amberContainer,
                    border = BorderStroke(
                        1.dp,
                        if (draft.isDiagnosisConfirmed) ext.successBorder else ext.warningBorder
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_diagnosis_confirmed_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (draft.isDiagnosisConfirmed) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = ext.verifiedGreen,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = if (draft.isDiagnosisConfirmed) "Dx OK" else "Confirm",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (draft.isDiagnosisConfirmed) ext.verifiedGreen else ext.amberAccent
                        )
                    }
                }

                if (onOpenClinicalReference != null) {
                    Surface(
                        onClick = onOpenClinicalReference,
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("rx_clinical_ref_button")
                    ) {
                        Text(
                            text = if (clinicalRefBadgeCount > 0) {
                                "${stringResource(R.string.action_clinical_reference)} ($clinicalRefBadgeCount)"
                            } else {
                                stringResource(R.string.action_clinical_reference)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                if (onSwitchDiagnosis != null) {
                    Surface(
                        onClick = onSwitchDiagnosis,
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("rx_switch_diagnosis_button")
                    ) {
                        Text(
                            text = "Switch",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                } else if (onStartAddAnotherDiagnosis != null) {
                    TextButton(
                        onClick = onStartAddAnotherDiagnosis,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(32.dp)
                            .testTag("rx_add_co_diagnosis_button")
                    ) {
                        Text("+ Co-Dx", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (draft.additionalDiagnoses.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                draft.additionalDiagnoses.forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "+ ${entry.conditionName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (onRemoveAdditionalDiagnosis != null) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove ${entry.conditionName}",
                                    tint = ext.inkMuted,
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clickable { onRemoveAdditionalDiagnosis(entry.conditionId) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 2. Compact Parenteral / Stat Injections, Drips & Clinic Nebs Strip:
 * Always accessible at the top of the Prescription Pad; stays a 1-line slim banner when collapsed
 * and expands smoothly to show 1-tap toggle rows for Stat Inj, Daycare Drips & Nebs.
 */
@Composable
fun CompactInjectablesPadStrip(
    draft: OpdPrescriptionDraft,
    onToggleStatInjectable: (String) -> Unit,
    onToggleDaycareDrip: (String) -> Unit,
    onToggleClinicProcedure: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = RxTheme.extended
    val hasItems = draft.statInjectables.isNotEmpty() ||
        draft.daycareDrips.isNotEmpty() ||
        draft.clinicProcedures.isNotEmpty()
    val hasGuidance = draft.shortCourseParenteralSwitch.isNotEmpty() ||
        draft.patientExpectationSafeOption.isNotBlank() ||
        draft.injectableTrapsToAvoid.isNotEmpty()

    if (!hasItems && !hasGuidance && draft.injectableNeed.isBlank()) return

    val needLower = draft.injectableNeed.lowercase()
    val isIndicated = "indicated" in needLower && "not" !in needLower
    val isOptional = "optional" in needLower || "if severe" in needLower || "conditional" in needLower
    val selectedCount = draft.selectedStatInjectableIds.size +
        draft.selectedDaycareDripIds.size +
        draft.selectedClinicProcedures.size

    // Auto-open ONLY when stat injectables/nebs are actually indicated or already selected;
    // otherwise stays a ultra-slim 1-line strip right above Rx so oral drugs dominate the screen!
    var expanded by rememberSaveable(draft.conditionName) {
        mutableStateOf(isIndicated || selectedCount > 0)
    }

    val totalAvailable = draft.statInjectables.size + draft.daycareDrips.size + draft.clinicProcedures.size

    Surface(
        shape = RxCorners.Card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selectedCount > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .animateContentSize(animationSpec = tween(220))
            .testTag("top_injectables_daycare_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = when {
                            selectedCount > 0 || isIndicated -> MaterialTheme.colorScheme.primaryContainer
                            isOptional -> ext.amberContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Text(
                            text = "STAT / INJ",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                selectedCount > 0 || isIndicated -> MaterialTheme.colorScheme.primary
                                isOptional -> ext.amberAccent
                                else -> ext.inkMuted
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Text(
                        text = buildString {
                            if (selectedCount > 0) {
                                append("$selectedCount active")
                            } else if (totalAvailable > 0) {
                                append("$totalAvailable available")
                            }
                            if (draft.injectableNeed.isNotBlank()) {
                                if (isNotEmpty()) append(" · ")
                                append(draft.injectableNeed)
                            }
                        }.ifBlank { "Injectables & Daycare" },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = when {
                            isIndicated -> MaterialTheme.colorScheme.error
                            isOptional -> ext.amberAccent
                            else -> ext.inkSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Toggle stat injectables",
                    tint = ext.inkMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    draft.statInjectables.forEach { inj ->
                        val isSelected = inj.id in draft.selectedStatInjectableIds
                        val brand = inj.primaryBrandSample
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleStatInjectable(inj.id) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clickable { onToggleStatInjectable(inj.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { onToggleStatInjectable(inj.id) },
                                    colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Inj. $brand (${inj.genericName})",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = inj.dose.ifBlank { "STAT" },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                val adminLine = listOfNotNull(
                                    inj.route.takeIf { it.isNotBlank() },
                                    inj.dilutionAndRate.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                if (adminLine.isNotBlank()) {
                                    Text(
                                        text = adminLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (inj.indication.isNotBlank()) {
                                    Text(
                                        text = inj.indication,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.inkMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }

                    draft.daycareDrips.forEach { drip ->
                        val isSelected = drip.id in draft.selectedDaycareDripIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleDaycareDrip(drip.id) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { onToggleDaycareDrip(drip.id) },
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Drip: ${drip.protocolName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val addText = if (drip.additives.isNotEmpty()) " + ${drip.additives.joinToString(", ")}" else ""
                                Text(
                                    text = "${drip.ivFluid}$addText",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }

                    draft.clinicProcedures.forEach { proc ->
                        val isSelected = proc in draft.selectedClinicProcedures
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleClinicProcedure(proc) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { onToggleClinicProcedure(proc) },
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = proc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }

                    if (draft.patientExpectationSafeOption.isNotBlank() || draft.shortCourseParenteralSwitch.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            draft.shortCourseParenteralSwitch.forEach { line ->
                                Text(
                                    text = "Switch: $line",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.inkSecondary
                                )
                            }
                            if (draft.patientExpectationSafeOption.isNotBlank()) {
                                Text(
                                    text = draft.patientExpectationSafeOption,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.inkMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 3. Unified Printable-Style Prescription Pad:
 * Renders Checked Active Rx Medications as crisp 2-line Neo-Glass RxItemCards with zero inline
 * editor clutter. Tapping any row opens [EditRxItemBottomSheet] for dosing, brand swap, or removal.
 */
@Composable
fun UnifiedPrescriptionPadSurface(
    draft: OpdPrescriptionDraft,
    onAddDrugClick: () -> Unit,
    onSelectItemForEdit: (PrescriptionItem) -> Unit,
    onPromoteConditionalDrug: (TemplateDrug) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = RxTheme.extended

    RxGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Prescription Pad Header: "℞ Prescription (N)" + "+ Add Drug"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "℞",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Active Prescription (${draft.items.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    onClick = onAddDrugClick,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("add_custom_medicine_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Add Drug",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Active Stat Injections, Daycare Drips & Clinic Nebs echoed right at top of Rx Pad
            val activeInjs = draft.statInjectables.filter { it.id in draft.selectedStatInjectableIds }
            val activeDrips = draft.daycareDrips.filter { it.id in draft.selectedDaycareDripIds }
            val activeProcs = draft.selectedClinicProcedures
            if (activeInjs.isNotEmpty() || activeDrips.isNotEmpty() || activeProcs.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    activeInjs.forEach { inj ->
                        Text(
                            text = "STAT  Inj. ${inj.primaryBrandSample} — ${inj.dose} ${inj.route}".trim(),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    activeDrips.forEach { drip ->
                        Text(
                            text = "DRIP  ${drip.protocolName} (${drip.ivFluid})",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    activeProcs.forEach { proc ->
                        Text(
                            text = "PROC  $proc",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            if (draft.items.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "No medicines on prescription pad",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap an optional medicine below or Add Drug from 246k+ brands.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkMuted
                    )
                }
            } else {
                draft.items.forEachIndexed { idx, item ->
                    RxItemCard(
                        index = idx + 1,
                        item = item,
                        onClick = { onSelectItemForEdit(item) }
                    )
                    if (idx < draft.items.lastIndex || draft.conditionalDrugs.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    }
                }
            }

            // Compact Optional / Conditional Protocol Drugs directly beneath Active Rx
            if (draft.conditionalDrugs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "OPTIONAL ADD-ONS (${draft.conditionalDrugs.size})",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = ext.inkMuted
                    )
                    Text(
                        text = "Tap + to include",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkMuted
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                draft.conditionalDrugs.forEachIndexed { idx, drug ->
                    CompactOptionalDrugRow(
                        drug = drug,
                        onPromote = { onPromoteConditionalDrug(drug) }
                    )
                    if (idx < draft.conditionalDrugs.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

/**
 * Clean 2-Line Printable-Style Rx Item Card.
 * Line 1: `1. Tab. Augmentin 625 Duo` (+ warning indicator if placeholders need clinician verification)
 * Line 2: `1-0-1 · 5 days · After food` (+ compact quantity badge)
 * Tapping anywhere opens [EditRxItemBottomSheet].
 */
@Composable
private fun RxItemCard(
    index: Int,
    item: PrescriptionItem,
    onClick: () -> Unit
) {
    val ext = RxTheme.extended
    val hasPlaceholders = item.hasUnverifiedPlaceholders

    val compactTitle = remember(item.formulation, item.route, item.brandName) {
        DosingQuantityCalculator.formatCompactFormulationAndBrand(
            formulation = item.formulation,
            route = item.route,
            brandName = item.brandName
        )
    }
    val compactBadge = remember(item) {
        DosingQuantityCalculator.formatCompactRxBadge(item)
    }
    val scheduleLine = remember(item.frequency, item.duration, item.instructions) {
        listOf(
            item.frequency.trim(),
            item.duration.trim(),
            item.instructions.trim()
        ).filter { it.isNotBlank() }.joinToString(" · ")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .background(
                if (hasPlaceholders) {
                    ext.amberContainer.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                }
            )
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("prescription_item_card_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "$index.",
            style = MaterialTheme.typography.titleSmall,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = compactTitle,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = scheduleLine.ifBlank { item.genericName },
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (hasPlaceholders) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = "Verify dose required",
                tint = ext.amberAccent,
                modifier = Modifier.size(18.dp)
            )
        }

        RxStatusBadge(
            text = compactBadge,
            tone = RxStatusTone.PRIMARY,
            monospace = true
        )

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Edit dosing",
            tint = ext.inkMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}



/**
 * Inside-View Clinical Reference Sheet housing Stat Injectables/Daycare Drips/Nebs
 * and the 5-tab Clinical Intelligence Hub (Triage, Labs, Safety Swaps, Advice, Escalation)
 * so the main OPD Prescription Pad stays clean and uncluttered.
 */
@Composable
fun ClinicalReferenceBottomSheet(
    draft: OpdPrescriptionDraft,
    patientContext: ClinicalPatientContext,
    newLabInput: String,
    onNewLabInputChanged: (String) -> Unit,
    onToggleStatInjectable: (String) -> Unit,
    onToggleDaycareDrip: (String) -> Unit,
    onToggleClinicProcedure: (String) -> Unit,
    onToggleInvestigationChip: (String) -> Unit,
    onAddCustomInvestigation: () -> Unit,
    onUpdateFollowUpPlan: (String) -> Unit,
    onUpdateClinicianNotes: (String) -> Unit,
    onDismiss: () -> Unit
) {
    RxBottomSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.clinical_reference_sheet_title),
        subtitle = draft.conditionName
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .testTag("clinical_reference_sheet"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactInjectablesPadStrip(
                draft = draft,
                onToggleStatInjectable = onToggleStatInjectable,
                onToggleDaycareDrip = onToggleDaycareDrip,
                onToggleClinicProcedure = onToggleClinicProcedure
            )

            AnimatedClinicalIntelligenceHub(
                draft = draft,
                patientContext = patientContext,
                newLabInput = newLabInput,
                onNewLabInputChanged = onNewLabInputChanged,
                onToggleInvestigationChip = onToggleInvestigationChip,
                onAddCustomInvestigation = onAddCustomInvestigation,
                onUpdateFollowUpPlan = onUpdateFollowUpPlan,
                onUpdateClinicianNotes = onUpdateClinicianNotes
            )
        }
    }
}

@Composable
private fun CompactOptionalDrugRow(
    drug: TemplateDrug,
    onPromote: () -> Unit
) {
    val ext = RxTheme.extended
    var peekInfo by remember { mutableStateOf(false) }

    val previewItem = remember(drug) {
        PrescriptionItem(
            id = "preview",
            genericName = drug.genericName,
            brandName = drug.brandName,
            composition = drug.genericName,
            formulation = drug.formulation,
            layer = drug.layer,
            doseStrength = drug.doseStrength,
            route = drug.route,
            frequency = drug.frequency,
            duration = drug.duration,
            instructions = drug.instructions,
            therapyRole = drug.therapyRole,
            indianShorthand = drug.indianShorthand,
            timingCode = drug.timingCode
        )
    }
    val compactTitle = remember(drug) {
        DosingQuantityCalculator.formatCompactFormulationAndBrand(
            formulation = drug.formulation,
            route = drug.route,
            brandName = drug.brandName
        )
    }
    val compactBadge = remember(previewItem) {
        DosingQuantityCalculator.formatCompactRxBadge(previewItem)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { peekInfo = !peekInfo }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Surface(
                onClick = onPromote,
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add ${drug.brandName}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Add",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = compactTitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!drug.conditionalTag.isNullOrBlank()) {
                    Text(
                        text = drug.conditionalTag.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.5.sp,
                        color = ext.amberAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = compactBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    letterSpacing = (-0.2).sp,
                    fontFamily = JetBrainsMonoFamily,
                    color = ext.inkSecondary,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        AnimatedVisibility(visible = peekInfo) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp, end = 12.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${drug.genericName} (${drug.doseStrength}) · ${drug.layer}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = ext.inkSecondary
                )
                if (drug.clinicalRationale.isNotBlank()) {
                    Text(
                        text = drug.clinicalRationale,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkMuted
                    )
                }
            }
        }
    }
}



/**
 * 4. Animated On-Demand Clinical Intelligence Hub Tucked Below the Drugs:
 * Keeps Triage & Clinical Summary inline below the drugs while cleanly animating
 * Labs, Safety Swaps/FDCs, Advice/Red Flags/Follow-Up, and Escalation Ladder on demand.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimatedClinicalIntelligenceHub(
    draft: OpdPrescriptionDraft,
    patientContext: ClinicalPatientContext,
    newLabInput: String,
    onNewLabInputChanged: (String) -> Unit,
    onToggleInvestigationChip: (String) -> Unit,
    onAddCustomInvestigation: () -> Unit,
    onUpdateFollowUpPlan: (String) -> Unit,
    onUpdateClinicianNotes: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = RxTheme.extended
    var activeTab by rememberSaveable(draft.conditionName) { mutableStateOf(ClinicalHubTab.TRIAGE) }
    var isContentOpen by rememberSaveable(draft.conditionName) { mutableStateOf(true) }

    val hasSafetyAlertContext = remember(draft.safetySwaps, patientContext) {
        val swaps = draft.safetySwaps ?: return@remember false
        (patientContext.isPregnant && swaps.pregnancy.isNotBlank()) ||
            ((patientContext.hasRenalImpairment || (patientContext.ageYears ?: 0) >= 65) && swaps.ckdElderly.isNotBlank()) ||
            (patientContext.knownAllergies.isNotEmpty() && swaps.drugAllergy.isNotBlank())
    }

    Surface(
        shape = RxCorners.Card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .animateContentSize(animationSpec = tween(220))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sleek Horizontal Animated Pill Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClinicalHubTab.entries.forEach { tab ->
                    val selected = isContentOpen && activeTab == tab
                    val bg by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else if (tab == ClinicalHubTab.SAFETY && hasSafetyAlertContext) {
                            ext.amberContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        },
                        animationSpec = tween(180),
                        label = "hub_tab_bg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else if (tab == ClinicalHubTab.SAFETY && hasSafetyAlertContext) {
                            ext.amberAccent
                        } else {
                            ext.inkSecondary
                        },
                        animationSpec = tween(180),
                        label = "hub_tab_fg"
                    )

                    val badgeText = when (tab) {
                        ClinicalHubTab.TRIAGE -> "Triage & Pearl"
                        ClinicalHubTab.LABS -> "Labs (${draft.investigations.size})"
                        ClinicalHubTab.SAFETY -> if (hasSafetyAlertContext) "Safety !" else "Safety"
                        ClinicalHubTab.ADVICE -> "Advice & F/U"
                        ClinicalHubTab.ESCALATION -> "Escalation (${draft.escalationLadder.size})"
                    }

                    Surface(
                        onClick = {
                            if (activeTab == tab && isContentOpen) {
                                isContentOpen = false
                            } else {
                                activeTab = tab
                                isContentOpen = true
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = bg,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.testTag("clinical_hub_tab_${tab.name.lowercase()}")
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = fg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isContentOpen,
                enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                        },
                        label = "clinical_hub_content"
                    ) { tab ->
                        when (tab) {
                            ClinicalHubTab.TRIAGE -> TriageAndSummaryHubPanel(draft = draft)
                            ClinicalHubTab.LABS -> LabsHubPanel(
                                draft = draft,
                                newLabInput = newLabInput,
                                onNewLabInputChanged = onNewLabInputChanged,
                                onToggleInvestigationChip = onToggleInvestigationChip,
                                onAddCustomInvestigation = onAddCustomInvestigation
                            )
                            ClinicalHubTab.SAFETY -> SafetySwapsAndFdcsHubPanel(
                                draft = draft,
                                patientContext = patientContext
                            )
                            ClinicalHubTab.ADVICE -> AdviceAndFollowUpHubPanel(
                                draft = draft,
                                onUpdateFollowUpPlan = onUpdateFollowUpPlan,
                                onUpdateClinicianNotes = onUpdateClinicianNotes
                            )
                            ClinicalHubTab.ESCALATION -> EscalationHubPanel(draft = draft)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TriageAndSummaryHubPanel(draft: OpdPrescriptionDraft) {
    val ext = RxTheme.extended
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (draft.clinicalSummary.isNotBlank()) {
            Surface(
                shape = RxCorners.SmallControl,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = draft.clinicalSummary,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
        if (draft.presentingSymptomsSummary.isNotBlank()) {
            Text(
                text = "Symptoms: ${draft.presentingSymptomsSummary}",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary
            )
        }
        if (draft.triageVitals.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                draft.triageVitals.forEach { vital ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = vital,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
        if (draft.historyScreen.isNotEmpty()) {
            Text(
                text = "History Screen: ${draft.historyScreen.joinToString(" • ")}",
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkSecondary
            )
        }
        if (draft.differentialDiagnoses.isNotEmpty()) {
            Text(
                text = "Rule Out D/D: ${draft.differentialDiagnoses.joinToString(" • ")}",
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkMuted
            )
        }
        if (draft.clinicalSummary.isBlank() &&
            draft.presentingSymptomsSummary.isBlank() &&
            draft.triageVitals.isEmpty() &&
            draft.historyScreen.isEmpty() &&
            draft.differentialDiagnoses.isEmpty()
        ) {
            Text(
                text = "Custom OPD consultation — tap + Add Drug or switch condition above.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkMuted
            )
        }
    }
}

@Composable
private fun LabsHubPanel(
    draft: OpdPrescriptionDraft,
    newLabInput: String,
    onNewLabInputChanged: (String) -> Unit,
    onToggleInvestigationChip: (String) -> Unit,
    onAddCustomInvestigation: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (draft.pointOfCareTests.isNotEmpty()) {
            InvestigationTierBlock(
                tierTitle = "Point-of-Care / Bedside",
                labs = draft.pointOfCareTests,
                selectedLabs = draft.investigations,
                onToggleLab = onToggleInvestigationChip
            )
        }
        if (draft.immediateInvestigations.isNotEmpty()) {
            InvestigationTierBlock(
                tierTitle = "Immediate / Day 1 (If Severe)",
                labs = draft.immediateInvestigations,
                selectedLabs = draft.investigations,
                onToggleLab = onToggleInvestigationChip
            )
        }
        if (draft.persistentInvestigations.isNotEmpty()) {
            InvestigationTierBlock(
                tierTitle = "If Persistent > 48–72 Hours",
                labs = draft.persistentInvestigations,
                selectedLabs = draft.investigations,
                onToggleLab = onToggleInvestigationChip
            )
        }
        val knownProtocol = (draft.pointOfCareTests + draft.immediateInvestigations + draft.persistentInvestigations)
        val extraLabs = draft.investigations.filterNot { lab ->
            knownProtocol.any { it.equals(lab, ignoreCase = true) }
        }
        if (extraLabs.isNotEmpty()) {
            InvestigationTierBlock(
                tierTitle = "Selected / Custom Labs",
                labs = extraLabs,
                selectedLabs = draft.investigations,
                onToggleLab = onToggleInvestigationChip
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newLabInput,
                onValueChange = onNewLabInputChanged,
                placeholder = { Text("Add custom lab…") },
                singleLine = true,
                shape = RxCorners.Input,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onAddCustomInvestigation,
                shape = RxCorners.Input,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Add")
            }
        }
    }
}

@Composable
private fun SafetySwapsAndFdcsHubPanel(
    draft: OpdPrescriptionDraft,
    patientContext: ClinicalPatientContext
) {
    val ext = RxTheme.extended
    val swaps = draft.safetySwaps
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (swaps != null && swaps.hasAnyContent) {
            val rows = buildList {
                if (swaps.pregnancy.isNotBlank()) add(Triple("Pregnancy", swaps.pregnancy, patientContext.isPregnant))
                if (swaps.ckdElderly.isNotBlank()) {
                    add(Triple("CKD / Elderly", swaps.ckdElderly, patientContext.hasRenalImpairment || (patientContext.ageYears ?: 0) >= 65))
                }
                if (swaps.hepaticImpairment.isNotBlank()) add(Triple("Hepatic", swaps.hepaticImpairment, false))
                if (swaps.gastritisPud.isNotBlank()) add(Triple("Gastritis / PUD", swaps.gastritisPud, false))
                if (swaps.drugAllergy.isNotBlank()) add(Triple("Allergy Swap", swaps.drugAllergy, patientContext.knownAllergies.isNotEmpty()))
            }
            rows.forEach { (label, text, highlighted) ->
                Surface(
                    shape = RxCorners.SmallControl,
                    color = if (highlighted) ext.amberContainer.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (highlighted) ext.amberAccent else MaterialTheme.colorScheme.primary
                        )
                        Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        if (draft.irrationalFdcsToAvoid.isNotEmpty()) {
            Surface(
                shape = RxCorners.SmallControl,
                color = ext.dangerTint.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Irrational FDCs / Traps to Avoid",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    draft.irrationalFdcsToAvoid.forEach { fdc ->
                        Text(text = "✕ $fdc", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        if (draft.injectableTrapsToAvoid.isNotEmpty()) {
            Surface(
                shape = RxCorners.SmallControl,
                color = ext.amberContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = ext.amberAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Injectable Traps to Avoid",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ext.amberAccent
                        )
                    }
                    draft.injectableTrapsToAvoid.forEach { trap ->
                        Text(text = "• $trap", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        if ((swaps == null || !swaps.hasAnyContent) &&
            draft.irrationalFdcsToAvoid.isEmpty() &&
            draft.injectableTrapsToAvoid.isEmpty()
        ) {
            Text(
                text = "No special organ-impairment swaps or FDC traps flagged for this protocol.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkMuted
            )
        }
    }
}

@Composable
private fun AdviceAndFollowUpHubPanel(
    draft: OpdPrescriptionDraft,
    onUpdateFollowUpPlan: (String) -> Unit,
    onUpdateClinicianNotes: (String) -> Unit
) {
    val ext = RxTheme.extended
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (draft.nonPharmacologicalAdvice.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Advice",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = ext.inkSecondary
                )
                draft.nonPharmacologicalAdvice.forEach { item ->
                    Text(text = "• $item", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        if (draft.dietAndHydration.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Diet & Hydration",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = ext.verifiedGreen
                )
                draft.dietAndHydration.forEach { item ->
                    Text(text = "• $item", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        if (draft.precautionsAndRedFlags.isNotEmpty()) {
            Surface(
                shape = RxCorners.SmallControl,
                color = ext.dangerTint.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Red Flags (Seek Urgent Care)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    draft.precautionsAndRedFlags.forEach { flag ->
                        Text(text = "• $flag", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        OutlinedTextField(
            value = draft.followUpPlan,
            onValueChange = onUpdateFollowUpPlan,
            label = { Text("Follow-Up Timeline") },
            shape = RxCorners.Input,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.clinicianNotes,
            onValueChange = onUpdateClinicianNotes,
            label = { Text("Clinician Notes (Optional)") },
            shape = RxCorners.Input,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("clinician_notes_input")
        )
    }
}

@Composable
private fun EscalationHubPanel(draft: OpdPrescriptionDraft) {
    val ext = RxTheme.extended
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (draft.escalationLadder.isEmpty()) {
            Text(
                text = "Standard uncomplicated protocol — review at follow-up.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkMuted
            )
        } else {
            draft.escalationLadder.forEach { step ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(20.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${step.step}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = step.scenario,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = step.regimen,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkSecondary
                        )
                    }
                }
            }
        }
        if (draft.guidelineRefs.isNotEmpty()) {
            Text(
                text = "Refs: ${draft.guidelineRefs.joinToString(" · ")}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                color = ext.inkMuted
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InvestigationTierBlock(
    tierTitle: String,
    labs: List<String>,
    selectedLabs: List<String>,
    onToggleLab: (String) -> Unit
) {
    if (labs.isEmpty()) return
    val ext = RxTheme.extended

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = tierTitle,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = ext.inkSecondary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            labs.forEach { lab ->
                val isSelected = selectedLabs.any { it.equals(lab, ignoreCase = true) }
                Surface(
                    onClick = { onToggleLab(lab) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                        Text(
                            text = lab,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
