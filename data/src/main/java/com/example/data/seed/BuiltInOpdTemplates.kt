package com.example.data.seed

import com.example.data.local.entity.OpdTemplateEntity
import com.example.data.local.entity.TemplateDrugEntity

data class SeedTemplatePackage(
    val template: OpdTemplateEntity,
    val drugs: List<TemplateDrugEntity>
)

object BuiltInOpdTemplates {

    fun getBuiltInTemplates(): List<SeedTemplatePackage> {
        return listOf(
            // 1. URTI
            SeedTemplatePackage(
                template = OpdTemplateEntity(
                    diagnosisName = "Upper Respiratory Tract Infection (URTI)",
                    specialty = "General Medicine / ENT",
                    aliasesCsv = "cold cough, throat pain, sali, upper respiratory infection, viral rhinitis",
                    followUpPlan = "Review in 3–5 days if cough or fever persists, or immediately if breathlessness occurs.",
                    investigationsCsv = "Complete Blood Count (CBC), Throat Swab (if exudate)",
                    adviceCsv = "Warm saline gargles 3-4 times daily; steam inhalation; adequate warm hydration.",
                    useCount = 12,
                    lastUsedAt = System.currentTimeMillis() - 86400000L,
                    isMine = 0,
                    isBuiltIn = 1,
                    caseCategory = "Respiratory"
                ),
                drugs = listOf(
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Paracetamol",
                        brandName = "Dolo 650",
                        doseStrength = "650 mg",
                        route = "PO (Oral)",
                        frequency = "QID (1-1-1-1 SOS)",
                        duration = "3-5 days",
                        instructions = "After food when fever > 38°C or body ache",
                        therapyRole = "Symptomatic Antipyretic",
                        sortOrder = 1
                    ),
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Levocetirizine",
                        brandName = "Xyzal",
                        doseStrength = "5 mg",
                        route = "PO (Oral)",
                        frequency = "HS (0-0-1 at bedtime)",
                        duration = "5 days",
                        instructions = "At bedtime for sneezing / rhinorrhea",
                        therapyRole = "Antihistaminic",
                        sortOrder = 2
                    ),
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Ambroxol + Guaifenesin + Terbutaline",
                        brandName = "Ascoril LS",
                        doseStrength = "10 ml",
                        route = "PO (Oral)",
                        frequency = "TDS (1-1-1)",
                        duration = "5 days",
                        instructions = "After food with lukewarm water",
                        therapyRole = "Mucolytic & Bronchodilator",
                        sortOrder = 3
                    )
                )
            ),

            // 2. UTI
            SeedTemplatePackage(
                template = OpdTemplateEntity(
                    diagnosisName = "Urinary Tract Infection (UTI)",
                    specialty = "Urology / General Medicine",
                    aliasesCsv = "burning urine, dysuria, urinary tract infection, urinary frequency, burning micturition",
                    followUpPlan = "Review in 48-72 hours with urine routine and culture report, or earlier if fever develops.",
                    investigationsCsv = "Urine Routine Microscopy, Urine Culture & Sensitivity",
                    adviceCsv = "Increase water intake to 2.5–3 Litres daily; maintain perineal hygiene; avoid holding urine.",
                    useCount = 10,
                    lastUsedAt = System.currentTimeMillis() - 172800000L,
                    isMine = 0,
                    isBuiltIn = 1,
                    caseCategory = "Urology"
                ),
                drugs = listOf(
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Nitrofurantoin",
                        brandName = "Urimax MF",
                        doseStrength = "100 mg",
                        route = "PO (Oral)",
                        frequency = "BD (1-0-1)",
                        duration = "5 days",
                        instructions = "After food with heavy meals",
                        therapyRole = "First-Line Urinary Antiseptic",
                        sortOrder = 1
                    ),
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Alkaline Citrate",
                        brandName = "Cital Syrup",
                        doseStrength = "10 ml",
                        route = "PO (Oral)",
                        frequency = "TDS (1-1-1)",
                        duration = "5 days",
                        instructions = "Diluted in half glass of water after meals",
                        therapyRole = "Urinary Alkalinizer",
                        sortOrder = 2
                    )
                )
            ),

            // 3. Viral Fever
            SeedTemplatePackage(
                template = OpdTemplateEntity(
                    diagnosisName = "Acute Viral Fever",
                    specialty = "General Medicine",
                    aliasesCsv = "kaichal, pyrexia, body ache, high fever, fever",
                    followUpPlan = "Review in 3 days if fever persists beyond 72h or if bleeding manifestations appear.",
                    investigationsCsv = "CBC with Platelet Count, Malaria QBC / NS1 Dengue (if endemic)",
                    adviceCsv = "Bed rest; sponging with tepid water for high temperature; oral rehydration salts.",
                    useCount = 15,
                    lastUsedAt = System.currentTimeMillis() - 43200000L,
                    isMine = 0,
                    isBuiltIn = 1,
                    caseCategory = "Infectious"
                ),
                drugs = listOf(
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Paracetamol",
                        brandName = "Calpol 650",
                        doseStrength = "650 mg",
                        route = "PO (Oral)",
                        frequency = "QID (1-1-1-1 SOS)",
                        duration = "5 days",
                        instructions = "After food when temperature > 38°C",
                        therapyRole = "Antipyretic",
                        sortOrder = 1
                    ),
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Pantoprazole",
                        brandName = "Pan 40",
                        doseStrength = "40 mg",
                        route = "PO (Oral)",
                        frequency = "OD (1-0-0)",
                        duration = "5 days",
                        instructions = "Before breakfast (30 min prior to food)",
                        therapyRole = "Gastric Mucosal Protector",
                        sortOrder = 2
                    )
                )
            ),

            // 4. AGE
            SeedTemplatePackage(
                template = OpdTemplateEntity(
                    diagnosisName = "Acute Gastroenteritis (AGE)",
                    specialty = "Gastroenterology",
                    aliasesCsv = "loose motion, gastroenteritis, diarrhea, watery stools, stomach flu",
                    followUpPlan = "Review in 48 hours or immediately if signs of severe dehydration appear.",
                    investigationsCsv = "Stool Routine, Serum Electrolytes (if severe)",
                    adviceCsv = "ORS solution after every loose stool; soft bland diet (curd rice, banana, khichdi); avoid milk.",
                    useCount = 11,
                    lastUsedAt = System.currentTimeMillis() - 100000000L,
                    isMine = 0,
                    isBuiltIn = 1,
                    caseCategory = "Gastroenterology"
                ),
                drugs = listOf(
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Racecadotril",
                        brandName = "Raceotril",
                        doseStrength = "100 mg",
                        route = "PO (Oral)",
                        frequency = "TDS (1-1-1)",
                        duration = "3 days",
                        instructions = "After food",
                        therapyRole = "Enkephalinase Inhibitor Antidiarrheal",
                        sortOrder = 1
                    ),
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Saccharomyces Boulardii",
                        brandName = "Econorm",
                        doseStrength = "250 mg",
                        route = "PO (Oral)",
                        frequency = "BD (1-0-1)",
                        duration = "5 days",
                        instructions = "Mix in water or swallow after food",
                        therapyRole = "Probiotic Restorative",
                        sortOrder = 2
                    ),
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Ondansetron",
                        brandName = "Emeset",
                        doseStrength = "4 mg",
                        route = "PO (Oral)",
                        frequency = "BD (1-0-1 SOS)",
                        duration = "3 days",
                        instructions = "Sublingual or oral as needed for nausea",
                        therapyRole = "Antiemetic",
                        sortOrder = 3
                    )
                )
            ),

            // 5. Gastritis
            SeedTemplatePackage(
                template = OpdTemplateEntity(
                    diagnosisName = "Acute Gastritis & Dyspepsia",
                    specialty = "Gastroenterology",
                    aliasesCsv = "acidity, acid reflux, heartburn, dyspepsia, peptic ulcer, gas",
                    followUpPlan = "Review in 7 days if symptoms persist.",
                    investigationsCsv = "Upper GI Endoscopy (if refractory or alarm features)",
                    adviceCsv = "Avoid spicy, fried, and citrus foods; do not lie down immediately after meals; small frequent meals.",
                    useCount = 9,
                    lastUsedAt = System.currentTimeMillis() - 250000000L,
                    isMine = 0,
                    isBuiltIn = 1,
                    caseCategory = "Gastroenterology"
                ),
                drugs = listOf(
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Pantoprazole + Domperidone",
                        brandName = "Pan D",
                        doseStrength = "40 mg / 30 mg",
                        route = "PO (Oral)",
                        frequency = "OD (1-0-0)",
                        duration = "7 days",
                        instructions = "Before breakfast (30 min prior to food)",
                        therapyRole = "PPI + Prokinetic",
                        sortOrder = 1
                    ),
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Sucralfate",
                        brandName = "Sucrafil Syrup",
                        doseStrength = "10 ml",
                        route = "PO (Oral)",
                        frequency = "QID (1-1-1-1)",
                        duration = "7 days",
                        instructions = "1 hour before meals and at bedtime",
                        therapyRole = "Cytoprotective Mucosal Barrier",
                        sortOrder = 2
                    )
                )
            ),

            // 6. Allergic Rhinitis
            SeedTemplatePackage(
                template = OpdTemplateEntity(
                    diagnosisName = "Allergic Rhinitis",
                    specialty = "ENT / Allergy",
                    aliasesCsv = "sneezing, running nose, allergy, hay fever, allergic cold",
                    followUpPlan = "Review in 2 weeks.",
                    investigationsCsv = "Absolute Eosinophil Count, Serum IgE",
                    adviceCsv = "Identify and avoid known allergens (dust mites, pollen); use face masks in dusty environments.",
                    useCount = 7,
                    lastUsedAt = System.currentTimeMillis() - 300000000L,
                    isMine = 0,
                    isBuiltIn = 1,
                    caseCategory = "ENT"
                ),
                drugs = listOf(
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Bilastine",
                        brandName = "Bilasure",
                        doseStrength = "20 mg",
                        route = "PO (Oral)",
                        frequency = "OD (1-0-0)",
                        duration = "10 days",
                        instructions = "1 hour before breakfast on empty stomach",
                        therapyRole = "Non-sedating Antihistaminic",
                        sortOrder = 1
                    ),
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Mometasone Furoate Nasal Spray",
                        brandName = "Metaspray",
                        doseStrength = "50 mcg / spray",
                        route = "Nasal",
                        frequency = "BD (1 puff in each nostril twice daily)",
                        duration = "14 days",
                        instructions = "Prime spray before first use; direct away from nasal septum",
                        therapyRole = "Intranasal Corticosteroid",
                        sortOrder = 2
                    )
                )
            ),

            // 7. Migraine
            SeedTemplatePackage(
                template = OpdTemplateEntity(
                    diagnosisName = "Migraine Headache",
                    specialty = "Neurology",
                    aliasesCsv = "severe headache, unilateral headache, throbbing headache, photophobia",
                    followUpPlan = "Review in 2 weeks or maintain headache diary.",
                    investigationsCsv = "MRI Brain / CT (if atypical red flags present)",
                    adviceCsv = "Rest in a quiet, dark room during acute attacks; avoid known triggers (caffeine withdrawal, bright lights, stress).",
                    useCount = 8,
                    lastUsedAt = System.currentTimeMillis() - 150000000L,
                    isMine = 0,
                    isBuiltIn = 1,
                    caseCategory = "Neurology"
                ),
                drugs = listOf(
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Naproxen Sodium",
                        brandName = "Naprosyn",
                        doseStrength = "500 mg",
                        route = "PO (Oral)",
                        frequency = "BD (1-0-1 SOS)",
                        duration = "3 days",
                        instructions = "After food at onset of migraine aura or headache",
                        therapyRole = "NSAID Acute Relief",
                        sortOrder = 1
                    ),
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Flunarizine",
                        brandName = "Sibelium",
                        doseStrength = "10 mg",
                        route = "PO (Oral)",
                        frequency = "HS (0-0-1 at bedtime)",
                        duration = "30 days",
                        instructions = "At bedtime for migraine prophylaxis",
                        therapyRole = "Calcium Channel Blocker Prophylaxis",
                        sortOrder = 2
                    )
                )
            ),

            // 8. HTN follow-up
            SeedTemplatePackage(
                template = OpdTemplateEntity(
                    diagnosisName = "Essential Hypertension Follow-up",
                    specialty = "Cardiology",
                    aliasesCsv = "hypertension, high blood pressure, bp refill, blood pressure follow-up",
                    followUpPlan = "Review in 1 month with home BP log.",
                    investigationsCsv = "Serum Creatinine, Serum Electrolytes, ECG, Lipid Profile",
                    adviceCsv = "Low sodium diet; regular aerobic exercise (30 min/day); medication adherence.",
                    useCount = 14,
                    lastUsedAt = System.currentTimeMillis() - 60000000L,
                    isMine = 0,
                    isBuiltIn = 1,
                    caseCategory = "Cardiology"
                ),
                drugs = listOf(
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Telmisartan",
                        brandName = "Telma 40",
                        doseStrength = "40 mg",
                        route = "PO (Oral)",
                        frequency = "OD (1-0-0)",
                        duration = "30 days",
                        instructions = "Morning with or without food",
                        therapyRole = "ARBs Antihypertensive",
                        sortOrder = 1
                    )
                )
            ),

            // 9. DM follow-up
            SeedTemplatePackage(
                template = OpdTemplateEntity(
                    diagnosisName = "Type 2 Diabetes Mellitus Follow-up",
                    specialty = "Endocrinology",
                    aliasesCsv = "diabetes, blood sugar check, diabetes mellitus, sugar refill",
                    followUpPlan = "Review in 1 month with fasting/PP blood glucose and HbA1c.",
                    investigationsCsv = "HbA1c, Fasting Blood Glucose, Urine Albumin-Creatinine Ratio, Lipid Profile",
                    adviceCsv = "Diabetic diet (low glycemic index carbs, high fiber); daily brisk walking; foot care.",
                    useCount = 13,
                    lastUsedAt = System.currentTimeMillis() - 70000000L,
                    isMine = 0,
                    isBuiltIn = 1,
                    caseCategory = "Endocrinology"
                ),
                drugs = listOf(
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Metformin Hydrochloride SR",
                        brandName = "Glycomet SR",
                        doseStrength = "500 mg",
                        route = "PO (Oral)",
                        frequency = "BD (1-0-1)",
                        duration = "30 days",
                        instructions = "Immediately after dinner and breakfast",
                        therapyRole = "Biguanide Antidiabetic",
                        sortOrder = 1
                    )
                )
            ),

            // 10. Anemia
            SeedTemplatePackage(
                template = OpdTemplateEntity(
                    diagnosisName = "Iron Deficiency Anemia",
                    specialty = "Hematology / General Medicine",
                    aliasesCsv = "iron deficiency, low hemoglobin, weakness, pallor, fatigue",
                    followUpPlan = "Review in 4 weeks with repeat Complete Blood Count.",
                    investigationsCsv = "CBC, Serum Iron, Total Iron Binding Capacity (TIBC), Serum Ferritin",
                    adviceCsv = "Include green leafy vegetables, citrus fruits (vitamin C enhances iron absorption); avoid tea/coffee immediately with meals.",
                    useCount = 6,
                    lastUsedAt = System.currentTimeMillis() - 350000000L,
                    isMine = 0,
                    isBuiltIn = 1,
                    caseCategory = "Hematology"
                ),
                drugs = listOf(
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Ferrous Ascorbate + Folic Acid",
                        brandName = "Orofer XT",
                        doseStrength = "100 mg elemental iron",
                        route = "PO (Oral)",
                        frequency = "OD (1-0-0)",
                        duration = "30 days",
                        instructions = "After food with lemon water or orange juice",
                        therapyRole = "Hematinic Supplement",
                        sortOrder = 1
                    )
                )
            ),

            // 11. Scabies
            SeedTemplatePackage(
                template = OpdTemplateEntity(
                    diagnosisName = "Scabies Infestation",
                    specialty = "Dermatology",
                    aliasesCsv = "itching, night itching, skin mites, burrows, severe pruritus",
                    followUpPlan = "Review in 1 week. Treat all household contacts simultaneously.",
                    investigationsCsv = "Clinical examination / Skin Scraping (if needed)",
                    adviceCsv = "Apply permethrin lotion from neck down to soles at night, wash off after 8-12 hours; wash all clothes/bedding in hot water.",
                    useCount = 5,
                    lastUsedAt = System.currentTimeMillis() - 400000000L,
                    isMine = 0,
                    isBuiltIn = 1,
                    caseCategory = "Dermatology"
                ),
                drugs = listOf(
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Permethrin 5% Cream",
                        brandName = "Scabper",
                        doseStrength = "5% w/v",
                        route = "Topical",
                        frequency = "Single application at night (repeat in 7 days if needed)",
                        duration = "1 application",
                        instructions = "Apply over entire body from neck down; leave for 8-12h then wash",
                        therapyRole = "Scabicide Topical",
                        sortOrder = 1
                    ),
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Hydroxyzine",
                        brandName = "Atarax",
                        doseStrength = "25 mg",
                        route = "PO (Oral)",
                        frequency = "HS (0-0-1 at bedtime)",
                        duration = "5 days",
                        instructions = "At bedtime for nocturnal pruritus relief",
                        therapyRole = "Antipruritic Sedative Antihistaminic",
                        sortOrder = 2
                    )
                )
            ),

            // 12. Cellulitis
            SeedTemplatePackage(
                template = OpdTemplateEntity(
                    diagnosisName = "Cellulitis / Skin & Soft Tissue Infection",
                    specialty = "Dermatology / Surgery",
                    aliasesCsv = "skin infection, localized swelling, red skin, warm leg infection, cellulitis",
                    followUpPlan = "Review in 48 hours to assess erythema regression.",
                    investigationsCsv = "CBC, Random Blood Sugar, Wound Swab Culture (if ulcerated)",
                    adviceCsv = "Elevate affected limb; mark margins of erythema with pen to track spread; rest.",
                    useCount = 7,
                    lastUsedAt = System.currentTimeMillis() - 180000000L,
                    isMine = 0,
                    isBuiltIn = 1,
                    caseCategory = "Dermatology"
                ),
                drugs = listOf(
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Amoxycillin + Potassium Clavulanate",
                        brandName = "Augmentin 625 DUO",
                        doseStrength = "625 mg",
                        route = "PO (Oral)",
                        frequency = "BD (1-0-1)",
                        duration = "7 days",
                        instructions = "Start of meals to minimize GI side effects",
                        therapyRole = "Broad-Spectrum Antibiotic",
                        sortOrder = 1
                    ),
                    TemplateDrugEntity(
                        templateId = 0L,
                        genericName = "Pantoprazole",
                        brandName = "Pan 40",
                        doseStrength = "40 mg",
                        route = "PO (Oral)",
                        frequency = "OD (1-0-0)",
                        duration = "7 days",
                        instructions = "Before breakfast",
                        therapyRole = "Gastric Protection",
                        sortOrder = 2
                    )
                )
            )
        )
    }
}
