# Upekkhā 5.55 verification

Both installable APKs were built with `assembleDebug assembleRelease testDebugUnitTest lintDebug --dependency-verification strict`, using the original Upekkhā signing certificate. Version name is `5.55`, version code is `6`, and the package and launcher retain their original identities.

All 285 JUnit tests passed, with no failures, errors or skips. This includes 20 native Android UI tests and a production suite with 64 nested checks. Tests cover the 03:40–11:00 morning window, first eligible CP in a completed practice, impromptu readings, time-zone changes, volume-key review, nested Sit/Breathe settings, six-button duration controls, 300-second breathing segments, exact-alarm rescheduling, process restarts, duplicate/stale alarms, Guided recording completion, incomplete-session discard, saved templates, old backups, malformed input and storage rollback. Native screens were inspected at Kompakt width, including centered tabs, the reminder dialog, custom breathing controls and the tick/cross positions.

Lint completed with zero errors, 78 warnings and one hint. Remaining recommendations concern existing Android API/style/compatibility choices; they are recorded in the machine-readable report rather than hidden with a blanket lint suppression.

APK signature, archive integrity and alignment checks passed. Both APKs have the original certificate SHA-256 `a5edb5474ed2435c35c086b1920a0acfdfeac91ad00c7fb6659c9017a44e2268`. All 26 existing raw audio files are unchanged, the new reminder effect is present, and the original MP3 is packaged once, unchanged and uncompressed. Expanded archives and decoded DEX strings passed privacy/secret checks; private signing-key/password bytes and known private contact data were absent. Neither APK requests internet permission.

## Privacy and security

Local checks ran before source commits and uploads. They cover full outgoing Git ancestry, messages and exact indexed files, with Gitleaks 8.30.1 and the known-contact guard. Owner commits use the specified pseudonym and noreply address for both identities. API commit objects were checked before their public branch references were updated. Signing files and real user data stayed outside the repository and release assets.

Semgrep 1.189.0 checked 82 Android source files using nine local rules, with zero findings or parse errors. All nine rules also detected their synthetic unsafe examples. The app's exported entry points, immutable pending intents, bounded backup parsing, atomic writes and permissions were reviewed; morning-notification entry now uses a private activity.

OSV checked 514 Maven package/version coordinates, including build and test tooling: zero unresolved findings. One exact Kotlin/KAPT advisory is reviewed as not applicable because KAPT and annotation processors are absent. Its review expires and the scanner rechecks that condition. The AGP-only Tink/Protobuf generated-code warning was also investigated: inspected vendor bytecode reads a static vendor public key and the local dependency graph; those libraries are absent from the APK runtime. Both reviews and their limits are explained in [SECURITY.md](../SECURITY.md). Patched dependencies, Gradle locks, artifact checksums, pinned actions and repeatable local hooks are included. A passed check is not a guarantee of anonymity or absence of every vulnerability.

GitHub repeats privacy/secret/dependency scans, Android tests, lint, Semgrep and CodeQL through the checked pull request. Final job results are linked from the GitHub release. No failed required check is bypassed.

## Testing limitations

No physical Mudita Kompakt or complete Android emulator was available. Actual device installation/update, migration of real user data, e-ink refresh, speaker/headphone routing, vibration strength, physical volume-key alignment and overnight Doze/vendor power management were not tested. Package/certificate compatibility, synthetic migrations and Android 12 service/UI behavior were verified locally.

## Checksums

```text
b18d6aa10c0be0ebe7fc73e046f8bf2c65d0b612f98b56d7bf49ae83ca3b5ebb  Upekkha-v5.55.apk
f3824c108a6efc743cdea0263090683e37a9346041c4a93b3e99f262a35f476f  Upekkha-v5.55-debug.apk
222c66c36591514d5113430e4a9a7607ea6256f48db1c9763a19232a941fb1bd  Upekkha-v5.55-verification.json
```

The detailed local report is [release-5.55.json](release-5.55.json). Repeat APK checks with [verify-apk.py](verify-apk.py).
