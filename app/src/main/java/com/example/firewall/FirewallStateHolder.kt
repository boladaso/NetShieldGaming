package com.example.firewall

import com.example.data.FirewallLogEntry
import com.example.data.FirewallRuntimeState
import com.example.data.LogLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

object FirewallStateHolder {
    private val logCounter = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val _runtimeState = MutableStateFlow(FirewallRuntimeState())
    val runtimeState: StateFlow<FirewallRuntimeState> = _runtimeState.asStateFlow()

    private val _logs = MutableStateFlow<List<FirewallLogEntry>>(emptyList())
    val logs: StateFlow<List<FirewallLogEntry>> = _logs.asStateFlow()

    fun updateState(transform: (FirewallRuntimeState) -> FirewallRuntimeState) {
        _runtimeState.update(transform)
    }

    fun currentTimeLabel(): String = synchronized(timeFormat) { timeFormat.format(Date()) }

    fun log(level: LogLevel, source: String, message: String) {
        val entry = FirewallLogEntry(
            id = logCounter.getAndIncrement(),
            timestamp = currentTimeLabel(),
            level = level,
            source = source,
            message = message
        )
        _logs.update { current ->
            (listOf(entry) + current).take(300)
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }
}
