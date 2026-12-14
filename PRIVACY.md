<!-- Copyright (c) 2026 elecloud9. Licensed under the PolyForm Noncommercial License 1.0.0 - see LICENSE. -->
# Kvetinka privacy notice

Last updated: 14 December 2026. The same text is in the app under **Settings › Privacy and licence**
(`app/src/main/java/app/kvetinka/ui/PrivacyNotice.kt`); keep the two in step.

Kvetinka is a personal recipe app made by one person (elecloud9) and shared with family and friends.
It is not a company product and has no server of its own.

## In short

- **Everything stays on your phone.** No account, no sign-in, no adverts, and no analytics or tracking
  of Kvetinka's own. The author cannot see your recipes, notes or photos.
- **Something leaves the phone only when you use a feature that needs it**, and it goes straight to
  the service named below, never to the author.

## What is kept, and where

| Data | Where it is kept |
| --- | --- |
| Recipes, your tweaks, categories, To buy list, calendar, reminders | The app's private database on the phone |
| Notes, voice memos, food and cookbook photos | The app's private storage on the phone |
| Sourdough log, timers, settings | The app's private storage on the phone |
| Your Gemini key (optional) | On the phone, encrypted with a key in the Android Keystore that never leaves the phone |

Uninstalling Kvetinka deletes all of it, unless you made a backup.

## When something leaves the phone

| You use… | What is sent | To whom |
| --- | --- | --- |
| **Save a link** | A normal web request for that page, as a browser would make | The recipe website |
| **Kitchen helper** (off until you add your own key) | Your question, the chat so far and the open recipe | Google (Gemini API), under *your* key and Google's terms. On the free tier Google may use it to improve its products and people may review it, so don't type anything private. |
| **Backup** | A zip of your recipes, notes, photos and settings (never the Gemini key) | Only where you choose: your own Google Drive, OneDrive or the phone |
| **Android's own backup** (Android setting, not Kvetinka's) | Recipes and settings, never the Gemini key or backup location | Your Google account, if you have Android backup switched on |
| **Translate** | Nothing about your recipe; a language pack is downloaded the first time | Google (ML Kit) |
| **Read text from a photo** | Nothing about your photo; ML Kit sends Google anonymous performance figures | Google (ML Kit) |
| **Voice notes to text** | The recording, if your phone's speech service works online | Your phone's speech service (usually Google) |
| **Share a recipe** | The recipe, tweaks and photos you share; never personal notes or voice memos | Whoever you send it to |
| **Check for updates** | A request for the newest version and the download | GitHub (public `kvetinka-releases` page) |

Websites, Google, Microsoft and GitHub see your phone's internet address when it contacts them.

## Permissions

- **Internet:** links, the helper, updates.
- **Notifications, alarms and start at boot:** timers and reminders ring on time.
- **Microphone:** voice notes, only while you hold the button.
- **Show over other apps:** the floating timer bubble, only if you turn it on.
- **Install apps:** installing an update you downloaded.
- **Camera** (through the camera app) and **photos**: only the pictures you pick or take.

## Protecting your data

- **App lock** (Settings › Security) asks for your fingerprint, face or screen lock.
- Your Gemini key is encrypted on the phone and left out of every backup.
- Keep your backup file private: it contains your recipes, notes and photos. Anyone with the file can read it.

## Children

Kvetinka is not aimed at children and collects nothing from anyone.

## Questions

Ask elecloud9 directly. Changes to this notice come with app updates.
