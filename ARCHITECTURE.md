# RxSheet Architecture

RxSheet is an offline-first Indian OPD Clinical Decision Support & Formulary Android application structured as a clean 3-module Kotlin + Jetpack Compose architecture.

## Module Topology

```
:app   (Jetpack Compose UI, Bright Neo-Glass Design System, Navigation Compose, ViewModels, PDF Export)
  ├── :data (Room SQLite v7 + FTS4, DataStore Preferences, WorkManager Workers, JSON Backup/Restore)
  └── :core (Pure JVM Kotlin domain models, clinical engines, safety rule engine, CSV/BODHI parsers)
```

### `:core` (Pure Kotlin JVM — Zero Android Dependencies)
- **Domain Models**: `Drug`, `BodhiConditionMatch`, `BodhiSymptom`, `SuggestedGeneric`, `JanAushadhiItem`, `OpdPrescriptionDraft`, `PrescriptionItem`, `FinalizedPrescription`, `UserPreferences`.
- **Clinical & Formulary Engines**:
  - `AdaptiveClinicalEngine`, `DifferentialRankingEngine`, `FollowUpQuestionEngine`, `ManagementGuidanceEngine`
  - `PrescriptionDraftComposer`, `DosingQuantityCalculator`, `SmartDosingDefaultsEngine`, `PrescriptionFormatter`, `PediatricDoseCalculator`
  - `PrescriptionSafetyEngine`, `PrescriptionValidationEngine`, `DrugClassRegistry` (contraindications, interactions, duplicate therapy, dosing placeholders)
  - `DrugFilterPipeline`, `SearchRankingEngine`, `DrugNormalizer`
- **Repository Interfaces**: `DrugRepository`, `ClinicalLookupRepository`, `JanAushadhiRepository`, `QuickRxRepository`, `PrescriptionHistoryRepository`, `UserPreferencesRepository`.

### `:data` (Android Data & Persistence Layer)
- **Room Database (`RxSheetDatabase`, Version 7)** with explicit non-destructive `Migration` chain (`MIGRATION_1_2` through `MIGRATION_6_7`):
  - `drugs` + `drugs_fts` (FTS4 instant search across 246,000+ Indian medicine brands)
  - `bodhi_symptoms`, `bodhi_conditions`, `bodhi_symptom_condition_edges`, `bodhi_condition_generics`, `bodhi_drug_synonyms`
  - `jan_aushadhi_items` + `jan_aushadhi_fts` (PMBJP generic pricing catalog)
  - `opd_templates`, `active_prescription_draft`, `finalized_prescriptions`, `recent_drugs`
- **Preferences**: `DataStoreUserPreferencesRepository` (theme mode, clinician identity, active-only default, first-launch clinical disclaimer consent).
- **Background Workers**: `CatalogCsvImportWorker`, `BodhiPackSyncWorker` via WorkManager for process-death-safe CSV/clinical pack ingestion.
- **Backup/Restore**: `WorkspaceBackupManager` for on-device JSON export/import of clinician templates, history, and preferences.

### `:app` (UI, Navigation & Feature ViewModels)
- **Typed Navigation Compose (`AppDestination`)**: `@Serializable` routes (`Hub`, `QuickRx`, `RxBuilder`, `Clinical`, `DiseaseDetail`, `Formulary`, `DrugDetail`, `JanAushadhi`, `SafetyTools`, `Templates`, `PediatricCalc`, `RxHistory`, `RxHistoryDetail`, `Profile`).
- **Session Store (`ClinicalSessionStore` / `ActiveConsultationStore`)**: Shared cross-workspace consultation state (`patientContext`, active `OpdPrescriptionDraft`, finalized history, and clinical disclaimer state).
- **Feature ViewModels**: Scoped lazily per NavBackStackEntry (`QuickOpdViewModel`, `ClinicalAssessmentViewModel`, `DrugSearchViewModel`, `JanAushadhiViewModel`, `ClinicalToolsViewModel`, `ProfilePreferencesViewModel`).
- **Bright Neo-Glass Design System (`ui/designsystem/` + `ui/theme/`)**:
  - `RxGlassTokens` & `LocalRxGlassTokens` (bright translucent frosted surfaces in Light & Dark modes with WCAG >= 4.5:1 semantic contrast)
  - `LocalReduceMotion` honoring system `ANIMATOR_DURATION_SCALE == 0f`
  - Reusable primitives: `RxGlassCard`, `RxSearchBar`, `RxStatusBadge`, `RxChip`, `RxBottomSheet`, `RxStateView`
  - Compose Compiler stability config (`app/compose_stability.conf`) for domain classes to ensure skippable recompositions.

## Card-vs-Inside-View UX Principle
- **Cards are scannable entry points (max 2–3 lines, single tap, zero inline action clutter)** across Hub, Drug Formulary, Jan Aushadhi, Recent Rx, Templates, Differentials, Treatment Regimens, and the OPD Prescription Pad.
- **Inside Views & Bottom Sheets own actions**: editing doses/brands (`EditRxItemBottomSheet`), viewing labs/triage/injectables (`ClinicalReferenceBottomSheet`), inspecting generic brands & safety swaps (`GenericBrandsBottomSheet`), exporting/reloading history (`RxHistoryDetailScreen`), and adding formulary items (`DrugDetailPane`, <= 3 taps from Home Omnibar).
