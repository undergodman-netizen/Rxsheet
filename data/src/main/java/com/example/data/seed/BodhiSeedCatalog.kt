package com.example.data.seed

import com.example.data.local.entity.BodhiConditionEntity
import com.example.data.local.entity.BodhiSymptomEntity
import com.example.data.local.entity.SynonymBridgeEntity
import com.example.domain.text.DrugNormalizer
import com.example.domain.text.GenericSaltNormalizer

/**
 * Curated offline OPD clinical knowledge seed mirroring BODHI-S, BODHI-M,
 * and an International-to-Indian Pharmacopoeia Synonym Bridge.
 * Guarantees rich out-of-the-box functionality on first launch prior to importing
 * larger external BODHI CSVs via Storage Access Framework.
 */
object BodhiSeedCatalog {

    data class ConditionSeedSpec(
        val name: String,
        val specialty: String,
        val summary: String,
        val redFlags: String?,
        val symptoms: List<Pair<String, Double>>, // symptom name to clinical weight
        val generics: List<GenericSeedSpec>
    )

    data class GenericSeedSpec(
        val genericName: String,
        val therapyLine: String,
        val dosageNote: String
    )

    val symptomCategories: Map<String, String> = mapOf(
        "Fever" to "General",
        "Sore Throat" to "ENT",
        "Productive Cough" to "Respiratory",
        "Dry Cough" to "Respiratory",
        "Runny Nose" to "ENT",
        "Sneezing" to "ENT",
        "Nasal Congestion" to "ENT",
        "Wheezing" to "Respiratory",
        "Shortness of Breath" to "Respiratory",
        "Chest Tightness" to "Respiratory",
        "Heartburn" to "Gastrointestinal",
        "Epigastric Pain" to "Gastrointestinal",
        "Acid Regurgitation" to "Gastrointestinal",
        "Nausea & Vomiting" to "Gastrointestinal",
        "Watery Diarrhea" to "Gastrointestinal",
        "Abdominal Cramps" to "Gastrointestinal",
        "Burning Micturition" to "Genitourinary",
        "Urinary Frequency" to "Genitourinary",
        "Headache" to "Neurology",
        "Body Ache" to "Musculoskeletal",
        "Joint Pain" to "Musculoskeletal",
        "Low Back Pain" to "Musculoskeletal",
        "Dental Pain" to "Dental / ENT",
        "Ear Pain" to "ENT",
        "Skin Pustules / Crusting" to "Dermatology",
        "Itchy Eyes" to "ENT / Allergy",
        "Elevated Blood Pressure" to "Cardiovascular",
        "Fatigue & Cold Intolerance" to "Endocrine"
    )

