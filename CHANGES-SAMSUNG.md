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

## Every selected app
* **No icon tray** (`xposed/SamsungNoIconTray.kt`). Icons the pack covers are returned straight from
  `ApplicationPackageManager.loadUnbadgedItemIcon()` and
  `LauncherActivityInfo.semGetBadgedIconForIconTray()`. This skips the One UI tray, Theme Park icons,
  live icons, palette colours and the night mode dimming. The badges of work profile, Secure Folder
  and Dual Messenger stay. An icon that is already ours, including one shaped by the pack's
  fallback, also passes `semGetDrawableForIconTray()` and `SemAppIconSolution` unchanged. Other apps
  are untouched.
* Calendar icons of the pack are not taken from the package manager's cache, which would keep the
  day they were first loaded on.

## One UI Home
`xposed/SamsungHome.kt`. The icons come from the hooks above, this file adds what the launcher needs
on top. The switch "Use the icon pack in One UI Home" leaves the process alone completely.
* **Clock**: One UI Home redraws the Samsung Clock icon once a minute while it is visible. The hands
  of the pack icon are set at that moment. No timer was added. The second hand is hidden.
* **Calendar**: One UI Home refreshes only Samsung Calendar. When the day changes, other calendar
  apps with a dated pack icon are reported as changed to the launcher's own package callback, so it
  reloads these icons only. The last day is kept in the shared preferences file `globalIconPack` of
  One UI Home.
* **Open and close animation**: uses the icon as it is, like One UI does for icons from the theme
  store. The stock animation clips the icon to the One UI shape and fills the window with a colour.

## System UI
* **System notifications** (`xposed/SamsungNotificationIcon.kt`). One UI shows the monochrome small
  icon for `android`, `com.android.systemui` and system packages without a launcher activity, even
  with "Show app icon in notifications" on. That is why USB, Shell and LSPosed notifications looked
  stock. `NotificationIconManager.updateSmallIcon()` now sets the pack icon when there is one.
  * With the One UI setting off nothing changes.
  * SystemUI notifications that ask for their small icon (the flashlight) keep it.
  * Fallback: system packages without an icon use the one chosen for `android`. Ordinary apps never
    get it.
  * Rendered icons are kept in a cache of 24 bitmaps. There is no polling and no work per frame.
* **Splash screen**: with an icon theme applied, One UI loads the icon another way. The upstream fix
  for clipped icons now covers that too.
* If a class, method or resource is missing, the hook logs it and One UI's own icon stays.

## App
* The "Samsung" page replaces the "Pixel" page. "Remove shadow underneath" moved there.
* The menu item for the launcher deletes the saved icons of One UI Home (`Icon.db`, `FolderIcon.db`)
  and restarts it. The home screen layout is not touched.
* "Restart Others" stops all recommended apps except System UI, One UI Home and the framework.
* The recommended apps in LSPosed are the Samsung ones.
* A shortcut on the Samsung page opens the icon variant screen on "System apps".

## Removed, because they only work with Launcher3 or the Pixel Launcher
* The launcher package name setting.
* Force load clock and calendar, clock uses fallback mask, disable clock seconds
  (`CalendarAndClockHook.kt`). Replaced by the switch "Live clock and calendar".
* Reload icon on theme change (`ReloadIconOnThemeChange.kt`). One UI Home already reloads its icons
  when the theme, the palette or the night mode changes.
* Force activity icon for task. One UI Recents does not use the icon an app sets for its task.

## Project
* The release workflow no longer publishes to the original module's LSPosed repository.

## Not verified on the reference firmware
The share sheet, permission dialogs, Device care, Digital Wellbeing, Finder and Settings search use
the general framework hooks. Their APKs were not available for analysis, only One UI Home, System UI,
Settings and the framework were.
