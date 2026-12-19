package com.autosarathi.driver

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import kotlin.concurrent.thread

object LiveTripManager {
    private const val SUPABASE_URL = "https://bdsclttylcwwwkngqtnm.supabase.co"
    private const val SUPABASE_KEY = "sb_publishable_BDbFBAYljPLmgfGE8wTOdQ_dkA3jVsE"
    private val client = OkHttpClient()

    var activeTripId: String? = null
        private set

    private var locationListener: LocationListener? = null
    private val pollHandler = Handler(Looper.getMainLooper())
    private var pollRunnable: Runnable? = null

    fun startTrip(
        context: Context,
        tripId: String,
        onPassengerUpdate: (lat: Double?, lng: Double?, isReady: Boolean) -> Unit
    ) {
        stopTrip(context)
        activeTripId = tripId

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        locationListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                pushDriverLocation(tripId, location.latitude, location.longitude)
            }
        }

        try {
            @SuppressLint("MissingPermission")
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                4000L,
                5f,
                locationListener!!
            )
            @SuppressLint("MissingPermission")
            val lastKnown = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (lastKnown != null) {
                pushDriverLocation(tripId, lastKnown.latitude, lastKnown.longitude)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        pollRunnable = object : Runnable {
            override fun run() {
                if (activeTripId == tripId) {
                    fetchPassengerLocation(tripId, onPassengerUpdate)
                    pollHandler.postDelayed(this, 5000L)
                }
            }
        }
        pollHandler.post(pollRunnable!!)
    }

    fun stopTrip(context: Context) {
        activeTripId = null
        pollRunnable?.let { pollHandler.removeCallbacks(it) }
        locationListener?.let {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            lm.removeUpdates(it)
        }
        locationListener = null
    }

    private fun pushDriverLocation(tripId: String, lat: Double, lng: Double) {
        thread {
            try {
                val json = JSONObject().apply {
                    put("trip_id", tripId)
                    put("driver_lat", lat)
                    put("driver_lng", lng)
                }
                val body = json.toString().toRequestBody("application/json".toMediaType())
                val request = Request.Builder()
                    .url("$SUPABASE_URL/rest/v1/live_trips?on_conflict=trip_id")
                    .addHeader("apikey", SUPABASE_KEY)
                    .addHeader("Authorization", "Bearer $SUPABASE_KEY")
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Prefer", "resolution=merge-duplicates")
                    .post(body)
                    .build()
                client.newCall(request).execute().close()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun fetchPassengerLocation(
        tripId: String,
        onPassengerUpdate: (lat: Double?, lng: Double?, isReady: Boolean) -> Unit
    ) {
        thread {
            try {
                val request = Request.Builder()
                    .url("$SUPABASE_URL/rest/v1/live_trips?trip_id=eq.$tripId&select=passenger_lat,passenger_lng,passenger_ready")
                    .addHeader("apikey", SUPABASE_KEY)
                    .addHeader("Authorization", "Bearer $SUPABASE_KEY")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string() ?: return@use
                    val arr = JSONArray(raw)
                    if (arr.length() > 0) {
                        val row = arr.getJSONObject(0)
                        val pLat = if (row.isNull("passenger_lat")) null else row.getDouble("passenger_lat")
                        val pLng = if (row.isNull("passenger_lng")) null else row.getDouble("passenger_lng")
                        val ready = row.optBoolean("passenger_ready", false)
                        Handler(Looper.getMainLooper()).post {
                            onPassengerUpdate(pLat, pLng, ready)
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
