# Security and privacy review

Report private issues through GitHub's private vulnerability reporting if offered on the Security tab. Otherwise open an issue requesting a private contact method. Never post a pairing file, signing key, raw touch stream, private notification or complete system log.

The shell engine binds 127.0.0.1. Fresh nonces, channel-specific HMACs and constant-time comparisons authenticate both peers. The app generates a random key in its scoped files directory. A trusted ADB shell can read it. Android backup is disabled. The publisher's sideload beta is debuggable, so authorised debugging access is trusted. The engine and system-level display operations are privileged relative to regular apps.

Shell-side startup uses umask 077, makes the copied engine APK read-only, and keeps a recovery journal under /data/local/tmp. Journal values originate in validated display state. Saved display settings use temporary-file replacement. This design trusts the authorised shell UID, the OS and installed firmware. It cannot defend against another process already running as shell or root. The journal is not cryptographically sealed against those principals.

The only public activity is the dashboard. Android DUMP protects the exported engine helper service, and platform binding permissions protect the notification listener and Quick Settings tile. PendingIntents opening the dashboard are immutable. Documents are explicitly chosen through Android's system picker. Profile JSON has a 64 KiB cap, allowlisted fields and widget/action names, bounded geometry and package-name validation. It has no shell command, script, token, path or URL field. Imported geometry requires a timed preview. Optional GitHub metadata uses a fixed HTTPS API, no redirects, a bounded response, exact project and tag-derived asset URLs, and a validated SHA-256 format. Android checks the package signature during install. The app links to a download and does not install packages.

The Java-only application runtime classpath has no external library entries. Build tools and CI are separate dependencies. The Gradle distribution is checksum-pinned and Actions steps use commit SHAs. Inspect the current advisories when updating development dependencies. This source review and automated tests do not constitute an independent penetration test or an exhaustive vulnerability scan.


## Runtime observations

The renderer reuses same-size bitmaps, caches a scaled background, and responds to geometry, time, notification and media changes. Hardware-decoded video pauses when the display turns off or the thermal guard engages. The shell display loop still checks state at roughly 100 ms awake and 250 ms asleep. The dashboard checks connectivity while visible. The new update screen performs a single user-requested network operation and closes its executor. Screen snapshots and touch paths stay out of monitoring callbacks.

The release attachment EMULATOR-PERFORMANCE.txt records an AOSP memory snapshot, frame counters and shell process CPU ticks over five idle seconds. The emitter records the test configuration with the numbers. No improvement over v1.0, production GPU utilisation, physical battery saving or absence of leaks can be inferred from this short sample.
