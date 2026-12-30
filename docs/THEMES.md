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

## Background effects

Format v2 packs can also ask for up to **3** background effect layers with an `effects` array:

```json
"effects": [
  { "type": "gradient", "color": "#64E6C8", "speed": 0.4, "density": 0.6, "opacity": 0.22 },
  { "type": "aurora", "color": "#7C9CFF", "speed": 0.5, "density": 0.8, "opacity": 0.35 }
]
```

| Field | Notes |
| --- | --- |
| `type` | One of `gradient`, `aurora`, `particles`, `snow`, `rain`, `stars`, `bubbles`, `waves`, `matrix`, `grid`. Unknown names are ignored so newer packs still load. |
| `color` | `#RRGGBB`, or leave it empty to use the pack's `accent` color. |
| `speed` | 0–3. Multiplies the effect's own pace; 0 freezes the motion. Clamped. |
| `density` | 0–1. Fraction of the effect's particle budget. Clamped. |
| `opacity` | 0–1. Layer opacity. Clamped. |

- Effects are **built into Hub**. A pack only picks a name and tunes the four values; there is no
  code, script, image, video or remote link in an effect.
- More than 3 layers is rejected with a plain reason. Unknown effect names are dropped. A bad
  color is rejected and names the effect type.
- A pack with effects counts as format v2.
- Particle counts are capped at **80 per layer** (smaller budgets by type), and the whole backdrop
  redraws at about 30 frames a second on one Canvas without recomposing the screen.
- Effects **pause when Hub is not in front** (screen off or another app open). **Reduced motion**
  (Android's animator scale 0 / Remove animations) and **battery saver** freeze the effect on a
  still frame and stop the drawing loop.
- **Off switch:** Settings → Appearance → Ambient background turns all effects off and shows only
  the plain background color.
- Six starter packs use effects: **Aurora Drift** (gradient + aurora), **Snowfall** (gradient +
  snow), **Rainy Night** (gradient + rain), **Starfield** (aurora + stars), **Bubble Reef** (waves
  + bubbles) and **Matrix Rain** (grid + matrix).

## Limits and rules

- The file may be at most **64 KB**.
- Links must be **HTTPS**. `http://` and local files are refused.
- Unknown fields are ignored, so a newer pack still loads in an older Hub.
- Nothing in a pack is executed. The only inputs are the numbers and colors above.
- A saved pack that later fails to validate is dropped; Hub falls back to the built-in palette
  instead of crashing.

## Building a theme in the app

**Settings → Appearance → Customize theme** is an in-app theme builder, so you do not have to write
JSON by hand. It edits:

- **Base:** dark or light.
- **Colors:** background, surface, card, text, secondary text, accent and text on accent.
- **Shape:** card corners (0–32), button corners (0–32) and card border width (0–4).
- **Font and sizes:** built-in font (`default`, `sans`, `serif`, `mono`, `cursive`), text size scale
  (0.7–1.6×) and spacing scale (0.7–1.5×).
- **Background effects:** add, remove and tune up to 3 layers (`gradient`, `aurora`, `particles`,
  `snow`, `rain`, `stars`, `bubbles`, `waves`, `matrix`, `grid`) with color, speed, density and
  opacity.

**Save and apply** runs the same validator as Store packs, saves the result as the `Custom` theme
and applies it everywhere, including the extensions that follow `HubContext.theme`. A bad hex
color, too many effect layers or a low-contrast pair is refused with a plain reason and the
current theme stays unchanged. **Reset to default** clears it.

## Installing

Open **Store**, tap **Themes**, then **Install**. The pack is downloaded, validated and applied
immediately. Installed packs also appear in **Settings → Appearance → Theme packs**, where you can
preview, apply, or remove them. Removing the applied pack (or tapping a palette) returns Hub to the
selected palette, and the choice of pack survives a restart.
