# Security and privacy checks

Run the local checks before committing or uploading, including the complete outgoing history. CI is an additional check after upload.

1. Install Gitleaks 8.30.1 from its official release and verify the release checksum. Set `GITLEAKS_BIN` to that executable, then run `python3 .github/privacy/setup.py` in each new checkout.
2. Run `python3 .github/privacy/guard.py all` and `python3 .github/privacy/security.py`. Installed pre-commit and pre-push hooks run the checks from the private Git directory across branch switches.
3. Run Android tests and lint, the local code scan and dependency advisory checks, then inspect release files. Keep detailed scan output and signing files outside Git. Only synthetic data belongs in tests.
4. Verify the two identities of API-created commits before updating a ref. Publish a checked topic branch and merge through a pull request with required checks passing.

The three exact Gitleaks exclusions in `.gitleaksignore` are public-key fingerprints printed by apksigner in a historical 2.1 build log. Each digest was recomputed from the original public signing key and matched before exclusion. They contain no private key or authentication credential. No entire file, rule or commit is excluded.

The Android app works offline without an internet permission, an account or telemetry. Backups use the system file picker and bounded, validated JSON. Signing keys remain outside the checkout; APK builds require the original certificate. Changes must preserve existing records and reject malformed input before changing stored data.

The Gradle lockfiles cover configurations actually resolved by the signed builds, tests and lint. `gradle/verification-metadata.xml` verifies artifacts and POMs by SHA-256. To deliberately refresh them, run the full build with `--write-locks --write-verification-metadata sha256`, review changes, then repeat with `--dependency-verification strict`. Do not generate locks by resolving unused AGP device-farm or Swift-export configurations.

Run the code scan locally with Semgrep 1.189.0 and `.github/security/rules.yml` (`--metrics off --disable-version-check --error`). Run `python3 .github/security/dependencies.py --output dependency-advisories.json` to query OSV for locked Maven coordinates and build tools. It sends package/version identifiers, not source or user data. Scan failure or any unreviewed finding blocks publication. Reviews in `.github/security/advisory-reviews.json` are exact to an advisory, package and version, expire, and cannot suppress app runtime findings. The sole initial review concerns KAPT cache deserialization: the upstream fix is in KAPT, which this project does not apply; the scanner checks that condition each run. Patched JSON, Guava, Bouncy Castle, JDOM, Commons Compress, HttpClient, jose4j, Netty, Protobuf and OpenTelemetry dependencies replace affected test/build defaults. OpenTelemetry is confined to build tooling, not the Android application.

AGP 8.13.1 also emits a legacy Tink/Protobuf generated-code warning while writing SDK dependency metadata (GHSA-h4h5-3hr4-j3g2). The installed vendor bytecode for `SdkDependencyDataGeneratorTask.encrypt` was inspected: it reads the keyset from AGP's static public-key constant and encrypts the locally generated dependency graph. It does not accept external keysets. Tink and Protobuf are absent from the app runtime classpath. This build-only parsing warning was reviewed as unreachable from app or untrusted backup input; it is not suppressed. Reassess it if the toolchain or its input paths change. The upstream advisory is at https://github.com/protocolbuffers/protobuf/security/advisories/GHSA-h4h5-3hr4-j3g2.

Report findings privately without including sensitive values in issues or logs. A passed scan cannot guarantee that no vulnerabilities or identifying information exist elsewhere.
