package com.autosarathi.driver

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.switchmaterial.SwitchMaterial

class MainActivity : AppCompatActivity() {

    private fun getRequiredPermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.MODIFY_AUDIO_SETTINGS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            list.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        return list.toTypedArray()
    }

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
            setPadding(0, 0, 0, 36)
        }

        val statusText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.LTGRAY)
            setPadding(0, 12, 0, 32)
        }

        val drivingSwitch = SwitchMaterial(this).apply {
            text = "Driving Mode (Auto-Answer + Speaker)"
            textSize = 18f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("driving_mode", false)
            setPadding(24, 28, 24, 28)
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
            if (isChecked) requestAllPermissions()
        }

        val musicSwitch = SwitchMaterial(this).apply {
            text = "Auto-Play Folk & Bhajan on Bluetooth"
            textSize = 18f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("auto_bluetooth_music", true)
            setPadding(24, 28, 24, 28)
            setBackgroundColor(Color.parseColor("#1E1E1E"))
        }

        musicSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("auto_bluetooth_music", isChecked).apply()
        }

        val songCountText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#A5D6A7"))
            setPadding(0, 12, 0, 16)
        }

        val playPauseBtn = Button(this).apply {
            text = "Play / Pause Folk & Devotional"
            setBackgroundColor(Color.parseColor("#FFC107"))
            setTextColor(Color.BLACK)
        }

        val nextBtn = Button(this).apply {
            text = "Next Song"
            setBackgroundColor(Color.parseColor("#2C2C2C"))
            setTextColor(Color.WHITE)
        }

        fun refreshSongs() {
            val songs = AutoMusicManager.loadSongs()
            songCountText.text = "Folder Music/AutoSathi: ${songs.size} songs ready"
        }

        playPauseBtn.setOnClickListener {
            refreshSongs()
            val playing = AutoMusicManager.togglePlayPause(this)
            playPauseBtn.text = if (playing) "Pause Music" else "Play Folk & Devotional"
        }

        nextBtn.setOnClickListener {
            AutoMusicManager.nextTrack(this)
            playPauseBtn.text = "Pause Music"
        }

        root.addView(title)
        root.addView(drivingSwitch)
        root.addView(statusText)
        root.addView(musicSwitch)
        root.addView(songCountText)
        root.addView(playPauseBtn)
        root.addView(nextBtn)
        setContentView(root)

        requestAllPermissions()
        refreshSongs()
    }

    private fun requestAllPermissions() {
        val missing = getRequiredPermissions().filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), 101)
        }
    }
}
