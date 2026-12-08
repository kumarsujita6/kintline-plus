# Kintline Plus privacy policy

*Effective 8 December 2026. Adapted for Kintline Plus (`com.kumarsujita6.kintlineplus`), based on Kintline by Poelys.*

**Kintline does not collect, store off the device, share or sell any data.** It has no accounts,
analytics, advertising, crash reporting or tracking, and no third-party libraries.

## What stays on your phone

| Data | Why Kintline uses it | Where it goes |
|---|---|---|
| Notifications (only if you grant notification access) | To show app icons and the latest message on the strip | Held in memory only, drawn on the strip. Never written to storage, never sent anywhere. |
| Pictures and videos you pick for the strip background | To draw them behind the strip | A copy is kept in Kintline's own folder on the phone. Remove one in the app, or uninstall to delete them all. |
| Settings (line position, buttons, colours) | To remember your setup | Kintline's own folder on the phone |

Android cloud backup and device transfer are switched off for Kintline, so none of the above is
copied to Google or to another phone.

## Permissions

- **Internet (network sockets):** Android needs this for any socket, even one inside the phone.
  Kintline Plus connects to its engine at `127.0.0.1`. Pressing **Check for releases** sends a manual HTTPS request to the public GitHub API. GitHub receives the network address and HTTP request. Opening a download or project link uses your browser. No account, token, device ID or calibration data is sent.
- **Notification access** (optional): see above.
- **Foreground service:** keeps the strip drawn while you use other apps.
- **Run at startup:** with root, restarts the engine after a reboot; otherwise checks that the
  screen came back at its normal size.
- **Vibrate:** a light tick when you tap a strip button.

## Contact

Questions: open an issue on the project's source repository.

The Plus engine authenticates the app and proves its own identity with a random challenge and HMAC on the loopback socket. It does not log pairing secrets. Touch test paths exist only in memory while the diagnostic screen is visible. Guided test totals for the two modes stay in app preferences until you clear them. Only an explicit export writes a report or profile to your chosen document provider. Choosing a cloud provider can transfer that exported file. A manually selected diagnostic assessment is saved locally until reset. The optional full-display app list enables a foreground-package check and stores no usage history.
