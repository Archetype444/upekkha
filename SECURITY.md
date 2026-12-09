# Security and privacy checks

Run the local checks before committing or uploading, including the complete outgoing history. CI is an additional check after upload.

1. Install Gitleaks 8.30.1 from its official release and verify the release checksum. Set `GITLEAKS_BIN` to that executable, then run `python3 .github/privacy/setup.py` in each new checkout.
2. Run `python3 .github/privacy/guard.py all` and `python3 .github/privacy/security.py`. Installed pre-commit and pre-push hooks run the checks from the private Git directory across branch switches.
3. Run Android tests and lint, the local code scan and dependency advisory checks, then inspect release files. Keep detailed scan output and signing files outside Git. Only synthetic data belongs in tests.
4. Verify the two identities of API-created commits before updating a ref. Publish a checked topic branch and merge through a pull request with required checks passing.

The three exact Gitleaks exclusions in `.gitleaksignore` are public-key fingerprints printed by apksigner in a historical 2.1 build log. Each digest was recomputed from the original public signing key and matched before exclusion. They contain no private key or authentication credential. No entire file, rule or commit is excluded.

The Android app works offline without an internet permission, an account or telemetry. Backups use the system file picker and bounded, validated JSON. Signing keys remain outside the checkout; APK builds require the original certificate. Changes must preserve existing records and reject malformed input before changing stored data.

Report findings privately without including sensitive values in issues or logs. A passed scan cannot guarantee that no vulnerabilities or identifying information exist elsewhere.
