# Inside Out

A lean, private, open-source Android app sandbox — run isolated copies of the apps you choose, without root.

Inside Out is a fork of [Blacks-BlackBox](https://github.com/Black00Z/Blacks-BlackBox) (Apache-2.0), part of the
VirtualApp → BlackBox → NewBlackbox lineage. It uses Android app virtualization to run guest apps inside a separate
virtual user space, so each copy has its own data, its own login and its own launcher entry — no ads, no telemetry,
no account with us.

> **Status: v0.1.0 (early).** This fork starts from Blacks-BlackBox 4.9 with a new identity, palette and icon.
> Feature trimming, privacy hardening and UI work are in progress.

## What it does (inherited from upstream 4.9)

- Install and run apps inside isolated virtual users ("spaces") — multiple copies of the same app, each with its own data
- Split-APK / `.apks` support, APK import via share sheet, gallery sharing into guest apps
- Per-app device identity spoofing, GMS helper, freeze / auto-freeze of guests
- Backup / restore of guest packages (`.00z` archives)
- Work-profile / multi-user support, Android 14–16 hardening from upstream

## Direction for this fork

- **Lean** — strip non-essential modules from the host app so it stays small and predictable
- **Private** — no analytics, no ads, no network calls except what installing guest apps needs; per-app permission
  toggles and clipboard isolation on by default
- **Sleek** — a modern, quiet UI over the same virtualization engine
- **Open** — Apache-2.0, reproducible build notes, GitHub releases with signed APKs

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

Windows note: the build includes a small Gradle fix in `Bcore/build.gradle` that sanitizes paths in `aidl`-generated
Java comments (otherwise Windows paths containing `\u` fail to compile).

## Credits & license

Apache License 2.0 — see [LICENSE](LICENSE) and [NOTICE](NOTICE).

Inside Out builds on the work of:
[Black00Z/Blacks-BlackBox](https://github.com/Black00Z/Blacks-BlackBox) ·
[ALEX5402/NewBlackbox](https://github.com/ALEX5402/NewBlackbox) ·
[asLody/VirtualApp](https://github.com/asLody/VirtualApp) ·
didi/VirtualAPK · jmpews/Dobby · hexhacking/xDL · CodingGay/BlackReflection · tiann/FreeReflection.
