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
