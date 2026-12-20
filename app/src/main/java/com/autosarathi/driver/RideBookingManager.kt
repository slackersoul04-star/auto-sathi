package com.autosarathi.driver

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class RideRequest(
    val id: String,
    val passengerName: String,
    val passengerPhone: String,
    val pickupName: String,
    val dropName: String,
    val rideType: String,
    val seatsRequested: Int,
    val fare: Int,
    val otp: String,
    val status: String
)

class RideBookingManager(
    private val supabaseUrl: String,
    private val supabaseKey: String
) {
    private fun openConnection(endpoint: String, method: String): HttpURLConnection {
        val url = URL("$supabaseUrl/rest/v1/$endpoint")
        return (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            setRequestProperty("apikey", supabaseKey)
            setRequestProperty("Authorization", "Bearer $supabaseKey")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Prefer", "return=representation")
            connectTimeout = 8000
            readTimeout = 8000
        }
    }

    // 1. Register or update driver live GPS & online status
    suspend fun syncDriverStatus(
        driverId: String?,
        name: String,
        phone: String,
        autoNumber: String,
        lat: Double,
        lng: Double,
        isOnline: Boolean,
        seats: Int,
        route: String
    ): String? = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().apply {
                put("name", name)
                put("phone", phone)
                put("auto_number", autoNumber)
                put("lat", lat)
                put("lng", lng)
                put("is_online", isOnline)
                put("available_seats", seats)
                put("current_route", route)
            }
            val conn = if (driverId == null) {
                openConnection("drivers", "POST")
            } else {
                openConnection("drivers?id=eq.$driverId", "PATCH")
            }
            conn.doOutput = true
            OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }

            if (conn.responseCode in 200..299) {
                val res = conn.inputStream.bufferedReader().readText()
                val arr = JSONArray(res)
                if (arr.length() > 0) arr.getJSONObject(0).getString("id") else driverId
            } else driverId
        } catch (e: Exception) {
            driverId
        }
    }

    // 2. Check for new searching passenger bookings
    suspend fun fetchSearchingRide(): RideRequest? = withContext(Dispatchers.IO) {
        try {
            val conn = openConnection("rides?status=eq.searching&order=created_at.desc&limit=1", "GET")
            if (conn.responseCode in 200..299) {
                val arr = JSONArray(conn.inputStream.bufferedReader().readText())
                if (arr.length() > 0) parseRide(arr.getJSONObject(0)) else null
            } else null
        } catch (e: Exception) {
            null
        }
    }

    // 3. Accept or update ride status (accepted -> ongoing -> completed)
    suspend fun updateRideStatus(rideId: String, status: String, driverId: String? = null): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject().apply {
                    put("status", status)
                    if (driverId != null) put("driver_id", driverId)
                }
                val conn = openConnection("rides?id=eq.$rideId", "PATCH")
                conn.doOutput = true
                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
                conn.responseCode in 200..299
            } catch (e: Exception) {
                false
            }
        }

    private fun parseRide(obj: JSONObject): RideRequest {
        return RideRequest(
            id = obj.getString("id"),
            passengerName = obj.getString("passenger_name"),
            passengerPhone = obj.getString("passenger_phone"),
            pickupName = obj.getString("pickup_name"),
            dropName = obj.getString("drop_name"),
            rideType = obj.optString("ride_type", "reserve"),
            seatsRequested = obj.optInt("seats_requested", 1),
            fare = obj.getInt("fare"),
            otp = obj.getString("otp"),
            status = obj.getString("status")
        )
    }
}
