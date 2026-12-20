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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var onlineStatusText: TextView
    private lateinit var earningsText: TextView
    private lateinit var queueHeader: TextView
    private lateinit var requestsContainer: LinearLayout

    private lateinit var activeRideCard: LinearLayout
    private lateinit var activeRideDetailsText: TextView
    private lateinit var navigateBtn: Button
    private lateinit var verifyPinBtn: Button
    private lateinit var completeRideBtn: Button

    private var tts: TextToSpeech? = null
    private var lastAnnouncedRideId: String? = null
    private var activeRide: JSONObject? = null
    private var activeRideStage: String = "none" // "accepted" or "ongoing"

    private val mainHandler = Handler(Looper.getMainLooper())
    private var pollRunnable: Runnable? = null
    private var gpsListener: LocationListener? = null

    private fun getRequiredPermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return list.toTypedArray()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("ne", "NP")
            }
        }

        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0F172A"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 48)
        }

        // Top Header
        val title = TextView(this).apply {
            text = "🛺 AUTO SATHI DRIVER"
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

        // Online / Offline Toggle Card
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

        // Earnings & Quick Controls Bar
        earningsText = TextView(this).apply {
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#34D399"))
            setPadding(28, 20, 28, 20)
            setBackgroundColor(Color.parseColor("#1E293B"))
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 12, 0, 12)
            layoutParams = params
        }

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
        }

        val profileBtn = Button(this).apply {
            text = "👤 Driver & Auto"
            setBackgroundColor(Color.parseColor("#334155"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, 8, 0)
            }
        }

        val corridorBtn = Button(this).apply {
            text = "🛣️ Route & Seats"
            setBackgroundColor(Color.parseColor("#0284C7"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(8, 0, 0, 0)
            }
        }

        btnRow.addView(profileBtn)
        btnRow.addView(corridorBtn)

        // ==========================================
        // ACTIVE TRIP CARD
        // ==========================================
        activeRideCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1E3A8A"))
            setPadding(28, 28, 28, 28)
            visibility = View.GONE
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 20, 0, 12)
            layoutParams = params
        }

        val activeTitle = TextView(this).apply {
            text = "🚕 ACTIVE RIDE IN PROGRESS"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FACC15"))
            setPadding(0, 0, 0, 8)
        }

        activeRideDetailsText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 16)
        }

        val callPassengerBtn = Button(this).apply {
            text = "📞 Call Passenger"
            setBackgroundColor(Color.parseColor("#2563EB"))
            setTextColor(Color.WHITE)
        }

        navigateBtn = Button(this).apply {
            text = "🗺️ Open Pickup/Drop on Map"
            setBackgroundColor(Color.parseColor("#0EA5E9"))
            setTextColor(Color.BLACK)
        }

        verifyPinBtn = Button(this).apply {
            text = "🔑 Enter 4-Digit PIN to Start Trip"
            setBackgroundColor(Color.parseColor("#FACC15"))
            setTextColor(Color.BLACK)
        }

        completeRideBtn = Button(this).apply {
            text = "✅ Complete Trip & Collect Fare"
            setBackgroundColor(Color.parseColor("#16A34A"))
            setTextColor(Color.WHITE)
            visibility = View.GONE
        }

        activeRideCard.addView(activeTitle)
        activeRideCard.addView(activeRideDetailsText)
        activeRideCard.addView(callPassengerBtn)
        activeRideCard.addView(navigateBtn)
        activeRideCard.addView(verifyPinBtn)
        activeRideCard.addView(completeRideBtn)

        // ==========================================
        // LIVE PASSENGER REQUESTS QUEUE
        // ==========================================
        queueHeader = TextView(this).apply {
            text = "NEARBY PASSENGER REQUESTS"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FACC15"))
            setPadding(0, 28, 0, 12)
        }

        requestsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Refresh UI Helpers
        fun refreshDashboard() {
            val dName = prefs.getString("driver_name", "New Driver")
            val autoNo = prefs.getString("auto_number", "Tap 'Driver & Auto' to set")
            val route = prefs.getString("active_route", "All Bhimdatta Wards")
            val seats = prefs.getInt("available_seats", 3)
            val tripsToday = prefs.getInt("trips_today", 0)
            val earnedToday = prefs.getInt("earned_today", 0)

            earningsText.text = "Today: Rs. $earnedToday  •  Completed Trips: $tripsToday"

            if (onlineSwitch.isChecked) {
                onlineSwitch.setBackgroundColor(Color.parseColor("#065F46"))
                onlineStatusText.text = "🟢 ONLINE • $dName ($autoNo)\nCorridor: $route  |  Empty Seats: $seats"
            } else {
                onlineSwitch.setBackgroundColor(Color.parseColor("#334155"))
                onlineStatusText.text = "⚪ OFFLINE • Turn switch ON to appear on passenger map\nDriver: $dName ($autoNo)"
            }
        }

        onlineSwitch.setOnCheckedChangeListener { _, isChecked ->
            val dName = prefs.getString("driver_name", "")
            val autoNo = prefs.getString("auto_number", "")
            if (isChecked && (dName.isNullOrEmpty() || autoNo.isNullOrEmpty())) {
                onlineSwitch.isChecked = false
                Toast.makeText(this, "Please enter your Name, Phone & Auto Number first!", Toast.LENGTH_LONG).show()
                showDriverProfileDialog(::refreshDashboard)
                return@setOnCheckedChangeListener
            }
            prefs.edit().putBoolean("driver_online", isChecked).apply()
            refreshDashboard()
            if (isChecked) {
                requestAllPermissions()
                startDispatchEngine()
            } else {
                stopDispatchEngine()
            }
        }

        profileBtn.setOnClickListener { showDriverProfileDialog(::refreshDashboard) }
        corridorBtn.setOnClickListener { showRouteSeatsDialog(::refreshDashboard) }

        callPassengerBtn.setOnClickListener {
            val phone = activeRide?.optString("passenger_phone") ?: return@setOnClickListener
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
        }

        navigateBtn.setOnClickListener {
            val ride = activeRide ?: return@setOnClickListener
            val lat = if (activeRideStage == "accepted") ride.optDouble("pickup_lat") else ride.optDouble("drop_lat")
            val lng = if (activeRideStage == "accepted") ride.optDouble("pickup_lng") else ride.optDouble("drop_lng")
            val label = if (activeRideStage == "accepted") ride.optString("pickup_name") else ride.optString("drop_name")
            val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($label)")
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        }

        verifyPinBtn.setOnClickListener {
            val ride = activeRide ?: return@setOnClickListener
            showPinDialog(ride)
        }

        completeRideBtn.setOnClickListener {
            val ride = activeRide ?: return@setOnClickListener
            finishActiveRide(ride, ::refreshDashboard)
        }

        // Assemble Layout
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

        requestAllPermissions()
        refreshDashboard()

        if (onlineSwitch.isChecked) {
            startDispatchEngine()
        }
    }

    // ==========================================
    // MULTI-DRIVER GPS & BOOKING QUEUE ENGINE
    // ==========================================
    @SuppressLint("MissingPermission")
    private fun startDispatchEngine() {
        stopDispatchEngine()
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager

        gpsListener = object : LocationListener {
            override fun onLocationChanged(location: android.location.Location) {
                syncDriverToSupabase(location.latitude, location.longitude, true)
            }
        }

        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 4000L, 5f, gpsListener!!)
            val last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            syncDriverToSupabase(last?.latitude ?: 28.9635, last?.longitude ?: 80.1778, true)
        } catch (_: Exception) {
            syncDriverToSupabase(28.9635, 80.1778, true)
        }

        pollRunnable = object : Runnable {
            override fun run() {
                if (activeRide == null) {
                    refreshRideQueue()
                }
                mainHandler.postDelayed(this, 4000L)
            }
        }
        mainHandler.post(pollRunnable!!)
    }

    private fun stopDispatchEngine() {
        pollRunnable?.let { mainHandler.removeCallbacks(it) }
        gpsListener?.let {
            val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            lm.removeUpdates(it)
        }
        requestsContainer.removeAllViews()
        syncDriverToSupabase(28.9635, 80.1778, false)
    }

    private fun syncDriverToSupabase(lat: Double, lng: Double, isOnline: Boolean) {
        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
        val driverId = prefs.getString("supabase_driver_id", null)
        val name = prefs.getString("driver_name", "Auto Sathi Driver") ?: "Auto Sathi Driver"
        val phone = prefs.getString("driver_phone", "9800000000") ?: "9800000000"
        val autoNo = prefs.getString("auto_number", "सु.प.प्र. ०१-००१ ह") ?: "सु.प.प्र. ०१-००१ ह"
        val seats = prefs.getInt("available_seats", 3)
        val route = prefs.getString("active_route", "All Bhimdatta Wards") ?: "All Bhimdatta Wards"

        DispatchApi.syncDriver(driverId, name, phone, autoNo, lat, lng, isOnline, seats, route) { newId ->
            if (newId != null && driverId == null) {
                prefs.edit().putString("supabase_driver_id", newId).apply()
            }
        }
    }

    private fun refreshRideQueue() {
        DispatchApi.fetchAllSearchingRides { ridesArray ->
            mainHandler.post {
                requestsContainer.removeAllViews()

                if (ridesArray.length() == 0) {
                    val empty = TextView(this).apply {
                        text = "Searching for passengers in Mahendranagar & Brahmadev..."
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 14f
                        setPadding(16, 16, 16, 16)
                    }
                    requestsContainer.addView(empty)
                    return@post
                }

                // Voice announce newest ride once
                val newest = ridesArray.getJSONObject(0)
                val newestId = newest.getString("id")
                if (lastAnnouncedRideId != newestId) {
                    lastAnnouncedRideId = newestId
                    val p = newest.getString("pickup_name")
                    val d = newest.getString("drop_name")
                    val f = newest.getInt("fare")
                    tts?.speak("Naya booking! $p dekhi $d samma. Bhada $f rupaiya.", TextToSpeech.QUEUE_FLUSH, null, "ride_alert")
                }

                for (i in 0 until ridesArray.length()) {
                    val ride = ridesArray.getJSONObject(i)
                    requestsContainer.addView(createRideRequestCard(ride))
                }
            }
        }
    }

    private fun createRideRequestCard(ride: JSONObject): LinearLayout {
        val pickup = ride.getString("pickup_name")
        val drop = ride.getString("drop_name")
        val fare = ride.getInt("fare")
        val type = ride.optString("ride_type", "reserve").uppercase()
        val seats = ride.optInt("seats_requested", 1)
        val passengerName = ride.getString("passenger_name")

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(24, 24, 24, 24)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 16)
            layoutParams = params
        }

        val topTag = TextView(this).apply {
            text = if (type == "RESERVE") "🛺 FULL AUTO RESERVE • Rs. $fare" else "👥 SEAT SHARE ($seats Seat) • Rs. $fare"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FACC15"))
        }

        val routeInfo = TextView(this).apply {
            text = "Pickup: $pickup\nDrop: $drop\nPassenger: $passengerName"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, 10, 0, 14)
        }

        val acceptBtn = Button(this).apply {
            text = "✅ ACCEPT THIS RIDE (Rs. $fare)"
            setBackgroundColor(Color.parseColor("#16A34A"))
            setTextColor(Color.WHITE)
            setOnClickListener { acceptBooking(ride) }
        }

        card.addView(topTag)
        card.addView(routeInfo)
        card.addView(acceptBtn)
        return card
    }

    private fun acceptBooking(ride: JSONObject) {
        val prefs = getSharedPreferences("auto_sathi_prefs", Context.MODE_PRIVATE)
        val driverId = prefs.getString("supabase_driver_id", null)
        if (driverId == null) {
            Toast.makeText(this, "Syncing driver ID... tap Accept again in 2 seconds.", Toast.LENGTH_SHORT).show()
            syncDriverToSupabase(28.9635, 80.1778, true)
            return
        }

        val rideId = ride.getString("id")
        // Atomic claim: only succeeds if status is still 'searching'
        DispatchApi.claimRideIfAvailable(rideId, driverId) { claimed ->
            mainHandler.post {
                if (claimed) {
                    activeRide = ride
                    activeRideStage = "accepted"
                    requestsContainer.removeAllViews()
                    queueHeader.visibility = View.GONE
                    renderActiveRideCard()
                    Toast.makeText(this, "Ride Assigned to You!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Too late! Another driver already accepted this ride.", Toast.LENGTH_LONG).show()
                    refreshRideQueue()
                }
            }
        }
    }

    private fun renderActiveRideCard() {
        val ride = activeRide ?: return
        val pName = ride.getString("passenger_name")
        val pPhone = ride.getString("passenger_phone")
        val pickup = ride.getString("pickup_name")
        val drop = ride.getString("drop_name")
        val fare = ride.getInt("fare")

        activeRideCard.visibility = View.VISIBLE
        activeRideDetailsText.text =
            "Passenger: $pName ($pPhone)\nPickup: $pickup\nDrop: $d
