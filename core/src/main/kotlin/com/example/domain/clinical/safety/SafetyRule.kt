package com.example.domain.clinical.safety

import com.example.domain.clinical.SafetyAlert
import com.example.domain.clinical.SafetySeverity

/**
 * Strategy contract for evaluating an active list of OPD prescription items.
 * New clinical guardrails can be registered without modifying the core safety engine (OCP).
 */
fun interface PrescriptionSafetyRule {
    fun evaluate(
        items: List<IndexedPrescriptionItem>,
        profile: PatientRiskProfile
    ): List<SafetyAlert>
}

/**
 * Strategy contract for shift-left Stage-3 screening of a single candidate generic salt.
 */
fun interface GenericSafetyRule {
    fun evaluateGeneric(
        genericText: String,
        profile: PatientRiskProfile
    ): List<Pair<SafetySeverity, String>>
}

/**
 * Detects duplicate active ingredients across single or multi-condition prescriptions.
 */
class DuplicateSaltRule : PrescriptionSafetyRule {
    override fun evaluate(
        items: List<IndexedPrescriptionItem>,
        profile: PatientRiskProfile
    ): List<SafetyAlert> {
        val saltToItems = LinkedHashMap<String, MutableList<IndexedPrescriptionItem>>()
        for (indexed in items) {
            for (salt in indexed.normalizedSalts) {
                if (salt.length < 3) continue
                saltToItems.getOrPut(salt) { mutableListOf() }.add(indexed)
            }
        }
        return saltToItems.mapNotNull { (salt, dupItems) ->
            val distinctItems = dupItems.distinctBy { it.id }
            if (distinctItems.size <= 1) return@mapNotNull null
            val displaySalt = salt.replaceFirstChar { it.uppercase() }
            SafetyAlert(
                id = "dup_$salt",
                severity = SafetySeverity.CONTRAINDICATION,
                title = "Duplicate Active Salt: $displaySalt",
                detail = "Multiple prescribed medicines contain $displaySalt, risking accidental overdose across regimens.",
                offendingDrugs = distinctItems.map { it.brandName }
            )
        }
    }
}

/**
 * Detects concurrent duplication of high-risk therapeutic classes (e.g., dual NSAIDs).
 */
class TherapeuticClassOverlapRule : PrescriptionSafetyRule {
    override fun evaluate(
        items: List<IndexedPrescriptionItem>,
        profile: PatientRiskProfile
    ): List<SafetyAlert> {
        val nsaidItems = items.filter { DrugClassRegistry.matchesAny(it.searchableText, DrugClassRegistry.NSAID_SALTS) }
        if (nsaidItems.size <= 1) return emptyList()
        return listOf(
            SafetyAlert(
                id = "class_dup_nsaid",
                severity = SafetySeverity.WARNING,
                title = "Concurrent Multi-NSAID Therapy",
                detail = "Combining two or more NSAIDs markedly increases GI ulceration, bleeding, and acute kidney injury risk without added analgesia.",
                offendingDrugs = nsaidItems.map { it.brandName }
            )
        )
    }
}

/**
 * Evaluates clinically significant drug-drug interactions (DDIs) across the active regimen.
 */
