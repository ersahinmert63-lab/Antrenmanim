package com.antrenmanim.app.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.antrenmanim.app.MainActivity

object WidgetStateStore {
    private const val PREFS_NAME = "antrenmanim_widget_prefs"
    private const val KEY_DAY_TITLE = "today_day_title"
    private const val KEY_PROGRAM_NAME = "today_program_name"
    private const val KEY_EXERCISE_COUNT = "today_exercise_count"
    private const val KEY_STREAK = "streak_days"

    data class WidgetSnapshot(
        val dayTitle: String,
        val programName: String,
        val exerciseCount: Int,
        val streakDays: Int
    )

    fun save(
        context: Context,
        dayTitle: String,
        programName: String,
        exerciseCount: Int,
        streakDays: Int
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_DAY_TITLE, dayTitle)
            .putString(KEY_PROGRAM_NAME, programName)
            .putInt(KEY_EXERCISE_COUNT, exerciseCount)
            .putInt(KEY_STREAK, streakDays)
            .apply()
    }

    fun read(context: Context): WidgetSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WidgetSnapshot(
            dayTitle = prefs.getString(KEY_DAY_TITLE, "Antrenman ekle") ?: "Antrenman ekle",
            programName = prefs.getString(KEY_PROGRAM_NAME, "Antrenmanım") ?: "Antrenmanım",
            exerciseCount = prefs.getInt(KEY_EXERCISE_COUNT, 0),
            streakDays = prefs.getInt(KEY_STREAK, 0)
        )
    }

    suspend fun pushUpdate(
        context: Context,
        dayTitle: String,
        programName: String,
        exerciseCount: Int,
        streakDays: Int
    ) {
        save(context, dayTitle, programName, exerciseCount, streakDays)
        AntrenmanimWidget().updateAll(context)
    }
}

class AntrenmanimWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetStateStore.read(context)
        provideContent {
            val bg = Color(0xFF0E131B)
            val lime = Color(0xFFC8FF00)
            val cyan = Color(0xFF00E5FF)
            val textPrimary = Color(0xFFF4F7FB)
            val textSecondary = Color(0xFF9BA8BC)
            val badgeBg = Color(0xFF1F2A06)

            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(bg)
                    .cornerRadius(20.dp)
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column(modifier = GlanceModifier.fillMaxWidth()) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .background(badgeBg)
                                .cornerRadius(10.dp)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "SERİ: ${snap.streakDays} GÜN",
                                style = TextStyle(
                                    color = ColorProvider(lime),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Text(
                            text = if (snap.exerciseCount > 0) "${snap.exerciseCount} hareket" else "PDF yükle",
                            style = TextStyle(
                                color = ColorProvider(cyan),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }

                    Spacer(modifier = GlanceModifier.height(8.dp))

                    Text(
                        text = snap.dayTitle,
                        style = TextStyle(
                            color = ColorProvider(textPrimary),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = snap.programName,
                        style = TextStyle(
                            color = ColorProvider(textSecondary),
                            fontSize = 12.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

class AntrenmanimWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AntrenmanimWidget()
}
