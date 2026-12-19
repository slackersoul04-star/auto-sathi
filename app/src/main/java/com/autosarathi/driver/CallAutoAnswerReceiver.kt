package com.autosarathi.driver

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

class CallAutoAnswerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val prefs = context.getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
        val isDrivingMode = prefs.getBoolean("driving_mode", false)
        if (!isDrivingMode) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)

        if (state == TelephonyManager.EXTRA_STATE_RINGING) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS)
                == PackageManager.PERMISSION_GRANTED
            ) {
                Handler(Looper.getMainLooper()).postDelayed({
                    try {
                        val telecomManager =
                            context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
                        @Suppress("DEPRECATION")
                        telecomManager.acceptRingingCall()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }, 2500)
            }
        } else if (state == TelephonyManager.EXTRA_STATE_OFFHOOK) {
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    val audioManager =
                        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    audioManager.mode = AudioManager.MODE_IN_CALL
                    audioManager.isSpeakerphoneOn = true
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }, 800)
        }
    }
}
