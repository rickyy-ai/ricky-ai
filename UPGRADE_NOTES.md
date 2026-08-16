# Rickyy Voice Assistant - Upgrade v1

This upgrade preserves the existing project flow and adds safe core improvements.

## Changes

1. Registered `ReminderReceiver` in `AndroidManifest.xml` so scheduled reminders can actually receive the alarm broadcast and show notifications.
2. Activated existing online modules in `MainActivity`:
   - Weather
   - News
   - Translation
   - Currency conversion
   - Knowledge lookup with AI fallback
3. Upgraded `VoiceForegroundService` so background conversation mode now tries the same local features before AI:
   - Calculator
   - Timer
   - Stopwatch
   - Notes
   - Memory
   - Reminders
   - Weather / News / Translation / Currency / Knowledge
   - Existing phone/app commands through `AssistantCommandRouter`
   - AI fallback when no local command matches
4. Added manager cleanup in activity/service destruction to avoid executor/handler resource leaks.
5. Removed generated Android Studio/build caches and `node_modules` from this upgrade package. Run Gradle Sync and `npm install` in the backend folder after extracting.

## Existing limitation kept unchanged

`AiApiClient.java` still uses the existing backend URL `http://10.224.33.85:3000/`. Change it if the backend machine IP changes. A later upgrade can make this configurable from the app UI and move production traffic to HTTPS.

## Validation performed

- AndroidManifest XML parsed successfully.
- Main layout XML parsed successfully.
- Java delimiter/structure sanity checks passed.
- Modified Java files passed a syntax-focused `javac` parse check (Android dependencies are not available in this environment, so a complete APK build was not performed here).

## Recommended install steps

1. Open the project in Android Studio.
2. Allow Gradle Sync to complete.
3. Build > Clean Project.
4. Build > Rebuild Project.
5. In `rickyy-ai-server`, run `npm install`.
6. Start backend with `npm start`.
7. Make sure the phone can reach the configured backend URL.
8. Uninstall the old app before testing this build if Android keeps old service/permission state.