    val conditionSpecs: List<ConditionSeedSpec> = listOf(
        ConditionSeedSpec(
            name = "Acute Bacterial Pharyngitis",
            specialty = "ENT",
            summary = "Exudative or severe sore throat with fever (Centor >= 3); oral beta-lactam or macrolide plus antipyretic.",
            redFlags = "Stridor, drooling, muffled voice, trismus, or unilateral peritonsillar swelling.",
            symptoms = listOf("Sore Throat" to 1.4, "Fever" to 1.1, "Ear Pain" to 0.5),
            generics = listOf(
                GenericSeedSpec("Amoxicillin + Clavulanic Acid", "First-Line", "625 mg PO BID for 5–7 days after meals"),
                GenericSeedSpec("Azithromycin", "Alternative", "500 mg PO OD for 3 days (penicillin allergy)"),
                GenericSeedSpec("Acetaminophen", "Symptomatic", "500–650 mg PO q6–8h PRN fever/pain")
            )
        ),
        ConditionSeedSpec(
            name = "Viral Upper Respiratory Infection",
            specialty = "General OPD",
            summary = "Self-limiting viral rhinopharyngitis; manage symptomatically with antipyretics and antihistamines.",
            redFlags = "Persistent high fever > 5 days, hypoxia, or severe dyspnea.",
            symptoms = listOf("Runny Nose" to 1.3, "Sore Throat" to 0.9, "Fever" to 0.8, "Sneezing" to 1.0, "Dry Cough" to 0.8, "Body Ache" to 0.7),
            generics = listOf(
                GenericSeedSpec("Acetaminophen", "First-Line", "500–650 mg PO q6–8h PRN fever/myalgia"),
                GenericSeedSpec("Cetirizine Hydrochloride", "Symptomatic", "10 mg PO HS for rhinorrhea/sneezing"),
                GenericSeedSpec("Dextromethorphan + Phenylephrine + Chlorpheniramine", "Symptomatic", "5–10 ml PO TID for dry cough")
            )
        ),
        ConditionSeedSpec(
            name = "Acute Bacterial Sinusitis / Otitis",
            specialty = "ENT",
            summary = "Persistent purulent nasal discharge, facial pressure, or ear pain > 10 days or double-sickening.",
            redFlags = "Periorbital swelling, visual changes, severe frontal headache, or mastoid tenderness.",
            symptoms = listOf("Nasal Congestion" to 1.3, "Ear Pain" to 1.3, "Headache" to 0.9, "Fever" to 0.8),
            generics = listOf(
                GenericSeedSpec("Amoxicillin + Clavulanic Acid", "First-Line", "625 mg PO BID for 5–7 days"),
                GenericSeedSpec("Cefpodoxime Proxetil", "Alternative", "200 mg PO BID for 5–7 days"),
                GenericSeedSpec("Ibuprofen + Acetaminophen", "Symptomatic", "1 tablet PO BID/TID after meals PRN pain")
            )
        ),
        ConditionSeedSpec(
            name = "Community-Acquired Pneumonia (Mild OPD)",
            specialty = "Respiratory",
            summary = "Outpatient-managed lower respiratory infection (CURB-65 0–1) with productive cough and fever.",
            redFlags = "SpO2 < 94%, RR > 24/min, hypotension, confusion, or multilobar involvement.",
            symptoms = listOf("Productive Cough" to 1.5, "Fever" to 1.2, "Shortness of Breath" to 1.0, "Chest Tightness" to 0.8),
            generics = listOf(
                GenericSeedSpec("Amoxicillin + Clavulanic Acid", "First-Line", "625 mg PO TID or 1g BID for 5–7 days"),
                GenericSeedSpec("Azithromycin", "First-Line", "500 mg PO OD for 3–5 days (atypical coverage)"),
                GenericSeedSpec("Cefpodoxime Proxetil", "Alternative", "200 mg PO BID for 5–7 days"),
                GenericSeedSpec("Acetaminophen", "Symptomatic", "650 mg PO q6–8h PRN fever")
            )
        ),
        ConditionSeedSpec(
            name = "Allergic Rhinitis",
            specialty = "ENT / Allergy",
            summary = "IgE-mediated sneezing, watery rhinorrhea, nasal pruritus, and ocular itching.",
            redFlags = "Unilateral blood-stained nasal discharge or refractory nasal obstruction.",
            symptoms = listOf("Sneezing" to 1.5, "Runny Nose" to 1.3, "Itchy Eyes" to 1.4, "Nasal Congestion" to 1.0),
            generics = listOf(
                GenericSeedSpec("Levocetirizine + Montelukast", "First-Line", "5 mg / 10 mg PO HS for 14 days"),
                GenericSeedSpec("Fexofenadine Hydrochloride", "First-Line", "120 mg PO OD (non-sedating daytime option)"),
                GenericSeedSpec("Cetirizine Hydrochloride", "Alternative", "10 mg PO HS")
            )
        ),
        ConditionSeedSpec(
            name = "Acute Asthma / Bronchospasm (Mild)",
            specialty = "Respiratory",
            summary = "Reversible airway obstruction presenting with wheeze, chest tightness, and nocturnal cough.",
            redFlags = "Inability to speak full sentences, silent chest, SpO2 < 92%, or peak flow < 50%.",
            symptoms = listOf("Wheezing" to 1.6, "Shortness of Breath" to 1.3, "Chest Tightness" to 1.2, "Dry Cough" to 0.8),
            generics = listOf(
                GenericSeedSpec("Albuterol", "First-Line", "100 mcg MDI 2 puffs q4–6h PRN acute relief"),
                GenericSeedSpec("Levocetirizine + Montelukast", "Adjunct", "5 mg / 10 mg PO HS if allergic trigger present")
            )
        ),
        ConditionSeedSpec(
            name = "Gastroesophageal Reflux Disease (GERD)",
            specialty = "Gastrointestinal",
            summary = "Retrosternal burning and acid regurgitation exacerbated postprandially or supine.",
            redFlags = "Dysphagia, odynophagia, GI bleeding, unexplained weight loss, or age > 55 new onset.",
            symptoms = listOf("Heartburn" to 1.6, "Acid Regurgitation" to 1.5, "Epigastric Pain" to 1.0, "Dry Cough" to 0.4),
            generics = listOf(
                GenericSeedSpec("Pantoprazole Sodium", "First-Line", "40 mg PO OD 30 min before breakfast for 4 weeks"),
                GenericSeedSpec("Pantoprazole + Domperidone", "First-Line", "40/30 mg SR capsule PO OD before breakfast if reflux + bloating"),
                GenericSeedSpec("Omeprazole", "Alternative", "20 mg PO OD before breakfast")
            )
        ),
        ConditionSeedSpec(
            name = "Acute Gastritis / Acid Dyspepsia",
            specialty = "Gastrointestinal",
            summary = "Epigastric burning or fullness often associated with NSAID use or dietary triggers.",
            redFlags = "Melena, hematemesis, persistent vomiting, or severe acute-abdomen guarding.",
            symptoms = listOf("Epigastric Pain" to 1.5, "Heartburn" to 1.1, "Nausea & Vomiting" to 0.8),
            generics = listOf(
                GenericSeedSpec("Pantoprazole Sodium", "First-Line", "40 mg PO OD before breakfast"),
                GenericSeedSpec("Omeprazole", "Alternative", "20 mg PO OD before breakfast"),
                GenericSeedSpec("Ondansetron", "Symptomatic", "4 mg PO PRN acute nausea/vomiting")
            )
        ),
        ConditionSeedSpec(
            name = "Acute Infectious Gastroenteritis",
            specialty = "Gastrointestinal",
            summary = "Acute watery diarrhea, cramps, and vomiting; prioritize oral rehydration and selective antimicrobials.",
            redFlags = "Severe dehydration, oliguria, bloody stools with high fever, or altered sensorium.",
            symptoms = listOf("Watery Diarrhea" to 1.6, "Abdominal Cramps" to 1.3, "Nausea & Vomiting" to 1.2, "Fever" to 0.6),
            generics = listOf(
                GenericSeedSpec("Ondansetron", "First-Line", "4 mg PO q8h PRN vomiting to enable ORS intake"),
                GenericSeedSpec("Metronidazole", "Adjunct", "400 mg PO TID for 5 days if amoebic/giardial suspicion"),
                GenericSeedSpec("Ciprofloxacin", "Alternative", "500 mg PO BID for 3 days if invasive bacterial diarrhea")
            )
        ),
        ConditionSeedSpec(
            name = "Uncomplicated Urinary Tract Infection",
            specialty = "Genitourinary",
            summary = "Lower urinary tract dysuria and frequency without flank pain or systemic sepsis.",
            redFlags = "High fever with rigors, costovertebral angle tenderness (pyelonephritis), or pregnancy.",
            symptoms = listOf("Burning Micturition" to 1.6, "Urinary Frequency" to 1.4, "Abdominal Cramps" to 0.6, "Fever" to 0.5),
            generics = listOf(
                GenericSeedSpec("Cefixime", "First-Line", "200 mg PO BID for 5 days"),
                GenericSeedSpec("Ciprofloxacin", "Alternative", "500 mg PO BID for 3–5 days (check local antibiogram)"),
                GenericSeedSpec("Acetaminophen", "Symptomatic", "500–650 mg PO PRN discomfort")
            )
        ),
        ConditionSeedSpec(
            name = "Acute Musculoskeletal / Joint Pain",
            specialty = "Orthopedics",
            summary = "Mechanical low back strain, myalgia, or acute inflammatory joint pain.",
            redFlags = "Hot erythematous single joint with fever (septic arthritis), saddle anesthesia, or progressive weakness.",
            symptoms = listOf("Joint Pain" to 1.5, "Low Back Pain" to 1.5, "Body Ache" to 1.1),
            generics = listOf(
                GenericSeedSpec("Aceclofenac + Paracetamol", "First-Line", "100/325 mg PO BID after meals for 3–5 days"),
                GenericSeedSpec("Ibuprofen + Acetaminophen", "Alternative", "400/325 mg PO BID/TID after meals"),
                GenericSeedSpec("Pantoprazole Sodium", "Adjunct", "40 mg PO OD gastroprotection when on NSAIDs")
            )
        ),
        ConditionSeedSpec(
            name = "Acute Dental Pain / Periapical Infection",
            specialty = "Dental / ENT",
            summary = "Localized odontogenic pain or facial swelling requiring dental referral + interim analgesia/antibiotic.",
            redFlags = "Floor-of-mouth elevation (Ludwig angina), trismus, dysphagia, or spreading orbital cellulitis.",
            symptoms = listOf("Dental Pain" to 1.6, "Fever" to 0.7, "Ear Pain" to 0.5),
            generics = listOf(
                GenericSeedSpec("Aceclofenac + Paracetamol + Serratiopeptidase", "First-Line", "1 tablet PO BID after food for 3–5 days"),
                GenericSeedSpec("Amoxicillin + Clavulanic Acid", "First-Line", "625 mg PO BID for 5 days if abscess/swelling"),
                GenericSeedSpec("Metronidazole", "Adjunct", "400 mg PO TID for anaerobic oral coverage")
            )
        ),
        ConditionSeedSpec(
            name = "Tension Headache / Acute Febrile Illness",
            specialty = "General OPD",
            summary = "Bilateral non-pulsatile headache or undifferentiated low-grade febrile myalgia.",
            redFlags = "Thunderclap onset, neck stiffness, focal neurological deficit, papilledema, or rash.",
            symptoms = listOf("Headache" to 1.5, "Fever" to 1.0, "Body Ache" to 1.0),
            generics = listOf(
                GenericSeedSpec("Acetaminophen", "First-Line", "650 mg PO q6–8h PRN (max 3g/day)"),
                GenericSeedSpec("Ibuprofen + Acetaminophen", "Alternative", "1 tablet PO PRN after food")
            )
        ),
        ConditionSeedSpec(
            name = "Essential Hypertension (OPD Follow-Up)",
            specialty = "Cardiovascular",
            summary = "Sustained BP >= 140/90 mmHg managed with ARB or dihydropyridine CCB monotherapy/titration.",
            redFlags = "BP >= 180/120 mmHg with chest pain, dyspnea, neuro deficit, or visual loss (hypertensive emergency).",
            symptoms = listOf("Elevated Blood Pressure" to 1.8, "Headache" to 0.6),
            generics = listOf(
                GenericSeedSpec("Telmisartan", "First-Line", "40 mg PO OD morning; review renal panel & K+"),
                GenericSeedSpec("Amlodipine Besylate", "First-Line", "5 mg PO OD; monitor for pedal edema"),
                GenericSeedSpec("Acetylsalicylic Acid", "Adjunct", "75 mg PO OD only if secondary ASCVD prevention indicated"),
                GenericSeedSpec("Atorvastatin", "Adjunct", "10–20 mg PO HS per cardiovascular risk score")
            )
        ),
        ConditionSeedSpec(
            name = "Primary Hypothyroidism",
            specialty = "Endocrine",
            summary = "Elevated TSH with fatigue, cold intolerance, and weight gain; titrate levothyroxine every 6–8 weeks.",
            redFlags = "Hypothermia, bradycardia, altered mental status (myxedema coma), or unstable angina.",
            symptoms = listOf("Fatigue & Cold Intolerance" to 1.8, "Body Ache" to 0.5),
            generics = listOf(
                GenericSeedSpec("Levothyroxine Sodium", "First-Line", "50 mcg PO OD empty stomach 30–60 min before breakfast"),
                GenericSeedSpec("Calcium + Vitamin D3", "Adjunct", "Take >= 4 hours apart from levothyroxine")
            )
        ),
        ConditionSeedSpec(
            name = "Superficial Bacterial Skin Infection (Impetigo)",
            specialty = "Dermatology",
            summary = "Localized honey-crusted pustules or minor infected abrasions responsive to topical mupirocin.",
            redFlags = "Rapidly spreading erythema, lymphangitis, systemic fever, or necrotic bullae.",
            symptoms = listOf("Skin Pustules / Crusting" to 1.8, "Fever" to 0.4),
            generics = listOf(
                GenericSeedSpec("Mupirocin", "First-Line", "2% ointment applied topically TID for 5–7 days"),
                GenericSeedSpec("Amoxicillin + Clavulanic Acid", "Alternative", "625 mg PO BID if extensive or bullous lesions")
            )
        )
    )

