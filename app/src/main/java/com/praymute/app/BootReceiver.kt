package com.praymute.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONArray

/**
 * AlarmManager ke saare pending alarms phone restart hone par Android khud hi
 * cancel kar deta hai (yeh OS ka apna rule hai, hamari app control nahi kar sakti).
 * Isliye reboot ke baad ye receiver ScheduleStore mein saved JSON schedule padh
 * kar sab 5 namazon ke mute/restore alarms dobara laga deta hai — user ko app
 * dobara kholne ki bhi zaroorat nahi.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) return

        val json = ScheduleStore.load(context) ?: return
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val prayer = obj.getString("prayer")
                val muteHour = obj.getInt("muteHour")
                val muteMinute = obj.getInt("muteMinute")
                val restoreHour = obj.getInt("restoreHour")
                val restoreMinute = obj.getInt("restoreMinute")
                AlarmScheduler.scheduleNextOccurrence(context, prayer, muteHour, muteMinute, true)
                AlarmScheduler.scheduleNextOccurrence(context, prayer, restoreHour, restoreMinute, false)
            }
        } catch (e: Exception) {
            // Corrupt/missing saved data — kuch nahi karte; app agli baar khulte hi
            // JS dobara naya schedule bhej dega (syncNativeAlarmSchedule ke zariye)
        }
    }
}
