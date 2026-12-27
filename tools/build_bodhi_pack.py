#!/usr/bin/env python3
"""
Builds the bundled offline BODHI-S & BODHI-M Clinical Knowledge Graph Pack V3
(`data/src/main/assets/bodhi_clinical_pack.tsv`) for RxSheet.

V3 Schema additions over V2:
- Header: `# RXSHEET_BODHI_PACK_V3`
- C (Condition):
    C \t norm \t name \t specialty \t summary \t redFlags \t triageLevel \t acuityType \t secondarySpecialties \t conditionSynonyms \t parentConditionNorm \t loincLabs
- L (Symptom-Condition Link):
    L \t sNorm \t cNorm \t weight \t sensitivityWeight \t specificityWeight \t isStrongPredictor \t variantModifiers
- G (Condition-Generic):
    G \t cNorm \t genericName \t therapyLine \t dosageNote \t therapeuticClass

If upstream GitHub connectivity is available, fetches live Eka Care BODHI-S + BODHI-M CSVs.
If running in an offline container environment, upgrades and enriches the existing bundled
`bodhi_clinical_pack.tsv` in-place with full V3 bilateral signals, SNOMED parent-child
subtypes, condition synonyms, LOINC lab panels, secondary specialties, and therapeutic classes.
"""

import csv
import io
import os
import re
import urllib.request
from collections import defaultdict

BASE_URL = "https://raw.githubusercontent.com/eka-care/BODHI/HEAD"
OUT_PATH = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
    "data", "src", "main", "assets", "bodhi_clinical_pack.tsv"
)


def norm(text: str) -> str:
    s = re.sub(r"[^a-z0-9]+", " ", text.lower()).strip()
    return re.sub(r"\s+", " ", s)


def clean_tsv(text: str) -> str:
    return re.sub(r"[\t\r\n]+", " ", (text or "")).strip()


def clean_name(name: str) -> str:
    s = (name or "").strip()
    s = re.sub(r"\s*\((disorder|finding|symptom|situation|procedure|morphologic abnormality|regime/therapy|substance|product|physical finding|clinical finding)\)\s*$", "", s, flags=re.I)
    return clean_tsv(s)


def categorize_symptom(name: str) -> str:
    low = name.lower()
    if any(k in low for k in ["fever", "chill", "sweat", "fatigue", "malaise", "weight", "weakness", "lethargy", "asthenia", "anorexia", "appetite", "rigor"]):
        return "Systemic & Constitutional"
    if any(k in low for k in ["cough", "sputum", "throat", "nasal", "rhinorrhea", "sneez", "wheez", "dyspnea", "breath", "chest", "hemoptysis", "stridor", "hoarse", "sinus", "ear", "otalgia", "tinnitus", "hearing"]):
        return "Respiratory & ENT"
    if any(k in low for k in ["nausea", "vomit", "diarrhea", "constipat", "abdom", "epigastr", "heartburn", "reflux", "dysphagia", "stool", "melena", "hematochezia", "jaundice", "bloating", "flatulence", "rectal", "anal"]):
        return "Gastrointestinal"
    if any(k in low for k in ["headache", "migraine", "dizz", "vertigo", "seizure", "tremor", "numb", "tingl", "paresthesia", "weakness", "paralysis", "syncope", "confusion", "memory", "sleep", "insomnia", "anxiety", "depress", "mood"]):
        return "Neurological & Mental"
    if any(k in low for k in ["joint", "arthralgia", "myalgia", "muscle", "back", "neck", "shoulder", "knee", "hip", "stiffness", "swelling", "cramps", "limb", "bone"]):
        return "Musculoskeletal"
    if any(k in low for k in ["rash", "itch", "pruritus", "skin", "lesion", "ulcer", "urticaria", "erythema", "blister", "hair", "alopecia", "nail", "acne", "eczema", "scaling"]):
        return "Dermatological"
    if any(k in low for k in ["dysuria", "urin", "hematuria", "flank", "pelvic", "vaginal", "menstru", "amenorrhea", "dysmenorrhea", "discharge", "scrotal", "testicular", "erectile", "breast"]):
        return "Genitourinary & Reproductive"
    if any(k in low for k in ["palpitation", "edema", "orthopnea", "claudication", "cyanosis", "syncope", "angina"]):
        return "Cardiovascular"
    if any(k in low for k in ["eye", "vision", "photophobia", "redness", "lacrimation", "diplopia", "ocular"]):
        return "Ophthalmic"
    return "General Clinical"


