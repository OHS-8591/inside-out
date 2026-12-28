# Inside Out

A lean, private, open-source Android app sandbox — run separate copies of the apps you choose, without root.

Inside Out is a fork of [Blacks-BlackBox](https://github.com/Black00Z/Blacks-BlackBox) (Apache-2.0), part of the
VirtualApp → BlackBox → NewBlackbox → Blacks-BlackBox lineage. It uses Android app virtualization to run guest apps
in their own virtual user spaces, so each copy has separate data, a separate login and its own place in the launcher.
No ads, no telemetry, no account with us.

| Light | Dark | Empty state |
| --- | --- | --- |
| ![Light](docs/screenshots/main-light.png) | ![Dark](docs/screenshots/main-dark.png) | ![Empty](docs/screenshots/empty-state.png) |

> **Status: v0.1.0 (early).** Built on Blacks-BlackBox 4.9 with a new identity and UI, plus a lean/privacy pass.
> On-device validation on a real ARM phone is still pending.

## What it does

- **Spaces** — each space is an isolated virtual user with its own copies of apps and data. Swipe between spaces or
  tap the tabs; tap `+ New space` to add the first app to a fresh space. Long-press a space tab (or use the overflow
  menu) to rename it.
- **Add apps** — pick an app already on the phone, choose an APK / `.apks` bundle, or restore an Inside Out backup
  (`.00z`). The share sheet also imports APKs and media directly.
- **Per-space privacy controls** — device identity spoofing (manufacturer, model, Android ID) and a GMS helper.
- **Guest app tools** — freeze / auto-freeze (with an optional instant freeze button), backup & restore app + data,
  launcher shortcuts, app gallery sharing, split-APK support, work-profile / multi-user support.
- **Themes** — follow the system, light, or dark.

## What changed from upstream 4.9

**Lean**

- Removed the host ad-block DNS VPN service, fake-location / map picker and floating GPS joystick.
- Removed the legacy XP module UI and Samsung Health redirect host activity.
- Removed unused host dependencies: osmdroid, WorkManager, Material Dialogs, CatLoading, FloatingView, DotIndicator.
- Deleted dead menus, layouts, drawables and 60+ obsolete strings; host permissions no longer include the Samsung
  account permission. (Engine permissions declared by `Bcore` for guest-app compatibility are kept.)

**Private by default**

- The host app makes no analytics/telemetry calls and needs no network permission of its own beyond what the
  virtualization engine declares for guests.
- Removed the host VPN/ad-block code paths and the Samsung login fallback; theme now follows the system by default.

**Sleek**

- New indigo/violet identity, adaptive launcher icon, splash and day/night palette.
- Main screen redesigned: gradient header, space tabs, rounded app grid with tile icons and a friendly empty state.
- Settings reorganized into Appearance / Virtualization / Diagnostics / About with a Material 3 theme.
- All dialogs now use Material 3 components with a small loading card instead of the legacy loader.

## Build

Requirements:

- JDK 21
- Android SDK with platform `android-35`, build-tools `35.0.0`, NDK `28.2.13676358`
- `local.properties` pointing at your SDK (`sdk.dir=...`)

```bash
./gradlew :app:assembleDebug      # debug APK (per-ABI + universal)
./gradlew :app:assembleRelease    # release APK (needs keystore.properties, see app/build.gradle)
```

APKs are emitted to `app/build/outputs/apk/<variant>/`. Only `arm64-v8a` and `armeabi-v7a` are built — the engine
ships prebuilt ARM natives and will not run on x86 emulators.

Windows note: the workspace path must not contain spaces (AIDL breaks on them); `Bcore/build.gradle` also includes a
small sanitizer for Windows paths in `aidl`-generated Java comments.

### UI previews without a device

Host UI screens can be rendered on the JVM with Robolectric:

```bash
./gradlew :app:testDebugUnitTest --tests "com.onebitmonochrome.blacksbbox.preview.UiPreviewTest"
```

PNGs land in `app/build/previews/` (the README screenshots are generated this way). The previews never touch the
native virtualization engine, so they also work on x86 machines.

## Credits & license

Apache License 2.0 — see [LICENSE](LICENSE) and [NOTICE](NOTICE).

Inside Out builds on the work of:
[Black00Z/Blacks-BlackBox](https://github.com/Black00Z/Blacks-BlackBox) ·
[ALEX5402/NewBlackbox](https://github.com/ALEX5402/NewBlackbox) ·
[asLody/VirtualApp](https://github.com/asLody/VirtualApp) ·
didi/VirtualAPK · jmpews/Dobby · hexhacking/xDL · CodingGay/BlackReflection · tiann/FreeReflection.
