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
> Validated on a Samsung Galaxy S26 FE (Android 17, arm64): cloning and launching Discord and Faden inside a
> space works, and signing in to a second Discord account inside a space succeeds. Push notifications are not
> working yet — see [On-device notes](#on-device-notes).

| Discord running inside a space | Faden running inside a space |
| --- | --- |
| ![Discord](docs/screenshots/inside-discord.png) | ![Faden](docs/screenshots/inside-faden.png) |

## What it does

- **Spaces** — each space is an isolated virtual user with its own copies of apps and data. Swipe between spaces or
  tap the tabs; tap `+ New space` to add the first app to a fresh space. Long-press a space tab (or use the overflow
  menu) to rename it.
- **Add apps** — pick an app already on the phone, choose an APK / `.apks` bundle, or restore an Inside Out backup
  (`.00z`). The share sheet also imports APKs and media directly.
- **Per-space privacy controls** — device identity spoofing (manufacturer, model, Android ID) and a GMS helper
  (Settings → GMS Manager) that installs Google Play services into a space for sign-in and push support. GMS helper
  packages are hidden from the space's app grid.
- **Guest app tools** — freeze / auto-freeze (with an optional instant freeze button), backup & restore app + data,
  launcher shortcuts, app gallery sharing, split-APK support, work-profile / multi-user support.
- **Background service** — on by default. On Android 14+ the system freezes cached processes, which kills the
  sandbox daemon on the next binder call, so Inside Out keeps a quiet foreground service ("Keeping your spaces
  ready") alive. Turn it off in Settings if you do not mind the risk.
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
- Main screen redesigned: gradient header, space tabs, rounded app grid with tile icons and a friendly empty-space
  illustration + guidance when a space has no apps yet.
- Settings reorganized into Appearance / Virtualization / Diagnostics / About with a Material 3 theme.
- All dialogs now use Material 3 components with a small loading card instead of the legacy loader.

## On-device notes

Tested on a non-rooted Samsung Galaxy S26 FE (`SM-S741U`, Android 17 / SDK 37, arm64-v8a):

- **Cloning** — installing apps already on the phone (Discord, Faden) into a space works; multiple spaces and a second
  Discord clone work. A new space keeps focus after its first install.
- **Launching guests** — both Discord (Welcome / Log In) and Faden run inside their spaces. Discord needs the
  `getNetworkInfoForUid` hook fix in `IConnectivityManagerProxy` (Cronet calls it with the guest uid and would
  otherwise crash with `SecurityException`).
- **Background service** — must stay enabled on Android 14+; without it the daemon process is frozen by the system
  and the next install fails. It is on by default and uses a minimized notification channel.
- **GMS Manager** — host Play services is a split bundle whose base APK embeds `*.apk` Dynamite modules. The bundle
  detector in `ApksBundleExtractor` no longer mistakes that for an `.apks` archive, so enabling GMS for a space now
  succeeds; the helper packages are filtered out of the space grid. A `listenForNetwork` hook in
  `IConnectivityManagerProxy` replaces the guest package name ("com.google.android.gms") with the host package so
  Android 17 accepts network callbacks from sandboxed GMS.
- **Sign-in** — logging in to a second Discord account inside a space works.
- **Push notifications are not working yet.** With GMS enabled in the space, Discord's `FirebaseMessaging` fails to
  fetch an FCM token (`AUTHENTICATION_FAILED`), and the sandboxed Play Store helper crashes on a content-provider
  query (`SecurityException: Package com.android.vending does not belong to <host uid>`). Notifications may still
  arrive while the clone process is alive, but there is no reliable background push yet.
- **Not yet validated on device**: Play Integrity/attestation behavior, backup & restore, payment apps.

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

### Continuous integration & releases

`.github/workflows/android.yml` runs on every push / pull request:

- engine unit tests (`:Bcore:testDebugUnitTest`)
- app unit tests, including the Robolectric UI previews (`:app:testDebugUnitTest`)
- debug APK build + upload (plus UI preview PNGs as an artifact)

If the repository has these secrets, CI also builds the signed release APKs on branches:

| Secret | Value |
| --- | --- |
| `INSIDEOUT_KEYSTORE_BASE64` | base64 of `inside-out-release.keystore` |
| `INSIDEOUT_KEYSTORE_PASSWORD` | keystore / key password |
| `INSIDEOUT_KEY_ALIAS` | key alias (e.g. `insideout`) |
| `INSIDEOUT_KEY_PASSWORD` | key password |

Pushing a tag like `v0.1.0` then publishes a GitHub Release with the arm64-v8a, armeabi-v7a and universal APKs
attached. See [CHANGELOG.md](CHANGELOG.md) for the feature/fix history.

### UI previews without a device

Host UI screens can be rendered on the JVM with Robolectric:

```bash
./gradlew :app:testDebugUnitTest --tests "com.onebitmonochrome.blacksbbox.preview.UiPreviewTest"
```

PNGs land in `app/build/previews/` (the empty-state screenshot is generated this way; the main-screen screenshots
are from the real device). The previews never touch the native virtualization engine, so they also work on x86
machines. The same test also checks that the text-input dialog in `Dialogs.kt` inflates and shows.

## Credits & license

Apache License 2.0 — see [LICENSE](LICENSE) and [NOTICE](NOTICE).

Inside Out builds on the work of:
[Black00Z/Blacks-BlackBox](https://github.com/Black00Z/Blacks-BlackBox) ·
[ALEX5402/NewBlackbox](https://github.com/ALEX5402/NewBlackbox) ·
[asLody/VirtualApp](https://github.com/asLody/VirtualApp) ·
didi/VirtualAPK · jmpews/Dobby · hexhacking/xDL · CodingGay/BlackReflection · tiann/FreeReflection.
