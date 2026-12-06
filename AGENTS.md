## Mandatory account privacy

The owner requires a pseudonymous GitHub account. Before creating commits or pushing from any new checkout, run `python3 .github/privacy/setup.py`. It configures this repository's Git identity and installs pre-commit, commit-message and pre-push checks. Every new owner-authored commit must use name `Archetype444` and email `235738739+Archetype444@users.noreply.github.com` for both author and committer. Clear conflicting `GIT_AUTHOR_*`, `GIT_COMMITTER_*` and `EMAIL` environment overrides. For API-created commits, set or verify the same noreply identity before updating a public ref.

Before publishing with Git or an API, run `python3 .github/privacy/guard.py all` against the exact outgoing commit history and review outgoing file contents, messages, PR/issue text, logs, screenshots and release assets for personal data. Never publish the owner's real email, real name, private paths, credentials or private backups. Never copy a personal email from account settings or old commit history into public content. Do not bypass hooks, disable the privacy workflow, or restore old email-bearing history. If a check fails, fix the data and recheck before publishing. Preserve upstream contributors' attribution when importing history.

GitHub's email privacy and email-exposure push blocking must stay enabled. The CI check runs after data reaches GitHub; passing CI does not replace the local pre-publication checks. When creating another repository for this owner, carry over this privacy policy and the `.github/privacy/` checks, install them before the first commit, and verify noreply identities before any GitHub write. Never claim a universal anonymity guarantee: other tools, bypassed hooks, new environments and external copies are outside these safeguards.


# Upekkhā 4 maintenance

Preserve applicationId org.breatheless.app and signing certificate SHA-256 a5edb5474ed2435c35c086b1920a0acfdfeac91ad00c7fb6659c9017a44e2268. Key: signing/breatheless-update.p12, alias breatheless-update, password file signing/password.txt. Never print passwords or key bytes. Never generate replacement update keys. Version 4.0 uses versionCode 5. Keys/passwords/private backups must never enter Git or release assets.

The app incorporates Nikka (GPL-3.0-only); preserve license/attributions. Target Mudita Kompakt, black on white, MMD controls, no brightness override. No Diary/Learn. Preserve existing tracking data and backup readers. Morning CP has no settling timer. The audio sequence is CP, original recording, 300-second recovery, CP. Unnamed freestyle remembers its settings. Pulse only before/after practice. No manual pause, dim or settings buttons during a practice. Keep phase sound/haptic customization, walking, symptom tracking and unified data.

Push a development checkpoint before and after every significant working stage, not only at completion. Never rely on scratch storage for the only copy of unfinished source. Keep secrets in their separate private backup. Before ending or handing off work, push the latest source checkpoint and record the commit and checks.

Build/test with Gradle; verify final package/version/certificate and the single unchanged MP3. Report physical-device testing limitations.

V4 supersedes the older UI requirements: remove Today/habit screens; fullscreen status bar; touch list/stepper controls for numbers; Guided Buteyko plus Adam Shand’s MIT exercise layouts; ordered/repeatable freestyle and saved/editable templates. Incomplete Buteyko sessions are discarded, including old interrupted checkpoints. CP and maximum/extended pause records remain separate. UI must observe immutable session snapshots; never capture a mutable Engine inside Compose lazy content. No before-practising popup. Instructions remain accessible in Settings.
