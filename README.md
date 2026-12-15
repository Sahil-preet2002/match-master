# Match Master

An offline matchstick number puzzle prototype made with **Rust + Macroquad**.

## Current prototype

- Android-friendly 2D game loop.
- Matchstick digits rendered from seven-segment layouts.
- Drag one stick from an occupied segment to an empty segment.
- Level 1 starts at **369**; the intended one-move solution is **965**.
- Reset button and move counter.
- No network permission or online service required.

## Run on desktop

Install Rust, then:

```bash
cargo run
```

## Build for Android

Install the Android SDK/NDK and Rust Android target for your device architecture. Install `cargo-apk`:

```bash
cargo install cargo-apk
rustup target add aarch64-linux-android
cargo apk build --release
```

Depending on your Android SDK/NDK setup, configure the NDK toolchain and SDK paths before building. The APK output is produced by cargo-apk under the Cargo target directory.

## Controls

Touch/click a matchstick, then touch/click an empty segment in any digit. Use **RESET** to restart.

## License

MIT
