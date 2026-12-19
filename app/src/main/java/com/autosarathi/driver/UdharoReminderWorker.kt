package com.autosarathi.driver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONArray
import java.util.Locale

class UdharoReminderWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : Worker(context, workerParams) {

    override fun doWork(): Result {
        val entryId = inputData.getString("entry_id") ?: return Result.success()
        val name = inputData.getString("name") ?: "Passenger"
        val amount = inputData.getString("amount") ?: "0"

        // Check if already marked paid
        val prefs = context.getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
        val raw = prefs.getString("udharo_list", "[]") ?: "[]"
        val array = JSONArray(raw)
        var stillUnpaid = false
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            if (obj.optString("id") == entryId && !obj.optBoolean("paid", false)) {
                stillUnpaid = true
                break
            }
        }
        if (!stillUnpaid) return Result.success()

        showNotification(name, amount)
        speakReminder(name, amount)
        return Result.success()
    }

    private fun showNotification(name: String, amount: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "udharo_reminders"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Pay Later Reminders",
                NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Pay Later Reminder (24h)")
            .setContentText("$name owes Rs. $amount from yesterday")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        manager.notify(System.currentTimeMillis().toInt(), notification)
    }

    private fun speakReminder(name: String, amount: String) {
        var tts: TextToSpeech? = null
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                tts?.speak(
                    "Auto Sathi reminder. $name owes $amount rupees from yesterday.",
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "udharo_tts"
                )
            }
        }
    }
}
