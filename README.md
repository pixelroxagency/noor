# Noor — Android App

**নূর** — Islamic prayer app for Android, converted exactly (হুবহু) from the
Noor web app. Kotlin + Jetpack Compose + Material 3, single module, package
`io.pixelrox.noor`.

> **Status: source complete, NOT yet built.** No Gradle build has been run on
> this machine (builds are blocked here by a system security check), and no
> APK exists yet. The first build must happen in Android Studio — see below.
> No code has been pushed anywhere; there is no GitHub repo yet (see
> "Publishing to GitHub").

## Quick start — build the APK in Android Studio

1. **Create the empty GitHub repo first** (see "Publishing to GitHub" below),
   or just open this folder directly — the repo step is not needed to build.
2. Open **Android Studio** (Hedgehog / Ladybug or newer) → **Open** →
   select the `noor-android` folder.
3. Let Gradle sync (the Gradle wrapper — `gradlew`, Gradle 8.11.1 — is
   included in this tree, so no local Gradle install is needed).
4. Connect a phone (or start an emulator, API 26+) and press **Run**,
   or **Build → Generate Signed App Bundle / APK**.
5. On first launch, grant the permission prompts: **Notifications**
   (Android 13+), **exact alarms** (for azan), and **Location** (only if you
   enable the GPS switch in Settings).

Minimum SDK 26 (Android 8.0), target SDK 34. Version 1.0.0 (versionCode 1).

## What is inside (mirrors the web app)

Footer has exactly **4 items** — Home, Islamic Library, Others, Settings.
Home has **no menu shortcuts** — only Hijri date, next-prayer countdown,
today's timetable, forbidden times, Dua of the Day.

| Area | Features |
|---|---|
| **Home** | Live prayer times (Aladhan), next-prayer countdown ring ticking every second, today's timetable, forbidden times (sunrise +20 min, zenith Dhuhr−5 min, sunset −20 min; Sahih Muslim 831 / Bukhari 581), Dua of the Day, Ramadan banner in Ramadan |
| **Prayer** | Prayer tracker (streak, 7-day bar graph, monthly %), qaza ledger (missed auto-adds, made-up clears), monthly timetable, 6 azan voices + Fajr smart alarm (exact alarms via AlarmManager, rescheduled on boot), home-screen widget (Glance) + in-app live widget preview |
| **Quran** | All 114 surahs (AlQuran Cloud), Arabic Uthmani + Bengali translation, per-ayah audio (Mishary Rashid Alafasy, Media3, auto-advance + highlight), tafsir (Bengali Fathul Majid, English Ibn Kathir fallback), word-by-word meaning + audio, hifz mode (flashcards, quiz, slow audio, progress), bookmarks, ayah notes, last-read position, khatm tracker |
| **Hadith** | 8 books in-app (Bukhari 7563, Muslim 7563, Abu Dawud 5274, Tirmidhi 3956, Nasa'i 5758, Ibn Majah 4341, Muwatta Malik 1858, Nawawi's Forty 42), Arabic + Bengali, English fallback where Bengali is missing (labelled in the UI) |
| **Dua & Zikir** | 19 duas, titles + meanings in all 14 languages (Bengali-script transliteration kept as a pronunciation aid), favourites; Tasbih counters with today's total; Allah's 99 Names with meaning + pronunciation audio |
| **Others** | Qibla compass (sensor), Hijri calendar, zakat calculator with history (nisab 87.48 g gold / 612.36 g silver, 2.5%, user-entered prices — no live price), nearby mosques + halal food (OpenStreetMap/Overpass, 5 km), Ramadan mode (Sehri=Fajr, Iftar=Maghrib, fasting tracker), Hajj & Umrah guide, Makkah/Madinah live, step-by-step prayer learning + Al-Fatihah audio, Islamic AI assistant |
| **Settings** | 14 languages (see below), theme light/dark/auto, 5 colour palettes (deep teal, midnight blue, royal purple, forest green, maroon — each light + dark), 4 font sizes, calculation method, madhab Hanafi / Shafi'i / Ahl-e-Hadith (each with a short description of what changes — only Asr changes), city + real-time GPS switch, reminder lead time, adhan voice, Fajr alarm, numerals (Bengali/Latin), Gemini API key |
| **Offline** | Optional per-surah / per-hadith-page / per-surah-audio downloads (never automatic). Saved copies listed in the Library, deletable; readers fall back to the saved copy offline. Audio can also be saved to the phone's public Downloads folder. |

