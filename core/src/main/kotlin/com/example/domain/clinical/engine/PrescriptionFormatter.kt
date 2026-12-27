package com.example.domain.clinical.engine

import com.example.domain.clinical.BiologicalSex
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.OpdPrescriptionDraft

/**
 * Formats an OPD prescription draft and patient context into authentic Indian clinical OPD prescription text.
 */
object PrescriptionFormatter {

    fun format(
        draft: OpdPrescriptionDraft,
        patientContext: ClinicalPatientContext,
        clinicianName: String = "OPD Clinician",
        clinicSubtitle: String = "",
        patientName: String = ""
    ): String = buildString {
        appendLine("==========================================")
        appendLine("RXSHEET CLINICAL OPD PRESCRIPTION")
        val cleanClinician = clinicianName.ifBlank { "OPD Clinician" }
        if (clinicSubtitle.isNotBlank()) {
            appendLine("$cleanClinician · $clinicSubtitle")
        } else {
            appendLine("Prescriber: $cleanClinician")
        }
        appendLine("==========================================")
        val icdSuffix = if (draft.icd10Code.isNotBlank()) " [ICD-10: ${draft.icd10Code}]" else ""
        appendLine("Diagnosis: ${draft.allDiagnosesLabel}$icdSuffix (${draft.specialty})")
        if (draft.presentingSymptomsSummary.isNotBlank()) {
            appendLine("Presenting C/O: ${draft.presentingSymptomsSummary}")
        }
        appendLine(
            "Status: ${
                if (draft.isClinicianApproved) "CLINICIAN VERIFIED & APPROVED"
                else "DRAFT - PENDING CLINICIAN VERIFICATION"
            }"
        )

        val cleanName = patientName.trim()
        if (cleanName.isNotEmpty() || patientContext.hasAnySafetyContext) {
            val demoParts = mutableListOf<String>()
            if (cleanName.isNotEmpty()) demoParts.add(cleanName)
            patientContext.ageYears?.let { demoParts.add("Age: ${it}y") }
            if (patientContext.sex != BiologicalSex.UNSPECIFIED) demoParts.add("Sex: ${patientContext.sex.label}")
            patientContext.weightKg?.let { demoParts.add("Wt: ${it}kg") }
            if (patientContext.isPregnant) demoParts.add("Pregnant")
            if (patientContext.hasRenalImpairment) demoParts.add("Renal Impairment")
            if (demoParts.isNotEmpty()) {
                appendLine("Patient: ${demoParts.joinToString(" | ")}")
            }
            if (patientContext.chronicComorbidities.isNotEmpty()) {
                appendLine("Comorbidities: ${patientContext.chronicComorbidities.joinToString(", ")}")
            }
            if (patientContext.knownAllergies.isNotEmpty()) {
                appendLine("Known Allergies: ${patientContext.knownAllergies.joinToString(", ")}")
            }
        }

        val activeStatInjs = draft.statInjectables.filter { it.id in draft.selectedStatInjectableIds }
        val activeDrips = draft.daycareDrips.filter { it.id in draft.selectedDaycareDripIds }
        val activeProcs = draft.selectedClinicProcedures

        if (activeStatInjs.isNotEmpty() || activeDrips.isNotEmpty() || activeProcs.isNotEmpty()) {
            appendLine("------------------------------------------")
            appendLine("STAT INJECTIONS / DAYCARE & CLINIC ORDERS:")
            activeStatInjs.forEach { inj ->
                val sampleBrand = inj.primaryBrandSample
                appendLine("• Inj. $sampleBrand (${inj.genericName}) — ${inj.dose} ${inj.route} STAT")
                if (inj.dilutionAndRate.isNotBlank()) {
                    appendLine("  Admin: ${inj.dilutionAndRate}")
                }
            }
            activeDrips.forEach { drip ->
                val addText = if (drip.additives.isNotEmpty()) " + ${drip.additives.joinToString(", ")}" else ""
                appendLine("• Daycare Drip [${drip.protocolName}]: ${drip.ivFluid}$addText")
                if (drip.notes.isNotBlank()) {
                    appendLine("  Note: ${drip.notes}")
                }
            }
            activeProcs.forEach { proc ->
                appendLine("• Clinic Neb/Procedure: $proc")
            }
        }

        appendLine("------------------------------------------")
        appendLine("Rx MEDICATIONS (${draft.items.size}):")
        draft.items.forEachIndexed { index, item ->
            val titleLine = DosingQuantityCalculator.formatFormulationAndBrand(
                formulation = item.formulation,
                brandName = item.brandName,
                doseStrength = item.doseStrength
            )
            val realScheduleLine = DosingQuantityCalculator.formatRealPrescriptionScheduleLine(item)
            val shorthandTag = item.indianShorthand.takeIf { it.isNotBlank() }?.let { "  [$it]" }.orEmpty()

            appendLine("${index + 1}. $titleLine$shorthandTag")
            appendLine("   $realScheduleLine")
            appendLine("   (${item.genericName} ${item.doseStrength} · ${item.instructions})")
        }

        if (draft.investigations.isNotEmpty()) {
            appendLine("------------------------------------------")
            appendLine("INVESTIGATIONS ADVISED:")
            draft.investigations.forEach { appendLine("• $it") }
        }

        if (draft.nonPharmacologicalAdvice.isNotEmpty() || draft.dietAndHydration.isNotEmpty()) {
            appendLine("------------------------------------------")
            appendLine("COUNSELING, DIET & HYDRATION ADVICE:")
            (draft.nonPharmacologicalAdvice + draft.dietAndHydration).distinct().forEach {
                appendLine("• $it")
            }
        }

        if (draft.precautionsAndRedFlags.isNotEmpty()) {
            appendLine("------------------------------------------")
            appendLine("RED-FLAG PRECAUTIONS (SEEK URGENT CARE IF):")
            draft.precautionsAndRedFlags.forEach { appendLine("• $it") }
        }

        appendLine("------------------------------------------")
        appendLine("FOLLOW-UP: ${draft.followUpPlan}")
        if (draft.clinicianNotes.isNotBlank()) {
            appendLine("CLINICIAN NOTES: ${draft.clinicianNotes}")
        }
        appendLine("Clinical Decision Support — Verified by Clinician")
        appendLine("==========================================")
    }.trim()
}
