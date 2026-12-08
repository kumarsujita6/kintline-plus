# Contributing

Build with JDK 21 and Android SDK 36. Run `./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest`. Use an expendable AOSP emulator for DisplaySmoke. Read SECURITY.md before attaching logs. Test the native input path before changing edge replay. Include old and new geometry fixtures for changes to rotations, inclusive bands or half-open rectangles.

Keep upstream headers and add a prominent modification notice to edited upstream files. Identify new files accurately. Update ATTRIBUTIONS.md for new assets or dependencies. The APK and Settings → About must include the licence and notices. Keep signing material outside git. CI debug outputs are disposable and must never be substituted for approved release assets.
