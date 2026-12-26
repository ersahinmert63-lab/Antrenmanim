package com.antrenmanim.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.antrenmanim.data.engine.StreakSummary
import com.antrenmanim.data.local.entity.ProgramEntity
import com.antrenmanim.data.repository.TodayWorkoutInfo
import com.antrenmanim.ui.animation.LottieEmptyStateAnimation
import com.antrenmanim.ui.animation.PressScaleButton
import com.antrenmanim.ui.animation.PressScaleCard
import com.antrenmanim.ui.animation.PressScaleOutlinedButton
import com.antrenmanim.ui.animation.StaggeredReveal
import com.antrenmanim.ui.components.NeonBadge
import com.antrenmanim.ui.components.SectionHeaderRow
import com.antrenmanim.ui.components.StatPillCard
import com.antrenmanim.ui.theme.AntrenmanimTheme
import com.antrenmanim.ui.theme.GymColors
import com.antrenmanim.ui.theme.GymRadii
import java.time.LocalDate

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun HomeScreen(
    programs: List<ProgramEntity>,
    todayWorkout: TodayWorkoutInfo?,
    streakSummary: StreakSummary,
    completedWeekdays: Set<Int>,
    reduceMotion: Boolean,
    onPickPdf: () -> Unit,
    onImportMinerU: () -> Unit = {},
    onCreateManual: () -> Unit,
    onOpenProgram: (Long) -> Unit,
    onStartTodayWorkout: (Long, Long) -> Unit,
    onSelectTodayDay: (Long) -> Unit = {},
    onOpenProgramDay: (Long, Long) -> Unit = { progId, _ -> onOpenProgram(progId) },
    onEditProgram: (Long) -> Unit = {},
    onSetActiveProgram: (Long) -> Unit,
    onDeleteProgram: (Long) -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Üst başlık
            item(key = "header", contentType = "header") {
                Row(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "ANTRENMANIM",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black,
                            color = GymColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Offline PDF & Akıllı Antrenman",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GymColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onOpenStats,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(GymRadii.Badge))
                                .background(GymColors.SurfaceElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = "İstatistikler",
                                tint = GymColors.ElectricCyan
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(GymRadii.Badge))
                                .background(GymColors.SurfaceElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Ayarlar",
                                tint = GymColors.TextPrimary
                            )
                        }
                    }
                }
            }

            // Bugünün antrenmanı hero kartı
            if (todayWorkout != null) {
                item(key = "today_hero", contentType = "hero") {
                    StaggeredReveal(
                        index = 0,
                        reduceMotion = reduceMotion,
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                    ) {
                        TodayWorkoutHeroCard(
                            today = todayWorkout,
                            reduceMotion = reduceMotion,
                            onSelectDay = onSelectTodayDay,
                            onOpenDayDetail = { onOpenProgramDay(todayWorkout.programId, todayWorkout.dayId) },
                            onStart = { onStartTodayWorkout(todayWorkout.programId, todayWorkout.dayId) }
                        )
                    }
                }
            }

            // Streak ve toplam antrenman özet kartları
            item(key = "stats_row", contentType = "stats") {
                StaggeredReveal(
                    index = 1,
                    reduceMotion = reduceMotion,
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatPillCard(
                            label = "Günlük seri",
                            value = "${streakSummary.currentStreakDays}",
                            accent = GymColors.NeonLime,
                            modifier = Modifier.weight(1f)
                        )
                        StatPillCard(
                            label = "Toplam antrenman",
                            value = "${streakSummary.totalWorkouts}",
                            accent = GymColors.ElectricCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Haftalık görünüm şeridi
            item(key = "week_strip", contentType = "week") {
                StaggeredReveal(
                    index = 2,
                    reduceMotion = reduceMotion,
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                ) {
                    WeeklyStreakStrip(completedWeekdays = completedWeekdays)
                }
            }

            // MinerU .md / .json içe aktarma kısayolu (opsiyonel doğruluk artırıcı katman)
            item(key = "mineru_import_cta", contentType = "cta") {
                PressScaleOutlinedButton(
                    onClick = onImportMinerU,
                    reduceMotion = reduceMotion,
                    borderColor = GymColors.ElectricCyan.copy(alpha = 0.65f),
                    contentColor = GymColors.ElectricCyan,
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("MinerU (.md / .json) İçe Aktar", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }

            // Program Kütüphanesi başlığı
            item(key = "library_header", contentType = "section") {
                SectionHeaderRow(
                    title = "Program Kütüphanesi",
                    trailing = "${programs.size} program",
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }

            if (programs.isEmpty()) {
                item(key = "empty_programs", contentType = "empty") {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(GymRadii.Card),
                        color = GymColors.Surface,
                        border = BorderStroke(1.dp, GymColors.Outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LottieEmptyStateAnimation(reduceMotion = reduceMotion, size = 140.dp)
                            Text(
                                text = "Henüz bir program yok",
                                style = MaterialTheme.typography.titleLarge,
                                color = GymColors.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Antrenman PDF'ini yükle veya alttan elle yeni bir rutin oluştur.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = GymColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = programs,
                    key = { _, item -> "program_${item.id}" },
                    contentType = { _, _ -> "program_card" }
                ) { index, program ->
                    val sharedModifier = if (sharedTransitionScope != null && animatedContentScope != null) {
                        with(sharedTransitionScope) {
                            Modifier.sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "program-card-${program.id}"),
                                animatedVisibilityScope = animatedContentScope
                            )
                        }
                    } else {
                        Modifier
                    }

                    StaggeredReveal(
                        index = index + 3,
                        reduceMotion = reduceMotion,
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                    ) {
                        ProgramLibraryCard(
                            program = program,
                            reduceMotion = reduceMotion,
                            modifier = sharedModifier,
                            onClick = { onOpenProgram(program.id) },
                            onEdit = { onEditProgram(program.id) },
                            onSetActive = { onSetActiveProgram(program.id) },
                            onDelete = { onDeleteProgram(program.id) }
                        )
                    }
                }
            }
        }

        // Karşı köşelerde büyük, tek elle erişilebilir alt aksiyon butonları
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            color = GymColors.Background.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, GymColors.Outline.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PressScaleOutlinedButton(
                    onClick = onPickPdf,
                    reduceMotion = reduceMotion,
                    borderColor = GymColors.ElectricCyan,
                    contentColor = GymColors.ElectricCyan,
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("PDF Yükle", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }

                Spacer(Modifier.width(12.dp))

                PressScaleButton(
                    onClick = onCreateManual,
                    reduceMotion = reduceMotion,
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Elle Oluştur", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TodayWorkoutHeroCard(
    today: TodayWorkoutInfo,
    reduceMotion: Boolean,
    onSelectDay: (Long) -> Unit,
    onOpenDayDetail: () -> Unit,
    onStart: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(GymRadii.Card),
        color = GymColors.Surface,
        border = BorderStroke(1.2.dp, GymColors.NeonLime.copy(alpha = 0.55f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            GymColors.NeonLime.copy(alpha = 0.14f),
                            GymColors.ElectricCyan.copy(alpha = 0.06f),
                            Color.Transparent
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NeonBadge(
                        text = if (today.isManuallySelected) "SEÇİLİ GÜN" else "BUGÜNÜN ANTRENMANI",
                        color = GymColors.NeonLime
                    )
                    Text(
                        text = "${today.exerciseCount} hareket • ${today.totalSets} set",
                        style = MaterialTheme.typography.labelMedium,
                        color = GymColors.TextSecondary
                    )
                }

                AnimatedContent(
                    targetState = today,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(60)) togetherWith fadeOut(tween(60))
                        } else {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                        }
                    },
                    label = "today_day_content"
                ) { target ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = target.dayTitle,
                            style = MaterialTheme.typography.displayMedium,
                            color = GymColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = target.programName,
                            style = MaterialTheme.typography.bodyLarge,
                            color = GymColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (today.availableDays.size > 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Gün Seç (${today.availableDays.size} gün)",
                            style = MaterialTheme.typography.labelMedium,
                            color = GymColors.TextSecondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            today.availableDays.forEach { option ->
                                FilterChip(
                                    selected = option.dayId == today.dayId,
                                    onClick = { onSelectDay(option.dayId) },
                                    label = {
                                        Text(
                                            text = option.shortLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                    },
                                    shape = RoundedCornerShape(GymRadii.Chip),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GymColors.NeonLime,
                                        selectedLabelColor = GymColors.OnNeon,
                                        containerColor = GymColors.SurfaceElevated,
                                        labelColor = GymColors.TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PressScaleOutlinedButton(
                        onClick = onOpenDayDetail,
                        reduceMotion = reduceMotion,
                        borderColor = GymColors.ElectricCyan,
                        contentColor = GymColors.ElectricCyan,
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gün Detayı", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }

                    PressScaleButton(
                        onClick = onStart,
                        reduceMotion = reduceMotion,
                        modifier = Modifier.weight(1.25f).height(50.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("BAŞLAT", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyStreakStrip(completedWeekdays: Set<Int>) {
    val labels = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
    val todayIdx = LocalDate.now().dayOfWeek.value

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(GymRadii.Card),
        color = GymColors.Surface,
        border = BorderStroke(1.dp, GymColors.Outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = GymColors.NeonLime,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Haftalık Görünüm",
                        style = MaterialTheme.typography.titleMedium,
                        color = GymColors.TextPrimary
                    )
                }
                Text(
                    text = "${completedWeekdays.size}/7 gün",
                    style = MaterialTheme.typography.labelMedium,
                    color = GymColors.ElectricCyan
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                labels.forEachIndexed { i, dayLabel ->
                    val dayNum = i + 1
                    val done = completedWeekdays.contains(dayNum)
                    val isToday = dayNum == todayIdx

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        done -> GymColors.NeonLime
                                        isToday -> GymColors.ElectricCyanContainer
                                        else -> GymColors.SurfaceElevated
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (done) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Tamamlandı",
                                    tint = GymColors.OnNeon,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text(
                                    text = "$dayNum",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isToday) GymColors.ElectricCyan else GymColors.TextTertiary
                                )
                            }
                        }
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isToday) GymColors.TextPrimary else GymColors.TextTertiary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgramLibraryCard(
    program: ProgramEntity,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onEdit: () -> Unit = {},
    onSetActive: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = Color(program.colorAccentHex)
    PressScaleCard(
        onClick = onClick,
        reduceMotion = reduceMotion,
        modifier = modifier.fillMaxWidth(),
        border = BorderStroke(
            width = if (program.isActive) 1.4.dp else 1.dp,
            color = if (program.isActive) accent.copy(alpha = 0.7f) else GymColors.Outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 6.dp, height = 46.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent)
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = program.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = GymColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (program.isActive) {
                            NeonBadge(text = "AKTİF", color = accent)
                        }
                        Text(
                            text = program.sourceFileName ?: "Elle oluşturuldu",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GymColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!program.isActive) {
                    IconButton(onClick = onSetActive) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "Aktif Yap",
                            tint = GymColors.TextTertiary
                        )
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Programı Düzenle",
                        tint = GymColors.ElectricCyan
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Sil",
                        tint = GymColors.NeonRed.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Preview(showBackground = true, backgroundColor = 0xFF0A0D12)
@Composable
private fun HomeScreenPreview() {
    AntrenmanimTheme {
        HomeScreen(
            programs = listOf(
                ProgramEntity(1, "Güç & Hipertrofi", "ppl.pdf", "abc", isActive = true),
                ProgramEntity(2, "Kalistenik", null, null, isActive = false, colorAccentHex = 0xFF00E5FF)
            ),
            todayWorkout = TodayWorkoutInfo(1, "Güç & Hipertrofi", 1, "Day 1 - Push Day", 6, 20),
            streakSummary = StreakSummary(5, 12, 28, 3, emptyList(), emptyList()),
            completedWeekdays = setOf(1, 3, 5),
            reduceMotion = true,
            onPickPdf = {},
            onCreateManual = {},
            onOpenProgram = {},
            onStartTodayWorkout = { _, _ -> },
            onSetActiveProgram = {},
            onDeleteProgram = {},
            onOpenStats = {},
            onOpenSettings = {}
        )
    }
}
