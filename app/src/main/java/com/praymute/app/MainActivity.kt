package com.praymute.app

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import org.json.JSONArray

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private val LOCATION_PERM_CODE = 1001
    private val NOTIF_PERM_CODE = 1002
    private val BACKGROUND_LOCATION_PERM_CODE = 1004

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)

        setupWebView()
        requestRuntimePermissions()

        webView.loadUrl("file:///android_asset/index.html")
    }

    private fun setupWebView() {
        val settings: WebSettings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.setGeolocationEnabled(true)
        settings.mediaPlaybackRequiresUserGesture = false
        settings.cacheMode = WebSettings.LOAD_DEFAULT

        // Bridge that exposes REAL Android silent/DND control to the HTML/JS.
        webView.addJavascriptInterface(NativeBridge(this), "NativeBridge")

        webView.webViewClient = object : WebViewClient() {
            // FIX: Pehle koi override nahi tha, isliye agar JS ke andar kabhi koi https://
            // link khola jaata (jaise "naya update available hai, yahan download karein"),
            // to wo isi WebView ke andar hi khud app ki jagah le leta — user "app se bahar"
            // feel karta aur wapas aana mushkil ho jaata. Ab har http/https link seedha
            // phone ke real browser (Chrome waghera) mein khulta hai, app apni jagah
            // background mein safe rehta hai.
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: android.webkit.WebResourceRequest?
            ): Boolean {
                val url = request?.url ?: return false
                if (url.scheme == "http" || url.scheme == "https") {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, url))
                    } catch (e: Exception) {
                        // Koi browser na mile to bhi app crash nahi hogi
                    }
                    return true
                }
                return false // file:// jaisa internal navigation WebView khud sambhale
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                callback?.invoke(origin, true, false)
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.grant(request.resources)
            }
        }
    }

    private fun requestRuntimePermissions() {
        val permsNeeded = mutableListOf<String>()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permsNeeded.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                permsNeeded.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (permsNeeded.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, permsNeeded.toTypedArray(), LOCATION_PERM_CODE)
        }
    }

    // Let the WebView handle its own back-navigation history
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && webView.canGoBack()) {
            webView.goBack()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    /**
     * Real native bridge: this is the part a browser/PWA can never do.
     * It genuinely flips the phone's ringer mode / Do Not Disturb state.
     */
    inner class NativeBridge(private val context: Context) {

        @JavascriptInterface
        fun hasDndAccess(): Boolean {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            return nm.isNotificationPolicyAccessGranted
        }

        @JavascriptInterface
        fun requestDndAccess() {
            runOnUiThread {
                try {
                    // FIX: Pehle is intent ke saath "package:" data URI attach kiya hua tha,
                    // jo ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS ke liye invalid hai — kai
                    // phones (Xiaomi/Vivo/Oppo) is galat combination par crash karke seedha
                    // app se bahar nikal jaate the. Ab sirf sahi, plain intent use hota hai.
                    val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    startActivity(intent)
                } catch (e: Exception) {
                    // Kuch heavily-customized ROMs par ye screen exist hi nahi karti —
                    // aise mein general app settings pe le jao taaki user khud dhoondh sake
                    try {
                        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        fallback.data = Uri.parse("package:$packageName")
                        startActivity(fallback)
                    } catch (e2: Exception) {
                        // Ab bhi fail ho to app crash nahi hogi, bas silently ignore
                    }
                }
            }
        }

        @JavascriptInterface
        fun setPhoneSilent(silent: Boolean) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!nm.isNotificationPolicyAccessGranted) return

            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (silent) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            } else {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
            }
        }

        // Auto-Silent toggle ON karne par ye call hota hai — app background mein bhi
        // prayer-time check karti rehti hai (ek chhoti persistent notification ke saath,
        // ye Android ka rule hai, hataya nahi ja sakta).
        @JavascriptInterface
        fun startBackgroundMonitor() {
            runOnUiThread {
                val serviceIntent = Intent(context, PrayerMonitorService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            }
        }

        // Auto-Silent toggle OFF karne par ye call hota hai — service turant band ho
        // jaati hai, notification hat jaata hai, phone hang nahi hota.
        @JavascriptInterface
        fun stopBackgroundMonitor() {
            runOnUiThread {
                val serviceIntent = Intent(context, PrayerMonitorService::class.java)
                context.stopService(serviceIntent)
            }
            cancelAllScheduledSilences()
        }

        // Android 12+ (S) par exact alarms ke liye alag "Alarms & reminders"
        // permission hoti hai. Ye check karta hai ki wo mili hai ya nahi.
        @JavascriptInterface
        fun canScheduleExactAlarms(): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
                return am.canScheduleExactAlarms()
            }
            return true
        }

        // User ko seedha system settings screen par le jaata hai jaha wo
        // "Alarms & reminders" permission ek tap mein de sakta hai.
        @JavascriptInterface
        fun requestExactAlarmPermission() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runOnUiThread {
                    try {
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        intent.data = Uri.parse("package:$packageName")
                        startActivity(intent)
                    } catch (e: Exception) {
                        // Kuch ROMs par ye screen exist nahi karti — silently ignore
                    }
                }
            }
        }

        // THE CORE FIX: JS se yahan poora 5-namaz ka mute/restore schedule (hour,
        // minute) JSON string ke roop mein aata hai. Ye function usko:
        //   1) SharedPreferences mein save karta hai (reboot ke baad restore ke liye)
        //   2) Har prayer ke liye 2 real OS AlarmManager alarms lagata hai (mute + restore)
        // Iske baad in alarms ka fire hona WebView/JS ke zinda hone par depend
        // nahi karta — yehi "silent kabhi hota hai kabhi nahi" bug ka permanent fix hai.
        //
        // Expected JSON format:
        // [{"prayer":"Fajr","muteHour":4,"muteMinute":50,"restoreHour":5,"restoreMinute":10}, ...]
        @JavascriptInterface
        fun schedulePrayerSchedule(scheduleJson: String) {
            ScheduleStore.save(context, scheduleJson)
            try {
                val arr = JSONArray(scheduleJson)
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
                // Malformed JSON — purana schedule jo already laga hua hai wahi chalta rahega
            }
        }

        @JavascriptInterface
        fun cancelAllScheduledSilences() {
            val prayers = listOf("Fajr", "Zuhr", "Asr", "Maghrib", "Isha")
            AlarmScheduler.cancelAll(context, prayers)
            ScheduleStore.clear(context)
        }

        // FIX (#2/#3, OEM reliability): DND permission granted hone ke baad bhi,
        // heavily-customized ROMs (Xiaomi/MIUI, OPPO/ColorOS, Vivo/Funtouch,
        // OnePlus, Realme, Honor, Asus) apna khud ka aggressive battery-manager
        // chalate hain jo background alarms/receivers ko kill kar deta hai — ye
        // standard Android DND permission se bilkul alag cheez hai. Isliye ye
        // do functions user se "Battery Optimization" se app ko exempt karne ke
        // liye poochte hain — ye ek standard, sab phones par kaam karne wala
        // Android API hai (OEM-specific nahi), isliye crash-safe hai.
        @JavascriptInterface
        fun isIgnoringBatteryOptimizations(): Boolean {
            val pm = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            return pm.isIgnoringBatteryOptimizations(packageName)
        }

        @JavascriptInterface
        fun requestIgnoreBatteryOptimizations() {
            runOnUiThread {
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    intent.data = Uri.parse("package:$packageName")
                    startActivity(intent)
                } catch (e: Exception) {
                    // Kuch OEMs par ye direct dialog exist nahi karta — safe fallback:
                    // app ki general battery settings screen khol do (ye sab phones
                    // par hoti hai, isliye kabhi crash nahi hoga)
                    try {
                        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        fallback.data = Uri.parse("package:$packageName")
                        startActivity(fallback)
                    } catch (e2: Exception) {
                        // Silently ignore, app crash nahi hogi
                    }
                }
            }
        }

        // ===================== MASJID-RADIUS (GEOFENCE) AUTO-SILENT =====================
        // Settings me "Masjid Aane Par Silent" mode choose karne par JS yahan
        // masjid ki lat/lng aur circle ka radius (meters) bhejta hai. Isse ek real
        // OS-level geofence register hoti hai (free Android Geofencing API —
        // Google Maps billing wali cheez se alag) jo app band/kill hone par bhi
        // circle ke andar-bahar detect karke phone khud silent/unsilent karti hai.
        @JavascriptInterface
        fun setMasjidGeofence(lat: Double, lng: Double, radiusMeters: Float) {
            GeofenceHelper.registerGeofence(context, lat, lng, radiusMeters)
        }

        // "Time Wala Silent" mode par wapas switch karne ya "Masjid Hataayein"
        // dabane par geofence hata deta hai.
        @JavascriptInterface
        fun removeMasjidGeofence() {
            GeofenceHelper.removeGeofence(context)
        }

        // Android 10+ par app background/killed hone par bhi geofence kaam kare,
        // iske liye "Allow all the time" location permission alag se chahiye.
        @JavascriptInterface
        fun hasBackgroundLocationPermission(): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                return ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_BACKGROUND_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            }
            return true // Android 9 aur neeche is alag permission ki zaroorat nahi
        }

        @JavascriptInterface
        fun requestBackgroundLocationPermission() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runOnUiThread {
                    ActivityCompat.requestPermissions(
                        this@MainActivity,
                        arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
                        BACKGROUND_LOCATION_PERM_CODE
                    )
                }
            }
        }

        // NOTE: "Add Your Masjid" verification ab free Email OTP (EmailJS) se
        // hoti hai, poori tarah index.html/JS ke andar hi — isliye ab is native
        // Firebase phone-OTP bridge ki zaroorat nahi rahi, is Android app ke
        // liye ab koi Firebase Android SDK / google-services.json bhi zaroori
        // nahi hai (Firestore web-JS SDK se, WebView ke andar, chalta rehta hai).
    }
}
