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

- **Sourdough (v0.1.8):** starter feeding log with ratio, peak timer and feed-me reminder; a guided bake with a timer for every stage, a stretch-and-fold counter, and planning backwards from when you want bread.

1. Recipe screen (04) with tweaks, notes, photos and "+ To buy"
2. Extraction: ~~schema.org JSON-LD~~ (done), then Gemini (cloud, or on-device on supported phones), then ML Kit OCR for screenshots and cookbooks, plus a review screen to correct results before saving
3. Cooking mode (05, 06) with stages and timers
4. To buy (07), review unused saves (09) and archive search (10)
5. Save as idea with a required category (11)
6. Backup and restore as one `.kvetinka` file through the Share menu
7. One-time sign-in, Nutrition (calories and protein), English, Slovak and Czech setting
8. Translate recipe (ML Kit on-device, offline for cs/sk/en): translation shown beside the original, never replacing it; Czech units and words in ingredient reading
8. Optional floating orb and Quick Settings tile for pinning links
9. **Family cookbook folder:** a shared Google Drive folder that everyone's Kvetinka reads.
   Anyone in the family can add recipes. Your own tweaks, notes and voice memos stay private.
   Drive backup can use the same connection.

10. **Clubs:** a Clubs row at the top of Categories, next to Family. Each club is a shared
    Drive folder like the family cookbook, with its own recipes, bake dates and photos. You can
    join several. Personal tweaks and notes stay private.

### Next up (requested)

- **Camera:** photograph a cookbook page or handwritten recipe and extract it with on-device text
  recognition, or snap the finished food as a photo or idea.
- **Cook from screenshots:** screenshot-only saves are read on the phone too. Ingredients, steps
  and times ("bake 20 min") are picked out for cooking mode with one-tap timers, and the original
  screenshot stays one tap away.
- **Favorites and pinned:** a star on every save, plus pinning regular recipes to the top of the
  Inbox. Link-only placeholder saves will be renamed "For later" so "Pinned" means regulars.
- **Save calendar:** scroll a calendar to a day and see everything saved then, screenshots
  included. Every save already records its date and time.
- **Full-screen recipe and cooking mode:** the recipe takes over the screen (system bars hidden,
  screen kept awake) with a faded orb behind it, ingredients and method filling the space.
- **Quick timers:** a timer button on each step. Tap to start the step's time, or set your own.
  Short times (under about 10 minutes) show a visual egg timer, and longer ones a large digital
  countdown. Several timers can run at once, each labelled with its step, and they keep running
  with an alarm if you leave the app. Recipes you cook often remember your timer changes.
- **Chart view:** the whole recipe as one table, with ingredients down the left and a box for each
  thing you do, covering the ingredients it uses. Worked out on the phone from the method, in
  English, Slovak and Czech, for every recipe with ingredients and steps.
- **Interesting:** an "Interesting" category for curious saves, also shown as a section inside
  each category.

## Sharing a recipe with family

Tap a save in the Inbox to share it (this button moves to the recipe screen once that's built):

- **Share recipe:** a readable message with photos for WhatsApp, email or texts. Anyone can read
  it, with or without the app.
- **Send Kvetinka file:** a small `.kvetinka` file. Tapping it on a phone with Kvetinka adds the
  recipe to the Inbox, including tweaks and photos.

Tweaks are shared and marked as tweaks. Personal notes and voice memos are never shared.

## Installing and sharing

See [docs/DISTRIBUTION.md](docs/DISTRIBUTION.md) for sending APK links, signing keys, Google's
developer verification timeline and the Play internal testing option.

## Build

Open in Android Studio, or run `./gradlew assembleDebug`. Requires JDK 17. The minimum SDK is 29,
which covers the Samsung Galaxy S20.

## Data and privacy

Everything Kvetinka keeps stays on the phone: no account, no server, no analytics. Something leaves
the phone only when you use a feature that needs it (saving a link, the optional Gemini helper with
your own key, a backup to your own Drive or OneDrive, checking for updates). The Gemini key is
encrypted with the Android Keystore and left out of every backup, including Android's own.
The full notice is in [PRIVACY.md](PRIVACY.md) and in the app under **Settings › Privacy and licence**.

## Licence

Kvetinka is **free for personal, family and non-commercial use** under the
[PolyForm Noncommercial License 1.0.0](LICENSE). Selling it, or using it in a business, needs the
author's permission. The source code is private; signed APKs are published in `kvetinka-releases`.

The name **Kvetinka** and the orb artwork are not licensed for use as the name or logo of anything else.

Kvetinka comes as is, with no warranty.

Required Notice: Copyright (c) 2026 elecloud9. Kvetinka (app.kvetinka)