class DrugInteractionRule : PrescriptionSafetyRule {
    override fun evaluate(
        items: List<IndexedPrescriptionItem>,
        profile: PatientRiskProfile
    ): List<SafetyAlert> {
        val alerts = mutableListOf<SafetyAlert>()

        val quinolones = items.filter { DrugClassRegistry.matchesAny(it.searchableText, DrugClassRegistry.FLUOROQUINOLONE_SALTS) }
        val macrolides = items.filter { DrugClassRegistry.matchesAny(it.searchableText, DrugClassRegistry.MACROLIDE_SALTS) }
        val antiemetics = items.filter { DrugClassRegistry.matchesAny(it.searchableText, DrugClassRegistry.QT_PROLONGING_ANTIEMETICS) }

        if ((quinolones.isNotEmpty() && macrolides.isNotEmpty()) ||
            ((quinolones + macrolides).isNotEmpty() && antiemetics.isNotEmpty())
        ) {
            val involved = (quinolones + macrolides + antiemetics).distinctBy { it.id }.map { it.brandName }
            if (involved.size >= 2) {
                alerts.add(
                    SafetyAlert(
                        id = "ddi_qt_prolongation",
                        severity = SafetySeverity.WARNING,
                        title = "Additive QT-Interval Prolongation Risk",
                        detail = "Co-administration of macrolides/fluoroquinolones with antiemetics (Ondansetron/Domperidone) can prolong the QTc interval. Monitor baseline ECG and electrolytes in high-risk patients.",
                        offendingDrugs = involved
                    )
                )
            }
        }

        val raas = items.filter { DrugClassRegistry.matchesAny(it.searchableText, DrugClassRegistry.RAAS_BLOCKERS) }
        val nsaids = items.filter { DrugClassRegistry.matchesAny(it.searchableText, DrugClassRegistry.NSAID_SALTS) }
        if (raas.isNotEmpty() && nsaids.isNotEmpty()) {
            alerts.add(
                SafetyAlert(
                    id = "ddi_raas_nsaid",
                    severity = SafetySeverity.WARNING,
                    title = "ACEi/ARB + NSAID Renal & Antihypertensive Antagonism",
                    detail = "NSAIDs attenuate the antihypertensive effect of ACE inhibitors/ARBs and increase the risk of acute renal function decline.",
                    offendingDrugs = (raas + nsaids).distinctBy { it.id }.map { it.brandName }
                )
            )
        }

        val potassiumAgents = items.filter {
            "spironolactone" in it.searchableText || "potassium" in it.searchableText
        }
        if (raas.isNotEmpty() && potassiumAgents.isNotEmpty()) {
            alerts.add(
                SafetyAlert(
                    id = "ddi_hyperkalemia",
                    severity = SafetySeverity.WARNING,
                    title = "Hyperkalemia Risk (RAAS Blocker + Potassium-Sparing Agent)",
                    detail = "Monitor serum potassium and renal function closely when combining ACEi/ARBs with Spironolactone or potassium supplements.",
                    offendingDrugs = (raas + potassiumAgents).distinctBy { it.id }.map { it.brandName }
                )
            )
        }

        val divalentCations = items.filter {
            DrugClassRegistry.matchesAny(it.searchableText, DrugClassRegistry.DIVALENT_CATION_AGENTS)
        }
        val chelatedAgents = items.filter {
            DrugClassRegistry.matchesAny(it.searchableText, DrugClassRegistry.FLUOROQUINOLONE_SALTS) ||
                DrugClassRegistry.matchesAny(it.searchableText, DrugClassRegistry.TETRACYCLINE_SALTS) ||
                "levothyroxine" in it.searchableText
        }
        if (divalentCations.isNotEmpty() && chelatedAgents.isNotEmpty()) {
            alerts.add(
                SafetyAlert(
                    id = "ddi_chelation_absorption",
                    severity = SafetySeverity.CAUTION,
                    title = "GI Chelation & Reduced Absorption",
                    detail = "Iron, Calcium, Zinc, or Antacids bind Fluoroquinolones, Tetracyclines, and Levothyroxine in the gut. Space administration by at least 2–4 hours.",
                    offendingDrugs = (divalentCations + chelatedAgents).distinctBy { it.id }.map { it.brandName }
                )
            )
        }

        return alerts
    }
}

/**
 * Unified direct-allergy and class cross-reactivity evaluator used for both Stage-3 generics
 * and Stage-4 prescription items.
 */
class AllergyCrossReactivityRule : PrescriptionSafetyRule, GenericSafetyRule {

    private data class AllergyMatch(
        val severity: SafetySeverity,
        val isCephalosporinCross: Boolean,
        val genericConflictMessage: String
    )

