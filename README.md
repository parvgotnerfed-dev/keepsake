# KeepSake

[Download v1.2 test APK](https://github.com/parvgotnerfed-dev/keepsake/raw/refs/heads/main/downloads/KeepSake-1.2-debug.apk) · [Project ZIP](https://github.com/parvgotnerfed-dev/keepsake/archive/refs/heads/main.zip) · [Website](https://parvgotnerfed-dev.github.io/keepsake/)

**Already using v1.0 or v1.1?** Export and verify a backup before uninstalling. See the migration instructions below.

A personal Android journal that opens directly to your day. Writing, daily to-dos, vault access, local backups, attachments, skins, sound, insights and quarterly stories work offline. Google Drive is an optional destination you select in Settings.

| Project detail | Value |
| --- | --- |
| App / version | KeepSake 1.2.0 (3) |
| Application ID and namespace | `com.keepsake.journal.offline` |
| Minimum Android | Android 8.0, API 26, with an up-to-date Android System WebView |
| Compile / target SDK | 36 / 36 |
| Build tools | JDK 17, Android Build Tools 36.0.0, Android Gradle Plugin 8.13.2, Gradle 8.13 |
| Support | parvsrivastava626@gmail.com |

## Moving from the supplied 1.0 or 1.1 APK

**Export your journal before uninstalling.** The 1.2 test APK has a different signing certificate from both previous test builds. Android cannot install it over either copy. If you build both versions yourself using a consistent signing key, you can install the update normally.

1. In the old app, save any edits. Open **Settings → Encrypted backups → Export**. Choose a passphrase of 12 or more characters. Save the .kps file in Documents or another location outside the app.
2. Wait for the success message and verify the file exists in your file manager. Keep the passphrase, your separate vault PIN and a second copy of the file. Where possible, check restoration on another device before uninstalling.
3. Uninstall the old test build, install **KeepSake-1.2-debug.apk**, then use **Settings → Restore** and select the file. Restore replaces everything currently in the journal.
4. Verify your entries and open the vault with the original PIN. Version 1.2 reads both archive formats. Version 1.0 cannot read new exports with tasks.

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

## Where do I paste my Google OAuth client ID?

**There is no ID field in the source.** Register the Android client in Google Cloud. Play services identifies the caller by the installed package and signing certificate. The app requests Drive authorization with `Identity.getAuthorizationClient` in `MainActivity.java`. This flow needs no web client ID, client secret, localhost redirect, Firebase project, or `google-services.json`.

1. Create or select a [Google Cloud project](https://console.cloud.google.com/) and enable **Google Drive API**. Keep the same project for future versions that should see the same app data.
2. In **Google Auth Platform**, configure Branding, Audience and Data Access. Use KeepSake, the support address above and the published URLs below. For testing, add the Google accounts that will try the feature if the consent screen is in testing mode.
3. Request only `https://www.googleapis.com/auth/drive.appdata`. The app uses the hidden `appDataFolder` space. It does not browse general Drive files.
4. Under **Clients → Create client → Android**, enter `com.keepsake.journal.offline` and the SHA-1 shown for the actual build under `signingReport`. Use a separate Android client for each certificate in the same Google Cloud project. For Google Play installs, use Play Console’s app signing certificate SHA-1. The upload key may be different.
5. To try the included **KeepSake-1.2-debug.apk** without rebuilding, its signing certificate SHA-1 is `BC:C3:F1:42:FC:1A:1B:2B:DF:F0:AB:D0:10:C0:61:C0:62:42:2E:1D`. This fingerprint applies to that file only. A fresh local debug build will usually have another fingerprint. You can check any APK with `apksigner verify --print-certs path/to/file.apk`.
6. On a Play services device, open **Settings → Back up to Google Drive**. Enter a new backup passphrase and confirm Google access. On a second installation authorized in the same project, use the same Google account and passphrase to restore. Check photos, audio, documents and a PIN-locked page. A private vault keeps its original PIN.

Google consent, upload and restore require your own client registration, a network connection and a Google account. Access errors often come from an incorrect certificate, a disabled Drive API or a missing test user. There is no login prompt at launch or background sync.

### Google documentation

[Android authorization](https://developer.android.com/identity/authorization) · [Signing fingerprints](https://developers.google.com/android/guides/client-auth) · [Drive app data](https://developers.google.com/workspace/drive/api/guides/appdata) · [Google API user data policy](https://developers.google.com/terms/api-services-user-data-policy).

## Publish the legal pages

The supplied pages are ready to host. They are not live until you publish them. The public contact is parvsrivastava626@gmail.com. Review the policy, terms and Google consent disclosures before release, especially if you add telemetry, accounts, sharing or other services.

1. Push the contents of this directory to the root of a public GitHub repository. The included `.gitignore` excludes local builds, credentials and exports. Review staged files before committing.
2. In the repository, open **Settings → Pages**. Choose **Deploy from a branch**, branch **main**, folder **/docs**, then save.
3. Check the URLs in a signed-out browser. If the owner is `parvgotnerfed-dev` and the repository is named exactly `keepsake`, these are the expected paths. Change the owner or repository segment if needed.

| Field | Example URL after publication |
| --- | --- |
| Application home | `https://parvgotnerfed-dev.github.io/keepsake/` |
| Privacy policy | `https://parvgotnerfed-dev.github.io/keepsake/PRIVACY_POLICY.html` |
| Terms of service | `https://parvgotnerfed-dev.github.io/keepsake/TERMS_OF_SERVICE.html` |

The homepage, stylesheet and standalone HTML documents are in `docs/`. Google may require domain ownership verification before public release. Use a domain you control if required. The canonical legal text lives in [PRIVACY_POLICY.md](PRIVACY_POLICY.md) and [TERMS_OF_SERVICE.md](TERMS_OF_SERVICE.md). After editing it, run `python3 tools/legal.py` and commit the refreshed HTML and offline copies. Rebuild the app to include those changes.

## Using the journal

- **Journal** opens on the current logical date. Tap either arrow to move a day or tap the date to choose from a calendar. **Write My Day** opens the selected date, including any existing entry. Use **How did it feel?** and **Tags** on Journal for the selected day. Tap a highlighted mood again to clear it. Changes are saved immediately. A mood by itself never creates a memory or a writing streak. The first daily entry for that date takes the rating and tags with it, including when you protect the entry. The first save fixes streak eligibility. At a 05:00 cutoff, 02:30 belongs to the previous date. The active streak can end yesterday while today is still open. Earlier backfills do not fill gaps or reset the active streak.
- **Editor** opens straight to the page. Use the top buttons for undo, redo and Save. Tap **Aa** to set a font, size, text color, highlight or page background. Header, body and footer style the current paragraph. The plus button accepts photos, audio, PDFs and other files. Tap a caption or file title to edit it. Favorite photos are prioritized in Wrapped. Opening an original in another app grants read access to a temporary copy.
- **Voice notes** appear at the cursor. Tap the microphone once to record and again to finish. Tap the triangle to play or pause. Drag a waveform between words or set the cursor first, then tap the waveform and choose **Move to cursor**. Tap the waveform for removal and file options. Recordings made in this build use sampled sound levels. Older and imported clips have a decorative waveform. Older recordings appear at the end of the text until moved.
- **Vault** uses the in-app padlock and a 6–16 digit PIN. Choose a long, unique PIN. Five incorrect tries trigger a cooldown. Tap **Save → Protect with PIN** in any entry or milestone. When editing a private page, choose **Keep in vault** to save changes. **Remove PIN and move to Journal** asks for your current PIN again even in an unlocked session. **Settings → Remove vault PIN** also requires the current PIN and an empty vault. The same vault PIN protects all private pages. Saving an existing public page privately moves it into the vault. Previous backups may still contain its original public copy. The journal, timeline, search, streaks and Wrapped exclude sealed pages. Moving one back restores its original eligibility. Save private edits before leaving the app. Backgrounding relocks the vault except during an active system picker request. PIN recovery is unavailable.
- **To-do** keeps a separate list for each date, including future dates. Add with + or the keyboard, tap a task to cross it off, tap again to undo and use the bin to delete it. Journal and To-do remember dates separately while the app runs. **Insights** shows completed tasks divided by all tasks scheduled in the selected month, including future dates in that month. Deleting a task removes it from the calculation. Tasks are outside the vault and never affect journal streaks.
- **Settings → Studio** has twelve skin previews, six launcher icons, thirteen built-in backgrounds including Still, and a custom photo option. Choosing a skin loads its matching backdrop. Pick a different backdrop afterwards. Android controls the final shape of the icon and might take a moment to refresh the launcher. The icon choice stays on this device. Settings also includes **Lite / Reduce Motion**.
- **Music** is in the upper-right corner. Lo-fi, music box and piano play through in a changing order. Rain, fireplace and forest wind loop as continuous soundscapes. Use the same menu for pause, volume or silence.
- **Journal → Add a milestone** starts a separate page on the chosen date. Give it a title and attach a photo with **+**. The first photo is the cover unless you select another. Find public milestones and earlier turning points in **Insights → Core Memories**. A completed quarter appears on the next quarter’s Insights screen when it has entries. Use **Insights → Core Memories → Wrapped** or **Settings → Preview Quarterly Wrapped** for the current quarter. Swipe cards and use the upper arrows to choose earlier quarters.

## Storage and recovery

Entries are saved explicitly. Ordinary text, tasks and the search index reside in private SQLite storage. A device screen lock is recommended. Vault bodies are encrypted and have no plaintext summaries. Each attachment and thumbnail has a random key stored with the owning page. File operations run off the UI thread. The feed fetches 12 rows at a time, photo previews are sampled to at most 720 pixels on the long side, and the wallpaper is sampled to 1440. The app uses lightweight CSS animation and no real-time blur. The local statistics pass reads compact summaries across the journal. Pages have an 850,000-byte serialized metadata limit, with file contents stored separately.

**Settings → Export** writes an encrypted `.kps` file via Android’s picker. Your pages, vault, tasks, attachments, wallpaper and journal preferences are included. Both local exports and Drive use a separate passphrase of 12 or more characters. Encryption uses PBKDF2-HMAC-SHA256 with 600,000 iterations, a random salt and AES-256-GCM records. The record index is authenticated and a terminal record is required. The vault remains sealed inside the backup. Source documents, readable temporary files and ordinary page text have different protections from a sealed archive. See the privacy policy.

**Restore replaces all current journal data.** Export a separate known-good copy first. The app authenticates the archive before import, stages attachments in a fresh directory, and switches file generations in the SQLite transaction. Leave free space for the snapshot, temporary working files and extracted media. A Drive backup replaces one named snapshot for the selected account. Keep an independent copy and both secrets. The developer cannot recover a lost PIN or passphrase.

## Source map and tests

| Location | Responsibility |
| --- | --- |
| `app/src/main/java/com/keepsake/journal/offline/` | Activity and local WebView bridge, journal, day calculation, media, encryption, archive, Drive |
| `app/src/main/assets/` | Offline UI, rich text, SVG artwork, styles, statistics, settings, fonts and six offline soundtracks |
| `app/src/main/res/` | Adaptive launcher icons, theme, sharing and backup rules |
| `app/src/test/` | JVM cutoff, record integrity and encrypted archive round-trip tests |
| `tests/` | Node logic tests and Python Playwright UI tests with a simulated bridge |

Run `node tests/logic.test.js`. For the optional interface suite install Python Playwright and a Chromium browser, set `CHROMIUM` to its executable if needed, then run `python3 tests/ui.py`. The browser test covers all skins, launcher choices, daily tasks, monthly totals, music rotation, responsive widths, formatting, undo and redo, voice placement, PIN prompts, milestones, timeline, Wrapped, search, vault navigation, the offline policy and settings. The simulated bridge is outside the APK.

Before production release test changing icons and relaunching on different launchers, microphone permission denial and recording, large media, device rotation, short and long PINs, relocking, local export and restore, Drive consent and recovery on two devices. Profile startup and scrolling on a physical 2–3 GB device. A browser test cannot establish device performance.

The bundled fonts retain their individual SIL Open Font License notices under `assets/fonts/` and in Settings. The local Vorbis audio includes three original instrumental pieces and three crossfaded ambient loops.
