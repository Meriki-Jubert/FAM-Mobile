package com.example.focus

import com.example.data.network.FocusSessionDTO
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed class FocusSyncEvent {
    data class SessionUpdated(val session: FocusSessionDTO?) : FocusSyncEvent()
    data class RefreshRequested(val notice: String? = null) : FocusSyncEvent()
    data object SessionExpired : FocusSyncEvent()
}

/**
 * Lightweight in-process event bus so actions tapped on the Focus ongoing/check-in
 * notification immediately update the Compose UI when open.
 */
object FocusSyncBus {
    private val _events = MutableSharedFlow<FocusSyncEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<FocusSyncEvent> = _events.asSharedFlow()

    fun emit(event: FocusSyncEvent) {
        _events.tryEmit(event)
    }
}
