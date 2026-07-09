package com.praymute.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/**
 * ROOT-CAUSE FIX for bug #1 / #4 ("silent kabhi hota hai kabhi nahi"):
 *
 * Pehle timing sirf JS ke andar `setInterval(updateSystemClock, 1000)` se check
 * hoti thi. WebView ke JS timers Android background/Doze mode mein pause ya kill
 * ho jaate hain — isliye result inconsistent tha: agar user thik us waqt app khole
 * baitha ho to silent lag jaata, warna miss ho jaata.
 *
 * Ab har prayer ke MUTE aur UNMUTE time ke liye Android ka apna AlarmManager use
 * hota hai (`setExactAndAllowWhileIdle`). Ye OS-level guarantee ke saath fire hota
 * hai — chahe app band ho, WebView process kill ho chuka ho, ya screen off ho.
 * JS/WebView ki zinda rehne ki koi zaroorat nahi.
 */
object AlarmScheduler {

    const val ACTION_MUTE = "com.praymute.app.ACTION_MUTE"
    const val ACTION_UNMUTE = "com.praymute.app.ACTION_UNMUTE"
    const val EXTRA_PRAYER = "extra_prayer"
    const val EXTRA_HOUR = "extra_hour"
    const val EXTRA_MINUTE = "extra_minute"

    // Har prayer ke MUTE aur UNMUTE alarm ko stable, alag request code chahiye
    // taaki dono ek dusre ko galti se overwrite/cancel na kar dein.
    private fun requestCode(prayer: String, isMute: Boolean): Int {
        val base = (prayer.hashCode() and 0x0FFFFFFF)
        return if (isMute) base * 2 else base * 2 + 1
    }

    /**
     * Diye gaye hour:minute ka AGLA occurrence schedule karta hai (aaj agar time
     * nikal chuka hai to kal ke liye). Har baar fire hone ke baad receiver khud
     * isko dobara ek din aage ke liye call karta hai — isse "daily repeating"
     * exact alarm ban jaata hai bina drift ke.
     */
    fun scheduleNextOccurrence(context: Context, prayer: String, hour: Int, minute: Int, isMute: Boolean) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= System.currentTimeMillis()) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }

        val action = if (isMute) ACTION_MUTE else ACTION_UNMUTE
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_PRAYER, prayer)
            putExtra(EXTRA_HOUR, hour)
            putExtra(EXTRA_MINUTE, minute)
        }

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(context, requestCode(prayer, isMute), intent, flags)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pendingIntent)
                } else {
                    // "Alarms & reminders" permission user ne nahi di — inexact alarm
                    // par fallback taaki app crash na ho. Kabhi-kabhar kuch minute der
                    // se lag sakta hai jab tak permission na de.
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pendingIntent)
                }
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pendingIntent)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pendingIntent)
        }
    }

    fun cancelAll(context: Context, prayers: List<String>) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        prayers.forEach { prayer ->
            listOf(true, false).forEach { isMute ->
                val action = if (isMute) ACTION_MUTE else ACTION_UNMUTE
                val intent = Intent(context, PrayerAlarmReceiver::class.java).apply { this.action = action }
                val pendingIntent = PendingIntent.getBroadcast(context, requestCode(prayer, isMute), intent, flags)
                am.cancel(pendingIntent)
            }
        }
    }
}
