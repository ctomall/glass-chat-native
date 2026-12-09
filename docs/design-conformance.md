# Design conformance of the added screens

Question this answers: do the screens we added follow the app's existing visual
design? Below is what was checked, what now conforms, and what is still bespoke.

## Colour

The app exposes a semantic palette through `LocalWaColors.current` (`WaColors`
in `ui/theme/WuppTheme.kt`): `chatCanvas`, `appSurface`, `elevatedBar`,
`incomingBubble`, `outgoingBubble`, `brightGreen`, `textPrimary`,
`textSecondary`, `pillActiveBg`, `antiDeleteRed`, `warningAmber`, `divider`,
and so on. Every theme (light, amoled, synthwave, sakura, noir gold, paper ink,
glacier, ember) supplies its own values, so hardcoded colours break most themes.

Audit result for the added files:

| File | Before | Now |
| --- | --- | --- |
| `AiSettingsScreen.kt` | 3 × `Color(0xFFD96459)` | `colors.antiDeleteRed` |
| `OdooChatsScreen.kt` | 1 × `Color(0xFFD96459)` | `colors.antiDeleteRed` |
| `OdooThreadScreen.kt` | 2 × `Color(0xFFD96459)` | `colors.antiDeleteRed` |
| `OdooSettingsScreen.kt` | 2 × `Color(0xFFD96459)` | `colors.antiDeleteRed` |
| `MessageAiTranslation.kt` | 1 × `Color(0xFFD96459)` | `colors.antiDeleteRed` |
| `AiSettingsScreen`, `BridgeModesCard`, `OdooChatsScreen`, `OdooSettingsScreen` | `Color(0xFF1A1B1E)` on dark | `colors.elevatedBar` |

`#D96459` was never part of any theme, so error text rendered a muted red that
ignored the selected palette. `antiDeleteRed` is the app's error red
(`#D32F2F` light, `#FF5C72` on amoled).

`TranslateDock.kt` keeps `#0A0C0E` / `#161A1D` on dark **on purpose**: those are
the exact literals the shipped attachment tray uses in `ChatScreen.kt`, so the
translate drawer and the `+` drawer look identical. Replacing them with
`elevatedBar` would make the two drawers differ.

## Typography

Added screens use `WuppTextSize` (Caption, BodySmall, Body, BodyLarge,
TitleLarge) rather than raw sp values, so the global font scale still applies.

## Shape and spacing

Radii come from `WuppRadius` (`Medium`, `Large`) or explicit 20dp/50% pill
shapes taken from the attachment drawer. Paddings follow the dock (12dp sides,
14dp bottom) and settings cards (16dp) already in the app.

## What is still bespoke

These are new components, not reuse of existing widgets. They match the palette
and type scale but have their own structure:

- `OdooChatsScreen` list rows (avatar circle, title/subtitle stack, unread pill)
- `OdooThreadScreen` bubbles and the composer
- `AiModeButton` / `AiResultCard` in `GlassxAi.kt`
- `ComposerAiChips` and `TranslateDock`

Known gap: the app's own chat rows and pills live inside `ChatScreen.kt`, which
is a 9k-line file with private composables, so they could not be imported
without extracting them first. Extraction plan is in
`docs/chat-composer-split.md`; rows and pills should move there and then be
reused by the Odoo screens.

## Checklist for future screens

1. Colour: only `colors.*` tokens, except when copying a literal from the
   surface you are matching (document it in a comment).
2. Text: `WuppTextSize` only.
3. Shape: `WuppRadius` or the pill shape.
4. Spacing: reuse the paddings of the nearest existing surface.
5. Check light theme and one non-default theme before shipping.
