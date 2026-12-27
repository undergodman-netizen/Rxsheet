# RxSheet — Offline-First OPD Clinical Drug Search (Phase 1)

**RxSheet** is a zero-cost, 100% offline Android clinical drug reference engineered for rapid Outpatient Department (OPD) consultations on tablets and phones using Kotlin, Jetpack Compose, Material 3, Room, and SQLite FTS4.

---

## Architecture Decision Record (ADR)

| Concern | Decision | Rationale | Rejected Alternatives |
| :--- | :--- | :--- | :--- |
| **Database & Search Engine** | **Room + External-Content SQLite FTS4** (`unicode61`) + B-tree indexes on `name_norm`, `composition_norm`, `composition_key`, `is_discontinued` | Native on every Android API 24+ device with zero native binary bloat; resolves unordered multi-salt prefix queries (`amox clav`, `aceclo para`) in ~5–25 ms across 250k rows without duplicating text storage. | **FTS5** (not compiled into stock Android SQLite across API 24+; requires bundling ~6 MB custom SQLite native libs); **`LIKE '%…%'`** (linear table scan >300 ms). |
| **Ranking & Typo Recovery** | **Two-stage pipeline**: Primary B-tree `name_norm` prefix + FTS4 `MATCH` -> deterministic clinical ranker; **Bounded Typo Fallback** on 0 hits (indexed 2-char/1-char prefix buckets capped at ~1,000 rows + Damerau-Levenshtein & trigram Dice similarity) | Prevents exact brand prefixes from being truncated by `LIMIT`; keeps typo recovery (`augmntin`, `azithromcin`) under ~60 ms without ever scanning 250k rows or creating a multi-million-row trigram table. | Full SQLite trigram index table (~3–5M rows, slows 250k CSV import dramatically); in-memory full-table scan. |
| **33 MB CSV Import** | **SAF (`ActivityResultContracts.OpenDocument`)** + RFC-4180 quote-aware line streaming on `Dispatchers.IO` + 5,000-row WAL transactions + `drugs_fts` `optimize` | Constant ~5 MB heap usage regardless of CSV size; zero storage permissions (Play-compliant); auto-detects both Kaggle 250k Indian Medicine headers and generic CSV schemas. | Bundling 33 MB asset in APK; loading whole file into RAM; heavyweight third-party CSV parsers. |
| **Layering & Extensibility** | Clean **`ui` / `domain` / `data`** layering with manual constructor injection (`AppContainer`) and contract-only future phase interfaces | Unidirectional `StateFlow` updates, instant Robolectric/JVM testability, and zero refactoring needed when plugging in Phases 2–4. | Monolithic Activity/DAO coupling; heavy DI boilerplate for Phase 1. |

---

## 1. Database Schema & FTS4 Structure

### `drugs` (Primary Table)
| Column | Type | Index / Notes |
| :--- | :--- | :--- |
| `id` | `INTEGER PRIMARY KEY AUTOINCREMENT` | Alias for SQLite `rowid` joined to `drugs_fts.rowid` |
| `external_id` | `TEXT NULL` | Preserves CSV ID for future multi-source sync |
| `name` | `TEXT NOT NULL` | Display brand name (e.g., `Augmentin 625 Duo Tablet`) |
| `name_norm` | `TEXT NOT NULL` | **Indexed** lowercase alphanumeric name for B-tree prefix & typo buckets |
| `price_inr` | `REAL NULL` | Parsed INR MRP price |
| `is_discontinued` | `INTEGER NOT NULL` | **Indexed** (`0` active, `1` discontinued) |
| `manufacturer_name` | `TEXT NOT NULL` | Display marketer/manufacturer |
| `drug_type` | `TEXT NOT NULL` | e.g., `allopathy` |
| `pack_size_label` | `TEXT NOT NULL` | e.g., `strip of 10 tablets` |
| `composition` | `TEXT NOT NULL` | Combined display composition (`Salt A (500mg) + Salt B (125mg)`) |
| `composition_norm` | `TEXT NOT NULL` | **Indexed** normalized salt text for typo candidate bucketing |
| `composition_key` | `TEXT NOT NULL` | **Indexed** canonical sorted salt+strength fingerprint (e.g., `amoxycillin 500mg\|clavulanic acid 125mg`) for <5 ms Same Composition Alternatives |
| `source_tag` | `TEXT NOT NULL` | `"seed"` or `"csv_import"` (future multi-source merge key) |

