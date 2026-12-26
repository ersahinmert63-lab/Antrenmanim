package com.antrenmanim.app.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.antrenmanim.parser.WorkoutPdfParser
import com.antrenmanim.parser.model.ExtractedLine
import com.antrenmanim.parser.model.ExtractedPage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File

data class ExtractedPdfDocument(
    val pages: List<ExtractedPage>,
    val fileName: String,
    val sourceHash: String,
    val usedOcr: Boolean
)

class PdfDocumentExtractor(private val context: Context) {

    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    suspend fun extractPages(uri: Uri): ExtractedPdfDocument = withContext(Dispatchers.IO) {
        val fileName = resolveFileName(uri) ?: "program.pdf"
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("PDF dosyası okunamadı.")

        val sourceHash = WorkoutPdfParser.sha256Hex(bytes)

        // 1) Koordinat ve yazı boyutu duyarlı metin katmanı çıkarımı
        val textPages = extractTextLayerPages(bytes)
        val totalMeaningfulChars = textPages.sumOf { p ->
            p.lines.sumOf { l -> l.text.count { it.isLetterOrDigit() } }
        }
        val minExpectedChars = (textPages.size.coerceAtLeast(1) * 25)

        if (totalMeaningfulChars >= minExpectedChars) {
            ExtractedPdfDocument(
                pages = textPages,
                fileName = fileName,
                sourceHash = sourceHash,
                usedOcr = false
            )
        } else {
            // 2) Taranmış PDF: kontrast iyileştirme + döndürme düzeltmesi + offline ML Kit OCR
            val ocrPages = extractPagesWithOcr(bytes)
            if (ocrPages.any { it.lines.isNotEmpty() }) {
                ExtractedPdfDocument(
                    pages = ocrPages,
                    fileName = fileName,
                    sourceHash = sourceHash,
                    usedOcr = true
                )
            } else {
                ExtractedPdfDocument(
                    pages = textPages,
                    fileName = fileName,
                    sourceHash = sourceHash,
                    usedOcr = false
                )
            }
        }
    }

    private fun extractTextLayerPages(bytes: ByteArray): List<ExtractedPage> {
        return try {
            PDDocument.load(ByteArrayInputStream(bytes)).use { document ->
                LayoutAwarePdfStripper().extractPages(document)
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private suspend fun extractPagesWithOcr(bytes: ByteArray): List<ExtractedPage> {
        val tempFile = File.createTempFile("ocr_input_", ".pdf", context.cacheDir)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val extractedPages = mutableListOf<ExtractedPage>()

        try {
            tempFile.writeBytes(bytes)
            ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val pagesToScan = renderer.pageCount.coerceAtMost(20)
                    for (pageIndex in 0 until pagesToScan) {
                        renderer.openPage(pageIndex).use { page ->
                            val scale = minOf(2.0f, 2048f / maxOf(page.width, page.height).toFloat())
                            val width = (page.width * scale).toInt().coerceAtLeast(1)
                            val height = (page.height * scale).toInt().coerceAtLeast(1)
                            val rawBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            var enhanced: Bitmap? = null
                            try {
                                val canvas = Canvas(rawBitmap)
                                canvas.drawColor(Color.WHITE)
                                page.render(rawBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                // Kontrast iyileştirme (taranmış belgeler için)
                                enhanced = OcrImagePreprocessor.enhanceContrast(rawBitmap)

                                // İlk geçiş + düşük sonuçta döndürme düzeltmesi (90° / 270°)
                                var bestVision = recognizer.process(InputImage.fromBitmap(enhanced, 0)).await()
                                var bestScore = scoreVisionText(bestVision)

                                if (bestScore < 35) {
                                    for (angle in listOf(90f, 270f)) {
                                        val rotated = OcrImagePreprocessor.rotate(enhanced, angle)
                                        try {
                                            val candidate = recognizer.process(InputImage.fromBitmap(rotated, 0)).await()
                                            val score = scoreVisionText(candidate)
                                            if (score > bestScore) {
                                                bestScore = score
                                                bestVision = candidate
                                            }
                                        } finally {
                                            rotated.recycle()
                                        }
                                    }
                                }

                                val allLines = bestVision.textBlocks.flatMap { it.lines }
                                val heights = allLines.mapNotNull { it.boundingBox?.height()?.toFloat() }.sorted()
                                val medianH = heights.getOrNull(heights.size / 2)?.coerceAtLeast(10f) ?: 20f

                                val orderedLines = allLines
                                    .sortedWith(
                                        compareBy(
                                            { (it.boundingBox?.top ?: 0) / 14 },
                                            { it.boundingBox?.left ?: 0 }
                                        )
                                    )
                                    .map { line ->
                                        val h = line.boundingBox?.height()?.toFloat() ?: medianH
                                        ExtractedLine(
                                            text = line.text,
                                            pageNumber = pageIndex + 1,
                                            fontSize = h,
                                            isVisualHeading = h >= medianH * 1.25f && line.text.length in 3..64
                                        )
                                    }

                                extractedPages.add(ExtractedPage(pageNumber = pageIndex + 1, lines = orderedLines))
                            } finally {
                                enhanced?.recycle()
                                rawBitmap.recycle()
                            }
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // Hata durumunda mevcut metin katmanına düşülür
        } finally {
            recognizer.close()
            tempFile.delete()
        }

        return extractedPages
    }

    private fun scoreVisionText(text: Text): Int =
        text.text.count { it.isLetterOrDigit() }

    private fun resolveFileName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Throwable) {
            null
        }
    }
}
