package com.saif.sam.core

import androidx.compose.ui.graphics.Color

enum class Mood(
    val label: String,
    val emoji: String,
    val pitch: Float,
    val rate: Float,
    val primary: Color,
    val secondary: Color,
) {
    NORMAL("Normal", "🙂", 1.0f, 1.0f, Color(0xFF00C97B), Color(0xFF6BFFC8)),
    HAPPY("Happy", "😄", 1.12f, 1.08f, Color(0xFFFFB84D), Color(0xFFFFE66D)),
    EXCITED("Excited", "🤩", 1.18f, 1.15f, Color(0xFFFF5CA8), Color(0xFFFFC75C)),
    SHY("Shy", "😊", 1.15f, 0.9f, Color(0xFFFF8FB8), Color(0xFFFFC2D9)),
    SAD("Sad", "😢", 0.88f, 0.82f, Color(0xFF4D7CFF), Color(0xFF8FB4FF)),
    ANGRY("Angry", "😠", 0.92f, 1.12f, Color(0xFFFF3B3B), Color(0xFFFF8A3B)),
    CARING("Caring", "🥰", 1.04f, 0.92f, Color(0xFF14B8A6), Color(0xFF99F6E4));

    companion object {
        fun parse(s: String?): Mood =
            entries.firstOrNull { it.name.equals(s?.trim(), ignoreCase = true) } ?: NORMAL
    }
}
