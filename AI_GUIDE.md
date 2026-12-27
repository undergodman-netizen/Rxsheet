# RxSheet Architecture & Fast-Iteration Guide

## Core Module Boundaries
- `:core` — Pure Kotlin JVM (`java-library` + `kotlin-jvm`). Zero Android dependencies.
  - `com.example.domain.model`: `Drug`, `CatalogSummary`, `JanAushadhiItem`, `JanAushadhiGroupSummary`, `BodhiSymptom`, `BodhiConditionMatch`, `PrescriptionDraft`.
  - `com.example.domain.search`: `SearchRankingEngine` (FTS4 ranking, Jan Aushadhi priority, typo/fuzzy fallback).
  - `com.example.domain.clinical`: `PrescriptionDraftComposer`, `PrescriptionSafetyEngine`, `PediatricDoseCalculator`.
- `:data` — Android Library (`com.android.library` + Room v6 + KSP).
  - `com.example.data.local`: `RxSheetDatabase`, `DrugDao`, FTS4 virtual tables.
  - `com.example.data.seed`: `JanAushadhiJsonParser` (2,445 PMBJP items: 2,126 medicines, 319 consumables).
  - `com.example.data.repository`: `RoomDrugRepository`, `AssetJanAushadhiRepository`, `RoomDrugImportRepository`.
- `:app` — Android Application (`com.android.application` + Compose M3).
  - `com.example.ui.state`: `DrugSearchViewModel`, `JanAushadhiViewModel`, `ClinicalAssessmentViewModel`, `QuickOpdViewModel`.
  - `com.example.ui.components`: `JanAushadhiWorkspace`, `DrugCatalogueWorkspace`, `QuickRxPane`, `SymptomWizardPane`, `CommandHeader`.

## Fast Verification Commands
- Pure logic & core domain tests: `gradle :core:test`
- Room, FTS4 & JanAushadhi asset tests: `gradle :data:testDebugUnitTest`
- Full APK verification: `compile_applet`

## Key UI `testTag` Identifiers
- Home Dashboard: `tile_jan_aushadhi`, `tile_quick_opd`, `tile_drug_index`
- Jan Aushadhi Workspace: `jan_aushadhi_search_input`, `jan_aushadhi_item_card_<id>`
- Drug Formulary: `search_input`, `filter_jan_aushadhi_chip`, `filter_active_only_chip`, `drug_row_<id>`
- OPD Prescription: `approve_prescription_button`, `swap_brand_button`
