package com.antrenmanim.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.antrenmanim.parser.model.BlockType
import com.antrenmanim.ui.theme.GymColors
import com.antrenmanim.ui.theme.GymRadii

/**
 * Oppo Find N5 katlanabilir ekran ve tabletlerde içeriği dengeli sütun genişliğinde tutar.
 */
@Composable
fun AdaptiveContentColumn(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 680.dp,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            horizontalAlignment = horizontalAlignment,
            content = content
        )
    }
}

@Composable
fun NeonBadge(
    text: String,
    color: Color,
    containerColor: Color = color.copy(alpha = 0.16f),
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(GymRadii.Badge),
        color = containerColor,
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@Composable
fun BlockTypeBadge(
    blockType: String,
    blockGroup: String? = null,
    durationMinutes: Int? = null
) {
    val type = runCatching { BlockType.valueOf(blockType) }.getOrDefault(BlockType.NORMAL)
    if (type == BlockType.NORMAL && blockGroup.isNullOrBlank()) return

    val label = when (type) {
        BlockType.SUPERSET -> if (!blockGroup.isNullOrBlank()) "SUPERSET $blockGroup" else "SUPERSET"
        BlockType.CIRCUIT -> if (!blockGroup.isNullOrBlank()) "CIRCUIT $blockGroup" else "CIRCUIT"
        BlockType.EMOM -> if (durationMinutes != null) "EMOM ${durationMinutes}dk" else "EMOM"
        BlockType.AMRAP -> if (durationMinutes != null) "AMRAP ${durationMinutes}dk" else "AMRAP"
        BlockType.NORMAL -> blockGroup.orEmpty()
    }
    val color = when (type) {
        BlockType.SUPERSET -> GymColors.ElectricCyan
        BlockType.CIRCUIT -> GymColors.AmberWarning
        BlockType.EMOM -> GymColors.NeonLime
        BlockType.AMRAP -> GymColors.NeonRed
        BlockType.NORMAL -> GymColors.TextSecondary
    }
    NeonBadge(text = label, color = color)
}

@Composable
fun StatPillCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(GymRadii.Card),
        color = GymColors.Surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = GymColors.TextSecondary
            )
        }
    }
}

fun formatDurationMmSs(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    return String.format("%02d:%02d", m, s)
}

fun formatRestTurkish(seconds: Int?): String {
    if (seconds == null || seconds <= 0) return "—"
    return if (seconds >= 60 && seconds % 60 == 0) {
        "${seconds / 60} dk"
    } else if (seconds >= 60) {
        "${seconds / 60} dk ${seconds % 60} sn"
    } else {
        "$seconds sn"
    }
}

fun formatTargetMetric(sets: Int, reps: String?, holdSeconds: Int?): String = when {
    holdSeconds != null && holdSeconds > 0 -> "$sets x ${holdSeconds} sn"
    !reps.isNullOrBlank() -> "$sets x $reps"
    else -> "$sets set"
}

@Composable
fun SectionHeaderRow(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = GymColors.TextPrimary
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = GymColors.NeonLime
            )
        }
    }
}

@Composable
fun DividerHairline(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(GymColors.Outline.copy(alpha = 0.65f))
    )
}
