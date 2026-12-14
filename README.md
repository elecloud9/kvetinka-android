# Kvetinka (Android)

A personal recipe saver for Android, built with Kotlin and Jetpack Compose. You save recipes
and ideas from anywhere you can share from, keep your own tweaks next to the original, cook
step by step with timers, and keep everything on the phone with an emailable backup.

Designs: Figma file "kvetinka" (screens 01–11, light and dark).

## Status

This is the first scaffold:

- **Theme:** Slovak flag palette (blue `#0B4EA2`, red `#EE1C25`, white), light and dark, with
  dedicated tweak colours.
- **Share entry point (screens 01 and 02):** "Save to Kvetinka" in the Android Share menu for
  links and images, opening the Quick save sheet over the current app.
- **Local database (Room):** saves, categories, ingredients and steps (original text plus your
  tweak), notes (text, voice, photo), To buy items, and optional calories and protein.
- **Inbox (03) and Categories (08)** read from the database. Nutrition and Settings are
  placeholders.
- **AI helper interface:** cloud Gemini by default, with an on-device Gemini Nano slot kept for
  a future phone.
- **CI:** every push builds a debug APK, which you can download from the Actions run.

## Roadmap

1. Recipe screen (04) with tweaks, notes, photos and "+ To buy"
2. Extraction: schema.org JSON-LD first, then Gemini, then ML Kit OCR for screenshots and cookbooks
3. Cooking mode (05, 06) with stages and timers
4. To buy (07), review unused saves (09) and archive search (10)
5. Save as idea with a required category (11)
6. Backup and restore as one `.kvetinka` file through the Share menu
7. One-time sign-in, Nutrition (calories and protein), Slovak and English setting
8. Optional floating orb and Quick Settings tile for pinning links

## Installing and sharing

See [docs/DISTRIBUTION.md](docs/DISTRIBUTION.md) for sending APK links, signing keys, Google's
developer verification timeline and the Play internal testing option.

## Build

Open in Android Studio, or run `./gradlew assembleDebug`. Requires JDK 17. The minimum SDK is 29,
which covers the Samsung Galaxy S20.
