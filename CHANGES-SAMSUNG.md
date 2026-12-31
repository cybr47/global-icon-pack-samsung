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

## Shape only mode
Upstream does nothing without an icon pack. With "Shape only" on, every icon goes through the icon
fallback instead.
* The app ID of the module stands in for the icon pack (`SHAPE_ONLY_PACK`, `activePack()`). It has no
  icons and no resources are read from it, so everything built around an icon pack keeps working:
  the three modes, the database, the icon variant screen, import and export. Its table in the
  database holds only the icons picked for single apps. It is kept when an icon pack is used.
* `IconPackConfig.shapeOnly` turns on the fallback and the chosen shape, whatever their switches say.
  Without a chosen shape it is the superellipse.
* Picked icons go through the fallback too (`Source.shapeAllIcons`), so they get the same shape.
  Upstream only shapes icons the pack does not have.
* If the database can't be opened, the shape is applied anyway, only the picked icons are missing.
* The icon chooser asks for a pack first, as there is no current one.
* Applying an icon pack from outside, with `APPLY_ICON_PACK`, turns the mode off.

## Icon fallback and icon variants
* New switch "Apply shape to icon pack icons" (`SHAPE_PACK_ICONS`), on by default. With a chosen shape,
  adaptive icons of the pack are cut to it as well (`Source.packIconShape`, `shapePackIcon()`). Upstream
  leaves them to the system, so on One UI they kept its squircle while all other icons had the shape.
  * Only the shape, its colour and the scale are used, never `iconback`, `iconmask`, `iconupon` or
    `scale` of the pack. With a scale below 1 only the foreground gets smaller.
  * Other pack icons, such as bitmaps, stay as they are. Their artwork has its own outline.
  * It happens in `Source.getIcon()`, which every hook uses. The icon variant screen shows it too.
  * The time is set on a clock icon before it is cut, so that copies of the icon keep it.
* New shape "One UI squircle", the `config_icon_mask` of One UI 9.
* With a chosen shape and a scale of 1 or more, adaptive icons are no longer cut to the system's shape
  before they are cut to the chosen one. Their corners were missing in larger shapes.
* The shape colour is filled in before an icon is cut to the chosen shape, not after. It used to show
  as a thin light line around dark icons.
* The hands of a clock icon are found in shaped icons as well.
* Apps may see all packs that icons were picked from, not only the selected one
  (`BypassQueryPackage`). The app keeps the list, system_server only looks it up.
* When such a pack is updated, its icons are looked up again. When it is uninstalled, the apps go back
  to their normal icon. Upstream failed to update the database in that case.

### Scale, rotation, offset and images for single apps
* **Transform sheet** (`TransformSheet`): "Edit" below the name of the app in Icon variant opens it, with a
  large live preview, tabs for scale, rotation and offset, and Reset, Cancel and Save.
  * Nothing is stored before Save. Handle, back and Cancel ask first if there are changes.
  * The gestures of the Material sheet are off, only the handle can be dragged. The preview is drawn at 512
    pixels and not cached.
* **Icon scale** of one app. It is multiplied with the general scale and applies to every icon of the app: its
  own, the one of the pack or a picked one. Shortcuts keep the general scale.
  * Kept per icon pack in the preferences (`AppPref.APP_TRANSFORMS`, `IconTransform.kt`), not in the database, as an
    app without a picked icon has no entry there. Not in `Pref`: the settings screen writes that file as a
    whole and would undo it.
  * `IconEntry.transform` carries it for picked and pack icons. For an app's own icon `ReplaceIcon` finds the
    package by the icon resource. Nothing is looked up if no app was changed.
  * Below 1 with a chosen shape only the foreground gets smaller, so that no second outline shows up inside
    the shape. Above 1 without any shape or mask only the foreground grows.
  * "Restore default" resets it. Export and import include it
    (`<appTransform package="" scale="" rotation="" offsetX="" offsetY="" />`, `<appScale>` of 0.9.0 is still read).
* **Z-axis rotation** of one app, stored and applied together with the scale. Full circle in steps of 1°,
  typed values to 0.1°, and chips for every 45°.
  * Only the artwork turns, the shape or system mask stays. Both layers of an adaptive icon turn. They are
    larger than the icon, so no gap shows at any angle. An opaque own image is enlarged to fill the corners.
  * Drawn once with the icon and cached (`IconHelper.rotate()`), no work per frame.
