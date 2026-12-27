package com.example.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.domain.model.BodhiGraphSummary
import com.example.domain.model.BodhiSymptom
import com.example.domain.model.CatalogSummary
import com.example.domain.model.Drug
import com.example.domain.model.ImportProgress
import com.example.domain.model.ImportStage
import com.example.domain.text.DrugNormalizer
import com.example.ui.components.CommandHeader
import com.example.ui.components.CsvImportSheet
import com.example.ui.components.DrugDetailPane
import com.example.ui.components.DrugListPane
import com.example.ui.components.MinimalProfilePane
import com.example.ui.components.SymptomWizardPane
import com.example.ui.state.ClinicalAssessmentUiState
import com.example.ui.state.DiagnosisBrowseState
import com.example.ui.state.ListSectionMode
import com.example.ui.state.SymptomTriageState
import com.example.ui.theme.RxSheetTheme
import com.example.ui.theme.RxThemeMode

@Preview(name = "Porcelain Light - Symptom Wizard", showBackground = true, widthDp = 412, heightDp = 760)
@Composable
private fun PreviewSymptomWizardLight() {
    RxSheetTheme(themeMode = RxThemeMode.LIGHT) {
        SymptomWizardPreviewContent()
    }
}

@Preview(name = "Forest Dark - Symptom Wizard", showBackground = true, widthDp = 412, heightDp = 760)
@Composable
private fun PreviewSymptomWizardDark() {
    RxSheetTheme(themeMode = RxThemeMode.DARK) {
        SymptomWizardPreviewContent()
    }
}

@Composable
private fun SymptomWizardPreviewContent() {
    val previewSymptoms = listOf(
        BodhiSymptom(id = 1L, name = "Fever", normalizedName = "fever", category = "General", variants = listOf("High grade", "With chills")),
        BodhiSymptom(id = 2L, name = "Cough", normalizedName = "cough", category = "Respiratory", variants = listOf("Dry", "Productive"))
    )
    SymptomWizardPane(
        uiState = ClinicalAssessmentUiState(
            graphStats = BodhiGraphSummary(
                symptomCount = 555,
                conditionCount = 555,
                genericMappingCount = 1528,
                synonymBridgeCount = 80
            ),
            symptomState = SymptomTriageState(
                categories = listOf("ENT", "General", "Respiratory", "GI"),
                availableSymptoms = previewSymptoms,
                selectedSymptoms = previewSymptoms
            ),
            diagnosisState = DiagnosisBrowseState()
        ),
        onAction = {},
        onFormatPrescriptionText = { "" }
    )
}

@Preview(name = "Porcelain Light - Profile & Data Engines", showBackground = true, widthDp = 412, heightDp = 760)
@Composable
private fun PreviewMinimalProfileLight() {
    RxSheetTheme(themeMode = RxThemeMode.LIGHT) {
        MinimalProfilePane(
            catalogSummary = CatalogSummary(
                totalCount = 253973,
                activeCount = 246110,
                sourceName = "indian_medicine_data.csv",
                isSeeded = false
            ),
            bodhiSummary = BodhiGraphSummary(
                symptomCount = 555,
                conditionCount = 555,
                synonymBridgeCount = 80
            ),
            themeMode = RxThemeMode.LIGHT,
            onSelectThemeMode = {},
            onOpenImportSheet = {},
            onOpenBodhiImportSheet = {},
            onOpenRxSheet = {}
        )
    }
}

@Preview(name = "Forest Dark - Profile & Data Engines", showBackground = true, widthDp = 412, heightDp = 760)
@Composable
private fun PreviewMinimalProfileDark() {
    RxSheetTheme(themeMode = RxThemeMode.DARK) {
        MinimalProfilePane(
            catalogSummary = CatalogSummary(
                totalCount = 253973,
                activeCount = 246110,
                sourceName = "indian_medicine_data.csv",
                isSeeded = false
            ),
            bodhiSummary = BodhiGraphSummary(
                symptomCount = 555,
                conditionCount = 555,
                synonymBridgeCount = 80
            ),
            themeMode = RxThemeMode.DARK,
            onSelectThemeMode = {},
            onOpenImportSheet = {},
            onOpenBodhiImportSheet = {},
            onOpenRxSheet = {}
        )
    }
}

@Preview(name = "Porcelain Light - Medicine Search Workspace", showBackground = true, widthDp = 412, heightDp = 760)
@Composable
private fun PreviewSearchWorkspaceCompactLight() {
    RxSheetTheme(themeMode = RxThemeMode.LIGHT) {
        SearchWorkspacePreviewContent()
    }
}

@Preview(name = "Forest Dark - Medicine Search Workspace", showBackground = true, widthDp = 412, heightDp = 760)
@Composable
private fun PreviewSearchWorkspaceCompactDark() {
    RxSheetTheme(themeMode = RxThemeMode.DARK) {
        SearchWorkspacePreviewContent()
    }
}

