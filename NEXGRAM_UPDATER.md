# NEXGRAM Updater and release delivery

## Goals
- In-app update check for stable and beta channels.
- A public direct-download page for the current APK.
- Test and main environments remain isolated for NEX Wallet, NFT inventory, and admin roles. App update channels are a separate concern from Telegram's Test Backend.

## Update manifest
The client fetches a small JSON document over HTTPS. The schema is in `updates/stable.json`.
Required client checks:
1. Parse versionCode and compare it with the installed build.
2. Reject non-HTTPS URLs and unexpected hosts.
3. Download to app-scoped storage.
4. Calculate SHA-256 and compare it with the manifest.
5. Only then open Android's package installer flow; Android user confirmation remains required.
6. Never silently install, downgrade, or accept an invalid checksum.

## Release hosting
The manifest and APK must be hosted on a stable HTTPS origin controlled by the project. GitHub Actions may remain the build runner, but APK distribution should use a separate release host (for example Cloudflare Pages + R2, or another object-storage/CDN provider). No real host has been configured yet, so the manifest intentionally contains placeholders.

## Direct download
The download page should display version, file size, SHA-256, release notes, and an explicit download link. It must link to the same APK referenced by the manifest.

## Security
- SHA-256 detects corruption; it does not prove publisher identity if an attacker can replace both manifest and APK. Protect the hosting account and consider signing the manifest with an offline Ed25519 key, with the public key pinned in the app.
- Do not place API hashes, admin secrets, signing keys, or service credentials in the Android app or public repository.
- Admin privileges must be enforced by the backend, not by a hidden UI switch or Telegram username.
- Wallet balances and NFT ownership must be server-authoritative and auditable.

## Not implemented yet
This document and manifest define the release contract only. The Android download/install UI, backend, hosting, and direct-download page still need implementation and configuration.