### `drugs_fts` (External-Content FTS4 Virtual Table)
- Defined via `@Fts4(contentEntity = DrugEntity::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)` indexing `name`, `composition`, and `manufacturer_name`.
- Automatically synchronized via Room content triggers; runs `INSERT INTO drugs_fts(drugs_fts) VALUES('optimize')` after bulk CSV import to merge inverted-index B-tree segments.

### `recent_drugs` & `catalog_meta`
- `recent_drugs(drug_id PK, last_viewed_at INDEXED, view_count)` powers Top Recents and search recency boosts.
- `catalog_meta(singleton_id PK = 1, total_count, active_count, source_name, last_imported_at, is_seeded)` provides O(1) header telemetry.

---

## 2. Preparing, Verifying & Importing the ~33 MB CSV on Your Tablet

1. **Supported CSV Headers (Auto-Detected)**:
   - **Kaggle A–Z Indian Medicine Dataset (~253k rows)**: `id, name, price(₹), Is_discontinued, manufacturer_name, type, pack_size_label, short_composition1, short_composition2`
   - **Generic Drug CSV**: `brand_name` / `medicine_name`, `price` / `mrp`, `discontinued`, `manufacturer`, `pack_size`, `composition` / `salt_composition`
2. **Pre-Flight Check**:
   - Ensure UTF-8 encoding (UTF-8 BOM is handled automatically) and quoted commas inside manufacturer or pack labels.
   - Copy the `.csv` file onto your Android tablet's `Downloads/` folder via USB, microSD, or local transfer.
3. **Import in RxSheet**:
   - Tap **Import CSV** in the top-right header -> **Choose CSV File**.
   - Select your `.csv` file in the Android document picker (no storage permission required).
   - Monitor live streaming progress (percentage, imported rows, skipped malformed rows, elapsed time) and wait for `Finalizing FTS4 search index…` to complete.
   - You can tap **Restore 50 Seed Drugs** inside the Import sheet anytime to revert to the bundled OPD test set.

---

## 3. Building, Running & Installing on an Android Tablet

- **In Google AI Studio**: Use the Streaming Emulator preview directly—RxSheet launches immediately with 52 pre-seeded Indian OPD drugs so you can test multi-salt queries (`amox clav`, `aceclo para`), typo recovery (`augmntin`, `azithromcin`), `Active Only` filtering, and Same Composition Alternatives right away.
- **On a Physical Android Tablet**:
  1. Export an APK (or ZIP) from AI Studio's settings menu.
  2. Transfer the APK to your tablet and install (enabling *Install unknown apps* if prompted), or install via `adb install app-debug.apk` on your workstation.
  3. On tablets (`>= 720dp` width), RxSheet automatically switches to its asymmetric two-pane split workspace.
- **Run JVM & Robolectric Verification Tests**:
  ```bash
  gradle :app:testDebugUnitTest
  ```

---

## 4. Plugging Future Phases into Phase 1 Contracts

All extension contracts live in `com.example.domain.future.FuturePhaseContracts`:

- **Phase 2 — Symptom-to-Drug Lookup (`SymptomLookupProvider`)**:
  Implement `lookupBySymptoms(symptoms, context, limit)` backed by a local symptom->composition mapping table, resolve `canonicalCompositionKey` directly against `DrugRepository`, and inject via `AppContainer`.
- **Phase 3 — OPD Prescription Builder (`PrescriptionSuggestionEngine`)**:
  Implement `suggestRegimens(selectedDrugs, diagnosisHint, context)` to attach structured dosage frequencies (`BD`, `TDS`, `OD`) and duration templates onto selected `Drug` records without modifying search or Room storage.
- **Phase 4 — Optional Cloud Sync & Multi-Source Merge (`DrugSyncProvider`)**:
  Implement `syncDelta()` and `mergeSourceCatalog(sourceTag, incomingDrugs)` using the existing `Drug.externalId`, `Drug.sourceTag`, and `Drug.compositionKey` fields to deduplicate and merge government Jan Aushadhi or hospital formulary feeds alongside local CSV data.
