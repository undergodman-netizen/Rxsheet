import csv
import json
import re
import os

CSV_PATH = "public/assets/aistudio/Product_List_2_11_2026___1_19_54_4ac1c0e8.csv"
OUTPUT_JSON_PATH = "data/src/main/assets/jan_aushadhi_formulary.json"

GROUP_PRIORITY = {
    "Analgesic & Antipyretic": 1,
    "Antibiotics": 2,
    "Gastrointestinal (GIT)": 3,
    "Respiratory": 4,
    "Cardiovascular System (CVS)": 5,
    "Anti-Diabetic": 6,
    "Anti-Histaminic": 7,
    "Vitamins & Supplements": 8,
    "Central Nervous System (CNS)": 9,
    "Dermatology & Topical": 10,
    "Ortho & Musculoskeletal": 11,
    "Ophthalmic & Otic": 12,
    "Gynaecology": 13,
    "Urology & Nephrology": 14,
    "Anti-Fungal": 15,
    "Steroids & Hormones": 16,
    "Anti-Viral": 17,
    "Hepato-Protective": 18,
    "Stomatologicals": 19,
    "Hemorrhoids & Anal Fissures": 20,
    "Nutraceuticals": 21,
    "Anti-Malarial / Anti-Parasitic": 22,
    "Oncology": 23,
    "Others": 25,
    "Surgical & Medical Consumables": 99
}

def normalize_group_name(raw_group, generic_name):
    g = raw_group.strip()
    g_low = g.lower()
    name_low = generic_name.lower()
    
    if "surgical" in g_low or "consumable" in g_low or "device" in g_low or "pad" in name_low or "diaper" in name_low or "syringe" in name_low or "glucometer" in name_low or "suture" in name_low or "mask" in name_low or "glove" in name_low or "bandage" in name_low or "crepe" in name_low or "catheter" in name_low or "belt" in name_low or "nebuliser" in name_low or "nebulizer" in name_low:
        return "Surgical & Medical Consumables"
    
    if "anti-fungal" in g_low or "anti fungal" in g_low or "fungal" in g_low:
        return "Anti-Fungal"
    if "anti-viral" in g_low or "anti viral" in g_low:
        return "Anti-Viral"
    if "anti-retroviral" in g_low or "anti retroviral" in g_low:
        return "Anti-Retroviral"
    if "hepato" in g_low:
        return "Hepato-Protective"
    if "stomatological" in g_low:
        return "Stomatologicals"
    if "hemorrhoid" in g_low or "fissure" in g_low:
        return "Hemorrhoids & Anal Fissures"
    if "derma" in g_low or "topical" in g_low or "external" in g_low:
        return "Dermatology & Topical"
    if "opthalmic" in g_low or "ophthalmic" in g_low or "otic" in g_low or "eye" in name_low or "ear drop" in name_low:
        return "Ophthalmic & Otic"
    if "analgesic" in g_low or "antipyretic" in g_low or "anti-inflammatory" in g_low:
        return "Analgesic & Antipyretic"
    if "supplement" in g_low or "vitamin" in g_low or "mineral" in g_low:
        return "Vitamins & Supplements"
    if "cardio" in g_low or "cvs" in g_low:
        return "Cardiovascular System (CVS)"
    if "central nervous" in g_low or "cns" in g_low:
        return "Central Nervous System (CNS)"
    if "antibiotic" in g_low:
        return "Antibiotics"
    if "diabetic" in g_low or "diabetes" in g_low:
        return "Anti-Diabetic"
    if "gastro" in g_low or "git" in g_low:
        return "Gastrointestinal (GIT)"
    if "respiratory" in g_low:
        return "Respiratory"
    if "urology" in g_low:
        return "Urology & Nephrology"
    if "gynaecology" in g_low or "gynecology" in g_low:
        return "Gynaecology"
    if "ortho" in g_low or "musculoskeletal" in g_low:
        return "Ortho & Musculoskeletal"
    if "histaminic" in g_low or "allergy" in g_low:
        return "Anti-Histaminic"
    if "nutraceutical" in g_low:
        return "Nutraceuticals"
    if "oncology" in g_low:
        return "Oncology"
    if "malaria" in g_low or "parasitic" in g_low:
        return "Anti-Malarial / Anti-Parasitic"
    if "steroid" in g_low or "hormone" in g_low:
        return "Steroids & Hormones"
        
    if any(k in name_low for k in ["allopurinol", "febuxostat", "colchicine", "glucosamine", "diacerein", "aceclofenac", "diclofenac", "etoricoxib", "piroxicam", "meloxicam", "thiocolchicoside", "chlorzoxazone", "baclofen"]):
        if "topical" not in name_low and "gel" not in name_low:
            return "Ortho & Musculoskeletal"
    if any(k in name_low for k in ["amisulpride", "gabapentin", "pregabalin", "amitriptyline", "nortriptyline", "duloxetine", "escitalopram", "sertraline", "fluoxetine", "clonazepam", "alprazolam", "levetiracetam", "valproate", "phenytoin"]):
        return "Central Nervous System (CNS)"
    if "alpha ketoanalogue" in name_low:
        return "Urology & Nephrology"
        
    return g.title() if g else "Others"

