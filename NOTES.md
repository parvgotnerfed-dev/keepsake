# KeepSake 4.3.7

- **On this day** appears beside Recent memories only when earlier years have matching journal entries or milestones. It follows your journal day and excludes the vault.
- In **Settings → Sync and Backup → Encrypted backups**, set up daily or weekly local backups. Choose a folder and keep your passphrase safe. The first copy runs immediately. Android schedules later copies and may delay them. Use **Restore** with the saved .kps file and passphrase.
- After deleting a journal page, tap **Undo** within eight seconds to recover the saved page and its attachments. Locking the vault ends Undo for private pages. Milestones keep their existing recovery options.

## Historical notes for 4.3.6

Tap **Remind me** in **Settings → Preferences → Daily check-in** to show or hide the time, topics, test button and Android alert settings. Check-ins rearm when you reopen KeepSake. A delayed check-in can still arrive during the same journal day. Completed topics are skipped and tests do not use up the daily reminder.

## Historical notes for 4.3.5

In **Settings → Preferences**, turn on **Daily check-in** and select **Journal**, **Milestones**, **To-do** or any combination. All three start checked. KeepSake remembers your choices on this phone when you change the time or turn reminders off and on again. You get at most one reminder per journal day, only when a selected category needs attention. To-do includes overdue tasks and those due today or tomorrow.

## Historical notes for 4.3.4

The bottom bar now reads Journal, Milestones, Insights, To-do and Settings. **Your timeline** opens expanded. Tap its boxed heading to collapse it or reopen it. This choice is independent of **Recent memories**.

In **Settings → Preferences → Daily check-in**, tap **Send test** for an immediate notification without using the daily reminder. Check the notification shade and open sound settings if it is silent. For delivery at the chosen minute, tap **Precise timing** if shown and allow **Alarms & reminders**. Without this access Android may delay delivery. The regular check-in skips completed days and never repeats within the same journal day.

## Historical notes for 4.3.3

A one-time welcome note explains where journal entries are stored and how optional backups and Drive sync work. After seven separate days of use, a note on Journal offers a way to support KeepSake. Choose **Maybe later** to wait at least 60 days and seven additional days of use. Choose **Don’t ask again** or open the donation page to stop future requests on this device.

## Historical notes for 4.3.2

Milestones has its own tab, timeline and search. Pick Cyberpunk for Neon skyline or choose Midnight ink for a quieter dark background. Use the robot icon for Connect to AI and play or pause music from the header.

Screenshots and screen recording are allowed by default. Turn off **Allow screenshots and screen recording** in **Settings → Preferences** to block capture in the app and quick-entry windows on this device. This does not hide widgets on the launcher.

**Settings → Preferences → Daily check-in** is off by default. Turning it on requests notification access if needed. Choose a time (initially 8:30 pm). KeepSake sends at most one local reminder per journal day, with prompts for missing entries or milestones and counts for unfinished tasks from earlier days or due today or tomorrow. The selected task day is its deadline. Timing can vary when the device sleeps.

Foreground sync checks slow down during inactivity. Widgets refresh on changes and at the journal day boundary. Background animations pause when idle or editing.

## Historical notes for 4.3.1

Drive sync requires explicit Google sign-in or Turn on sync. It uses the private Drive folder separately from MCP. MCP can exchange task priorities, including an empty priority to clear it. The bin keeps the task date, priority and local deletion time. Older deleted records have no deletion timestamp.

## Historical notes for 4.2.2

The regular Android release uses version code 16, the original app ID, the existing GitHub release certificate and the existing Google audience. Only the public Worker URL and public client ID are built into the app. The server is deployed separately from the mcp-server branch. Both live OAuth discovery URLs returned metadata. Live Google sign-in, account sync, physical upgrades, AI clients and server erasure still need verification. Local checks passed for 10 Node tests, 12 Android JVM tests and the SQL privacy check. GitHub Actions runs release lint and the Android and interface tests before publication.

Drive recovery remains read-only. Updates preserve old Drive files and do not sync subsequent journal changes. AI sync starts off. Use local encrypted backups for new changes.

