# Upekkhā 5.55

Offline meditation, Buteyko practice and CP tracking for Mudita Kompakt. Kotlin, Jetpack Compose and Mudita MMD. Black text on white, with the status bar hidden throughout the app. Brightness follows Android system settings.

Install the release APK over v4, v3 or v2.1 without uninstalling. The application ID remains `org.breatheless.app`, the signing certificate is unchanged, versionName is `5.55`, and versionCode is `6`.

## Practice

The four tabs are **Sit**, **Breathe**, **Buteyko** and **Track**. They share the width evenly, with menu text kept left-aligned.

- **Sit:** adjustable length, settling or breathing warm-up, interval and ending bowls. Interval choices include every 15 seconds, 30 seconds, 1 minute and 2 minutes, as well as the longer intervals. Short intervals use alarm-clock scheduling when exact-alarm permission is available, avoiding the quota on ordinary idle alarms.
- **Breathe:** 4–7–8, coherent, box and custom patterns. Numeric settings use touch controls.
- **Buteyko:** Morning/Impromptu CP, Guided Buteyko, Diminished Breathing, Classical Buteyko, Breath hold reminder, Freestyle and saved practices.
- **Track:** combined history, CP trends over 7/30/90 days or all time, morning-only filtering, average/lowest/best/trend, pulse, symptom scores and walking data. Sessions can be deleted from history.

**Morning CP** opens ready to measure. The first accepted CP before breathing exercises, taken between 03:40 inclusive and 11:00 exclusive on the phone’s local clock, counts as that day’s morning reading. Quiet settling and pulse measurement may precede it. A qualifying CP at the start of a completed program counts too. Once that reading is recorded, or outside this window, the button reads **Impromptu CP**. Impromptu readings stay in the CP history and are excluded from morning-only statistics. A reading stopped before 11:00 keeps its measurement time when confirmed later. **Guided Buteyko** follows CP → original recording → five-minute recovery → CP. The recording moves to recovery on actual playback completion. The session screen observes immutable service snapshots, so touch and volume-button controls update its phase and buttons immediately.

