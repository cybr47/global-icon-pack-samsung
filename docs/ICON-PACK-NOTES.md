# Icon pack notes

How this fork finds the icon of an app, and what an icon pack has to contain. Checked against the code
of 0.7.1. File names are relative to `app/src/main/kotlin/com/richardluo/globalIconPack/`.

## Short version for making a pack
1. An exported activity with the action `com.novalauncher.THEME`, or the pack is not in the list.
2. `res/xml/appfilter.xml` with one `<item>` per app. Icons are looked up in `res/drawable*` only.
3. `res/xml/drawable.xml` listing every icon, or it can't be picked for single apps.
4. System packages without a launcher activity as `component="com.android.shell/"`. The slash is
   required.
5. `<calendar>` lines before any `<item>` of the same app, 31 drawables per calendar.
6. While testing a new version: the menu **Restore default** in Icon variant, then the restart items.
   See [Updating a pack](#updating-a-pack).

## Being listed as an icon pack
`ui/repo/IconPackApps.kt` lists every app with an activity for one of these actions:

* `com.novalauncher.THEME`
* `org.adw.launcher.THEMES`
* `org.adw.ActivityStarter.THEMES`
* `app.lawnchair.icons.THEMED_ICON`

One is enough. The query sets no category. Use the normal `intent-filter` of an icon pack, so that other
launchers find it as well:

```xml
<activity android:name=".MainActivity" android:exported="true">
  <intent-filter>
    <action android:name="com.novalauncher.THEME" />
    <category android:name="android.intent.category.DEFAULT" />
  </intent-filter>
</activity>
```

The name and the picture in the list are the label and the icon of the pack's application.

## appfilter.xml
Read by `loadIconPack()` in `iconPack/source/LocalSource.kt`, in all modes. `res/xml/appfilter.xml` is
tried first, then `assets/appfilter.xml`. `res/raw` is not read. Clocks only work from `res/xml`.

```xml
<resources>
  <iconback img1="back_1" img2="back_2" />
  <iconmask img1="mask" />
  <iconupon img1="upon" />
  <scale factor="0.8" />

  <calendar component="ComponentInfo{com.samsung.android.calendar/}" prefix="calendar_" />
  <dynamic-clock drawable="clock" hourLayerIndex="0" minuteLayerIndex="1" secondLayerIndex="2"
      defaultHour="10" defaultMinute="10" defaultSecond="0" />

  <item component="ComponentInfo{com.sec.android.app.clockpackage/}" drawable="clock" />
  <item component="ComponentInfo{com.example.app/com.example.app.MainActivity}" drawable="example" />
  <item component="com.android.shell/" drawable="system_shell" />
</resources>
```

| Tag | Attributes | Notes |
| --- | --- | --- |
| `item` | `component`, `drawable` | The normal case |
| `calendar` | `component`, `prefix` | Shows the drawable `prefix` + day, `1` to `31`, no leading zero |
| `dynamic-clock` | `drawable`, layer indexes, default time | Turns every `item` with that drawable into a clock |
| `iconback`, `iconmask`, `iconupon` | any attribute starting with `img` | For apps the pack does not cover. One of several is chosen at random |
| `scale` | `factor` | Size of the original icon inside the back |

### The component attribute
`ComponentInfo{package/class}` and plain `package/class` are both accepted.

| Written as | Meaning |
| --- | --- |
| `pkg/pkg.MainActivity` or `pkg/.MainActivity` | That activity, and possibly the app, see below |
| `pkg/` | The app itself |
| `pkg` without a slash | **Ignored, without a message** |
| `pkg@/shortcutId` | A launcher shortcut |

## How an icon is matched
Every app has two kinds of keys. An activity (or service, or provider) is `package` + class name. The app
is `package` + empty class name.

1. **Exact match** of package and class name.
2. **Package match**: the entry of the app. This needs "Icon pack as fallback", which is on by default and
   always on in shape only mode.
3. **No match**: the stock icon, which then goes through the icon fallback (back, mask, upon, scale,
   shape).

The home screen and the apps screen show launcher activities, so they start at step 1. The app list in
Settings and notifications ask for the app, so they only see the entry of the app.

### Where the entry of the app comes from
Nothing has to be written for it: **the first entry of a package in `appfilter.xml` also becomes the entry
of the app.** An explicit `pkg/` line replaces it, wherever it stands, unless it already is a calendar.

What follows from that:

* A wrong or outdated class name still works in practice, through the package match. It is only wrong for
  apps with several icons.
* Put the main icon of an app first, or add a `pkg/` line.
* If an `<item>` stands before the `<calendar>` of the same app, the app entry is the static icon. Put the
  calendar first. Once an activity has a calendar entry, a later `<item>` for it is ignored.
* The package match also applies to other activities, services and providers of the app.
  Quick settings tiles are left alone.

### Finding component names
```sh
# Launcher activity of one app
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER <package>
# All launcher activities
adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER
# System packages
adb shell pm list packages -s
```
Launcher entries are often an `activity-alias`. Use the name of the alias. Samsung renames activities
between versions, so take the names from the phone and don't copy them from old lists.

## System packages
Packages such as `android`, `com.android.systemui` and `com.android.shell` have no launcher activity.
They are matched by the entry of the app only, so `component="android/"` is all they need. Other launchers
ignore such lines.

One UI shows a monochrome symbol for the notifications of these packages, even with "Show app icon in
notifications" on. `xposed/SamsungNotificationIcon.kt` replaces it if there is an icon:

1. The entry of the package that posted the notification.
2. For system packages without one: the entry of `android`, if "Use the "android" icon as fallback" is on.
   So `android/` is a good generic system icon, for example for USB.
3. Otherwise the symbol stays. The icon fallback and the shape are not used here.

Good to know:
* It needs "Show app icon in notifications" in One UI and "Pack icons for system notifications" on the
  Samsung page.
* The sender decides, not the text. To see it: `adb shell dumpsys notification --noredact | grep "pkg="`.
* SystemUI notifications that ask for their small icon, such as the flashlight, keep it.
* Ordinary apps never get the `android` icon.

## Drawables
* Icons are looked up as `drawable`. A `mipmap` is not found.
* In share and provider mode an entry whose drawable is missing is dropped, and matching goes on as if it
  was not there. Local mode does not check this. Check names for typos before a release.
* **Adaptive icons** from the pack are cut to the shape from the settings page, or drawn with the outline of
  One UI if there is none or "Apply shape to icon pack icons" is off. **Bitmaps and other drawables** are
  shown as they are. For an own outline, use those, not an adaptive icon.
* With "Remove icon tray" on (default) there is no One UI tray, emboss, palette or night dimming on icons,
  whether the pack covers the app or not.
* `iconback`, `iconmask`, `iconupon` and `scale` are never applied to icons of the pack, only to apps it does
  not cover. In shape only mode the shape is applied to every icon.
* **Clock**: a `LayerDrawable`, or an adaptive icon with one as foreground. The hands are layers that turn
  with their level, as in Launcher3. Hands move only for Samsung Clock (`com.sec.android.app.clockpackage`)
  in One UI Home, once a minute. The second hand is hidden there. Everywhere else the time stands still.
* **Calendar**: works for any app. One UI Home reloads the icon when the day changes.

## Shape only mode
Uses no icon pack. Every app keeps its own icon, cut to the chosen shape.

* The module's own package name stands in for the pack (`SHAPE_ONLY_PACK`, `activePack()` in `Pref.kt`).
  The selected pack stays saved but is ignored, including its `iconback` and its icons.
* It has its own table in the database, which holds only icons picked for single apps.
* Picked icons get the same shape. Icons that fill their whole square look best, as transparent corners
  are filled with the shape colour.

## Icons for single apps (Icon variant)
Icon variant → app → icon at the top → icon. Needs share or provider mode. Icons can come from any
installed pack, whether shape only is on or not.

* The chooser lists what is in **`drawable.xml`** of the pack (`res/xml`, then `assets`):
  `<item drawable="name" />`. Icons that are only in `appfilter.xml` are not shown. `category` is ignored.
* Suggestions are icons whose name contains the last part of the package name, or the whole package name
  if that part has 3 letters or less. `dialer` is suggested for `com.samsung.android.dialer`.
* A long press uses the icon as calendar. The pack needs `name_1` to `name_31` or `name1` to `name31`.
* The icon at the top is the entry of the app (`pkg/`). **An activity with its own entry in the pack keeps
  that one.** On the home screen the picked icon then does not show up. Pick it on the **Activities** tab
  as well. In shape only mode this only matters for activities you picked an icon for yourself.
* "Original icon" deletes the entry. "Restore default" brings back the ones of the pack.
* Export and import use the same format as `appfilter.xml`, with an extra `pack` attribute for icons from
  another pack. Clocks are not exported. Own images and the scale, rotation and offset of single apps have their own tags,
  `<image>` and `<appTransform>`.
* An own image (`ImageIconEntry`) belongs to no pack. Without transparency it is handled like an adaptive
  icon, otherwise like a bitmap of the pack.
* The scale, rotation and offset of an app apply to all its icons, whichever pack they come from. The scale is on top
  of the general one.
* The auto fill dialog fills uncovered apps from other packs, by exact match.

## Updating a pack
Share and provider mode keep the parsed `appfilter.xml` in a database (`iconPack/IconPackDB.kt`). It is
updated when the pack is, or when the app is opened. Two things get in the way while testing:

* **As soon as one icon was picked by hand, the pack counts as "Modified".** From then on an update only
  adds new components. Changed lines in `appfilter.xml` are not taken over. Use **Restore default** in the
  menu of the Icon variant list, or switch off **Modified** before installing the update. Both delete the
  picked icons, export them first.
* Apps read the entries once. After every change: **Restart SystemUI**, **Clear Icon Cache & Restart One UI
  Home**, **Restart Others**.

Icons picked from another pack are looked up by name again when that pack is updated. Keep drawable names
stable: an entry whose drawable is gone is dropped.

## Checklist
- [ ] Listed in the app (intent action)
- [ ] `res/xml/appfilter.xml` and `res/xml/drawable.xml`, all names exist in `res/drawable*`
- [ ] Resource names survive the release build. Resource shrinking must keep drawables that are only named
      in XML attributes, and names must not be obfuscated
- [ ] Main icon first for apps with several, `<calendar>` before `<item>`
- [ ] `android/`, `com.android.systemui/`, `com.android.shell/`
- [ ] Samsung apps with class names from the current firmware
- [ ] `iconback`, `iconmask` and `scale` for uncovered apps, or none to leave them to the user's shape
