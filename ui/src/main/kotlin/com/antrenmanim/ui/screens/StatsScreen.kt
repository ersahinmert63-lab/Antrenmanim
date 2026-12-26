package com.antrenmanim.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antrenmanim.data.engine.DayActivityCell
import com.antrenmanim.data.engine.ProgressionEngine
import com.antrenmanim.data.engine.StreakSummary
import com.antrenmanim.data.engine.WeeklyVolumePoint
import com.antrenmanim.data.local.entity.WorkoutSessionEntity
import com.antrenmanim.data.repository.ExerciseProgressPoint
import com.antrenmanim.ui.components.SectionHeaderRow
import com.antrenmanim.ui.components.StatPillCard
import com.antrenmanim.ui.components.formatDurationMmSs
import com.antrenmanim.ui.theme.GymColors
import com.antrenmanim.ui.theme.GymRadii
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatsScreen(
    streakSummary: StreakSummary,
    sessions: List<WorkoutSessionEntity>,
    loggedExerciseNames: List<String>,
    selectedExerciseSeries: List<ExerciseProgressPoint>,
    onSelectExercise: (String) -> Unit,
    onBack: () -> Unit
) {
    var selectedName by remember(loggedExerciseNames) {
        mutableStateOf(loggedExerciseNames.firstOrNull().orEmpty())
    }

    LaunchedEffect(selectedName) {
        if (selectedName.isNotBlank()) onSelectExercise(selectedName)
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM HH:mm", Locale("tr", "TR")) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "stats_header", contentType = "header") {
            Row(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri", tint = GymColors.TextPrimary)
                }
                Text("Geçmiş & İstatistikler", style = MaterialTheme.typography.headlineMedium, color = GymColors.TextPrimary)
            }
        }

        item(key = "stats_pills", contentType = "pills") {
            Row(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatPillCard("Aktif Seri", "${streakSummary.currentStreakDays} gün", GymColors.NeonLime, Modifier.weight(1f))
                StatPillCard("En Uzun Seri", "${streakSummary.longestStreakDays} gün", GymColors.ElectricCyan, Modifier.weight(1f))
            }
        }

        // Streak takvimi (son 35 gün)
        item(key = "heatmap", contentType = "heatmap") {
            Surface(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(GymRadii.Card),
                color = GymColors.Surface,
                border = BorderStroke(1.dp, GymColors.Outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeaderRow(title = "Streak Takvimi", trailing = "Son 35 gün")
                    StreakHeatmapGrid(cells = streakSummary.heatmapDays)
                }
            }
        }

        // Haftalık hacim sütun grafiği
        item(key = "weekly_volume", contentType = "chart") {
            Surface(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(GymRadii.Card),
                color = GymColors.Surface,
                border = BorderStroke(1.dp, GymColors.Outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeaderRow(title = "Haftalık Hacim (kg)", trailing = "Son 6 hafta")
                    WeeklyVolumeChart(points = streakSummary.weeklyVolumes)
                }
            }
        }

        // Hareket bazında ilerleme grafiği
        if (loggedExerciseNames.isNotEmpty()) {
            item(key = "exercise_chart", contentType = "line_chart") {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(GymRadii.Card),
                    color = GymColors.Surface,
                    border = BorderStroke(1.dp, GymColors.Outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeaderRow(title = "Hareket İlerlemesi")
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            loggedExerciseNames.forEach { name ->
                                FilterChip(
                                    selected = name == selectedName,
                                    onClick = { selectedName = name },
                                    label = { Text(name) },
                                    shape = RoundedCornerShape(GymRadii.Chip),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GymColors.ElectricCyan,
                                        selectedLabelColor = GymColors.OnNeon
                                    )
                                )
                            }
                        }
                        ExerciseProgressLineChart(points = selectedExerciseSeries)
                    }
                }
            }
        }

        // Geçmiş oturum listesi
        item(key = "history_title", contentType = "section") {
            SectionHeaderRow(
                title = "Antrenman Geçmişi",
                trailing = "${sessions.size} kayıt",
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
            )
        }

        if (sessions.isEmpty()) {
            item(key = "no_sessions", contentType = "empty") {
                Text(
                    text = "Henüz tamamlanmış antrenman yok.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = GymColors.TextSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            itemsIndexed(
                items = sessions,
                key = { _, s -> "sess_${s.id}" },
                contentType = { _, _ -> "session_row" }
            ) { _, session ->
                Surface(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(GymRadii.Card),
                    color = GymColors.Surface,
                    border = BorderStroke(1.dp, GymColors.Outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(session.dayTitle, style = MaterialTheme.typography.titleMedium, color = GymColors.TextPrimary)
                            Text(
                                "${session.programName} • ${dateFormatter.format(Date(session.finishedAt))}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = GymColors.TextSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                formatDurationMmSs(session.durationSeconds),
                                style = MaterialTheme.typography.labelLarge,
                                color = GymColors.NeonLime
                            )
                            Text(
                                "${session.totalSetsCompleted} set • ${ProgressionEngine.formatKg(session.totalVolumeKg)} kg",
                                style = MaterialTheme.typography.labelSmall,
                                color = GymColors.ElectricCyan
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakHeatmapGrid(cells: List<DayActivityCell>) {
    val rows = cells.chunked(7)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        rows.forEach { weekRow ->
            Row(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                weekRow.forEach { cell ->
                    val bg = when {
                        cell.totalSets >= 18 -> GymColors.NeonLime
                        cell.workoutCount >= 1 -> GymColors.NeonLime.copy(alpha = 0.55f)
                        else -> GymColors.SurfaceElevated
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg)
                    )
                }
                repeat(7 - weekRow.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun WeeklyVolumeChart(points: List<WeeklyVolumePoint>) {
    val maxVal = (points.maxOfOrNull { it.totalVolumeKg } ?: 0f).coerceAtLeast(100f)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .drawWithCache {
                    val count = points.size.coerceAtLeast(1)
                    val gap = 12.dp.toPx()
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(10f)
                    onDrawBehind {
                        points.forEachIndexed { idx, p ->
                            val frac = (p.totalVolumeKg / maxVal).coerceIn(0f, 1f)
                            val barH = (size.height * frac).coerceAtLeast(if (p.workoutCount > 0) 10f else 4f)
                            val left = idx * (barW + gap)
                            drawRoundRect(
                                color = if (p.workoutCount > 0) GymColors.NeonLime else GymColors.SurfaceElevated,
                                topLeft = Offset(left, size.height - barH),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                            )
                        }
                    }
                }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEach { p ->
                Text(
                    text = p.weekLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = GymColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun ExerciseProgressLineChart(points: List<ExerciseProgressPoint>) {
    if (points.size < 2) {
        Text(
            text = if (points.isEmpty()) "Bu hareket için henüz veri yok." else "Son değer: ${points.first().label} (grafik için en az 2 antrenman gerekir).",
            style = MaterialTheme.typography.bodyMedium,
            color = GymColors.TextSecondary
        )
        return
    }
    val minV = points.minOf { it.value }
    val maxV = points.maxOf { it.value }
    val span = (maxV - minV).coerceAtLeast(1f)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .drawWithCache {
                    val path = Path()
                    val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val coords = points.mapIndexed { i, p ->
                        val x = (i.toFloat() / (points.size - 1)) * (size.width - 16f) + 8f
                        val y = size.height - 16f - ((p.value - minV) / span) * (size.height - 32f)
                        Offset(x, y)
                    }
                    coords.forEachIndexed { idx, pt ->
                        if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                    }
                    val brush = Brush.horizontalGradient(listOf(GymColors.ElectricCyan, GymColors.NeonLime))
                    onDrawBehind {
                        drawPath(path = path, brush = brush, style = stroke)
                        coords.forEach { pt ->
                            drawCircle(color = GymColors.NeonLime, radius = 5.dp.toPx(), center = pt)
                        }
                    }
                }
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.first().label, style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
            Text(points.last().label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = GymColors.NeonLime)
        }
    }
}
