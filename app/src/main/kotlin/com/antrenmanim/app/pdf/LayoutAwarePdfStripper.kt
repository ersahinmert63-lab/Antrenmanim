package com.antrenmanim.app.pdf

import com.antrenmanim.parser.model.ExtractedLine
import com.antrenmanim.parser.model.ExtractedPage
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlin.math.abs

/**
 * Koordinat duyarlı PDF metin çıkarıcı:
 * - Hiçbir glif asla düşürülmez (orta bant dahil, ör. "90 sec" kırpılmaz!).
 * - Dikey merkez + uyarlanabilir Y toleransı ile bold büyük hareket adı ve sağ-hizalı metrikler aynı satırda birleşir.
 * - Yalnızca sayfa içinde gerçek bir 2 sütunlu bant varsa (ör. BLOCK A | BLOCK B)
 *   o bant kendi içinde sol sütun -> sağ sütun olarak temizce ayrılır.
 */
class LayoutAwarePdfStripper : PDFTextStripper() {

    private data class GlyphSpan(
        val text: String,
        val minX: Float,
        val maxX: Float,
        val centerY: Float,
        val avgFontSize: Float,
        val isBold: Boolean
    ) {
        val midX: Float get() = (minX + maxX) * 0.5f
    }

    private data class RawLine(
        val centerY: Float,
        val avgFontSize: Float,
        val isBold: Boolean,
        val text: String
    )

    private val currentPageGlyphs = mutableListOf<TextPosition>()
    private val collectedPages = mutableListOf<ExtractedPage>()
    private var currentPageWidth: Float = 595f

    fun extractPages(document: PDDocument): List<ExtractedPage> {
        collectedPages.clear()
        sortByPosition = true
        for (pageIndex in 0 until document.numberOfPages) {
            val page = document.getPage(pageIndex)
            currentPageWidth = page.mediaBox?.width ?: 595f
            currentPageGlyphs.clear()
            startPage = pageIndex + 1
            endPage = pageIndex + 1
            getText(document)

            val extractedLines = buildOrderedLinesForPage(
                glyphs = currentPageGlyphs,
                pageNumber = pageIndex + 1,
                pageWidth = currentPageWidth
            )
            collectedPages.add(ExtractedPage(pageNumber = pageIndex + 1, lines = extractedLines))
        }
        return collectedPages.toList()
    }

