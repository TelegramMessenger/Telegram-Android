# NEXGRAM Plugin API (preview)

This is the first plugin contract for NEXGRAM. It is intentionally a manifest and capability format, not an arbitrary-code loader.

## Current support

- NEXGRAM built-in modules can be enabled/disabled in NEXGRAM Hub.
- A plugin package can declare its id, version, minimum NEXGRAM version, permissions, and optional ExteraGram compatibility metadata.
- Unknown permissions and incompatible API versions must be rejected.
- The current Android app does not load external DEX/JAR/APK code. A manifest is not executable code.

## Manifest format

Create a UTF-8 file named `nexgram-plugin.json`:

```json
{
  "schemaVersion": 1,
  "id": "dev.example.profilebadge",
  "name": "Profile Badge",
  "version": "1.0.0",
  "author": "Example Developer",
  "minNexgramVersion": "2.0.0",
  "entrypoint": "manifest-only",
  "permissions": ["profile.read", "profile.cosmetics"],
  "compatibility": {
    "nexgram": ["2.x"],
    "exteragram": {
      "supported": false,
      "adapter": null
    }
  }
}
```

## Planned capabilities

- `profile.read`: read public profile presentation data.
- `profile.cosmetics`: request a profile decoration through a validated NEXGRAM UI surface.
- `chat.actions`: add an explicitly user-invoked chat action.
- `media.filters`: offer a media presentation/filter action.

Capabilities are opt-in and must be granted by the user. No plugin may read login codes, 2FA passwords, auth keys, private app storage, or silently send messages.

## ExteraGram compatibility

ExteraGram plugins are not automatically compatible with NEXGRAM. Binary/API compatibility requires implementing and testing the exact ExteraGram extension interfaces and lifecycle. The Hub currently exposes a compatibility status only; it does not claim that existing ExteraGram plugins run.

A future adapter must be isolated, versioned, permission-gated, and tested against specific ExteraGram API versions. Do not install random plugin APKs or load untrusted code.

## Package layout

```
my-plugin/
  nexgram-plugin.json
  README.md
  assets/
```

The preview SDK accepts metadata and assets only. Runtime hooks are not yet available.
