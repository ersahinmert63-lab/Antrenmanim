package com.antrenmanim.parser

import com.antrenmanim.parser.model.ExtractedLine
import com.antrenmanim.parser.model.ExtractedPage
import com.antrenmanim.parser.model.ParsedProgram
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs

/**
 * opendatalab/MinerU çıktısını (.md veya .json) mevcut calisthenics parser'ına
 * (`WorkoutPdfParser`) uyumlu sayfa bazlı `ExtractedPage` akışına dönüştürür.
 *
 * Desteklenen şemalar:
 * - MinerU 4.x `docvortex.middle` (`pages[].blocks[]`, bbox + header + equation + HTML table)
 * - Klasik MinerU `middle_json` (`pdf_info[].para_blocks[]`)
 * - Klasik MinerU `content_list.json` (kök JSON dizisi)
 * - Yerel FastAPI `/parse` yanıt zarfı (`{"middleJson": ..., "markdown": ...}`)
 * - MinerU Markdown (`.md`: H1/H2/H3 başlıkları, pipe tabloları, gömülü HTML `<table>`, `$$ \text{...} $$`)
 */
class MinerUOutputParser(
    private val workoutParser: WorkoutPdfParser = WorkoutPdfParser()
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseAuto(
        rawText: String,
        fileName: String = "",
        sourceHash: String = ""
    ): ParsedProgram {
        val trimmed = rawText.trim()
        return if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            parseJson(trimmed, fileName, sourceHash)
        } else {
            parseMarkdown(trimmed, fileName, sourceHash)
        }
    }

    fun parseJson(
        jsonText: String,
        fileName: String = "",
        sourceHash: String = ""
    ): ParsedProgram {
        val pages = extractPagesFromJson(jsonText)
        return workoutParser.parsePages(
            pages = pages,
            fileName = fileName,
            sourceHash = sourceHash,
            usedOcr = false
        )
    }

    fun parseMarkdown(
        markdown: String,
        fileName: String = "",
        sourceHash: String = ""
    ): ParsedProgram {
        val pages = extractPagesFromMarkdown(markdown)
        return workoutParser.parsePages(
            pages = pages,
            fileName = fileName,
            sourceHash = sourceHash,
            usedOcr = false
        )
    }

    fun extractPagesFromJson(jsonText: String): List<ExtractedPage> {
        val root = json.parseToJsonElement(jsonText)
        return when (root) {
            is JsonArray -> extractFromContentList(root)
            is JsonObject -> {
                when {
                    // Yerel FastAPI yanıt zarfı
                    root["middleJson"] is JsonObject || root["middleJson"] is JsonArray ->
                        extractPagesFromJson(root["middleJson"].toString())
                    root["markdown"] is JsonPrimitive && root["pages"] == null && root["pdf_info"] == null ->
                        extractPagesFromMarkdown(root["markdown"]?.jsonPrimitive?.contentOrNull.orEmpty())
                    // MinerU 4.x docvortex.middle v2.x
                    root["pages"] is JsonArray ->
                        extractFromDocVortexMiddle(root["pages"]!!.jsonArray)
                    // Klasik MinerU middle_json (pdf_info)
                    root["pdf_info"] is JsonArray ->
                        extractFromLegacyPdfInfo(root["pdf_info"]!!.jsonArray)
                    else -> emptyList()
                }
            }
            else -> emptyList()
        }
    }

    fun extractPagesFromMarkdown(markdown: String): List<ExtractedPage> {
        val pages = mutableListOf<ExtractedPage>()
        val currentLines = mutableListOf<ExtractedLine>()
        var currentPageNo = 1

        fun flushPage(nextPageNo: Int) {
            if (currentLines.isNotEmpty()) {
                pages.add(ExtractedPage(pageNumber = currentPageNo, lines = currentLines.toList()))
                currentLines.clear()
            }
            currentPageNo = nextPageNo
        }

        // Gömülü HTML tablolarını önce satır bazlı pipe tablolarına çevir
        val normalized = markdown
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(Regex("<table[^>]*>.*?</table>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))) { match ->
                "\n" + parseHtmlTableToPipeRows(match.value).joinToString("\n") + "\n"
            }

        val rawLines = normalized.split('\n')
        var inDisplayMath = false
        val mathBuffer = StringBuilder()

        for (rawLine in rawLines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            // <!-- page 2 --> gibi sayfa işaretçisi
            Regex("<!--\\s*page\\s*[:=]?\\s*(\\d+)\\s*-->", RegexOption.IGNORE_CASE)
                .find(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { markerPage ->
                    flushPage(markerPage)
                    return@let
                }
            if (trimmed.startsWith("<!--")) continue

            // Çok satırlı LaTeX $$ \text{...} $$ bloklarını temiz metne indir
            if (trimmed == "$$") {
                if (inDisplayMath) {
                    val cleanedMath = cleanLatexText(mathBuffer.toString())
                    if (cleanedMath.isNotBlank()) {
                        currentLines.add(ExtractedLine(text = cleanedMath, pageNumber = currentPageNo, isBold = true))
                    }
                    mathBuffer.clear()
                    inDisplayMath = false
                } else {
                    inDisplayMath = true
                }
                continue
            }
            if (inDisplayMath) {
                mathBuffer.append(trimmed).append(' ')
                continue
            }
            if (trimmed.startsWith("$$") && trimmed.endsWith("$$") && trimmed.length > 4) {
                val cleanedMath = cleanLatexText(trimmed.removeSurrounding("$$"))
                if (cleanedMath.isNotBlank()) {
                    currentLines.add(ExtractedLine(text = cleanedMath, pageNumber = currentPageNo, isBold = true))
                }
                continue
            }

            // H1/H2/H3 Markdown başlıkları
            val headingMatch = Regex("^(#{1,4})\\s+(.+)$").matchEntire(trimmed)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length
                val headingText = stripInlineMarkdown(decodeHtmlEntities(headingMatch.groupValues[2])).trim()
                if (headingText.isNotEmpty()) {
                    currentLines.add(
                        ExtractedLine(
                            text = headingText,
                            pageNumber = currentPageNo,
                            fontSize = when (level) {
                                1 -> 22f
                                2 -> 18f
                                else -> 15f
                            },
                            isBold = true,
                            isVisualHeading = level <= 2
                        )
                    )
                }
                continue
            }

            // Pipe tablo satırı (4 sütunlu çift blok tablolarını böl!)
            if (trimmed.startsWith("|") && trimmed.endsWith("|")) {
                val cells = trimmed.trim('|').split('|').map { stripInlineMarkdown(decodeHtmlEntities(it)).trim() }
                if (cells.all { it.isBlank() || Regex("^:?-{2,}:?$").matches(it) }) continue
                for (rowText in splitPairedTableRow(cells)) {
                    currentLines.add(ExtractedLine(text = rowText, pageNumber = currentPageNo))
                }
                continue
            }

            // Düz satır
            val cleaned = stripInlineMarkdown(decodeHtmlEntities(trimmed)).trim()
            if (cleaned.isNotEmpty()) {
                val isBold = trimmed.startsWith("**") && trimmed.endsWith("**")
                currentLines.add(
                    ExtractedLine(
                        text = cleaned,
                        pageNumber = currentPageNo,
                        fontSize = if (isBold) 14f else 12f,
                        isBold = isBold
                    )
                )
            }
        }

        if (currentLines.isNotEmpty()) {
            pages.add(ExtractedPage(pageNumber = currentPageNo, lines = currentLines.toList()))
        }
        return pages
    }

    /** MinerU 4.x `docvortex.middle` (`pages[].blocks[]`) okuyucu. */
    private fun extractFromDocVortexMiddle(pagesArray: JsonArray): List<ExtractedPage> {
        val result = mutableListOf<ExtractedPage>()
        for ((fallbackIdx, pageElem) in pagesArray.withIndex()) {
            val pageObj = pageElem as? JsonObject ?: continue
            val pageNo = (pageObj["page_idx"]?.jsonPrimitive?.intOrNull ?: fallbackIdx) + 1
            val blocks = pageObj["blocks"] as? JsonArray ?: continue

            data class RawBlockItem(
                val type: String,
                val yCenter: Float,
                val x0: Float,
                val text: String,
                val level: Int,
                val isBold: Boolean
            )

            val items = mutableListOf<RawBlockItem>()
            for (bElem in blocks) {
                val blk = bElem as? JsonObject ?: continue
                val type = blk["type"]?.jsonPrimitive?.contentOrNull?.lowercase().orEmpty()
                if (type == "footer" || type == "page_number" || type == "image" || type == "image_body") continue

                val bbox = (blk["bbox"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.floatOrNull }
                val x0 = bbox?.getOrNull(0) ?: 0f
                val y0 = bbox?.getOrNull(1) ?: (items.size * 0.04f)
                val y1 = bbox?.getOrNull(3) ?: (y0 + 0.02f)
                val yCenter = (y0 + y1) / 2f
                val level = blk["level"]?.jsonPrimitive?.intOrNull ?: if (type == "doc_title") 1 else 2

                when (type) {
                    "table" -> {
                        val contentArr = blk["content"] as? JsonArray
                        val htmls = mutableListOf<String>()
                        contentArr?.forEach { item ->
                            val cObj = item as? JsonObject ?: return@forEach
                            val html = (cObj["content"] as? JsonPrimitive)?.contentOrNull
                            if (!html.isNullOrBlank()) htmls.add(html)
                        }
                        if (htmls.isEmpty()) {
                            (blk["html"] as? JsonPrimitive)?.contentOrNull?.let { htmls.add(it) }
                            (blk["table_body"] as? JsonPrimitive)?.contentOrNull?.let { htmls.add(it) }
                        }
                        for (html in htmls) {
                            for (row in parseHtmlTableToPipeRows(html)) {
                                items.add(RawBlockItem("table_row", yCenter, x0, row, 0, false))
                            }
                        }
                    }
                    "equation" -> {
                        val eqRaw = when (val c = blk["content"]) {
                            is JsonPrimitive -> c.contentOrNull.orEmpty()
                            is JsonArray -> c.mapNotNull { (it as? JsonObject)?.get("content")?.jsonPrimitive?.contentOrNull }.joinToString(" ")
                            else -> ""
                        }
                        val cleaned = cleanLatexText(eqRaw)
                        if (cleaned.isNotBlank()) {
                            items.add(RawBlockItem("text", yCenter, x0, cleaned, 0, true))
                        }
                    }
                    else -> {
                        val (text, bold) = extractTextFromDocVortexContent(blk["content"])
                        if (text.isNotBlank()) {
                            items.add(RawBlockItem(type, yCenter, x0, text, level, bold))
                        }
                    }
                }
            }

            // Aynı dikey satırdaki (ör. sol "Full Front Lever Hold" + sağ "6 × 6–8 sec · 3 min") metin bloklarını birleştir!
            val extractedLines = mutableListOf<ExtractedLine>()
            val used = BooleanArray(items.size)
            for (i in items.indices) {
                if (used[i]) continue
                val item = items[i]
                if (item.type == "table_row") {
                    used[i] = true
                    extractedLines.add(ExtractedLine(text = item.text, pageNumber = pageNo))
                    continue
                }
                if (item.type == "text" && !item.text.startsWith("DAY ", ignoreCase = true)) {
                    val sameRow = mutableListOf(item)
                    used[i] = true
                    for (j in i + 1 until items.size) {
                        if (used[j]) continue
                        val other = items[j]
                        if (other.type == "text" && abs(other.yCenter - item.yCenter) <= 0.012f && abs(other.x0 - item.x0) > 0.25f) {
                            sameRow.add(other)
                            used[j] = true
                        }
                    }
                    sameRow.sortBy { it.x0 }
                    val mergedText = sameRow.joinToString(" ") { it.text }.trim()
                    val splitTwoCol = Regex("^(.*?\\d+\\s*(?:sec|sn|min|dk))\\s+([A-ZÇĞİÖŞÜ].*?\\d+\\s*[xX×].*)$", RegexOption.IGNORE_CASE)
                        .matchEntire(mergedText)
                    if (splitTwoCol != null) {
                        extractedLines.add(ExtractedLine(text = splitTwoCol.groupValues[1].trim(), pageNumber = pageNo, isBold = true))
                        extractedLines.add(ExtractedLine(text = splitTwoCol.groupValues[2].trim(), pageNumber = pageNo, isBold = true))
                    } else {
                        extractedLines.add(
                            ExtractedLine(
                                text = mergedText,
                                pageNumber = pageNo,
                                fontSize = if (item.isBold) 14f else 12f,
                                isBold = sameRow.any { it.isBold },
                                isVisualHeading = item.isBold && mergedText.length in 3..54 && !ExerciseLineParser.hasCoreMetric(mergedText)
                            )
                        )
                    }
                } else {
                    used[i] = true
                    val isHeading = item.type == "doc_title" || item.type == "paragraph_title" || item.type == "title"
                    extractedLines.add(
                        ExtractedLine(
                            text = item.text,
                            pageNumber = pageNo,
                            fontSize = when {
                                item.type == "doc_title" || item.level == 1 -> 22f
                                isHeading -> 18f
                                else -> 12f
                            },
                            isBold = isHeading || item.isBold,
                            isVisualHeading = isHeading
                        )
                    )
                }
            }
            if (extractedLines.isNotEmpty()) {
                result.add(ExtractedPage(pageNumber = pageNo, lines = extractedLines))
            }
        }
        return result
    }

    private fun extractTextFromDocVortexContent(contentElem: JsonElement?): Pair<String, Boolean> {
        return when (contentElem) {
            is JsonPrimitive -> decodeHtmlEntities(contentElem.contentOrNull.orEmpty()).trim() to false
            is JsonArray -> {
                val sb = StringBuilder()
                var anyBold = false
                for (span in contentElem) {
                    val obj = span as? JsonObject ?: continue
                    val txt = (obj["content"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    if (txt.isNotEmpty()) sb.append(txt)
                    val styles = obj["styles"] as? JsonArray
                    if (styles?.any { (it as? JsonPrimitive)?.contentOrNull == "bold" } == true) {
                        anyBold = true
                    }
                }
                decodeHtmlEntities(sb.toString()).replace(Regex("\\s+"), " ").trim() to anyBold
            }
            else -> "" to false
        }
    }

    /** Klasik MinerU `middle_json` (`pdf_info[].para_blocks[]`) okuyucu. */
    private fun extractFromLegacyPdfInfo(pdfInfo: JsonArray): List<ExtractedPage> {
        val result = mutableListOf<ExtractedPage>()
        for ((idx, pageElem) in pdfInfo.withIndex()) {
            val pageObj = pageElem as? JsonObject ?: continue
            val pageNo = (pageObj["page_idx"]?.jsonPrimitive?.intOrNull ?: idx) + 1
            val blocks = (pageObj["para_blocks"] as? JsonArray) ?: (pageObj["preproc_blocks"] as? JsonArray) ?: continue
            val lines = mutableListOf<ExtractedLine>()

            for (bElem in blocks) {
                val blk = bElem as? JsonObject ?: continue
                val type = blk["type"]?.jsonPrimitive?.contentOrNull?.lowercase().orEmpty()
                if (type == "footer" || type == "page_number" || type == "image") continue

                if (type == "table") {
                    val html = blk["html"]?.jsonPrimitive?.contentOrNull
                        ?: blk["table_body"]?.jsonPrimitive?.contentOrNull
                        ?: extractNestedTableHtml(blk)
                    if (!html.isNullOrBlank()) {
                        for (row in parseHtmlTableToPipeRows(html)) {
                            lines.add(ExtractedLine(text = row, pageNumber = pageNo))
                        }
                    }
                    continue
                }

                val isTitle = type == "title"
                val lineArr = blk["lines"] as? JsonArray
                if (lineArr != null) {
                    val text = lineArr.mapNotNull { lElem ->
                        val spans = (lElem as? JsonObject)?.get("spans") as? JsonArray ?: return@mapNotNull null
                        spans.mapNotNull { (it as? JsonObject)?.get("content")?.jsonPrimitive?.contentOrNull }.joinToString("")
                    }.joinToString(" ").replace(Regex("\\s+"), " ").trim()
                    if (text.isNotEmpty()) {
                        lines.add(
                            ExtractedLine(
                                text = decodeHtmlEntities(text),
                                pageNumber = pageNo,
                                fontSize = if (isTitle) 20f else 12f,
                                isBold = isTitle,
                                isVisualHeading = isTitle
                            )
                        )
                    }
                } else {
                    val text = blk["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        lines.add(
                            ExtractedLine(
                                text = decodeHtmlEntities(text),
                                pageNumber = pageNo,
                                fontSize = if (isTitle) 20f else 12f,
                                isBold = isTitle,
                                isVisualHeading = isTitle
                            )
                        )
                    }
                }
            }
            if (lines.isNotEmpty()) result.add(ExtractedPage(pageNumber = pageNo, lines = lines))
        }
        return result
    }

    /** Klasik MinerU `content_list.json` (kök dizi) okuyucu. */
    private fun extractFromContentList(array: JsonArray): List<ExtractedPage> {
        val byPage = linkedMapOf<Int, MutableList<ExtractedLine>>()
        for (elem in array) {
            val obj = elem as? JsonObject ?: continue
            val pageNo = (obj["page_idx"]?.jsonPrimitive?.intOrNull ?: 0) + 1
            val type = obj["type"]?.jsonPrimitive?.contentOrNull?.lowercase().orEmpty()
            val bucket = byPage.getOrPut(pageNo) { mutableListOf() }

            when (type) {
                "table" -> {
                    val html = obj["table_body"]?.jsonPrimitive?.contentOrNull
                        ?: obj["html"]?.jsonPrimitive?.contentOrNull
                    if (!html.isNullOrBlank()) {
                        for (row in parseHtmlTableToPipeRows(html)) {
                            bucket.add(ExtractedLine(text = row, pageNumber = pageNo))
                        }
                    }
                }
                "text", "title" -> {
                    val txt = decodeHtmlEntities(obj["text"]?.jsonPrimitive?.contentOrNull.orEmpty()).trim()
                    val level = obj["text_level"]?.jsonPrimitive?.intOrNull ?: if (type == "title") 1 else 0
                    if (txt.isNotEmpty()) {
                        bucket.add(
                            ExtractedLine(
                                text = txt,
                                pageNumber = pageNo,
                                fontSize = when (level) {
                                    1 -> 22f
                                    2 -> 18f
                                    else -> 12f
                                },
                                isBold = level > 0,
                                isVisualHeading = level in 1..2
                            )
                        )
                    }
                }
            }
        }
        return byPage.entries.sortedBy { it.key }.map { ExtractedPage(pageNumber = it.key, lines = it.value) }
    }

    private fun extractNestedTableHtml(tableBlock: JsonObject): String? {
        val subBlocks = tableBlock["blocks"] as? JsonArray ?: return null
        for (sb in subBlocks) {
            val sbObj = sb as? JsonObject ?: continue
            val lines = sbObj["lines"] as? JsonArray ?: continue
            for (l in lines) {
                val spans = (l as? JsonObject)?.get("spans") as? JsonArray ?: continue
                for (sp in spans) {
                    val html = (sp as? JsonObject)?.get("html")?.jsonPrimitive?.contentOrNull
                    if (!html.isNullOrBlank()) return html
                }
            }
        }
        return null
    }

    internal fun parseHtmlTableToPipeRows(html: String): List<String> {
        val rows = mutableListOf<String>()
        val trRegex = Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val cellRegex = Regex("<(?:td|th)[^>]*>(.*?)</(?:td|th)>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        for (trMatch in trRegex.findAll(html)) {
            val cells = cellRegex.findAll(trMatch.groupValues[1]).map { cm ->
                stripHtmlTags(decodeHtmlEntities(cm.groupValues[1])).replace(Regex("\\s+"), " ").trim()
            }.toList()
            if (cells.all { it.isBlank() }) continue
            rows.addAll(splitPairedTableRow(cells))
        }
        return rows
    }

    /**
     * 4 sütunlu yan yana Block A | Block B tablolarını (ör. `Pull-ups | 5x5-7 · 90s | FL Rows | 4x5-6 · 2m`)
     * iki ayrı egzersiz satırına böler; normal tabloları pipe satırı olarak korur.
     */
    private fun splitPairedTableRow(cells: List<String>): List<String> {
        if (cells.size == 4 && (cells[1].contains("×") || cells[3].contains("×") ||
                Regex("\\d+\\s*[xX]\\s*\\d+").containsMatchIn(cells[1]) ||
                Regex("\\d+\\s*[xX]\\s*\\d+").containsMatchIn(cells[3]))
        ) {
            val out = mutableListOf<String>()
            val left = "${cells[0]} ${cells[1]}".trim()
            val right = "${cells[2]} ${cells[3]}".trim()
            if (left.isNotBlank() && !NonWorkoutFilter.looksLikeExerciseCue(cells[0])) out.add(left)
            if (right.isNotBlank() && !NonWorkoutFilter.looksLikeExerciseCue(cells[2])) out.add(right)
            if (out.isNotEmpty()) return out
        }
        val nonEmpty = cells.filter { it.isNotBlank() }
        if (nonEmpty.size == 1) return listOf(nonEmpty.first())
        // 3 sütunlu faz tablosu: "WK 1–2 | Jump-to-FL Negative | 4×3–4 · 3 min" -> doğal egzersiz satırı
        if (cells.size == 3 && cells[0].startsWith("WK", ignoreCase = true)) {
            return listOf("${cells[0]} ${cells[1]} ${cells[2]}".trim())
        }
        return listOf(cells.joinToString(" | "))
    }

    private fun cleanLatexText(raw: String): String {
        return decodeHtmlEntities(raw)
            .replace("^{\\circ}", "°")
            .replace("^\\circ", "°")
            .replace("\\boxed", "")
            .replace(Regex("\\\\text\\s*\\{([^}]*)\\}"), "$1")
            .replace("{", "")
            .replace("}", "")
            .replace("\\ ", " ")
            .replace(Regex("\\s*-\\s*"), "-")
            .replace(" -", " — ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun stripInlineMarkdown(s: String): String =
        s.replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
            .replace(Regex("__([^_]+)__"), "$1")
            .replace(Regex("`([^`]+)`"), "$1")

    private fun stripHtmlTags(s: String): String =
        s.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<[^>]+>"), " ")

    private fun decodeHtmlEntities(s: String): String =
        s.replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&times;", "×")
            .replace("&#215;", "×")
            .replace("&ndash;", "–")
            .replace("&mdash;", "—")
            .replace("&deg;", "°")
            .replace("&#176;", "°")
}
