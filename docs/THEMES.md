# Themes

A theme pack changes Hub's background, surfaces, text and accent colors, plus card and button
corners and an optional card outline. Packs are **data only**: no code, no scripts, no images, no
fonts, no blur effects and no links or file paths inside the pack.

## Where packs live

`store/store.json` lists them. An entry with `"type": "theme"` points at the pack's JSON with
`"url"`:

```json
{
  "name": "Midnight",
  "author": "NotBlack777",
  "type": "theme",
  "icon": "🌙",
  "description": "Deep blue night colors with a soft blue accent.",
  "url": "https://raw.githubusercontent.com/NotBlack777/Icy-Companion-App/main/store/themes/midnight.json"
}
```

`type` is optional and defaults to `"extension"`, so older entries keep working. Extension entries
keep using `repo`; theme entries leave `repo` out and use `url` (HTTPS only).

## Format v1

```json
{
  "name": "Midnight",
  "author": "NotBlack777",
  "version": "1.0.0",
  "dark": true,
  "colors": {
    "background": "#0A1020",
    "surface": "#111A2E",
    "card": "#16213A",
    "text": "#E6ECF7",
    "textSecondary": "#A3B2CC",
    "accent": "#6FA8FF",
    "onAccent": "#06121F"
  },
  "shape": { "cardRadius": 18, "buttonRadius": 14 },
  "border": { "width": 1 }
}
```

| Field | Required | Notes |
| --- | --- | --- |
| `name` | yes | Up to 60 characters. No links, scripts or file paths. |
| `author` | no | Up to 60 characters. |
| `version` | yes | Up to 24 characters, shown on the Store card. |
| `dark` | no | `true` by default. Picks the light or dark Material base. |
| `colors` | yes | All seven colors are required. |
| `shape.cardRadius` | no | 0–32. Values outside are clamped. Default 16. |
| `shape.buttonRadius` | no | 0–32. Default 12. |
| `border.width` | no | 0–4. Default 0 (no outline). |

Colors must be `#RRGGBB`. `text` and `background` must reach **4.5:1** WCAG contrast, or the pack is
rejected with a plain reason such as `The text color is too hard to read on the background
(2.1:1, needs 4.5:1)`.

## Format v2

Format v2 keeps every v1 field (`name`, `author`, `version`, `dark`, `colors`, `shape`, `border`)
and adds two optional fields:

```json
{
  "format": 2,
  "tokens": {
    "topBar": { "color": "#111A2E", "content": "#E6ECF7", "height": 56, "titleSize": 20, "padding": 12 },
    "card": { "color": "#16213A", "content": "#E6ECF7", "radius": 16, "borderWidth": 1, "elevation": 0, "padding": 14, "gap": 12 },
    "button": { "color": "#6FA8FF", "content": "#06121F", "radius": 12, "height": 40, "textSize": 14 },
    "typography": { "font": "sans", "scale": 1.0, "displaySize": 30, "headlineSize": 24, "titleSize": 20, "bodySize": 14, "labelSize": 12, "captionSize": 11 },
    "spacing": { "xs": 4, "small": 8, "medium": 12, "large": 16, "xLarge": 24, "screen": 16, "scale": 1.0 },
    "motion": { "pressScale": 0.97, "pressMs": 90, "transitionMs": 190, "enabled": true }
  }
}
```

- A pack is format v2 when `format` is 2 or higher, or when any token differs from its default.
  A format v1 pack has no `tokens` field and still loads; its tokens are derived from its v1
  colors, `shape` and `border`.
- **Packs stay data only.** Tokens are hex colors (`#RRGGBB`), whole numbers (dp or sp), opacity or
  scale fractions, booleans and one of the built-in font names. No links, scripts, code, images or
downloaded fonts are possible.
- Every token section: `topBar`, `bottomBar`, `card`, `button`, `fab`, `chip`, `switch`,
  `checkbox`, `slider`, `textField`, `dialog`, `bottomSheet`, `menu`, `snackbar`, `progress`,
  `list`, `divider`, `icon`, `badge`, `error`, `typography`, `spacing`, `radius`, `border`,
  `elevation`, `opacity`, `motion`, plus `scrim`. Empty color strings mean "derive from the base
  colors".
- **Clamping.** Every number is clamped into a safe range when the pack is read:
  - radii and `borderWidth`/`focusWidth`/`dividerWidth`: 0–32 and 0–4.
  - paddings: 0–40; heights: 24–112 (buttons 24–72, chips 24–56, switch 28–72, rows 24–72).
  - font/text sizes: 8–48; font scale: 0.7–1.6; spacing scale: 0.7–1.5.
  - opacity: 0–1; press scale: 0.85–1.0; motion times: 0–1000 ms; elevation: 0–24.
- **Contrast.** The v1 rule (`text` on `background` at least 4.5:1) still applies. Every token
  color pair that the pack sets explicitly must reach 4.5:1 or the pack is rejected with a plain
  reason naming the pair (for example `The card text on its background is too hard to read`).
  Pairs Hub derives from the v1 colors only need 3:1, so all existing packs keep loading.
- **Typography.** Only the built-in font names `default`, `sans`, `serif`, `mono` and `cursive`
  are accepted; any other value falls back to `default`. Sizes are multiplied by `scale`.
- **Reset to default.** Settings → Appearance → Theme packs has **Reset to default**, which
  removes the applied pack and returns Hub to the selected palette. Palette and theme choices can
  also be reset there.
- **Extension access.** Extensions can read the active tokens as plain data through
  `HubContext.theme` (`hub-sdk`). The property has a default, so existing extensions and older
  hosts stay compatible.

## Limits and rules

- The file may be at most **64 KB**.
- Links must be **HTTPS**. `http://` and local files are refused.
- Unknown fields are ignored, so a newer pack still loads in an older Hub.
- Nothing in a pack is executed. The only inputs are the numbers and colors above.
- A saved pack that later fails to validate is dropped; Hub falls back to the built-in palette
  instead of crashing.

## Installing

Open **Store**, tap **Themes**, then **Install**. The pack is downloaded, validated and applied
immediately. Installed packs also appear in **Settings → Appearance → Theme packs**, where you can
preview, apply, or remove them. Removing the applied pack (or tapping a palette) returns Hub to the
selected palette, and the choice of pack survives a restart.
