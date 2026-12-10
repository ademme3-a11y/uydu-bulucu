package com.uydubulucu.app

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Uyduya kilitlenince titreşim ve bip sesi verir. */
class Feedback(context: Context) {

    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    private val tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 90)
    } catch (e: RuntimeException) {
        null
    }

    fun lock(sound: Boolean, vibrate: Boolean) {
        if (vibrate) {
            val v = vibrator
            if (v != null && v.hasVibrator()) {
                v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 70, 60, 160), -1))
            }
        }
        if (sound) {
            tone?.startTone(ToneGenerator.TONE_PROP_ACK, 300)
        }
    }

    fun release() {
        tone?.release()
    }
}
