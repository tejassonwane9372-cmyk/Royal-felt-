package com.example.game

import android.media.AudioManager
import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

enum class FeedbackCue {
    CARD_TAP,
    DEAL,
    ACTION,
    TICK,
    WIN,
    LOSS
}

/**
 * Zero-permission tactile haptics + subtle synthesized table audio cues
 * powered by Android's native View haptics and ToneGenerator.
 */
class GameFeedback(
    private val view: View,
    private val enabledProvider: () -> Boolean
) {
    private var toneGenerator: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 30)
    } catch (_: Throwable) {
        null
    }

    fun play(cue: FeedbackCue) {
        if (!enabledProvider()) return
        try {
            val haptic = when (cue) {
                FeedbackCue.CARD_TAP, FeedbackCue.TICK -> HapticFeedbackConstants.CLOCK_TICK
                FeedbackCue.DEAL, FeedbackCue.ACTION -> HapticFeedbackConstants.CONTEXT_CLICK
                FeedbackCue.WIN -> HapticFeedbackConstants.CONFIRM
                FeedbackCue.LOSS -> HapticFeedbackConstants.REJECT
            }
            view.performHapticFeedback(haptic)
        } catch (_: Throwable) {
            // Gracefully ignore on devices/APIs without constant support
        }
        try {
            val tg = toneGenerator ?: return
            when (cue) {
                FeedbackCue.CARD_TAP -> tg.startTone(ToneGenerator.TONE_PROP_BEEP, 28)
                FeedbackCue.DEAL -> tg.startTone(ToneGenerator.TONE_PROP_ACK, 55)
                FeedbackCue.ACTION -> tg.startTone(ToneGenerator.TONE_PROP_BEEP, 40)
                FeedbackCue.TICK -> tg.startTone(ToneGenerator.TONE_SUP_PIP, 35)
                FeedbackCue.WIN -> tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 160)
                FeedbackCue.LOSS -> tg.startTone(ToneGenerator.TONE_PROP_NACK, 150)
            }
        } catch (_: Throwable) {
            // Ignore audio hardware failures
        }
    }

    fun release() {
        try {
            toneGenerator?.release()
        } catch (_: Throwable) {
        } finally {
            toneGenerator = null
        }
    }
}

@Composable
fun rememberGameFeedback(enabled: Boolean): GameFeedback {
    val view = LocalView.current
    val enabledRef = remember { booleanArrayOf(enabled) }
    enabledRef[0] = enabled
    val feedback = remember(view) { GameFeedback(view) { enabledRef[0] } }
    DisposableEffect(feedback) {
        onDispose { feedback.release() }
    }
    return feedback
}
