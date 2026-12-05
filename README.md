# Game Booster (Android Kotlin + Jetpack Compose)

## Included Features
- **Live System Telemetry**: Real-time RAM usage, free internal storage, battery charge, and battery temperature (°C).
- **Gaming Mode Presets**:
  - **Do Not Disturb (DND)** toggle to silence notifications/calls while gaming.
  - **Brightness Boost** preset (85%) and automatic media volume adjustment.
  - **Keep Screen On** during sessions.
- **Floating HUD Overlay**: Draggable real-time overlay displaying live FPS (`Choreographer`), RAM %, and battery temperature.
- **Game Launcher**: Automatically detects installed games (`CATEGORY_GAME`) with an option to show all apps and launch them with your active presets.

## How to Build the APK in Android Studio
1. Extract `GameBoosterApp.zip`.
2. Open **Android Studio** -> **Open** -> select the `GameBoosterApp` folder.
3. Let Gradle sync finish (requires JDK 17 and Android SDK 35).
4. Connect your Android phone via USB (with USB Debugging enabled) and click **Run**, OR go to **Build > Build Bundle(s) / APK(s) > Build APK(s)** to generate `app-debug.apk`.