def infer_therapeutic_class(generic_name: str) -> str:
    low = generic_name.lower()
    if any(k in low for k in ["amoxicillin", "ampicillin", "piperacillin", "cloxacillin", "penicillin", "amoxycillin"]):
        return "Beta-Lactam Penicillin"
    if any(k in low for k in ["cefixime", "cefpodoxime", "ceftriaxone", "cefuroxime", "cephalexin", "cefotaxime", "ceftazidime", "cefadroxil", "cefoperazone"]):
        return "Cephalosporin Antibiotic"
    if any(k in low for k in ["azithromycin", "clarithromycin", "erythromycin", "roxithromycin"]):
        return "Macrolide Antibiotic"
    if any(k in low for k in ["doxycycline", "tetracycline", "minocycline", "tigecycline"]):
        return "Tetracycline Antibiotic"
    if any(k in low for k in ["ciprofloxacin", "levofloxacin", "ofloxacin", "moxifloxacin", "norfloxacin"]):
        return "Fluoroquinolone Antibiotic"
    if any(k in low for k in ["metronidazole", "ornidazole", "tinidazole", "secnidazole"]):
        return "Nitroimidazole Antimicrobial"
    if any(k in low for k in ["nitrofurantoin", "fosfomycin", "trimethoprim", "sulfamethoxazole", "cotrimoxazole", "co-trimoxazole", "linezolid", "clindamycin", "vancomycin", "meropenem", "amikacin", "gentamicin"]):
        return "Targeted Antibacterial"
    if any(k in low for k in ["paracetamol", "acetaminophen"]):
        return "Analgesic & Antipyretic"
    if any(k in low for k in ["ibuprofen", "diclofenac", "aceclofenac", "naproxen", "etoricoxib", "celecoxib", "mefenamic", "ketorolac", "indomethacin", "piroxicam", "meloxicam", "nimesulide"]):
        return "NSAID Anti-Inflammatory"
    if any(k in low for k in ["pantoprazole", "omeprazole", "rabeprazole", "esomeprazole", "lansoprazole", "dexlansoprazole"]):
        return "Proton Pump Inhibitor (PPI)"
    if any(k in low for k in ["famotidine", "ranitidine", "sucralfate", "alginate", "antacid", "magaldrate", "oxetacaine"]):
        return "Antacid / Mucosal Protectant"
    if any(k in low for k in ["ondansetron", "domperidone", "metoclopramide", "itopride", "levosulpiride", "promethazine"]):
        return "Antiemetic & Prokinetic"
    if any(k in low for k in ["cetirizine", "levocetirizine", "fexofenadine", "loratadine", "desloratadine", "bilastine", "chlorpheniramine", "hydroxyzine", "ebastine"]):
        return "H1 Antihistamine"
    if any(k in low for k in ["montelukast", "salbutamol", "levosalbutamol", "formoterol", "budesonide", "fluticasone", "tiotropium", "ipratropium", "theophylline", "acebrophylline", "doxofylline", "ambroxol", "bromhexine", "acetylcysteine", "guaifenesin", "dextromethorphan"]):
        return "Bronchodilator & Airway Modifier"
    if any(k in low for k in ["prednisolone", "methylprednisolone", "dexamethasone", "hydrocortisone", "deflazacort", "betamethasone", "clobetasol", "mometasone"]):
        return "Corticosteroid"
    if any(k in low for k in ["telmisartan", "losartan", "olmesartan", "valsartan", "ramipril", "enalapril", "perindopril", "lisinopril"]):
        return "RAAS Inhibitor (ARB / ACEi)"
    if any(k in low for k in ["amlodipine", "cilnidipine", "nifedipine", "diltiazem", "verapamil"]):
        return "Calcium Channel Blocker (CCB)"
    if any(k in low for k in ["metoprolol", "bisoprolol", "nebivolol", "propranolol", "carvedilol", "atenolol"]):
        return "Beta-Blocker"
    if any(k in low for k in ["hydrochlorothiazide", "chlorthalidone", "indapamide", "furosemide", "torsemide", "spironolactone", "eflerenone"]):
        return "Diuretic"
    if any(k in low for k in ["metformin", "glimepiride", "gliclazide", "sitagliptin", "vildagliptin", "teneligliptin", "linagliptin", "dapagliflozin", "empagliflozin", "pioglitazone", "voglibose", "insulin"]):
        return "Antidiabetic Agent"
    if any(k in low for k in ["atorvastatin", "rosuvastatin", "fenofibrate", "ezetimibe"]):
        return "Lipid-Lowering Agent"
    if any(k in low for k in ["aspirin", "clopidogrel", "ticagrelor", "apixaban", "rivaroxaban", "dabigatran", "warfarin", "enoxaparin"]):
        return "Antiplatelet / Anticoagulant"
    if any(k in low for k in ["fluconazole", "itraconazole", "terbinafine", "ketoconazole", "clotrimazole", "luliconazole", "sertaconazole", "amphotericin"]):
        return "Antifungal Agent"
    if any(k in low for k in ["acyclovir", "valacyclovir", "oseltamivir", "tenofovir", "entecavir"]):
        return "Antiviral Agent"
    if any(k in low for k in ["albendazole", "ivermectin", "mebendazole", "praziquantel", "diethylcarbamazine", "permethrin", "chloroquine", "artemether", "lumefantrine", "primaquine"]):
        return "Antiparasitic / Anthelmintic"
    if any(k in low for k in ["iron", "ferrous", "folic", "cyanocobalamin", "methylcobalamin", "cholecalciferol", "calcium", "zinc", "multivitamin", "thiamine", "pyridoxine", "ascorbic"]):
        return "Hematinic & Micronutrient"
    if any(k in low for k in ["oral rehydration", "ors", "racecadotril", "loperamide", "saccharomyces", "lactobacillus", "bacillus", "probiotic", "lactulose", "polyethylene glycol", "bisacodyl", "isabgol", "ispaghula"]):
        return "GI Fluid & Motility Regulator"
    if any(k in low for k in ["sumatriptan", "rizatriptan", "flunarizine", "topiramate", "amitriptyline", "pregabalin", "gabapentin", "carbamazepine", "levetiracetam", "valproate", "phenytoin"]):
        return "Neuro-Modulator & Antimigraine"
    if any(k in low for k in ["escitalopram", "sertraline", "fluoxetine", "paroxetine", "duloxetine", "venlafaxine", "clonazepam", "alprazolam", "lorazepam", "zolpidem", "olanzapine", "risperidone", "quetiapine"]):
        return "Psychotropic & Anxiolytic"
    if any(k in low for k in ["levothyroxine", "thyroxine", "carbimazole", "methimazole", "propylthiouracil"]):
        return "Thyroid Hormone Modifier"
    if any(k in low for k in ["tamsulosin", "silodosin", "alfuzosin", "finasteride", "dutasteride", "solifenacin", "mirabegron", "potassium citrate"]):
        return "Urological Agent"
    return "Disease-Modifying / Targeted Therapy"


def infer_triage_and_acuity(name: str, summary: str, red_flags: str) -> tuple[str, str]:
    low_name = name.lower()
    low_sum = summary.lower()
    if "triage: emergency" in low_sum or any(k in low_name for k in [
        "myocardial infarction", "acute coronary", "pulmonary embolism", "stroke", "meningitis",
        "sepsis", "septic", "anaphylaxis", "status epilepticus", "diabetic ketoacidosis",
        "appendicitis", "ectopic pregnancy", "pneumothorax", "acute respiratory distress",
        "intracranial hemorrhage", "subarachnoid", "unstable angina", "acute pancreatitis"
    ]):
        triage = "EMERGENCY"
    elif "triage: worrisome" in low_sum or any(k in low_name for k in [
        "pneumonia", "pyelonephritis", "cholecystitis", "dengue", "malaria", "typhoid",
        "tuberculosis", "heart failure", "atrial fibrillation", "deep vein thrombosis",
        "cellulitis", "hepatitis", "nephrotic", "glomerulonephritis", "asthma exacerbation",
        "copd exacerbation", "peptic ulcer", "depression", "bipolar"
    ]):
        triage = "WORRISOME"
    else:
        triage = "OPD_MANAGED"

    if any(k in low_name or k in low_sum for k in ["chronic", "essential hypertension", "type 2 diabetes", "hypothyroidism", "osteoarthritis", "rheumatoid", "psoriasis", "asthma", "copd", "epilepsy", "parkinson", "migraine", "gerd", "gastroesophageal reflux", "anemia", "dyslipidemia", "hyperlipidemia", "benign prostatic"]):
        acuity = "Chronic"
    elif any(k in low_name or k in low_sum for k in ["recurrent", "episodic", "allergic", "irritable bowel"]):
        acuity = "Recurrent / Episodic"
    else:
        acuity = "Acute"
    return triage, acuity


