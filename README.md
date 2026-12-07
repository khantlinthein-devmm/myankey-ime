# MyanKey Android IME

Android InputMethodService supporting English QWERTY, Burmese Unicode, and Myanglish phonetic transliteration with Room SQLite User Learning and Bigram Next-Word Prediction.

## Option A: Build APK automatically on GitHub (No Android Studio needed)
1. Create a GitHub repository and upload the contents of this folder.
2. Open the **Actions** tab -> **Build MyanKey Debug APK** -> **Run workflow** (or push to main).
3. Download `MyanKey-debug-apk` (`app-debug.apk`) from the workflow run artifacts.

## Option B: Build APK locally in Android Studio
1. Open this folder in Android Studio.
2. Sync Gradle, then click **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.
3. Install on your Android phone and enable in Settings -> System -> Languages & input -> On-screen keyboard -> Manage on-screen keyboards -> Enable MyanKey.
4. Or install via ADB:
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   adb shell ime enable com.myankey.ime/.BurmeseKeyboardService
   adb shell ime set com.myankey.ime/.BurmeseKeyboardService