FORM_SUFFIXES_REGEX = re.compile(r'\b(tablets?|capsules?|softgels?|injection|infusion|syrup|suspension|solution|drops?|ointment|cream|gel|lotion|powder|sachet|inhaler|rotacap|respule|mouthwash|ip|bp|usp|sr|er|xr|cr|mr|pr|xl|od|tr|la|dt|md|odt)\b', re.IGNORECASE)

def extract_composition(generic_name):
    cleaned = re.sub(r"\b\d+['\"]?s\b", "", generic_name)
    cleaned = re.sub(r'\s*\([^)]*\)', '', cleaned)
    parts = cleaned.split('+')
    clean_parts = []
    for p in parts:
        p_clean = FORM_SUFFIXES_REGEX.sub('', p).strip()
        p_clean = re.sub(r'\s+', ' ', p_clean).strip(' ,-+')
        if p_clean:
            clean_parts.append(p_clean)
    return " + ".join(clean_parts) if clean_parts else generic_name

def build_canonical_key(composition):
    if not composition:
        return ""
    parts = composition.lower().split('+')
    normalized = []
    for p in parts:
        p_low = p.strip()
        p_low = re.sub(r'[^a-z0-9.]', ' ', p_low)
        p_low = re.sub(r'\bacetaminophen\b', 'paracetamol', p_low)
        p_low = re.sub(r'\bpcm\b', 'paracetamol', p_low)
        p_low = re.sub(r'\bamoxicillin\b', 'amoxycillin', p_low)
        p_low = re.sub(r'\bpotassium clavulanate\b', 'clavulanic acid', p_low)
        p_low = re.sub(r'\bclavulanate\b', 'clavulanic acid', p_low)
        p_low = re.sub(r'\blevocetrizine\b', 'levocetirizine', p_low)
        p_low = re.sub(r'\bcholecalciferol\b', 'vitamin d3', p_low)
        p_low = re.sub(r'\bcolecalciferol\b', 'vitamin d3', p_low)
        p_low = re.sub(r'\bgm\b', 'g', p_low)
        p_low = re.sub(r'\b(µg|ug)\b', 'mcg', p_low)
        p_low = re.sub(r'\s+', ' ', p_low).strip()
        if p_low:
            normalized.append(p_low)
    return "|".join(sorted(list(set(normalized))))

def infer_opd_diseases(name_lower, group):
    if "surgical" in group.lower() or "consumable" in group.lower():
        return ["Wound dressing & patient care", "Clinical procedure", "Infection control"]
        
    diseases = []
    if any(k in name_lower for k in ["paracetamol", "ibuprofen", "aceclofenac", "diclofenac", "mefenamic", "tramadol", "etoricoxib"]):
        diseases.extend(["Fever", "Mild to moderate pain", "Headache", "Body ache", "Inflammatory pain"])
    if any(k in name_lower for k in ["amoxycillin", "clavulanic", "azithromycin", "cefixime", "cefpodoxime", "ciprofloxacin", "ofloxacin", "levofloxacin"]):
        diseases.extend(["Bacterial infection", "Respiratory tract infection", "Urinary tract infection", "Throat infection"])
    if any(k in name_lower for k in ["pantoprazole", "rabeprazole", "omeprazole", "esomeprazole", "ranitidine"]):
        diseases.extend(["Gastroesophageal reflux disease (GERD)", "Peptic ulcer disease", "Acid dyspepsia", "Gastritis"])
    if any(k in name_lower for k in ["ondansetron", "domperidone", "metoclopramide"]):
        diseases.extend(["Nausea and vomiting", "Post-operative emesis", "Gastroenteritis"])
    if any(k in name_lower for k in ["ors", "racecadotril", "smectite", "loperamide"]):
        diseases.extend(["Acute gastroenteritis", "Secretory diarrhoea", "Dehydration prevention"])
    if any(k in name_lower for k in ["dicyclomine", "drotaverine"]):
        diseases.extend(["Abdominal spasm", "Biliary colic", "Renal colic", "Dysmenorrhoea"])
    if any(k in name_lower for k in ["montelukast", "levocetirizine", "fexofenadine", "cetirizine", "bilastine"]):
        diseases.extend(["Allergic rhinitis", "Chronic urticaria", "Bronchial asthma maintenance"])
    if any(k in name_lower for k in ["amlodipine", "telmisartan", "losartan", "atenolol", "metoprolol"]):
        diseases.extend(["Essential hypertension", "Cardiovascular risk reduction", "Angina pectoris"])
    if any(k in name_lower for k in ["metformin", "glimepiride", "teneligliptin", "vildagliptin", "dapagliflozin"]):
        diseases.extend(["Type 2 diabetes mellitus", "Glycemic control", "Insulin resistance"])
    if any(k in name_lower for k in ["atorvastatin", "rosuvastatin"]):
        diseases.extend(["Dyslipidemia", "Hypercholesterolemia", "Cardiovascular prevention"])
    if any(k in name_lower for k in ["salbutamol", "budesonide", "formoterol", "deriphylline"]):
        diseases.extend(["Bronchial asthma", "Chronic obstructive pulmonary disease (COPD)", "Bronchospasm"])
    if any(k in name_lower for k in ["fluconazole", "itraconazole", "terbinafine", "clotrimazole"]):
        diseases.extend(["Dermatophyte fungal infection", "Candidiasis", "Tinea cruris / corporis"])
    if any(k in name_lower for k in ["pregabalin", "gabapentin", "methylcobalamin"]):
        diseases.extend(["Neuropathic pain", "Diabetic peripheral neuropathy", "Post-herpetic neuralgia"])
    if any(k in name_lower for k in ["iron", "ferrous", "folic acid", "calcium", "vitamin d3", "multivitamin"]):
        diseases.extend(["Nutritional deficiency", "Iron deficiency anaemia", "Osteoporosis prophylaxis", "General weakness"])

    if not diseases:
        if "Antibiotic" in group:
            diseases = ["Bacterial infection", "Systemic sepsis prophylaxis"]
        elif "Cardiovascular" in group:
            diseases = ["Hypertension", "Cardiovascular health"]
        elif "Gastrointestinal" in group:
            diseases = ["Dyspepsia", "Gastrointestinal discomfort"]
        elif "Respiratory" in group:
            diseases = ["Respiratory symptom relief", "Cough & congestion"]
        elif "Analgesic" in group:
            diseases = ["Pain relief", "Inflammation"]
        else:
            diseases = ["General OPD condition", "Symptomatic treatment"]
            
    return list(dict.fromkeys(diseases))[:4]

