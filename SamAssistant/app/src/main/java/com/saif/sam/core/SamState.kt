package com.saif.sam.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

enum class AssistantStatus(val label: String) {
    OFF("Offline"),
    SLEEPING("Sleeping · say \"Hey Sam\""),
    WAKING("I'm here"),
    LISTENING("Listening…"),
    THINKING("Thinking…"),
    SPEAKING("Speaking…"),
    WORKING("Working on it…"),
}

data class ChatLine(
    val fromUser: Boolean,
    val text: String,
    val mood: Mood = Mood.NORMAL,
    val time: Long = System.currentTimeMillis(),
)

/** Process-wide live state shared between the background service and the UI. */
object SamState {
    private val _status = MutableStateFlow(AssistantStatus.OFF)
    val status: StateFlow<AssistantStatus> = _status

    private val _mood = MutableStateFlow(Mood.NORMAL)
    val mood: StateFlow<Mood> = _mood

    private val _rms = MutableStateFlow(0f)
    val rms: StateFlow<Float> = _rms

    private val _partial = MutableStateFlow("")
    val partial: StateFlow<String> = _partial

    private val _chat = MutableStateFlow<List<ChatLine>>(emptyList())
    val chat: StateFlow<List<ChatLine>> = _chat

    /** Your last spoken command: stays on screen until the next one. */
    private val _lastCommand = MutableStateFlow("")
    val lastCommand: StateFlow<String> = _lastCommand
    private val _lastReply = MutableStateFlow("")
    val lastReply: StateFlow<String> = _lastReply
    private val _appForeground = MutableStateFlow(false)
    val appForeground: StateFlow<Boolean> = _appForeground
    fun setAppForeground(v: Boolean) { _appForeground.value = v }

    fun setLastCommand(t: String) { _lastCommand.value = t }
    fun setLastReply(t: String) { _lastReply.value = t }

    /** Bumped when SAM starts doing something on screen, so the overlay steps aside at once. */
    private val _actionTick = MutableStateFlow(0)
    val actionTick: StateFlow<Int> = _actionTick
    fun actionStarted() { _actionTick.value++ }

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running

    fun setStatus(s: AssistantStatus) { _status.value = s }
    fun setMood(m: Mood) { _mood.value = m }
    fun setRms(v: Float) { _rms.value = v }
    fun setPartial(p: String) { _partial.value = p }
    fun setRunning(r: Boolean) { _running.value = r; if (!r) _status.value = AssistantStatus.OFF }

    fun addLine(line: ChatLine) {
        if (line.fromUser) _lastCommand.value = line.text else _lastReply.value = line.text
        _chat.update { (it + line).takeLast(80) }
    }

    fun clearChat() { _chat.value = emptyList() }
}
