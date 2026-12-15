# Match Master

A native Kotlin Android matchstick puzzle game.

## Gameplay
- 10 progressive levels, each with a different matchstick challenge.
- Move exactly one match to transform the shown digit into the target digit.
- Tap an occupied match, then tap an empty segment.
- Level progress is saved locally on the device.
- Hint and reset controls.
- Works offline; no network permission or account required.
- Custom launcher icon.

## Build
```bash
gradle --no-daemon assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Package
`com.sahilpreet.matchmaster`
