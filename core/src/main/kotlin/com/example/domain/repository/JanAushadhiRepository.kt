package com.example.domain.repository

import com.example.domain.model.JanAushadhiGroupSummary
import com.example.domain.model.JanAushadhiItem
import com.example.domain.model.JanAushadhiScopeFilter

interface JanAushadhiRepository {
    suspend fun getAllItems(): List<JanAushadhiItem>
    suspend fun getGroups(scope: JanAushadhiScopeFilter = JanAushadhiScopeFilter.MEDICINES_ONLY): List<JanAushadhiGroupSummary>
    suspend fun search(
        query: String = "",
        scope: JanAushadhiScopeFilter = JanAushadhiScopeFilter.MEDICINES_ONLY,
        therapeuticGroup: String? = null
    ): List<JanAushadhiItem>
    suspend fun findByDrugCode(drugCode: String): JanAushadhiItem?
    suspend fun findByExternalId(externalId: String?): JanAushadhiItem?
    suspend fun findByCanonicalSaltKey(saltKey: String): List<JanAushadhiItem>
}