    private fun checkMatch(text: String, rawAllergy: String, normAllergy: String): AllergyMatch? = when {
        normAllergy in text -> AllergyMatch(
            severity = SafetySeverity.CONTRAINDICATION,
            isCephalosporinCross = false,
            genericConflictMessage = "Direct allergy match ($rawAllergy)"
        )
        ("penicillin" in normAllergy || "amoxicillin" in normAllergy || "beta-lactam" in normAllergy) &&
            DrugClassRegistry.matchesAny(text, DrugClassRegistry.PENICILLIN_SALTS) -> AllergyMatch(
            severity = SafetySeverity.CONTRAINDICATION,
            isCephalosporinCross = false,
            genericConflictMessage = "Penicillin / Beta-Lactam class allergy ($rawAllergy)"
        )
        ("penicillin" in normAllergy || "amoxicillin" in normAllergy) &&
            DrugClassRegistry.matchesAny(text, DrugClassRegistry.CEPHALOSPORIN_SALTS) -> AllergyMatch(
            severity = SafetySeverity.WARNING,
            isCephalosporinCross = true,
            genericConflictMessage = "Cephalosporin cross-reactivity caution with $rawAllergy allergy"
        )
        ("sulfa" in normAllergy || "sulfonamide" in normAllergy) &&
            DrugClassRegistry.matchesAny(text, DrugClassRegistry.SULFA_SALTS) -> AllergyMatch(
            severity = SafetySeverity.CONTRAINDICATION,
            isCephalosporinCross = false,
            genericConflictMessage = "Sulfonamide class allergy ($rawAllergy)"
        )
        ("nsaid" in normAllergy || "aspirin" in normAllergy || "ibuprofen" in normAllergy) &&
            DrugClassRegistry.matchesAny(text, DrugClassRegistry.NSAID_SALTS) -> AllergyMatch(
            severity = SafetySeverity.CONTRAINDICATION,
            isCephalosporinCross = false,
            genericConflictMessage = "NSAID cross-hypersensitivity ($rawAllergy)"
        )
        else -> null
    }

    override fun evaluateGeneric(
        genericText: String,
        profile: PatientRiskProfile
    ): List<Pair<SafetySeverity, String>> = profile.normalizedAllergies.mapNotNull { (raw, norm) ->
        checkMatch(genericText, raw, norm)?.let { it.severity to it.genericConflictMessage }
    }

    override fun evaluate(
        items: List<IndexedPrescriptionItem>,
        profile: PatientRiskProfile
    ): List<SafetyAlert> {
        if (profile.normalizedAllergies.isEmpty()) return emptyList()
        val alerts = mutableListOf<SafetyAlert>()
        for ((rawAllergy, normAllergy) in profile.normalizedAllergies) {
            for (indexed in items) {
                val match = checkMatch(indexed.searchableText, rawAllergy, normAllergy) ?: continue
                if (match.isCephalosporinCross) {
                    alerts.add(
                        SafetyAlert(
                            id = "allergy_ceph_${indexed.id}",
                            severity = SafetySeverity.WARNING,
                            title = "Beta-Lactam Cross-Reactivity Caution ($rawAllergy)",
                            detail = "${indexed.brandName} is a Cephalosporin; verify severity of prior '$rawAllergy' reaction (avoid if history of IgE-mediated anaphylaxis).",
                            offendingDrugs = listOf(indexed.brandName)
                        )
                    )
                } else {
                    alerts.add(
                        SafetyAlert(
                            id = "allergy_${normAllergy}_${indexed.id}",
                            severity = SafetySeverity.CONTRAINDICATION,
                            title = "Allergy Contraindication ($rawAllergy)",
                            detail = "${indexed.brandName} (${indexed.item.composition}) matches or cross-reacts with documented patient allergy to '$rawAllergy'.",
                            offendingDrugs = listOf(indexed.brandName)
                        )
                    )
                }
            }
        }
        return alerts
    }
}

/**
 * Evaluates teratogenic and fetal toxicity guardrails during pregnancy.
 */
class PregnancySafetyRule : PrescriptionSafetyRule, GenericSafetyRule {
    override fun evaluateGeneric(
        genericText: String,
        profile: PatientRiskProfile
    ): List<Pair<SafetySeverity, String>> {
        if (!profile.isPregnant) return emptyList()
        return when {
            DrugClassRegistry.matchesAny(genericText, DrugClassRegistry.RAAS_BLOCKERS) ||
                DrugClassRegistry.matchesAny(genericText, DrugClassRegistry.STATIN_SALTS) ||
                DrugClassRegistry.matchesAny(genericText, DrugClassRegistry.TETRACYCLINE_SALTS) ->
                listOf(SafetySeverity.CONTRAINDICATION to "Contraindicated in pregnancy (teratogenic risk)")

            DrugClassRegistry.matchesAny(genericText, DrugClassRegistry.FLUOROQUINOLONE_SALTS) ||
                DrugClassRegistry.matchesAny(genericText, DrugClassRegistry.NSAID_SALTS) ->
                listOf(SafetySeverity.WARNING to "Avoid in pregnancy; prefer pregnancy-safe class alternative")

            else -> emptyList()
        }
    }