### Languages (14)

Bengali, English, Arabic, Hindi, Urdu, Indonesian, Turkish, Persian, Malay,
Hausa, Uzbek, Pashto, Somali, French — each with flag + country name in
Settings; RTL layout for Arabic, Urdu, Persian, Pashto. UI strings: 464 keys
× 14 locales (6,496 entries, all validated). The 19 dua titles + meanings
are translated in all 14 languages in `data/DuaData.kt`.

### APIs used (same public APIs as the web app)

- Prayer times + 99 Names: **Aladhan** (`api.aladhan.com`) — method 1
  (Karachi, labelled "Islamic Foundation Bangladesh"); school 0 = standard
  (Shafi'i, also Ahl-e-Hadith), 1 = Hanafi.
- Quran text/audio: **AlQuran Cloud** (`api.alquran.cloud`) + audio CDN
  `cdn.islamic.network/quran/audio/128/ar.alafasy/`.
- Tafsir: **Quran.com v4** (381 Bengali Fathul Majid, fallback 169 English
  Ibn Kathir abridged). Word-by-word: Quran.com v4 verses API.
- Hadith: **fawazahmed0/hadith-api** via jsDelivr CDN.
- Mosques / halal food: **Overpass API** (OpenStreetMap).
- AI assistant: **Google Gemini 1.5 Flash** — the user enters their own free
  API key in Settings (Google AI Studio). Without a key the assistant shows
  a setup prompt. The web app's assistant runs server-side; on Android the
  key lives on the device.

## Project structure

```
noor-android/
├── settings.gradle.kts / build.gradle.kts / gradle.properties
├── gradlew / gradlew.bat / gradle/wrapper/   # Gradle 8.11.1 wrapper
├── gradle/libs.versions.toml          # version catalog
├── .gitignore
├── README.md
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/io/pixelrox/noor/
        │   ├── MainActivity.kt / NoorApp.kt
        │   ├── navigation/NoorNav.kt          # routes + 4-item footer
        │   ├── ui/theme/                      # palettes, typography, font sizes
        │   ├── ui/home/  ui/prayer/  ui/quran/  ui/hadith/  ui/dua/
        │   ├── ui/tasbih/  ui/names/  ui/library/  ui/others/
        │   ├── ui/settings/  ui/assistant/  ui/components/
        │   ├── data/                          # Settings, Prayer, Quran, Hadith,
        │   │                                  # Dua (+DuaData), Tracker, Download,
        │   │                                  # Zakat, Tasbih, Mosque, Assistant
        │   ├── data/api/  data/model/         # Retrofit services + models
        │   ├── media/AudioPlaybackService.kt  # Media3
        │   ├── notifications/                 # AzanScheduler, receivers, worker
        │   ├── widget/                        # Glance widget
        │   └── util/LocaleHelper.kt
        └── res/
            ├── values*/strings*.xml           # 14 locales, 154 files
            ├── values/colors.xml  values/themes.xml
            ├── drawable/ic_launcher_foreground.xml
            ├── mipmap-anydpi-v26/             # adaptive launcher icon
            └── xml/                           # widget info, backup rules
```

64 Kotlin files (~12,100 lines), 154 strings files, 239 files total (audited 2026-12-03 for Google AI Studio compatibility).

## Publishing to GitHub (Boss — your step)

Muse cannot create GitHub repos. Please create the empty repo yourself:

1. On github.com → **New repository** → name it (suggested: `noor-app` or
   `noor-android`) → **Public or Private** as you like → **do NOT**
   initialise with README/.gitignore (keep it empty).
2. Then, from this folder on a machine with git:
   ```bash
   git init
   git add .
   git commit -m "Noor Android app v1.0.0 — initial source"
   git branch -M main
   git remote add origin https://github.com/<your-account>/<repo-name>.git
   git push -u origin main
   ```
3. Open the repo in Android Studio (or clone it there) and build the APK
   as above.

Suggested package/application ID is `io.pixelrox.noor` — rename it in
`app/build.gradle.kts` (`namespace` + `applicationId`) and the manifest
package if you prefer another name, before the first release build.

## Import into Google AI Studio (edit there, build the APK there)

This project was audited against the official AI Studio Android docs
(`aistudio.google.com/docs/aistudio-android`) on 2026-12-03 and fixed to
fit them: single module + single activity, Kotlin + Jetpack Compose only
(zero Java files, zero XML layouts), no NDK, no Wear OS / Android TV,
client-side only, Gradle Kotlin DSL, Material 3. The only XML layout the
project ever had (`res/layout/widget_preview.xml`, the widget's placeholder)
was removed — the widget is 100% Glance/Compose and renders on first
update. The Gradle wrapper (8.11.1) is included.

**Steps (after the code is on GitHub):**

1. Open [Google AI Studio → Build mode](https://aistudio.google.com/apps).
2. In the platform picker select **Android**.
3. Click **+ (Add files)** in the prompt box → **Import from GitHub** →
   pick the `noor-app` / `noor-android` repo. The agent imports the
   project, builds it, and opens the **browser emulator**.
4. Iterate in the chat panel ("make the countdown bigger", "add a
   reciter", …) or edit code directly in the **Code** tab. Each change
   rebuilds and the emulator refreshes automatically.
5. **Install on a real phone:** click **Install on Device** in the preview
   panel → pick your phone in the browser's USB picker. Needs: Chrome or
   Edge (WebUSB), a USB cable, and **Developer Options + USB Debugging**
   enabled on the phone. Accept the "Allow USB debugging" prompt. The APK
   installs and launches automatically — no local ADB or Android Studio
   needed.
6. **Publish for testing:** **Settings → Publish → Publish to Play
   Store**. Needs a Google Play Developer account (one-time $25) and a
   completed developer profile. AI Studio signs the APK and publishes to
   the **internal testing track** (up to 100 testers). Production releases
   must be done directly in the Play Console.

**What to expect in the browser emulator (limits):**

- **GPS is simulated** — the GPS switch in Settings will use the
  emulator's simulated location, not your real one. Prayer times will
  follow the simulated position. On a real phone GPS works normally.
- **No camera, NFC, Bluetooth, or Google Play services** in the emulator.
  The app does not use Play services at all (location via framework
  `LocationManager`, maps via Overpass/OSM over HTTP), so nothing breaks.
- **Makkah/Madinah live** (WebView) needs internet — the emulator has it.
- **Exact alarms** (azan) need the "Alarms & reminders" permission — the
  app asks for it; grant it on the device.
- **The home-screen widget cannot be placed in the emulator** (no
  launcher); use the in-app live widget preview instead.
- **Gemini key:** the assistant asks for your own free Gemini key in
  Settings (in-app entry; no key is embedded in the code). AI Studio's
  recommended path is Firebase AI Logic, but this app does not use
  Firebase — the in-app key works as-is.

**One caveat:** AI Studio's docs say **GitHub export is not yet available
for Android projects** (ZIP download only). Import from GitHub works, but
do not assume two-way GitHub sync works for Android — keep your local /
Android Studio copy as the source of truth, and re-import (or download
the ZIP) after making changes elsewhere.

## Verify on first run (real phone needed)

These were implemented from the web app's verified behaviour but could not
be tested here (no build, no device). Check each on the phone:

1. **First build** — watch the first `./gradlew assembleDebug` for compile
   errors (Compose/Material3/Media3/Glance API usage, the `TextToSpeech`
   init lambda in `NamesScreen`, `mutableFloatStateOf` in `TasbihScreen`).
2. **Azan audio URLs — two different sources are currently used and at
   least one pattern is unverified**: the alarm receiver streams
   `https://www.islamcan.com/audio/adhan/azan{N}.mp3` (N = 1..6) while the
   Settings voice preview streams
   `https://cdn.aladhan.com/audio/adhans/a{N}.mp3`. Confirm which pattern
   actually serves audio and make both use the verified one.
3. **Qibla compass** sensor accuracy; **GPS switch** changing times on
   location move (~500 m); **exact-alarm + notification permission** flows.
4. **Offline playback** — downloaded surah/audio/hadith page with mobile
   data off; audio saved to the Downloads folder.
5. **Makkah/Madinah live** — Makkah uses YouTube live embed `j5a0jTc9S10`;
   no verified YouTube embed ID was available for the Madinah (Sunnah TV)
   stream, so the Madinah tab loads `meccamadinahconnect.com/live` instead
   (no ID was invented). Verify both play.
6. **Word-by-word audio** — relative paths are prefixed with
   `https://verses.quran.com/`; verify against a live response.
7. **Halal food lookup** — the Overpass query was once slow/erroring in the
   web app; the screen has a retry button.
8. **Tafsir coverage** — Bengali Fathul Majid text for every ayah is
   unverified live (fallback to English Ibn Kathir is wired in).
9. **Hadith CDN coverage** — whether every number in each book exists on
   jsDelivr (the reader skips individual 404s gracefully).
10. **Widget** — Glance widget updates on schedule; its countdown only
    refreshes on update (it cannot tick every second — the in-app preview
    does).

## Known differences from the web app

- **Real push / background azan is now possible** (exact alarms +
  foreground audio) — the web app could only remind while open. The
  "in-app-only" wording is kept only where it still applies (widget
  countdown freshness).
- **AI assistant needs the user's own Gemini API key** (in-app setting);
  the web app's assistant ran server-side.
- **99 Names audio uses Android TextToSpeech (Arabic)** — the Aladhan
  endpoint carries no audio URL and no reliable per-name audio CDN was
  found; if no Arabic TTS voice is installed the play button explains so.
- **Learn-to-pray has no posture photos** — numbered step cards with
  icons; the web app's 4 generated posture images were not copied. Add
  images per step if Boss supplies them.
- **Dua content recreated** — the 19 duas (titles/meanings in 14
  languages) were written from the standard duas; the exact web-app dua
  list was not copied (source not accessible to this conversion). Verify
  the list against the web app before release.
- **Translations are agent-produced, not native-reviewed** — especially
  Hausa, Uzbek, Pashto and Somali religious vocabulary, and the dua
  translations. A native-speaker / scholar review pass is recommended
  before release.
- **Gradle wrapper is included** (`gradlew`, Gradle 8.11.1) — added during
  the Google AI Studio compatibility audit (the wrapper jar was taken from
  the local Gradle 8.11.1 distribution; the scripts are the standard Gradle
  8.11 templates). No build has been run with it here.
- **Widget placeholder layout removed** for AI Studio compatibility (see
  "Import into Google AI Studio" below): the widget is 100% Glance/Compose
  and renders its own content on first update, so no XML `initialLayout`
  is needed. To restore the classic placeholder, re-create
  `res/layout/widget_preview.xml` and re-add `previewLayout` /
  `initialLayout` in `res/xml/noor_widget_info.xml`.
- **Widget is real now** (Glance) instead of the web app's live preview.
