# Release checklist (phone only)

Run this on the phone after installing a new Hub release. It needs no PC, no adb and no cable.
The in-app **Settings → About → Check UI** screen does most of the checks automatically and can
share a report.

## 1. Install and start

- [ ] Install `app-release.apk` from the GitHub release. Check the size and SHA-256 shown in the
      release notes if Android says the package looks invalid.
- [ ] Open Hub. The loading screen says "Setting up extensions…" and then Home shows ten
      extensions: Compass, 2048, Calculator, Unit Converter, Notes, Stopwatch & Timer,
      QR Scanner & Generator, Flashlight, Sound Meter and Level.
- [ ] If a previous Hub was installed, the extensions update in place. A removed built-in
      extension stays removed.

## 2. UI check (automatic report)

- [ ] Open **Settings → About → Check UI**.
- [ ] Read the result line at the top. `WARN` on Screen width or Font size is expected on a small
      screen or with a large system font; check those screens by eye.
- [ ] No check should say `FAIL` for readability. If one does, note the theme name and the pair.
- [ ] Tap **Share report** and keep the file or send it to yourself.
- [ ] Tap **Run benchmarks** and run Frame time. Look for janky frames.

## 3. Look at every screen (portrait, then landscape)

For each screen look for cut text, boxes on top of each other, buttons off screen, and controls
that are hard to tap. Repeat with a large system font (Android Settings → Display → Font size).

- [ ] **Home**: header, search box, filter chips (All, Cached, Updates, Disabled, Root), pinned
      tiles, the update button when one is waiting.
- [ ] **Home tile sheet**: tap the three-dot menu on a tile for Pin, Refresh rate, Enable and
      Uninstall.
- [ ] **Store**: search box, filter chips (All, Extensions, Themes), sort chips, 8 extension cards
      and 29 theme cards. With no network the "last saved store list" note should appear.
- [ ] **Store → extension card**: button says **Get from Store** for a built-in copy,
      **Reinstall** for a repo copy, **Install** when not installed.
- [ ] **Add extension**: type or paste a repo. The label sits above the field and the Paste button
      does not overlap it. Check a preview card and the warning text.
- [ ] **Settings** category list and every page inside it:
      - Appearance: theme, palette, theme packs, Customize theme, ambient background.
      - Display: refresh rate, FPS switch (Advanced mode on).
      - Cache: automatic limit, cached extensions, memory allocation (Advanced mode on).
      - Network and storage: storage list with Clear data / Clear cache.
      - Extensions: Auto-update, installed list, Restore bundled samples, Extension permissions,
        Safe mode, Developer mode (Advanced mode on).
      - Security: Lock Hub, Lock again after leaving, Backup and restore, Panic switch,
        Allow root, Root status, Root audit log (Advanced mode on).
      - Updater: current version, automatic checks, beta builds, Check for updates.
      - About: Hub version, How plugins run, Advanced mode, Check UI, and in Advanced mode
        Share diagnostics and Run benchmarks.
- [ ] **Advanced page** (turn Advanced mode on): every advanced switch is here, each under its
      own category heading, and none of them is repeated on its normal page.
- [ ] **Settings search**: search for "lock", "token", "backup", "benchmark", "contrast". Each hit
      opens the page and scrolls to the setting.
- [ ] **Permissions page**: toggle a permission, grant, revoke, "Allow all", "Deny all", and read
      the activity list (it now shows allowed, turned off, root allowed and root denied entries).

## 4. Security paths

- [ ] **App lock**: set Lock Hub to "Whole app". Leave Hub for more than the chosen time and
      come back; Hub must ask for the phone lock again. Set "Only when Hub restarts" and check it
      does not ask after a short switch away.
- [ ] **First-use root consent**: with root installed and "Allow root" on, approve root for an
      extension that asks for it, open it, and confirm Hub asks "Allow root for …?" the first
      time. Answer Don't allow; Hub must not open the extension. Allow; it opens and does not ask
      again. Turning off "Allow root" or using the panic switch clears this.
- [ ] **Panic switch**: closes cached extensions, turns off Allow root and revokes all extension
      permissions. Nothing is uninstalled.
