package com.autosarathi.driver

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BluetoothMusicReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
        val autoMusicEnabled = prefs.getBoolean("auto_bluetooth_music", true)
        if (!autoMusicEnabled) return

        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                AutoMusicManager.playNextOrStart(context)
            }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                AutoMusicManager.stop()
            }
        }
    }
}
