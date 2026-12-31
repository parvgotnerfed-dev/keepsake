# KeepSake Privacy Policy

Effective 31 December 2026 · Android package `com.keepsake.journal.offline`

KeepSake is an offline journal. You can write, use the vault, customize the app and view insights without an account. The developer does not operate a server that receives your journal. KeepSake has no advertising, analytics or tracking SDKs.

## What KeepSake stores on your device

KeepSake stores the pages you save, their dates and times, ratings, tags, milestone details, to-dos and completion status, preferences and selected attachments in app-private storage. It also keeps thumbnail copies and a resized version of a custom wallpaper. Your launcher icon choice stays on this device. The app calculates task completion, streaks, mood patterns and Quarterly Wrapped on your device.

Ordinary page text, tasks and search information are stored in the local database. A private PIN protects vault content with encryption. Vault pages are omitted from the regular journal, search, statistics, timeline and Wrapped. The vault does not lock the rest of the app. Attachment files are encrypted with keys held in their associated entries. For ordinary entries those keys reside in the local database. Use a device screen lock to protect your other pages. Optional moods and tags are saved with your entry when you confirm Save. When you move the associated daily entry into the vault, its mood and tags move with it. Returning a page to Journal requires re-entering your PIN. Removing the vault PIN also requires that PIN and an empty vault.

## Welcome and support notes

KeepSake stores a welcome flag, the most recent day of use, a count of active days and when a support note can next appear. These values stay on this device. Choosing Don’t ask again or opening the donation page replaces the counters with a local opt-out. The app does not check whether you made a donation.

## Optional daily check-in

Daily check-ins are off by default. KeepSake requests notification access only when you turn them on in Settings → Preferences. For precise timing, you can also grant Android alarm access. Sending a test uses a generic message and leaves the daily schedule unchanged. A local alarm checks for an entry and a milestone and counts unfinished to-dos through tomorrow. A reminder may show counts and relative deadlines. It contains no titles or journal text. The schedule and reminder history stay on this phone. Turn off Daily check-in to cancel reminders.

## App lock and home screen

Screenshots and screen recording are allowed by default, including while viewing private pages. To ask Android to block capture in KeepSake and its quick-entry panels, turn off Allow screenshots and screen recording in Settings → Preferences. This choice stays on this device. It does not protect launcher widgets, notifications, or files opened in other apps.

App lock uses Android’s authentication prompt. KeepSake receives the authentication result and never receives your fingerprint, face data or device credential. The lock setting and vault PIN attempt delays stay on your device. App lock controls access to the interface. It does not change how ordinary pages are stored or stop background sync.

Unless app lock is enabled, the To-do widget shares today’s task labels and completion status with your launcher. The same rule applies to today’s non-vault milestone titles on the Milestones widget. Enabling app lock hides the list and requires authentication for widget actions. The writing panels save ordinary pages. Use the full editor for PIN-protected pages. The donation button opens GitHub in an external app.

## Manual updates

Check for updates contacts the public GitHub Releases API only when you tap it. The version comparison happens on your device. GitHub receives routine connection information such as your IP address. The request includes no journal content or account credentials. If you request a download, KeepSake fetches the APK from GitHub into its private cache and checks its checksum, app identity and signing certificate. Android asks you to authorize installation. You can decline the update.

## Files and microphone

The Android picker gives KeepSake access to files you select. KeepSake requests microphone permission when you choose to record a voice note. KeepSake samples audio levels during recording to draw the waveform stored with your entry. Denying that permission leaves other journal features available. You can change microphone access in Android settings.

Importing, playing or opening files and creating or restoring a backup can produce readable temporary files in the app’s private cache. Temporary working files are removed after use or on a later startup. If you choose an external viewer, it receives access to a readable copy. Your chosen viewer or file provider may keep or transmit that copy under its own privacy policy.

## Connect to AI (MCP)

