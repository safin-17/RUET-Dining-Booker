<p align="center">
  <img src="assets/app-icon.png" alt="RUET Dining Booker Icon" width="128" />
</p>

<h1 align="center">RUET Dining Booker</h1>

<p align="center">
  An Android companion app for the <strong>RUET Student Portal</strong> that asks you daily at your chosen time with a full-screen alarm &amp; custom sound, lets you pick your meal, and automatically books your dining token on your behalf.
</p>

<p align="center">
  <a href="https://github.com/safin-17/RUET-Dining-Booker/releases/latest">
    <strong>Download Latest APK (v1.5.0)</strong>
  </a>
</p>

---

## Features

- **Daily Full-Screen Alarm Prompt:** Fires at your exact scheduled time (survives Doze and device reboots), wakes the lock screen / pops over other apps, and lets you choose **Lunch**, **Dinner**, or **Lunch & Dinner** right on that screen.
- **Customizable Alarm Sounds (30s Ringing):**
  - 4 built-in sounds (**Warm Chime**, **Dining Bell**, **Morning Alarm**, **Soft Marimba**)
  - Phone defaults (**Phone Default Alarm**, **Phone Default Ringtone**)
  - Pick any **phone ringtone / alarm** or **audio file (MP3 / WAV)** from your device
  - Continuous 30-second alarm ringing + vibration with a one-tap **Mute Sound** button.
- **Live Portal Sync & One-Tap Auto-Booking:** Syncs your **Dining Wallet** balance, **Next Meal Date**, and live meal options directly from `https://students.ruet.ac.bd/student/dining` using your own authenticated session.
- **Privacy First:** Runs 100% locally on your phone — your credentials and cookies never leave Android's WebView.

## Quick Setup

1. Download **`RUET-Dining-Booker-v1.5.0.apk`** from [**Releases**](https://github.com/safin-17/RUET-Dining-Booker/releases/latest) and install it on your Android phone (Android 7.0+).
2. Open the app → tap **Open Portal / Sign In** → log in with **"Keep me signed in"** checked.
3. On the **Schedule** tab, set your reminder time, choose your preferred **Reminder Sound**, and turn on **Daily Ask Reminder** (grant Notifications, Exact Alarms, Full-Screen Popups, and Overlay permissions if prompted).
4. Tap **Test Reminder Now** to try the full-screen alarm and booking flow immediately.

## Building from Source

Requires JDK 17 and Android SDK Platform 34 + Build Tools 34.0.0:

```powershell
.\generate_icons.ps1
.\generate_sounds.ps1
.\build.ps1
```
