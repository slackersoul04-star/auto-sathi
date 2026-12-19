package com.autosarathi.driver

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.switchmaterial.SwitchMaterial

class MainActivity : AppCompatActivity() {

    private val permissions = arrayOf(
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.ANSWER_PHONE_CALLS,
        Manifest.permission.MODIFY_AUDIO_SETTINGS
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
            setBackgroundColor(Color.parseColor("#121212"))
        }

        val title = TextView(this).apply {
            text = "AUTO SATHI"
            textSize = 28f
            setTextColor(Color.parseColor("#FFC107"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }

        val statusText = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.LTGRAY)
            setPadding(0, 16, 0, 0)
        }

        val drivingSwitch = SwitchMaterial(this).apply {
            text = "Driving Mode (Auto-Answer + Speaker)"
            textSize = 20f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("driving_mode", false)
            setPadding(24, 32, 24, 32)
            setBackgroundColor(Color.parseColor("#1E1E1E"))
        }

        fun updateStatus(enabled: Boolean) {
            statusText.text = if (enabled) {
                "ACTIVE: Calls answer automatically in 2.5s on loudspeaker."
            } else {
                "OFF: Normal phone call behavior."
            }
        }

        updateStatus(drivingSwitch.isChecked)

        drivingSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("driving_mode", isChecked).apply()
            updateStatus(isChecked)
            if (isChecked) requestCallPermissions()
        }

        root.addView(title)
        root.addView(drivingSwitch)
        root.addView(statusText)
        setContentView(root)

        requestCallPermissions()
    }

    private fun requestCallPermissions() {
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), 101)
        }
    }
}
