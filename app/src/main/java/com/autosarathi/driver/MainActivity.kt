package com.autosarathi.driver

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.switchmaterial.SwitchMaterial
import org.json.JSONObject
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var onlineStatusText: TextView
    private lateinit var earningsText: TextView
    private lateinit var queueHeader: TextView
    private lateinit var requestsContainer: LinearLayout
    private lateinit var activeRideCard: LinearLayout
    private lateinit var activeRideDetailsText: TextView
    private lateinit var verifyPinBtn: Button
    private lateinit var completeRideBtn: Button

    private var tts: TextToSpeech? = null
    private var lastAnnouncedRideId: String? = null
    private var activeRide: JSONObject? = null
    private var activeRideStage: String = "none"

    private val mainHandler = Handler(Looper.getMainLooper())
    private var pollRunnable: Runnable? = null
    private var gpsListener: LocationListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this) { if (it == TextToSpeech.SUCCESS) tts?.language = Locale("ne", "NP") }
        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)

        val scrollView = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#0F172A")) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 48)
        }

        val title = TextView(this).apply {
            text = "AUTO SATHI DRIVER"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FACC15"))
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "Bhimdatta Municipality • Brahmadev • Gaddachauki"
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 24)
        }

        val onlineSwitch = SwitchMaterial(this).apply {
            text = "GO ONLINE (Accept Rides)"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("driver_online", false)
            setPadding(28, 28, 28, 28)
            setBackgroundColor(Color.parseColor("#065F46"))
        }

        onlineStatusText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(28, 20, 28, 20)
            setBackgroundColor(Color.parseColor("#1E293B"))
        }

        earningsText = TextView(this).apply {
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#34D399"))
            setPadding(28, 20, 28, 20)
            setBackgroundColor(Color.parseColor("#1E293B"))
        }

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
            setPadding(0, 12, 0, 12)
        }

        val profileBtn = Button(this).apply {
            text = "Driver & Auto"
            setBackgroundColor(Color.parseColor("#334155"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val corridorBtn = Button(this).apply {
            text = "Route & Seats"
            setBackgroundColor(Color.parseColor("#0284C7"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        btnRow.addView(profileBtn)
        btnRow.addView(corridorBtn)

        // ACTIVE RIDE CARD
        activeRideCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1E3A8A"))
            setPadding(28, 28, 28, 28)
            visibility = View.GONE
        }

        activeRideDetailsText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 16)
        }

        val callPassengerBtn = Button(this).apply {
            text = "Call Passenger"
            setBackgroundColor(Color.parseColor("#2563EB"))
            setTextColor(Color.WHITE)
        }

        val navigateBtn = Button(this).apply {
            text = "Open Pickup/Drop on Map"
            setBackgroundColor(Color.parseColor("#0EA5E9"))
            setTextColor(Color.BLACK)
        }

        verifyPinBtn = Button(this).apply {
            text = "Enter 4-Digit PIN to Start Trip"
            setBackgroundColor(Color.parseColor("#FACC15"))
            setTextColor(Color.BLACK)
        }

        completeRideBtn = Button(this).apply {
            text = "Complete Trip & Collect Fare"
            setBackgroundColor(Color.parseColor("#16A34A"))
            setTextColor(Color.WHITE)
            visibility = View.GONE
        }

        activeRideCard.addView(activeRideDetailsText)
        activeRideCard.addView(callPassengerBtn)
        activeRideCard.addView(navigateBtn)
        activeRideCard.addView(verifyPinBtn)
        activeRideCard.addView(completeRideBtn)

        queueHeader = TextView(this).apply {
            text = "NEARBY PASSENGER REQUESTS"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FACC15"))
            setPadding(0, 24, 0, 12)
        }

        requestsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        fun refreshDashboard() {
            val dName = prefs.getString("driver_name", "New Driver")
            val autoNo = prefs.getString("auto_number", "Not Set")
            val route = prefs.getString("active_route", "All Bhimdatta Wards")
            val seats = prefs.getInt("available_seats", 3)
            earningsText.text = "Today: Rs. ${prefs.getInt("earned_today", 0)}  •  Trips: ${prefs.getInt("trips_today", 0)}"
            if (onlineSwitch.isChecked) {
                onlineSwitch.setBackgroundColor(Color.parseColor("#065F46"))
                onlineStatusText.text = "ONLINE • $dName ($autoNo)\nCorridor: $route | Seats: $seats"
            } else {
                onlineSwitch.setBackgroundColor(Color.parseColor("#334155"))
                onlineStatusText.text = "OFFLINE • Turn switch ON to receive bookings\nDriver: $dName ($autoNo)"
            }
        }

        onlineSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && prefs.getString("auto_number", "").isNullOrEmpty()) {
                onlineSwitch.isChecked = false
                Toast.makeText(this, "Set Driver & Auto Number first!", Toast.LENGTH_LONG).show()
                showDriverProfileDialog { refreshDashboard() }
                return@setOnCheckedChangeListener
            }
            prefs.edit().putBoolean("driver_online", isChecked).apply()
            refreshDashboard()
            if (isChecked) { requestPermissionsIfNeeded(); startDispatchEngine() } else stopDispatchEngine()
        }

        profileBtn.setOnClickListener { showDriverProfileDialog { refreshDashboard() } }
        corridorBtn.setOnClickListener { showRouteSeatsDialog { refreshDashboard() } }

        callPassengerBtn.setOnClickListener {
            val phone = activeRide?.optString("passenger_phone") ?: return@setOnClickListener
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
        }

        navigateBtn.setOnClickListener {
            val r = activeRide ?: return@setOnClickListener
            val lat = if (activeRideStage == "accepted") r.optDouble("pickup_lat") else r.optDouble("drop_lat")
            val lng = if (activeRideStage == "accepted") r.optDouble("pickup_lng") else r.optDouble("drop_lng")
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng")))
        }

        verifyPinBtn.setOnClickListener { activeRide?.let { showPinDialog(it) } }
        completeRideBtn.setOnClickListener { activeRide?.let { finishActiveRide(it) { refreshDashboard() } } }

        root.addView(title)
        root.addView(subtitle)
        root.addView(onlineSwitch)
        root.addView(onlineStatusText)
        root.addView(earningsText)
        root.addView(btnRow)
        root.addView(activeRideCard)
        root.addView(queueHeader)
        root.addView(requestsContainer)

        scrollView.addView(root)
        setContentView(scrollView)

        requestPermissionsIfNeeded()
        refreshDashboard()
        if (onlineSwitch.isChecked) startDispatchEngine()
    }

    @SuppressLint("MissingPermission")
    private fun startDispatchEngine() {
        stopDispatchEngine()
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        gpsListener = LocationListener { loc -> syncDriver(loc.latitude, loc.longitude, true) }
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 4000L, 5f, gpsListener!!)
            val last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            syncDriver(last?.latitude ?: 28.9635, last?.longitude ?: 80.1778, true)
        } catch (_: Exception) {
            syncDriver(28.9635, 80.1778, true)
        }

        pollRunnable = object : Runnable {
            override fun run() {
                if (activeRide == null) refreshRideQueue()
                mainHandler.postDelayed(this, 4000L)
            }
        }
        mainHandler.post(pollRunnable!!)
    }

    private fun stopDispatchEngine() {
        pollRunnable?.let { mainHandler.removeCallbacks(it) }
        gpsListener?.let { (getSystemService(Context.LOCATION_SERVICE) as LocationManager).removeUpdates(it) }
        requestsContainer.removeAllViews()
        syncDriver(28.9635, 80.1778, false)
    }

    private fun syncDriver(lat: Double, lng: Double, isOnline: Boolean) {
        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
        val driverId = prefs.getString("supabase_driver_id", null)
        DispatchApi.syncDriver(
            driverId,
            prefs.getString("driver_name", "Auto Driver") ?: "Auto Driver",
            prefs.getString("driver_phone", "9800000000") ?: "9800000000",
            prefs.getString("auto_number", "सु.प.प्र. ०१-००१ ह") ?: "सु.प.प्र. ०१-००१ ह",
            lat, lng, isOnline,
            prefs.getInt("available_seats", 3),
            prefs.getString("active_route", "All Bhimdatta Wards") ?: "All Bhimdatta Wards"
        ) { newId ->
            if (newId != null && driverId == null) prefs.edit().putString("supabase_driver_id", newId).apply()
        }
    }

    private fun refreshRideQueue() {
        DispatchApi.fetchAllSearchingRides { arr ->
            mainHandler.post {
                requestsContainer.removeAllViews()
                if (arr.length() == 0) {
                    requestsContainer.addView(TextView(this).apply {
                        text = "Searching for passengers in Mahendranagar & Brahmadev..."
                        setTextColor(Color.parseColor("#94A3B8"))
                    })
                    return@post
                }
                val newest = arr.getJSONObject(0)
                val id = newest.getString("id")
                if (lastAnnouncedRideId != id) {
                    lastAnnouncedRideId = id
                    tts?.speak("Naya booking! ${newest.getString("pickup_name")} dekhi ${newest.getString("drop_name")}. Bhada ${newest.getInt("fare")} rupaiya.", TextToSpeech.QUEUE_FLUSH, null, "alert")
                }
                for (i in 0 until arr.length()) {
                    val r = arr.getJSONObject(i)
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setBackgroundColor(Color.parseColor("#1E293B"))
                        setPadding(24, 24, 24, 24)
                    }
                    card.addView(TextView(this).apply {
                        text = "${r.optString("ride_type", "reserve").uppercase()} • Rs. ${r.getInt("fare")}"
                        setTextColor(Color.parseColor("#FACC15"))
                        typeface = Typeface.DEFAULT_BOLD
                    })
                    card.addView(TextView(this).apply {
                        text = "From: ${r.getString("pickup_name")}\nTo: ${r.getString("drop_name")}\nPassenger: ${r.getString("passenger_name")}"
                        setTextColor(Color.WHITE)
                        setPadding(0, 8, 0, 12)
                    })
                    card.addView(Button(this).apply {
                        text = "ACCEPT RIDE (Rs. ${r.getInt("fare")})"
                        setBackgroundColor(Color.parseColor("#16A34A"))
                        setTextColor(Color.WHITE)
                        setOnClickListener { acceptBooking(r) }
                    })
                    requestsContainer.addView(card)
                }
            }
        }
    }

    private fun acceptBooking(ride: JSONObject) {
        val driverId = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE).getString("supabase_driver_id", null)
        if (driverId == null) {
            Toast.makeText(this, "Syncing driver ID... tap Accept again in 2s.", Toast.LENGTH_SHORT).show()
            syncDriver(28.9635, 80.1778, true)
            return
        }
        DispatchApi.claimRideIfAvailable(ride.getString("id"), driverId) { claimed ->
            mainHandler.post {
                if (claimed) {
                    activeRide = ride
                    activeRideStage = "accepted"
                    requestsContainer.removeAllViews()
                    queueHeader.visibility = View.GONE
                    renderActiveRide()
                } else {
                    Toast.makeText(this, "Already accepted by another driver!", Toast.LENGTH_LONG).show()
                    refreshRideQueue()
                }
            }
        }
    }

    private fun renderActiveRide() {
        val r = activeRide ?: return
        activeRideCard.visibility = View.VISIBLE
        activeRideDetailsText.text = "Passenger: ${r.getString("passenger_name")} (${r.getString("passenger_phone")})\nPickup: ${r.getString("pickup_name")}\nDrop: ${r.getString("drop_name")}\nFare: Rs. ${r.getInt("fare")}"
        verifyPinBtn.visibility = if (activeRideStage == "accepted") View.VISIBLE else View.GONE
        completeRideBtn.visibility = if (activeRideStage == "ongoing") View.VISIBLE else View.GONE
    }

    private fun showPinDialog(ride: JSONObject) {
        val input = EditText(this).apply { hint = "4-digit PIN"; inputType = InputType.TYPE_CLASS_NUMBER }
        AlertDialog.Builder(this).setTitle("Verify Passenger PIN").setView(input)
            .setPositiveButton("Start") { _, _ ->
                if (input.text.toString().trim() == ride.getString("otp")) {
                    DispatchApi.updateRideStatus(ride.getString("id"), "ongoing") { ok ->
                        mainHandler.post { if (ok) { activeRideStage = "ongoing"; renderActiveRide() } }
                    }
                } else Toast.makeText(this, "Wrong PIN!", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun finishActiveRide(ride: JSONObject, onDone: () -> Unit) {
        DispatchApi.updateRideStatus(ride.getString("id"), "completed") { ok ->
            mainHandler.post {
                if (ok) {
                    val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
                    prefs.edit()
                        .putInt("trips_today", prefs.getInt("trips_today", 0) + 1)
                        .putInt("earned_today", prefs.getInt("earned_today", 0) + ride.getInt("fare"))
                        .apply()
                    activeRide = null; activeRideStage = "none"
                    activeRideCard.visibility = View.GONE; queueHeader.visibility = View.VISIBLE
                    onDone(); refreshRideQueue()
                }
            }
        }
    }

    private fun showDriverProfileDialog(onSaved: () -> Unit) {
        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 8) }
        val nameIn = EditText(this).apply { hint = "Full Name"; setText(prefs.getString("driver_name", "")) }
        val phoneIn = EditText(this).apply { hint = "Mobile"; inputType = InputType.TYPE_CLASS_PHONE; setText(prefs.getString("driver_phone", "")) }
        val autoIn = EditText(this).apply { hint = "Auto Plate No"; setText(prefs.getString("auto_number", "")) }
        layout.addView(nameIn); layout.addView(phoneIn); layout.addView(autoIn)
        AlertDialog.Builder(this).setTitle("Driver Profile").setView(layout)
            .setPositiveButton("Save") { _, _ ->
                prefs.edit().putString("driver_name", nameIn.text.toString().trim())
                    .putString("driver_phone", phoneIn.text.toString().trim())
                    .putString("auto_number", autoIn.text.toString().trim()).apply()
                onSaved()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun showRouteSeatsDialog(onSaved: () -> Unit) {
        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
        val routes = arrayOf("All Bhimdatta Wards", "Mahendranagar - Brahmadev", "Mahendranagar - Gaddachauki", "Mahendranagar - Suda")
        AlertDialog.Builder(this).setTitle("Active Route").setItems(routes) { _, w ->
            prefs.edit().putString("active_route", routes[w]).apply()
            AlertDialog.Builder(this).setTitle("Empty Seats").setItems(arrayOf("1 Seat", "2 Seats", "3 Seats")) { _, s ->
                prefs.edit().putInt("available_seats", s + 1).apply()
                onSaved()
            }.show()
        }.show()
    }

    private fun requestPermissionsIfNeeded() {
        val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = perms.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) ActivityCompat.requestPermissions(this, missing.toTypedArray(), 101)
    }

    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }
}
