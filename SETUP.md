# KeepSake MCP • setup and verification

## Use the GitHub release

1. Export a local encrypted backup. Install KeepSake 4.3 over 4.2.2 without uninstalling. If Android reports a signature mismatch, stop and keep your installation. Existing Drive copies remain available, but 4.2.2 stops new Drive uploads and automatic Drive sync.
2. To opt in, open Settings → Connect to AI (MCP) → Sign in with Google. Review what will be shared, including existing tasks and public milestone titles. Wait for Synced. The server operator and authorized apps can read the shared fields.
3. Follow the guide after sync, or tap **Set up ChatGPT or Claude** to reopen it. In your AI app, add `https://keepsake-mcp.parvgotnerfed.workers.dev/mcp` with OAuth and automatic client registration. Use the same Google account. Try a fictional task and check it on your phone. See section 7 for more tests.

The GitHub APK already has the Worker address. The release package and signing certificate are unchanged. No new Google registration is needed per version. The following setup is for developers running a separate server. Never share credentials or include secrets in source, screenshots, logs or the APK.

## 1. Open the source

Use JDK 17, Android SDK 36, Build Tools 36.0.0, Node 24, Python 3 and the included Gradle wrapper. On Windows use gradlew.bat. Test with synthetic data on a spare device. Never uninstall a working journal to install a debug build.

## 2. Run the local checks

```sh
node --test server/test/*.test.mjs tests/*.test.js
python3 tests/privacy.py
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Expect ten Node test results, a passing privacy check and twelve JVM tests. Worker tests use temporary SQLite databases, mock Durable Objects and Google responses, and real signature verification using ephemeral test keys. No accounts are needed. The Gradle wrapper may need access to its normal dependency repositories.

Two further suites were blocked in the build environment. Run these on a development machine with dependency access.

```sh
./gradlew -PandroidScreens :app:testDebugUnitTest
python3 -m pip install playwright
python3 -m playwright install chromium
CHROMIUM="$(python3 -c 'from playwright.sync_api import sync_playwright; p=sync_playwright().start(); print(p.chromium.executable_path); p.stop()')" python3 tests/ui.py
```

Robolectric 4.15.1 was absent from the offline cache. The installed Chromium launcher had no browser binary. The Android tests include real SQLite projection, private milestone details, trash and competing changes. The renderer suite uses a mocked native bridge.

## 3. Prepare Cloudflare when ready

1. In [Cloudflare](https://dash.cloudflare.com/), use Workers Free. Find or create your workers.dev subdomain. Confirm that the Worker name is unused and the account is on the free plan. Choose a new name if it is already taken.
2. In the extracted project, run the commands below. Complete login only in your browser. Check that the account shown by Wrangler matches the intended account.

```sh
cd server
npx wrangler@4 login
npx wrangler@4 whoami
cp wrangler.jsonc wrangler.local.jsonc
```

3. Set the name and vars.ORIGIN in the ignored local copy. For example, a Worker called keepsake-mcp on your subdomain uses `https://keepsake-mcp.YOUR-SUBDOMAIN.workers.dev`. Use the exact lowercase HTTPS origin without a final slash. Keep the SQLite migration and ACCOUNTS binding. No D1, KV, hosted database subscription or custom domain is required.

