# YESMIN AI

A starter native Android AI assistant project using Kotlin, Jetpack Compose and Google Gemini.

## Features implemented
- Gemini text chat through the official Generative Language REST endpoint.
- API key and model ID settings.
- Hindi speech recognition (Android SpeechRecognizer) and text-to-speech.
- Launch YouTube search and selected installed apps through Android intents.
- Skills list and a basic Gemini-powered coding prompt screen.
- Dark purple Compose interface.

## Important limitations
- This is a first functional starter build, not a fully autonomous Jarvis.
- The API key is stored in app-private SharedPreferences for this starter. For a production release, use Android Keystore-backed encryption or a secure backend; never publish an APK with your own key embedded.
- Voice recognition availability and voice quality depend on the Android device and installed speech services.
- Android restricts background listening and cross-app control. App launching requires user action and installed apps.
- Weather, reminders, web search, durable memory, file execution, and advanced automation are not implemented yet; the Skills page lists planned capabilities.

## Build
See TERMUX_BUILD_GUIDE.md. Android Studio or AndroidIDE is generally the easiest way to build a native Android Gradle project.
