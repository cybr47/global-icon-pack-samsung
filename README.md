 <img width="200" height="200" style="display: block; border-radius: 9999px;" src="metadata/en-US/images/icon.png">

# Global Icon Pack for Samsung
> [!IMPORTANT]
> This is an unofficial fork of [Global Icon Pack](https://github.com/RichardLuo0/global-icon-pack-android) by [RichardLuo0](https://github.com/RichardLuo0), made for **Samsung One UI**. It targets One UI 9 (Android 17) and is not meant for other ROMs, use the original there. All credit for the module goes to its author and contributors. Please report problems with this fork here, not to the original project.
>
> * What differs from the original: [CHANGES-SAMSUNG.md](CHANGES-SAMSUNG.md)
> * The application ID is `io.github.cybr47.globaliconpack.samsung`. Uninstall or disable the original module first, the two must not be active together.
> * Share mode needs the [GIP_FIX.zip](GIP_FIX.zip) of this fork. It replaces the original one.
> * License: GPL-3.0, same as the original.

## Setup on One UI
Made for One UI 9 (Android 17), using the firmware of the Galaxy S25. You need KernelSU, Magisk or APatch with Zygisk and LSPosed.

1. Uninstall or disable the original Global Icon Pack.
2. Flash [GIP_FIX.zip](GIP_FIX.zip) in your root manager and install the APK.
3. Enable the module in LSPosed and select the recommended apps below.
4. Reboot once.
5. Open the app, grant root, keep **share mode** and choose an icon pack, or turn on [**Shape only**](#shape-only-no-icon-pack).
6. Open the three dot menu and tap **Restart SystemUI**, **Clear Icon Cache & Restart One UI Home** and **Restart Others**.

### Which apps to select in LSPosed, and why
| App | Package | What it changes |
| --- | --- | --- |
| One UI Home | `com.sec.android.app.launcher` | Home screen, apps screen, folders, Recents, taskbar, edge panels |
| System UI | `com.android.systemui` | Notifications, splash screens |
| Settings | `com.android.settings` | App list, app info, app notifications |
| Settings suggestions | `com.android.settings.intelligence` | Search in Settings |
| Share sheet | `com.android.intentresolver` | Share menu |
| Permission controller | `com.google.android.permissioncontroller` or `com.android.permissioncontroller` | Permission dialogs and permission manager |
| Device care | `com.samsung.android.lool` | Battery and storage lists |
| Digital Wellbeing | `com.samsung.android.forest` | Screen time lists |
| Finder | `com.samsung.android.app.galaxyfinder` | Search results |
| System framework | `android` / `system` | "Open with" menu, access to the icon pack from every app |

One UI Home, System UI and Settings were adapted using their actual code. The rest relies on the general hooks and may need reports from users. LSPosed only lists what is installed. Any other app that shows icons, such as My Files, can be selected as well.

### Shape only, no icon pack
Every app keeps its own icon, cut to one shape. No icon pack is needed.

1. Turn on **Shape only** on the first page. A selected icon pack is ignored while it is on, and comes back when you turn it off.
2. On the second page choose the **shape**: circle, superellipse, any other or your own path. Scale, colour, **Convert to adaptive icons** and **Scale non-adaptive icons** apply too. If you never chose a shape, it is a superellipse.
3. To use another icon for a single app, open **Icon variant**, tap the app, tap its icon at the top and pick one from any installed icon pack. It gets the same shape. **Original icon** goes back to the stock one. This needs share or provider mode.
4. Restart the apps as in step 6 above.

To scale, rotate or move the icon of one app or use your own picture, see [below](#one-app-scale-rotation-offset-or-own-picture).

There is no One UI tray, emboss, shadow, palette colour or night dimming on any of these icons.

### One shape for all icons, with an icon pack
1. On the second page turn on **Generate fallback icons** and **Override fallback configs**, then choose the **shape**. **One UI squircle** is the shape One UI itself uses.
2. Keep **Apply shape to icon pack icons** on. The adaptive icons of the pack get the same shape and scale as the apps it does not cover. Pack icons that are plain images keep their own shape. Turn it off to leave all pack icons as they are.
3. Restart the apps as in step 6 above.

### One app: scale, rotation, offset or own picture
Open **Icon variant** and tap the app. This works with an icon pack and with shape only, in share and provider mode.
* **Edit**, below the name of the app, opens **Transform** with a large preview. Nothing changes before you tap **Save**. Tap a number to type it, hold a button to repeat it.
  * **Scale** comes on top of the general **Scale**: 1.00 changes nothing.
  * **Rotation** turns the icon by any angle, the shape stays as it is.
  * **Offset** moves the icon in steps of 1% of its size. Of adaptive icons only the foreground moves. The button in the middle centers it.
  * **Reset** sets all three back. Swipe the handle down, or tap **Cancel**, to close.
* **Custom**: tap the icon at the top, then **Custom**. **Gallery** is for pictures, **Files** also takes SVG files and Android vector drawables (XML). A picture without transparency fills the shape and is cropped to a square. A transparent one gets the shape colour behind it in shape only mode.
* **Restore default** in the menu of the app resets the transform and the icon.

Restart the apps as in step 6 above.

### The Samsung page
* **Remove icon tray**: shows icons as they are, without the One UI tray, Theme Park icons, palette colours or night dimming. It works in every selected app. This includes the apps the pack does not cover: they show their stock icon, shaped by the fallback settings on the second page. Without a shape there, the stock icon has the outline of One UI.
* **Remove shadow underneath**: from the original, for bubbles and some lists in Settings.
* **Use the icon pack in One UI Home**: turn it off to leave the home screen to Theme Park.
* **Live clock and calendar**: shows the time on the Samsung Clock icon and the day on calendar icons. The pack has to support it.
* **Folder shape**: the shape of closed folders on the home screen and apps screen: circle, superellipse, any other, or your own path with **Customize**. **Original** is the one of One UI.
* **Four icons in folders**: closed folders show four big icons instead of nine small ones. A grid chosen in Good Lock's Home Up is kept.
* **Pack icons for system notifications**, **Use the "android" icon as fallback**, **Choose icons for system packages**: for notifications from USB, Shell, LSPosed and similar.

### Good to know
* One UI Home saves every icon it draws. After changing the icon pack or an icon variant, always use **Clear Icon Cache & Restart One UI Home**. It deletes `Icon.db` and `FolderIcon.db` only, never the home screen layout.
* A chosen folder shape also replaces the folder picture of a theme or Theme Park. The folder keeps its colour, and folders with a see-through background stay as they are. Large folders and the window of an open folder keep their shape.
* When you stop using the module, clear the icon cache too. Otherwise the pack icons stay until the apps are updated.
* The clock icon moves once a minute, like the stock one, and has no second hand. Other clock apps show a fixed time.
* With **Remove icon tray** on, Theme Park icons and palette colours are not used, not even for apps the pack does not cover. Turn it off if you want Theme Park to keep those.
* Clock, Calendar and Weather from Samsung keep their live stock icons when the pack does not cover them. They get the shape as well.
* System notifications, such as USB, show a small symbol instead of an app icon. It is only replaced if the pack or an icon variant has an icon for that package.
* Good Lock modules and widgets draw their own icons. Select the module in LSPosed if you want to try it, but nothing was adapted for them.
* If something goes wrong, disable the module in LSPosed and reboot. Then clear the icon cache of One UI Home with `su -c 'rm -f /data/data/com.sec.android.app.launcher/databases/Icon.db* /data/data/com.sec.android.app.launcher/databases/FolderIcon.db*; am force-stop com.sec.android.app.launcher'`.

---

The rest of this page is the original README. Its download links are for the original app.

An Xposed module for applying icon packs globally

![GitHub Repo stars](https://img.shields.io/github/stars/RichardLuo0/global-icon-pack-android?style=for-the-badge&color=%23FF9800)
![IzzyOnDroid](https://img.shields.io/endpoint?url=https://apt.izzysoft.de/fdroid/api/v1/shield/com.richardluo.globalIconPack&style=for-the-badge&color=%234CAF50)

Some launchers support icon packs, however the icons are usually inconsistent across the whole system. For example, the Settings page and the Recent Apps screen may retain the default icons.
This module is designed to extend the icon packs throughout the entire system.

[<img src="https://gitlab.com/IzzyOnDroid/repo/-/raw/master/assets/IzzyOnDroid.png" alt="Get it on IzzyOnDroid" height="80">](https://apt.izzysoft.de/fdroid/index/apk/com.richardluo.globalIconPack)

## Preview
<div>
    <img src="metadata/en-US/images/phoneScreenshots/1.png" width="200" />
    <img src="metadata/en-US/images/phoneScreenshots/2.png" width="200" />
    <img src="metadata/en-US/images/phoneScreenshots/3.png" width="200" />
    <img src="metadata/en-US/images/phoneScreenshots/4.png" width="200" />
    <img src="metadata/en-US/images/phoneScreenshots/5.png" width="200" />
    <img src="metadata/en-US/images/phoneScreenshots/6.png" width="200" />
</div>

## Requirements
* LSPosed
* Android 8.1+ (I tested on Android 14, 15. @Mickmick21 tested on Android 10, 12L. @kaislate tested on Android 13.)

## Installation
1. Install the apk. 
2. Select apps in lsposed. It should work for most apps/launchers, depending on the api they use.
3. Grant root permission to GIP.
4. Open Global Icon Pack, choose an icon pack.
5. Open the three dot menu, click each of `Restart xxx`.
6. If you are using share mode with SELinux enabled, you will most likely need to flash [GIP_FIX.zip](GIP_FIX.zip) to ensure SELinux permissions work properly.

## Notes
### Modes
* Use share mode whenever possible. The provider mode serves as a fallback if share mode doesn't work. Local mode is only reserved for testing and you can't use icon variants with this mode (However it maybe faster if there are only a few icon records).
* If you are using share mode, after uninstallation, you must remove `/data/misc/io.github.cybr47.globaliconpack.samsung/iconPack.db` manually.
* Sometimes system update may reset the permissions of share mode database. It is recommended that you deselect apps in LSPosed, after the update, select them again, and open GIP at least once (to setup the permissions), then click each of `Restart xxx`.
* System update may also break the splash screen. The icons on it may be so large that they appear to be clipped. Go to lsposed, locate System UI, long press it and select reoptimize, then restart System UI. The splash screen should return to normal.
### Tips
* You can long press icon in icon chooser bottom sheet to try as calendar icon.
* In icon variant, the option `Modified` indicates that you have made changes to the icon variants. If enabled, when the icon pack updates, it will only add new icons instead of replacing all icons. Note that this could cause issues if any icon entry is missing in the new version!
* You can hook system framework to bypass the query package permission check (for the target app to access the icon pack app), access shortcuts in icon variants and access apps from other users in icon variants.
### For icon pack developers
* You can create a shortcut record by appending `@` to the end of package name, and shortcut id as classname.

## Known Issues
* If share mode doesn't work properly, try to install [this magisk module](GIP_FIX.zip) created by @Hanhanawa.
* If the launcher is slow to boot or crashes, switch to 'local' mode.
* If it says "Please ensure the Xposed module has been enabled first" and you have the module enabled already, try to force stop then restart the app.
* Regardless of the minimum SDK version, you must test compatibility with android versions below 14 by yourself.

## Help with Localization
<a href="https://crowdin.com/project/global-icon-pack-android" rel="nofollow"><img style="width:140;height:40px" src="https://badges.crowdin.net/badge/light/crowdin-on-dark.png" srcset="https://badges.crowdin.net/badge/light/crowdin-on-dark.png 1x,https://badges.crowdin.net/badge/light/crowdin-on-dark@2x.png 2x" alt="Crowdin | Agile localization for tech companies" /></a>

### Main Translators
The list may not be latest.
- Chinese Simplified
  - RichardLuo
- German
  - elisenlebkuch
  - Max
- Russian
  - Кирилл Гук
  - Artem Dreznel
- Chinese Traditional
  - Jia-Bin
- Turkish
  - Holi
- French
  - MickMick21
  - Jules
- Portuguese
  - Cauã

## Disclaimer
> [!WARNING]
> * Please note that this module may not be fully compatible with all custom ROMs. 
> * I do not take any responsibility for any damage or issues that may occur to your device.
