package com.maty.alarma.alarm

import com.maty.alarma.data.Alarm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface RingState {
    data object Idle : RingState
    data class Ringing(val alarm: Alarm, val repeatCount: Int, val wakeCheck: Boolean, val test: Boolean) : RingState
    data class Waiting(val alarm: Alarm, val at: Long, val snoozed: Boolean) : RingState
}

/** Estado compartido entre el servicio que hace sonar la alarma y la pantalla completa. */
object RingingState {
    private val _state = MutableStateFlow<RingState>(RingState.Idle)
    val state: StateFlow<RingState> = _state.asStateFlow()
    fun set(value: RingState) {
        _state.value = value
    }
}