- [ ] **Backup and restore**: Settings → Security → Backup and restore → Back up settings,
      choose a passphrase, save the file. Change a setting, then Restore settings with the same
      file and passphrase; the setting comes back. A wrong passphrase shows a clear error.
      The GitHub token and installed extensions must not change.

## 5. Store installs from the signed releases

- [ ] For one extension (for example Notes): open Store, tap **Get from Store**, review the
      preview, install. It replaces the built-in copy and shows "Installed from this repository"
      on Home's info sheet.
- [ ] Open the extension and use it. Check that its data from the built-in copy still exists
      where the extension uses Hub's data folder.
- [ ] Tap **Reinstall** on the Store card; the signed release installs again without error.
- [ ] Open every other extension at least once: Calculator, Unit Converter, Notes, Stopwatch
      and Timer, QR Scanner & Generator, Flashlight, Sound Meter, Level, Compass, 2048.
- [ ] Check the plugin permission prompts: QR and Flashlight ask for camera; Sound Meter asks for
      microphone; Level asks for sensors; Notes, Calculator, Unit Converter, Stopwatch ask for
      nothing.

## 7. Accessibility (TalkBack)

Run on a phone with TalkBack turned on (Settings → Accessibility → TalkBack). Walk every screen
and confirm each control speaks its name, role and state. Turn TalkBack off when done.

- [ ] **Home**: header is a heading; search field speaks "Search extensions"; filter chips
      (All, Cached, Updates, Disabled, Root) speak their label and selected state; tile cards
      speak "Open <name>" and the long-press sheet speaks "Show options"; the three-dot menu
      speaks "Show options for <name>"; the update button speaks "Update all".
- [ ] **Store**: refresh button speaks "Refresh store"; search field speaks "Search store";
      filter and sort chips speak their label and selected state; extension cards speak the
      install action (Get from Store / Reinstall / Install); theme cards speak "Apply" or
      "Applied".
- [ ] **Add extension**: back button speaks "Back"; the remember-choice checkbox speaks its
      label and checked state; install/uninstall buttons speak their action.
- [ ] **Settings**: category rows speak their name and "Manage permissions" where applicable;
      switches speak their title and checked state; theme pack rows speak their name;
      HubIconButtons speak their action (open, remove, close).
- [ ] **Extension host**: close button speaks "Close <name>"; crash screen uninstall text
      speaks "Uninstall <name>"; loading screen is announced.
- [ ] **Permissions page**: each permission row is toggleable and speaks its name and granted
      state; grant/revoke buttons speak their action.
- [ ] **Dialogs**: every button (OK, Cancel, Apply, Back, Uninstall) speaks its label.
- [ ] **Decorative icons** (warning, search, refresh, palette) are skipped by TalkBack.
- [ ] **Touch targets**: every tappable control is at least 48 dp. Run Check UI and confirm
      "Touch targets" says PASS.
- [ ] **Large font**: set Android font size to largest and re-check every screen for clipped
      text or overlapping controls. Run Check UI and confirm "Text size" says PASS.
- [ ] **All 29 themes**: open Check UI for each theme and confirm "Contrast" says PASS (no FAIL).
- [ ] **Reduced motion**: enable "Remove animations" in Android Settings → Accessibility and
      confirm Hub disables heavy effects.

## 8. Extension template

- [ ] Open https://github.com/NotBlack777/hub-extension-template in a browser and confirm the
      **Use this template** button is visible (repo is public and marked as a template).
- [ ] Click **Use this template** to create a test repo, clone it, and run
      `python3 scripts/check-extension.py . --tag v1.0.0`; it must pass.
- [ ] Run `python3 scripts/sync-sdk.py /path/to/Icy-Companion-App` and confirm hub-sdk updates.
- [ ] Push a tag and confirm the release workflow builds, signs and attaches plugin.apk,
      manifest.json and extension.sig.

## 6. After the checks

- [ ] If something is wrong, run **Check UI → Share report** and **Settings → Advanced → Share
      diagnostics**, and add a short note about the screen and what you saw.
- [ ] Write the result in `TASK.md` (tick the release task) and `AGENTS.md` LOG.
