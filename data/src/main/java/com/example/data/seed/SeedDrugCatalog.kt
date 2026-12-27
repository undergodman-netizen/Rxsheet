package com.example.data.seed

import com.example.data.local.entity.DrugEntity
import com.example.domain.model.Drug
import com.example.domain.text.DrugNormalizer

object SeedDrugCatalog {

    private data class SeedSpec(
        val externalId: String,
        val name: String,
        val priceInr: Double,
        val isDiscontinued: Boolean,
        val manufacturer: String,
        val packSize: String,
        val composition: String,
        val type: String = "allopathy"
    )

    private val rawSpecs: List<SeedSpec> = listOf(
        SeedSpec("seed-01", "Augmentin 625 Duo Tablet", 223.42, false, "Glaxo SmithKline Pharmaceuticals Ltd", "strip of 10 tablets", "Amoxycillin (500mg) + Clavulanic Acid (125mg)"),
        SeedSpec("seed-02", "Clavam 625 Tablet", 201.71, false, "Alkem Laboratories Ltd", "strip of 10 tablets", "Amoxycillin (500mg) + Clavulanic Acid (125mg)"),
        SeedSpec("seed-03", "Moxikind-CV 625 Tablet", 142.00, false, "Mankind Pharma Ltd", "strip of 10 tablets", "Amoxycillin (500mg) + Clavulanic Acid (125mg)"),
        SeedSpec("seed-04", "Megamentin 625 Tablet", 185.50, false, "Aristo Pharmaceuticals Pvt Ltd", "strip of 10 tablets", "Amoxycillin (500mg) + Clavulanic Acid (125mg)"),
        SeedSpec("seed-05", "Advent 625 Tablet", 192.00, true, "Cipla Ltd", "strip of 10 tablets", "Amoxycillin (500mg) + Clavulanic Acid (125mg)"),
        SeedSpec("seed-06", "Azithral 500 Tablet", 131.94, false, "Alembic Pharmaceuticals Ltd", "strip of 5 tablets", "Azithromycin (500mg)"),
        SeedSpec("seed-07", "Azee 500 Tablet", 119.50, false, "Cipla Ltd", "strip of 5 tablets", "Azithromycin (500mg)"),
        SeedSpec("seed-08", "Zady 500 Tablet", 104.00, false, "Mankind Pharma Ltd", "strip of 5 tablets", "Azithromycin (500mg)"),
        SeedSpec("seed-09", "Monocef-O 200 Tablet", 168.00, false, "Aristo Pharmaceuticals Pvt Ltd", "strip of 10 tablets", "Cefpodoxime Proxetil (200mg)"),
        SeedSpec("seed-10", "Cepodem 200 Tablet", 156.20, false, "Sun Pharmaceutical Industries Ltd", "strip of 10 tablets", "Cefpodoxime Proxetil (200mg)"),
        SeedSpec("seed-11", "Taxim-O 200 Tablet", 109.50, false, "Alkem Laboratories Ltd", "strip of 10 tablets", "Cefixime (200mg)"),
        SeedSpec("seed-12", "Zifi 200 Tablet", 107.80, false, "FDC Ltd", "strip of 10 tablets", "Cefixime (200mg)"),
        SeedSpec("seed-13", "Ciplox 500 Tablet", 46.80, false, "Cipla Ltd", "strip of 10 tablets", "Ciprofloxacin (500mg)"),
        SeedSpec("seed-14", "Metrogyl 400 Tablet", 24.60, false, "JB Chemicals and Pharmaceuticals Ltd", "strip of 15 tablets", "Metronidazole (400mg)"),
        SeedSpec("seed-15", "Zerodol-P Tablet", 66.00, false, "Ipca Laboratories Ltd", "strip of 10 tablets", "Aceclofenac (100mg) + Paracetamol (325mg)"),
        SeedSpec("seed-16", "Hifenac-P Tablet", 89.40, false, "Intas Pharmaceuticals Ltd", "strip of 15 tablets", "Aceclofenac (100mg) + Paracetamol (325mg)"),
        SeedSpec("seed-17", "Hifenac-SP Tablet", 112.50, false, "Intas Pharmaceuticals Ltd", "strip of 10 tablets", "Aceclofenac (100mg) + Paracetamol (325mg) + Serratiopeptidase (15mg)"),
        SeedSpec("seed-18", "Aldigesic-P Tablet", 52.30, false, "Alkem Laboratories Ltd", "strip of 10 tablets", "Aceclofenac (100mg) + Paracetamol (325mg)"),
        SeedSpec("seed-19", "Zerodol-SP Tablet", 118.00, false, "Ipca Laboratories Ltd", "strip of 10 tablets", "Aceclofenac (100mg) + Paracetamol (325mg) + Serratiopeptidase (15mg)"),
        SeedSpec("seed-20", "Combiflam Tablet", 44.20, false, "Sanofi India Ltd", "strip of 20 tablets", "Ibuprofen (400mg) + Paracetamol (325mg)"),
        SeedSpec("seed-21", "Nise 100 Tablet", 96.50, true, "Dr Reddy's Laboratories Ltd", "strip of 15 tablets", "Nimesulide (100mg)"),
        SeedSpec("seed-21", "Dolo 650 Tablet", 33.76, false, "Micro Labs Ltd", "strip of 15 tablets", "Paracetamol (650mg)"),
        SeedSpec("seed-22", "Calpol 650 Tablet", 30.90, false, "Glaxo SmithKline Pharmaceuticals Ltd", "strip of 15 tablets", "Paracetamol (650mg)"),
        SeedSpec("seed-23", "P-650 Tablet", 22.10, false, "Apex Laboratories Pvt Ltd", "strip of 10 tablets", "Paracetamol (650mg)"),
        SeedSpec("seed-24", "Crocin Advance 500 Tablet", 20.50, false, "Haleon India Ltd", "strip of 20 tablets", "Paracetamol (500mg)"),
        SeedSpec("seed-25", "Pan 40 Tablet", 169.00, false, "Alkem Laboratories Ltd", "strip of 15 tablets", "Pantoprazole (40mg)"),
        SeedSpec("seed-26", "Pantocid 40 Tablet", 163.50, false, "Sun Pharmaceutical Industries Ltd", "strip of 15 tablets", "Pantoprazole (40mg)"),
        SeedSpec("seed-27", "Pantop 40 Tablet", 148.20, false, "Aristo Pharmaceuticals Pvt Ltd", "strip of 15 tablets", "Pantoprazole (40mg)"),
        SeedSpec("seed-28", "Pan-D Capsule PR", 199.00, false, "Alkem Laboratories Ltd", "strip of 15 capsules", "Domperidone (30mg) + Pantoprazole (40mg)"),
        SeedSpec("seed-29", "Pantocid DSR Capsule", 206.40, false, "Sun Pharmaceutical Industries Ltd", "strip of 15 capsules", "Pantoprazole (40mg) + Domperidone (30mg)"),
        SeedSpec("seed-30", "Omez 20 Capsule", 58.60, false, "Dr Reddy's Laboratories Ltd", "strip of 20 capsules", "Omeprazole (20mg)"),
        SeedSpec("seed-31", "Rantac 150 Tablet", 42.10, true, "JB Chemicals and Pharmaceuticals Ltd", "strip of 30 tablets", "Ranitidine (150mg)"),
        SeedSpec("seed-32", "Ondem 4 Tablet", 52.40, false, "Alkem Laboratories Ltd", "strip of 10 tablets", "Ondansetron (4mg)"),
        SeedSpec("seed-33", "Vomikind-MD 4 Tablet", 43.80, false, "Mankind Pharma Ltd", "strip of 10 tablets", "Ondansetron (4mg)"),
        SeedSpec("seed-34", "Montair-LC Tablet", 213.00, false, "Cipla Ltd", "strip of 15 tablets", "Levocetirizine (5mg) + Montelukast (10mg)"),
        SeedSpec("seed-35", "Montek LC Tablet", 198.50, false, "Sun Pharmaceutical Industries Ltd", "strip of 10 tablets", "Levocetirizine (5mg) + Montelukast (10mg)"),
        SeedSpec("seed-36", "Telekast-L Tablet", 154.00, false, "Lupin Ltd", "strip of 10 tablets", "Montelukast (10mg) + Levocetirizine (5mg)"),
        SeedSpec("seed-37", "Allegra 120mg Tablet", 218.60, false, "Sanofi India Ltd", "strip of 10 tablets", "Fexofenadine (120mg)"),
        SeedSpec("seed-38", "Okacet Tablet", 19.50, false, "Cipla Ltd", "strip of 10 tablets", "Cetirizine (10mg)"),
        SeedSpec("seed-39", "Asthalin 100mcg Inhaler", 164.00, false, "Cipla Ltd", "1 inhaler of 200 mdi", "Salbutamol (100mcg)"),
        SeedSpec("seed-40", "Ascoril D Plus Syrup", 136.00, false, "Glenmark Pharmaceuticals Ltd", "bottle of 100 ml syrup", "Phenylephrine (5mg) + Chlorpheniramine Maleate (2mg) + Dextromethorphan Hydrobromide (10mg)"),
        SeedSpec("seed-41", "Telma 40 Tablet", 232.00, false, "Glenmark Pharmaceuticals Ltd", "strip of 30 tablets", "Telmisartan (40mg)"),
        SeedSpec("seed-42", "Telmikind 40 Tablet", 43.50, false, "Mankind Pharma Ltd", "strip of 10 tablets", "Telmisartan (40mg)"),
        SeedSpec("seed-43", "Amlong 5 Tablet", 31.40, false, "Micro Labs Ltd", "strip of 15 tablets", "Amlodipine (5mg)"),
        SeedSpec("seed-44", "Stamlo 5 Tablet", 48.20, false, "Dr Reddy's Laboratories Ltd", "strip of 15 tablets", "Amlodipine (5mg)"),
        SeedSpec("seed-45", "Glycomet-GP 1 Tablet PR", 132.50, false, "USV Ltd", "strip of 15 tablets", "Glimepiride (1mg) + Metformin (500mg)"),
        SeedSpec("seed-46", "Glimestar-M 1 Tablet PR", 94.00, false, "Mankind Pharma Ltd", "strip of 15 tablets", "Glimepiride (1mg) + Metformin (500mg)"),
        SeedSpec("seed-47", "Ecosprin 75 Tablet", 5.20, false, "USV Ltd", "strip of 14 tablets", "Aspirin (75mg)"),
        SeedSpec("seed-48", "Atorva 10 Tablet", 74.00, false, "Zydus Cadila", "strip of 15 tablets", "Atorvastatin (10mg)"),
        SeedSpec("seed-49", "Lipitor 10 Tablet", 162.00, true, "Pfizer Ltd", "strip of 10 tablets", "Atorvastatin (10mg)"),
        SeedSpec("seed-50", "Thyronorm 50mcg Tablet", 184.50, false, "Abbott", "bottle of 120 tablets", "Levothyroxine (50mcg)"),
        SeedSpec("seed-51", "Shelcal 500 Tablet", 131.30, false, "Torrent Pharmaceuticals Ltd", "strip of 15 tablets", "Elemental Calcium (500mg) + Vitamin D3 (250IU)"),
        SeedSpec("seed-52", "T-Bact 2% Ointment", 128.00, false, "Glaxo SmithKline Pharmaceuticals Ltd", "tube of 5 gm ointment", "Mupirocin (2% w/w)")
    )

    fun createSeedEntities(): List<DrugEntity> {
        return rawSpecs.map { spec ->
            DrugEntity(
                externalId = spec.externalId,
                name = spec.name,
                nameNorm = DrugNormalizer.normalizeSearchText(spec.name),
                priceInr = spec.priceInr,
                isDiscontinued = spec.isDiscontinued,
                manufacturerName = spec.manufacturer,
                drugType = spec.type,
                packSizeLabel = spec.packSize,
                composition = spec.composition,
                compositionNorm = DrugNormalizer.normalizeSearchText(spec.composition),
                compositionKey = DrugNormalizer.buildCompositionKey(spec.composition),
                sourceTag = Drug.SOURCE_SEED,
                dosageFormCode = com.example.data.local.entity.DrugDosageFormCode.classify(spec.name, spec.packSize),
                isCombination = com.example.data.local.entity.DrugDosageFormCode.isCombinationFlag(spec.composition)
            )
        }
    }
}
