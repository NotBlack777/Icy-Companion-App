# Rust benchmarks on a phone

Use these steps to collect the side-by-side numbers. Do not remove any Rust path until the numbers are recorded on a real phone.

1. Install the latest Hub release APK on the phone.
2. Open Hub and go to Settings.
3. Turn on Advanced mode.
4. Open Settings -> About -> Run benchmarks.
5. Tap "Compare Kotlin and Rust (side by side)".
6. Wait for all six result cards: file hashing, store search and effect simulation for Kotlin and Rust.
7. Write down each time in milliseconds.
8. Repeat on at least one more phone if possible.
9. If Rust is slower for a path, leave Rust mode off for that case and report the numbers. Do not delete the Rust code until the measurements are reviewed.

Rust mode reset:
- If Rust mode is on and a native crash happens, the next launch turns Rust mode off and shows a message.
- The side-by-side button still runs both engines even when Rust mode is off, so it can be used for measurement.

## Debug-only real native crash test

The release APK has no crash button. The debug APK has a button that calls a Rust function which
calls `std::process::abort()`. This makes a real native crash and leaves the crash marker behind.

1. Open the GitHub Actions run for the debug branch.
2. Download the artifact `hub-debug-apk` and unzip it. Install `app-debug.apk`.
   The debug app has package name `dev.hub.app.debug`, so it installs beside the release app.
3. Open the debug Hub app.
4. Open Settings -> About. Check that it says `debug build`.
5. Turn on Advanced mode.
6. Open Settings -> Extensions -> Rust mode. Turn Rust mode on.
   Check that the subtitle says Rust is used, not that the native library is missing.
7. Open Settings -> About -> Run benchmarks -> Open.
8. Scroll to the Debug only section. Tap `Crash Rust on purpose`.
9. Hub closes at once. Android may show `Hub keeps stopping` or `Hub has stopped`.
   This is the expected real native crash.
10. Open the debug Hub app again.
11. Expected result: Hub shows `Rust mode was turned off after a native crash.`
    and Settings -> Extensions -> Rust mode is off.
12. Optional root check with Termux: the marker file must be gone:
    `su -c 'test -e /data/user/0/dev.hub.app.debug/files/extensions/.rust-crash && echo STILL_THERE || echo CLEARED'`
    Expected output: `CLEARED`.
13. To repeat: turn Rust mode on again, open Run benchmarks, and tap `Crash Rust on purpose`.