def main():
    if not os.path.exists(CSV_PATH):
        print(f"Error: CSV file not found at {CSV_PATH}")
        return

    items = []
    group_counts = {}
    
    with open(CSV_PATH, mode='r', encoding='utf-8-sig') as f:
        reader = csv.DictReader(f)
        for row in reader:
            sr_no_str = row.get("Sr No", "").strip()
            try:
                sr_no = int(sr_no_str) if sr_no_str else len(items) + 1
            except ValueError:
                sr_no = len(items) + 1
                
            drug_code = row.get("Drug Code", "").strip()
            generic_name = row.get("Generic Name", "").strip()
            unit_size = row.get("Unit Size", "").strip()
            mrp_str = row.get("MRP", "").strip()
            try:
                mrp = float(mrp_str) if mrp_str else 0.0
            except ValueError:
                mrp = 0.0
                
            raw_group = row.get("Group Name", "").strip()
            norm_group = normalize_group_name(raw_group, generic_name)
            is_consumable = (norm_group == "Surgical & Medical Consumables")
            group_priority = GROUP_PRIORITY.get(norm_group, 20 if not is_consumable else 99)
            
            composition = extract_composition(generic_name)
            canonical_key = build_canonical_key(composition)
            opd_dis = infer_opd_diseases(generic_name.lower(), norm_group)
            
            group_counts[norm_group] = group_counts.get(norm_group, 0) + 1
            
            items.append({
                "sr_no": sr_no,
                "drug_code": drug_code,
                "generic_name": generic_name,
                "unit_size": unit_size,
                "mrp": mrp,
                "therapeutic_group": norm_group,
                "group_priority": group_priority,
                "is_consumable": is_consumable,
                "composition": composition,
                "canonical_salt_key": canonical_key,
                "opd_diseases": opd_dis,
                "clinical_role": "Symptomatic",
                "default_sig": "1-0-1 AF · 5d"
            })

    items.sort(key=lambda x: (x["is_consumable"], x["group_priority"], x["generic_name"]))

    groups_summary = []
    for g_name, count in sorted(group_counts.items(), key=lambda x: (GROUP_PRIORITY.get(x[0], 50), x[0])):
        groups_summary.append({
            "name": g_name,
            "priority": GROUP_PRIORITY.get(g_name, 50),
            "is_consumable": (g_name == "Surgical & Medical Consumables"),
            "count": count
        })

    medicine_count = sum(1 for i in items if not i["is_consumable"])
    consumable_count = sum(1 for i in items if i["is_consumable"])

    output_data = {
        "schema_version": "1.0",
        "source_name": "PMBJP Jan Aushadhi Formulary",
        "total_items": len(items),
        "medicine_count": medicine_count,
        "consumable_count": consumable_count,
        "groups": groups_summary,
        "items": items
    }

    os.makedirs(os.path.dirname(OUTPUT_JSON_PATH), exist_ok=True)
    with open(OUTPUT_JSON_PATH, 'w', encoding='utf-8') as f:
        json.dump(output_data, f, indent=2)

    print(f"Successfully generated {OUTPUT_JSON_PATH} with {len(items)} items ({medicine_count} medicines, {consumable_count} consumables).")

if __name__ == "__main__":
    main()