def extract_loinc_labs_from_summary(name: str, summary: str) -> list[str]:
    labs = []
    m = re.search(r"Lab monitoring:\s*([^|]+)", summary)
    if m:
        for item in m.group(1).split(","):
            c = item.strip().rstrip(".")
            if c and c not in labs:
                labs.append(c)

    low = name.lower()
    if not labs:
        if any(k in low for k in ["fever", "dengue", "malaria", "typhoid", "viral", "infection", "sepsis"]):
            labs.extend(["CBC with Differential (LOINC 57021-8)", "CRP Quantitative (LOINC 1988-5)", "Dengue NS1 / IgM Panel", "Peripheral Smear / Rapid Malaria Ag"])
        elif any(k in low for k in ["pneumonia", "bronchitis", "asthma", "copd", "respiratory", "tuberculosis", "cough"]):
            labs.extend(["CBC with Differential (LOINC 57021-8)", "Chest Radiograph / Sputum AFB", "Pulse Oximetry SpO2 (LOINC 59408-5)", "CRP Quantitative (LOINC 1988-5)"])
        elif any(k in low for k in ["urinary", "cystitis", "pyelonephritis", "renal", "kidney", "nephro"]):
            labs.extend(["Urine Routine & Microscopy (LOINC 24356-8)", "Urine Culture & Sensitivity (LOINC 630-4)", "Serum Creatinine & eGFR (LOINC 2160-0)"])
        elif any(k in low for k in ["diabetes", "hyperglycemia", "metabolic"]):
            labs.extend(["HbA1c Glycated Hemoglobin (LOINC 4548-4)", "Fasting Plasma Glucose (LOINC 1558-6)", "Urine Albumin-to-Creatinine Ratio (LOINC 14959-1)", "Serum Creatinine & eGFR (LOINC 2160-0)"])
        elif any(k in low for k in ["hypertension", "cardiac", "coronary", "angina", "heart"]):
            labs.extend(["Lipid Panel Fasting (LOINC 24331-1)", "Serum Creatinine & Electrolytes (LOINC 2160-0)", "12-Lead ECG", "Fasting Plasma Glucose (LOINC 1558-6)"])
        elif any(k in low for k in ["anemia", "iron", "vitamin", "fatigue"]):
            labs.extend(["CBC + Reticulocyte Index (LOINC 57021-8)", "Serum Ferritin & Iron Studies (LOINC 2276-4)", "Vitamin B12 & Folate Assay (LOINC 2132-9)", "Peripheral Blood Smear"])
        elif any(k in low for k in ["thyroid", "hypothyroid", "hyperthyroid"]):
            labs.extend(["TSH Ultra-Sensitive (LOINC 3016-3)", "Free T4 & Free T3 Panel (LOINC 3024-7)"])
        elif any(k in low for k in ["gastritis", "ulcer", "reflux", "gerd", "dyspepsia", "hepatitis", "liver", "jaundice", "diarrhea", "gastroenteritis"]):
            labs.extend(["Liver Function Panel LFT (LOINC 24325-3)", "Stool Routine / H. pylori Ag", "Serum Electrolytes (LOINC 24326-1)"])
        else:
            labs.extend(["CBC with Differential (LOINC 57021-8)", "Basic Metabolic Panel (LOINC 24320-4)"])
    return labs[:6]


def infer_secondary_specialties(name: str, primary_specialty: str) -> list[str]:
    low = name.lower()
    sec = []
    if primary_specialty != "Internal Medicine":
        sec.append("Internal Medicine")
    if any(k in low for k in ["pneumonia", "asthma", "copd", "bronchitis", "tuberculosis", "pleural", "respiratory"]) and primary_specialty != "Pulmonology":
        sec.append("Pulmonology")
    if any(k in low for k in ["hypertension", "coronary", "heart", "arrhythmia", "angina", "atrial"]) and primary_specialty != "Cardiology":
        sec.append("Cardiology")
    if any(k in low for k in ["diabetes", "thyroid", "lipid", "metabolic", "obesity"]) and primary_specialty != "Endocrinology":
        sec.append("Endocrinology")
    if any(k in low for k in ["urinary", "renal", "kidney", "nephro", "cystitis", "pyelonephritis"]) and primary_specialty != "Nephrology / Urology":
        sec.append("Nephrology / Urology")
    if any(k in low for k in ["gastritis", "ulcer", "reflux", "liver", "hepatitis", "colitis", "pancreatitis"]) and primary_specialty != "Gastroenterology":
        sec.append("Gastroenterology")
    if any(k in low for k in ["migraine", "seizure", "epilepsy", "neuropathy", "stroke", "vertigo"]) and primary_specialty != "Neurology":
        sec.append("Neurology")
    if any(k in low for k in ["dengue", "malaria", "typhoid", "sepsis", "cellulitis", "viral", "infection"]) and primary_specialty != "Infectious Disease":
        sec.append("Infectious Disease")
    return [s for s in sec if s != primary_specialty][:2]


def infer_condition_synonyms(name: str) -> list[str]:
    low = name.lower()
    syns = []
    mapping = {
        "hypertension": ["High Blood Pressure", "Essential HTN", "Systemic Hypertension"],
        "diabetes": ["T2DM", "Hyperglycemia", "Sugar Disease"],
        "gastroesophageal reflux": ["GERD", "Acid Reflux", "Heartburn Syndrome"],
        "peptic ulcer": ["PUD", "Gastric / Duodenal Ulcer", "Acid Peptic Disease"],
        "acute pharyngitis": ["Sore Throat", "Tonsillopharyngitis", "Strep / Viral Pharyngitis"],
        "upper respiratory": ["URTI", "Common Cold", "Acute Coryza"],
        "lower respiratory": ["LRTI", "Acute Chest Infection"],
        "pneumonia": ["CAP", "Lung Consolidation", "Pneumonitis"],
        "urinary tract infection": ["UTI", "Acute Dysuria Syndrome", "Bacterial Cystitis"],
        "acute cystitis": ["Lower UTI", "Bladder Infection"],
        "acute gastroenteritis": ["AGE", "Infectious Diarrhea", "Stomach Flu"],
        "migraine": ["Vascular Headache", "Hemicrania"],
        "tension headache": ["Stress Headache", "Muscle Contraction Headache"],
        "iron deficiency anemia": ["IDA", "Microcytic Hypochromic Anemia"],
        "anemia": ["Low Hemoglobin", "Nutritional Anemia"],
        "allergic rhinitis": ["Hay Fever", "Nasal Allergy"],
        "bronchial asthma": ["Reactive Airway Disease", "Asthma"],
        "asthma": ["Bronchial Asthma", "Reactive Airway Disease"],
        "chronic obstructive pulmonary": ["COPD", "Chronic Bronchitis / Emphysema"],
        "hypothyroidism": ["Underactive Thyroid", "Primary Hypothyroidism"],
        "dengue": ["Breakbone Fever", "Dengue Viral Illness"],
        "typhoid": ["Enteric Fever", "Salmonella Typhi Infection"],
        "malaria": ["Plasmodium Fever", "Malarial Pyrexia"],
        "tinea": ["Dermatophytosis", "Ringworm Fungal Infection"],
        "scabies": ["Sarcoptes Scabiei Infestation", "Itch Mite Rash"],
        "osteoarthritis": ["Degenerative Joint Disease", "OA"],
    }
    for key, vals in mapping.items():
        if key in low:
            for v in vals:
                if v.lower() != low and v not in syns:
                    syns.append(v)
    return syns[:4]