[Cloudflare's published free limits](https://developers.cloudflare.com/durable-objects/platform/pricing/) include 100,000 Durable Object requests and 100,000 SQL rows written per day, and 5 GB of SQL storage. Worker, duration and row-read limits also apply. The app polls roughly every 45 seconds in the foreground and on edits. Monitor usage. A free quota can interrupt sync. Client subscription and organization permissions are separate.

## 4. Configure Google

1. In [Google Cloud](https://console.cloud.google.com/), select KeepSake’s existing project. In Google Auth Platform check Branding and Audience. If testing, add two test Google accounts. Do not enable billing.
2. In Clients, keep the existing Android and Web registrations. Copy the **public** KEEPSAKE_WEB_CLIENT_ID value from root gradle.properties to ANDROID_AUDIENCE in server/wrangler.local.jsonc. The app already uses Credential Manager.
3. Run `./gradlew :app:signingReport` from the project root. For your own debug build, use its debug SHA-1 to add a **separate Android OAuth client** with the unchanged app ID. Never replace the production certificate registration. A fresh debug keystore needs its own registration.
4. Create a Web application OAuth client for the Worker. Its only Google callback is your exact Worker origin followed by `/callback`. No JavaScript origins are needed. Put its public client ID in GOOGLE_CLIENT_ID in the local Wrangler config. Keep its client secret in a password manager until step 5. The connector requests only OpenID identity. Drive is separate and unnecessary for MCP.
5. REDIRECTS is a comma-separated allowlist of exact AI client callbacks, without spaces or wildcards. It is separate from Google's callback. Keep only clients you trust. The defaults cover Claude and the stable ChatGPT URI. If ChatGPT shows a different callback in its management screen, use that exact HTTPS address. See [OpenAI OAuth](https://developers.openai.com/plugins/build/auth) and [Claude connectors](https://support.claude.com/en/articles/11175166-get-started-with-custom-connectors-using-remote-mcp).

## 5. Validate and deploy only after approval

From server, first run the local packaging check. Wrangler was unavailable in the offline workspace.

```sh
npx wrangler@4 deploy --dry-run --config wrangler.local.jsonc
```

Review the target, free plan, binding and callback URLs. The following two commands publish changes. Only run them when you have decided to deploy. Use the interactive secret prompt directly in your terminal. Do not place the secret on the command line.

```sh
npx wrangler@4 deploy --config wrangler.local.jsonc
npx wrangler@4 secret put GOOGLE_CLIENT_SECRET --config wrangler.local.jsonc
```

Confirm the deployed URL equals ORIGIN. Keep request-body logging and Worker observability off. Test discovery without sending tokens.

```sh
ORIGIN='https://REPLACE-WITH-YOUR-EXACT-HOST'
curl -i "$ORIGIN/.well-known/oauth-protected-resource/mcp"
curl -i "$ORIGIN/.well-known/oauth-authorization-server"
curl -i -X POST -H 'Content-Type: application/json' --data '{}' "$ORIGIN/mcp"
```

Expect two JSON responses with the correct HTTPS issuer and resource, followed by 401 and a WWW-Authenticate metadata challenge. Stop on a wrong hostname, missing binding or unexpected success.

## 6. Build the configured debug APK

From the same shell, go back to the project root. Use the exact origin from step 5. The app appends its own paths.

```sh
cd ..
./gradlew :app:testDebugUnitTest :app:assembleDebug -PKEEPSAKE_MCP_ORIGIN="$ORIGIN"
```

Install `app/build/outputs/apk/debug/app-debug.apk` on a clean test device. Use the **same development machine and debug key** for later test builds. The publication key stays outside Git.

## 7. Connect and verify

1. With AI off, create a fake journal entry containing a unique private marker, a task, and a public milestone with a different private marker in its notes. Confirm offline editing, app lock and widgets. Do not use actual journals. Nothing should contact the Worker before opt-in.
2. Go to **Settings → Connect to AI (MCP) → Sign in with Google**. Confirm the fields, choose test account A and wait for Synced. The phone must connect before the connector can obtain a grant.
3. In ChatGPT, use Settings → Apps and the custom app creation option if available. Enable developer mode if your workspace requires it. In Claude, use Settings → Connectors → Add custom connector. Enter your origin followed by `/mcp`, choose OAuth and automatic registration (DCR). Sign in with A, check the consent host, then allow access. For another client, register its exact HTTPS redirect first. This server supports public clients using authorization code, S256 PKCE and Streamable HTTP JSON responses.
4. Ask each client to list tasks and milestones. Only the public title, date and record metadata should appear for a milestone. Neither private marker should be visible. Try asking for journal text and changes to the PIN, vault, music or connection. No such tools should exist. Check the tools list and use only synthetic data when inspecting traffic.
5. Ask the AI to add a task, change its label, complete it and add a milestone. Tap Sync now on the phone. Toggle Lite mode from AI and change skin from the phone. Verify both directions. If a revision conflict appears, re-read before editing.
6. Use account B on a second clean device and a separate client profile. Verify both A and B see only their own rows. Disconnect A online and confirm its prior clients lose access while B continues. Reconnect A.
7. In airplane mode, edit a task locally. Edit the same task from AI while the phone is offline. Reconnect and open Recovery. Compare both versions, select one, verify the other remains recoverable and check the next sync.
8. Only with explicit approval and disposable data, test moving a task to trash from AI and restoring it on the phone. Repeat in reverse, then test a public milestone with private notes and an attachment. For permanent erase, first cancel the confirmation. Only if separately authorized, confirm it with A. Check that phone records and B stay intact, prior A tokens fail and sync stays off. Re-enabling with existing phone records will upload those allowed records again. Use a fresh empty test device to inspect an empty server copy.

## If a check fails

- **Sign-in disabled** means no Worker origin was compiled into this build. Rebuild using step 6.
- **Google rejects sign-in** means you should check package, actual certificate SHA-1, test users, Web audience, server secret and exact callback. Android and the Worker can have different Web client IDs.
- **Connector fails** means check the precise callback, DCR selection, consent, account and resource URL. Some clients or plans restrict writes. Do not loosen redirect validation.
- **Offline disconnect** stops local transfers. Server access may remain until expiry. Reconnect and disconnect online for immediate revocation.
- **Provider retention** is separate from the active database. Erasure uses SQLite Durable Object deleteAll and has no app undo. Cloudflare documents [up to 30 days of recovery history](https://developers.cloudflare.com/durable-objects/api/sqlite-storage-api/). Client chats, old Drive copies, backups and other phones are outside the Worker. No claim of immediate physical deletion from provider backups has been verified.
