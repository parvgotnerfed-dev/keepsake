# KeepSake Privacy Policy

Effective 30 December 2026 · Android package `com.keepsake.journal.offline`

KeepSake is an offline journal. You can write, use the vault, customize the app and view insights without an account. The developer does not operate a server that receives your journal. KeepSake has no advertising, analytics or tracking SDKs.

## What KeepSake stores on your device

KeepSake stores the pages you save, their dates and times, ratings, tags, milestone details, to-dos and completion status, preferences and selected attachments in app-private storage. It also keeps thumbnail copies and a resized version of a custom wallpaper. Your launcher icon choice stays on this device. The app calculates task completion, streaks, mood patterns and Quarterly Wrapped on your device.

Ordinary page text, tasks and search information are stored in the local database. A private PIN protects vault content with encryption. Vault pages are omitted from the regular journal, search, statistics, timeline and Wrapped. The vault does not lock the rest of the app. Attachment files are encrypted with keys held in their associated entries. For ordinary entries those keys reside in the local database. Use a device screen lock to protect your other pages. Optional moods and tags are saved with your entry when you confirm Save. When you move the associated daily entry into the vault, its mood and tags move with it. Returning a page to Journal requires re-entering your PIN. Removing the vault PIN also requires that PIN and an empty vault.

## App lock and home screen

App lock uses Android’s authentication prompt. KeepSake receives the authentication result and never receives your fingerprint, face data or device credential. The lock setting and vault PIN attempt delays stay on your device. App lock controls access to the interface. It does not change how ordinary pages are stored or stop background sync.

Unless app lock is enabled, the To-do widget shares today’s task labels and completion status with your launcher. The same rule applies to today’s non-vault milestone titles on the Milestones widget. Enabling app lock hides the list and requires authentication for widget actions. The writing panels save ordinary pages. Use the full editor for PIN-protected pages. The donation button opens GitHub in an external app.

## Manual updates

Check for updates contacts the public GitHub Releases API only when you tap it. The version comparison happens on your device. GitHub receives routine connection information such as your IP address. The request includes no journal content or account credentials. If you request a download, KeepSake fetches the APK from GitHub into its private cache and checks its checksum, app identity and signing certificate. Android asks you to authorize installation. You can decline the update.

## Files and microphone

The Android picker gives KeepSake access to files you select. KeepSake requests microphone permission when you choose to record a voice note. KeepSake samples audio levels during recording to draw the waveform stored with your entry. Denying that permission leaves other journal features available. You can change microphone access in Android settings.

Importing, playing or opening files and creating or restoring a backup can produce readable temporary files in the app’s private cache. Temporary working files are removed after use or on a later startup. If you choose an external viewer, it receives access to a readable copy. Your chosen viewer or file provider may keep or transmit that copy under its own privacy policy.

## Optional Google sign-in

When you sign in from Google sync, Android Credential Manager handles account selection and Google Play services handles Drive authorization. KeepSake saves your selected email, the original sync account, sync status and record revisions in private app storage. It checks the Drive email before syncing. It does not store Google tokens in the journal, include account selection in manual backups or send credentials to a developer server. A previously selected 2.0 account requires Turn on sync. Signing in from a manual backup prompt only selects an account.

Signing out stops future sync, clears the current selection and asks Credential Manager to clear the session. Transfers already in progress can finish. The local journal and original sync account association remain to prevent an automatic upload to another account. Signing out does not delete cloud data, lock the local journal or revoke Google access.

## Optional Google Drive access

KeepSake uses the `drive.appdata` scope to read, create, replace and remove its own data in your private Drive app folder. It does not request access to unrelated Drive files. Google may remember your permission.

When enabled, sync automatically transfers saved pages, tags, moods, tasks, attachments, thumbnails, wallpaper, preferences, vault ciphertext and vault verification data. Transfers can occur in the background. Google processes this data, record identifiers, revisions, timestamps, account and connection information. Ordinary synced entries and their attachment keys rely on Google account and Drive protections. They have no separate end-to-end passphrase. Vault bodies remain encrypted under your PIN. KeepSake never sends the PIN itself. Earlier copies may remain on other devices or in storage history.

Manual backups use a separate passphrase locally. KeepSake sends the encrypted snapshot to Drive only when you request a Drive backup. It never sends the backup passphrase to Google. See the [Google Privacy Policy](https://policies.google.com/privacy).

KeepSake uses information obtained through Google APIs only to select your account and provide the sync, backup and restore features you request. Its use and transfer of this information follow the [Google API Services User Data Policy](https://developers.google.com/terms/api-services-user-data-policy), including the Limited Use requirements. The developer does not sell Google user data, use it for advertising or provide it to data brokers.

## Retention, deletion and control

Use the page options menu inside a saved entry to remove its local copy and attachments. Use the bin beside a task to delete it. Copies you selected from other apps remain there. To remove the entire local journal, clear KeepSake’s app storage in Android settings or uninstall it. Uninstalling can make unexported pages irrecoverable. KeepSake does not create a developer account that needs to be closed.

Synced deletions propagate to linked devices when they connect. KeepSake removes superseded sync files after successful transfers and retains deletion markers to prevent a disconnected phone from bringing deleted entries back. To remove cloud copies, sign out on all devices first so local data cannot upload again. Deleting hidden app data removes both sync data and manual Drive snapshots.

A manual Drive backup persists separately. Saving a new snapshot replaces the previous snapshot for that account. To remove the stored backup, use Google Drive settings, Manage apps, KeepSake, Options and Delete hidden app data where available. You can revoke authorization in [Google Account connections](https://myaccount.google.com/connections). Revoking access alone may leave stored data in Drive. Delete local exports or copies in other providers separately. Deleting a task or page on this device does not edit an earlier backup.

## Your choices and questions

Keep your PIN and backup passphrase safe. The developer cannot recover them. Avoid emailing private entries, passwords or PINs. For privacy questions or requests, contact [parvsrivastava626@gmail.com](mailto:parvsrivastava626@gmail.com). Information you choose to send in a support email is used to answer your request.

If this policy changes, an updated version and effective date will be posted here.