**Diminished Breathing** and **Classical Buteyko** port the active stage order and durations from [Adam Shand’s breathe-less](https://github.com/adamshand/breathe-less), commit `0612c637dc9a8cf4c685217ce4ec9f526f615b8e`, under MIT. They use Upekkhā’s existing sounds. See [docs/ADAM-PROTOCOLS.md](docs/ADAM-PROTOCOLS.md) for exact layouts and attribution. Maximum pauses, their effort variants and the extended pause are recorded separately from CP and do not enter the CP chart. Pulse stages offer 15-second counting; longer counts and direct pulse adjustment are also available.

**Freestyle** is an ordered list of steps. Add a step, select its duration, move it up/down or remove it. Rounds repeat the displayed sequence. Changes are remembered without naming the practice. Existing v3 settings migrate to the same sequence. Save a setup as a named practice for its own home-page button; Edit opens its steps, rename and delete controls. Name entry is the only place that requires a text keyboard. Duration controls have six buttons: ±15 seconds, ±1 minute and ±10 minutes, displayed in minutes/seconds. Freestyle can also contain Sit and Breathe steps, including warm-up, interval bells, breathing patterns and cue choices. These settings belong to the individual step; changing them leaves the normal Sit and Breathe preferences alone. Custom breathing segments use ±1/±5 second controls up to 300 seconds each. Total practice limits are validated before saving.

After stopping a CP or maximum/extended pause with a volume button, small black tick/cross controls appear at the right edge, alongside the Kompakt’s volume keys. Volume up or the tick keeps the reading; volume down or the cross excludes it. These controls are hidden while measuring and after touch-only stops.

There is no before-practising popup. The supplied exercise instructions and links remain available in Settings. User-ended pauses have no prescribed hold target. Software limits exclude unattended measurements and are not practice goals.

Completed Buteyko sessions are saved once. **Quit session discards the entire incomplete session**, including any CP or pulse values already taken. Interrupted-session checkpoints from older versions are discarded rather than imported as new partial records. Previously saved historical data is retained and can be deleted in Track. Walking remains self-paced: Finish and save completes it deliberately; Quit or Back discards it without an automatic save.

## Sounds, reminders and data

Twenty tone choices include silence. Each block type, measurement stop and completion has an independent tone choice. Sound and vibration are independently enabled, with six vibration patterns and adjustable strength where hardware supports it. Effects may use Alarm, Media, Notification, Ringtone or System audio. Recordings and ambience use Media. Test controls are available in Settings; output remains subject to system volume, DND and hardware routing.

Morning CP reminders have an adjustable time and reschedule after reboot, app update and time changes. Tapping a reminder opens CP ready and never starts a hold. Exact reminders require Android’s alarm permission. DuraSpeed guidance remains available on supported phones.

**Breath hold reminder** opens its interval control each time. Confirm starts the supplied sound effect at that interval; the dialog and ongoing notification provide Stop. It uses the selected effects channel, exact alarms and a short wake lock only during playback. It writes no practice records. System volumes, DND, exact-alarm access and device power management still apply.

The app has no internet permission. A JSON backup contains practice records, other pauses, saved templates, freestyle order/rounds and settings. Combined backup schema 5 accepts schema 3–5 files, legacy BreatheLess/Upekkhā 1–2.1 files and Nikka backups. Old comments and habit data remain preserved for backup compatibility, without habit screens. Storage writes are atomic; no private signing files are packaged or committed.

## Build and verification

Requires JDK 17, Android SDK platform 36 / Build Tools 36.0.0, and Gradle 8.14.3 (wrapper supplied). Minimum/target Android API is 31, matching the Kompakt.

Restore the original private signing backup to `signing/breatheless-update.p12` and `signing/password.txt`, alias `breatheless-update`. Packaging refuses to use a replacement signing identity. Never publish those files.

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug assembleRelease --dependency-verification strict
```

Both debug and optimized release APKs use the original certificate:

```text
a5edb5474ed2435c35c086b1920a0acfdfeac91ad00c7fb6659c9017a44e2268
```

The release includes APKs, checksums and a verification report. Tests cover the exact exercise layouts, real UI taps through Guided Buteyko and media completion, full exercise execution, incomplete-session discard, deletion, template editing, backups, compact Android 12 layouts and touch controls. V5.55 adds tests for local-time morning eligibility, mixed freestyle blocks, confirmation controls, reminder scheduling, malformed backups and atomic storage rollback. Actual results and physical-device limitations are recorded in [verification/RELEASE-v5.55.md](verification/RELEASE-v5.55.md).

Repeat APK checks with:

```sh
python3 verification/verify-apk.py Upekkha-v5.55.apk --sdk "$ANDROID_HOME"
```

Dependencies are locked and their SHA-256 values verified by Gradle. Before committing or publishing, run the local privacy/secret checks and the Android code/dependency scans described in [SECURITY.md](SECURITY.md). CI repeats these checks and runs CodeQL.

## Credits

The meditation foundation incorporates [Nikka](https://github.com/wanderwildwood/nikka), copyright 2026 wander wildwood, under GPL-3.0-only. See LICENSE and [UPSTREAM-NIKKA.md](UPSTREAM-NIKKA.md). Adam Shand’s MIT notice, MMD/AndroidX Apache notices and Lato’s OFL notice are retained. The original user-supplied recording has separate media rights and is packaged once, unchanged and uncompressed. Wind/fireplace ambience comes from the FOSS Ambientsounds collection under CC0. In-app Licenses and `app/src/main/assets/CREDITS.txt` provide details.

The original Buteyko research foundation is documented in [docs/METHOD-FOUNDATION.md](docs/METHOD-FOUNDATION.md), with the v4 exercise port described separately. The app treats CP as personal tracking, not a diagnosis or a direct oxygen/CO₂ measurement. It does not advise medication changes.
