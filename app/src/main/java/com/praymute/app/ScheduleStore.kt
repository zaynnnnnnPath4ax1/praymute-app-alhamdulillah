package com.praymute.app

import android.content.Context

/**
 * Chhota persistence layer: JS jo bhi 5-namaz ka mute/restore schedule bhejta hai,
 * wo yahan SharedPreferences mein JSON string ke roop mein save hota hai.
 *
 * Zaroorat kyun hai: AlarmManager ke saare pending alarms phone restart hone par
 * Android khud hi cancel kar deta hai. Isliye BootReceiver ko reboot ke baad ye
 * saved JSON padh kar sab alarms dobara lagane padte hain — user ko kuch bhi
 * dobara set karne ki zaroorat nahi padti.
 */
object ScheduleStore {
    private const val PREFS = "praymute_schedule_prefs"
    private const val KEY = "schedule_json"

    fun save(context: Context, json: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, json)
            .apply()
    }

    fun load(context: Context): String? {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY)
            .apply()
    }
}
