package com.example.domain.clinical

/**
 * Persisted record of an approved OPD prescription stored in Room (`finalized_prescriptions`).
 */
data class FinalizedPrescription(
    val id: String,
    val createdAtMs: Long,
    val patientName: String,
    val diagnosisLabel: String,
    val specialty: String,
    val itemCount: Int,
    val draft: OpdPrescriptionDraft,
    val patientContext: ClinicalPatientContext,
    val formattedText: String
)
