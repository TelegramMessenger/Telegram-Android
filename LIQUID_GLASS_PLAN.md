# Telegram Android — Liquid Glass redesign

This branch is a visual redesign of the Telegram Android client inspired by the iOS 26 Liquid Glass visual language. It is an unofficial third-party client; Telegram functionality and protocol behavior should remain intact unless a change is explicitly documented.

## Design direction

- Adaptive light and dark appearance, following the active Android theme.
- Translucent, layered surfaces with restrained blur, subtle highlights, edge rims and realistic depth.
- Floating navigation and compact glass controls with consistent corner radii and spacing.
- **Direct draggable selection capsule:** the bottom dock itself stays fixed; only the selected glass capsule moves. A horizontal finger drag can begin across the dock (including over an icon or label), the capsule tracks the finger continuously, and release selects the tab beneath it. Clamp movement to visible tab centers and spring-settle on the selected tab. A normal tap must remain a normal tap; do not require a long press to begin dragging.
- Clear typography, readable contrast and accessible touch targets.
- Motion that is fluid but restrained; respect Android reduced-motion and performance constraints.
- Graceful fallbacks on devices where real-time blur or advanced rendering is unavailable.

## Implementation strategy

The upstream code already contains a glass rendering system. Extend it rather than introducing a parallel blur framework.

Relevant existing foundations:
- `MainTabsActivity.java` and `MainTabsLayout.java` — floating bottom navigation.
- `Components/glass/GlassTabView.java` — tab icons, labels and selection animation.
- `ActionBar.java` — glass action-bar surfaces.
- `utils/glass/GlassEngine.java`, `GlassSettings.java` and `Components/blur3/` — capture, blur and liquid-glass rendering.

## Work phases

1. **Foundation:** establish this redesign branch, document the visual system, and verify the existing glass implementation and build requirements.
2. **Navigation and top bars:** refine the bottom dock, selected-tab capsule, action bars, back/menu controls and scroll behavior. Add direct drag recognition after a small horizontal touch slop, while retaining the existing hold-and-drag path and ordinary taps.
3. **Chats and lists:** apply consistent translucent surfaces, separators, selection states, context menus and search.
4. **Conversation screen:** redesign message bubbles, composer, attachment panel, reactions and call controls without changing message behavior.
5. **Dialogs and secondary screens:** bring settings, profiles, media viewer, calls and sheets into the same visual language.
6. **Theme and accessibility:** validate light/dark palettes, contrast, dynamic text, touch targets, blur fallbacks and performance.
7. **Build and regression:** compile and test on multiple Android API levels and screen sizes; fix regressions before release.

## Non-negotiable constraints

- Preserve Telegram's networking, encryption, account, notification and message logic.
- Do not copy Apple's proprietary assets. Recreate the visual language with original Android resources.
- Keep the upstream license and notices. Publish source changes in accordance with the applicable license.
- Before publishing, configure the app's own Telegram API credentials, package identity, signing key and Firebase configuration as required by the upstream build guide.
- Never describe an unbuilt change as tested. Record build/test status explicitly.

## Current status

- Redesign branch: `liquid-glass-redesign`
- Initial source inspection: existing glass navigation, action-bar and rendering infrastructure confirmed.
- Drag interaction: implemented a direct horizontal-drag path after Android touch slop; the dock stays fixed and the selector follows the finger, then activates the tab on release. Existing long-press handling remains available.
- Selector appearance: added a translucent layered fill, a vertical highlight gradient and a fine light rim; the gradient shader is cached rather than recreated on every draw.
- Dialog list search/filter pills: slightly refined the glass capsule radius and inset spacing for a softer, more consistent shape.
- Dialog list separators: reduced divider opacity while preserving the existing inset/full-width rules and restoring the shared paint alpha after drawing; this keeps row separation subtle without changing row layout or interaction.
- Verification: source was re-fetched from the development branch and the expected gesture/selector changes were confirmed present. No GitHub Actions run was associated with the latest commit; compilation and device testing remain outstanding.
- Build status: not yet verified in this environment.