## Plan and tradeoffs

* Keep native SQLite authoritative while offline. Only explicit task fields, public milestone ID/date/title and Lite/skin can cross the MCP boundary. Never serialize pages, the preferences object, backup files, voice, images, moods, account details or vault data. Local recovery can retain a full deleted milestone with its files.
* Legacy Drive uploads (including encrypted snapshots) conflict with the journal rule. Disable both upload paths and old automatic jobs. Preserve explicit old Drive recovery and local encrypted export. Do not erase old Drive copies. The phone cannot control a separately chosen cloud destination in Android’s file picker. Choose local storage. No automatic network calls while AI is off. User-initiated actions such as update checks, Google recovery and confirmed account erasure remain explicit.
* Reuse Credential Manager. Worker verifies Google signatures, issuer, audience, nonce and time, routes by stable subject, and separates phone access from scoped MCP tokens. Use a dedicated Google Web client for the Worker if preferred. No secret in source or APK. Pin the Worker origin at build time.
* One SQLite-backed Durable Object per account serializes conditional writes. Keep tombstones until restored or server erase. Use the Workers Free plan only. No paid upgrade is required for the local tests. See SETUP.md for quotas and deployment gates.

## Implemented behavior

- Settings → Connect to AI (MCP) requires opt-in before any AI account request. A build with no KEEPSAKE_MCP_ORIGIN fails closed. The regular app's existing public Web ID stays in gradle.properties. The selected ID token never enters JavaScript. A native Keystore key encrypts the phone session. Each local data set stays bound to the first verified Google subject, including after disconnect. Use clean test devices for different accounts.
- AI reads and writes tasks, public milestone titles and Lite/skin preferences only. The app projects data from tasks, public core=2 milestones and two typed preference fields. It never exports journal bodies, excerpts, moods, vault data, photos, music or full settings to the Worker. Text intentionally put in a shared title or task is visible. Anyone operating the server or authorized client can read shared fields.
- SQLite holds changes offline. Each sync sends at most 50 conditional writes plus a revision cursor. The server returns acknowledgments and up to 50 changed records. Foreground polling, resume, edits, widget changes and manual sync retry. No continuous background sync service. A full projected comparison on the phone favors simplicity over speed for very large collections. Same-record conflicts pause just that item. Recovery lets the user choose and retains a local previous version. Stale AI writes fail and require a fresh read.
- The ten tools are list_todos, add_todo, edit_todo, complete_todo, delete_todo, restore_todo, list_milestones, add_milestone, get_settings and change_settings. Task and public milestone deletions are recoverable. Local milestone files stay linked to a trashed page. Recovery works while off. Task trash and conflict history are local and separate from exported backups. Ordinary journal and vault deletion behavior stays unchanged.
- Streamable HTTP uses stateless JSON responses to POST /mcp. Notifications return 202. No SSE subscription is needed. OAuth discovery, preapproved public client callbacks, authorization code with S256 PKCE, Google browser flow, explicit consent, revocation, rotating refresh tokens and exact resource validation when supplied are implemented without runtime npm dependencies. The endpoints accept clients omitting resource only for this single fixed audience. Authenticated account routing uses a SHA-256 identifier derived from Google's verified sub. A routing identifier alone grants no access. Sessions use random credentials checked by stored digests. Google sign-in uses separate short-lived nonces. Access tokens last one hour, refresh tokens 14 days and phone sessions 30 days. Reconnect when prompted.
- Online disconnect revokes all AI and phone grants for that account. Offline disconnect stops this phone immediately and shows a revocation warning. An in-flight request may already have been delivered. Confirmed server deletion additionally requires fresh Google identity and the same owner. The app does not offer server undelete. A database generation change resets old sync cursors after reauthorization. The local journal, shared items, trash and history remain. Cloudflare recovery history and independent client copies are outside this operation.
- A production review should include abuse protection and per-route quotas for public auth endpoints, real client compatibility, error recovery and provider retention. The Worker is intended for private testing first.
