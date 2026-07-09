# Pray Mute — Android App (Ready Project)

## 🚀 Sabse Aasan Tareeka — Bina Kuch Install Kiye APK Kaise Milegi

Agar aapke paas Android Studio nahi hai / install nahi karna chahte, to
GitHub ka free robot (Actions) aapke liye APK khud bana dega — sirf browser
chahiye.

1. https://github.com par free account banayein (agar nahi hai).
2. Naya repository banayein (koi bhi naam, e.g. `praymute-app`) — **Public**
   rakhein taaki free build mile.
3. Repository ke andar "Add file" > "Upload files" par click karke is poore
   `PrayMute` folder ke andar ka **sara content** (jitni bhi files/folders
   hain, sab ek saath) drag-and-drop kar dein. "Commit changes" dabayein.
4. Upar "Actions" tab par jaayein — ek build apne aap start ho jaayega
   (2-5 minute lagte hain). Green tick ✅ ka wait karein.
5. Us build entry ke andar "Artifacts" section mein **PrayMute-app** naam
   ki file milegi — usse download karein, andar `app-debug.apk` hoga.
6. Ye `.apk` file apne Android phone mein bhejein (WhatsApp/Drive/USB se) —
   phone mein "Unknown apps install" allow karke install kar lein. Bas, app
   chalu ho jaayegi aapke phone par.

Ye APK **testing ke liye** hai (debug build). Play Store par daalne ke liye
uske baad "signed release build" banana hoga — us step par bhi help kar
dunga jab test ho jaaye.

---

## ⚠️ Sabse Zaroori Baat — Firebase Config Abhi Khaali Hai!

Aapki HTML file mein `firebaseConfig` object abhi bhi placeholder values pe hai
(`YAHAN_APNI_API_KEY_DALEIN` waghera). Iska matlab:

- **Masjid Add karna, Masjid ka time change karna, Admin login** — ye sab
  features Firebase se connect hote hain. Jab tak aap apna khud ka Firebase
  project bana kar real config nahi daalenge, ye kaam NAHI karenge.
- Location: `app/src/main/assets/index.html` file mein dhundo `firebaseConfig`
  (search karein "YAHAN_APNA").

### Firebase set karne ke steps:
1. https://console.firebase.google.com par jaake naya project banayein.
2. Project ke andar "Firestore Database" enable karein.
3. "Authentication" mein "Email/Password" sign-in method enable karein
   (admin login ke liye).
4. Project Settings > General > "Your apps" mein "Web app" add karein —
   wahan se aapko config object milega (apiKey, projectId, waghera).
5. Wo config copy karke `firebaseConfig` object mein paste kar dein.
6. Firestore > Rules tab mein wahi rules paste karein jo HTML file ke
   comments mein already likhi hui hain (upar dekhein).

Iske bina app khulega, UI dikhega, lekin masjid add/edit/admin panel kaam
nahi karega — sirf isi wajah se.

---

## 📧 Free Email OTP Setup (zaroori, verna "Add Your Masjid" ka OTP nahi jaayega)

**Purani dikkat (phone-SMS OTP):** Pehle "Add Your Masjid" me contact-number
verify karne ke liye SMS OTP tha, lekin Firebase Phone Auth **hamesha paisa
maangta hai** (Blaze/paid plan + har SMS ka charge, koi lifetime-free option
nahi). Isliye ab phone-SMS OTP poori tarah **hata diya gaya hai.**

**Naya Fix (100% free, lifetime):** Ab verification **Contact Email** par
hoti hai — ek 6-digit code email par jaata hai, [EmailJS](https://www.emailjs.com)
(free plan: 200 email/month, koi credit card nahi chahiye) ke through. Ye
poori tarah free hai, kabhi bill nahi aayega.

### Setup ke 4 step (ek baar karna hai):
1. https://www.emailjs.com par free account banayein (sirf email se sign up
   ho jaata hai).
2. Dashboard me **Email Services → Add New Service** — apna Gmail (ya koi
   bhi) email connect karein. Isse ek **Service ID** milega.
