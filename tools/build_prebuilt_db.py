#!/usr/bin/env python3
"""
Deterministic offline compiler for RxSheet prebuilt Room v9 SQLite database.

Reads the exact Room-exported schema JSON (`data/schemas/com.example.data.local.RxSheetDatabase/9.json`)
for 100% DDL, index, FTS4 trigger, and `room_master_table` identityHash parity, ingests 100% of
the bundled clinical datasets (Indian Medicine DB, Jan Aushadhi PMBJP Formulary, BODHI Clinical
Pack, and Indian Adult OPD Clinical Protocols), rebuilds and optimizes all 4 FTS4 indexes, runs
ANALYZE + VACUUM, verifies integrity, and emits `data/src/main/assets/rxsheet_prebuilt_v9.dbgz`.
"""

import csv
import gzip
import json
import math
import os
import re
import shutil
import sqlite3
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS_DIR = ROOT / "data" / "src" / "main" / "assets"
SCHEMA_JSON = ROOT / "data" / "schemas" / "com.example.data.local.RxSheetDatabase" / "9.json"
CSV_GZ_PATH = ASSETS_DIR / "indian_medicine_data.csvgz"
JAN_AUSHADHI_JSON = ASSETS_DIR / "jan_aushadhi_formulary.json"
BODHI_TSV_PATH = ASSETS_DIR / "bodhi_clinical_pack.tsv"
ADULT_OPD_JSON = ASSETS_DIR / "indian_adult_opd_clinical_db_v2.json"
OUT_DBGZ = ASSETS_DIR / "rxsheet_prebuilt_v9.dbgz"
TMP_DB = ROOT / "build" / "rxsheet_prebuilt_v9.tmp.db"

NON_ALNUM_RE = re.compile(r"[^a-z0-9]+")
MULTI_SPACE_RE = re.compile(r"\s+")
SLASH_SPACE_RE = re.compile(r"\s*/\s*")
UNIT_SPACE_RE = re.compile(r"(\d)\s*(mg|mcg|µg|ug|g|gm|ml|iu|%|w/v|w/w|v/v)\b")
TRAILING_DEC_ZERO_RE = re.compile(r"(\d+\.\d*?[1-9])0+(?=[a-z%])|(\d+)\.0+(?=[a-z%])")
TRAILING_NA_PARENS_RE = re.compile(r"\(\s*(?:na|n/a|null)\s*\)", re.IGNORECASE)
PRICE_CLEAN_RE = re.compile(r"[^0-9.]")
IU_DOT_RE = re.compile(r"(\d)i\.u\.?\b")
UNITS_RE = re.compile(r"(\d)units?\b")
HALF_G_RE = re.compile(r"\b0\.5g\b(?!/)")
QUARTER_G_RE = re.compile(r"\b0\.25g\b(?!/)")
THOUSAND_MG_RE = re.compile(r"\b1000mg\b(?!/)")

SALT_ALIAS_REPLACEMENTS = [
    (re.compile(r"\bparacetamol\s*/\s*acetaminophen\b"), "paracetamol"),
    (re.compile(r"\bacetaminophen\s*/\s*paracetamol\b"), "paracetamol"),
    (re.compile(r"\bacetaminophen\b"), "paracetamol"),
    (re.compile(r"\bpcm\b"), "paracetamol"),
    (re.compile(r"\bamoxicillin\b"), "amoxycillin"),
    (re.compile(r"\bpotassium\s+clavulanate\b"), "clavulanic acid"),
    (re.compile(r"\bclavulanate\s+potassium\b"), "clavulanic acid"),
    (re.compile(r"\bclavulanate\b"), "clavulanic acid"),
    (re.compile(r"\blevocetrizine\b"), "levocetirizine"),
    (re.compile(r"\bcholecalciferol\b"), "vitamin d3"),
    (re.compile(r"\bcolecalciferol\b"), "vitamin d3"),
    (re.compile(r"\bfrusemide\b"), "furosemide"),
    (re.compile(r"\blignocaine\b"), "lidocaine"),
    (re.compile(r"\balbuterol\b"), "salbutamol"),
    (re.compile(r"\bphenobarbitone\b"), "phenobarbital"),
    (re.compile(r"\bglyburide\b"), "glibenclamide"),
    (re.compile(r"\badrenaline\b"), "epinephrine"),
]

STRENGTH_EXTRACTOR = re.compile(
    r"(\d+(?:\.\d+)?(?:\s*[-–/]\s*\d+(?:\.\d+)?)?\s*(?:mg|mcg|g|ml|IU|%)(?:/\S+)?)",
    re.IGNORECASE,
)
SIG_DURATION_EXTRACTOR = re.compile(
    r"[×x]\s*(\d+(?:\s*[-–]\s*\d+)?\s*[dwm](?:ays?|eeks?|onths?)?)",
    re.IGNORECASE,
)

