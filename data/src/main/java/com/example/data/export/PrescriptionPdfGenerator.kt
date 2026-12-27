package com.example.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.domain.clinical.BiologicalSex
import com.example.domain.clinical.ClinicalPatientContext
import com.example.domain.clinical.OpdPrescriptionDraft
import com.example.domain.clinical.engine.DosingQuantityCalculator
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generates clean, printable A4 Android [PdfDocument] OPD prescription slips inside
 * `cacheDir/rx_exports/` for zero-permission `FileProvider` sharing.
 */
class PrescriptionPdfGenerator(private val context: Context) {

    suspend fun generatePdf(
        draft: OpdPrescriptionDraft,
        patientContext: ClinicalPatientContext,
        clinicianName: String,
        clinicSubtitle: String,
        patientName: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "rx_exports").apply { mkdirs() }
            cleanupOldExports(exportDir)
            val file = File(exportDir, "RxSheet_OPD_$timestampMs.pdf")

            val pageWidth = 595 // A4 width @ 72 DPI
            val pageHeight = 842 // A4 height @ 72 DPI
            val margin = 40f
            val contentWidth = pageWidth - (margin * 2f)

            val doc = PdfDocument()
            var pageNumber = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas
            var y = margin

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 76, 129)
                textSize = 17f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 10.5f
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 76, 129)
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 10.5f
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 9.5f
            }
            val linePaint = Paint().apply {
                color = Color.rgb(203, 213, 225)
                strokeWidth = 1f
            }

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > pageHeight - 52f) {
                    canvas.drawLine(margin, pageHeight - 36f, pageWidth - margin, pageHeight - 36f, linePaint)
                    canvas.drawText(
                        "Clinical Decision Support — Verified by Clinician · Page $pageNumber",
                        margin,
                        pageHeight - 20f,
                        mutedPaint
                    )
                    doc.finishPage(page)
                    pageNumber += 1
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = margin
                }
            }

            fun drawWrapped(text: String, paint: Paint, lineHeight: Float = 14f, indent: Float = 0f) {
                val maxW = contentWidth - indent
                val words = text.split(" ")
                val current = StringBuilder()
                for (word in words) {
                    val candidate = if (current.isEmpty()) word else "$current $word"
                    if (paint.measureText(candidate) > maxW && current.isNotEmpty()) {
                        ensureSpace(lineHeight)
                        canvas.drawText(current.toString(), margin + indent, y, paint)
                        y += lineHeight
                        current.clear()
                        current.append(word)
                    } else {
                        current.clear()
                        current.append(candidate)
                    }
                }
                if (current.isNotEmpty()) {
                    ensureSpace(lineHeight)
                    canvas.drawText(current.toString(), margin + indent, y, paint)
                    y += lineHeight
                }
            }

            val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(timestampMs))
            canvas.drawText(clinicianName.ifBlank { "OPD Clinician" }, margin, y + 4f, headerPaint)
            y += 18f
            if (clinicSubtitle.isNotBlank()) {
                canvas.drawText(clinicSubtitle, margin, y, subHeaderPaint)
                y += 14f
            }
            canvas.drawText("Date: $dateStr", margin, y, mutedPaint)
            y += 10f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 18f

            val cleanName = patientName.trim()
            val demoParts = buildList {
                if (cleanName.isNotEmpty()) add("Patient: $cleanName")
                patientContext.ageYears?.let { add("Age: ${it}y") }
                if (patientContext.sex != BiologicalSex.UNSPECIFIED) add("Sex: ${patientContext.sex.label}")
                patientContext.weightKg?.let { add("Wt: ${it}kg") }
                if (patientContext.isPregnant) add("Pregnant")
                if (patientContext.hasRenalImpairment) add("Renal Impairment")
            }
            if (demoParts.isNotEmpty()) {
                drawWrapped(demoParts.joinToString("  |  "), boldBodyPaint, 15f)
            }
            if (patientContext.knownAllergies.isNotEmpty()) {
                drawWrapped("Allergies: ${patientContext.knownAllergies.joinToString(", ")}", bodyPaint, 14f)
            }
            if (patientContext.chronicComorbidities.isNotEmpty()) {
                drawWrapped("Comorbidities: ${patientContext.chronicComorbidities.joinToString(", ")}", bodyPaint, 14f)
            }

            val icdSuffix = if (draft.icd10Code.isNotBlank()) " [${draft.icd10Code}]" else ""
            drawWrapped("Diagnosis: ${draft.allDiagnosesLabel}$icdSuffix (${draft.specialty})", boldBodyPaint, 15f)
            y += 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 18f

            ensureSpace(24f)
            canvas.drawText("Rx  (${draft.items.size} items)", margin, y, sectionPaint)
            y += 16f

            draft.items.forEachIndexed { index, item ->
                ensureSpace(44f)
                val titleLine = DosingQuantityCalculator.formatFormulationAndBrand(
                    formulation = item.formulation,
                    brandName = item.brandName,
                    doseStrength = item.doseStrength
                )
                val scheduleLine = DosingQuantityCalculator.formatRealPrescriptionScheduleLine(item)
                val shorthand = item.indianShorthand.takeIf { it.isNotBlank() }?.let { " [$it]" }.orEmpty()
                drawWrapped("${index + 1}. $titleLine$shorthand", boldBodyPaint, 14f)
                drawWrapped("$scheduleLine · ${item.instructions}", bodyPaint, 13f, indent = 14f)
                drawWrapped("Generic: ${item.genericName} ${item.doseStrength}", mutedPaint, 12f, indent = 14f)
                y += 4f
            }

            if (draft.investigations.isNotEmpty()) {
                y += 8f
                ensureSpace(22f)
                canvas.drawText("INVESTIGATIONS ADVISED", margin, y, sectionPaint)
                y += 14f
                draft.investigations.forEach { lab -> drawWrapped("• $lab", bodyPaint, 13f, indent = 8f) }
            }

            val adviceList = (draft.nonPharmacologicalAdvice + draft.dietAndHydration).distinct()
            if (adviceList.isNotEmpty()) {
                y += 8f
                ensureSpace(22f)
                canvas.drawText("ADVICE & DIET", margin, y, sectionPaint)
                y += 14f
                adviceList.forEach { adv -> drawWrapped("• $adv", bodyPaint, 13f, indent = 8f) }
            }

            if (draft.precautionsAndRedFlags.isNotEmpty()) {
                y += 8f
                ensureSpace(22f)
                canvas.drawText("RED-FLAG PRECAUTIONS", margin, y, sectionPaint)
                y += 14f
                draft.precautionsAndRedFlags.forEach { rf -> drawWrapped("• $rf", bodyPaint, 13f, indent = 8f) }
            }

            y += 10f
            drawWrapped("Follow-up: ${draft.followUpPlan}", boldBodyPaint, 14f)
            if (draft.clinicianNotes.isNotBlank()) {
                drawWrapped("Clinician Notes: ${draft.clinicianNotes}", bodyPaint, 14f)
            }

            canvas.drawLine(margin, pageHeight - 36f, pageWidth - margin, pageHeight - 36f, linePaint)
            canvas.drawText(
                "Clinical Decision Support — Verified by Clinician · Page $pageNumber",
                margin,
                pageHeight - 20f,
                mutedPaint
            )

            doc.finishPage(page)
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            doc.close()
            file
        }
    }

    private fun cleanupOldExports(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
        files.drop(10).forEach { runCatching { it.delete() } }
    }
}