    /**
     * International INN/USAN -> Indian branded composition terminology bridge.
     */
    val synonymBridgePairs: List<Pair<String, String>> = listOf(
        "Acetaminophen" to "Paracetamol",
        "Albuterol" to "Salbutamol",
        "Amoxicillin" to "Amoxycillin",
        "Amoxicillin + Clavulanic Acid" to "Amoxycillin + Clavulanic Acid",
        "Co-Amoxiclav" to "Amoxycillin + Clavulanic Acid",
        "Ibuprofen + Acetaminophen" to "Ibuprofen + Paracetamol",
        "Aceclofenac + Acetaminophen" to "Aceclofenac + Paracetamol",
        "Acetylsalicylic Acid" to "Aspirin",
        "Pantoprazole Sodium" to "Pantoprazole",
        "Pantoprazole + Domperidone" to "Pantoprazole + Domperidone",
        "Cetirizine Hydrochloride" to "Cetirizine",
        "Fexofenadine Hydrochloride" to "Fexofenadine",
        "Levocetirizine + Montelukast" to "Levocetirizine + Montelukast",
        "Amlodipine Besylate" to "Amlodipine",
        "Levothyroxine Sodium" to "Levothyroxine",
        "Dextromethorphan + Phenylephrine + Chlorpheniramine" to "Phenylephrine + Chlorpheniramine Maleate + Dextromethorphan Hydrobromide",
        "Calcium + Vitamin D3" to "Elemental Calcium + Vitamin D3",
        "Epinephrine" to "Adrenaline",
        "Norepinephrine" to "Noradrenaline",
        "Meperidine" to "Pethidine",
        "Furosemide" to "Frusemide",
        "Glyburide" to "Glibenclamide",
        "Lidocaine" to "Lignocaine",
        "Cephalexin" to "Cefalexin",
        "Cromolyn" to "Sodium Cromoglycate",
        "Guaifenesin" to "Guaiphenesin",
        "Isoproterenol" to "Isoprenaline",
        "Phenobarbital" to "Phenobarbitone",
        "Rifampin" to "Rifampicin",
        "Sulfamethoxazole" to "Sulphamethoxazole",
        "Metformin + Glyburide" to "Metformin + Glibenclamide",
        "Glimepiride + Metformin" to "Glimepiride + Metformin",
        "Metformin Hydrochloride" to "Metformin",
        "Atorvastatin Calcium" to "Atorvastatin",
        "Rosuvastatin Calcium" to "Rosuvastatin",
        "Losartan Potassium" to "Losartan",
        "Enalapril Maleate" to "Enalapril",
        "Metoprolol Tartrate" to "Metoprolol",
        "Metoprolol Succinate" to "Metoprolol",
        "Esomeprazole Magnesium" to "Esomeprazole",
        "Rabeprazole Sodium" to "Rabeprazole",
        "Diclofenac Sodium" to "Diclofenac",
        "Prednisone" to "Prednisolone",
        "Trimethoprim + Sulfamethoxazole" to "Trimethoprim + Sulphamethoxazole",
        "Diphenhydramine Hydrochloride" to "Diphenhydramine",
        "Loperamide Hydrochloride" to "Loperamide",
        "Hydrochlorothiazide" to "Hydrochlorothiazide",
        "Budesonide" to "Budesonide",
        "Dexamethasone Sodium Phosphate" to "Dexamethasone"
    )

