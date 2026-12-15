<!-- Copyright (c) 2026 elecloud9. Licensed under the PolyForm Noncommercial License 1.0.0 - see LICENSE. -->
# Agent notes for Kvetinka (version 1)

Read this in full before changing Kvetinka. `AGENTS.md`, `CLAUDE.md`, `LICENSE`, `PRIVACY.md` and `.github/`
are owner-protected: change them only when the owner asks, and say so in the pull request.

## 1. What every change must keep

- **On the phone by default.** Recipes, notes, photos and settings stay in the app's private storage. No
  account, no server, no analytics, crash reporting, advertising or tracking SDKs.
- **Leave the phone only when the user acts**, and only to the service doing the job (the recipe website,
  Google Gemini with the user's own key, the backup place the user picked, GitHub for updates).
- **Secrets stay secret.** The Gemini key is stored through `KeyVault` and never goes into a backup,
  a share, a log or a crash message. New secrets follow the same pattern and are added to `Backup.SKIP_PREFS`
  and to `res/xml/data_extraction_rules.xml` and `res/xml/backup_rules.xml`.
- **Personal notes and voice memos are never shared.** Shared recipes keep the original author.
- **Privacy notice stays true.** If a change sends anything new off the phone, adds a permission or a
  library that talks to the internet, update `PRIVACY.md` and `ui/PrivacyNotice.kt` in the same pull request.
- **No secrets or personal data in the repository**: no keystores, passwords, tokens, API keys, real
  backups, real recipes from someone's phone, or screenshots that show them. The release key lives only in
  GitHub Actions secrets.

## 2. Intellectual property

- Kvetinka is licensed under the PolyForm Noncommercial License 1.0.0 (see `LICENSE`). The source code is private;
  only signed APKs are published, in the public `kvetinka-releases` repository.
- New source files start with the licence header used in the files around them:
  `Copyright (c) 2026 elecloud9. Licensed under the PolyForm Noncommercial License 1.0.0 - see LICENSE.`
- Don't copy code, artwork, fonts or recipe text from elsewhere unless its licence allows it, and say where
  it came from in the pull request.
- No new dependencies without saying why in the pull request.

## 3. Check your work

`./gradlew testDebugUnitTest` and `./gradlew assembleDebug` pass. Plain English in the interface.
