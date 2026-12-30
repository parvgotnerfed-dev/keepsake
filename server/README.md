# KeepSake MCP Worker

This branch adds the Worker under `server/`. The Android release on main predates MCP. Connect a configured MCP build of the app before authorizing an AI client.

## Cloudflare Workers Builds

| Field | Value |
| --- | --- |
| Worker name | `keepsake-mcp` |
| Production branch | `mcp-server` |
| Root directory | `server` |
| Build command | Leave blank |
| Deploy command | `npx wrangler deploy` |
| Non-production branch builds | Off |

The first deployment creates a SQLite Durable Object binding. The Worker returns HTTP 503 until configured. Use the Worker’s **Settings → Variables and Secrets** for the following runtime values. Do not put these in build settings or Git.

| Name | Type | Value |
| --- | --- | --- |
| ORIGIN | Text | Exact HTTPS Worker origin without a trailing slash or path |
| GOOGLE_CLIENT_ID | Text | Public ID of the Google Web application OAuth client used by this Worker |
| GOOGLE_CLIENT_SECRET | Secret | The matching client secret, entered directly in Cloudflare |

Use the existing KeepSake Google Cloud project. The Web client’s authorized redirect URI is the Worker origin followed by `/callback`. The Android audience in Wrangler is the public ID already in KeepSake's gradle.properties. Leave the existing Android registration intact. The AI client callback allowlist is separate from Google’s callback.

After configuration, check `/.well-known/oauth-protected-resource/mcp` for the expected HTTPS resource. Unauthenticated POST to `/mcp` must return 401. Use the Worker origin plus `/mcp` in clients supporting OAuth dynamic registration and PKCE. Run `npm test` in this directory using Node 24 for local tests. These use mocked Google and Durable Object services and temporary SQLite databases. Live interoperability requires separate verification.

After a branch or root directory change, verify that the active Cloudflare build uses the latest `mcp-server` commit and the `server` directory. The project homepage is separate from the MCP discovery endpoints.
