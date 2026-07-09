package com.praymute.app

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.Manifest
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingClient
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices

/**
 * Masjid ke around ek circle (⭕ geofence) register/remove karta hai. Ye Android ki
 * built-in Geofencing API use karta hai (Google Play services ke through) — ye
 * poori tarah FREE hai, koi billing ya API key nahi chahiye. Ye Google Maps ki
 * "tiles/JS/SDK" API se bilkul alag cheez hai (wo billing maangti hai), Geofencing
 * sirf phone ki apni GPS chip use karti hai.
 *
 * Kaam kaise karta hai:
 *  - "Masjid Aane Par Silent" mode ON karne / Masjid save karne par ek hi geofence
 *    register hoti hai (id = MASJID_GEOFENCE_ID) us lat/lng par, given radius ke saath.
 *  - Circle ke ANDAR aate hi GEOFENCE_TRANSITION_ENTER -> GeofenceBroadcastReceiver
 *    ko trigger karta hai, jo phone ko silent kar deta hai.
 *  - Circle se BAAHAR niklte hi GEOFENCE_TRANSITION_EXIT -> phone wapas normal.
 *  - Ye guaranteed OS-level callback hai, app band/kill hone par bhi kaam karta hai
 *    (jaise PrayerAlarmReceiver time-based alarms ke liye karta hai).
 */
object GeofenceHelper {

    const val MASJID_GEOFENCE_ID = "masjid_silent_zone"
    const val PREFS_NAME = "praymute_geofence_prefs"
    const val KEY_ENABLED = "geofence_enabled"

    private fun geofencingClient(context: Context): GeofencingClient =
        LocationServices.getGeofencingClient(context)

    private fun geofencePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, GeofenceBroadcastReceiver::class.java)
        intent.action = "com.praymute.app.ACTION_MASJID_GEOFENCE"
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        return PendingIntent.getBroadcast(context, 4321, intent, flags)
    }

    private fun hasLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun registerGeofence(context: Context, lat: Double, lng: Double, radiusMeters: Float) {
        if (!hasLocationPermission(context)) return

        // Radius ki simple safety-clamp: bahut chota (GPS drift se baar-baar
        // enter/exit ho sakta hai) ya bahut bada na ho.
        val safeRadius = radiusMeters.coerceIn(50f, 2000f)

        val geofence = Geofence.Builder()
            .setRequestId(MASJID_GEOFENCE_ID)
            .setCircularRegion(lat, lng, safeRadius)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT)
            // Thoda dwell/loitering-proof rahe isliye chhota delay, taaki masjid ke
            // bilkul paas se sirf guzarne par bar-bar silent/unsilent na ho.
            .setNotificationResponsiveness(60_000)
            .build()

        val request = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .addGeofence(geofence)
            .build()

        val client = geofencingClient(context)
        // Pehle purani geofence hata do taaki update (naya lat/lng ya radius) turant
        // apply ho, purani wali ke saath conflict na ho.
        client.removeGeofences(listOf(MASJID_GEOFENCE_ID))
        client.addGeofences(request, geofencePendingIntent(context))

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, true).apply()
    }

    fun removeGeofence(context: Context) {
        geofencingClient(context).removeGeofences(geofencePendingIntent(context))
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, false).apply()
    }
}
