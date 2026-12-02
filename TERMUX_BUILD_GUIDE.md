# Build guide for Android phone

## Recommended phone-only route
Use AndroidIDE (or another Android Gradle IDE) to open the extracted project and build the debug APK. This is usually more reliable than a full Android SDK setup inside Termux.

## Termux attempt
1. Install Termux from a trusted source such as F-Droid.
2. Run:
   pkg update && pkg upgrade
   pkg install openjdk-17 git unzip wget
3. Extract the ZIP into a folder, for example:
   mkdir -p ~/YESMIN_AI
   unzip /sdcard/Download/YESMIN_AI.zip -d ~/YESMIN_AI
   cd ~/YESMIN_AI
4. This project uses Gradle 8.9 and Android Gradle Plugin 8.7.3. A compatible Android SDK (platform 35 and build-tools) is required. Termux package availability for the full Android SDK varies by device and repository.
5. If you have a compatible SDK configured, set ANDROID_HOME and ANDROID_SDK_ROOT to its actual path, then run:
   gradle --version
   gradle :app:assembleDebug
6. If successful, the APK is:
   app/build/outputs/apk/debug/app-debug.apk

## If Termux cannot provide Android SDK
Open the project in AndroidIDE and use its Gradle build action, or use the included GitHub Actions workflow. Do not download random prebuilt SDK archives or run unknown scripts.

## Install
After a successful build, install the APK using the file manager. Android will ask you to allow installation from that source.

## Gemini setup
1. Create a Gemini API key from Google AI Studio.
2. Open YESMIN AI > Settings.
3. Paste the key and keep the model ID as gemini-2.0-flash unless your API access requires another supported model.
4. Save settings and open Chat.

Never share your API key or commit it to GitHub.
