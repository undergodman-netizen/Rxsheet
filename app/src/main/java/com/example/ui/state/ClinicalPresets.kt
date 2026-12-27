package com.example.ui.state

/**
 * Curated OPD clinical presets shared across the Symptom-First and Diagnosis-First
 * clinical assessment workspaces.
 */
object ClinicalPresets {

    val QUICK_SYMPTOM_COMBOS: List<QuickSymptomCombo> = listOf(
        QuickSymptomCombo(
            id = "acute_febrile",
            title = "Fever + Headache + Myalgia",
            subtitle = "Viral pyrexia, dengue, malaria & systemic febrile workup",
            symptomNames = listOf("Fever", "Headache", "Muscle pain")
        ),
        QuickSymptomCombo(
            id = "upper_respiratory",
            title = "Sore Throat + Cough + Fever",
            subtitle = "Pharyngotonsillitis, URTI & acute bronchitis differential",
            symptomNames = listOf("Sore throat", "Cough", "Fever")
        ),
        QuickSymptomCombo(
            id = "acid_peptic",
            title = "Heartburn + Epigastric Pain",
            subtitle = "GERD, acute gastritis & peptic ulcer disease",
            symptomNames = listOf("Heartburn", "Epigastric pain", "Nausea")
        ),
        QuickSymptomCombo(
            id = "acute_gastro",
            title = "Diarrhea + Vomiting + Cramps",
            subtitle = "Acute gastroenteritis & dehydration triage",
            symptomNames = listOf("Diarrhea", "Vomit", "Abdominal pain")
        ),
        QuickSymptomCombo(
            id = "dysuria_uti",
            title = "Burning Micturition + Fever",
            subtitle = "Lower vs upper urinary tract infection workup",
            symptomNames = listOf("Dysuria", "Fever")
        )
    )

    val DIAGNOSIS_SPECIALTIES: List<String> = listOf(
        "Internal Medicine",
        "Respiratory & ENT",
        "Gastrointestinal",
        "Cardiovascular",
        "Endocrinology & Metabolic",
        "Genitourinary & Renal",
        "Neurological & Mental",
        "Musculoskeletal",
        "Dermatological",
        "Hematology & Oncology"
    )

    val QUICK_OPD_DISEASES: List<QuickDiseasePreset> = listOf(
        QuickDiseasePreset("urti", "Viral URTI", "Viral Upper Respiratory Infection"),
        QuickDiseasePreset("gerd", "GERD", "Gastroesophageal Reflux Disease (GERD)"),
        QuickDiseasePreset("gastro", "Gastroenteritis", "Acute gastroenteritis"),
        QuickDiseasePreset("uti", "UTI", "UTI (Urinary tract infectious disease)"),
        QuickDiseasePreset("pharyngitis", "Pharyngitis", "Acute Bacterial Pharyngitis"),
        QuickDiseasePreset("rhinitis", "Allergic Rhinitis", "Allergic rhinitis"),
        QuickDiseasePreset("asthma", "Asthma", "Asthma"),
        QuickDiseasePreset("htn", "Hypertension", "Hypertension"),
        QuickDiseasePreset("dm2", "Type 2 Diabetes", "Diabetes Type 2"),
        QuickDiseasePreset("migraine", "Migraine", "Migraine"),
        QuickDiseasePreset("dengue", "Dengue", "Dengue fever"),
        QuickDiseasePreset("hypothyroid", "Hypothyroidism", "Hypothyroidism")
    )
}
