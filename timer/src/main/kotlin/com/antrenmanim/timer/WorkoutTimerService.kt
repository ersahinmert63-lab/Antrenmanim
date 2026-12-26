package com.antrenmanim.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil

class WorkoutTimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var feedbackManager: WorkoutFeedbackManager? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var targetEndElapsedMs: Long = 0L
    private var pausedRemainingMs: Long = 0L
    private var currentState: TimerUiState = TimerUiState()
    private var lastAnnouncedSecond: Int = -1

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        feedbackManager = WorkoutFeedbackManager(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_REST -> {
                val seconds = intent.getIntExtra(EXTRA_SECONDS, 90).coerceAtLeast(1)
                val exerciseName = intent.getStringExtra(EXTRA_EXERCISE_NAME).orEmpty()
                val nextExercise = intent.getStringExtra(EXTRA_NEXT_EXERCISE_NAME).orEmpty()
                val nextSet = intent.getIntExtra(EXTRA_NEXT_SET, 1)
                val totalSets = intent.getIntExtra(EXTRA_TOTAL_SETS, 1)
                val sound = intent.getBooleanExtra(EXTRA_SOUND, true)
                val vibrate = intent.getBooleanExtra(EXTRA_VIBRATE, true)
                val tts = intent.getBooleanExtra(EXTRA_TTS, true)

                startTimer(
                    TimerUiState(
                        phase = TimerPhase.REST,
                        totalSeconds = seconds,
                        remainingSeconds = seconds,
                        isPaused = false,
                        exerciseName = exerciseName,
                        nextExerciseName = nextExercise.ifBlank { exerciseName },
                        nextSetNumber = nextSet,
                        totalSets = totalSets,
                        soundEnabled = sound,
                        vibrationEnabled = vibrate,
                        ttsEnabled = tts
                    )
                )
            }
            ACTION_START_HOLD -> {
                val seconds = intent.getIntExtra(EXTRA_SECONDS, 30).coerceAtLeast(1)
                val exerciseName = intent.getStringExtra(EXTRA_EXERCISE_NAME).orEmpty()
                val nextSet = intent.getIntExtra(EXTRA_NEXT_SET, 1)
                val totalSets = intent.getIntExtra(EXTRA_TOTAL_SETS, 1)
                val sound = intent.getBooleanExtra(EXTRA_SOUND, true)
                val vibrate = intent.getBooleanExtra(EXTRA_VIBRATE, true)
                val tts = intent.getBooleanExtra(EXTRA_TTS, true)

                startTimer(
                    TimerUiState(
                        phase = TimerPhase.WORK_HOLD,
                        totalSeconds = seconds,
                        remainingSeconds = seconds,
                        isPaused = false,
                        exerciseName = exerciseName,
                        nextExerciseName = exerciseName,
                        nextSetNumber = nextSet,
                        totalSets = totalSets,
                        soundEnabled = sound,
                        vibrationEnabled = vibrate,
                        ttsEnabled = tts
                    )
                )
            }
            ACTION_TOGGLE_PAUSE -> togglePause()
            ACTION_ADJUST_SECONDS -> {
                val delta = intent.getIntExtra(EXTRA_DELTA_SECONDS, 0)
                adjustSeconds(delta)
            }
            ACTION_SKIP -> skipTimer()
            ACTION_STOP -> stopTimerAndSelf()
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startTimer(state: TimerUiState) {
        currentState = state
        lastAnnouncedSecond = state.remainingSeconds
        targetEndElapsedMs = SystemClock.elapsedRealtime() + state.totalSeconds * 1000L
        pausedRemainingMs = state.totalSeconds * 1000L

        acquireWakeLock(state.totalSeconds * 1000L + 5_000L)
        WorkoutTimerEngine.updateState(currentState)
        startForeground(NOTIFICATION_ID, buildNotification(currentState))
        runCountdownLoop()
    }

    private fun togglePause() {
        if (currentState.phase == TimerPhase.IDLE || currentState.phase == TimerPhase.COMPLETED) return
        if (currentState.isPaused) {
            targetEndElapsedMs = SystemClock.elapsedRealtime() + pausedRemainingMs
            currentState = currentState.copy(isPaused = false)
            acquireWakeLock(pausedRemainingMs + 5_000L)
            WorkoutTimerEngine.updateState(currentState)
            updateNotification(currentState)
            runCountdownLoop()
        } else {
            timerJob?.cancel()
            pausedRemainingMs = (targetEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            val remainingSec = ceil(pausedRemainingMs / 1000.0).toInt()
            currentState = currentState.copy(isPaused = true, remainingSeconds = remainingSec)
            releaseWakeLock()
            WorkoutTimerEngine.updateState(currentState)
            updateNotification(currentState)
        }
    }

    private fun adjustSeconds(deltaSec: Int) {
        if (currentState.phase == TimerPhase.IDLE || currentState.phase == TimerPhase.COMPLETED) return
        val deltaMs = deltaSec * 1000L
        if (currentState.isPaused) {
            pausedRemainingMs = (pausedRemainingMs + deltaMs).coerceAtLeast(1000L)
            val newRem = ceil(pausedRemainingMs / 1000.0).toInt()
            val newTotal = maxOf(currentState.totalSeconds, newRem)
            currentState = currentState.copy(remainingSeconds = newRem, totalSeconds = newTotal)
        } else {
            targetEndElapsedMs = (targetEndElapsedMs + deltaMs).coerceAtLeast(SystemClock.elapsedRealtime() + 1000L)
            val newRem = ceil((targetEndElapsedMs - SystemClock.elapsedRealtime()) / 1000.0).toInt()
            val newTotal = maxOf(currentState.totalSeconds, newRem)
            currentState = currentState.copy(remainingSeconds = newRem, totalSeconds = newTotal)
        }
        WorkoutTimerEngine.updateState(currentState)
        updateNotification(currentState)
    }

    private fun skipTimer() {
        timerJob?.cancel()
        releaseWakeLock()
        val wasHold = currentState.phase == TimerPhase.WORK_HOLD
        val finishedState = currentState.copy(phase = TimerPhase.IDLE, remainingSeconds = 0, isPaused = false)
        currentState = finishedState
        WorkoutTimerEngine.updateState(finishedState)
        if (wasHold) {
            WorkoutTimerEngine.emitEvent(TimerEvent.HoldCompleted(finishedState.exerciseName))
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopTimerAndSelf() {
        timerJob?.cancel()
        releaseWakeLock()
        WorkoutTimerEngine.reset()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun runCountdownLoop() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (!currentState.isPaused && (currentState.phase == TimerPhase.REST || currentState.phase == TimerPhase.WORK_HOLD)) {
                val remainingMs = targetEndElapsedMs - SystemClock.elapsedRealtime()
                if (remainingMs <= 0L) {
                    handleTimerFinished()
                    break
                }
                val remainingSec = ceil(remainingMs / 1000.0).toInt().coerceAtLeast(0)
                if (remainingSec != lastAnnouncedSecond) {
                    lastAnnouncedSecond = remainingSec
                    currentState = currentState.copy(
                        remainingSeconds = remainingSec,
                        tickSequence = currentState.tickSequence + 1L
                    )
                    WorkoutTimerEngine.updateState(currentState)
                    updateNotification(currentState)

                    if (remainingSec in 1..10) {
                        feedbackManager?.playUrgentTick(
                            vibrationEnabled = currentState.vibrationEnabled,
                            soundEnabled = currentState.soundEnabled,
                            remainingSeconds = remainingSec
                        )
                        WorkoutTimerEngine.emitEvent(TimerEvent.UrgentSecondTick)
                    }
                }
                delay(150L)
            }
        }
    }

    private fun handleTimerFinished() {
        releaseWakeLock()
        val phaseFinished = currentState.phase
        val nextEx = currentState.nextExerciseName.ifBlank { currentState.exerciseName }
        val nextSet = currentState.nextSetNumber

        val announcement = if (phaseFinished == TimerPhase.REST) {
            "Dinlenme bitti, sıradaki: $nextEx, $nextSet. set."
        } else {
            "Süre doldu! ${currentState.exerciseName} seti tamamlandı."
        }

        feedbackManager?.playCompletion(
            vibrationEnabled = currentState.vibrationEnabled,
            soundEnabled = currentState.soundEnabled,
            ttsEnabled = currentState.ttsEnabled,
            announcementText = announcement
        )

        val completedState = currentState.copy(
            phase = TimerPhase.COMPLETED,
            remainingSeconds = 0,
            isPaused = false,
            tickSequence = currentState.tickSequence + 1L
        )
        currentState = completedState
        WorkoutTimerEngine.updateState(completedState)

        if (phaseFinished == TimerPhase.REST) {
            WorkoutTimerEngine.emitEvent(TimerEvent.RestCompleted(nextEx, nextSet))
        } else {
            WorkoutTimerEngine.emitEvent(TimerEvent.HoldCompleted(currentState.exerciseName))
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        // Kısa bir süre COMPLETED durumunda bırakıp TTS'in bitmesini bekle
        scope.launch {
            delay(2800L)
            stopSelf()
        }
    }

    private fun buildNotification(state: TimerUiState): Notification {
        val phaseLabel = when (state.phase) {
            TimerPhase.REST -> "Dinlenme"
            TimerPhase.WORK_HOLD -> "Tutuş Süresi"
            TimerPhase.COMPLETED -> "Tamamlandı"
            TimerPhase.IDLE -> "Hazır"
        }
        val mm = state.remainingSeconds / 60
        val ss = state.remainingSeconds % 60
        val formatted = String.format("%02d:%02d", mm, ss)
        val contentText = if (state.phase == TimerPhase.REST) {
            "Sıradaki: ${state.nextExerciseName} (${state.nextSetNumber}. set)"
        } else {
            state.exerciseName
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val contentPendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                0,
                it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        val pauseLabel = if (state.isPaused) "Devam" else "Duraklat"
        val pauseIntent = servicePendingIntent(ACTION_TOGGLE_PAUSE, 101)
        val skipIntent = servicePendingIntent(ACTION_SKIP, 102)
        val plus10Intent = PendingIntent.getService(
            this,
            103,
            Intent(this, WorkoutTimerService::class.java).apply {
                action = ACTION_ADJUST_SECONDS
                putExtra(EXTRA_DELTA_SECONDS, 10)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("$phaseLabel • $formatted")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setProgress(state.totalSeconds.coerceAtLeast(1), state.totalSeconds - state.remainingSeconds, false)
            .apply {
                if (contentPendingIntent != null) setContentIntent(contentPendingIntent)
            }
            .addAction(0, pauseLabel, pauseIntent)
            .addAction(0, "+10 sn", plus10Intent)
            .addAction(0, "Atla", skipIntent)
            .build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, WorkoutTimerService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun updateNotification(state: TimerUiState) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(NOTIFICATION_ID, buildNotification(state))
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Antrenman Zamanlayıcısı",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Dinlenme ve hold süresi geri sayım bildirimi"
            setShowBadge(false)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun acquireWakeLock(timeoutMs: Long) {
        try {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "antrenmanim:timer_wakelock")
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(timeoutMs.coerceIn(5_000L, 10 * 60_000L))
            }
        } catch (_: Throwable) {
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Throwable) {
        }
    }

    override fun onDestroy() {
        timerJob?.cancel()
        releaseWakeLock()
        feedbackManager?.release()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "antrenmanim_timer_channel"
        const val NOTIFICATION_ID = 4201

        const val ACTION_START_REST = "com.antrenmanim.timer.START_REST"
        const val ACTION_START_HOLD = "com.antrenmanim.timer.START_HOLD"
        const val ACTION_TOGGLE_PAUSE = "com.antrenmanim.timer.TOGGLE_PAUSE"
        const val ACTION_ADJUST_SECONDS = "com.antrenmanim.timer.ADJUST_SECONDS"
        const val ACTION_SKIP = "com.antrenmanim.timer.SKIP"
        const val ACTION_STOP = "com.antrenmanim.timer.STOP"

        const val EXTRA_SECONDS = "extra_seconds"
        const val EXTRA_DELTA_SECONDS = "extra_delta_seconds"
        const val EXTRA_EXERCISE_NAME = "extra_exercise_name"
        const val EXTRA_NEXT_EXERCISE_NAME = "extra_next_exercise_name"
        const val EXTRA_NEXT_SET = "extra_next_set"
        const val EXTRA_TOTAL_SETS = "extra_total_sets"
        const val EXTRA_SOUND = "extra_sound"
        const val EXTRA_VIBRATE = "extra_vibrate"
        const val EXTRA_TTS = "extra_tts"

        fun startRest(
            context: Context,
            seconds: Int,
            exerciseName: String,
            nextExerciseName: String,
            nextSetNumber: Int,
            totalSets: Int,
            soundEnabled: Boolean,
            vibrationEnabled: Boolean,
            ttsEnabled: Boolean
        ) {
            val intent = Intent(context, WorkoutTimerService::class.java).apply {
                action = ACTION_START_REST
                putExtra(EXTRA_SECONDS, seconds)
                putExtra(EXTRA_EXERCISE_NAME, exerciseName)
                putExtra(EXTRA_NEXT_EXERCISE_NAME, nextExerciseName)
                putExtra(EXTRA_NEXT_SET, nextSetNumber)
                putExtra(EXTRA_TOTAL_SETS, totalSets)
                putExtra(EXTRA_SOUND, soundEnabled)
                putExtra(EXTRA_VIBRATE, vibrationEnabled)
                putExtra(EXTRA_TTS, ttsEnabled)
            }
            context.startForegroundService(intent)
        }

        fun startHold(
            context: Context,
            seconds: Int,
            exerciseName: String,
            setNumber: Int,
            totalSets: Int,
            soundEnabled: Boolean,
            vibrationEnabled: Boolean,
            ttsEnabled: Boolean
        ) {
            val intent = Intent(context, WorkoutTimerService::class.java).apply {
                action = ACTION_START_HOLD
                putExtra(EXTRA_SECONDS, seconds)
                putExtra(EXTRA_EXERCISE_NAME, exerciseName)
                putExtra(EXTRA_NEXT_SET, setNumber)
                putExtra(EXTRA_TOTAL_SETS, totalSets)
                putExtra(EXTRA_SOUND, soundEnabled)
                putExtra(EXTRA_VIBRATE, vibrationEnabled)
                putExtra(EXTRA_TTS, ttsEnabled)
            }
            context.startForegroundService(intent)
        }

        fun togglePause(context: Context) {
            context.startService(Intent(context, WorkoutTimerService::class.java).apply { action = ACTION_TOGGLE_PAUSE })
        }

        fun adjustSeconds(context: Context, deltaSeconds: Int) {
            context.startService(
                Intent(context, WorkoutTimerService::class.java).apply {
                    action = ACTION_ADJUST_SECONDS
                    putExtra(EXTRA_DELTA_SECONDS, deltaSeconds)
                }
            )
        }

        fun skip(context: Context) {
            context.startService(Intent(context, WorkoutTimerService::class.java).apply { action = ACTION_SKIP })
        }

        fun stop(context: Context) {
            context.startService(Intent(context, WorkoutTimerService::class.java).apply { action = ACTION_STOP })
        }
    }
}
