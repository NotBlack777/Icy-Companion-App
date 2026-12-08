# Store

`store.json` is the curated list the **Store** tab shows. Edit it on github.com, commit to `main`,
and tap refresh in the app — no rebuild needed.

```json
{
  "title": "Hub Store",
  "extensions": [
    {
      "name": "Compass",
      "repo": "NotBlack777/hub-compass",
      "id": "compass",
      "icon": "🧭",
      "author": "NotBlack777",
      "description": "A live compass driven by the rotation vector sensor."
    }
  ]
}
```

| Field | Required | Notes |
| --- | --- | --- |
| `name` | yes | Shown in the store card. |
| `repo` | yes | `owner/repo`. Hub installs from that repository's latest GitHub release. |
| `id` | no | The extension id, used to show "Installed". Hub resolves the real id from the release manifest. |
| `icon` | no | Emoji shown on the card. |
| `author` | no | Displayed under the name. |
| `description` | no | One or two sentences. |
| `type` | no | `"extension"` (the default) or `"theme"`. |
| `url` | themes | HTTPS link to the theme JSON. See [docs/THEMES.md](../docs/THEMES.md). |

The file is read from the URL in **Settings → Store URL**, which defaults to
`https://raw.githubusercontent.com/NotBlack777/Icy-Companion-App/main/store/store.json`.
If you rename the repository or use a different branch, update that URL in Settings.

An entry here only points at a repository. Hub still downloads the release, validates the
manifest and shows permissions before installing, exactly like a pasted URL.

## Themes

A theme entry uses `"type": "theme"` and a `url` instead of `repo`:

```json
{
  "name": "Midnight",
  "author": "NotBlack777",
  "type": "theme",
  "url": "https://raw.githubusercontent.com/NotBlack777/Icy-Companion-App/main/store/themes/midnight.json"
}
```

The packs in `store/themes/` are data-only (colors and corner radii). The format, limits and
contrast rule are in [docs/THEMES.md](../docs/THEMES.md).
