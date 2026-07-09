package com.praymute.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import androidx.core.app.NotificationCompat

/**
 * Ye receiver seedha Android OS ke AlarmManager se fire hota hai — WebView/JS
 * ke zinda hone par bilkul depend nahi karta. Isiliye phone hamesha exact time
 * par Silent hoga aur exact time par wapas Normal hoga, chahe app background
 * mein ho, kill ho chuki ho, ya screen band ho.
 */
class PrayerAlarmReceiver : BroadcastReceiver() {

    companion object {
        private const val CHANNEL_ID = "praymute_alarm_channel"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val prayer = intent.getStringExtra(AlarmScheduler.EXTRA_PRAYER) ?: return
        val hour = intent.getIntExtra(AlarmScheduler.EXTRA_HOUR, 0)
        val minute = intent.getIntExtra(AlarmScheduler.EXTRA_MINUTE, 0)
        val isMute = intent.action == AlarmScheduler.ACTION_MUTE

        applyRingerState(context, isMute)
        notifyUser(context, prayer, isMute)

        // Kal ke isi time ke liye turant dobara schedule kar do. Isse ye har roz
        // bina fail hue apne aap chalta rehta hai, chahe user app kabhi na khole.
        AlarmScheduler.scheduleNextOccurrence(context, prayer, hour, minute, isMute)
    }

    private fun applyRingerState(context: Context, silent: Boolean) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            // Permission revoke ho chuki ho to silently skip — crash bilkul nahi hoga
            return
        }
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (silent) {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        } else {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
        }
    }

    private fun notifyUser(context: Context, prayer: String, isMute: Boolean) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Prayer Silent Alerts", NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }
        val title = if (isMute) "Phone Silent — $prayer Jamaat" else "Phone Normal Mode"
        val text = if (isMute)
            "$prayer ki Jamaat ke waqt phone silent kar diya gaya"
        else
            "$prayer Jamaat khatam, phone wapas normal mode mein"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .build()

        nm.notify(600 + (prayer.hashCode() % 100), notification)
    }
}
