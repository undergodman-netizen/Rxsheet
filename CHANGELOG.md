# Changelog

## Phase 2 — UX Redesign, Bright Neo-Glass Design System & Polish
- **Unified Bright Neo-Glass Design System**: Upgraded light/dark color palettes with WCAG >= 4.5:1 semantic contrast, translucent frosted card tokens (`RxGlassTokens`), `LocalReduceMotion` accessibility support, and shared primitives in `ui/designsystem/` (`RxGlassCard`, `RxSearchBar`, `RxStatusBadge`, `RxChip`, `RxBottomSheet`, `RxStateView`).
- **Card-vs-Inside-View UX Overhaul**:
  - Simplified Home Hub to a clean header, conditional Active Draft resume banner, instant Formulary omnibar, and 4 focused pillars (`Quick OPD Rx`, `Symptom & Diagnosis`, `Drug Formulary`, `Clinical Tools` sheet).
  - Consolidated Treatment Selection into the unified `DiseaseDetailPane` with `GenericBrandsBottomSheet` owning safety warnings, 1-tap safe swaps, and Indian market brands.
  - Redesigned the OPD Prescription Pad into clean 2-line printable-style `RxItemCard`s with `EditRxItemBottomSheet` for dosing/brand swap/removal and `ClinicalReferenceBottomSheet` for injectables, labs, triage, safety swaps, advice, and escalation.
  - Simplified Drug Formulary, Jan Aushadhi, Recent Rx History, and Templates lists into 2-line scan cards with dedicated inside views/sheets (`RxHistoryDetailScreen`, `TemplateDetailSheet`, `DrugDetailPane`).
  - Enabled direct <= 3-tap Formulary-to-Rx flow (`Home Omnibar -> DrugDetailPane -> Add to Rx`).
- **Clinical Governance & Performance**:
  - Added first-launch Clinical Decision-Support Disclaimer & consent persisted in DataStore, plus on-demand review in Clinician Profile.
  - Added Compose Compiler `app/compose_stability.conf`, `contentType`, `animateItem()`, merged TalkBack semantics, and >= 48dp touch targets.
- **Living Documentation & CI**: Added `ARCHITECTURE.md`, `CHANGELOG.md`, and `.github/workflows/android-ci.yml`.

## Phase 1 — Multi-Module Architecture, Persistence & Clinical Safety
- Split codebase into `:core` (pure JVM domain), `:data` (Room v7 + DataStore + WorkManager), and `:app` (Compose UI & Navigation).
- Migrated Room database safely to v7 with `finalized_prescriptions` history table and non-destructive migrations.
- Implemented typed Navigation Compose (`AppDestination`), PDF prescription slip generation (`PrescriptionPdfGenerator`), JSON workspace backup/restore, and `PrescriptionValidationEngine` sign-off gate.