The connection is off by default. Opening this setting does not contact a server. If you enable it, Android Credential Manager asks you to choose a Google account. The configured Worker verifies a Google ID token and uses a pseudonymous identifier derived from the Google account subject. The phone keeps the selected email and account binding locally. A separate session credential is encrypted using Android Keystore. The AI app uses a separate Google sign-in and consent screen.

The phone shares to-do text, dates, priorities and completion, public milestone titles and dates, Lite mode and skin index, plus record IDs, revisions and deletion markers. Journal pages, milestone bodies, vault entries, moods, tags, attachments and other preferences are never sent to the AI service. Text you put in shared titles or tasks is shared even if sensitive. Only use a server and clients you trust. The server operator and authorized clients can read synced fields. These fields are not end-to-end encrypted. Client conversations and copies follow each client’s policies.

While connected, the phone checks for changes when opened, on changes and periodically while in use. Widget changes can trigger a check. Disconnect stops phone sync and attempts to revoke all linked sessions. If offline, reconnect and disconnect online to finish revocation. A request already sent may complete. Disconnecting retains the server copy. An explicit Delete server data request requires confirmation and a fresh Google sign-in. It clears the active account database, including shared trash and sessions. KeepSake offers no undo. Cloudflare may retain provider recovery history for up to 30 days. Other clients, previous exports, older Drive copies and local records are unaffected. Reconnecting can upload current allowed items again.

## Local backups, anniversaries and Undo

Automatic local backups are off by default. If you turn them on, KeepSake asks for continuing access to the folder you choose. Android Keystore protects a saved copy of your backup passphrase on this device. The schedule, folder permission and saved passphrase stay separate from exports and sync. Keep your passphrase separately to restore on another phone. Vault pages also require the vault PIN.

KeepSake checks the encrypted file after writing it. Each schedule keeps the latest three verified copies and removes older unchanged copies it created. Changing the setup starts a new set. Turning backups off forgets the saved passphrase and releases folder access. Files already saved remain in the folder. Deleted pages may still be present in earlier backups.

On this day uses local dates and excludes the vault and removed milestones. Undo retains the last deleted journal record in memory for up to eight seconds with its attachments kept locally. Private records stay encrypted and locking the vault ends private Undo.

## Optional Google Drive sync and backups

Open Settings → Sync and Backup → Google sign-in to enable automatic sync. KeepSake uses the drive.appdata permission to read, write and remove superseded records in its private folder on the Google Drive account you select. It cannot browse your other Drive files. Edits and deletions can sync in the background and across devices. Sign out to stop future sync on this device. Existing copies remain in Drive.

Synced records include journal pages, milestones, attachments, to-dos and priorities, preferences and vault data. The vault keeps its PIN encryption. Ordinary entries rely on Google account security and do not use the separate export passphrase. Drive sync does not grant the AI service access to your journal or Drive. If you enable both services, shared fields like to-dos can pass between them through your phone. Each connection can be turned off independently.

Encrypted exports use a separate passphrase. Keep a local copy for recovery. See the [Google Privacy Policy](https://policies.google.com/privacy) and [Google Account connections](https://myaccount.google.com/connections).

## Retention and deletion

Tasks and public milestones moved to trash are recoverable from Settings → Connect to AI (MCP) → Recovery, including while disconnected. Use the bin in To-do to restore a task. Deleted milestone details remain excluded from AI. Conflict history stays on the device. Ordinary journal and vault deletion still permanently removes the local entry and its attachments. Earlier backups are independent. Restoring a snapshot replaces the current journal and pauses Drive and AI sync. Local task trash and conflict history are separate from exports. Clearing app storage or uninstalling can permanently destroy unsaved or unexported data.

## Your choices and questions

Keep your PIN and backup passphrase safe. The developer cannot recover them. Avoid emailing private entries, passwords or PINs. For privacy questions or requests, contact [parvsrivastava626@gmail.com](mailto:parvsrivastava626@gmail.com). Information you choose to send in a support email is used to answer your request.

If this policy changes, an updated version and effective date will be posted here.
