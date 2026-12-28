# Changelog

All notable changes to Inside Out are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions use [Semantic Versioning](https://semver.org/).

## Unreleased (0.1.2)

Device validation and release tagging pending; code, unit tests and CI are in place.

### Changed

- Uninstalling an app from a space or deleting a space now clears its permission policy entries, so a reinstall starts
  from safe defaults instead of inheriting old switches.
- The notification relay carries over guest notification actions (reply / mark read / buttons, including their
  PendingIntents and RemoteInputs) and progress bars (determinate and indeterminate).
- Relayed notifications for clones that never defined a guest channel now default to `IMPORTANCE_DEFAULT` instead of
  `IMPORTANCE_HIGH`.

### Tests

- Robolectric coverage for action-button and progress preservation in the relay builder.

## 0.1.1 - 2026-12-28

Per-clone permissions and a tagged notification relay, validated on a Samsung Galaxy S26 FE (Android 17 / SDK 37).

### Added

- **Per-clone permissions** (long-press an app → **Permissions**): one switch per permission group for every
  `(space, app)` pair — Camera, Microphone, Location, Photos & media, Contacts, Calendar, Phone & SMS, Nearby
  devices, Body sensors and Notifications. Sensitive groups start denied; Photos & media and Notifications start
  allowed. Turning a switch on first asks Android for Inside Out's own OS permission if it is still missing.
- Guest runtime permission requests are answered immediately from the policy (synthetic activity result), with a
  toast naming the group, app and space when denied. Toggling a switch takes effect without restarting the clone.
- **Notification relay**: guest notifications are mirrored as host notifications titled `App · Space`
  (for example `Discord · Alt`) with the guest app icon as the large icon, Inside Out's small icon and a per-clone
  channel (`App · Space · Guest channel`). MessagingStyle, BigText and Inbox content are preserved; tapping opens
  the clone in its space; auto-cancel / ongoing flags apply; foreground-service and group-summary notifications are
  skipped; uninstalling an app removes its relayed notifications and channels.
- Cross-process `SpaceNameStore` so space renames propagate to the sandbox daemon and guest processes (permission
  toasts, notification titles, channel labels).
- Unit tests for permission-group mapping and notification building.

### Fixed

- Android 16/17 permission caches (`PropertyInvalidatedCache` in `PermissionManager`) no longer pin stale grant
  results in guest processes; mapped permission checks now go through the policy hooks (`checkPermissionForDevice`,
  `IPermissionManager`, `IPackageManager`, `IAppOpsManager`).
- Renaming a space now updates notification titles, channel labels and permission-denial toasts in background
  processes instead of showing the previous name.
- Removed upstream's blanket grants for audio/storage/media permissions in guest checks; mapped groups now follow
  the per-clone policy (media still defaults to on, matching previous behavior).

### Known issues

- **Push notifications (FCM) still do not work.** Discord's Firebase Messaging still fails to fetch an FCM token
  (`AUTHENTICATION_FAILED`) and the sandboxed Play Store helper still crashes on a content-provider query. The relay
  only fires for notifications a clone posts itself while its process is alive; there is no clone keep-alive yet.
- Permissions are group-level (no "only this time" option). If Inside Out's own OS permission is revoked in system
  settings, clones lose effective access after host grants are refreshed.
- Group-level AppOps gating is implemented but was not exercised with a hardware-access probe on device.
- New permission and relay hooks were only validated on Android 17; Play Integrity / attestation and payment apps
  remain untested.
- The virtualization engine ships ARM-only native libraries (no x86 emulator support).
- Some upstream unit tests need symlink / `mkfifo` support and therefore fail on unprivileged Windows (CI runs on
  Linux).

## 0.1.0 - 2026-12-28

First public cut of Inside Out: a lean, private, ad-free fork of Blacks-BlackBox 4.9 (Apache-2.0) for non-rooted
Android phones.

### Added

- New identity: **Inside Out** (`app.insideout`), violet/indigo day + night palette, adaptive launcher icon, splash.
- Redesigned home screen built around **spaces**: gradient header, tap/long-press space tabs (`+ New space`,
  rename in place), rounded app grid tiles, and a friendly empty-space state with guidance.
- Material 3 theme across the host UI, with **Theme: Follow system / Light / Dark** (follows the system by default).
- New **Google services** manager wording and accessibility labels; GMS helper packages are hidden from the space grid.
- **Background service** (quiet foreground daemon, on by default) so spaces keep working on Android 14+.
- JVM UI preview test (Robolectric native graphics) that renders the home screen (light/dark) and empty state.
- GitHub Actions CI: engine + app unit tests, debug APKs, preview screenshots, and optional signed release builds /
  GitHub Releases when signing secrets are configured.

### Changed

- Settings regrouped into Appearance / Virtualization / Diagnostics / About.
- Rename-space and shortcut-name dialogs use one shared Material 3 text-input dialog with validation.
- Loading indicator replaced with a small Material 3 progress card.
- New-space page stays selected after its first app is installed; GMS/gallery pickers show space names.
- Launcher icon regenerated for pre-Android 8 devices too.

### Removed

- Host ad-block DNS VPN service, fake-location / map picker and floating GPS joystick.
- Legacy XP module UI and Samsung Health redirect host activity.
- Host dependencies: osmdroid, WorkManager, Material Dialogs, CatLoading, FloatingView, DotIndicator.
- Dead menus, layouts, drawables, 60+ strings and the Samsung account permission.

### Fixed (validated on a Samsung Galaxy S26 FE, Android 17 / SDK 37)

- **Cloning failed on Android 14+** because the cached-app freezer killed the sandbox daemon; the background service
  now prevents that and is on by default.
- **Discord crashed on launch** in Cronet via `ConnectivityManager.getNetworkInfoForUid`; the engine hook now
  normalizes the uid.
- **Sandboxed Google Play services crashed** in `IConnectivityManager.listenForNetwork` ("package does not belong to
  uid"); calling package names are now translated to the host package for connectivity methods.
- **Google services could not be installed** into a space because the split Play services base APK (with embedded
  `*.apk` modules) was mistaken for an `.apks` bundle.
- Rename / shortcut text-input dialogs silently failed due to a `LayoutParams` cast.
- Inside Out no longer offers to install itself inside itself; error copy rebranded.

### Known issues

- **Push notifications:** with Google services enabled in a space, Discord's Firebase Messaging fails to fetch an FCM
  token (`AUTHENTICATION_FAILED`) and the sandboxed Play Store helper crashes on a content-provider query
  (`Package com.android.vending does not belong to <host uid>`). Background push is not reliable yet.
- Play Integrity / attestation and payment apps are untested.
- The virtualization engine ships ARM-only native libraries (no x86 emulator support).
- Some upstream unit tests need symlink / `mkfifo` support and therefore fail on unprivileged Windows.
