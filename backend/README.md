# DeGram backend

Source of the DeGram backend (Convex functions) and the admin panel. Mirrors the Macaly Cloud project "DeGram Backend".

- `convex/` - schema, HTTP API for the app, admin API, payments (Telegram Stars + TON), crons
- `admin/admin.tsx` - admin panel route (`/admin`)

## HTTP API used by the app

Base URL: `https://helpful-barracuda-25.eu-west-1.convex.site`

| Route | Body | Purpose |
|---|---|---|
| `POST /api/register` | `tgUserId, username, firstName, appVersion, device, accountIds[]` | register install, returns `premium`, `freeLimit` (30), `premiumLimit` (50), plans, announcement, maintenance |
| `POST /api/pay/create` | `tgUserId, method (stars/gram), planId` | stars: returns invoice `url`; gram: returns `wallet`, `amount`, `comment`, `ton://` url |
| `POST /api/pay/status` | `code` | `pending / paid / rejected / expired` |
| `POST /telegram/webhook` | Telegram update | confirms Stars payments (secret header checked) |

Only account metadata is collected (Telegram user id, username, name, app version, number of accounts). No message content. Disclose this in the app.

## Setup

1. Open `/admin`, set the admin password on first run.
2. Settings: set limits, plans, TON wallet.
3. Settings -> connect the bot (token from @BotFather, created by the account that should receive Stars).
