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
