# Daymark

Daymark is a local Android reminders app built with Kotlin, Jetpack Compose, Room, and Android alarms.

## Build and run

Open this folder in Android Studio and sync. The project uses API 37 to compile and supports Android 8 and newer. With the Android SDK and a compatible JDK available, run `gradlew.bat :app:assembleDebug` on Windows. The debug APK is created at `app/build/outputs/apk/debug/app-debug.apk`.

## Try a full-screen alert

1. Open the reminder editor, add a date and time a few minutes ahead, and select **Alert · Full screen**.
2. Allow notifications. In Daymark settings, check **Exact alarms** and **Full-screen alerts**. Android manages these independently.
3. Lock the phone and wait for the alert. On an unlocked phone or when Android blocks a full-screen launch, tap the notification to open the alert page.
4. Tap **Done**, **Snooze 10 min**, or **More snooze options**. Snoozing an occurrence leaves its recurrence schedule intact. Enable **Hide alert details on lock screen** in Daymark settings to mask the title and note.

Full-screen wake behavior depends on Android and device settings. Without exact alarm access, Android can delay the fallback notification. All-day dates currently use 9:00 AM local time for alerts. Existing reminders retain their data and migrate to notification-only mode.

Type a reminder such as “Submit report tomorrow at 6 pm” to preview the interpreted schedule. The Lists tab supports adding and renaming custom lists.
