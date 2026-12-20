package com.autosarathi.driver

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import kotlin.concurrent.thread

object DispatchApi {
    private const val SUPABASE_URL = "https://bdsclttylcwwwkngqtnm.supabase.co"
    private const val SUPABASE_KEY = "sb_publishable_BDbFBAYljPLmgfGE8wTOdQ_dkA3jVsE"
    private val client = OkHttpClient()
    private val JSON_MEDIA = "application/json".toMediaType()

    fun syncDriver(
        driverId: String?,
        name: String,
        phone: String,
        autoNumber: String,
        lat: Double,
        lng: Double,
        isOnline: Boolean,
        seats: Int,
        route: String,
        onResult: (String?) -> Unit
    ) {
        thread {
            try {
                val json = JSONObject().apply {
                    put("name", name)
                    put("phone", phone)
                    put("auto_number", autoNumber)
                    put("lat", lat)
                    put("lng", lng)
                    put("is_online", isOnline)
                    put("available_seats", seats)
                    put("current_route", route)
                }
                val body = json.toString().toRequestBody(JSON_MEDIA)
                val reqBuilder = Request.Builder()
                    .addHeader("apikey", SUPABASE_KEY)
                    .addHeader("Authorization", "Bearer $SUPABASE_KEY")
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Prefer", "return=representation")

                val request = if (driverId == null) {
                    reqBuilder.url("$SUPABASE_URL/rest/v1/drivers").post(body).build()
                } else {
                    reqBuilder.url("$SUPABASE_URL/rest/v1/drivers?id=eq.$driverId").patch(body).build()
                }

                client.newCall(request).execute().use { res ->
                    val raw = res.body?.string() ?: ""
                    val arr = JSONArray(raw)
                    val returnedId = if (arr.length() > 0) arr.getJSONObject(0).getString("id") else driverId
                    onResult(returnedId)
                }
            } catch (_: Exception) {
                onResult(driverId)
            }
        }
    }

    fun fetchAllSearchingRides(onResult: (JSONArray) -> Unit) {
        thread {
            try {
                val request = Request.Builder()
                    .url("$SUPABASE_URL/rest/v1/rides?status=eq.searching&order=created_at.desc&limit=10")
                    .addHeader("apikey", SUPABASE_KEY)
                    .addHeader("Authorization", "Bearer $SUPABASE_KEY")
                    .get()
                    .build()
                client.newCall(request).execute().use { res ->
                    val raw = res.body?.string() ?: "[]"
                    onResult(JSONArray(raw))
                }
            } catch (_: Exception) {
                onResult(JSONArray())
            }
        }
    }

    fun claimRideIfAvailable(rideId: String, driverId: String, onResult: (Boolean) -> Unit) {
        thread {
            try {
                val json = JSONObject().apply {
                    put("status", "accepted")
                    put("driver_id", driverId)
                }
                val body = json.toString().toRequestBody(JSON_MEDIA)
                val request = Request.Builder()
                    .url("$SUPABASE_URL/rest/v1/rides?id=eq.$rideId&status=eq.searching")
                    .addHeader("apikey", SUPABASE_KEY)
                    .addHeader("Authorization", "Bearer $SUPABASE_KEY")
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Prefer", "return=representation")
                    .patch(body)
                    .build()
                client.newCall(request).execute().use { res ->
                    val raw = res.body?.string() ?: "[]"
                    val arr = JSONArray(raw)
                    onResult(arr.length() > 0)
                }
            } catch (_: Exception) {
                onResult(false)
            }
        }
    }

    fun updateRideStatus(rideId: String, status: String, onResult: (Boolean) -> Unit) {
        thread {
            try {
                val json = JSONObject().apply { put("status", status) }
                val body = json.toString().toRequestBody(JSON_MEDIA)
                val request = Request.Builder()
                    .url("$SUPABASE_URL/rest/v1/rides?id=eq.$rideId")
                    .addHeader("apikey", SUPABASE_KEY)
                    .addHeader("Authorization", "Bearer $SUPABASE_KEY")
                    .addHeader("Content-Type", "application/json")
                    .patch(body)
                    .build()
                client.newCall(request).execute().use { res ->
                    onResult(res.isSuccessful)
                }
            } catch (_: Exception) {
                onResult(false)
            }
        }
    }
}