    override fun evaluate(
        items: List<IndexedPrescriptionItem>,
        profile: PatientRiskProfile
    ): List<SafetyAlert> {
        if (!profile.isPregnant) return emptyList()
        val offending = items.filter { indexed ->
            val t = indexed.searchableText
            DrugClassRegistry.matchesAny(t, DrugClassRegistry.RAAS_BLOCKERS) ||
                DrugClassRegistry.matchesAny(t, DrugClassRegistry.STATIN_SALTS) ||
                DrugClassRegistry.matchesAny(t, DrugClassRegistry.TETRACYCLINE_SALTS) ||
                DrugClassRegistry.matchesAny(t, DrugClassRegistry.FLUOROQUINOLONE_SALTS) ||
                DrugClassRegistry.matchesAny(t, DrugClassRegistry.NSAID_SALTS)
        }
        if (offending.isEmpty()) return emptyList()
        return listOf(
            SafetyAlert(
                id = "preg_safety",
                severity = SafetySeverity.CONTRAINDICATION,
                title = "Pregnancy Safety Alert",
                detail = "ACEi/ARBs, Statins, Tetracyclines, Fluoroquinolones, and systemic NSAIDs carry fetal toxicity risks during pregnancy. Consider pregnancy-safe alternatives.",
                offendingDrugs = offending.map { it.brandName }
            )
        )
    }
}

/**
 * Evaluates pediatric age-specific drug restrictions (tetracyclines, fluoroquinolones, aspirin).
 */
class PediatricSafetyRule : PrescriptionSafetyRule, GenericSafetyRule {
    override fun evaluateGeneric(
        genericText: String,
        profile: PatientRiskProfile
    ): List<Pair<SafetySeverity, String>> {
        if (!profile.isPediatric) return emptyList()
        val issues = mutableListOf<Pair<SafetySeverity, String>>()
        if (DrugClassRegistry.matchesAny(genericText, DrugClassRegistry.TETRACYCLINE_SALTS)) {
            issues.add(SafetySeverity.CONTRAINDICATION to "Tetracyclines contraindicated in children < 8–12y")
        }
        if (DrugClassRegistry.matchesAny(genericText, DrugClassRegistry.FLUOROQUINOLONE_SALTS)) {
            issues.add(SafetySeverity.WARNING to "Fluoroquinolone cartilage caution in pediatric patients")
        }
        return issues
    }

    override fun evaluate(
        items: List<IndexedPrescriptionItem>,
        profile: PatientRiskProfile
    ): List<SafetyAlert> {
        if (!profile.isPediatric) return emptyList()
        val offending = items.filter { indexed ->
            val t = indexed.searchableText
            DrugClassRegistry.matchesAny(t, DrugClassRegistry.TETRACYCLINE_SALTS) ||
                DrugClassRegistry.matchesAny(t, DrugClassRegistry.FLUOROQUINOLONE_SALTS) ||
                "aspirin" in t
        }
        if (offending.isEmpty()) return emptyList()
        return listOf(
            SafetyAlert(
                id = "pediatric_safety",
                severity = SafetySeverity.WARNING,
                title = "Pediatric Age Precaution (${profile.ageYears}y)",
                detail = "Tetracyclines (dental staining <8y), systemic Fluoroquinolones (cartilage caution), and Aspirin (Reye syndrome risk in viral illness) require strict pediatric review.",
                offendingDrugs = offending.map { it.brandName }
            )
        )
    }
}

/**
 * Declarative organ-impairment and chronic comorbidity guardrails (CKD, PUD, Asthma/COPD,
 * CLD/Hepatic, Hypertension, Diabetes, G6PD) shared across both generic and Rx evaluation.
 */