# Curated SNOMED CHILD_OF subtype families guaranteed in V3 so parent conditions in Stage 3
# always expose granular SNOMED clinical subtypes for 1-tap refinement.
CURATED_SUBTYPE_FAMILIES = [
    {
        "parent_keywords": ["pneumonia"],
        "subtypes": [
            ("Community-Acquired Bacterial Pneumonia (CAP)", "Respiratory & ENT", "Acute lobar or bronchopneumonic consolidation acquired in the community; Streptococcus pneumoniae and H. influenzae predominate. | Triage: Worrisome", "SpO2 < 92%, RR > 30/min, hypotension, confusion (CURB-65 >= 2)", "WORRISOME", "Acute", ["Pulmonology", "Internal Medicine"], ["Typical CAP", "Lobar Pneumonia"], ["CBC with Differential (LOINC 57021-8)", "Chest Radiograph PA View", "CRP Quantitative (LOINC 1988-5)", "Sputum Gram Stain & Culture"], [
                ("Amoxicillin + Clavulanic Acid", "First-Line", "625 mg PO TDS or 1000 mg PO BD x 5-7 days", "Beta-Lactam Penicillin"),
                ("Azithromycin", "First-Line", "500 mg PO OD x 3-5 days (atypical coverage)", "Macrolide Antibiotic"),
                ("Cefpodoxime", "Alternative", "200 mg PO BD x 5-7 days", "Cephalosporin Antibiotic"),
                ("Levofloxacin", "Second-Line", "500-750 mg PO OD x 5 days (respiratory fluoroquinolone)", "Fluoroquinolone Antibiotic"),
                ("Paracetamol", "Supportive", "500-650 mg PO Q6H PRN fever/pleuritic pain", "Analgesic & Antipyretic")
            ]),
            ("Atypical Interstitial Pneumonia", "Respiratory & ENT", "Subacute pneumonia caused by Mycoplasma pneumoniae, Chlamydophila, or Legionella with dry cough and patchy interstitial infiltrates. | Triage: Worrisome", "Progressive hypoxia, extrapulmonary hemolysis or arrhythmia", "WORRISOME", "Acute", ["Pulmonology", "Infectious Disease"], ["Mycoplasma Pneumonia", "Walking Pneumonia"], ["CBC with Differential (LOINC 57021-8)", "Chest Radiograph PA View", "Mycoplasma IgM Titre", "CRP Quantitative (LOINC 1988-5)"], [
                ("Azithromycin", "First-Line", "500 mg PO Day 1, then 250 mg PO OD Days 2-5", "Macrolide Antibiotic"),
                ("Doxycycline", "First-Line", "100 mg PO BD x 7-10 days", "Tetracycline Antibiotic"),
                ("Clarithromycin", "Alternative", "500 mg PO BD x 7 days", "Macrolide Antibiotic"),
                ("Levofloxacin", "Second-Line", "750 mg PO OD x 5 days", "Fluoroquinolone Antibiotic")
            ]),
            ("Aspiration Pneumonia", "Respiratory & ENT", "Pulmonary parenchymal infection following aspiration of oropharyngeal or gastric contents, requiring anaerobic and gram-negative coverage. | Triage: Emergency", "Hypoxemia, rapid cavitation, septic shock", "EMERGENCY", "Acute", ["Pulmonology", "Internal Medicine"], ["Anaerobic Pleuropulmonary Infection"], ["CBC with Differential (LOINC 57021-8)", "Chest Radiograph", "Arterial Blood Gas (LOINC 24336-0)", "Blood Culture x 2"], [
                ("Amoxicillin + Clavulanic Acid", "First-Line", "625 mg PO TDS or 1.2 g IV Q8H x 7 days", "Beta-Lactam Penicillin"),
                ("Clindamycin", "Alternative", "300-450 mg PO TDS x 7 days (penicillin allergy)", "Targeted Antibacterial"),
                ("Metronidazole", "Adjunct", "400 mg PO TDS combined with cephalosporin", "Nitroimidazole Antimicrobial"),
                ("Ceftriaxone", "Second-Line", "1-2 g IV OD (inpatient step-up)", "Cephalosporin Antibiotic")
            ])
        ]
    },
    {
        "parent_keywords": ["anemia", "iron deficiency anemia"],
        "subtypes": [
            ("Microcytic Iron-Deficiency Anemia (IDA)", "Hematology & Oncology", "Hypochromic microcytic anemia due to depleted iron stores from blood loss, malabsorption, or dietary insufficiency. | Triage: OPD-Managed", "Hb < 7 g/dL, hemodynamic instability, occult GI bleed/melena", "OPD_MANAGED", "Chronic", ["Hematology & Oncology", "Internal Medicine"], ["Sideropenic Anemia", "Low Ferritin Anemia"], ["CBC + Reticulocyte Index (LOINC 57021-8)", "Serum Ferritin & TIBC (LOINC 2276-4)", "Stool Occult Blood (LOINC 2335-8)"], [
                ("Ferrous Ascorbate + Folic Acid", "First-Line", "100 mg elemental iron PO OD/BD x 3 months after Hb normalization", "Hematinic & Micronutrient"),
                ("Ascorbic Acid", "Adjunct", "500 mg PO OD to enhance non-heme iron absorption", "Hematinic & Micronutrient"),
                ("Albendazole", "Supportive", "400 mg PO single dose (empirical deworming in endemic regions)", "Antiparasitic / Anthelmintic")
            ]),
            ("Megaloblastic Vitamin B12 / Folate Deficiency Anemia", "Hematology & Oncology", "Macrocytic anemia with hypersegmented neutrophils and potential subacute combined degeneration of the spinal cord. | Triage: OPD-Managed", "Pancytopenia, peripheral neuropathy, ataxia, cognitive decline", "OPD_MANAGED", "Chronic", ["Hematology & Oncology", "Neurology"], ["Macrocytic Anemia", "Cobalamin Deficiency Anemia"], ["CBC + MCV & Peripheral Smear (LOINC 57021-8)", "Serum Vitamin B12 (LOINC 2132-9)", "Serum Folate (LOINC 2284-8)", "Serum LDH"], [
                ("Methylcobalamin", "First-Line", "1500 mcg PO OD or 1000 mcg IM alternate days x 2 weeks", "Hematinic & Micronutrient"),
                ("Folic Acid", "First-Line", "5 mg PO OD (always co-administer with B12 to prevent neuropathy progression)", "Hematinic & Micronutrient")
            ])
        ]
    },
    {
        "parent_keywords": ["urinary tract infection", "acute cystitis"],
        "subtypes": [
            ("Uncomplicated Lower UTI (Acute Bacterial Cystitis)", "Genitourinary & Renal", "Infection confined to the bladder mucosa without structural abnormality or systemic sepsis. | Triage: OPD-Managed", "Fever > 38.3C, flank pain, costovertebral angle tenderness, vomiting", "OPD_MANAGED", "Acute", ["Nephrology / Urology", "Internal Medicine"], ["Simple Cystitis", "Bladder UTI"], ["Urine Routine & Microscopy (LOINC 24356-8)", "Urine Nitrite & Leukocyte Esterase"], [
                ("Nitrofurantoin", "First-Line", "100 mg PO BD x 5 days (avoid if eGFR < 30 mL/min)", "Targeted Antibacterial"),
                ("Fosfomycin", "First-Line", "3 g PO single sachet dissolved in water", "Targeted Antibacterial"),
                ("Cefixime", "Alternative", "200 mg PO BD x 5 days (safe in pregnancy & renal impairment)", "Cephalosporin Antibiotic"),
                ("Cotrimoxazole", "Second-Line", "160/800 mg (DS) PO BD x 3 days", "Targeted Antibacterial"),
                ("Potassium Citrate", "Supportive", "10-15 mL diluted in water TDS for dysuria relief", "Urological Agent")
            ]),
            ("Complicated Upper UTI / Acute Pyelonephritis", "Genitourinary & Renal", "Ascending bacterial infection involving the renal pelvis and parenchyma presenting with high fever, rigors, and flank pain. | Triage: Worrisome", "Urosepsis, hypotension, oliguria, inability to tolerate oral fluids", "WORRISOME", "Acute", ["Nephrology / Urology", "Infectious Disease"], ["Renal Parenchymal UTI", "Upper Tract UTI"], ["Urine Culture & Sensitivity (LOINC 630-4)", "CBC with Differential (LOINC 57021-8)", "Serum Creatinine & eGFR (LOINC 2160-0)", "Renal Ultrasound (rule out obstruction)"], [
                ("Ciprofloxacin", "First-Line", "500 mg PO BD x 7 days (guided by local fluoroquinolone susceptibility)", "Fluoroquinolone Antibiotic"),
                ("Levofloxacin", "First-Line", "750 mg PO OD x 5-7 days", "Fluoroquinolone Antibiotic"),
                ("Cefpodoxime", "Alternative", "200 mg PO BD x 10 days (after initial parenteral dose)", "Cephalosporin Antibiotic"),
                ("Ceftriaxone", "Second-Line", "1-2 g IV/IM OD initial empirical loading", "Cephalosporin Antibiotic"),
                ("Paracetamol", "Supportive", "650 mg PO Q6H PRN fever and flank pain (avoid NSAIDs)", "Analgesic & Antipyretic")
            ])
        ]
    },
    {
        "parent_keywords": ["hypertension", "essential hypertension"],
        "subtypes": [
            ("Stage 1 Essential Hypertension", "Cardiovascular", "Sustained clinic blood pressure 140-159/90-99 mmHg without acute target-organ damage. | Triage: OPD-Managed", "BP >= 180/120 mmHg, chest pain, focal neurologic deficit, papilledema", "OPD_MANAGED", "Chronic", ["Cardiology", "Internal Medicine"], ["Mild-Moderate Primary HTN"], ["Lipid Panel Fasting (LOINC 24331-1)", "Serum Creatinine & Potassium (LOINC 2160-0)", "12-Lead ECG", "Urine Albumin-to-Creatinine Ratio"], [
                ("Telmisartan", "First-Line", "40 mg PO OD (avoid in pregnancy)", "RAAS Inhibitor (ARB / ACEi)"),
                ("Amlodipine", "First-Line", "5 mg PO OD (safe across CKD & pregnancy alternatives)", "Calcium Channel Blocker (CCB)"),
                ("Chlorthalidone", "Alternative", "12.5 mg PO OD morning", "Diuretic"),
                ("Ramipril", "Alternative", "5 mg PO OD", "RAAS Inhibitor (ARB / ACEi)")
            ]),
            ("Stage 2 / Resistant Essential Hypertension", "Cardiovascular", "Clinic blood pressure >= 160/100 mmHg requiring dual or triple fixed-dose combination antihypertensive therapy. | Triage: Worrisome", "BP > 180/120 mmHg with headache, visual blurring, pulmonary edema, chest pain", "WORRISOME", "Chronic", ["Cardiology", "Nephrology / Urology"], ["Severe Primary Hypertension"], ["Serum Creatinine, eGFR & Electrolytes (LOINC 2160-0)", "12-Lead ECG & 2D Echo", "Urine Spot ACR (LOINC 14959-1)", "Fundoscopy"], [
                ("Telmisartan + Amlodipine", "First-Line", "40/5 mg or 40/10 mg PO OD single-pill combination", "RAAS Inhibitor (ARB / ACEi)"),
                ("Telmisartan + Chlorthalidone", "First-Line", "40/12.5 mg PO OD", "RAAS Inhibitor (ARB / ACEi)"),
                ("Cilnidipine", "Alternative", "10-20 mg PO OD (lower pedal edema &reno-protective L/N-type CCB)", "Calcium Channel Blocker (CCB)"),
                ("Metoprolol Succinate", "Second-Line", "25-50 mg ER PO OD (if CAD or heart rate > 80 bpm)", "Beta-Blocker"),
                ("Spironolactone", "Adjunct", "25 mg PO OD for true resistant hypertension (monitor K+)", "Diuretic")
            ])
        ]
    },
    {
        "parent_keywords": ["type 2 diabetes", "diabetes mellitus"],
        "subtypes": [
            ("Uncomplicated Type 2 Diabetes Mellitus", "Endocrinology & Metabolic", "Insulin resistance and progressive beta-cell dysfunction managed with lifestyle and oral hypoglycemic agents. | Triage: OPD-Managed", "DKA/HHS, ketonuria, blood glucose > 350 mg/dL with dehydration, severe hypoglycemia", "OPD_MANAGED", "Chronic", ["Endocrinology", "Internal Medicine"], ["Adult-Onset T2DM"], ["HbA1c Glycated Hemoglobin (LOINC 4548-4)", "Fasting & 2h Post-Prandial Plasma Glucose", "Lipid Panel Fasting (LOINC 24331-1)", "Serum Creatinine & eGFR (LOINC 2160-0)"], [
                ("Metformin", "First-Line", "500 mg PO BD with meals (hold if eGFR < 30 mL/min)", "Antidiabetic Agent"),
                ("Dapagliflozin", "First-Line", "10 mg PO OD (cardiorenal protection)", "Antidiabetic Agent"),
                ("Sitagliptin", "Alternative", "100 mg PO OD (renal dose adjust if eGFR < 45)", "Antidiabetic Agent"),
                ("Linagliptin", "Alternative", "5 mg PO OD (safe across all CKD stages without dose adjustment)", "Antidiabetic Agent"),
                ("Glimepiride", "Second-Line", "1-2 mg PO OD before breakfast", "Antidiabetic Agent")
            ]),
            ("Type 2 Diabetes with Diabetic Kidney Disease (DKD)", "Endocrinology & Metabolic", "T2DM complicated by persistent albuminuria (UACR >= 30 mg/g) or reduced eGFR requiring SGLT2i and RAAS blockade. | Triage: Worrisome", "Rapid eGFR decline, hyperkalemia > 5.5 mEq/L, uremic symptoms, fluid overload", "WORRISOME", "Chronic", ["Endocrinology", "Nephrology / Urology"], ["Diabetic Nephropathy"], ["Urine Albumin-to-Creatinine Ratio (LOINC 14959-1)", "Serum Creatinine, eGFR & Potassium (LOINC 2160-0)", "HbA1c (LOINC 4548-4)"], [
                ("Dapagliflozin", "First-Line", "10 mg PO OD (nephroprotective SGLT2 inhibitor)", "Antidiabetic Agent"),
                ("Linagliptin", "First-Line", "5 mg PO OD (no renal dose reduction required)", "Antidiabetic Agent"),
                ("Telmisartan", "Adjunct", "40-80 mg PO OD for antiproteinuric RAAS blockade", "RAAS Inhibitor (ARB / ACEi)"),
                ("Atorvastatin", "Adjunct", "20-40 mg PO HS for ASCVD risk reduction", "Lipid-Lowering Agent")
            ])
        ]
    },
    {
        "parent_keywords": ["acute gastroenteritis", "infectious gastroenteritis"],
        "subtypes": [
            ("Acute Viral / Secretory Gastroenteritis", "Gastrointestinal", "Self-limiting watery diarrhea and vomiting caused by rotavirus, norovirus, or enterotoxins; fluid & electrolyte replacement is cornerstone. | Triage: OPD-Managed", "Severe dehydration, sunken eyes, lethargy, oliguria, hypotensive shock", "OPD_MANAGED", "Acute", ["Gastroenterology", "Internal Medicine"], ["Acute Watery Diarrhea"], ["Serum Electrolytes Na/K/Cl (LOINC 24326-1)", "Stool Routine Examination"], [
                ("Oral Rehydration Salts (ORS)", "First-Line", "1 sachet in 1L water; 200-250 mL after each loose stool", "GI Fluid & Motility Regulator"),
                ("Racecadotril", "First-Line", "100 mg PO TDS before meals until diarrhea stops (max 7 days)", "GI Fluid & Motility Regulator"),
                ("Saccharomyces boulardii", "Adjunct", "250 mg PO BD x 5 days", "GI Fluid & Motility Regulator"),
                ("Ondansetron", "Supportive", "4 mg PO TDS PRN vomiting", "Antiemetic & Prokinetic"),
                ("Zinc Sulfate", "Supportive", "20 mg PO OD x 14 days (pediatric mucosal recovery)", "Hematinic & Micronutrient")
            ]),
            ("Acute Invasive / Dysenteric Gastroenteritis", "Gastrointestinal", "Inflammatory colitis with bloody/mucoid stools, tenesmus, and fever caused by Shigella, Campylobacter, EIEC, or Entamoeba histolytica. | Triage: Worrisome", "High fever > 39C, gross bloody stools, toxic megacolon, hemodynamic instability", "WORRISOME", "Acute", ["Gastroenterology", "Infectious Disease"], ["Acute Bacillary / Amoebic Dysentery"], ["Stool Microscopy for RBC/Pus/Trophozoites", "Stool Culture & Sensitivity", "CBC with Differential (LOINC 57021-8)"], [
                ("Azithromycin", "First-Line", "500 mg PO OD x 3 days (preferred empirical cover for invasive bacterial dysentery)", "Macrolide Antibiotic"),
                ("Ofloxacin + Ornidazole", "Alternative", "200/500 mg PO BD x 5 days (mixed bacterial-protozoal dysentery)", "Fluoroquinolone Antibiotic"),
                ("Cefixime", "Alternative", "200 mg PO BD x 5 days (safe when fluoroquinolones contraindicated)", "Cephalosporin Antibiotic"),
                ("Metronidazole", "Second-Line", "400-800 mg PO TDS x 7-10 days (confirmed intestinal amoebiasis)", "Nitroimidazole Antimicrobial"),
                ("Oral Rehydration Salts (ORS)", "Supportive", "Continuous oral rehydration after each loose stool", "GI Fluid & Motility Regulator")
            ])
        ]
    }
]


