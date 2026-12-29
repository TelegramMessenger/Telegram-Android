# NEXGRAM Platform

This document defines the production direction for the NEXGRAM Android fork.

## 1. Telegram sign-in

NEXGRAM keeps Telegram's native MTProto sign-in flow. The fork must use its own Telegram API application credentials from https://my.telegram.org, not copied credentials or placeholder values.

Required build inputs:
- TELEGRAM_API_ID
- TELEGRAM_API_HASH

These values must be injected through the build environment or local untracked configuration. Never commit them to the repository or paste them into chat. GitHub Actions should read them from repository Actions secrets. Until configured, a production login build is not ready.

The Android app must continue to use Telegram's official MTProto protocol and must not collect or proxy users' login codes or 2FA passwords through NEXGRAM servers.

## 2. NEXGRAM backend

The backend is a separate service from Telegram's infrastructure. Telegram continues to carry ordinary cloud chats; NEXGRAM's service stores only NEXGRAM-specific features:
- NEX wallet ledger and balances;
- NFT-like collectible ownership and collections;
- profile verification and NEXGRAM roles;
- admin audit events;
- separate test and production environments.

No real-money deposits, withdrawals, crypto conversion, or marketplace trading are part of the first release. NEX is an in-app points balance only.

## 3. Identity and authorization

A Telegram numeric user ID is the stable account key. A username is not an authorization credential because it can change.

The Worker now implements a Telegram Mini App identity bridge:
- `POST /api/auth/telegram-webapp` accepts Telegram's raw `initData`, verifies its HMAC using the bot token, and rejects data older than five minutes.
- On successful verification it upserts the Telegram profile and wallet, then issues a 24-hour HMAC-signed NEXGRAM session.
- `GET /api/me` accepts that session as a Bearer token and returns the signed-in user's own profile, NEX balance, and owned collectibles.
- The API never accepts a raw Telegram user ID as proof of identity.
- Admin routes remain separately protected by Cloudflare Access and the server-side email allowlist.

Required Worker secrets (set with `wrangler secret put`, never commit values):
- `TELEGRAM_BOT_TOKEN` — token of the NEXGRAM sign-in bot. Create/configure the bot with BotFather and set its Mini App URL to the deployed Worker/Pages origin.
- `SESSION_SECRET` — random secret of at least 32 characters, unique per environment.

Required Worker vars:
- `ACCESS_TEAM_DOMAIN`
- `ACCESS_AUD`
- `ADMIN_EMAILS`

Do not store Telegram login codes, 2FA passwords, MTProto auth keys, or Telegram API credentials on the NEXGRAM backend. The native Android app still needs a secure hand-off from the Telegram Mini App session to the app before it can call `/api/me`; that hand-off and deployment configuration are not yet completed.

## 4. Wallet rules

- Store balances as integer NEX units.
- Record every credit/debit in an append-only ledger.
- Enforce sufficient funds and idempotency on the server.
- Never accept a client-provided resulting balance.
- Show transfer fees before confirmation (initial fee can be zero).
- Test and production ledgers must never share records.

## 5. NFT rules

The first version uses centrally managed digital collectibles, not blockchain tokens:
- collections and item definitions;
- unique ownership records;
- rarity metadata;
- profile display/equip state;
- admin grants and revocations with audit records.

## 6. Environments

Use distinct backend deployments and databases for test and production. Test data must never be copied into production automatically. Production admin access must be explicitly configured by the project owner.

## 7. Deploying the NEXGRAM Hub

The Worker serves both the API and static files from `nexgram-backend/admin`. After creating a Cloudflare D1 database and replacing the database ID in `wrangler.toml`, apply the schema and set secrets:

```bash
cd nexgram-backend
npx wrangler d1 execute nexgram-production --remote --file=./schema.sql
npx wrangler secret put TELEGRAM_BOT_TOKEN
npx wrangler secret put SESSION_SECRET
npx wrangler deploy
```

Set `ACCESS_TEAM_DOMAIN`, `ACCESS_AUD`, and `ADMIN_EMAILS` as Worker vars in the Cloudflare dashboard. Protect the admin page with a Cloudflare Access application. Do not expose admin routes without Access.

Create a Telegram bot with BotFather, configure its Mini App URL to the deployed Worker origin plus `/hub.html`, and launch that Mini App from the bot. The Hub page verifies Telegram's signed `initData`, then loads `/api/me`. Opening `hub.html` in an ordinary browser will not authenticate and is expected to show a sign-in message.

The native Android screen currently provides the Hub entry and status overview. A secure Mini App-to-native session hand-off has not been implemented yet, so the web Hub is the first connected client once deployment and bot configuration are complete.

## 8. Release blockers

Before calling a build production-ready:
1. Configure the project's own Telegram API ID and API hash as build secrets.
2. Configure and deploy the NEXGRAM backend.
3. Configure the trusted identity bridge and admin allowlist.
4. Run sign-in, wallet concurrency, authorization, and environment-isolation tests.
5. Sign release APKs with a private release keystore that is not committed to Git.

The current repository is an Android fork; adding this document does not mean the backend or wallet is already deployed.