@Composable
private fun SearchWorkspacePreviewContent() {
    Column(modifier = Modifier.fillMaxSize()) {
        CommandHeader(
            query = "amox clav",
            recentsOnly = false,
            queryLatencyMs = 8L,
            catalogSummary = CatalogSummary(
                totalCount = 253973,
                activeCount = 246110,
                sourceName = "indian_medicine_data.csv",
                isSeeded = false
            ),
            onQueryChanged = {},
            onClearQuery = {},
            onToggleRecentsOnly = {},
            onOpenImportSheet = {}
        )
        DrugListPane(
            drugs = previewSampleDrugs,
            query = "amox clav",
            sectionMode = ListSectionMode.SEARCH_RESULTS,
            usedTypoFallback = false,
            queryLatencyMs = 8L,
            selectedDrugId = 1L,
            isTwoPane = false,
            recentsOnly = false,
            onSelectDrug = {}
        )
    }
}

@Preview(name = "Porcelain Light - Drug Detail Monograph", showBackground = true, widthDp = 480, heightDp = 820)
@Composable
private fun PreviewDrugDetailMonographLight() {
    val selected = previewSampleDrugs.first()
    val alternatives = previewSampleDrugs.drop(1).take(2)
    RxSheetTheme(themeMode = RxThemeMode.LIGHT) {
        DrugDetailPane(
            drug = selected,
            alternatives = alternatives,
            isLoadingAlternatives = false,
            onBack = {},
            onSelectAlternative = {},
            onPivotToSaltSearch = {},
            onPivotToManufacturerSearch = {}
        )
    }
}

@Preview(name = "Forest Dark - Drug Detail Monograph", showBackground = true, widthDp = 480, heightDp = 820)
@Composable
private fun PreviewDrugDetailMonographDark() {
    val selected = previewSampleDrugs.first()
    val alternatives = previewSampleDrugs.drop(1).take(2)
    RxSheetTheme(themeMode = RxThemeMode.DARK) {
        DrugDetailPane(
            drug = selected,
            alternatives = alternatives,
            isLoadingAlternatives = false,
            onBack = {},
            onSelectAlternative = {},
            onPivotToSaltSearch = {},
            onPivotToManufacturerSearch = {}
        )
    }
}

private val previewSampleDrugs: List<Drug> = listOf(
    Drug(
        id = 1L,
        externalId = "1",
        name = "Augmentin 625 Duo Tablet",
        priceInr = 223.42,
        isDiscontinued = false,
        manufacturerName = "Glaxo SmithKline Pharmaceuticals Ltd",
        drugType = "allopathy",
        packSizeLabel = "strip of 10 tablets",
        composition = "Amoxycillin (500mg) + Clavulanic Acid (125mg)",
        compositionParts = DrugNormalizer.parseCompositionParts("Amoxycillin (500mg) + Clavulanic Acid (125mg)"),
        compositionKey = "amoxycillin 500mg+clavulanic acid 125mg"
    ),
    Drug(
        id = 2L,
        externalId = "2",
        name = "Moxikind-CV 625 Tablet",
        priceInr = 148.50,
        isDiscontinued = false,
        manufacturerName = "Mankind Pharma Ltd",
        drugType = "allopathy",
        packSizeLabel = "strip of 10 tablets",
        composition = "Amoxycillin (500mg) + Clavulanic Acid (125mg)",
        compositionParts = DrugNormalizer.parseCompositionParts("Amoxycillin (500mg) + Clavulanic Acid (125mg)"),
        compositionKey = "amoxycillin 500mg+clavulanic acid 125mg"
    ),
    Drug(
        id = 3L,
        externalId = "3",
        name = "Clavam 625 Tablet",
        priceInr = 198.00,
        isDiscontinued = false,
        manufacturerName = "Alkem Laboratories Ltd",
        drugType = "allopathy",
        packSizeLabel = "strip of 10 tablets",
        composition = "Amoxycillin (500mg) + Clavulanic Acid (125mg)",
        compositionParts = DrugNormalizer.parseCompositionParts("Amoxycillin (500mg) + Clavulanic Acid (125mg)"),
        compositionKey = "amoxycillin 500mg+clavulanic acid 125mg"
    )
)

@Preview(name = "Porcelain Light - CSV Import Progress", showBackground = true, widthDp = 480, heightDp = 620)
@Composable
private fun PreviewCsvImportStreaming() {
    RxSheetTheme(themeMode = RxThemeMode.LIGHT) {
        CsvImportSheet(
            catalogSummary = CatalogSummary(totalCount = 50, activeCount = 48, isSeeded = true),
            importProgress = ImportProgress.Running(
                bytesRead = 19_400_000L,
                totalBytes = 34_600_000L,
                rowsImported = 141_820,
                rowsSkipped = 180,
                stage = ImportStage.STREAMING_ROWS,
                elapsedMs = 6_400L
            ),
            onPickCsvFile = {},
            onImportFromGitHub = {},
            onCancelImport = {},
            onResetToSeed = {},
            onDismiss = {}
        )
    }
}
