package com.wearfit.app.ui

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal fun remainingThinkingMs(elapsedMs: Long) = (850L - elapsedMs).coerceAtLeast(0L)

// Keep frame updates local to the active bubble, independent of its composition lifetime.
class CoachReveal(val messageId: Long) {
    private val end = MutableStateFlow(0)
    val visibleEnd = end.asStateFlow()

    internal suspend fun play(text: String) {
        var index = 0
        while (index < text.length) {
            var pause = false
            for (step in 1..3) {
                index += Character.charCount(text.codePointAt(index))
                pause = text[index - 1] in ".!?\n"
                if (pause || index == text.length) break
            }
            end.value = index
            if (index < text.length) delay(if (pause) 78L else 18L)
        }
    }
}
