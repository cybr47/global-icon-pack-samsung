# Global Icon Pack for Samsung

LSPosed module that applies an icon pack, or one icon shape, everywhere on One UI. Fork of
[RichardLuo0/global-icon-pack-android](https://github.com/RichardLuo0/global-icon-pack-android) (based on
0.6.5, `d839d0c`). GPL-3.0, credit to upstream stays.

Target: One UI 9 / Android 17, Galaxy S25 (SM-S931B), KernelSU Next + Zygisk Next + LSPosed.

* What differs from upstream, and why: [CHANGES-SAMSUNG.md](CHANGES-SAMSUNG.md)
* How icons are matched, what a pack needs: [docs/ICON-PACK-NOTES.md](docs/ICON-PACK-NOTES.md)
* Setup for users: [README.md](README.md)

## Rules
* **Stay close to upstream.** Change only what Samsung needs. Keep the namespace
  `com.richardluo.globalIconPack`, the three modes and the icon variant screens, so upstream still merges.
* **Log every difference** from upstream in `CHANGES-SAMSUNG.md`, in the same commit. Update the README if
  users notice it.
* **Near-zero battery cost.** Cache, no polling, no timers, no work per frame. Don't slow down
  notifications or boot.
* **Never crash.** A missing class, method or resource is logged and skipped, and One UI's own icon stays.
  Take extra care in system_server: a crash there is a bootloop.
* Check hook targets against the real firmware code, don't guess names.
* Never commit Samsung firmware or decompiled code, APKs, the keystore or passwords. The repository is
  public.
* Explanations to the user are short and say what to test and what to expect. State clearly what was not
  tested on the phone.

## Code map
Under `app/src/main/kotlin/com/richardluo/globalIconPack/`:

| Path | What |
| --- | --- |
| `Pref.kt` | All settings, `activePack()`, `SHAPE_ONLY_PACK` |
| `xposed/XposedMain.kt` | Entry point, decides which hooks run |
| `xposed/ReplaceIcon.kt` | Marks icon ids (`0x6f` pack has an icon, `0x6e` it has not) and resolves them when loaded |
| `xposed/SamsungNoIconTray.kt` | Skips tray, emboss, palette and night dimming |
| `xposed/SamsungHome.kt` | One UI Home: calendar day, open and close animation |
| `xposed/SamsungFolder.kt` | Shape and icon grid of closed folders in One UI Home |
| `xposed/SamsungNotificationIcon.kt` | Icons for system notifications |
| `xposed/Bypass*.kt` | system_server hooks |
| `iconPack/GetSource.kt`, `iconPack/source/` | Share, provider and local mode, `appfilter.xml` parser |
| `iconPack/IconPackDB.kt` | Database with the icons per pack and the picked ones |
| `utils/IconHelper.kt` | Draws the shape, back, mask and upon |
| `iconPack/model/IconTransform.kt` | Scale, rotation and offset of single apps |
| `utils/IconImporter.kt`, `utils/VectorToSvg.kt` | Picture, SVG or vector drawable of the user to icon |
| `utils/ReflectHelper.kt` | `classOf`, `method`, `hookCompat`. They return null or skip if something is missing |
| `ui/` | Compose app |

Which apps are recommended in LSPosed: `app/src/main/resources/META-INF/xposed/scope.list`.

## Build
JDK 21, Android SDK platform 37.2. Gradle fetches the build tools itself if the licenses are accepted.
Set `ANDROID_HOME` or `sdk.dir` in `local.properties`.

```sh
sh ./gradlew :app:compileReleaseKotlin   # quick check
sh ./gradlew :app:assembleDebug          # no signing key needed
sh ./gradlew :app:assembleRelease        # app/build/outputs/apk/release/app-release.apk
```

The release build is signed with the key named in `keystore.properties` (gitignored): `storeFile`,
`storePassword`, `keyAlias`, `keyPassword`. Without that file the APK is unsigned.

* An update installs over the app on the phone only with the same key. SHA-256 of its certificate:
  `a7c33285bff945746649c9e8f36f1828f360d99b4e4582684439ff7e765151d0`. Check with
  `apksigner verify --print-certs`. Never create a new key: the user would have to uninstall and lose all
  settings.
* **The key lives only in the GitHub Actions secrets and with the user, never in the repository.** The
  secrets can't be read back. Without the key, let Release CI build the signed APK, or ask the user for
  it. Never print, commit or upload the key or its passwords.
* Raise the version in `version.properties` for every APK handed to the user.
* R8 is on. Classes that are only reached by reflection need a rule in `app/proguard-rules.pro`.

GitHub Actions: **Debug CI** builds on code changes in `master`. **Release CI** runs when
`version.properties` changes and publishes a pre-release. It skips itself until the secrets
`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` exist.

## Testing
There are no tests in the repository. Drawing and database code can be checked with a throwaway
Robolectric test in a copy of the project, which is how 0.7.x was checked. Hooks can only be tested on the
phone.

The user installs the APK over the old one and reports back with screenshots:
1. After changes to the system_server hooks: reboot.
2. In the three dot menu: **Restart SystemUI**, **Clear Icon Cache & Restart One UI Home**, **Restart
   Others**. Without clearing the cache One UI Home keeps showing old icons.
3. Look at the home screen, apps screen, Recents, open and close animation, notifications, Settings. Dark
   icons show edge problems best.
4. If something is wrong: name of the app and the LSPosed log.

## Status (0.9.2)
Confirmed by the user on the phone:
* The first builds worked in general.
* Shape only mode, and the light ring around icons is gone (0.7.1).
* Scale of single apps, own images and the finer scale sliders (0.9.0).

Built, but not confirmed on the phone:
* Transform sheet with the offset of single apps (0.9.2), and their rotation (0.9.1). Drawing, storage and the
  sheet with its gestures were checked off the phone.
* Folder shape and four icons in folders (0.8.0), with the open and close animation and the blur behind the
  folder. The drawing was checked off the phone with One UI's own mask, the hooks were not.
* The shape on adaptive icons of the pack, and the "One UI squircle" shape (0.7.2). The drawing was checked
  off the phone with the Pixel icon pack, the hooks were not.
* No tray on apps the selected pack does not cover (Firefox, Google Docs, Gemini, Discord). In 0.6.6 they
  still had it. The exact cause was not found, the fix returns these icons before any tray code runs.
* Recents and the open and close animation with shaped icons.
* Icons picked for single apps in shape only mode.
* Night mode and colour palette, live Clock, Calendar and Weather.
* Pack icons for system notifications (USB, Shell, LSPosed).

Open:
* The user adds the four secrets for Release CI. Publishing there has never run.
* Share sheet, permission dialogs, Device care, Digital Wellbeing, Finder and Settings search only use the
  general hooks. Their code was not available.
* Next: work on an icon pack, starting from `docs/ICON-PACK-NOTES.md`.

Known limits:
* With "Remove icon tray" on, Theme Park icons and palette colours are gone for uncovered apps too.
* With a fallback scale below 1, icons of apps the pack does not cover keep the One UI outline inside the
  shape, unless "Scale only the foreground" is on.
* Local mode has no icons for single apps.
