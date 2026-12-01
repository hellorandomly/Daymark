# Daymark V2 (Experimental)

Daymark V2 is a local-first task and focus app, rebuilt from scratch for the `ExperimentalV2` branch. It is designed around a small next step, calm visual hierarchy, and useful reminders without full-screen interruptions.

## The experience

- **Desk** puts one current task first, offers quick capture, and starts a 25 minute focus block.
- **Timeline**, **Collections**, and **Completed** live in the Atlas sheet behind **More**.
- The bottom dock centers **Add**, **Search**, and **More**. Search covers task names, notes, and collections.
- Tasks can have notes, a collection, and an optional date and time. Light and dark palettes are available.

## Reminders and focus

A scheduled task posts a regular, dismissible notification to the notification shade when it is due. It offers **Focus 25 min**, **Done**, and **10 minutes**.

Starting focus creates an ongoing countdown notification with **Pause**, **Resume**, **+5 min**, and **Done** actions. It uses Android's chronometer and requests promoted-ongoing presentation on supported Android versions, which compatible device software can surface in compact status areas such as OPPO Aqua Dynamics. The exact island presentation is controlled by the phone and its notification settings. When a focus block ends, Daymark posts a completion prompt.

Alarms are restored after reboot. When exact-alarm access is unavailable, Daymark falls back to Android's inexact idle-aware alarm.

## Data and build

V2 stores tasks and focus sessions locally in `daymark_v2.db`. It does not automatically import V1 reminders; V1 data remains isolated.

Open the project in Android Studio and sync, or run:

```sh
./gradlew :app:assembleDebug
```

The debug APK is created at `app/build/outputs/apk/debug/app-debug.apk`.
