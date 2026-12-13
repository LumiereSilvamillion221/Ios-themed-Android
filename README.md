# iOS Glass for Android

An iOS-styled launcher for Android with a custom **Liquid Glass** rendering engine.
Target: Android 10+ (API 29), tuned for the Galaxy Z Flip4 (foldable, 120 Hz).

## Status

**Milestone 1 (this build)**
- Liquid Glass material (`GlassView`): blurred, saturated backdrop aligned to the content behind it,
  refraction rim, tint, top-lit gradient, specular edge, soft shadow
- iOS continuous-corner (squircle) geometry for icons and glass panels
- Home screen launcher: icon grid, glass dock, page dots, spring press feedback, glass search pill
- App search overlay, custom wallpaper picker
- Settings screen with iOS grouped-list styling
- Inter (SIL OFL) used as the SF Pro stand-in; no Apple fonts are bundled

**Next:** Control Center and Notification Center overlays (Accessibility Service + Notification access),
status-bar overlay, lock-screen style screen, folders and widgets.

## Build

CI builds a debug APK on every push (Actions tab, artifact `IosGlass-debug-apk`).
Locally: `gradle assembleDebug` with JDK 17 and the Android SDK (API 34).

## Honest limits

No root or Shizuku is required. An ordinary app cannot replace the real notification shade,
quick settings or a secure lock screen; features beyond the launcher work by overlaying or
intercepting via Accessibility and Notification access, with each limit documented per feature.