class OrganComorbidityRule : PrescriptionSafetyRule, GenericSafetyRule {

    private data class ComorbiditySpec(
        val alertId: String,
        val isActive: (PatientRiskProfile) -> Boolean,
        val rxSeverity: SafetySeverity,
        val rxTitle: String,
        val rxDetail: String,
        val matchesRxItem: (String) -> Boolean,
        val genericEvaluation: (String) -> Pair<SafetySeverity, String>?
    )

    private val specs = listOf(
        ComorbiditySpec(
            alertId = "renal_impairment_alert",
            isActive = { it.hasCkd },
            rxSeverity = SafetySeverity.WARNING,
            rxTitle = "CKD / Renal Impairment Precaution",
            rxDetail = "Avoid nephrotoxic NSAIDs/Nitrofurantoin (if eGFR <30–45) and adjust renally cleared antimicrobials or Metformin according to current eGFR.",
            matchesRxItem = { t ->
                DrugClassRegistry.matchesAny(t, DrugClassRegistry.NSAID_SALTS) ||
                    DrugClassRegistry.matchesAny(t, DrugClassRegistry.RENAL_DOSE_ADJUST_SALTS) ||
                    DrugClassRegistry.matchesAny(t, DrugClassRegistry.FLUOROQUINOLONE_SALTS)
            },
            genericEvaluation = { t ->
                when {
                    DrugClassRegistry.matchesAny(t, DrugClassRegistry.NSAID_SALTS) ->
                        SafetySeverity.CONTRAINDICATION to "NSAID nephrotoxicity risk in CKD / Renal Impairment"
                    "nitrofurantoin" in t || "metformin" in t ->
                        SafetySeverity.WARNING to "Verify eGFR (>30–45 mL/min required) in CKD / Renal Impairment"
                    else -> null
                }
            }
        ),
        ComorbiditySpec(
            alertId = "comorbidity_pud_alert",
            isActive = { it.hasPud },
            rxSeverity = SafetySeverity.CONTRAINDICATION,
            rxTitle = "Peptic Ulcer / Gastritis Contraindication",
            rxDetail = "NSAIDs and systemic Corticosteroids precipitate upper GI bleeding and mucosal ulceration in patients with Peptic Ulcer / Gastritis.",
            matchesRxItem = { t ->
                DrugClassRegistry.matchesAny(t, DrugClassRegistry.NSAID_SALTS) ||
                    DrugClassRegistry.matchesAny(t, DrugClassRegistry.CORTICOSTEROID_SALTS)
            },
            genericEvaluation = { t ->
                if (DrugClassRegistry.matchesAny(t, DrugClassRegistry.NSAID_SALTS) ||
                    DrugClassRegistry.matchesAny(t, DrugClassRegistry.CORTICOSTEROID_SALTS)
                ) {
                    SafetySeverity.CONTRAINDICATION to "High GI mucosal bleed risk in Peptic Ulcer / Gastritis"
                } else null
            }
        ),
        ComorbiditySpec(
            alertId = "comorbidity_asthma_alert",
            isActive = { it.hasAsthma },
            rxSeverity = SafetySeverity.WARNING,
            rxTitle = "Bronchial Asthma / COPD Bronchospasm Alert",
            rxDetail = "Non-selective beta-blockers and NSAIDs can trigger acute bronchospasm in patients with reactive airway disease.",
            matchesRxItem = { t ->
                DrugClassRegistry.matchesAny(t, DrugClassRegistry.NON_SELECTIVE_BETA_BLOCKERS) ||
                    DrugClassRegistry.matchesAny(t, DrugClassRegistry.NSAID_SALTS)
            },
            genericEvaluation = { t ->
                when {
                    DrugClassRegistry.matchesAny(t, DrugClassRegistry.NON_SELECTIVE_BETA_BLOCKERS) ->
                        SafetySeverity.CONTRAINDICATION to "Non-selective beta-blocker bronchospasm risk in Asthma/COPD"
                    DrugClassRegistry.matchesAny(t, DrugClassRegistry.NSAID_SALTS) ->
                        SafetySeverity.WARNING to "NSAID-exacerbated respiratory disease caution in Asthma"
                    else -> null
                }
            }
        ),
        ComorbiditySpec(
            alertId = "comorbidity_cld_alert",
            isActive = { it.hasCld },
            rxSeverity = SafetySeverity.WARNING,
            rxTitle = "CLD / Hepatic Impairment Dosing Precaution",
            rxDetail = "Verify Child-Pugh hepatic dosing ceiling (cap Paracetamol <=2 g/day; monitor transaminases with statins/azoles).",
            matchesRxItem = { t -> DrugClassRegistry.matchesAny(t, DrugClassRegistry.HEPATOTOXIC_CAUTION_SALTS) },
            genericEvaluation = { t ->
                if (DrugClassRegistry.matchesAny(t, DrugClassRegistry.HEPATOTOXIC_CAUTION_SALTS)) {
                    SafetySeverity.WARNING to "Hepatic metabolism / dose-cap caution in CLD / Hepatic Impairment"
                } else null
            }
        ),
        ComorbiditySpec(
            alertId = "comorbidity_dm_steroid_alert",
            isActive = { it.hasDm },
            rxSeverity = SafetySeverity.WARNING,
            rxTitle = "Steroid-Induced Hyperglycemia Warning",
            rxDetail = "Systemic corticosteroids elevate blood glucose in Type 2 Diabetes; intensify glycemic monitoring.",
            matchesRxItem = { t -> DrugClassRegistry.matchesAny(t, DrugClassRegistry.CORTICOSTEROID_SALTS) },
            genericEvaluation = { t ->
                if (DrugClassRegistry.matchesAny(t, DrugClassRegistry.CORTICOSTEROID_SALTS)) {
                    SafetySeverity.WARNING to "Systemic corticosteroid induces significant hyperglycemia in Diabetes"
                } else null
            }
        ),
        ComorbiditySpec(
            alertId = "comorbidity_g6pd_alert",
            isActive = { it.hasG6pd },
            rxSeverity = SafetySeverity.CONTRAINDICATION,
            rxTitle = "G6PD Deficiency Hemolysis Contraindication",
            rxDetail = "Nitrofurantoin, Fluoroquinolones, Sulfonamides, and Primaquine can trigger acute oxidative hemolysis in G6PD deficiency.",
            matchesRxItem = { t -> DrugClassRegistry.matchesAny(t, DrugClassRegistry.G6PD_HIGH_RISK_SALTS) },
            genericEvaluation = { t ->
                if (DrugClassRegistry.matchesAny(t, DrugClassRegistry.G6PD_HIGH_RISK_SALTS)) {
                    SafetySeverity.CONTRAINDICATION to "Oxidative hemolysis risk in G6PD Deficiency"
                } else null
            }
        )
    )

