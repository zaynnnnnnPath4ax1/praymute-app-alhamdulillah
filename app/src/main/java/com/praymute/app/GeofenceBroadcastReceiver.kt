package com.praymute.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent

/**
 * Masjid ke circle ke ANDAR aate hi (ENTER) phone silent kar deta hai, BAAHAR
 * niklte hi (EXIT) wapas normal kar deta hai. Bilkul waise hi jaise
 * PrayerAlarmReceiver time ke hisaab se karta hai — bas trigger yahan
 * "time" nahi, "location" hai. App band/kill ho, tab bhi ye OS khud fire
 * karta hai, isliye reliable hai.
 */
class GeofenceBroadcastReceiver : BroadcastReceiver() {

    companion object {
        private const val CHANNEL_ID = "praymute_geofence_channel"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val geofencingEvent = GeofencingEvent.fromIntent(intent) ?: return

        if (geofencingEvent.hasError()) {
            return // Corrupt/expired event — chup-chaap ignore, crash nahi hoga
        }

        val enabled = context.getSharedPreferences(GeofenceHelper.PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(GeofenceHelper.KEY_ENABLED, false)
        if (!enabled) return // User "location" mode se "time" mode par switch ho chuka hai

        when (geofencingEvent.geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> {
                applyRingerState(context, silent = true)
                notifyUser(context, entering = true)
            }
            Geofence.GEOFENCE_TRANSITION_EXIT -> {
                applyRingerState(context, silent = false)
                notifyUser(context, entering = false)
            }
        }
    }

    private fun applyRingerState(context: Context, silent: Boolean) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) return // Permission revoke ho to safe skip

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (silent) {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        } else {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
        }
    }

    private fun notifyUser(context: Context, entering: Boolean) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Masjid Location Silent Alerts", NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }

        val title = if (entering) "Phone Silent — Masjid Aa Gaye" else "Phone Normal Mode"
        val text = if (entering)
            "Aap masjid ke circle ke andar aa gaye, phone silent kar diya gaya"
        else
            "Aap masjid ke circle se bahar nikal gaye, phone wapas normal mode mein"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .build()

        nm.notify(700, notification)
    }
}