    private val symptomVariants: Map<String, String> = mapOf(
        "Fever" to "high grade|intermittent|with chills and rigors|less than 3 days|more than 5 days",
        "Sore Throat" to "painful swallowing|white spots on tonsils|sudden onset|hoarse voice",
        "Productive Cough" to "yellow or green sputum|blood stained|worse at night|more than 2 weeks",
        "Dry Cough" to "worse at night|post-nasal drip|more than 2 weeks|after cold exposure",
        "Headache" to "sudden onset|throbbing unilateral|frontal pressure|chronic recurrent|severe",
        "Heartburn" to "after meals|while lying supine|burning pain|recurrent",
        "Epigastric Pain" to "burning pain|before meals|after meals|radiating to back",
        "Joint Pain" to "sudden onset|morning stiffness|swelling present|worse on movement",
        "Low Back Pain" to "radiating to leg|sudden onset|dull aching pain|more than 3 weeks",
        "Shortness of Breath" to "sudden onset|on exertion|while lying flat|with wheezing",
        "Burning Micturition" to "with flank pain|blood in urine|with fever|recurrent",
        "Ear Pain" to "with ear discharge|reduced hearing|sudden onset|unilateral"
    )

    fun createSymptomEntities(): List<BodhiSymptomEntity> {
        return symptomCategories.entries.map { (name, category) ->
            BodhiSymptomEntity(
                name = name,
                normalizedName = DrugNormalizer.normalizeSearchText(name),
                category = category,
                variantsCsv = symptomVariants[name].orEmpty()
            )
        }
    }

    fun createConditionEntities(): List<BodhiConditionEntity> {
        return conditionSpecs.map { spec ->
            BodhiConditionEntity(
                name = spec.name,
                normalizedName = DrugNormalizer.normalizeSearchText(spec.name),
                specialty = spec.specialty,
                clinicalSummary = spec.summary,
                redFlags = spec.redFlags.orEmpty()
            )
        }
    }

    fun createSynonymEntities(): List<SynonymBridgeEntity> {
        return synonymBridgePairs.map { (intl, indian) ->
            SynonymBridgeEntity(
                clinicalTerm = GenericSaltNormalizer.normalizeGenericKey(intl),
                indianSaltTerm = GenericSaltNormalizer.normalizeGenericKey(indian)
            )
        }
    }
}