    override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
        if (!textPositions.isNullOrEmpty()) {
            currentPageGlyphs.addAll(textPositions)
        }
        super.writeString(text, textPositions)
    }

    private fun buildOrderedLinesForPage(
        glyphs: List<TextPosition>,
        pageNumber: Int,
        pageWidth: Float
    ): List<ExtractedLine> {
        val visible = glyphs.filter { !it.unicode.isNullOrEmpty() && it.unicode != "\n" && it.unicode != "\r" }
        if (visible.isEmpty()) return emptyList()

        // 1) Önce uyarlanabilir dikey merkez toleransıyla satır kovalarına ayır (hiçbir glif atılmaz!)
        val sorted = visible.sortedWith(compareBy({ it.yDirAdj - it.fontSizeInPt * 0.35f }, { it.xDirAdj }))
        val rowBuckets = mutableListOf<MutableList<TextPosition>>()
        for (g in sorted) {
            val gCenterY = g.yDirAdj - g.fontSizeInPt * 0.35f
            val bucket = rowBuckets.lastOrNull()
            if (bucket != null) {
                val bRef = bucket.first()
                val bCenterY = bRef.yDirAdj - bRef.fontSizeInPt * 0.35f
                val tol = maxOf(5.5f, maxOf(bRef.fontSizeInPt, g.fontSizeInPt) * 0.55f)
                if (abs(bCenterY - gCenterY) <= tol) {
                    bucket.add(g)
                    continue
                }
            }
            rowBuckets.add(mutableListOf(g))
        }

        // 2) Her satırdaki glifleri mantıklı kelimelere / bloklara (span) ayır
        val midSplitX = pageWidth * 0.50f
        val rowsAsSpans = rowBuckets.map { bucket ->
            val ordered = bucket.sortedBy { it.xDirAdj }
            val spans = mutableListOf<GlyphSpan>()
            var acc = mutableListOf<TextPosition>()

            fun flushAcc() {
                if (acc.isEmpty()) return
                val text = buildJoinedText(acc, preserveWideGap = false).trim()
                if (text.isNotEmpty()) {
                    val avgSize = acc.sumOf { it.fontSizeInPt.coerceAtLeast(1f).toDouble() }.toFloat() / acc.size
                    val boldCount = acc.count { isBoldFont(it.font?.name) }
                    val centerY = acc.sumOf { (it.yDirAdj - it.fontSizeInPt * 0.35f).toDouble() }.toFloat() / acc.size
                    spans.add(
                        GlyphSpan(
                            text = text,
                            minX = acc.first().xDirAdj,
                            maxX = acc.last().endX,
                            centerY = centerY,
                            avgFontSize = avgSize,
                            isBold = boldCount >= acc.size * 0.55f
                        )
                    )
                }
                acc = mutableListOf()
            }

            for (tp in ordered) {
                val prev = acc.lastOrNull()
                if (prev != null) {
                    val gap = tp.xDirAdj - prev.endX
                    val spaceW = tp.widthOfSpace.takeIf { it > 0.5f } ?: (tp.fontSizeInPt * 0.28f)
                    if (gap > maxOf(spaceW * 3.2f, 14f)) {
                        flushAcc()
                    }
                }
                acc.add(tp)
            }
            flushAcc()
            ordered to spans
        }

        // 3) Yarı-sayfa 2 sütunlu bantları (örn. "BLOCK A — ALTERNATE | BLOCK B — ALTERNATE") tespit edip
        //    sıfır glif kaybıyla sol sütun -> sağ sütun şeklinde sırala
        val rawLines = mutableListOf<RawLine>()
        var i = 0
        while (i < rowsAsSpans.size) {
            val (glyphRow, spans) = rowsAsSpans[i]
            val lineTextPreview = spans.joinToString("   ") { it.text }
            val isDualBlockHeader = isDualColumnHeaderRow(spans, lineTextPreview, midSplitX)

            if (isDualBlockHeader) {
                val leftLines = mutableListOf<RawLine>()
                val rightLines = mutableListOf<RawLine>()
                var j = i
                while (j < rowsAsSpans.size) {
                    val (_, jSpans) = rowsAsSpans[j]
                    if (jSpans.isEmpty()) { j++; continue }
                    val joinedRow = jSpans.joinToString(" ") { it.text }.trim()
                    // 2 sütunlu blok sonu: tam genişlik tek uzun başlık/kutu ("PROGRESSION", "LADDER RULE" vb.)
                    val rowMinX = jSpans.minOf { it.minX }
                    val rowMaxX = jSpans.maxOf { it.maxX }
                    val isFullWidthSingleText = jSpans.size == 1 && (rowMaxX - rowMinX) > pageWidth * 0.55f
                    val isSectionBreak = j > i && (
                        isFullWidthSingleText ||
                            joinedRow.startsWith("PROGRESSION", ignoreCase = true) ||
                            joinedRow.startsWith("LADDER RULE", ignoreCase = true) ||
                            joinedRow.startsWith("RUN CURRENT", ignoreCase = true) ||
                            joinedRow.startsWith("KEY CUES", ignoreCase = true) ||
                            joinedRow.startsWith("LOAD RULE", ignoreCase = true) ||
                            joinedRow.contains("PAGE ", ignoreCase = true)
                        )
                    if (isSectionBreak) break

                    // Spans'i X orta noktasına göre sol / sağ sütuna ata — hiçbir glif/harf atılmaz!
                    val leftSpans = jSpans.filter { it.midX < midSplitX }
                    val rightSpans = jSpans.filter { it.midX >= midSplitX }
                    if (leftSpans.isNotEmpty()) leftLines.add(combineSpans(leftSpans))
                    if (rightSpans.isNotEmpty()) rightLines.add(combineSpans(rightSpans))
                    j++
                }
                rawLines.addAll(leftLines)
                rawLines.addAll(rightLines)
                i = j
            } else {
                // Normal satır — gliflerden doğrudan temiz metin üret (hiçbir karakter atılmaz!)
                val mergedText = buildJoinedText(glyphRow.sortedBy { it.xDirAdj }, preserveWideGap = true).trim()
                if (mergedText.isNotEmpty()) {
                    val avgSize = glyphRow.sumOf { it.fontSizeInPt.coerceAtLeast(1f).toDouble() }.toFloat() / glyphRow.size
                    val boldCount = glyphRow.count { isBoldFont(it.font?.name) }
                    val centerY = glyphRow.sumOf { (it.yDirAdj - it.fontSizeInPt * 0.35f).toDouble() }.toFloat() / glyphRow.size
                    rawLines.add(
                        RawLine(
                            centerY = centerY,
                            avgFontSize = avgSize,
                            isBold = boldCount >= glyphRow.size * 0.55f,
                            text = mergedText
                        )
                    )
                }
                i++
            }
        }

        if (rawLines.isEmpty()) return emptyList()

        val sortedSizes = rawLines.map { it.avgFontSize }.sorted()
        val medianSize = sortedSizes[sortedSizes.size / 2].coerceAtLeast(8f)

        return rawLines.mapNotNull { line ->
            val cleaned = line.text.trim()
            if (cleaned.isEmpty()) return@mapNotNull null
            val isHeading = line.avgFontSize >= medianSize * 1.22f ||
                (line.isBold && cleaned.length in 3..64 && !cleaned.endsWith("."))
            ExtractedLine(
                text = cleaned,
                pageNumber = pageNumber,
                fontSize = line.avgFontSize,
                isBold = line.isBold,
                isVisualHeading = isHeading
            )
        }
    }

    private fun isDualColumnHeaderRow(spans: List<GlyphSpan>, lineText: String, midX: Float): Boolean {
        if (spans.size < 2) return false
        val hasLeft = spans.any { it.midX < midX }
        val hasRight = spans.any { it.midX >= midX }
        if (!hasLeft || !hasRight) return false
        val upper = lineText.uppercase()
        return upper.contains("BLOCK A") && upper.contains("BLOCK B")
    }

    private fun combineSpans(spans: List<GlyphSpan>): RawLine {
        val text = spans.joinToString("  ") { it.text }.replace(Regex(" {3,}"), "  ").trim()
        val avgSize = spans.sumOf { it.avgFontSize.toDouble() }.toFloat() / spans.size
        val centerY = spans.sumOf { it.centerY.toDouble() }.toFloat() / spans.size
        val isBold = spans.count { it.isBold } >= spans.size * 0.5f
        return RawLine(centerY = centerY, avgFontSize = avgSize, isBold = isBold, text = text)
    }

    private fun buildJoinedText(ordered: List<TextPosition>, preserveWideGap: Boolean): String {
        val sb = StringBuilder()
        var prevEndX = -1f
        for (tp in ordered) {
            val ch = tp.unicode ?: continue
            if (prevEndX >= 0f) {
                val gap = tp.xDirAdj - prevEndX
                val spaceWidth = tp.widthOfSpace.takeIf { it > 0.5f } ?: (tp.fontSizeInPt * 0.28f)
                when {
                    preserveWideGap && gap > maxOf(spaceWidth * 4.0f, 18f) -> if (!sb.endsWith("  ")) sb.append("   ")
                    gap > spaceWidth * 0.45f && !sb.endsWith(" ") -> sb.append(' ')
                }
            }
            sb.append(ch)
            prevEndX = tp.endX
        }
        return sb.toString()
    }

    private fun isBoldFont(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        val l = name.lowercase()
        return l.contains("bold") || l.contains("black") || l.contains("heavy") || l.contains("semibold")
    }
}
