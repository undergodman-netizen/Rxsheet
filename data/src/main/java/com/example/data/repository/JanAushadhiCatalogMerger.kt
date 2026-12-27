package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.RxSheetDatabase
import com.example.data.local.dao.DrugDao
import com.example.data.local.entity.DrugEntity
import com.example.domain.model.Drug
import com.example.domain.repository.JanAushadhiRepository
import com.example.domain.text.DrugNormalizer

object JanAushadhiCatalogMerger {

    suspend fun ensureMergedIntoRoom(
        database: RxSheetDatabase,
        drugDao: DrugDao,
        janAushadhiRepository: JanAushadhiRepository
    ) {
        val count = drugDao.countBySourceTag(Drug.SOURCE_JAN_AUSHADHI)
        if (count > 0) return

        val items = janAushadhiRepository.getAllItems()
        if (items.isEmpty()) return

        val entities = items.map { item ->
            val comp = item.composition.ifBlank { item.genericName }
            DrugEntity(
                externalId = "PMBJP-${item.drugCode}",
                name = item.genericName,
                nameNorm = DrugNormalizer.normalizeSearchText(item.genericName),
                priceInr = item.mrp,
                isDiscontinued = false,
                manufacturerName = Drug.JAN_AUSHADHI_MANUFACTURER,
                drugType = item.therapeuticGroup,
                packSizeLabel = item.unitSize,
                composition = comp,
                compositionNorm = DrugNormalizer.normalizeSearchText(comp),
                compositionKey = item.canonicalSaltKey,
                sourceTag = Drug.SOURCE_JAN_AUSHADHI,
                dosageFormCode = com.example.data.local.entity.DrugDosageFormCode.classify(item.genericName, item.unitSize),
                isCombination = com.example.data.local.entity.DrugDosageFormCode.isCombinationFlag(comp)
            )
        }

        database.withTransaction {
            val savedTriggers = database.captureAndDropDrugFtsTriggers()
            try {
                // Insert in batches of 1,000
                for (chunk in entities.chunked(1000)) {
                    drugDao.insertDrugs(chunk)
                }
            } finally {
                database.restoreTriggers(savedTriggers)
            }
            database.rebuildAndOptimizeFtsIndex()

            val meta = drugDao.getCatalogMetaSnapshot()
            if (meta != null) {
                val total = drugDao.countAllDrugs()
                val active = drugDao.countActiveDrugs()
                drugDao.upsertCatalogMeta(
                    meta.copy(
                        totalCount = total,
                        activeCount = active
                    )
                )
            }
        }
    }
}
