package com.example.domain.clinical.engine

import com.example.domain.clinical.SymptomClusterGroup
import com.example.domain.model.BodhiSymptom

/**
 * Groups selected BODHI-S symptoms by their anatomical/physiological system category.
 */
object SymptomClusterEngine {

    fun cluster(symptoms: List<BodhiSymptom>): List<SymptomClusterGroup> {
        if (symptoms.isEmpty()) return emptyList()
        return symptoms
            .groupBy { it.category.ifBlank { "General Clinical" } }
            .entries
            .sortedByDescending { it.value.size }
            .map { (category, list) ->
                SymptomClusterGroup(
                    systemCategory = category,
                    symptoms = list.sortedBy { it.name }
                )
            }
    }

    fun groupCommonSymptomsBySystem(
        symptoms: List<BodhiSymptom>
    ): List<Pair<String, List<BodhiSymptom>>> {
        if (symptoms.isEmpty()) return emptyList()
        val buckets = linkedMapOf<String, MutableList<BodhiSymptom>>(
            "General & Fever" to mutableListOf(),
            "ENT & Respiratory" to mutableListOf(),
            "Gastrointestinal" to mutableListOf(),
            "Cardio, Renal & Metabolic" to mutableListOf(),
            "Musculoskeletal" to mutableListOf(),
            "Skin, Neuro & Eye" to mutableListOf()
        )
        symptoms.forEach { symptom ->
            val cat = symptom.category.lowercase()
            val key = when {
                cat.contains("general") -> "General & Fever"
                cat.contains("ent") || cat.contains("respiratory") -> "ENT & Respiratory"
                cat.contains("gastro") -> "Gastrointestinal"
                cat.contains("cardio") || cat.contains("genito") || cat.contains("endocrine") -> "Cardio, Renal & Metabolic"
                cat.contains("musculo") -> "Musculoskeletal"
                else -> "Skin, Neuro & Eye"
            }
            buckets.getValue(key).add(symptom)
        }
        return buckets.entries
            .filter { it.value.isNotEmpty() }
            .map { it.key to it.value }
    }
}
