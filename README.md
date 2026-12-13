# VidGrab — Android Video Downloader

Kotlin + Jetpack Compose app. Kisi bhi website (YouTube samet) se videos download karo, offline dekho.

## Features
- **YouTube + 1000+ sites**: Instagram, Facebook, X, Vimeo, Dailymotion, Reddit, direct MP4/HLS links (yt-dlp engine)
- **Quality picker**: Best / 4K / 1080p / 720p … / Audio only, size ke estimate ke saath
- **Background downloading**: WorkManager foreground jobs. App band ho tab bhi download chalta rehta hai, aur reboot/process kill ke baad wapas start ho jata hai
- **Progress notifications**: live % aur ETA, notification se hi **Pause / Cancel**, aur complete hone par tap karke play
- **Pause / Resume / Retry**: `.part` file se resume hota hai
- **Built-in browser**: koi bhi site browse karo. Page par chalne wale video streams (mp4/m3u8/mpd) apne aap detect hote hain, aur "Smart detect" poore page ko analyze karta hai
- **Share to download**: YouTube ya kisi bhi app me Share → VidGrab
- **Offline library**: grid view, search, thumbnails (offline bhi), watch-progress bar, Share, Save to Gallery, Delete
- **Media player (ExoPlayer / Media3)**: speed control, ±10s seek, audio/subtitle tracks, fullscreen rotate, jahan chhoda tha wahin se resume, **background playback** lock-screen controls ke saath
- **Settings**: sirf Wi-Fi par download, background play on/off, storage usage, **yt-dlp engine update** (jab sites badal jayein)

## Build kaise karein
1. **Android Studio (Ladybug ya naya)** install karo.
2. `File → Open` → yeh `VidGrab` folder chuno. Gradle sync hone do (pehli baar dependencies download hongi).
3. Phone connect karo (USB debugging on) → ▶ **Run**.
4. APK banane ke liye: `Build → Build APK(s)`. Output `app/build/outputs/apk/debug/` me milega
   (`app-universal-debug.apk` sab phones par chalega, `arm64-v8a` wala size me chhota hai).

Command line se: `./gradlew assembleDebug`

> Pehli baar app khulne par engine (Python + yt-dlp) extract hota hai, isme ~5–10 second lagte hain.

## Project structure
```
app/src/main/java/com/vidgrab/app/
├── VidGrabApp.kt / Graph.kt / MainActivity.kt
├── engine/      Engine (yt-dlp init/update), VideoInfoFetcher (formats → quality options)
├── download/    DownloadWorker (background + notification), DownloadController, Notifier, Receiver
├── data/        Room DB (VideoEntity, VideoDao)
├── player/      PlayerActivity (ExoPlayer UI), PlaybackService (background playback)
└── ui/          Home, Browser, Downloads, Library, Settings (Compose, dark theme)
```

## Notes
- Downloads app ke private folder `Android/data/com.vidgrab.app/files/Movies/VidGrab` me save hote hain, isliye storage permission nahi chahiye. Gallery me chahiye to Library → ⋮ → *Save to gallery* (Android 10+).
- Agar kisi site se download fail ho, to pehle **Settings → Update engine** try karo.
- Agar Gradle `youtubedl-android` version resolve na kare, to `app/build.gradle.kts` me latest version daalo
  (https://github.com/yausername/youtubedl-android).
- Google Play YouTube downloaders allow nahi karta, isliye yeh app APK se ya F-Droid jaise store se distribute karo.
- Sirf wahi content download karo jiska aapke paas haq ya permission ho. Platforms ki Terms of Service ka dhyan rakho.
