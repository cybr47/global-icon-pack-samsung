# Changes from the original Global Icon Pack

Everything in this fork that differs from
[RichardLuo0/global-icon-pack-android](https://github.com/RichardLuo0/global-icon-pack-android),
based on version 0.6.5 (`d839d0c`). Reference firmware: Galaxy S25 (SM-S931B), One UI 9, Android 17.

## Identity
* Application ID `io.github.cybr47.globaliconpack.samsung`, app name "Global Icon Pack for Samsung",
  version suffix `-samsung`. The code namespace stays `com.richardluo.globalIconPack` so upstream
  changes keep merging.
* The provider authorities, launcher shortcuts and the share mode folder
  (`/data/misc/io.github.cybr47.globaliconpack.samsung`) follow the new ID.
* The original `APPLY_ICON_PACK` action is still accepted, next to the one with the new ID.
* `GIP_FIX.zip` points at the new folder. It keeps its module ID, so it replaces the original one.
* The GitHub link in the menu opens this fork. The donation link still goes to the original author.

## System UI
* **No icon tray** (`xposed/SamsungNoIconTray.kt`). Icons the pack covers are returned straight from
  `ApplicationPackageManager.loadUnbadgedItemIcon()`. This skips the One UI tray, Theme Park icons,
  live clock/calendar icons, palette colours and the night mode dimming. Apps the pack does not
  cover are untouched. An icon that is already ours also passes `semGetDrawableForIconTray()`
  unchanged.
* **System notifications** (`xposed/SamsungNotificationIcon.kt`). One UI shows the monochrome small
  icon for `android`, `com.android.systemui` and system packages without a launcher activity, even
  with "Show app icon in notifications" on. That is why USB, Shell and LSPosed notifications looked
  stock. `NotificationIconManager.updateSmallIcon()` now sets the pack icon when there is one.
  * With the One UI setting off nothing changes.
  * SystemUI notifications that ask for their small icon (the flashlight) keep it.
  * Fallback: system packages without an icon use the one chosen for `android`. Ordinary apps never
    get it.
  * Rendered icons are kept in a cache of 24 bitmaps. There is no polling and no work per frame.
* If a class, method or resource is missing, the hook logs it and One UI's own icon stays.

## App
* New "Samsung" page: a switch for each feature above and a shortcut to choose icons for system
  packages. The shortcut opens the existing icon variant screen on "System apps".
* Less space between the buttons of the bottom bar, to fit a fourth page.

## Not adapted yet
Settings, Recents and One UI Home, share sheet, permission dialogs.
