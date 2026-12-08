<!-- Modified from the upstream README for Kintline Plus. -->
<img src="docs/media/kintline-plus.svg" width="90" alt="Kintline Plus phone-frame icon">

# Kintline Plus

Move Android into the healthy part of a damaged phone display, preserve its proportions and bring back the full keyboard when typing. This independent Android utility is maintained by Sujit Kumar Mishra. Based on Kintline, originally developed by Poelys. Copyright 2026 Poelys. Apache License 2.0.

**Already using v1.0? Keep it installed until you export your settings and restore the screen.** The v1.1 signing certificate differs from the published v1.0 certificate. Follow the [migration guide and backup tool](docs/MIGRATION.md) before reinstalling. The package ID remains `com.kumarsujita6.kintlineplus`.

[Download the v1.1 APK](https://github.com/kumarsujita6/kintline-plus/releases/download/v1.1.0-beta/Kintline-Plus-v1.1.0-beta.apk) · [Release, screenshots and checksums](https://github.com/kumarsujita6/kintline-plus/releases/tag/v1.1.0-beta) · [Change history](CHANGELOG.md)

## What comes from Kintline and what Plus adds

| Area | Kintline by Poelys | Kintline Plus |
| --- | --- | --- |
| Display | Single selected edge, precise first/last pixel markers | Multiple physical defect bands, four independent manual edges, ratio fitting and a timed preview |
| Typing and touch | Full/Compact keyboard, raw touch handling | Shared geometry, viewport checks, opt-in Samsung compensation, guided native/compatibility tests |
| Excluded screen | Customisable strip, clock, media, shortcuts | Independent bottom navigation and per-band masks during keyboard transitions |
| Controls | Original calibration and strip settings | Five-section dashboard, adaptive launcher icon, guided setup, saved JSON profiles, Quick Settings tile, local reports and a manual release checker |

## Screenshots

Images are actual captures of the signed beta on an Android 16 AOSP emulator, taken with the engine stopped. Device names and touch behaviour on One UI may differ.

<img alt="Home dashboard on Android 16" width="205" src="https://raw.githubusercontent.com/kumarsujita6/kintline-plus/main/docs/media/screens/home.png"> <img alt="Display calibration section" width="205" src="https://raw.githubusercontent.com/kumarsujita6/kintline-plus/main/docs/media/screens/display.png"> <img alt="Dashboard with compact navigation" width="155" src="https://raw.githubusercontent.com/kumarsujita6/kintline-plus/main/docs/media/screens/home-narrow.png">

[Home](https://github.com/kumarsujita6/kintline-plus/releases/download/v1.1.0-beta/home.png) · [Display](https://github.com/kumarsujita6/kintline-plus/releases/download/v1.1.0-beta/display.png) · [Touch diagnostics](https://github.com/kumarsujita6/kintline-plus/releases/download/v1.1.0-beta/touch.png) · [Narrow Home](https://github.com/kumarsujita6/kintline-plus/releases/download/v1.1.0-beta/home-narrow.png)

## First use on a Galaxy S22 Ultra

1. Keep an authorised USB debugging connection available for your first test. Turn off the original Kintline strip, then stop its engine from its Advanced settings. Choose your usual Samsung display resolution.
2. Install the beta APK and open **Kintline Plus** once. The app creates its private pairing configuration and the two scripts. You can install through Android's package installer or from a computer.

   ```sh
   adb install Kintline-Plus-v1.1.0-beta.apk
   adb shell sh /sdcard/Android/data/com.kumarsujita6.kintlineplus/files/start.sh
   ```

3. Open **Display → Defects, boundaries and aspect ratio**, then **Add a defect band**. Choose **Left**. Put the white marker on the first glowing column and the orange marker on the last. For a single column, put both markers on it. The plus and minus buttons move exactly one pixel. Tap **Save**. Repeat for the second pink line. The saved draft stays editable before the system display changes.
4. Keep **Original**, **Top right** and **Full keyboard**. Start with native touch, original density and zero manual margins. Safety margin adds a small buffer on the healthy side of the defect. Both lines and all four manual margins constrain the same rectangle. No position is prefilled for an S22 Ultra.
5. Open **Preview for 20 seconds**. For the first trial, deliberately let it expire. Check that the previous screen returns. Repeat and select **Keep this display** if it looks right. Confirmation is available only after the engine reports an active trial. A crash during the trial leaves the previous confirmed configuration on disk.
6. To fine tune the bottom independently, select **Use calculated margins for free adjustment**, choose **Bottom**, then drag the preview boundary or use the slider, pixel/percentage entry or step buttons. Automatic fitting continues to honour every defect in the profile.
7. **Touch → Guided targets and diagnostics** opens a local grid with eight targets, including the outer corners and both side centres. Test your finger and S Pen. Use Samsung Touch Compatibility Mode only after observing a missed edge target with native touch. Start with zero offsets. This beta preserves native multi-touch and S Pen events.

Wireless debugging uses the same activation command after pairing and connecting your computer with ADB. In LADB or a working Shizuku rish shell, run only the command inside the phone shell:

```sh
sh /sdcard/Android/data/com.kumarsujita6.kintlineplus/files/start.sh
```

Start the non-root engine again after reboot. Stop the engine before installing an update, then open the updated app and run the launcher again. The launcher uses a private copy of the installed APK. The included root launcher is optional.

## Geometry and touch

Manual boundaries scale from the resolution at which each was measured. A defect is an inclusive pixel interval, with the right or bottom edge of the resulting Android rectangle exclusive. When changing display mode, the defect interval is rounded outward. The selected ratio is portrait height divided by width. The engine chooses the largest fitting rectangle and positions it inside the healthy area. Window Manager receives its natural logical size; SurfaceFlinger places the content there at 1:1. Other strips stay outside that rectangle. The main strip retains upstream customisation. An optional independent secondary bottom region supplies Back, Home, Recents and a hold-to-restore target.

With 1440 × 3088 physical pixels and a left exclusion of 480, Original and Top right produce the rectangle (480, 0) to (1440, 2059). The bottom exclusion is 1029. These values are a test fixture. Use the two markers to locate the actual lines.

The upstream engine assumed a centred input frame with precisely the dimensions of the reduced UI. Android's display manager can scale that frame; Samsung touch controllers also need not have a 0 to 4095 axis. Upstream's latest commit added a device-capability fallback and fixed parsing the first ABS axis on Samsung. Plus retains it, checks both ranges and maps the reported endpoints to the first and last physical pixel. Pixel rotation includes the last addressable coordinate. Rectangle rotation uses half-open boundaries. Confusing those operations can lose a row or column at rotation.

Edge replay is opt-in. Plus reads the internal default display's reported physical and logical viewport after the size change. An unreadable or inconsistent frame disables compensation. Replay is limited to a finger gesture beginning inside the active UI and outside the reported frame. Width and offsets restrict that path. Full display, IME visibility and transitions disable new replay. Native input inside the viewport proceeds untouched. Injected events do not enter the raw evdev stream. A second finger cancels a replayed gesture. A native pinch, S Pen hover, palm rejection and navigation recognition depend on One UI. Firmware filtering before the evdev stream cannot be repaired by replay. The exact cause on the owner's S22 Ultra still needs device evidence.

## Keyboard and compatibility

Compact leaves the reduced logical dimensions in place. Full listens for the IME window on display 0, without inspecting text. On appearance it restores the original size and density, and on disappearance it reapplies the saved geometry. Delayed rechecks discard stale visibility changes. A mask is a visual SurfaceControl layer without an input window. It can remain visible over the expanded keyboard. Stock hidden APIs vary by firmware.

The natural panel rectangle follows rotation. Optional full display in landscape and a comma-separated list of full-display app packages are available in calibration. For Samsung Camera, enter `com.sec.android.app.camera`. The optional app feature checks the foreground package while the screen is on. No usage history is kept. If the shell cannot determine that package, use the dashboard switch. Always On Display, duplicate camera cutouts, biometric prompts, Edge Panels, split screen, floating keyboards, games and lock-screen rendering need device tests. The app does not change secure-window flags.

## OLED line visibility

Open the steady black, red, green, blue and white diagnostic patterns with the strip switched off. Existing defect bands set the diagnostic mask positions and widths. Choose a mask colour, try a moderate window brightness, or compare the system refresh policy with a 60 Hz request at the same resolution. The diagnostic window releases its overrides at exit. Samsung may ignore a refresh request. You can save your own text-free visibility assessment locally.

Android's compositor and Hardware Composer send intended colours to the display. Black is the appropriate signal for a healthy AMOLED pixel to emit little or no light. A failed column driver, interconnect or panel can continue to light the column despite that signal. There is no documented stock non-root Samsung interface for electrically disabling individual columns. The black mask can cover software content and neighbouring healthy pixels. It cannot reliably extinguish a hardware-driven pink line. If a line persists on a black boot screen, and screenshots viewed on another device are clean, that is evidence of a display-side fault. It does not identify the failed component. No flashing routine or panel-driver write is included.

[Android graphics composition](https://source.android.com/docs/core/graphics/hwc) · [Android touch devices](https://source.android.com/docs/core/interaction/input/touch-devices) · [Samsung pink-line support](https://www.samsung.com/us/support/troubleshoot/TSG10001447/)

## Emergency recovery

**From the phone**, switch off the strip or hold the strip power dots. **From an authorised computer**, run:

```sh
adb shell sh /sdcard/Android/data/com.kumarsujita6.kintlineplus/files/recover.sh
adb shell wm size
adb shell wm density
```

The script stops the Plus engine and uses its shell-side journal. Before a display change, the engine records the existing size override, density, rotation and framework-reported display projection. Failed restoration retains the journal for a retry. A separate guardian runs after engine exit. The launcher processes a leftover journal before the next activation. The beta leaves back-gesture sensitivity and input settings alone. Manual quick settings actions on the strip, such as turning Wi-Fi on, are user actions.

If you uninstalled the app before recovery, the shell journal and recovery APK may still be available:

```sh
adb shell 'p=$(pidof kintlineplus_eng); if [ -n "$p" ]; then kill -TERM $p; fi'
adb shell 'if [ -f /data/local/tmp/kintlineplus-undo.sh ]; then sh /data/local/tmp/kintlineplus-undo.sh && rm -f /data/local/tmp/kintlineplus-undo.sh; fi'
```

The following standard commands reset overrides to Android defaults. Run them only if you want factory display defaults and the engine has stopped. They can replace a pre-existing personal override.

```sh
adb shell wm size reset
adb shell wm density reset
```

A power loss can leave persistent overrides in place until an authorised shell runs recovery. External display-management tools and vendor-only projection state are outside the journal. Start the trial with external display tools and DeX disconnected.

## Build and update

JDK 21, Java source level 17, Android SDK platform 36, build tools 36.0.0, Android Gradle Plugin 9.2.1 and pinned Gradle 9.8.1. The wrapper verifies the distribution checksum. Use a supported Linux, macOS or Windows Android development installation.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Debug output is `app/build/outputs/apk/debug/app-debug.apk`. The APK is signed for testing. Android requires the same signing certificate and an equal or higher version code for an in-place update. Keep the private beta debug keystore offline; use the existing ignored `keystore.properties` settings in `app/build.gradle.kts` to select it for future local builds. The standard debug alias is `androiddebugkey`, with the conventional debug store and key password `android`. Use a separate private release keystore for a future stable distribution. Do not commit signing material. Ordinary CI runs use the runner's temporary debug certificate and generate disposable test artifacts.

The Actions workflow runs tests, lint and assembly. Tagged releases verify the checksum of the exact pre-signed APK under `release/` and upload those bytes with the checksum, preserving the beta signing identity. A personal GitHub token or keystore is unnecessary in source control.

[Device checklist and safe diagnostics](docs/DEVICE-TESTS.md) · [Beta verification and limits](docs/RELEASE.md) · [Original project](https://github.com/manideepk90/kintline) · [Licence](LICENSE) · [Attribution](NOTICE)


## Privacy, attribution and test scope

Core features work offline. Manual update checks contact the public GitHub API. Touch paths stay in the test window, and guided totals can be cleared or explicitly exported. No advertising, analytics or account. The source and APK retain the original developer attribution. [Privacy](PRIVACY.md) · [Security review](SECURITY.md) · [Licence audit](docs/LICENCE-COMPLIANCE.md) · [Third-party notices](ATTRIBUTIONS.md) · [Contributing](CONTRIBUTING.md)

Full-display app exceptions and natural rotation are available. Separate landscape geometry, automatic switching to a named custom profile per foreground app, richly independent widget layouts on both strips, automatic firmware diagnosis and physical OLED repair are outside this beta. No measured battery or performance change is claimed. Test Samsung Keyboard, S Pen, palm rejection and the far-right edge on the actual phone.