GARBLED_TOKEN_RE = re.compile(r".*[{}<>\[\]\\|^~`]+.*")
NUMERIC_ONLY_RE = re.compile(r"^[0-9.\-+/\s]+$")
UUID_RE = re.compile(r"^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
HEX_HASH_RE = re.compile(r"^[0-9a-fA-F]{16,}$")

SEED_SYNONYM_PAIRS = [
    ("Acetaminophen", "Paracetamol"),
    ("Albuterol", "Salbutamol"),
    ("Amoxicillin", "Amoxycillin"),
    ("Amoxicillin + Clavulanic Acid", "Amoxycillin + Clavulanic Acid"),
    ("Co-Amoxiclav", "Amoxycillin + Clavulanic Acid"),
    ("Ibuprofen + Acetaminophen", "Ibuprofen + Paracetamol"),
    ("Aceclofenac + Acetaminophen", "Aceclofenac + Paracetamol"),
    ("Acetylsalicylic Acid", "Aspirin"),
    ("Pantoprazole Sodium", "Pantoprazole"),
    ("Pantoprazole + Domperidone", "Pantoprazole + Domperidone"),
    ("Cetirizine Hydrochloride", "Cetirizine"),
    ("Fexofenadine Hydrochloride", "Fexofenadine"),
    ("Levocetirizine + Montelukast", "Levocetirizine + Montelukast"),
    ("Amlodipine Besylate", "Amlodipine"),
    ("Levothyroxine Sodium", "Levothyroxine"),
    ("Dextromethorphan + Phenylephrine + Chlorpheniramine", "Phenylephrine + Chlorpheniramine Maleate + Dextromethorphan Hydrobromide"),
    ("Calcium + Vitamin D3", "Elemental Calcium + Vitamin D3"),
    ("Epinephrine", "Adrenaline"),
    ("Norepinephrine", "Noradrenaline"),
    ("Meperidine", "Pethidine"),
    ("Furosemide", "Frusemide"),
    ("Glyburide", "Glibenclamide"),
    ("Lidocaine", "Lignocaine"),
    ("Cephalexin", "Cefalexin"),
    ("Cromolyn", "Sodium Cromoglycate"),
    ("Guaifenesin", "Guaiphenesin"),
    ("Isoproterenol", "Isoprenaline"),
    ("Phenobarbital", "Phenobarbitone"),
    ("Rifampin", "Rifampicin"),
    ("Sulfamethoxazole", "Sulphamethoxazole"),
    ("Metformin + Glyburide", "Metformin + Glibenclamide"),
    ("Glimepiride + Metformin", "Glimepiride + Metformin"),
    ("Metformin Hydrochloride", "Metformin"),
    ("Atorvastatin Calcium", "Atorvastatin"),
    ("Rosuvastatin Calcium", "Rosuvastatin"),
    ("Losartan Potassium", "Losartan"),
    ("Enalapril Maleate", "Enalapril"),
    ("Metoprolol Tartrate", "Metoprolol"),
    ("Metoprolol Succinate", "Metoprolol"),
    ("Esomeprazole Magnesium", "Esomeprazole"),
    ("Rabeprazole Sodium", "Rabeprazole"),
    ("Diclofenac Sodium", "Diclofenac"),
    ("Prednisone", "Prednisolone"),
    ("Trimethoprim + Sulfamethoxazole", "Trimethoprim + Sulphamethoxazole"),
    ("Diphenhydramine Hydrochloride", "Diphenhydramine"),
    ("Loperamide Hydrochloride", "Loperamide"),
    ("Hydrochlorothiazide", "Hydrochlorothiazide"),
    ("Budesonide", "Budesonide"),
    ("Dexamethasone Sodium Phosphate", "Dexamethasone"),
]


def clean_display(raw: str) -> str:
    return MULTI_SPACE_RE.sub(" ", (raw or "").strip())


def normalize_search_text(raw: str) -> str:
    if not raw or not raw.strip():
        return ""
    return NON_ALNUM_RE.sub(" ", raw.lower()).strip()


def build_composition_key(composition: str) -> str:
    if not composition or not composition.strip():
        return ""
    parts = []
    seen = set()
    for raw_part in re.split(r"[+&]", composition):
        lowered = TRAILING_NA_PARENS_RE.sub(" ", raw_part.lower()).replace("(", " ").replace(")", " ")
        for pat, repl in SALT_ALIAS_REPLACEMENTS:
            lowered = pat.sub(repl, lowered)
        lowered = SLASH_SPACE_RE.sub("/", lowered)

        def _unit_repl(m):
            u = m.group(2)
            if u == "gm":
                u = "g"
            elif u in ("µg", "ug"):
                u = "mcg"
            return f"{m.group(1)}{u}"

        lowered = UNIT_SPACE_RE.sub(_unit_repl, lowered)
        lowered = IU_DOT_RE.sub(r"\1iu", lowered)
        lowered = UNITS_RE.sub(r"\1iu", lowered)
        lowered = HALF_G_RE.sub("500mg", lowered)
        lowered = QUARTER_G_RE.sub("250mg", lowered)
        lowered = THOUSAND_MG_RE.sub("1g", lowered)
        lowered = TRAILING_DEC_ZERO_RE.sub(lambda m: m.group(1) or m.group(2), lowered)
        cleaned = MULTI_SPACE_RE.sub(" ", lowered).strip()
        if cleaned and cleaned not in seen:
            seen.add(cleaned)
            parts.append(cleaned)
    parts.sort()
    return "|".join(parts)


def classify_dosage_form_code(name: str, pack_size_label: str) -> str:
    combined = f"{name} {pack_size_label}".lower()
    if (
        "injection" in combined or " inj" in combined or combined.endswith("inj")
        or "ampoule" in combined or "vial" in combined or "infusion" in combined
        or "prefilled syringe" in combined
    ):
        return "INJECTION"
    if (
        "inhaler" in combined or "rotacap" in combined or "respule" in combined
        or "mdi" in combined or "nebul" in combined or "transhaler" in combined
    ):
        return "INHALER"
    if (
        "eye drop" in combined or "ophthalmic" in combined or "eye ointment" in combined
        or "ear drop" in combined or "otic" in combined or "nasal" in combined
    ):
        return "DROPS"
    if (
        "cream" in combined or "ointment" in combined or "gel" in combined
        or "lotion" in combined or "shampoo" in combined or "soap" in combined
        or "powder" in combined or "dusting" in combined or "patch" in combined
        or "mouthwash" in combined or "gargle" in combined
    ):
        return "TOPICAL"
    if (
        "syrup" in combined or "suspension" in combined or "oral solution" in combined
        or "oral drops" in combined or "drops" in combined or "elixir" in combined
        or "liquid" in combined or "sachet" in combined or " ml" in combined
    ):
        if "syrup" not in combined and "suspension" not in combined and "drop" in combined:
            return "ORAL_DROPS"
        return "SYRUP_LIQUID"
    if (
        "capsule" in combined or " cap" in combined or combined.endswith("cap")
        or "softgel" in combined or "tablet" in combined or " tab" in combined
        or combined.endswith("tab") or "lozenge" in combined or "strip of" in combined
    ):
        return "TABLET_CAPSULE"
    return "OTHER"


def parse_price(raw: str):
    if not raw or not raw.strip():
        return None
    cleaned = PRICE_CLEAN_RE.sub("", raw.strip())
    if not cleaned:
        return None
    try:
        val = float(cleaned)
        return val if math.isfinite(val) and val >= 0.0 else None
    except ValueError:
        return None


def parse_discontinued(raw: str) -> bool:
    if not raw:
        return False
    return raw.strip().lower() in ("true", "1", "yes", "y", "discontinued", "disc")


def is_valid_clinical_label(raw: str) -> bool:
    trimmed = (raw or "").strip()
    if len(trimmed) < 2 or len(trimmed) > 140:
        return False
    if NUMERIC_ONLY_RE.match(trimmed) or UUID_RE.match(trimmed) or HEX_HASH_RE.match(trimmed):
        return False
    if GARBLED_TOKEN_RE.match(trimmed):
        return False
    if trimmed.lower() in ("null", "nan", "none", "n/a", "unknown"):
        return False
    return any(ch.isalpha() for ch in trimmed)


def split_list_or_str(val, sep: str):
    if val is None:
        return []
    if isinstance(val, list):
        return [str(v).strip() for v in val if v is not None and str(v).strip()]
    if isinstance(val, str):
        return [s.strip() for s in val.split(sep) if s.strip()]
    return []


def str_or_empty(val) -> str:
    if val is None:
        return ""
    if isinstance(val, bool):
        return "true" if val else "false"
    return str(val)


def infer_formulation_from_sig(sig: str) -> str:
    s = sig.strip().lower()
    if s.startswith("cap."):
        return "Capsule"
    if s.startswith("syp."):
        return "Syrup"
    if s.startswith("drops"):
        return "Drops"
    if s.startswith("neb."):
        return "Nebulizer Respule"
    if s.startswith("gel") or s.startswith("cream") or s.startswith("oint"):
        return "Topical"
    if s.startswith("spray") or s.startswith("puff") or s.startswith("mdi"):
        return "Inhaler / Spray"
    if s.startswith("gargle") or s.startswith("mw"):
        return "Solution / Gargle"
    if s.startswith("sachet") or s.startswith("ors"):
        return "Powder / Sachet"
    return "Tablet"


def infer_route_from_layer(layer: str, sig: str) -> str:
    l = layer.lower()
    s = sig.lower()
    if "eye" in s:
        return "Ophthalmic"
    if "ear" in s:
        return "Otic"
    if "nostril" in s or "nasal" in s:
        return "Nasal"
    if "neb" in s:
        return "Inhalation / Neb"
    if "puff" in s or "inhal" in s:
        return "Inhalation"
    if "local" in l or "gel" in s or "cream" in s or "apply" in s:
        return "Topical"
    return "PO (Oral)"


def dedup_preserve(items):
    seen = set()
    out = []
    for item in items:
        t = str(item).strip()
        if t and t not in seen:
            seen.add(t)
            out.append(t)
    return out


def build_adult_opd_row(idx: int, cond: dict, base_ts_ms: int):
    name = str_or_empty(cond.get("name"))
    diagnosis_name = str_or_empty(cond.get("diagnosis_name"))
    resolved_name = name if name.strip() else diagnosis_name

    # Resolve drugs (oral_local_regimen takes precedence over drugs, matching RoomQuickRxRepository)
    oral_local = cond.get("oral_local_regimen") or []
    legacy_drugs = cond.get("drugs") or []
    adult_opd_drugs = []
    if oral_local:
        for d_idx, item in enumerate(oral_local):
            layer = str_or_empty(item.get("layer")).strip() or "Primary"
            gname = str_or_empty(item.get("generic_name"))
            brands = split_list_or_str(item.get("indian_brands"), "/")
            sig = str_or_empty(item.get("sig"))
            cond_tag = item.get("condition_tag")
            cond_tag = str(cond_tag).strip() if cond_tag is not None and str(cond_tag).strip() else None
            cnote = str_or_empty(item.get("clinical_note"))
            ckey = str_or_empty(item.get("canonical_salt_key"))
            def_sel = bool(item.get("default_selected", True))
            strengths = [m.group(1).strip() for m in STRENGTH_EXTRACTOR.finditer(gname)]
            adult_dose = " + ".join(strengths) if strengths else gname
            dur_match = SIG_DURATION_EXTRACTOR.search(sig)
            duration = dur_match.group(1).strip() if dur_match else ""
            timing = "BF" if (" bf" in sig.lower() or "before" in cnote.lower()) else "AF"
            salt_keys = [k.strip().lower() for k in ckey.split("|") if k.strip()]
            adult_opd_drugs.append({
                "sortOrder": d_idx + 1,
                "layer": layer,
                "isDefaultSelected": def_sel,
                "conditionalTag": cond_tag,
                "genericName": gname,
                "saltSearchKeys": salt_keys,
                "canonicalSaltKey": ckey,
                "brandNameSample": " / ".join(brands),
                "formulation": infer_formulation_from_sig(sig),
                "adultDose": adult_dose,
                "maxDailyCap": None,
                "route": infer_route_from_layer(layer, sig),
                "frequency": sig,
                "indianShorthand": sig,
                "duration": duration,
                "timingCode": timing,
                "instructions": cnote,
                "therapyRole": layer,
                "clinicalNote": cnote,
                "clinicalRationale": cnote,
            })
    else:
        for d in sorted(legacy_drugs, key=lambda x: int(x.get("sort_order", 1) or 1)):
            ckey = str_or_empty(d.get("canonical_salt_key"))
            skeys = dedup_preserve(
                [k.lower() for k in split_list_or_str(d.get("salt_search_keys"), ",")]
                + [k.strip().lower() for k in ckey.split("|") if k.strip()]
            )
            cond_tag = d.get("conditional_tag")
            cond_tag = str(cond_tag).strip() if cond_tag is not None and str(cond_tag).strip() else None
            max_cap = d.get("max_daily_cap")
            max_cap = str(max_cap).strip() if max_cap is not None and str(max_cap).strip() else None
            adult_opd_drugs.append({
                "sortOrder": int(d.get("sort_order", 1) or 1),
                "layer": str_or_empty(d.get("layer")).strip() or "First-Line",
                "isDefaultSelected": bool(d.get("is_default_selected", True)),
                "conditionalTag": cond_tag,
                "genericName": str_or_empty(d.get("generic_name")),
                "saltSearchKeys": skeys,
                "canonicalSaltKey": ckey,
                "brandNameSample": str_or_empty(d.get("brand_name_sample")),
                "formulation": str_or_empty(d.get("formulation")).strip() or "Tablet",
                "adultDose": str_or_empty(d.get("adult_dose")),
                "maxDailyCap": max_cap,
                "route": str_or_empty(d.get("route")).strip() or "PO (Oral)",
                "frequency": str_or_empty(d.get("frequency")),
                "indianShorthand": str_or_empty(d.get("indian_shorthand")),
                "duration": str_or_empty(d.get("duration")),
                "timingCode": str_or_empty(d.get("timing_code")).strip() or "AF",
                "instructions": str_or_empty(d.get("instructions")),
                "therapyRole": str_or_empty(d.get("therapy_role")),
                "clinicalNote": str_or_empty(d.get("clinical_note")),
                "clinicalRationale": str_or_empty(d.get("clinical_rationale")),
            })

    # Template items mirroring RoomQuickRxRepository
    template_items = []
    for d in adult_opd_drugs:
        brand_sample = d["brandNameSample"]
        first_brand = brand_sample.split("/")[0].strip() if brand_sample else ""
        primary_brand = first_brand if first_brand else d["genericName"]
        template_items.append({
            "genericName": d["genericName"],
            "brandName": primary_brand,
            "doseStrength": d["adultDose"],
            "route": d["route"],
            "frequency": d["frequency"],
            "duration": d["duration"],
            "instructions": d["instructions"],
            "therapyRole": d["therapyRole"] or d["layer"],
            "preferredBrandId": None,
            "brandSampleFull": brand_sample or primary_brand,
            "formulation": d["formulation"],
            "layer": d["layer"],
            "timingCode": d["timingCode"],
            "indianShorthand": d["indianShorthand"],
            "maxDailyCap": d["maxDailyCap"],
            "clinicalRationale": d["clinicalRationale"] or d["clinicalNote"],
            "isDefaultSelected": d["isDefaultSelected"],
            "conditionalTag": d["conditionalTag"],
            "saltSearchKeys": d["saltSearchKeys"],
            "sortOrder": d["sortOrder"],
            "canonicalSaltKey": d["canonicalSaltKey"],
            "clinicalNote": d["clinicalNote"] or d["clinicalRationale"],
        })

    # Injectables & daycare
    inj_daycare = cond.get("injectables_daycare") or []
    inj_and_dc = cond.get("injectables_and_daycare") or {}
    stat_injectables = []
    if inj_daycare:
        for item in inj_daycare:
            tier = str_or_empty(item.get("tier")).strip() or "STAT Relief"
            gname = str_or_empty(item.get("generic_name"))
            rd = str_or_empty(item.get("route_dilution"))
            ckey = str_or_empty(item.get("canonical_salt_key"))
            sid = re.sub(r"[^a-z0-9]+", "_", f"{tier}_{gname}_{rd}".lower()).strip("_")
            stat_injectables.append({
                "id": sid,
                "tier": tier,
                "genericName": gname,
                "saltSearchKeys": [k.strip().lower() for k in ckey.split("|") if k.strip()],
                "canonicalSaltKey": ckey,
                "brandSamples": split_list_or_str(item.get("indian_brands"), "/"),
                "dose": rd,
                "route": tier,
                "dilutionAndRate": rd,
                "indication": str_or_empty(item.get("indication")),
                "contraindications": [],
                "isDefaultSelected": bool(item.get("default_selected", False)),
            })
        daycare_drips = []
        clinic_procedures = []
    else:
        for item in (inj_and_dc.get("stat_injectables") or []):
            gname = str_or_empty(item.get("generic_name"))
            route = str_or_empty(item.get("route"))
            dose = str_or_empty(item.get("dose"))
            ckey = str_or_empty(item.get("canonical_salt_key"))
            skeys = dedup_preserve(
                [k.lower() for k in split_list_or_str(item.get("salt_search_keys"), ",")]
                + [k.strip().lower() for k in ckey.split("|") if k.strip()]
            )
            stat_injectables.append({
                "id": f"{gname}_{route}_{dose}".lower().replace(" ", "_"),
                "tier": route or "STAT Relief",
                "genericName": gname,
                "saltSearchKeys": skeys,
                "canonicalSaltKey": ckey,
                "brandSamples": split_list_or_str(item.get("brand_samples"), "/"),
                "dose": dose,
                "route": route,
                "dilutionAndRate": str_or_empty(item.get("dilution_and_rate")),
                "indication": str_or_empty(item.get("indication")),
                "contraindications": split_list_or_str(item.get("contraindications"), ","),
                "isDefaultSelected": bool(item.get("is_default_selected", False)),
            })
        daycare_drips = []
        for item in (inj_and_dc.get("daycare_drip_protocols") or []):
            pname = str_or_empty(item.get("protocol_name"))
            fluid = str_or_empty(item.get("iv_fluid"))
            daycare_drips.append({
                "id": f"{pname}_{fluid}".lower().replace(" ", "_"),
                "tier": "Daycare Drip",
                "protocolName": pname,
                "ivFluid": fluid,
                "additives": split_list_or_str(item.get("additives"), ","),
                "notes": str_or_empty(item.get("notes")),
                "canonicalSaltKey": "",
            })
        clinic_procedures = split_list_or_str(inj_and_dc.get("clinic_nebulization_or_procedures"), ",")

    clinical_guide = cond.get("clinical_guide") or {}
    triage_check = cond.get("triage_check") or {}
    pres_symp = cond.get("presenting_symptoms") or {}
    invs = cond.get("investigations") or {}

    def _swaps_dict(raw_sw):
        raw_sw = raw_sw or {}
        return {
            "pregnancy": str_or_empty(raw_sw.get("pregnancy")),
            "ckdElderly": str_or_empty(raw_sw.get("ckd_elderly")),
            "hepaticImpairment": str_or_empty(raw_sw.get("hepatic_impairment")),
            "gastritisPud": str_or_empty(raw_sw.get("gastritis_pud")),
            "drugAllergy": str_or_empty(raw_sw.get("drug_allergy")),
        }

    cg_swaps = _swaps_dict(clinical_guide.get("safety_swaps"))
    top_swaps = _swaps_dict(cond.get("safety_swaps"))
    resolved_swaps = cg_swaps if any(v.strip() for v in cg_swaps.values()) else top_swaps

    chief = split_list_or_str(pres_symp.get("chief_complaints"), ",")
    assoc = split_list_or_str(pres_symp.get("associated_symptoms"), ",")
    resolved_symptoms = dedup_preserve(
        split_list_or_str(cond.get("symptoms"), ",") + chief + assoc
    )
    icd10 = str_or_empty(cond.get("icd10_code"))
    clinical_tags = split_list_or_str(cond.get("clinical_tags"), ",")
    bodhi_tags = split_list_or_str(cond.get("bodhi_mapping_tags"), ",")
    resolved_aliases = dedup_preserve(
        split_list_or_str(cond.get("search_synonyms"), ",")
        + split_list_or_str(cond.get("aliases"), ",")
        + ([icd10] if icd10 else [])
        + resolved_symptoms
        + clinical_tags
        + bodhi_tags
    )

    resolved_advice = dedup_preserve(
        split_list_or_str(clinical_guide.get("advice"), ";")
        + split_list_or_str(cond.get("non_pharmacological_advice"), ";")
    )
    immediate_labs = split_list_or_str(invs.get("immediate_if_severe"), ",")
    persistent_labs = dedup_preserve(
        split_list_or_str(clinical_guide.get("labs_if_persistent"), ",")
        + split_list_or_str(invs.get("if_persistent_48_72h"), ",")
    )
    poc_tests = split_list_or_str(cond.get("point_of_care_tests"), ",")
    resolved_red_flags = dedup_preserve(
        split_list_or_str(clinical_guide.get("red_flags"), ",")
        + split_list_or_str(cond.get("precautions_and_red_flags"), ",")
    )

    inj_trap = str_or_empty(cond.get("injectable_safety_trap")).strip()
    inj_traps_list = split_list_or_str(inj_and_dc.get("injectable_traps_to_avoid"), ",")
    resolved_traps = dedup_preserve(([inj_trap] if inj_trap else []) + inj_traps_list)

    raw_fu = (str_or_empty(clinical_guide.get("follow_up")).strip()
              or str_or_empty(cond.get("follow_up_timeline")).strip())
    if not raw_fu:
        formatted_fu = "Review in 48–72h or immediately if red-flag symptoms appear."
    elif raw_fu.lower().startswith("review"):
        formatted_fu = raw_fu
    else:
        formatted_fu = f"Review in {raw_fu} or immediately if red-flag symptoms appear."

    esc_steps = []
    for step in (cond.get("escalation_ladder") or []):
        if isinstance(step, dict):
            esc_steps.append({
                "step": int(step.get("step", 1) or 1),
                "scenario": str_or_empty(step.get("scenario")),
                "regimen": str_or_empty(step.get("regimen")),
            })
    cg_esc = clinical_guide.get("escalation_ladder")
    if isinstance(cg_esc, list):
        cg_esc_str = " → ".join(str_or_empty(s.get("regimen")) for s in cg_esc if isinstance(s, dict))
    else:
        cg_esc_str = str_or_empty(cg_esc)
    esc_summary = cg_esc_str.strip() or " → ".join(s["regimen"] for s in esc_steps if s["regimen"])

    footfall = str_or_empty(cond.get("opd_footfall_tier")).strip() or "high"
    use_count = (80 - idx) if footfall == "very_high" else ((50 - (idx % 20)) if footfall == "high" else 25)
    triage_note = str_or_empty(cond.get("triage_note")).strip() or str_or_empty(triage_check.get("clinical_summary")).strip()
    inj_need = str_or_empty(cond.get("injectable_indication")).strip() or str_or_empty(triage_check.get("injectable_need")).strip() or "Not routinely needed"

    payload = {
        "targetGroup": str_or_empty(cond.get("target_group")).strip() or "Adult",
        "bodhiMappingTags": bodhi_tags,
        "clinicalTags": clinical_tags,
        "chiefComplaints": chief if chief else resolved_symptoms[:3],
        "associatedSymptoms": assoc if assoc else resolved_symptoms[3:],
        "clinicalSummary": triage_note,
        "triageVitals": split_list_or_str(triage_check.get("vitals_to_check"), ","),
        "historyScreen": split_list_or_str(triage_check.get("history_screen"), ","),
        "differentialDiagnoses": split_list_or_str(triage_check.get("differential_diagnoses"), ","),
        "injectableNeed": inj_need,
        "statInjectables": stat_injectables,
        "daycareDrips": daycare_drips,
        "clinicProcedures": clinic_procedures,
        "shortCourseParenteralSwitch": split_list_or_str(inj_and_dc.get("short_course_parenteral_switch"), ","),
        "patientExpectationSafeOption": str_or_empty(inj_and_dc.get("patient_expectation_safe_option")),
        "injectableTrapsToAvoid": resolved_traps,
        "adultOpdDrugs": adult_opd_drugs,
        "items": template_items,
        "safetySwaps": resolved_swaps,
        "irrationalFdcsToAvoid": split_list_or_str(cond.get("irrational_fdcs_to_avoid"), ","),
        "pointOfCareTests": poc_tests,
        "immediateLabs": immediate_labs,
        "persistentLabs": persistent_labs,
        "investigations": dedup_preserve(poc_tests + immediate_labs + persistent_labs),
        "advice": resolved_advice,
        "dietAndHydration": split_list_or_str(cond.get("diet_and_hydration"), ","),
        "redFlags": resolved_red_flags,
        "followUpPlan": formatted_fu,
        "escalationLadder": esc_steps,
        "guidelineRefs": split_list_or_str(cond.get("guideline_refs"), ","),
        "acuity": str_or_empty(cond.get("acuity")),
        "triageNote": triage_note,
        "injectableSafetyTrap": inj_trap or " • ".join(inj_traps_list),
        "escalationLadderSummary": esc_summary,
    }

    return (
        1000 + idx,
        str_or_empty(cond.get("condition_id")).strip() or f"opd_{idx + 1}",
        idx + 1,
        resolved_name,
        icd10,
        str_or_empty(cond.get("specialty")),
        str_or_empty(cond.get("category")),
        str_or_empty(cond.get("sub_category")),
        footfall,
        use_count,
        base_ts_ms - (idx * 600_000),
        ", ".join(resolved_aliases),
        ", ".join(resolved_symptoms),
        json.dumps(payload, ensure_ascii=False, separators=(",", ":")),
    )


def main():
    t0 = time.time()
    schema_doc = json.loads(SCHEMA_JSON.read_text(encoding="utf-8"))
    db_schema = schema_doc["database"]
    schema_version = db_schema["version"]
    identity_hash = db_schema["identityHash"]

    TMP_DB.parent.mkdir(parents=True, exist_ok=True)
    if TMP_DB.exists():
        TMP_DB.unlink()

    conn = sqlite3.connect(str(TMP_DB))
    cur = conn.cursor()
    cur.execute("PRAGMA page_size = 4096")
    cur.execute("PRAGMA journal_mode = MEMORY")
    cur.execute("PRAGMA synchronous = OFF")
    cur.execute("PRAGMA temp_store = MEMORY")
    cur.execute("PRAGMA cache_size = -65536")

    # 1. Create exact Room schema tables & FTS4 virtual tables (defer triggers + secondary indexes until bulk load completes)
    deferred_indexes = []
    deferred_triggers = []
    fts_tables = []

    for ent in db_schema["entities"]:
        tname = ent["tableName"]
        create_sql = ent["createSql"].replace("${TABLE_NAME}", tname)
        cur.execute(create_sql)
        if ent.get("ftsVersion"):
            fts_tables.append(tname)
            for trig in ent.get("contentSyncTriggers", []):
                deferred_triggers.append(trig)
        for idx in ent.get("indices", []):
            deferred_indexes.append(idx["createSql"].replace("${TABLE_NAME}", tname))

    # Room master table + exact identityHash + user_version
    for q in db_schema.get("setupQueries", []):
        cur.execute(q)
    cur.execute(f"PRAGMA user_version = {schema_version}")
    conn.commit()
    print(f"[1/6] Created exact Room v{schema_version} schema (identityHash={identity_hash}) in {time.time() - t0:.2f}s")

    # 2. Ingest indian_medicine_data.csvgz (active non-discontinued rows, matching CsvCatalogLoader skipDiscontinued=true)
    t1 = time.time()
    drug_batch = []
    csv_active_count = 0
    csv_skipped_disc = 0
    with gzip.open(CSV_GZ_PATH, "rt", encoding="utf-8", errors="replace", newline="") as f:
        reader = csv.DictReader(f)
        for row in reader:
            name = clean_display(row.get("name", ""))
            if not name:
                continue
            if parse_discontinued(row.get("Is_discontinued", "")):
                csv_skipped_disc += 1
                continue
            ext_id = clean_display(row.get("id", "")) or None
            price = parse_price(row.get("price", ""))
            maker = clean_display(row.get("manufacturer_name", ""))
            dtype = clean_display(row.get("type", "")) or "allopathy"
            pack = clean_display(row.get("pack_size_label", ""))
            comp = clean_display(row.get("salt_composition", ""))
            if comp.lower() in ("null", "na"):
                comp = ""
            name_norm = normalize_search_text(name)
            comp_norm = normalize_search_text(comp)
            comp_key = build_composition_key(comp)
            form_code = classify_dosage_form_code(name, pack)
            is_comb = 1 if "+" in comp else 0
            drug_batch.append((
                ext_id, name, name_norm, price, 0, maker, dtype, pack,
                comp, comp_norm, comp_key, "bundled_catalog", form_code, is_comb,
            ))
            csv_active_count += 1
            if len(drug_batch) >= 10_000:
                cur.executemany(
                    """INSERT INTO drugs
                    (external_id, name, name_norm, price_inr, is_discontinued, manufacturer_name,
                     drug_type, pack_size_label, composition, composition_norm, composition_key,
                     source_tag, dosage_form_code, is_combination)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                    drug_batch,
                )
                drug_batch.clear()
    if drug_batch:
        cur.executemany(
            """INSERT INTO drugs
            (external_id, name, name_norm, price_inr, is_discontinued, manufacturer_name,
             drug_type, pack_size_label, composition, composition_norm, composition_key,
             source_tag, dosage_form_code, is_combination)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            drug_batch,
        )
        drug_batch.clear()
    conn.commit()
    print(f"[2/6] Loaded {csv_active_count:,} active drugs (skipped {csv_skipped_disc:,} discontinued) in {time.time() - t1:.2f}s")

    # 3. Ingest jan_aushadhi_formulary.json into jan_aushadhi_items AND merge into drugs
    t2 = time.time()
    ja_doc = json.loads(JAN_AUSHADHI_JSON.read_text(encoding="utf-8"))
    ja_items = ja_doc.get("items", [])
    ja_rows = []
    ja_drug_rows = []
    for item in ja_items:
        sr_no = int(item.get("sr_no", 0) or 0)
        drug_code = str_or_empty(item.get("drug_code")).strip()
        ext_id = f"PMBJP-{drug_code}"
        gname = str_or_empty(item.get("generic_name")).strip()
        unit_size = str_or_empty(item.get("unit_size")).strip()
        mrp = float(item.get("mrp", 0.0) or 0.0)
        tgroup = str_or_empty(item.get("therapeutic_group")).strip()
        gprio = int(item.get("group_priority", 20) or 20)
        is_cons = 1 if item.get("is_consumable") else 0
        comp = str_or_empty(item.get("composition")).strip()
        ckey = str_or_empty(item.get("canonical_salt_key")).strip()
        diseases = [str(d).strip() for d in (item.get("opd_diseases") or []) if str(d).strip()]
        crole = str_or_empty(item.get("clinical_role")).strip() or "Symptomatic"
        dsig = str_or_empty(item.get("default_sig")).strip() or "1-0-1 AF · 5d"

        ja_rows.append((
            sr_no, drug_code, ext_id, gname, unit_size, mrp, tgroup, gprio, is_cons,
            comp, ckey, "|".join(diseases), crole, dsig,
        ))

        eff_comp = comp if comp else gname
        ja_drug_rows.append((
            ext_id, gname, normalize_search_text(gname), mrp, 0,
            "Jan Aushadhi (PMBJP)", tgroup, unit_size, eff_comp,
            normalize_search_text(eff_comp), ckey, "jan_aushadhi",
            classify_dosage_form_code(gname, unit_size),
            1 if "+" in eff_comp else 0,
        ))

    cur.executemany(
        """INSERT OR REPLACE INTO jan_aushadhi_items
        (sr_no, drug_code, external_id, generic_name, unit_size, mrp, therapeutic_group,
         group_priority, is_consumable, composition, canonical_salt_key, opd_diseases_csv,
         clinical_role, default_sig)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
        ja_rows,
    )
    cur.executemany(
        """INSERT INTO drugs
        (external_id, name, name_norm, price_inr, is_discontinued, manufacturer_name,
         drug_type, pack_size_label, composition, composition_norm, composition_key,
         source_tag, dosage_form_code, is_combination)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
        ja_drug_rows,
    )
    conn.commit()
    total_drugs = csv_active_count + len(ja_drug_rows)
    print(f"[3/6] Loaded {len(ja_rows):,} Jan Aushadhi items (merged total drugs = {total_drugs:,}) in {time.time() - t2:.2f}s")

    # 4. Ingest bodhi_clinical_pack.tsv + seed synonym pairs + denormalized counts
    t3 = time.time()
    symptoms = []
    conditions = []
    links = []
    generics = []
    synonyms = []
    with open(BODHI_TSV_PATH, "r", encoding="utf-8") as f:
        for line in f:
            trimmed = line.strip()
            if not trimmed or trimmed.startswith("#"):
                continue
            parts = trimmed.split("\t")
            kind = parts[0]
            if kind == "S" and len(parts) >= 4:
                name = parts[2].strip()
                norm = parts[1].strip() or normalize_search_text(name)
                cat = parts[3].strip() or "General Clinical"
                variants = parts[4].strip() if len(parts) > 4 else ""
                if norm and is_valid_clinical_label(name):
                    symptoms.append((name, norm, cat, variants))
            elif kind == "C" and len(parts) >= 4:
                name = parts[2].strip()
                norm = parts[1].strip() or normalize_search_text(name)
                spec = parts[3].strip() or "General Medicine"
                summ = parts[4].strip() if len(parts) > 4 else ""
                rflags = parts[5].strip() if len(parts) > 5 else ""
                triage = parts[6].strip() if len(parts) > 6 else ""
                acuity = parts[7].strip() if len(parts) > 7 else ""
                sec_spec = parts[8].strip() if len(parts) > 8 else ""
                syns = parts[9].strip() if len(parts) > 9 else ""
                parent = parts[10].strip() if len(parts) > 10 else ""
                loinc = parts[11].strip() if len(parts) > 11 else ""
                if norm and is_valid_clinical_label(name):
                    conditions.append((name, norm, spec, summ, rflags, triage, acuity, sec_spec, syns, parent, loinc))
            elif kind == "L" and len(parts) >= 4:
                sn = parts[1].strip()
                cn = parts[2].strip()
                try:
                    w = max(0.1, min(5.0, float(parts[3].strip())))
                except ValueError:
                    w = 1.0
                try:
                    sw = max(0.1, min(5.0, float(parts[4].strip()))) if len(parts) > 4 and parts[4].strip() else w
                except ValueError:
                    sw = w
                try:
                    spw = max(0.1, min(5.0, float(parts[5].strip()))) if len(parts) > 5 and parts[5].strip() else w
                except ValueError:
                    spw = w
                strong = 1 if (len(parts) > 6 and parts[6].strip().lower() in ("1", "true")) else 0
                vmods = parts[7].strip() if len(parts) > 7 else ""
                if sn and cn:
                    links.append((sn, cn, w, sw, spw, strong, vmods))
            elif kind == "G" and len(parts) >= 3:
                cn = parts[1].strip()
                gname = parts[2].strip()
                gnorm = normalize_search_text(gname)
                tline = (parts[3].strip() if len(parts) > 3 else "") or "First-Line"
                dnote = parts[4].strip() if len(parts) > 4 else ""
                tclass = parts[5].strip() if len(parts) > 5 else ""
                if cn and gnorm:
                    generics.append((cn, gname, gnorm, tline, dnote, tclass))
            elif kind == "Y" and len(parts) >= 3:
                ct = normalize_search_text(parts[1])
                st = normalize_search_text(parts[2])
                if ct and st:
                    synonyms.append((ct, st))

    # Deduplicate normalized_name before inserting (matches Insert IGNORE with unique index)
    seen_s = set()
    uniq_s = []
    for row in symptoms:
        if row[1] not in seen_s:
            seen_s.add(row[1])
            uniq_s.append(row)
    seen_c = set()
    uniq_c = []
    for row in conditions:
        if row[1] not in seen_c:
            seen_c.add(row[1])
            uniq_c.append(row)

    cur.executemany(
        "INSERT OR IGNORE INTO bodhi_symptoms (name, normalized_name, category, variants_csv) VALUES (?, ?, ?, ?)",
        uniq_s,
    )
    cur.executemany(
        """INSERT OR IGNORE INTO bodhi_conditions
        (name, normalized_name, specialty, clinical_summary, red_flags, triage_level, acuity_type,
         secondary_specialties, condition_synonyms, parent_condition_norm, loinc_labs_csv)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
        uniq_c,
    )

    sym_id = {norm: sid for sid, norm in cur.execute("SELECT id, normalized_name FROM bodhi_symptoms")}
    cond_id = {norm: cid for cid, norm in cur.execute("SELECT id, normalized_name FROM bodhi_conditions")}

    xref_rows = []
    for sn, cn, w, sw, spw, strong, vmods in links:
        sid = sym_id.get(sn)
        cid = cond_id.get(cn)
        if sid is not None and cid is not None:
            xref_rows.append((sid, cid, w, sw, spw, strong, vmods))
    cur.executemany(
        """INSERT OR REPLACE INTO bodhi_symptom_condition_xref
        (symptom_id, condition_id, weight, sensitivity_weight, specificity_weight, is_strong_predictor, variant_modifiers_csv)
        VALUES (?, ?, ?, ?, ?, ?, ?)""",
        xref_rows,
    )

    gen_rows = []
    for cn, gname, gnorm, tline, dnote, tclass in generics:
        cid = cond_id.get(cn)
        if cid is not None:
            gen_rows.append((cid, gname, gnorm, tline, dnote, tclass))
    cur.executemany(
        """INSERT OR REPLACE INTO bodhi_condition_generics
        (condition_id, generic_name, normalized_generic, therapy_line, dosage_note, therapeutic_class)
        VALUES (?, ?, ?, ?, ?, ?)""",
        gen_rows,
    )

    merged_syns = list(dict.fromkeys(
        synonyms + [(normalize_search_text(a), normalize_search_text(b)) for a, b in SEED_SYNONYM_PAIRS]
    ))
    cur.executemany(
        "INSERT OR REPLACE INTO synonym_bridge (clinical_term, indian_salt_term) VALUES (?, ?)",
        merged_syns,
    )

    # Populate denormalized counts
    cur.execute("""
        UPDATE bodhi_symptoms
        SET condition_count = (SELECT COUNT(*) FROM bodhi_symptom_condition_xref x WHERE x.symptom_id = bodhi_symptoms.id)
    """)
    cur.execute("""
        UPDATE bodhi_conditions
        SET symptom_count = (SELECT COUNT(*) FROM bodhi_symptom_condition_xref x WHERE x.condition_id = bodhi_conditions.id),
            generic_count = (SELECT COUNT(*) FROM bodhi_condition_generics g WHERE g.condition_id = bodhi_conditions.id),
            subtype_count = (SELECT COUNT(*) FROM bodhi_conditions sub WHERE sub.parent_condition_norm = bodhi_conditions.normalized_name)
    """)
    conn.commit()
    print(
        f"[4/6] Loaded BODHI graph: {len(sym_id)} symptoms, {len(cond_id)} conditions, "
        f"{len(xref_rows)} links, {len(gen_rows)} generics, {len(merged_syns)} synonyms in {time.time() - t3:.2f}s"
    )

    # 5. Ingest indian_adult_opd_clinical_db_v2.json into adult_opd_protocols + catalog_meta
    t4 = time.time()
    opd_doc = json.loads(ADULT_OPD_JSON.read_text(encoding="utf-8"))
    opd_conditions = opd_doc.get("conditions", [])
    base_ts_ms = int(time.time() * 1000)
    opd_rows = [build_adult_opd_row(i, c, base_ts_ms) for i, c in enumerate(opd_conditions)]
    cur.executemany(
        """INSERT OR REPLACE INTO adult_opd_protocols
        (id, condition_key, condition_id, diagnosis_name, icd10_code, specialty, case_category,
         sub_category, opd_footfall_tier, use_count, last_used_at, aliases_csv, presenting_symptoms, payload_json)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
        opd_rows,
    )

    cur.execute(
        """INSERT OR REPLACE INTO catalog_meta
        (singleton_id, total_count, active_count, source_name, last_imported_at, is_seeded,
         bundled_version, is_ready, is_custom_import, bodhi_pack_version)
        VALUES (1, ?, ?, ?, ?, 0, 1, 1, 0, 4)""",
        (total_drugs, total_drugs, "Indian Medicine DB (Bundled)", base_ts_ms),
    )
    conn.commit()
    print(f"[5/6] Loaded {len(opd_rows)} Adult OPD clinical protocols + catalog_meta in {time.time() - t4:.2f}s")

    # 6. Create all Room indexes, build + optimize all 4 FTS4 virtual tables, restore triggers, ANALYZE, VACUUM, gzip
    t5 = time.time()
    for idx_sql in deferred_indexes:
        cur.execute(idx_sql)
    for fts in fts_tables:
        cur.execute(f"INSERT INTO `{fts}`(`{fts}`) VALUES('rebuild')")
        cur.execute(f"INSERT INTO `{fts}`(`{fts}`) VALUES('optimize')")
    for trig_sql in deferred_triggers:
        cur.execute(trig_sql)
    cur.execute("ANALYZE")
    conn.commit()
    cur.execute("PRAGMA journal_mode = DELETE")
    cur.execute("VACUUM")

    # Sanity verification queries
    assert cur.execute("PRAGMA user_version").fetchone()[0] == schema_version
    assert cur.execute("SELECT identity_hash FROM room_master_table WHERE id=42").fetchone()[0] == identity_hash
    d_fts = cur.execute("SELECT COUNT(*) FROM drugs_fts WHERE drugs_fts MATCH 'amoxycillin*'").fetchone()[0]
    b_fts = cur.execute("SELECT COUNT(*) FROM bodhi_conditions_fts WHERE bodhi_conditions_fts MATCH 'fever*'").fetchone()[0]
    j_fts = cur.execute("SELECT COUNT(*) FROM jan_aushadhi_fts WHERE jan_aushadhi_fts MATCH 'paracetamol*'").fetchone()[0]
    p_fts = cur.execute("SELECT COUNT(*) FROM adult_opd_protocols_fts WHERE adult_opd_protocols_fts MATCH 'fever*'").fetchone()[0]
    print(
        f"[6/6] Built indexes + FTS4 + ANALYZE + VACUUM in {time.time() - t5:.2f}s | "
        f"FTS checks: drugs={d_fts}, bodhi={b_fts}, janAushadhi={j_fts}, adultOpd={p_fts}"
    )
    conn.close()

    raw_mb = TMP_DB.stat().st_size / (1024 * 1024)
    t6 = time.time()
    with open(TMP_DB, "rb") as f_in, gzip.open(OUT_DBGZ, "wb", compresslevel=9) as f_out:
        shutil.copyfileobj(f_in, f_out, length=128 * 1024)
    TMP_DB.unlink(missing_ok=True)
    gz_mb = OUT_DBGZ.stat().st_size / (1024 * 1024)
    print(
        f"SUCCESS: {OUT_DBGZ.relative_to(ROOT)} = {gz_mb:.2f} MB (raw {raw_mb:.2f} MB) "
        f"compressed in {time.time() - t6:.2f}s, total {time.time() - t0:.2f}s"
    )


if __name__ == "__main__":
    main()
