# NEXGRAM Admin API (Cloudflare Workers + D1)

This is the first deployable backend slice for NEXGRAM's admin and collectible features.

## Included
- Public active NFT collection listing.
- Cloudflare Access JWT signature, issuer, audience, expiry and admin-email verification for every admin route.
- Admin overview counts.
- Create NFT collections and items.
- Grant internal NEX points to an existing NEXGRAM user.
- Grant a centrally managed collectible to an existing user.
- Append-only admin audit events.
- D1 schema is applied separately to test and production databases.

## Important boundaries
- NEX are internal, non-cash points. No deposits, withdrawals, crypto conversion or trading.
- Collectibles are database records, not blockchain tokens.
- This API does not authenticate Telegram users. A trusted NEXGRAM identity bridge must populate `users`; never trust a Telegram user ID supplied by an unauthenticated Android client.
- Protect the Worker with Cloudflare Access. Configure `ACCESS_TEAM_DOMAIN`, `ACCESS_AUD`, and `ADMIN_EMAILS`; restrict the Access application to the intended administrator email(s).
- Do not put Cloudflare API tokens, Telegram API credentials, or Access secrets in the Android app or repository.
- Do not deploy production until the identity bridge and environment isolation are implemented and tested.

## Routes
- `GET /api/health`
- `GET /api/nft/collections`
- `GET /api/admin/overview`
- `GET /api/admin/wallet?telegramUserId=<numeric-id>`
- `POST /api/admin/collections`
- `POST /api/admin/items`
- `POST /api/admin/wallet/grant`
- `POST /api/admin/nft/grant`

## Deploy
1. Create a separate Cloudflare D1 database for each environment.
2. Apply `schema.sql` to the chosen database.
3. Replace the D1 database ID and Access settings in `wrangler.toml`.
4. Deploy the Worker with Wrangler. The `admin/` directory is served as static assets on the same origin; `/api/*` is routed through the Worker.
5. Create a Cloudflare Access self-hosted application for the Worker admin routes and allow only the administrator.
6. Configure a separate Worker and D1 binding for test. Never point test and production at the same database.

The API returns 403 until Cloudflare Access is correctly configured. This is intentional fail-closed behavior.
