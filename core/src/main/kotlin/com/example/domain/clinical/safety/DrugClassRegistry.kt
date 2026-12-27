package com.example.domain.clinical.safety

import com.example.domain.clinical.PrescriptionItem
import com.example.domain.text.GenericSaltNormalizer
import java.util.Locale

/**
 * Centralized pharmacological class dictionary shared across both Stage-3 generic screening
 * and Stage-4 OPD prescription auditing so salt definitions never drift or duplicate.
 */
object DrugClassRegistry {

    val COMMON_ALLERGIES: List<String> = listOf(
        "Penicillin",
        "Sulfa Drugs",
        "NSAIDs / Aspirin",
        "Cephalosporins",
        "Fluoroquinolones",
        "Macrolides"
    )

    val COMMON_COMORBIDITIES: List<String> = listOf(
        "CKD / Renal Disease",
        "Peptic Ulcer / Gastritis",
        "Bronchial Asthma / COPD",
        "CLD / Hepatic Impairment",
        "Hypertension",
        "Type 2 Diabetes",
        "G6PD Deficiency"
    )

    val NSAID_SALTS = setOf(
        "ibuprofen", "diclofenac", "aceclofenac", "naproxen", "etoricoxib",
        "celecoxib", "mefenamic acid", "ketorolac", "indomethacin", "piroxicam",
        "nimesulide", "aspirin", "meloxicam"
    )

    val FLUOROQUINOLONE_SALTS = setOf(
        "ciprofloxacin", "levofloxacin", "ofloxacin", "moxifloxacin", "norfloxacin", "gemifloxacin"
    )

    val TETRACYCLINE_SALTS = setOf(
        "doxycycline", "tetracycline", "minocycline", "tigecycline"
    )

    val PENICILLIN_SALTS = setOf(
        "amoxicillin", "ampicillin", "piperacillin", "cloxacillin",
        "penicillin", "phenoxymethylpenicillin", "amoxycillin"
    )

    val CEPHALOSPORIN_SALTS = setOf(
        "cefixime", "cefpodoxime", "ceftriaxone", "cefuroxime",
        "cephalexin", "cefotaxime", "ceftazidime", "cefadroxil"
    )

    val SULFA_SALTS = setOf(
        "sulfamethoxazole", "cotrimoxazole", "co-trimoxazole",
        "sulfasalazine", "sulfadoxine", "furosemide", "hydrochlorothiazide"
    )

    val MACROLIDE_SALTS = setOf(
        "azithromycin", "clarithromycin", "erythromycin", "roxithromycin"
    )

    val RAAS_BLOCKERS = setOf(
        "telmisartan", "losartan", "olmesartan", "valsartan",
        "ramipril", "enalapril", "lisinopril", "perindopril"
    )

    val STATIN_SALTS = setOf(
        "atorvastatin", "rosuvastatin", "simvastatin", "pravastatin", "pitavastatin"
    )

    val CORTICOSTEROID_SALTS = setOf(
        "prednisolone", "methylprednisolone", "dexamethasone",
        "hydrocortisone", "deflazacort", "betamethasone"
    )

    val NON_SELECTIVE_BETA_BLOCKERS = setOf(
        "propranolol", "carvedilol", "timolol", "nadolol", "labetalol"
    )

    val HEPATOTOXIC_CAUTION_SALTS = setOf(
        "paracetamol", "acetaminophen", "atorvastatin", "rosuvastatin",
        "fluconazole", "itraconazole", "ketoconazole", "methotrexate",
        "isoniazid", "rifampicin", "pyrazinamide", "nimesulide"
    )

    val G6PD_HIGH_RISK_SALTS = setOf(
        "nitrofurantoin", "primaquine", "ciprofloxacin", "levofloxacin",
        "ofloxacin", "norfloxacin", "sulfamethoxazole", "cotrimoxazole",
        "co-trimoxazole", "dapsone"
    )

    val QT_PROLONGING_ANTIEMETICS = setOf("ondansetron", "domperidone")

    val DIVALENT_CATION_AGENTS = setOf(
        "iron", "ferrous", "calcium", "zinc", "antacid", "magnesium", "aluminium"
    )

    val RENAL_DOSE_ADJUST_SALTS = setOf(
        "metformin", "nitrofurantoin", "amikacin", "gentamicin"
    )

    fun matchesAny(text: String, dictionary: Set<String>): Boolean =
        dictionary.any { token -> token in text }

    fun indexItem(item: PrescriptionItem): IndexedPrescriptionItem {
        val salts = GenericSaltNormalizer.extractNormalizedSalts(item.composition)
            .ifEmpty { GenericSaltNormalizer.extractNormalizedSalts(item.genericName) }
            .map { it.lowercase(Locale.ROOT) }
        val searchableText = buildString {
            append(item.genericName.lowercase(Locale.ROOT))
            append(' ')
            append(item.composition.lowercase(Locale.ROOT))
            salts.forEach {
                append(' ')
                append(it)
            }
        }
        return IndexedPrescriptionItem(
            item = item,
            normalizedSalts = salts,
            searchableText = searchableText
        )
    }
}

/**
 * Pre-normalized view of a [PrescriptionItem] computed once per safety evaluation pass.
 */
data class IndexedPrescriptionItem(
    val item: PrescriptionItem,
    val normalizedSalts: List<String>,
    val searchableText: String
) {
    val brandName: String get() = item.brandName
    val id: String get() = item.id
}
