# Galaxy S22 Ultra acceptance checklist

Keep USB ADB authorised throughout the first trial. Use a blank Notes document and a test account for diagnostics. Record the Android and One UI version, screen resolution, navigation type, keyboard and affected edge. Keep normal messages and passwords out of recordings.

| Check | Expected observation |
| --- | --- |
| Recovery rehearsal | Start a short preview, leave it unconfirmed and observe the original size, density and position return. Repeat with Kintline Plus dismissed. |
| Two pink lines | Save each line as a separate band. Edit one endpoint by one pixel. Reopen the editor and check the other band and manual bottom margin. |
| Proportions | Test original aspect, manual bottom and each alignment. A circle remains round. Neither pink line re-enters the active UI. |
| Screen modes | Stop the engine, change between HD+, FHD+ and WQHD+, restart it and compare the scaled bands. |
| Four corners | Tap each grid target with a finger and S Pen. Test the rightmost and bottommost visible controls, double tap, long press, drag across the viewport and pinch. Observe missed or duplicate taps and path jumps. |
| Navigation | Try Back from left and right, Home and Recents, gesture and three-button navigation. Test the corner near Samsung's curved edge. |
| Full keyboard | Open Samsung Keyboard and Gboard in Notes, Chrome, Samsung Internet, WhatsApp, Telegram and Gmail. Compare full key size and corner keys. Close, reopen rapidly, rotate, try floating mode and a password field. Verify exact reduced dimensions return. |
| Compact keyboard | Keys stay within the active rectangle; taps enter one character each. No typing diagnostics are needed. |
| System UI | Open notification shade, Quick Settings and Edge Panels; try PIN and fingerprint unlock, AOD, split screen, picture-in-picture, YouTube fullscreen, a game and Samsung Camera. Use full display for Camera if necessary. |
| Emergency exit | Hold the main strip power target. Reapply and test the bottom restore target. Finally run recover.sh from USB and compare to your baseline measurements. |
| Guardian | After the manual recovery rehearsal, use an expendable preview and stop only the Plus engine. Confirm the guardian restores the prior size and density. |
| Line visibility | With the physical panel visible, manually select steady black, white, RGB, 60 Hz and normal refresh. Stop at comfortable brightness and return the window to System. |

## Safe ADB diagnostics

Run these once with the strip off and once during the short preview. These commands query device capabilities and display configuration. They do not stream typed text or live input events.

```sh
adb shell getprop ro.product.model
adb shell getprop ro.build.version.release
adb shell getprop ro.build.version.sdk
adb shell getprop ro.build.version.oneui
adb shell wm size
adb shell wm density
adb shell 'dumpsys display | grep -E "DisplayViewport\{|mCurrentOrientation=|mCurrentLayerStackRect=|mCurrentDisplayRect="'
adb shell 'getevent -p | grep -E "add device|name:|ABS \(0003\)|0035 |0036 |INPUT_PROP_DIRECT"'
adb shell 'grep -E "touchscreen |axis range|logical size|transition|restore|projection|IME|keyboard watcher|engine up" /data/local/tmp/kintlineplus-engine.log | tail -60'
```

Share the relevant rows and describe whether the far-right test failed with native touch, with compatibility enabled, or both. For a corner, include portrait or landscape, finger or S Pen, and the target that failed. Remove device identifiers from the viewport output before sharing publicly. Keep the pairing config, signing key, complete system dumps, notification contents and unsolicited live touch traces private.

## v1.1 release checks

1. Follow MIGRATION.md while v1.0 is still installed. Compare each original endpoint, ratio, density, keyboard mode and bottom margin to the imported preview.
2. Compare Home, Display, Touch, Customise and Settings on the full panel and your narrow rectangle. Open the Sections chooser at the narrowest width. Check larger text, light, dark and AMOLED mode.
3. Run the eight guided targets once in native mode. If the right target registers no event, hold the centre to record it. Compare a second run with Samsung compatibility. Use a finger first, then the S Pen. Export the totals only if you choose to share them.
4. Save Daily and Reading profiles. Test rename, duplicate, export/import, reuse physical defects, manual override, cancellation, timeout and confirmation.
5. Add the Reduced display tile through Android's tile editor. Check engine inactive, unconfigured, enabled and full-screen keyboard states. Use it to restore after closing the IME. Verify hardware Back and the ADB recovery command independently.
6. Place a single-pixel diagnostic mask at each of the two real defects. Test keyboard typing with masks switched on and off. Check steady grey/black at comfortable brightness, then exit to restore window defaults.
