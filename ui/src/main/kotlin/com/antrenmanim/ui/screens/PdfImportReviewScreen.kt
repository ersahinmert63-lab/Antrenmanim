package com.antrenmanim.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.antrenmanim.parser.ai.AnalysisDiscrepancy
import com.antrenmanim.parser.ai.AnalysisSourceLabel
import com.antrenmanim.parser.ai.DiscrepancyResolution
import com.antrenmanim.parser.model.BlockType
import com.antrenmanim.parser.model.ConfidenceLevel
import com.antrenmanim.parser.model.Equipment
import com.antrenmanim.parser.model.ExerciseCategory
import com.antrenmanim.parser.model.ParsedDay
import com.antrenmanim.parser.model.ParsedExercise
import com.antrenmanim.parser.model.ParsedProgram
import com.antrenmanim.parser.model.ProgressionLevel
import com.antrenmanim.parser.model.UnparsedLine
import com.antrenmanim.parser.model.WorkoutSection
import com.antrenmanim.ui.animation.PressScaleButton
import com.antrenmanim.ui.animation.PressScaleOutlinedButton
import com.antrenmanim.ui.components.BlockTypeBadge
import com.antrenmanim.ui.components.CalisthenicsMetaBadges
import com.antrenmanim.ui.components.NeonBadge
import com.antrenmanim.ui.components.SectionHeaderRow
import com.antrenmanim.ui.components.formatRestTurkish
import com.antrenmanim.ui.components.formatTargetMetric
import com.antrenmanim.ui.theme.GymColors
import com.antrenmanim.ui.theme.GymRadii