3. **Email Templates → Create New Template** banayein — subject aur body me
   kahin bhi `{{otp_code}}` likh dein (jaise: "Aapka verification code hai:
   {{otp_code}}") aur "To Email" field me `{{to_email}}` daalein. Isse ek
   **Template ID** milega.
4. **Account → General** tab me apni **Public Key** milegi.

Ye teeno (Service ID, Template ID, Public Key) copy karke `index.html` file
me dhundo (search karein "YAHAN_APNA") aur teeno jagah paste kar do:
```
app/src/main/assets/index.html  →  EMAILJS_PUBLIC_KEY, EMAILJS_SERVICE_ID, EMAILJS_TEMPLATE_ID
```
GitHub par upload kar rahe ho to bas is file ko edit karke (GitHub website
par hi "pencil" icon se edit ho jaata hai) teeno values daal ke commit kar
dena — dobara poora zip upload karne ki zaroorat nahi, sirf yahi ek file.

Iske bina app khulega, "Send Code" button dabane par status me likha aayega
"Email OTP abhi set up nahi hua" — bas isi ka matlab ye 4 steps baaki hain.

**Firebase (Firestore + admin password login) pehle jaisa hi hai** — usme
kuch badla nahi, wo `firebaseConfig` waala part already sahi hai.

---

## Naya Kya Add Kiya Gaya Hai (Real Native Features)

Original HTML sirf ek website/PWA ki tarah kaam karta tha jisme comment mein
khud likha tha: *"browser phone ko actual Silent/DND mode mein nahi daal
sakta"*. Isliye maine iska native Android wrapper banaya aur ek asli feature
add kiya:

- **Real Auto-Silent (DND) toggle** — Ab jab app Android ke andar chalti
  hai, to "Phone Silent Kar Diya" button dabane par phone **sach mein**
  Silent/Vibrate mode (aur Do Not Disturb) mein chala jaata hai, aur set kiye
  gaye time ke baad khud-ba-khud wapas Normal mode mein aa jaata hai. Ye sirf
  ek naya "Settings" screen mein button se ek baar permission maangega
  ("Allow Auto-Silent Permission") — Android ka niyam hai ki ye permission
  user ko khud allow karni padti hai (koi bhi app chhup ke nahi le sakti).
- App icon, splash screen (loading screen), aur launcher name "Pray Mute"
  set kar diya gaya hai.
- Location, Notification, aur Do-Not-Disturb — teeno zaroori Android
  permissions manifest mein add kar di gayi hain.

## 🆕 Naya Feature: Masjid Aane Par Auto-Silent (Location-based)

Ab Settings page me 2 button hain — jo pasand ho wahi ON rakhein:
- **"Time Wala Silent"** — jaisa pehle se tha, Azan/Jamaat ke exact time par.
- **"Masjid Aane Par Silent"** — masjid ki location par ek circle (⭕) set karo
  (map par tap/drag karke pin lagao, slider se circle ka size 50m–1000m tak
  chota-bada karo). Us circle ke **andar aate hi phone khud Silent**, **bahar
  niklte hi khud wapas Normal**.

Map ke liye Google Maps nahi, **OpenStreetMap (Leaflet)** use kiya hai — kyunki:
- **Google Maps JS/SDK API free nahi hai** — usme Google ka billing account
  attach karna zaroori hai (₹0 se shuru hota hai, $200/month tak free credit
  milta hai, uske baad paisa lagta hai, aur bina billing account ke map hi
  nahi khulta).
- **OpenStreetMap/Leaflet 100% free hai, koi API key/billing nahi chahiye** —
  isliye isi se map picker banaya.
- Circle ke andar-bahar detect karna (Geofencing) alag cheez hai — ye
  Android ki apni built-in Geofencing API se hota hai (Google Play services
  ke through), jo **hamesha free hai**, chahe map kisi ka bhi ho.

Isse 4 naye files add hui hain: `GeofenceHelper.kt`, `GeofenceBroadcastReceiver.kt`,
aur `index.html` + `MainActivity.kt` + `AndroidManifest.xml` + `build.gradle` me
chhote additions (koi purana code hataya/badla nahi gaya hai).

Android 10+ par app band/background me bhi ye kaam kare, iske liye ek extra
"Allow all the time" location permission button bhi settings me apne aap dikhta
hai jab zaroorat ho.

---

## Kya Kaam Nahi Kiya Gaya (Scope se bahar, agar chahiye to bata dena)

- **Background scheduling**: Abhi reminders tabhi trigger honge jab app
  khuli hui hai (foreground mein). Agar app band/kill kiya jaaye to bhi
  automatically reminder aaye — iske liye alag se AlarmManager/WorkManager
  wala background system banana padega. Bata dena agar ye bhi chahiye,
  agle step mein bana dunga.

---

## APK/AAB Kaise Banayein (Play Store ke liye)

Ye ek standard Android Studio Gradle project hai.

1. **Android Studio** install karein (free): https://developer.android.com/studio
2. Is poore `PrayMute` folder ko Android Studio mein **Open** karein
   (File > Open > PrayMute folder select karein).
3. Gradle sync hone dein (pehli baar internet chahiye, dependencies download
   hongi).
4. **Testing ke liye**: Build > Build APK(s) — banaa hua APK apne phone mein
   daal kar test kar sakte hain.
5. **Play Store ke liye (AAB)**:
   - Build > Generate Signed Bundle / APK > **Android App Bundle** choose
     karein.
   - Naya keystore banayein (ye file sambhal kar rakhein — future updates ke
     liye zaroori hai, kho gayi to app update nahi kar paayenge).
   - `.aab` file generate hogi — yahi file Play Console pe upload karni hai.
6. https://play.google.com/console par jaake ($25 one-time registration fee)
   naya app banaye, store listing (screenshots, description, privacy policy
   link) bharein, aur `.aab` upload karke submit kar dein.

---

## Project Structure
```
PrayMute/
├── app/
│   ├── src/main/
│   │   ├── assets/index.html      ← aapki original app (thoda modified)
│   │   ├── java/.../MainActivity.kt ← WebView + real Silent/DND bridge
│   │   ├── res/                   ← icon, colors, splash theme
│   │   └── AndroidManifest.xml    ← permissions
│   └── build.gradle
├── build.gradle
└── settings.gradle
```

Package name: `com.praymute.app` (chahen to build.gradle + AndroidManifest
mein badal sakte hain, launch ke baad ye badalna mushkil hota hai isliye
abhi hi final kar lein).
