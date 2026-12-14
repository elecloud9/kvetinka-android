# Getting Kvetinka onto phones

Kvetinka isn't on the Play Store. These are the ways to install it and share it.

## Option A: Send an APK link (sideloading)

1. Every push to `main` builds an APK in GitHub Actions. Open the run in the **Actions** tab,
   then download the `kvetinka-debug-apk` artifact. For other people, attach the APK to a
   **GitHub Release** and send them its link.
2. They open the link on the phone. The first time, Android asks to **allow installs from that
   app**, for example Chrome, Gmail or Files. They allow it once.
3. **Play Protect** may warn that the app is unknown. They tap **Install anyway**.

Things to know:

- **Sign every build with the same release key.** Android only installs an update over an
  existing app if both are signed with the same key. If the key changes, they have to uninstall
  the app first, and its on-device data is lost unless they restore a backup.
  - The release key is stored as four GitHub Actions secrets (`KVETINKA_KEYSTORE_BASE64`,
    `KVETINKA_KEYSTORE_PASSWORD`, `KVETINKA_KEY_PASSWORD`, `KVETINKA_KEY_ALIAS`) and is never
    committed. Once the secrets are set, every push to `main` also builds a **signed release
    APK** (artifact `kvetinka-release-apk`). Share that one, not the debug APK.
  - Each CI run increases the version code automatically, so a newer APK installs over an
    older one.
  - Keep a copy of the keystore and its password somewhere safe. Without them, you can never
    publish an update that installs over the existing app.

### Publishing a version

Tag a commit to publish a GitHub Release with the signed APK attached:

```
git tag v0.1.0
git push origin v0.1.0
```

Then send people the link to the release page.

- **Updates don't arrive by themselves.** You send a new link for every version, unless we add
  an in-app "new version available" check later.

## Google developer verification (coming to sideloaded apps)

Google is introducing developer verification for apps installed on certified Android devices,
including apps installed outside the Play Store. The official timeline
([developer.android.com/developer-verification](https://developer.android.com/developer-verification),
checked December 2026):

| When | What happens |
| --- | --- |
| August 2026 | Developer APIs, **limited distribution accounts** and a **power user advanced flow** launch. |
| 30 September 2026 | Protections begin in **Brazil, Indonesia, Singapore and Thailand** (Android 8 and later). |
| 2027 and beyond | Verification expands **globally** to all apps on certified Android devices. |

- The UK isn't named separately. It's covered by the global rollout in 2027.
- A **limited distribution account** is meant for students, teachers and hobbyists. It lets you
  share an app with **up to 50 devices**, with no government ID and no registration fee. That
  fits Kvetinka, so **register for one** before the global rollout reaches your region.
- There's an **advanced flow** for power users who want to install unverified apps. Google
  hasn't published the details yet.

Check the official page again before relying on these dates, because Google has changed the
timeline before.

## Option B: Google Play internal testing (smoothest)

- One-off **US$25** Google Play Console registration fee.
- Up to **100 testers**, added by email.
- No install warnings, and **updates arrive automatically** through the Play Store.
- This needs a Play Console developer account, which has its own identity verification.

## Recommendation

- **Just you:** install the CI build directly, or use a signed release APK once we add the
  release key.
- **Family and friends:** use signed release APKs and a free limited distribution account, or
  move to Play internal testing if you want automatic updates.
