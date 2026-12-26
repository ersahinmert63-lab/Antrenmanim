package com.antrenmanim.data.engine

import com.antrenmanim.data.local.entity.WorkoutSessionEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields

data class DayActivityCell(
    val date: LocalDate,
    val workoutCount: Int,
    val totalSets: Int
)

data class WeeklyVolumePoint(
    val weekLabel: String,
    val totalVolumeKg: Float,
    val totalSets: Int,
    val workoutCount: Int
)

data class StreakSummary(
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val totalWorkouts: Int,
    val workoutsThisWeek: Int,
    val heatmapDays: List<DayActivityCell>,
    val weeklyVolumes: List<WeeklyVolumePoint>
)

object StreakCalculator {

    fun calculate(
        sessions: List<WorkoutSessionEntity>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StreakSummary {
        if (sessions.isEmpty()) {
            val emptyMap = (34 downTo 0).map { offset ->
                DayActivityCell(date = today.minusDays(offset.toLong()), workoutCount = 0, totalSets = 0)
            }
            val emptyWeeks = (5 downTo 0).map { w ->
                WeeklyVolumePoint(weekLabel = "H-${w + 1}", totalVolumeKg = 0f, totalSets = 0, workoutCount = 0)
            }
            return StreakSummary(
                currentStreakDays = 0,
                longestStreakDays = 0,
                totalWorkouts = 0,
                workoutsThisWeek = 0,
                heatmapDays = emptyMap,
                weeklyVolumes = emptyWeeks
            )
        }

        val sessionsByDate: Map<LocalDate, List<WorkoutSessionEntity>> = sessions.groupBy {
            Instant.ofEpochMilli(it.finishedAt).atZone(zoneId).toLocalDate()
        }
        val activeDates = sessionsByDate.keys.sorted()

        // Mevcut streak (bugün veya dün yapıldıysa devam eder)
        var currentStreak = 0
        var cursor = if (sessionsByDate.containsKey(today)) today else today.minusDays(1)
        if (sessionsByDate.containsKey(cursor)) {
            while (sessionsByDate.containsKey(cursor)) {
                currentStreak++
                cursor = cursor.minusDays(1)
            }
        }

        // En uzun streak
        var longest = 0
        var running = 0
        var prev: LocalDate? = null
        for (date in activeDates) {
            running = if (prev != null && prev.plusDays(1) == date) running + 1 else 1
            if (running > longest) longest = running
            prev = date
        }

        // Son 35 gün ısı haritası
        val heatmap = (34 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val daySessions = sessionsByDate[date].orEmpty()
            DayActivityCell(
                date = date,
                workoutCount = daySessions.size,
                totalSets = daySessions.sumOf { it.totalSetsCompleted }
            )
        }

        // Bu haftaki antrenman sayısı (Pazartesi başlangıç)
        val mondayOfThisWeek = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val workoutsThisWeek = sessions.count { s ->
            val d = Instant.ofEpochMilli(s.finishedAt).atZone(zoneId).toLocalDate()
            !d.isBefore(mondayOfThisWeek) && !d.isAfter(today)
        }

        // Son 6 hafta hacim grafiği
        val weeklyVolumes = (5 downTo 0).map { weeksAgo ->
            val start = mondayOfThisWeek.minusWeeks(weeksAgo.toLong())
            val end = start.plusDays(6)
            val weekSessions = sessions.filter { s ->
                val d = Instant.ofEpochMilli(s.finishedAt).atZone(zoneId).toLocalDate()
                !d.isBefore(start) && !d.isAfter(end)
            }
            val label = if (weeksAgo == 0) "Bu hf" else "${start.dayOfMonth}/${start.monthValue}"
            WeeklyVolumePoint(
                weekLabel = label,
                totalVolumeKg = weekSessions.sumOf { it.totalVolumeKg.toDouble() }.toFloat(),
                totalSets = weekSessions.sumOf { it.totalSetsCompleted },
                workoutCount = weekSessions.size
            )
        }

        return StreakSummary(
            currentStreakDays = currentStreak,
            longestStreakDays = longest,
            totalWorkouts = sessions.size,
            workoutsThisWeek = workoutsThisWeek,
            heatmapDays = heatmap,
            weeklyVolumes = weeklyVolumes
        )
    }

    /** Son 7 gün (Pzt..Paz) içinde antrenman yapılan günlerin weekdayIndex (1..7) kümesini döner. */
    fun completedWeekdaysThisWeek(
        sessions: List<WorkoutSessionEntity>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Set<Int> {
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val sunday = monday.plusDays(6)
        return sessions.mapNotNull { s ->
            val d = Instant.ofEpochMilli(s.finishedAt).atZone(zoneId).toLocalDate()
            if (!d.isBefore(monday) && !d.isAfter(sunday)) d.dayOfWeek.value else null
        }.toSet()
    }
}