@Composable
fun PdfImportReviewScreen(
    draft: ParsedProgram,
    duplicateProgramName: String?,
    isManualMode: Boolean,
    isEditExistingMode: Boolean = false,
    initialDayIndex: Int = 0,
    reduceMotion: Boolean,
    analysisSource: AnalysisSourceLabel = AnalysisSourceLabel.RULE_BASED,
    statusNotice: String? = null,
    discrepancies: List<AnalysisDiscrepancy> = emptyList(),
    onResolveDiscrepancy: (AnalysisDiscrepancy, DiscrepancyResolution) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onUpdateDraft: (ParsedProgram) -> Unit,
    onSaveProgram: (ParsedProgram) -> Unit
) {
    var selectedDayIdx by rememberSaveable(initialDayIndex) { mutableIntStateOf(initialDayIndex) }
    var editingExercisePair by remember { mutableStateOf<Pair<Int, ParsedExercise>?>(null) }
    var showAddExercise by remember { mutableStateOf(false) }
    var showDuplicateDialog by remember { mutableStateOf(duplicateProgramName != null) }

    val safeDayIdx = selectedDayIdx.coerceIn(0, (draft.days.size - 1).coerceAtLeast(0))
    val currentDay = draft.days.getOrNull(safeDayIdx)
    val lowConfidenceCount = draft.days.sumOf { d -> d.exercises.count { it.confidenceLevel == ConfidenceLevel.LOW } }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "review_top", contentType = "header") {
                Row(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Geri",
                            tint = GymColors.TextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isEditExistingMode -> "Programı Düzenle"
                                isManualMode -> "Elle Rutin Oluştur"
                                else -> "PDF Önizleme & Düzenleme"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = GymColors.TextPrimary
                        )
                        if (!isManualMode && !isEditExistingMode) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (draft.usedOcr) "OCR (offline)" else "Metin katmanı",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GymColors.ElectricCyan
                                )
                                NeonBadge(
                                    text = analysisSource.labelTr,
                                    color = if (analysisSource == AnalysisSourceLabel.RULE_BASED) GymColors.TextSecondary else GymColors.NeonLime
                                )
                            }
                        }
                    }
                }
            }

            // Program adı alanı
            item(key = "prog_name", contentType = "input") {
                OutlinedTextField(
                    value = draft.suggestedName,
                    onValueChange = { onUpdateDraft(draft.copy(suggestedName = it)) },
                    label = { Text("Program Adı") },
                    singleLine = true,
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(GymRadii.Button)
                )
            }

            // AI durum bildirimi (erişilemedi / doğrulandı / uyuşmazlık)
            if (!isManualMode && !isEditExistingMode && !statusNotice.isNullOrBlank()) {
                item(key = "ai_status_notice", contentType = "banner") {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(GymRadii.Badge),
                        color = GymColors.ElectricCyanContainer,
                        border = BorderStroke(1.dp, GymColors.ElectricCyan.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = statusNotice,
                            style = MaterialTheme.typography.bodyMedium,
                            color = GymColors.ElectricCyan,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Parser vs AI Uyuşmazlıkları
            if (discrepancies.isNotEmpty()) {
                item(key = "disc_header", contentType = "section") {
                    SectionHeaderRow(
                        title = "Parser vs AI Karşılaştırma",
                        trailing = "${discrepancies.size} fark",
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                }

                itemsIndexed(
                    items = discrepancies,
                    key = { _, d -> d.id },
                    contentType = { _, _ -> "discrepancy_card" }
                ) { _, disc ->
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(GymRadii.Card),
                        color = GymColors.AmberContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.2.dp, GymColors.AmberWarning)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${disc.dayTitle} • ${disc.summary}",
                                style = MaterialTheme.typography.titleMedium,
                                color = GymColors.AmberWarning
                            )
                            if (disc.aiExercise.sourcePage != null || !disc.aiExercise.sourceQuote.isNullOrBlank()) {
                                Text(
                                    text = "Kaynak s.${disc.aiExercise.sourcePage ?: 1}: \"${disc.aiExercise.sourceQuote.orEmpty()}\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GymColors.TextSecondary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PressScaleOutlinedButton(
                                    onClick = { onResolveDiscrepancy(disc, DiscrepancyResolution.USE_PARSER) },
                                    reduceMotion = reduceMotion,
                                    borderColor = GymColors.TextSecondary,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    Text("Parser'ı Kullan", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                                PressScaleButton(
                                    onClick = { onResolveDiscrepancy(disc, DiscrepancyResolution.USE_AI) },
                                    reduceMotion = reduceMotion,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    Text("AI'yı Kullan", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Düşük güven uyarı bandı
            if (lowConfidenceCount > 0) {
                item(key = "low_conf_banner", contentType = "banner") {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(GymRadii.Badge),
                        color = GymColors.AmberContainer,
                        border = BorderStroke(1.dp, GymColors.AmberWarning.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = GymColors.AmberWarning)
                            Text(
                                text = "$lowConfidenceCount satır düşük güvenli (sarıyla işaretli). Kaydetmeden önce kontrol edin.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = GymColors.AmberWarning
                            )
                        }
                    }
                }
            }

            // Gün sekmeleri + Yeni gün ekleme
            item(key = "review_day_tabs", contentType = "tabs") {
                Row(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    draft.days.forEachIndexed { idx, day ->
                        FilterChip(
                            selected = idx == safeDayIdx,
                            onClick = { selectedDayIdx = idx },
                            label = { Text("${day.title} (${day.exercises.size})") },
                            shape = RoundedCornerShape(GymRadii.Chip),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GymColors.NeonLime,
                                selectedLabelColor = GymColors.OnNeon,
                                containerColor = GymColors.SurfaceElevated,
                                labelColor = GymColors.TextSecondary
                            )
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = {
                            val newDay = ParsedDay(title = "Gün ${draft.days.size + 1}", dayIndex = draft.days.size)
                            val updated = draft.copy(days = draft.days + newDay)
                            onUpdateDraft(updated)
                            selectedDayIdx = updated.days.lastIndex
                        },
                        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Gün Ekle") },
                        shape = RoundedCornerShape(GymRadii.Chip)
                    )
                }
            }

            // Gün adı düzenleme + günü sil
            if (currentDay != null) {
                item(key = "day_title_edit_$safeDayIdx", contentType = "input") {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = currentDay.title,
                            onValueChange = { newTitle ->
                                val newDays = draft.days.toMutableList()
                                newDays[safeDayIdx] = currentDay.copy(title = newTitle)
                                onUpdateDraft(draft.copy(days = newDays))
                            },
                            label = { Text("Gün Başlığı") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(GymRadii.Button)
                        )
                        if (draft.days.size > 1) {
                            IconButton(
                                onClick = {
                                    val newDays = draft.days.toMutableList().apply { removeAt(safeDayIdx) }
                                        .mapIndexed { idx, d -> d.copy(dayIndex = idx) }
                                    onUpdateDraft(draft.copy(days = newDays))
                                    selectedDayIdx = safeDayIdx.coerceAtMost(newDays.lastIndex)
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Günü Sil",
                                    tint = GymColors.NeonRed
                                )
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = currentDay.exercises,
                    key = { idx, ex -> "rev_${safeDayIdx}_${idx}_${ex.rawLine.hashCode()}" },
                    contentType = { _, _ -> "review_ex_card" }
                ) { exIndex, ex ->
                    ReviewExerciseCard(
                        exercise = ex,
                        dayTitles = draft.days.map { it.title },
                        currentDayIndex = safeDayIdx,
                        canMoveUp = exIndex > 0,
                        canMoveDown = exIndex < currentDay.exercises.lastIndex,
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
                        onMoveUp = {
                            if (exIndex > 0) {
                                val newDays = draft.days.toMutableList()
                                val list = currentDay.exercises.toMutableList()
                                val tmp = list[exIndex - 1]
                                list[exIndex - 1] = list[exIndex]
                                list[exIndex] = tmp
                                newDays[safeDayIdx] = currentDay.copy(exercises = list)
                                onUpdateDraft(draft.copy(days = newDays))
                            }
                        },
                        onMoveDown = {
                            if (exIndex < currentDay.exercises.lastIndex) {
                                val newDays = draft.days.toMutableList()
                                val list = currentDay.exercises.toMutableList()
                                val tmp = list[exIndex + 1]
                                list[exIndex + 1] = list[exIndex]
                                list[exIndex] = tmp
                                newDays[safeDayIdx] = currentDay.copy(exercises = list)
                                onUpdateDraft(draft.copy(days = newDays))
                            }
                        },
                        onEdit = { editingExercisePair = exIndex to ex },
                        onDelete = {
                            val newDays = draft.days.toMutableList()
                            val newList = currentDay.exercises.toMutableList().apply { removeAt(exIndex) }
                            newDays[safeDayIdx] = currentDay.copy(exercises = newList)
                            onUpdateDraft(draft.copy(days = newDays))
                        },
                        onMoveToDay = { targetDayIdx ->
                            if (targetDayIdx != safeDayIdx && targetDayIdx in draft.days.indices) {
                                val newDays = draft.days.toMutableList()
                                val sourceList = currentDay.exercises.toMutableList().apply { removeAt(exIndex) }
                                val targetDay = newDays[targetDayIdx]
                                newDays[safeDayIdx] = currentDay.copy(exercises = sourceList)
                                newDays[targetDayIdx] = targetDay.copy(exercises = targetDay.exercises + ex)
                                onUpdateDraft(draft.copy(days = newDays))
                            }
                        }
                    )
                }
            }

            // Ayrıştırılamayan satırlar bölümü
            if (draft.unparsedLines.isNotEmpty()) {
                item(key = "unparsed_header", contentType = "section") {
                    SectionHeaderRow(
                        title = "Ayrıştırılamayanlar",
                        trailing = "${draft.unparsedLines.size} satır",
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                }

                itemsIndexed(
                    items = draft.unparsedLines,
                    key = { idx, line -> "unparsed_${line.lineNumber}_$idx" },
                    contentType = { _, _ -> "unparsed_row" }
                ) { idx, line ->
                    UnparsedLineCard(
                        line = line,
                        reduceMotion = reduceMotion,
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
                        onConvert = {
                            val targetDayIdx = safeDayIdx
                            val converted = ParsedExercise(
                                name = line.rawText.take(48),
                                sets = 3,
                                reps = "10",
                                restSeconds = 90,
                                confidence = 1.0f,
                                confidenceLevel = ConfidenceLevel.HIGH,
                                rawLine = line.rawText
                            )
                            val newDays = draft.days.toMutableList()
                            if (newDays.isEmpty()) {
                                newDays.add(ParsedDay(title = "Gün 1", dayIndex = 0, exercises = listOf(converted)))
                            } else {
                                val d = newDays[targetDayIdx]
                                newDays[targetDayIdx] = d.copy(exercises = d.exercises + converted)
                            }
                            val remaining = draft.unparsedLines.toMutableList().apply { removeAt(idx) }
                            onUpdateDraft(draft.copy(days = newDays, unparsedLines = remaining))
                        },
                        onDismiss = {
                            val remaining = draft.unparsedLines.toMutableList().apply { removeAt(idx) }
                            onUpdateDraft(draft.copy(unparsedLines = remaining))
                        }
                    )
                }
            }
        }

        // Alt bar: sol alt Hareket Ekle, sağ alt Kaydet (karşı köşe kuralı)
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            color = GymColors.Background.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, GymColors.Outline.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PressScaleOutlinedButton(
                    onClick = { showAddExercise = true },
                    reduceMotion = reduceMotion,
                    borderColor = GymColors.ElectricCyan,
                    contentColor = GymColors.ElectricCyan,
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hareket Ekle", maxLines = 1)
                }
                Spacer(Modifier.width(12.dp))
                PressScaleButton(
                    onClick = { onSaveProgram(draft) },
                    enabled = draft.days.any { it.exercises.isNotEmpty() },
                    reduceMotion = reduceMotion,
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isEditExistingMode) "Değişiklikleri Kaydet" else "Kaydet", maxLines = 1)
                }
            }
        }
    }

    // Kopya PDF uyarı dialogu
    if (showDuplicateDialog && duplicateProgramName != null) {
        AlertDialog(
            onDismissRequest = { showDuplicateDialog = false },
            containerColor = GymColors.SurfaceElevated,
            title = { Text("Bu PDF zaten kayıtlı") },
            text = {
                Text("\"$duplicateProgramName\" ile aynı içeriğe sahip bir PDF algılandı. Yine de yeni program olarak eklemek ister misiniz?")
            },
            confirmButton = {
                TextButton(onClick = { showDuplicateDialog = false }) {
                    Text("Yine de Ekle", color = GymColors.NeonLime)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDuplicateDialog = false
                    onBack()
                }) {
                    Text("İptal", color = GymColors.TextSecondary)
                }
            }
        )
    }

    // Hareket düzenleme veya ekleme dialogu
    if (editingExercisePair != null || showAddExercise) {
        val initial = editingExercisePair?.second ?: ParsedExercise(
            name = "",
            sets = 3,
            reps = "10",
            restSeconds = 90,
            confidence = 1f,
            confidenceLevel = ConfidenceLevel.HIGH,
            rawLine = "Elle eklendi"
        )
        ExerciseEditorDialog(
            initial = initial,
            isNew = showAddExercise,
            onDismiss = {
                editingExercisePair = null
                showAddExercise = false
            },
            onConfirm = { saved ->
                val newDays = draft.days.toMutableList()
                if (newDays.isEmpty()) {
                    newDays.add(ParsedDay(title = "Gün 1", dayIndex = 0, exercises = listOf(saved)))
                } else {
                    val d = newDays[safeDayIdx]
                    val updatedList = d.exercises.toMutableList()
                    val pair = editingExercisePair
                    if (pair != null && pair.first in updatedList.indices) {
                        updatedList[pair.first] = saved
                    } else {
                        updatedList.add(saved)
                    }
                    newDays[safeDayIdx] = d.copy(exercises = updatedList)
                }
                onUpdateDraft(draft.copy(days = newDays))
                editingExercisePair = null
                showAddExercise = false
            }
        )
    }
}

@Composable
private fun ReviewExerciseCard(
    exercise: ParsedExercise,
    dayTitles: List<String>,
    currentDayIndex: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    modifier: Modifier = Modifier,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMoveToDay: (Int) -> Unit
) {
    val isLow = exercise.confidenceLevel == ConfidenceLevel.LOW
    var moveMenuOpen by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(GymRadii.Card),
        color = if (isLow) GymColors.AmberContainer.copy(alpha = 0.72f) else GymColors.Surface,
        border = BorderStroke(
            width = if (isLow) 1.5.dp else 1.dp,
            color = if (isLow) GymColors.AmberWarning else GymColors.Outline
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = GymColors.TextPrimary
                    )
                    if (isLow) {
                        Text(
                            text = "Düşük güven (%${(exercise.confidence * 100).toInt()}) — lütfen kontrol edin",
                            style = MaterialTheme.typography.labelSmall,
                            color = GymColors.AmberWarning
                        )
                    }
                }
                BlockTypeBadge(
                    blockType = exercise.blockType.name,
                    blockGroup = exercise.blockGroup,
                    durationMinutes = exercise.blockDurationMinutes
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NeonBadge(
                    text = formatTargetMetric(exercise.sets, exercise.reps, exercise.holdSeconds),
                    color = if (isLow) GymColors.AmberWarning else GymColors.NeonLime
                )
                if (exercise.restSeconds != null) {
                    NeonBadge(text = "Dinlenme ${formatRestTurkish(exercise.restSeconds)}", color = GymColors.ElectricCyan)
                }
                if (!exercise.weight.isNullOrBlank()) {
                    NeonBadge(text = exercise.weight.orEmpty(), color = GymColors.TextSecondary)
                }
            }

            CalisthenicsMetaBadges(
                section = exercise.section.name,
                category = exercise.category.name,
                equipment = exercise.equipment.name,
                progressionLevel = exercise.progressionLevel.name,
                laterality = exercise.laterality.name,
                trainingFormat = exercise.trainingFormat.name
            )

            if (exercise.sourcePage != null) {
                Text(
                    text = "Kaynak: Sayfa ${exercise.sourcePage}" + (if (!exercise.canonicalName.isNullOrBlank()) " • Sözlük: ${exercise.canonicalName}" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = GymColors.TextTertiary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                        Icon(
                            Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Yukarı Taşı",
                            tint = if (canMoveUp) GymColors.TextPrimary else GymColors.TextTertiary.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Aşağı Taşı",
                            tint = if (canMoveDown) GymColors.TextPrimary else GymColors.TextTertiary.copy(alpha = 0.35f)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (dayTitles.size > 1) {
                        Box {
                            IconButton(onClick = { moveMenuOpen = true }) {
                                Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Gün değiştir", tint = GymColors.ElectricCyan)
                            }
                            DropdownMenu(expanded = moveMenuOpen, onDismissRequest = { moveMenuOpen = false }) {
                                dayTitles.forEachIndexed { idx, title ->
                                    if (idx != currentDayIndex) {
                                        DropdownMenuItem(
                                            text = { Text("Taşı: $title") },
                                            onClick = {
                                                moveMenuOpen = false
                                                onMoveToDay(idx)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Düzenle", tint = GymColors.TextPrimary)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Sil", tint = GymColors.NeonRed)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnparsedLineCard(
    line: UnparsedLine,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    onConvert: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(GymRadii.Card),
        color = GymColors.SurfaceElevated,
        border = BorderStroke(1.dp, GymColors.AmberWarning.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = line.rawText,
                style = MaterialTheme.typography.bodyLarge,
                color = GymColors.TextPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Yoksay", color = GymColors.TextSecondary)
                }
                PressScaleOutlinedButton(
                    onClick = onConvert,
                    reduceMotion = reduceMotion,
                    borderColor = GymColors.NeonLime,
                    contentColor = GymColors.NeonLime,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text("Harekete Çevir", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ExerciseEditorDialog(
    initial: ParsedExercise,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (ParsedExercise) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var setsText by remember { mutableStateOf(initial.sets.toString()) }
    var repsText by remember { mutableStateOf(initial.reps.orEmpty()) }
    var holdText by remember { mutableStateOf(initial.holdSeconds?.toString().orEmpty()) }
    var restText by remember { mutableStateOf(initial.restSeconds?.toString().orEmpty()) }
    var weightText by remember { mutableStateOf(initial.weight.orEmpty()) }
    var tempoText by remember { mutableStateOf(initial.tempo.orEmpty()) }
    var rpeText by remember { mutableStateOf(initial.rpe.orEmpty()) }
    var notesText by remember { mutableStateOf(initial.notes.orEmpty()) }
    var selectedBlock by remember { mutableStateOf(initial.blockType) }
    var selectedSection by remember { mutableStateOf(initial.section) }
    var selectedCategory by remember { mutableStateOf(initial.category) }
    var selectedEquipment by remember { mutableStateOf(initial.equipment) }
    var selectedProgression by remember { mutableStateOf(initial.progressionLevel) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.SurfaceElevated,
        title = { Text(if (isNew) "Yeni Hareket Ekle" else "Hareketi Düzenle") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Hareket Adı") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = setsText,
                        onValueChange = { setsText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Set") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { repsText = it },
                        label = { Text("Tekrar") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = holdText,
                        onValueChange = { holdText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Hold (sn)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = restText,
                        onValueChange = { restText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Dinlenme (sn)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = weightText, onValueChange = { weightText = it }, label = { Text("Ağırlık") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = rpeText, onValueChange = { rpeText = it }, label = { Text("RPE") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(value = tempoText, onValueChange = { tempoText = it }, label = { Text("Tempo") }, singleLine = true)
                OutlinedTextField(value = notesText, onValueChange = { notesText = it }, label = { Text("Notlar") })

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BlockType.entries.forEach { bt ->
                        FilterChip(
                            selected = selectedBlock == bt,
                            onClick = { selectedBlock = bt },
                            label = { Text(bt.name) }
                        )
                    }
                }
                Text("Bölüm", style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WorkoutSection.entries.forEach { sec ->
                        FilterChip(
                            selected = selectedSection == sec,
                            onClick = { selectedSection = sec },
                            label = { Text(sec.labelTr) }
                        )
                    }
                }
                Text("Kategori", style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExerciseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.labelTr) }
                        )
                    }
                }
                Text("Ekipman", style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Equipment.entries.forEach { eq ->
                        FilterChip(
                            selected = selectedEquipment == eq,
                            onClick = { selectedEquipment = eq },
                            label = { Text(eq.labelTr) }
                        )
                    }
                }
                Text("Progresyon", style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProgressionLevel.entries.forEach { p ->
                        FilterChip(
                            selected = selectedProgression == p,
                            onClick = { selectedProgression = p },
                            label = { Text(p.labelTr) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onConfirm(
                        initial.copy(
                            name = name.trim(),
                            sets = setsText.toIntOrNull()?.coerceAtLeast(1) ?: 3,
                            reps = repsText.trim().takeIf { it.isNotEmpty() },
                            holdSeconds = holdText.toIntOrNull()?.takeIf { it > 0 },
                            restSeconds = restText.toIntOrNull()?.takeIf { it >= 0 },
                            weight = weightText.trim().takeIf { it.isNotEmpty() },
                            tempo = tempoText.trim().takeIf { it.isNotEmpty() },
                            rpe = rpeText.trim().takeIf { it.isNotEmpty() },
                            notes = notesText.trim().takeIf { it.isNotEmpty() },
                            blockType = selectedBlock,
                            section = selectedSection,
                            category = selectedCategory,
                            equipment = selectedEquipment,
                            progressionLevel = selectedProgression,
                            confidence = 1.0f,
                            confidenceLevel = ConfidenceLevel.HIGH
                        )
                    )
                }
            ) {
                Text("Kaydet", color = GymColors.NeonLime)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal", color = GymColors.TextSecondary)
            }
        }
    )
}
