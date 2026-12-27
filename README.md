# ORBI v5.0.0 — Living Mandir & Daily Companion (Android 8–17+ • Tablet • PC)

Welcome! Ye complete, standalone, GitHub-ready project hai jo **Android mobile (Android 8.0 se 17+ tak)**, **Android tablets / foldables**, aur **Laptop / PC (Windows, Mac, Linux, ChromeOS, iPad)** par bina heating aur bina lag ke smoothly chalta hai.

## ✨ Naye Upgrades (v5.0.0)

### 🛕 Living Devotion Mode (Mandir — 9 Deities)
- **Interactive Gaze & Head Tilt**: Screen par kahin bhi tap (ya PC par mouse move) karein — Bhagwan us taraf serenely dekhte hain, halka sar jhukate hain, aur blink karte hain!
- **Abhaya Ashirwad Mudra**: Deity ya screen tap karne par aashirwad haath uthta hai, golden halo glow karta hai, sacred sparkles udte hain, aur Pushpa Varsha hoti hai.
- **Auto 6:00 AM Subah Aarti & 6:30 PM Sandhya Aarti**: Samay hote hi saare diye jalte hain, ghanti bajti hai, Pushpa Varsha shuru hoti hai, aur Bhagwan aarti thali ko dekhte hue muskurate hain!
- **Dopahar Bhog & Shayan**: Bhog ke samay prasad ki taraf drishti; Shayan mein parda band aur touch karte hi darshan.
- **Apni Photo Support**: Custom deity photo par bhi tap karne se subtle tilt, golden halo aur flowers milte hain!

### 🐾 Daily Life Routines & Friend Meetups (All 19 Pets, Birds & Ocean)
- **Real Clock Daily Schedule** (Live ya test preview chips):
  - `6:00–7:30 AM`: ☕ **Morning Chai** (steaming kulhad + sipping animation)
  - `7:30–9:00 AM`: 🤸 **Morning Exercise** (headband + jumping jacks + energy sparks)
  - `9:00–12:00 PM`: 🌿 **Garden Walk** (NEW Lush Garden Park + butterfly!)
  - `12:00–2:00 PM`: 🍱 **Lunch Time** (food bowl + munching)
  - `2:00–4:30 PM`: ⚽ **Playtime** (bouncing playground ball!)
  - `4:30–6:30 PM`: 🍵 **Evening Chai** (sunset golden glow + teacup!)
  - `6:30–9:00 PM`: 🌆 **Evening Stroll** (glowing fireflies in garden!)
  - `11:00 PM–6:00 AM`: 😴 **Cozy Sleep** (nightcap + Zzz)
- **Friend Meetups**: Doosra companion beech-beech mein aakar **2.5–4 seconds** ke liye milta hai, wave karta hai, emote bubble share karta hai, aur wapas chala jaata hai! (`👋 Friend` button se turant test karein!)

### 🔋 Zero-Heat, Zero-Lag & Battery Optimized
- **Android 8.0 / 8.1 / 9 (API 26–28)** aur **low-RAM phones**: Automatically Eco mode (~15–18 FPS idle, ~6 FPS sleep, lower bitmap & particle caps) — hang ya lag nahi hoga!
- **Android 10–17+ (API 29–37+)**: `PowerManager.currentThermalStatus`, Battery Saver aur low-battery (<20%) auto-throttling!
- **Zero idle 120Hz wakeups**: Wallpaper throttled frames mein `Handler.postDelayed` use karta hai (Choreographer sirf active touch/animation par). Screen off ya hidden tab par **0% CPU**!

---

## 🚀 GitHub Par Upload Karke APK & PC App Kaise Banayein

1. GitHub par ek naya repository banayein (e.g. `ORBI-Living-Companion`).
2. Is zip ke saare files/folders repository root par upload / push karein (make sure `.github/workflows/build-orbi.yml` bhi include ho!).
3. **Actions** tab kholein → **Build ORBI (Android 8–17+ & Web PC/Tablet)** automatically chalega!
   - Future mein jab **Android 17 (API 37)** final SDK aayega, `Run workflow` par click karke `compile_sdk = 37` daal dein — bina code change kiye build ho jayega!
4. Run complete hone par **Artifacts** se download karein:
   - **`ORBI-v5.0.0-Android-Debug-APK`** → Mobile / Tablet par seedha install karein (Android 8.0 → 17+!).
   - **`ORBI-v5.0.0-Web-PC-Tablet-PWA`** → Extract karke `index.html` kisi bhi browser (Chrome/Edge/Safari/Firefox) mein kholein ya **Install App (PWA)** button dabayein!

---

## 🖥️ PC / Laptop Controls
- **Mouse move**: Deity & Pets eyes follow your cursor!
- **Click / Tap**: Blessing / Pushpa Varsha / Bell / Diya / Pet reaction
- **Double-Click**: 360° Flip (pets)
- **Keyboard**: `Space` = Action, `F` = Invite Friend / Aarti, `S` = Sleep / Shayan, `H` = Hide UI (pure wallpaper mode!)

---

## 📱 Project Structure
- `app/` — Complete Android Studio / Gradle Kotlin project (`minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`, forward-compatible to API `37+`)
- `web/` — Standalone cross-platform PC / Tablet / Mobile Web App & Installable PWA (zero build step!)
- `.github/workflows/build-orbi.yml` — Automated GitHub Actions APK + Web PWA builder
