# KeepSake

[Download KeepSake v4.2.1](https://github.com/parvgotnerfed-dev/keepsake/releases/download/v4.2.1/KeepSake-4.2.1.apk) · [All releases](https://github.com/parvgotnerfed-dev/keepsake/releases) · [Project ZIP](https://github.com/parvgotnerfed-dev/keepsake/archive/refs/heads/main.zip) · [Website](https://parvgotnerfed-dev.github.io/keepsake/)

**Already using v1.0, v1.1 or v1.2?** Export and verify a backup before uninstalling. See the migration instructions below.

A personal Android journal that opens directly to your day. Writing, daily to-dos, vault access, local backups, attachments, skins, sound, insights and quarterly stories work offline. Google Drive is an optional destination you select in Settings.

| Project detail | Value |
| --- | --- |
| App / version | KeepSake v4.2.1 (15) |
| Application ID and namespace | `com.keepsake.journal.offline` |
| Minimum Android | Android 8.0, API 26, with an up-to-date Android System WebView |
| Compile / target SDK | 36 / 36 |
| Build tools | JDK 17, Android Build Tools 36.0.0, Android Gradle Plugin 8.13.2, Gradle 8.13 |
| Support | parvsrivastava626@gmail.com |

**Settings → Check for updates** in the GitHub APK checks for a newer release when tapped. Choose Download update to fetch and verify the APK. Allow installs from KeepSake in Android settings if prompted, return to KeepSake, tap Install update and confirm with Android. You can decline at any time.

## Home screen and app lock

Use **Settings → Add homescreen widgets** or your launcher’s widget picker. Tap **+** to add an item. Tap a task to toggle it or a milestone to edit or delete it. The gear adjusts each widget’s background from 0% to 100%. Tasks use bold text directly on the widget, with a shadow at low opacity. Both lists follow your journal day and are hidden by app lock. Vault entries stay private. For formatted notes and attachments, use the full editor. If your existing Milestones widget has room only for a count, tap it for the list or resize it to two rows.

Turn on **Settings → Preferences → Lock KeepSake** to require authentication on return. On Android 11 and later, use strong biometrics or your screen lock. On Android 8–10, use your screen lock. The To-do widget hides its list while this setting is on. Tap to authenticate and manage tasks in the floating panel. This setting stays on this device. The vault has its own PIN.

The padlock at the top opens your vault. Quarterly Wrapped lives in Insights. **Donate to KeepSake** opens the [support page](https://github.com/parvgotnerfed-dev/KeepSake-FOSS/blob/main/donation.md).

## Moving your journal to another phone

1. Install v4.2.1 over v4.2, v4.1, v4, v3 or a compatible 2.x release on your original phone. In **Settings → Sync and Backup → Google sync**, choose **Sign in with Google** or **Turn on sync** if you were already signed in. Allow access to KeepSake’s private Drive folder if prompted.
2. Wait for **Synced** and a time under Google sync. Keep the first device online until it finishes. Large photo and audio collections can take a while.
3. On your other phone, sign in with the same Google account. The app downloads saved pages, moods, tasks, milestones, attachments, PIN-protected vault pages, wallpaper and journal preferences. Use your existing PIN in the vault. Launcher icons and unsaved drafts stay on their original phone.

KeepSake checks on launch, resume, after local changes and roughly every 45 seconds while open outside the editor and vault. Offline edits stay on the phone. Android schedules retries when connected, subject to battery and background restrictions. An incoming change can wait for you to close the editor or vault. If a device fails before uploading a change, the other device cannot recover it.

Changes and deletions travel both ways. Different entries merge by ID. Simultaneous edits to the same record keep one version, with higher revision first, then deletion, device time and a stable tie-breaker. Finish syncing before editing the same page on another phone. If two phones created independent vaults, export both before resolving a vault conflict. A journal stays linked to its first sync account. Signing out stops sync and leaves the local copy accessible.

**Privacy and older backups.** Automatic sync uses Google account protection for ordinary entries and preserves PIN encryption for vault pages. It has no separate backup passphrase. Encrypted snapshots remain optional and separate. If only a 2.0 Drive snapshot survives, restore it once with the original backup passphrase before enabling sync. A manual restore pauses sync. Re-enabling merges the restored journal with Drive and prefers existing synced records with matching IDs. Keep an independent backup.

## Moving from the supplied 1.0, 1.1 or 1.2 APK

**Export your journal before uninstalling.** Versions 1.0–1.2 use different signing keys. Version 4.2.1 uses the same signing certificate as v4.2, v4.1, v4, v3, 2.3, 2.2, 2.1, 2.0 and the supplied 1.3 series and can update those installations directly.

1. In the old app, save any edits. Open **Settings → Encrypted backups → Export**. Choose a passphrase of 12 or more characters. Save the .kps file in Documents or another location outside the app.
2. Wait for the success message and verify the file exists in your file manager. Keep the passphrase, your separate vault PIN and a second copy of the file. Where possible, check restoration on another device before uninstalling.
3. Uninstall the old test build, install **KeepSake-4.2.1.apk**, then use **Settings → Sync and Backup → Encrypted sync → Restore** and select the file. Restore replaces everything currently in the journal.
4. Verify your entries and open the vault with the original PIN. Version 4.2.1 reads both archive formats. Version 1.0 cannot read new exports with tasks.

## Open and build

1. Extract the source ZIP. Open the directory containing `settings.gradle` in Android Studio.
2. Select Gradle JDK 17. Install SDK Platform 36, Build Tools 36.0.0 and Platform Tools in SDK Manager. Allow Gradle to sync online on the first build.
3. Run the **app** configuration on an Android device. No Google configuration is needed for local features.

For a command-line build, set `ANDROID_HOME` or point `sdk.dir` in your local, ignored `local.properties` at your SDK. On Windows substitute `gradlew.bat` for `./gradlew`.

```sh
chmod +x gradlew
./gradlew :app:testDebugUnitTest :app:assembleDebug
./gradlew :app:signingReport
```

The test APK is in `app/build/outputs/apk/debug/app-debug.apk`. A debug build is debuggable and suitable for testing with sample entries. For distribution use **Build → Generate Signed Bundle / APK** and your own release signing key. Keep keystores and passwords outside Git. Export your journal before changing signing identities, since Android can require uninstalling the previous copy.

## Google account setup

The public Web client ID is configured as KEEPSAKE_WEB_CLIENT_ID in gradle.properties. Credential Manager uses it for the account picker. Do not put client secrets or signing keys in the project. If setting up a new project, create both clients in that project and replace the public ID before rebuilding.

1. Create or select a [Google Cloud project](https://console.cloud.google.com/) and enable **Google Drive API**. Keep the same project for future versions that should see the same app data.
2. In **Google Auth Platform**, configure Branding, Audience and Data Access. Use KeepSake, the support address above and the published URLs below. For testing, add the Google accounts that will try the feature if the consent screen is in testing mode.
3. For Drive, request only `https://www.googleapis.com/auth/drive.appdata`. The app uses the hidden `appDataFolder` space. It does not browse general Drive files.
4. Under **Clients → Create client → Android**, enter `com.keepsake.journal.offline` and the SHA-1 shown for the actual build under `signingReport`. Use a separate Android client for each certificate in the same Google Cloud project. For Google Play installs, use Play Console’s app signing certificate SHA-1. The upload key may be different.
5. For KeepSake-4.2.1.apk use SHA-1 `38:93:6E:B6:75:61:09:DF:18:F7:19:7D:9E:7A:54:9C:37:AE:B6:03`. Other builds may use a different key. Run `apksigner verify --print-certs file.apk` to check.
6. Under Clients, create a Web application client for the public ID if you do not have one yet. No redirect URI or JavaScript origin is required for this Android flow.
7. Try the steps above with sample entries on two devices. Confirm the selected account, task completion, PIN unlock, attachment playback and deletion. Turn off connectivity, save a new page on each device, reconnect and check both appear.
8. Test switching accounts and signing out. Confirm a different account cannot automatically receive a journal already linked to the first account. Check a separate manual export and restore.

Google consent and transfers require a valid client registration, a network connection and a Google account. Check the certificate, Drive API and test users if access fails. Signing in through a manual backup prompt does not enable sync.

### Google documentation

[Android authorization](https://developer.android.com/identity/authorization) · [Signing fingerprints](https://developers.google.com/android/guides/client-auth) · [Drive app data](https://developers.google.com/workspace/drive/api/guides/appdata) · [Google API user data policy](https://developers.google.com/terms/api-services-user-data-policy).

## Website and Google OAuth links

GitHub Pages publishes the `docs/` directory on the `main` branch. The public support contact is parvsrivastava626@gmail.com. Use the following URLs in Google Auth Platform once the site has deployed.

| Field | URL |
| --- | --- |
| Application home | [KeepSake](https://parvgotnerfed-dev.github.io/keepsake/) |
| Privacy policy | [Privacy policy](https://parvgotnerfed-dev.github.io/keepsake/PRIVACY_POLICY.html) |
| Terms of service | [Terms of service](https://parvgotnerfed-dev.github.io/keepsake/TERMS_OF_SERVICE.html) |

The homepage, stylesheet and standalone HTML documents are in `docs/`. Google may require domain ownership verification before public release. Use a domain you control if required. The canonical legal text lives in [PRIVACY_POLICY.md](PRIVACY_POLICY.md) and [TERMS_OF_SERVICE.md](TERMS_OF_SERVICE.md). After editing it, run `python3 tools/legal.py` and commit the refreshed HTML and offline copies. Rebuild the app to include those changes.

## Using the journal

- **Preferences → Always keep music on** lets you choose a track that repeats while KeepSake is open. Pause or choose Silent to turn this off. Tap **My day ends at** to use the 24-hour dial or type a time.
- In **Appearances → App icons**, Calculator, Weather and Files change your launcher label and icon. They leave Android settings and widgets identifiable. Use app lock for privacy.
- In **Aa**, select **Ink** or **Highlight**, drag around the wheel, adjust brightness and tap **Apply**.
- Tap **Recent memories** or its arrow to fold or expand your entries. Insights shows the active streak beside the month. Tap **Preview my Wrapped** for this quarter.
- Type `/` on a new line or after a space to open writing commands. Choose lists, a block quote, a divider, headings, indentation, alignment or files. Keep typing to leave a literal slash. **Aa** opens the font and size menus.
- Titles wrap to three visible lines with a 240-character limit. Photos and files appear at the cursor. Drag the handle above a card, or place the cursor first, tap the handle and choose **Move to cursor**. Choose **Write below** to resume writing under a card. Older attachments start below the original text.
- Open **Settings → Appearances** for UI skins, backgrounds, app icons and reduced motion. **Preferences** includes the 24-hour day boundary, app lock and removal of an empty vault’s PIN. **Sync and Backup → Encrypted sync** lets you export and restore a passphrase-protected snapshot manually. **About KeepSake** contains the privacy policy, terms of service and licenses. Donations and update checks are on the main Settings page.

- **Journal** opens on the current logical date. Tap either arrow to move a day or tap the date to choose from a calendar. **Write My Day** opens the selected date, including any existing entry. Tap **Save** to choose an optional mood and tags. Tap a highlighted mood again to clear it. The first save fixes streak eligibility. At a 05:00 cutoff, 02:30 belongs to the previous date. The active streak can end yesterday while today is still open. Earlier backfills do not fill gaps or reset the active streak.
- **Editor** opens straight to the page. Use the top buttons for undo, redo and Save. Tap **Aa** to set a font, size, text color, highlight or page background. Header, body and footer style the current paragraph. The plus button accepts photos, audio, PDFs and other files. Tap a caption or file title to edit it. Favorite photos are prioritized in Wrapped. Opening an original in another app grants read access to a temporary copy.
- **Voice notes** appear at the cursor. Tap the microphone once to record and again to finish. Tap the triangle to play or pause. Drag a waveform between words or set the cursor first, then tap the waveform and choose **Move to cursor**. Tap the waveform for removal and file options. Recordings made in this build use sampled sound levels. Older and imported clips have a decorative waveform. Older recordings appear at the end of the text until moved.
- **Vault** uses the in-app padlock and a 6–16 digit PIN. Choose a long, unique PIN. After five incorrect PINs, the device waits one minute. Each further mistake doubles the delay up to 24 hours. A successful PIN resets the count. No pages are erased. Tap **Save → Protect with PIN** in any entry or milestone. When editing a private page, choose **Keep in vault** to save changes. **Remove PIN and move to Journal** asks for your current PIN again even in an unlocked session. **Settings → Preferences → Remove vault PIN** also requires the current PIN and an empty vault. The same vault PIN protects all private pages. Saving an existing public page privately moves it into the vault. Previous backups may still contain its original public copy. The journal, timeline, search, streaks and Wrapped exclude sealed pages. Moving one back restores its original eligibility. Save private edits before leaving the app. Backgrounding relocks the vault except during an active system picker request. PIN recovery is unavailable.
- **To-do** keeps a separate list for each date, including future dates. Add with + or the keyboard, tap a task to cross it off, tap again to undo and use the bin to delete it. Journal and To-do remember dates separately while the app runs. **Insights** shows completed tasks divided by all tasks scheduled in the selected month, including future dates in that month. Deleting a task removes it from the calculation. Tasks are outside the vault and never affect journal streaks.
- **Settings → Appearances** has twelve skin previews, six journal icons, three discreet launcher icons, thirteen built-in backgrounds including Still, and a custom photo option. Choosing a skin loads its matching backdrop. Pick a different backdrop afterwards. Android controls the final shape of the icon and might take a moment to refresh the launcher. The icon choice stays on this device. Appearances also includes **Lite / Reduce Motion**.
- **Music** is in the upper-right corner. Lo-fi, music box and piano play through in a changing order. Rain, fireplace and forest wind loop as continuous soundscapes. Use the same menu for pause, volume or silence.
- **Journal → Add a milestone** starts a separate page on the chosen date. Give it a title and attach a photo with **+**. The first photo is the cover unless you select another. Find public milestones and earlier turning points in **Insights → Core Memories**. A completed quarter appears on the next quarter’s Insights screen when it has entries. Use **Insights → Core Memories → Wrapped** for the current quarter. Swipe cards and use the upper arrows to choose earlier quarters.

## Storage and recovery

Entries are saved explicitly. Ordinary text, tasks and the search index reside in private SQLite storage. A device screen lock is recommended. Vault bodies are encrypted and have no plaintext summaries. Each attachment and thumbnail has a random key stored with the owning page. File operations run off the UI thread. The feed fetches 12 rows at a time, photo previews are sampled to at most 720 pixels on the long side, and the wallpaper is sampled to 1440. The app uses lightweight CSS animation and no real-time blur. The local statistics pass reads compact summaries across the journal. Pages have an 850,000-byte serialized metadata limit, with file contents stored separately.

**Settings → Sync and Backup → Encrypted sync → Export** writes an encrypted `.kps` file via Android’s picker. Your pages, vault, tasks, attachments, wallpaper and journal preferences are included. Both local exports and manual Drive snapshots use a separate passphrase of 12 or more characters. Encryption uses PBKDF2-HMAC-SHA256 with 600,000 iterations, a random salt and AES-256-GCM records. The record index is authenticated and a terminal record is required. The vault remains sealed inside the backup. Source documents, readable temporary files and ordinary page text have different protections from a sealed archive. See the privacy policy.

**Restore replaces all current journal data.** Export a separate known-good copy first. The app authenticates the archive before import, stages attachments in a fresh directory, and switches file generations in the SQLite transaction. Leave free space for the snapshot, temporary working files and extracted media. A Drive backup replaces one named snapshot for the selected account. Keep an independent copy and both secrets. The developer cannot recover a lost PIN or passphrase.

## Source map and tests

| Location | Responsibility |
| --- | --- |
| `app/src/main/java/com/keepsake/journal/offline/` | Activity and local WebView bridge, journal, day calculation, media, encryption, archive, Drive |
| `app/src/main/assets/` | Offline UI, rich text, SVG artwork, styles, statistics, settings, fonts and six offline soundtracks |
| `app/src/main/res/` | Adaptive launcher icons, theme, sharing and backup rules |
| `app/src/test/` | JVM sync reconciliation, cutoff, record integrity and encrypted archive round-trip tests |
| `tests/` | Node logic tests and Python Playwright UI tests with a simulated bridge |

Run `node tests/logic.test.js`. Use `./gradlew -PandroidScreens testDebugUnitTest` for the optional Robolectric widget and journal checks. For the optional interface suite install Python Playwright and a Chromium browser, set `CHROMIUM` to its executable if needed, then run `python3 tests/ui.py`. The browser test covers all skins, launcher choices, daily tasks, monthly totals, music rotation, responsive widths, formatting, undo and redo, voice placement, PIN prompts, milestones, timeline, Wrapped, search, vault navigation, the offline policy and settings. The simulated bridge is outside the APK.

Before production release test changing icons and relaunching on different launchers, microphone permission denial and recording, large media, device rotation, short and long PINs, relocking, local export and restore, Drive consent and recovery on two devices. Profile startup and scrolling on a physical 2–3 GB device. A browser test cannot establish device performance.

The bundled fonts retain their individual SIL Open Font License notices under `assets/fonts/` and in Settings. The local Vorbis audio includes three original instrumental pieces and three crossfaded ambient loops.
