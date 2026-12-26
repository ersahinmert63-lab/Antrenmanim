package com.antrenmanim.timer

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TimerPhase {
    IDLE,
    WORK_HOLD,
    REST,
    COMPLETED
}

data class TimerUiState(
    val phase: TimerPhase = TimerPhase.IDLE,
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val isPaused: Boolean = false,
    val exerciseName: String = "",
    val nextExerciseName: String = "",
    val nextSetNumber: Int = 1,
    val totalSets: Int = 1,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val ttsEnabled: Boolean = true,
    val tickSequence: Long = 0L
) {
    val progress: Float
        get() = if (totalSeconds <= 0) 0f else (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)

    val isUrgentLast10Seconds: Boolean
        get() = phase != TimerPhase.IDLE && phase != TimerPhase.COMPLETED && !isPaused && remainingSeconds in 1..10
}

sealed interface TimerEvent {
    data class RestCompleted(val nextExerciseName: String, val nextSetNumber: Int) : TimerEvent
    data class HoldCompleted(val exerciseName: String) : TimerEvent
    data object UrgentSecondTick : TimerEvent
}

object WorkoutTimerEngine {
    private val _state = MutableStateFlow(TimerUiState())
    val state: StateFlow<TimerUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<TimerEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<TimerEvent> = _events.asSharedFlow()

    internal fun updateState(newState: TimerUiState) {
        _state.value = newState
    }

    internal fun emitEvent(event: TimerEvent) {
        _events.tryEmit(event)
    }

    internal fun reset() {
        _state.value = TimerUiState()
    }
}