    override fun evaluateGeneric(
        genericText: String,
        profile: PatientRiskProfile
    ): List<Pair<SafetySeverity, String>> {
        val issues = mutableListOf<Pair<SafetySeverity, String>>()
        for (spec in specs) {
            if (spec.isActive(profile)) {
                spec.genericEvaluation(genericText)?.let { issues.add(it) }
            }
        }
        if (profile.hasHtn && (DrugClassRegistry.matchesAny(genericText, DrugClassRegistry.NSAID_SALTS) ||
                DrugClassRegistry.matchesAny(genericText, DrugClassRegistry.CORTICOSTEROID_SALTS))
        ) {
            issues.add(SafetySeverity.CAUTION to "May elevate blood pressure or antagonize antihypertensives")
        }
        return issues
    }

    override fun evaluate(
        items: List<IndexedPrescriptionItem>,
        profile: PatientRiskProfile
    ): List<SafetyAlert> {
        val alerts = mutableListOf<SafetyAlert>()
        for (spec in specs) {
            if (!spec.isActive(profile)) continue
            val offending = items.filter { spec.matchesRxItem(it.searchableText) }
            if (offending.isNotEmpty()) {
                alerts.add(
                    SafetyAlert(
                        id = spec.alertId,
                        severity = spec.rxSeverity,
                        title = spec.rxTitle,
                        detail = spec.rxDetail,
                        offendingDrugs = offending.map { it.brandName }
                    )
                )
            }
        }
        return alerts
    }
}
