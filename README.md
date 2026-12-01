# DESI JARVIS AI – Android Personal Assistant

Native Kotlin + Jetpack Compose Android application built with a futuristic dark cyan/azure HUD interface, Hindi/Hinglish/English conversational AI, safe phone controls, and live web retrieval.

## Key Features
- **AI Brain (Firebase AI Logic + Gemini 3.8 Flash)**: Natural Hindi, Hinglish, and English multi-turn conversation with persistent local Room chat history and streaming replies.
- **Zero Exposed API Keys**: Uses **Firebase AI Logic** (`Firebase.ai`) and **Firebase App Check** (`DebugAppCheckProviderFactory` in debug / `RecaptchaAppCheckProviderFactory` in release). No Gemini API key is ever stored in the APK or GitHub.
- **Offline Core Fallback**: Automatically switches to `OfflineCommandProcessor` when offline so battery checks, flashlight, date/time, connectivity checks, volume controls, app launching, and basic math still work.
- **Voice Assistant**: Hindi Male AI Voice via Android `TextToSpeech` (with pitch/rate tuning and local voice picker), `SpeechRecognizer` voice commands, mute toggle, and visible foreground wake word detection for **"Hello Radhe Radhe Bhai"**.
- **Safe Mode Phone Controls**: Battery telemetry, rear flashlight ON/OFF, safe app launching via `<queries>`, media volume controls, connectivity status, and date/time — protected by Safe Mode confirmation cards and an audit log.
- **Live Internet Features**: Open-Meteo live Weather, Google News RSS headlines, Wikipedia summaries, and safe Google / YouTube search intents.

## Security & Privacy Guarantees
- **Safe Mode ON by default** with explicit **Allow / Cancel** confirmation before sensitive actions.
- **No root access**, **no bootloader unlocking**, **no Android OS modifications**.
- **No hidden background surveillance**: microphone and wake word only run visibly when toggled by the user.
- **No unauthorized access or deletion** of personal files, photos, contacts, or SMS.

## Android Studio Setup
1. Open the project root in **Android Studio** (AGP 9.x / Kotlin / JDK 17+).
2. Ensure `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` are present from Firebase provisioning.
3. Sync Gradle and run on Android 14+ (supported down to Android 7.0 / API 24).
4. Grant Microphone permission only when using voice commands or the foreground wake word toggle.
