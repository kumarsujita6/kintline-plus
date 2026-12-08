# Kintline Plus v1.1.0 Beta

<img src="https://raw.githubusercontent.com/kumarsujita6/kintline-plus/v1.1.0-beta/docs/media/kintline-plus.svg" width="72" alt="Kintline Plus">

**Existing v1.0 installations require a backup and reinstall.** The private signing backup differed from the certificate in the published v1.0 APK. Android rejects that in-place update. Keep v1.0 installed until you have exported the confirmed settings and restored the full display. [Migration and local backup tool](https://github.com/kumarsujita6/kintline-plus/blob/v1.1.0-beta/docs/MIGRATION.md).

This release adds the five-section dashboard, original adaptive and monochrome icons, local onboarding, guided edge/corner testing, profiles, JSON transfer, manual update checks, per-band visual masks, magnified pixel controls, configurable rollback and a Quick Settings tile. The APK includes its licence, original NOTICE and open-source attribution. Based on Kintline, originally developed by Poelys. Copyright 2026 Poelys. Independently maintained by Sujit Kumar Mishra.

Package `com.kumarsujita6.kintlineplus`, version `1.1.0-beta-debug`, code 4, Android 11 or later. Debug-signed personal test build. Certificate SHA-256 `75b65895714647a7aea35e7dd17072c04d1d6c29a19f98e04180c4d9ddb15c91`. SHA256SUMS contains the exact file digest. Use the APK in this release. Intermediate Actions builds use disposable CI keys.

The workflow gates publication on host tests, Android lint, Android 16 emulator integration and signed-candidate installation, activation and recovery. The four PNG files are real emulator captures. The new signer is deliberately tested against v1.0 before a clean installation. Touch hardware, Samsung Keyboard and S Pen still need a real Galaxy. Target counts distinguish delivered off-target touches from misses reported by the tester. A physical panel line can still glow under a black mask.

[Setup](https://github.com/kumarsujita6/kintline-plus#first-use-on-a-galaxy-s22-ultra) · [Safety and recovery](https://github.com/kumarsujita6/kintline-plus#emergency-recovery) · [Physical device acceptance checklist](https://github.com/kumarsujita6/kintline-plus/blob/main/docs/DEVICE-TESTS.md) · [Licence audit](https://github.com/kumarsujita6/kintline-plus/blob/main/docs/LICENCE-COMPLIANCE.md)
