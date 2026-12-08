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


## Expo Android settings and typing screen

The Expo app in `mobile/` uses the Kotlin system keyboard from `app/`. Prebuild copies the keyboard, its resources, and the advanced settings into the generated Android project. Keep changes to the keyboard in `app/` and regenerate after editing it.

With Node.js 20.19.4 or later, JDK 17, Android SDK Platform 36, Build Tools 35.0.0 and 36.0.0, NDK 27.1.12297006, and CMake 3.22.1 installed:

```sh
cd mobile
npm ci
npm run prebuild
npm run android
```

Use this native build on an Android device or emulator. For an APK with the Expo bundle embedded, run `./gradlew :app:assembleRelease` from `mobile/android` (`gradlew.bat` on Windows). The default generated configuration signs the APK with the development key.

Open MyanKey, enable it in Android keyboard settings, and choose it as the active keyboard. In **Try typing**, tap the globe to select English, Burmese Unicode, or Myanglish. Hold the globe to open Android's system keyboard picker.
