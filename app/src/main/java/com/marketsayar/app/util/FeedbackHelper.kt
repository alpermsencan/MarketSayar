package com.marketsayar.app.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.text.NumberFormat
import java.util.Locale

object FeedbackHelper {

    fun triggerScanSuccess(context: Context, playSound: Boolean) {
        vibrateShort(context)
        if (playSound) {
            try {
                val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
                tone.startTone(ToneGenerator.TONE_PROP_ACK, 90)
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    tone.release()
                }, 150L)
            } catch (_: Exception) {
                // Ignore audio errors on devices in restricted audio states
            }
        }
    }

    private fun vibrateShort(context: Context) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(55L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(55L)
            }
        } catch (_: Exception) {
            // Ignore vibration failures
        }
    }
}

object CurrencyFormatter {
    private val trLocale = Locale("tr", "TR")
    private val numberFormat = NumberFormat.getNumberInstance(trLocale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

    private val weightFormat = NumberFormat.getNumberInstance(trLocale).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 2
    }

    fun formatTl(amount: Double): String = "₺${numberFormat.format(amount)}"

    fun formatWeight(weightKg: Double): String {
        return if (weightKg < 1.0) {
            val grams = Math.round(weightKg * 1000.0).toInt()
            "$grams g"
        } else {
            "${weightFormat.format(weightKg)} kg"
        }
    }
}