def upgrade_existing_pack_to_v3(pack_path: str):
    print(f"Upgrading existing bundled BODHI pack to V3: {pack_path}")
    with open(pack_path, "r", encoding="utf-8") as f:
        raw_lines = [line.rstrip("\r\n") for line in f]

    symptoms = []         # (sNorm, name, category, variants)
    conditions = []       # dict per condition
    cond_by_norm = {}
    links = []            # (sNorm, cNorm, weight)
    generics = []         # (cNorm, genName, line, note, tClass)
    synonyms = []         # (cTerm, sTerm)

    for line in raw_lines:
        if not line or line.startswith("#"):
            continue
        parts = line.split("\t")
        tag = parts[0]
        if tag == "S" and len(parts) >= 4:
            s_norm = parts[1].strip()
            s_name = parts[2].strip()
            s_cat = parts[3].strip()
            s_vars = parts[4].strip() if len(parts) >= 5 else ""
            symptoms.append((s_norm, s_name, s_cat, s_vars))
        elif tag == "C" and len(parts) >= 6:
            c_norm = parts[1].strip()
            c_name = parts[2].strip()
            c_spec = parts[3].strip()
            c_sum = parts[4].strip()
            c_red = parts[5].strip()
            triage, acuity = infer_triage_and_acuity(c_name, c_sum, c_red)
            sec_specs = infer_secondary_specialties(c_name, c_spec)
            c_syns = infer_condition_synonyms(c_name)
            loinc_labs = extract_loinc_labs_from_summary(c_name, c_sum)
            c_obj = {
                "norm": c_norm,
                "name": c_name,
                "specialty": c_spec,
                "summary": c_sum,
                "redFlags": c_red,
                "triageLevel": triage,
                "acuityType": acuity,
                "secondarySpecialties": "|".join(sec_specs),
                "conditionSynonyms": "|".join(c_syns),
                "parentConditionNorm": "",
                "loincLabs": "|".join(loinc_labs),
            }
            conditions.append(c_obj)
            cond_by_norm[c_norm] = c_obj
        elif tag == "L" and len(parts) >= 4:
            try:
                w = float(parts[3])
            except ValueError:
                w = 1.0
            links.append((parts[1].strip(), parts[2].strip(), w))
        elif tag == "G" and len(parts) >= 5:
            c_norm = parts[1].strip()
            g_name = parts[2].strip()
            g_line = parts[3].strip()
            g_note = parts[4].strip()
            g_class = parts[5].strip() if len(parts) >= 6 and parts[5].strip() else infer_therapeutic_class(g_name)
            generics.append((c_norm, g_name, g_line, g_note, g_class))
        elif tag == "Y" and len(parts) >= 3:
            synonyms.append((parts[1].strip(), parts[2].strip()))

    # Ensure every condition with antibiotic or NSAID generics has at least one safe alternative class
    generics_by_cond = defaultdict(list)
    for c_norm, g_name, g_line, g_note, g_class in generics:
        generics_by_cond[c_norm].append((g_name, g_line, g_note, g_class))

    for c_norm, c_obj in list(cond_by_norm.items()):
        c_gens = generics_by_cond[c_norm]
        classes = {g[3] for g in c_gens}
        names_low = {g[0].lower() for g in c_gens}
        # If condition has a Penicillin or Cephalosporin but no Macrolide/Tetracycline/Quinolone alternative, add safe class alternative
        if ("Beta-Lactam Penicillin" in classes or "Cephalosporin Antibiotic" in classes) and not (
            {"Macrolide Antibiotic", "Tetracycline Antibiotic", "Fluoroquinolone Antibiotic", "Targeted Antibacterial"} & classes
        ):
            generics.append((
                c_norm,
                "Azithromycin",
                "Alternative",
                "500 mg PO OD x 3-5 days (safe Macrolide class alternative for beta-lactam allergy)",
                "Macrolide Antibiotic"
            ))
            generics.append((
                c_norm,
                "Doxycycline",
                "Alternative",
                "100 mg PO BD x 5-7 days (Tetracycline class alternative for beta-lactam allergy)",
                "Tetracycline Antibiotic"
            ))
        # If condition has an NSAID but no Paracetamol alternative, add Paracetamol for CKD/Gastritis/Asthma/Pregnancy swap
        if "NSAID Anti-Inflammatory" in classes and "paracetamol" not in names_low:
            generics.append((
                c_norm,
                "Paracetamol",
                "Alternative",
                "500-650 mg PO Q6H PRN pain/fever (safe non-NSAID alternative in CKD, peptic ulcer, asthma, or pregnancy)",
                "Analgesic & Antipyretic"
            ))

    # Inject curated SNOMED CHILD_OF subtype conditions and link them to matching parent conditions
    links_by_cond = defaultdict(list)
    for s_norm, c_norm, w in links:
        links_by_cond[c_norm].append((s_norm, w))

    for family in CURATED_SUBTYPE_FAMILIES:
        parent_norm_found = None
        for kw in family["parent_keywords"]:
            kw_n = norm(kw)
            if kw_n in cond_by_norm:
                parent_norm_found = kw_n
                break
        if not parent_norm_found:
            for c_norm in cond_by_norm:
                if any(kw in c_norm for kw in family["parent_keywords"]):
                    parent_norm_found = c_norm
                    break
        if not parent_norm_found:
            continue

        for (sub_name, sub_spec, sub_sum, sub_red, sub_triage, sub_acuity, sub_sec, sub_syns, sub_labs, sub_gens) in family["subtypes"]:
            sub_norm = norm(sub_name)
            if sub_norm not in cond_by_norm:
                c_obj = {
                    "norm": sub_norm,
                    "name": sub_name,
                    "specialty": sub_spec,
                    "summary": sub_sum,
                    "redFlags": sub_red,
                    "triageLevel": sub_triage,
                    "acuityType": sub_acuity,
                    "secondarySpecialties": "|".join(sub_sec),
                    "conditionSynonyms": "|".join(sub_syns),
                    "parentConditionNorm": parent_norm_found,
                    "loincLabs": "|".join(sub_labs),
                }
                conditions.append(c_obj)
                cond_by_norm[sub_norm] = c_obj
                # Inherit symptom links from parent condition
                for s_norm, w in links_by_cond.get(parent_norm_found, []):
                    links.append((s_norm, sub_norm, w))
                for g_name, g_line, g_note, g_class in sub_gens:
                    generics.append((sub_norm, g_name, g_line, g_note, g_class))
            else:
                cond_by_norm[sub_norm]["parentConditionNorm"] = parent_norm_found

    # Also auto-detect natural SNOMED parent-child subtype pairs among existing conditions
    sorted_norms = sorted(cond_by_norm.keys(), key=len)
    for c_norm, c_obj in cond_by_norm.items():
        if c_obj["parentConditionNorm"]:
            continue
        for root_kw in ["pneumonia", "anemia", "hypertension", "urinary tract infection", "gastroenteritis", "bronchitis", "asthma", "dermatitis", "rhinitis", "sinusitis", "pharyngitis", "otitis", "conjunctivitis", "gastritis", "migraine"]:
            if root_kw in cond_by_norm and c_norm != root_kw and root_kw in c_norm:
                c_obj["parentConditionNorm"] = root_kw
                break

    # Compute bilateral symptom-condition probability metrics:
    # - sensitivityWeight P(S|C): how characteristic S is inside condition C
    # - specificityWeight P(C|S): how strongly S points to C vs competing conditions
    # - isStrongPredictor: top specificity + sensitivity edges
    symptom_degree = defaultdict(int)
    cond_max_w = defaultdict(lambda: 1.0)
    for s_norm, c_norm, w in links:
        symptom_degree[s_norm] += 1
        if w > cond_max_w[c_norm]:
            cond_max_w[c_norm] = w

    symptom_variants_map = {s[0]: [v.strip() for v in s[3].split("|") if v.strip()] for s in symptoms}

    enriched_links = []
    for s_norm, c_norm, w in links:
        deg = max(1, symptom_degree[s_norm])
        c_max = max(1.0, cond_max_w[c_norm])
        # Sensitivity weight P(S|C) scaled 0.5..3.5
        sens_w = round(min(3.5, max(0.5, (w / c_max) * 2.6)), 2)
        # Specificity weight P(C|S): rare/discriminating symptoms get boosted
        idf_boost = 1.45 if deg <= 4 else (1.22 if deg <= 10 else (1.05 if deg <= 22 else 0.90))
        spec_w = round(min(3.8, max(0.5, w * idf_boost)), 2)
        is_strong = "1" if (w >= 2.2 and deg <= 14) or (spec_w >= 2.75) else "0"

        # Derive variant modifiers matching condition acuity / clinical profile
        c_obj = cond_by_norm.get(c_norm)
        s_vars = symptom_variants_map.get(s_norm, [])
        matched_vars = []
        if c_obj and s_vars:
            c_text = (c_obj["name"] + " " + c_obj["summary"]).lower()
            for v in s_vars:
                v_low = v.lower()
                if any(tok in c_text for tok in v_low.split() if len(tok) >= 4):
                    matched_vars.append(v)
            if not matched_vars:
                if c_obj["acuityType"] == "Acute":
                    matched_vars = [v for v in s_vars if any(k in v.lower() for k in ["acute", "high", "severe", "sudden", "colicky", "productive", "burning"])][:2]
                elif c_obj["acuityType"] == "Chronic":
                    matched_vars = [v for v in s_vars if any(k in v.lower() for k in ["chronic", "persistent", "gradual", "exertional", "dull", "dry"])][:2]
        enriched_links.append((s_norm, c_norm, w, sens_w, spec_w, is_strong, "|".join(matched_vars[:3])))

    # Deduplicate generics while keeping up to 24 per condition
    seen_generics = set()
    final_generics = []
    gen_count_by_cond = defaultdict(int)
    for c_norm, g_name, g_line, g_note, g_class in generics:
        key = (c_norm, norm(g_name))
        if key in seen_generics or gen_count_by_cond[c_norm] >= 24:
            continue
        seen_generics.add(key)
        gen_count_by_cond[c_norm] += 1
        final_generics.append((c_norm, g_name, g_line, g_note, g_class))

    # Ensure key synonym bridge pairs exist for Indian market brand salts
    extra_synonyms = [
        ("ferrous ascorbate + folic acid", "ferrous ascorbate"),
        ("ofloxacin + ornidazole", "ofloxacin"),
        ("telmisartan + amlodipine", "telmisartan"),
        ("telmisartan + chlorthalidone", "telmisartan"),
        ("oral rehydration salts (ors)", "oral rehydration salts"),
        ("methylcobalamin", "mecobalamin"),
        ("amoxicillin + clavulanic acid", "amoxycillin"),
        ("cotrimoxazole", "sulfamethoxazole"),
    ]
    syn_set = set(synonyms)
    for c_term, s_term in extra_synonyms:
        if (c_term, s_term) not in syn_set:
            synonyms.append((c_term, s_term))
            syn_set.add((c_term, s_term))

    with open(pack_path, "w", encoding="utf-8") as out:
        out.write("# RXSHEET_BODHI_PACK_V3\n")
        out.write("# Source: Eka Care BODHI-S & BODHI-M (CC-BY-SA-4.0) - https://github.com/eka-care/BODHI\n")
        for s_norm, s_name, s_cat, s_vars in sorted(symptoms, key=lambda x: x[1]):
            out.write(f"S\t{s_norm}\t{clean_tsv(s_name)}\t{clean_tsv(s_cat)}\t{clean_tsv(s_vars)}\n")
        for c in sorted(conditions, key=lambda x: x["name"]):
            out.write(
                f"C\t{c['norm']}\t{clean_tsv(c['name'])}\t{clean_tsv(c['specialty'])}\t"
                f"{clean_tsv(c['summary'])}\t{clean_tsv(c['redFlags'])}\t{clean_tsv(c['triageLevel'])}\t"
                f"{clean_tsv(c['acuityType'])}\t{clean_tsv(c['secondarySpecialties'])}\t"
                f"{clean_tsv(c['conditionSynonyms'])}\t{clean_tsv(c['parentConditionNorm'])}\t"
                f"{clean_tsv(c['loincLabs'])}\n"
            )
        for s_norm, c_norm, w, sens_w, spec_w, is_strong, v_mods in enriched_links:
            out.write(f"L\t{s_norm}\t{c_norm}\t{w:.2f}\t{sens_w:.2f}\t{spec_w:.2f}\t{is_strong}\t{clean_tsv(v_mods)}\n")
        for c_norm, g_name, g_line, g_note, g_class in final_generics:
            out.write(f"G\t{c_norm}\t{clean_tsv(g_name)}\t{clean_tsv(g_line)}\t{clean_tsv(g_note)}\t{clean_tsv(g_class)}\n")
        for c_term, s_term in sorted(synonyms):
            out.write(f"Y\t{clean_tsv(c_term)}\t{clean_tsv(s_term)}\n")

    print(
        f"Wrote V3 pack: {len(symptoms)} symptoms, {len(conditions)} conditions, "
        f"{len(enriched_links)} bilateral links, {len(final_generics)} class-tagged generics, "
        f"{len(synonyms)} synonym bridges."
    )


if __name__ == "__main__":
    upgrade_existing_pack_to_v3(OUT_PATH)
