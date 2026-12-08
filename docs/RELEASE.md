# Kintline Plus v1.0.0 Beta

Personal sideload build, signed with the project's beta debug certificate. The package is `com.kumarsujita6.kintlineplus`, version name `1.0.0-beta-debug`, version code 3. The minimum declared Android version is 11 (API 30). The display engine uses hidden framework APIs whose availability depends on firmware. The main development target is the Galaxy S22 Ultra on One UI.

## What's in this build

* The original white and orange physical pixel markers, four edge choices, inclusive defect thickness, one-pixel nudging and independent saved defect bands.
* A separate boundary editor with live preview, sliders, numeric and percentage inputs, and 1, 5 and 10 pixel steps. Select a boundary before dragging it.
* Device, preset, custom and free portrait ratios with corner, centre and percentage placement. Automatic fitting respects every defect before allocating spare space.
* Shared projection and input geometry, proportional mode changes, endpoint-correct raw mapping and optional compensation based on the framework-reported input viewport. Native touch is the default.
* Compact keyboard, full logical dimensions while typing, and optional visual-only defect masks in both states.
* Original strip customisation and a secondary bottom navigation region with emergency hold. Window-only steady-colour, brightness and refresh diagnostics. Local multi-touch, drag, stylus and edge targets.
* Original, automatic and custom density. Automatic geometry rotation, optional full display in landscape and optional full display for named apps.
* Independent checked recovery journal and guardian. An unconfirmed trial does not replace the previous profile. The original engine's standard port is reserved while Plus runs.
* Two-way HMAC authentication for loopback IPC. No pairing secret is sent on the socket. Local test paths are transient.

## Verification

The unmodified upstream commit `c26bf66` built with Gradle. The modified APK built with Android SDK 36. Fifteen host unit tests cover all 16 boundary combinations, inclusive defect intervals, device resolutions, rotations, edge-adjacent coordinate mapping, configuration migration and persistence, invalid values, Samsung detection data, recovery-value parsing and engine authentication. Android lint ran with errors configured to fail the build. See the accompanying verification report for the final warning count, SDK metadata, certificate fingerprint and APK hash.

A separate instrumented emulator suite exercises unconfirmed rollback, persistent confirmation, two keyboard transitions and process-kill recovery. It refuses to replace an existing phone calibration; use a clean disposable AOSP emulator. Run it with the manual GitHub Actions workflow or install the generated debug and AndroidTest APKs and launch the following command.

```sh
adb shell am instrument -w -r com.kumarsujita6.kintlineplus.test/com.kumarsujita6.kintlineplus.app.DisplaySmoke
```

The Android 16 AOSP run passed on the release commit. It verified the two-edge preview, automatic rollback, saved confirmation, two Full keyboard open/close cycles and guardian recovery after SIGKILL. CI also installed the exact release APK on a clean app installation and started and stopped its shell engine. The AVD had no detected raw touchscreen. Device-level edge replay, S Pen and Samsung Keyboard remain physical tests. [Run results](https://github.com/kumarsujita6/kintline-plus/actions/runs/47987267423) · [APK verification report](../release/VERIFICATION.txt)

## Remaining limits

* Samsung finger edge rejection, S Pen hover and pressure, Samsung Keyboard, Gboard, lock-screen PIN, fingerprint, Camera, AOD and the listed third-party apps need physical testing. The target phone was not attached.
* AOSP can discard events before the shell reader receives them. Compatibility replay supports one finger starting in a measured rejected region. It cannot guarantee a transition to native multi-touch in the middle of a replayed drag.
* The bottom secondary control set is fixed at Back, Home, Recents and restore. Richer controls and media stay in the main upstream strip. There is no independent rich theme for every excluded rectangle.
* This beta offers natural rotation and full display in landscape. Separate landscape calibration, forced portrait, per-app custom saved geometry and direct Shizuku integration are pending. rish uses the standard shell launcher.
* Colour masks cannot electrically disable a damaged panel column. Diagnostic refresh-rate selection is a window preference. Hardware may choose another rate.
* The recovery snapshot records the display manager's reported projection. Another private compositor overriding that independently cannot be reconstructed. Loss of ADB or power may require recovery at the next shell session.
* The dashboard offers System, Light, Dark and AMOLED black themes. Exact hardware evdev coordinates are not displayed in the app. The grid labels Android screen and local coordinates.

The upstream open S21 FE report covers unresponsive buttons, rounded corners, duplicate cutouts and Camera launch. The upstream Samsung discovery change is included. Those observations do not establish the cause on an S22 Ultra.

[Upstream touch change](https://github.com/manideepk90/kintline/pull/3) · [S21 FE report](https://github.com/manideepk90/kintline/issues/2) · [Physical device checklist](DEVICE-TESTS.md)
