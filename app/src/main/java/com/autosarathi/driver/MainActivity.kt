package com.autosarathi.driver

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.google.android.material.switchmaterial.SwitchMaterial
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var udharoContainer: LinearLayout
    private lateinit var morningStatusText: TextView

    private fun getRequiredPermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.MODIFY_AUDIO_SETTINGS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.READ_MEDIA_AUDIO)
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            list.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        return list.toTypedArray()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#121212"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 56, 44, 56)
        }

        val title = TextView(this).apply {
            text = "AUTO SATHI"
            textSize = 28f
            setTextColor(Color.parseColor("#FFC107"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 32)
        }

        // 1. Driving Mode
        val drivingSwitch = SwitchMaterial(this).apply {
            text = "Driving Mode (Auto-Answer + Speaker)"
            textSize = 17f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("driving_mode", false)
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.parseColor("#1E1E1E"))
        }

        val statusText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, 10, 0, 28)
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

        // 2. Folk & Devotional Music
        val musicSwitch = SwitchMaterial(this).apply {
            text = "Auto-Play Folk & Bhajan on Bluetooth"
            textSize = 17f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("auto_bluetooth_music", true)
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.parseColor("#1E1E1E"))
        }

        musicSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("auto_bluetooth_music", isChecked).apply()
        }

        val songCountText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#A5D6A7"))
            setPadding(0, 10, 0, 12)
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

        // 3. Morning First Trip & Live Status
        val morningHeader = TextView(this).apply {
            text = "MORNING FIRST TRIP & STATUS"
            textSize = 18f
            setTextColor(Color.parseColor("#FFC107"))
            setPadding(0, 44, 0, 10)
        }

        morningStatusText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(24, 20, 24, 20)
            setBackgroundColor(Color.parseColor("#1E1E1E"))
        }

        val setMorningBtn = Button(this).apply {
            text = "Set Morning First Trip Time"
            setBackgroundColor(Color.parseColor("#29B6F6"))
            setTextColor(Color.BLACK)
        }

        val shareStatusBtn = Button(this).apply {
            text = "Share Current Moving Location"
            setBackgroundColor(Color.parseColor("#2C2C2C"))
            setTextColor(Color.WHITE)
        }

        setMorningBtn.setOnClickListener {
            showMorningTripDialog()
        }

        shareStatusBtn.setOnClickListener {
            shareCurrentLocationStatus()
        }

        // 4. Pay Later (Udharo) Ledger
        val udharoHeader = TextView(this).apply {
            text = "PAY LATER (UDHARO) LEDGER"
            textSize = 18f
            setTextColor(Color.parseColor("#FFC107"))
            setPadding(0, 44, 0, 14)
        }

        val addUdharoBtn = Button(this).apply {
            text = "+ Add Pay Later Passenger (24h Reminder)"
            setBackgroundColor(Color.parseColor("#FF7043"))
            setTextColor(Color.WHITE)
        }

        udharoContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 16, 0, 0)
        }

        addUdharoBtn.setOnClickListener {
            showAddUdharoDialog()
        }

        root.addView(title)
        root.addView(drivingSwitch)
        root.addView(statusText)
        root.addView(musicSwitch)
        root.addView(songCountText)
        root.addView(playPauseBtn)
        root.addView(nextBtn)
        root.addView(morningHeader)
        root.addView(morningStatusText)
        root.addView(setMorningBtn)
        root.addView(shareStatusBtn)
        root.addView(udharoHeader)
        root.addView(addUdharoBtn)
        root.addView(udharoContainer)

        scrollView.addView(root)
        setContentView(scrollView)

        requestAllPermissions()
        refreshSongs()
        updateMorningStatusDisplay()
        renderUdharoList()
    }

    private fun updateMorningStatusDisplay() {
        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
        val time = prefs.getString("morning_trip_time", "Not set")
        val route = prefs.getString("morning_trip_route", "No route set")
        morningStatusText.text = "First Trip: $time\nRoute: $route\n(Auto voice alarm rings 20 mins early)"
    }

    private fun showMorningTripDialog() {
        val routeInput = EditText(this).apply {
            hint = "Morning Route / First Stop (e.g., Mahendranagar Buspark)"
        }

        AlertDialog.Builder(this)
            .setTitle("Morning First Trip")
            .setView(routeInput)
            .setPositiveButton("Pick Exact Time") { _, _ ->
                val route = routeInput.text.toString().trim().ifEmpty { "First Morning Pickup" }
                TimePickerDialog(this, { _, hourOfDay, minute ->
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, hourOfDay)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                    }
                    val formattedTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(cal.time)
                    val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
                    prefs.edit()
                        .putString("morning_trip_time", formattedTime)
                        .putString("morning_trip_route", route)
                        .apply()

                    // Schedule voice alarm 20 minutes before trip
                    val alarmCal = (cal.clone() as Calendar).apply {
                        add(Calendar.MINUTE, -20)
                        if (before(Calendar.getInstance())) {
                            add(Calendar.DAY_OF_YEAR, 1)
                        }
                    }

                    val intent = Intent(this, MorningAlarmReceiver::class.java).apply {
                        putExtra("route", route)
                        putExtra("trip_time", formattedTime)
                    }
                    val pendingIntent = PendingIntent.getBroadcast(
                        this, 777, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        alarmCal.timeInMillis,
                        pendingIntent
                    )

                    updateMorningStatusDisplay()
                    Toast.makeText(this, "Morning alarm set 20 mins before $formattedTime", Toast.LENGTH_LONG).show()
                }, 6, 30, false).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    @SuppressLint("MissingPermission")
    private fun shareCurrentLocationStatus() {
        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
        val route = prefs.getString("morning_trip_route", "your pickup point")
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val loc = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)

        val mapLink = if (loc != null) {
            "https://openstreetmap.org{loc.latitude}&mlon=${loc.longitude}#map=17/${loc.latitude}/${loc.longitude}"
        } else {
            "GPS starting up..."
        }

        val message = "Auto Sathi Update: I am on time and moving toward $route. Live location: $mapLink"
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        startActivity(Intent.createChooser(shareIntent, "Share Auto Location"))
    }

    private fun showAddUdharoDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }

        val nameInput = EditText(this).apply {
            hint = "Passenger Name (e.g., Ramesh)"
        }
        val amountInput = EditText(this).apply {
            hint = "Amount in Rs. (e.g., 150)"
            inputType = InputType.TYPE_CLASS_NUMBER
        }

        layout.addView(nameInput)
        layout.addView(amountInput)

        AlertDialog.Builder(this)
            .setTitle("Save Pay Later (Udharo)")
            .setView(layout)
            .setPositiveButton("Save & Remind in 24h") { _, _ ->
                val name = nameInput.text.toString().trim()
                val amount = amountInput.text.toString().trim()
                if (name.isNotEmpty() && amount.isNotEmpty()) {
                    saveUdharoEntry(name, amount)
                } else {
                    Toast.makeText(this, "Enter both name and amount", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun saveUdharoEntry(name: String, amount: String) {
        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
        val array = JSONArray(prefs.getString("udharo_list", "[]"))
        val id = UUID.randomUUID().toString()
        val timeStr = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())

        val obj = JSONObject().apply {
            put("id", id)
            put("name", name)
            put("amount", amount)
            put("time", timeStr)
            put("paid", false)
        }
        array.put(obj)
        prefs.edit().putString("udharo_list", array.toString()).apply()

        val data = Data.Builder()
            .putString("entry_id", id)
            .putString("name", name)
            .putString("amount", amount)
            .build()

        val reminderWork = OneTimeWorkRequestBuilder<UdharoReminderWorker>()
            .setInitialDelay(24, TimeUnit.HOURS)
            .setInputData(data)
            .build()

        WorkManager.getInstance(this).enqueue(reminderWork)
        Toast.makeText(this, "Saved! Reminder set for 24 hours.", Toast.LENGTH_SHORT).show()
        renderUdharoList()
    }

    private fun renderUdharoList() {
        udharoContainer.removeAllViews()
        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
        val array = JSONArray(prefs.getString("udharo_list", "[]"))
        var unpaidCount = 0

        for (i in array.length() - 1 downTo 0) {
            val obj = array.getJSONObject(i)
            if (obj.optBoolean("paid", false)) continue
            unpaidCount++

            val entryId = obj.optString("id")
            val name = obj.optString("name")
            val amount = obj.optString("amount")
            val time = obj.optString("time")

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setBackgroundColor(Color.parseColor("#1E1E1E"))
                setPadding(24, 20, 24, 20)
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                params.setMargins(0, 0, 0, 14)
                layoutParams = params
            }

            val info = TextView(this).apply {
                text = "$name — Rs. $amount\nSaved: $time"
                setTextColor(Color.WHITE)
                textSize = 15f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val paidBtn = Button(this).apply {
                text = "Paid ✅"
                setBackgroundColor(Color.parseColor("#4CAF50"))
                setTextColor(Color.WHITE)
                setOnClickListener {
                    markUdharoPaid(entryId)
                }
            }

            card.addView(info)
            card.addView(paidBtn)
            udharoContainer.addView(card)
        }

        if (unpaidCount == 0) {
            val empty = TextView(this).apply {
                text = "No pending Pay Later entries."
                setTextColor(Color.GRAY)
                textSize = 14f
            }
            udharoContainer.addView(empty)
        }
    }

    private fun markUdharoPaid(entryId: String) {
        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
        val array = JSONArray(prefs.getString("udharo_list", "[]"))
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            if (obj.optString("id") == entryId) {
                obj.put("paid", true)
                break
            }
        }
        prefs.edit().putString("udharo_list", array.toString()).apply()
        renderUdharoList()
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
