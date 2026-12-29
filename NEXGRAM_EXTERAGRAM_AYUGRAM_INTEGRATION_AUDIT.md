# NEXGRAM × ExteraGram × AyuGram integration audit

Date: 2026-12-27  
Target branch: `nexgram-dev`

## Current NEXGRAM baseline

- Android client remains based on Telegram Android; MTProto, account authorization, chats and calls are still Telegram-core responsibilities.
- Existing NEXGRAM additions include `NexgramHubActivity`, `NexGiftStoreActivity`, local NEX wallet/collectibles, profile-preview themes, plugin-toggle UI and a Telegram Stars entry point.
- The current Hub explicitly describes wallet/collectibles and plugin toggles as local previews. The toggles do not execute third-party code.
- The current APK workflow builds the standalone ARM64 debug variant and uploads both the APK and an update ZIP.
- Gradle build cache is enabled in `gradle.properties`; `gradle/actions/setup-gradle@v4` is already used by CI. The build uses `--build-cache`.

## Upstream feature map

### ExteraGram Android

Upstream project: https://github.com/exteraSquad/exteraGram

Areas to evaluate for porting:
- Extended interface and chat customization.
- Material You themes and theme-related tooling.
- Alternative app icons / icon packs.
- Python plugin runtime and plugin SDK (the full edition; the lite edition omits that runtime).

Integration caution:
- The upstream project is GPL-3.0-or-later and has additional attribution/name/logo conditions. Keep required notices and do not present NEXGRAM as ExteraGram.
- The upstream README lists Android Gradle Plugin 9.1, SDK 36 and NDK 29.0.14206865; the full flavor additionally requires Python 3.11. NEXGRAM currently builds with AGP 9.5.2 and NDK 27.2.12479018 in CI, so the native toolchain and plugin-runtime requirements must be reconciled before importing the full flavor.\n- The full plugin runtime adds a substantial dependency and security surface. It must not be enabled as unrestricted arbitrary code with silent access to private chats, account tokens or local files. A NEXGRAM plugin needs explicit permissions, clear user consent, lifecycle isolation, signature/trust policy and failure containment.

### AyuGram Android

Upstream project: https://github.com/AyuGram/AyuGram4A

Areas to evaluate for porting:
- Message-history features and message-state markers.
- Ghost/privacy controls, with accurate limitations.
- Message filters and additional chat behavior.
- AyuSync-related synchronization, which requires its own compatible service/backend.

Integration caution:
- The inspected AyuGram license is GPL v2. Verify the exact license headers and permissions of each file before moving code. Its README explicitly says AyuGram4A does not include proprietary ExteraGram features, so the Ayu and Extera feature sets are not one combined upstream package. The README also calls out fork-specific `AyuMessageUtils` and `AyuHistoryHook` integration points; these cannot be assumed to exist in NEXGRAM.
- GPL-2-only components cannot simply be combined into one derivative work with GPL-3-only code. Where compatible licensing cannot be established, implement an independent NEXGRAM equivalent or obtain explicit permission from the relevant copyright holders.
- Ghost mode cannot guarantee invisibility to Telegram servers or other clients. Do not promise server-side secrecy.
- Message history and sync require careful storage, retention, encryption, export/deletion and account-switch handling. AyuSync cannot be treated as available until its service and protocol are reviewed and deployed.

## Compatibility approach

1. Preserve Telegram's MTProto, login, chat, media, calling and update flows.
2. Port features in small, isolated commits; do not replace the entire Telegram core with an unreviewed upstream snapshot.
3. For each candidate feature, record source file, upstream commit, license/header, dependencies, NEXGRAM target, migration needs and tests.
4. Prefer compatible, self-contained UI and behavior changes first.
5. Keep plugin execution disabled until permission boundaries and sandboxing are implemented and tested.
6. Treat backend-dependent features (AyuSync, global NEX wallet, server-side admin/moderation) as unavailable until a real backend exists.
7. Run compile/build checks after each feature group; test install, startup, account login, dialogs, chat send/receive, profile, settings, gift screens and upgrade over the previous APK.

## CI/build performance findings

Current workflow: `.github/workflows/nexgram-android.yml`

Already present:
- `gradle/actions/setup-gradle@v4` caching.
- `org.gradle.caching=true` and `--build-cache`.
- Android SDK preinstalled runner image is used.
- ARM64-only APK build to avoid unused ABIs.
- Concurrency cancels obsolete builds on the same ref.

Change applied in this audit:
- The Android SDK install step now checks installed packages first and installs only missing platform/build-tools/NDK/CMake packages. This avoids repeating downloads when the GitHub-hosted runner image already contains them.

Not enabled yet, intentionally:
- Gradle configuration cache: needs a clean compatibility run; enabling it blindly can break unsupported build logic.
- Larger worker count: should be selected from measured runner CPU/memory and build logs, not guessed.
- Native build cache: needs explicit evidence that the CMake/NDK outputs are the main bottleneck and a safe cache key.

## Acceptance criteria before calling the integration complete

- CI build succeeds on the target branch and produces a non-empty APK.
- APK installs and launches on an ARM64 Android device.
- No regression in Telegram login, chat send/receive, media, calls, notifications or account switching.
- Every imported upstream file has verified license compatibility and required notices.
- Plugin permissions are visible and enforced; no silent private-message collection.
- Backend-dependent functionality is labelled unavailable until deployed.
- A feature is marked complete only after code, build and functional verification—not merely because a menu item exists.