* **X and Y offset** of one app, up to 50% of the icon size, in steps of 1% with a D-pad. Only the foreground
  of adaptive icons moves (`IconHelper.offset()`). The scale does not change the distance.
* **Own image as icon**: "Custom" in the icon chooser takes a picture from the gallery, or a file: PNG, JPG,
  WebP, SVG or the XML source of an Android vector drawable. No permission is needed.
  * Hooked apps can't read the user's files, so a copy of 320 pixels is stored in the database, a few KB per
    icon (`ImageIconEntry`, `IconImporter`). SVG and vectors become a picture too.
  * Pictures without transparency fill the shape and are cropped to a square. Others are never cropped and
    count as a pack icon that is not adaptive.
  * Exported as `<image component="" opaque="" data="" />`. Not available in the icon pack merger.
  * New library: [AndroidSVG](https://github.com/BigBadaboom/androidsvg) 1.4, Apache License 2.0. Only the app
    uses it. `VectorToSvg` translates vector drawables for it, as the system reads only compiled ones.
* **Scale sliders** move in steps of 0.01 instead of 0.1 and have − and + buttons, which repeat while held
  (`ScaleSlider`). A typed value may use a comma, and an invalid one no longer crashes the app.

## Every selected app
* **No icon tray** (`xposed/SamsungNoIconTray.kt`). Icons of the pack and stock icons that went through
  the fallback are returned straight from `ApplicationPackageManager.loadUnbadgedItemIcon()` and
  `LauncherActivityInfo.semGetBadgedIconForIconTray()`. This skips the One UI tray, emboss, Theme Park
  icons, palette colours and the night mode dimming. Drawables that are already ours also pass
  `semGetDrawableForIconTray()` and `SemAppIconSolution` unchanged. Always on in shape only mode.
  * The badges of work profile, Secure Folder and Dual Messenger stay.
  * The live stock icons of Samsung Clock, Calendar and Weather are still used if the pack has none.
  * Archived apps and icons set by Knox take One UI's own path.
  * Up to 0.6.6 apps the pack does not cover were left to One UI and Theme Park.
* If loading an icon of the pack fails, for example because the pack was uninstalled, it is logged and
  the app does not crash.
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
* **Folders** (`xposed/SamsungFolder.kt`). "Folder shape" and "Four icons in folders", both off by default.
  They hook `FolderPreviewDrawerImpl`, which One UI Home asks for the shape, grid and icon positions of
  closed folders.
  * The shape replaces the mask of One UI, with the same margin. It also cuts the blur behind the folder.
    The mask is drawn once and kept. One UI's thin shadow is left out, it has the outline of its own shape.
  * Four icons take 30% of the folder each, so that they fit into a circle. Only the default grid of
    three changes, one chosen in Home Up stays.
  * The animations for opening, closing, creating and dropping into a folder are the ones of One UI.
    They start and end at the picture and the positions from the same class, so they match without a hook.
  * The approach was learned from [Material One](https://github.com/cybr47/Material-One). No code was
    copied, as it has no license.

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
* The shape chooser is a function of its own (`ShapePicker`), icons and folders use it.
* A shortcut on the Samsung page opens the icon variant screen on "System apps".

## Removed, because they only work with Launcher3 or the Pixel Launcher
* The launcher package name setting.
* Force load clock and calendar, clock uses fallback mask, disable clock seconds
  (`CalendarAndClockHook.kt`). Replaced by the switch "Live clock and calendar".
* Reload icon on theme change (`ReloadIconOnThemeChange.kt`). One UI Home already reloads its icons
  when the theme, the palette or the night mode changes.
* Force activity icon for task. One UI Recents does not use the icon an app sets for its task.

## Project
* The release workflow no longer publishes to the original module's LSPosed repository. It is skipped
  while the repository has no signing key. The key file is in the secret `KEYSTORE_BASE64`, upstream calls
  it `KEYSTORE`.
* Debug builds don't need `keystore.properties`. They also run when the build files change.
* The Crowdin workflows only run in the original repository, the translations belong to it.
* Added `CLAUDE.md` (project overview, rules, status) and `docs/ICON-PACK-NOTES.md` (how icons are
  matched and what an icon pack needs).

## Not verified on the reference firmware
The share sheet, permission dialogs, Device care, Digital Wellbeing, Finder and Settings search use
the general framework hooks. Their APKs were not available for analysis, only One UI Home, System UI,
Settings and the framework were.
