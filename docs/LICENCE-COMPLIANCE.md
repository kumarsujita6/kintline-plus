# Redistribution audit for v1.1

Reviewed against the Apache licence's redistribution conditions using the upstream tree at c26bf66cba34b51e10e2d9abf10357e1cb316d9b and the distributed APK. See https://www.apache.org/licenses/LICENSE-2.0.

| Check | Implementation and verification |
| --- | --- |
| Section 4(a), copy of licence | Root LICENSE retained byte for byte. The build packages it in assets/legal/LICENSE. CI compares decompressed bytes against the repository. |
| Section 4(b), modified files | Plus modification comments on altered upstream sources and build/resources. New Plus-only Java files have SPDX headers. ASSET-SOURCES.tsv lists additions, unchanged files and changed upstream paths. |
| Section 4(c), notices in source | Original Java copyright and licensing comments retained. Original wrapper scripts and source stubs keep their notices. Apache text and upstream NOTICE checked against the original tree. |
| Section 4(d), NOTICE | Complete upstream NOTICE retained first, followed by Plus modification information. NOTICE and attribution are accessible offline in Settings → About and included with the APK. |
| Name and affiliation | Original attribution is visible in setup, Settings, About and documentation. The product retains the installed name and displays its own icon. Trademark clearance for an alternative name was not established. ReFrame is also used in adjacent digital display/photo-frame products. No claim of exclusivity, official status or endorsement is made. |
| Assets | Reviewed versioned resources, scripts, source, assets and build inputs. Replaced the inherited launcher artwork and README graphic. No proprietary Samsung or Google brand artwork, sample photos, bundled commercial fonts or audio included in the APK. Procedural strip glyphs and dot lettering remain upstream-derived. |
| Third-party dependencies | The Android app runtime dependency graph is empty. JVM testing uses JUnit and Hamcrest. Hidden framework stubs are compile-only. Removed redundant compiled stub binaries from the current source tree. Tool and test licences are described in ATTRIBUTIONS.md. |
| Existing v1.0 distribution | Historical APK lacked a packaged licence and NOTICE. Its signed bytes and tag remain unchanged. Its resolved dependencies were Kotlin stdlib 2.2.10 and JetBrains annotations 13.0. Their original Maven POMs both declare Apache-2.0. The legacy release receives the companion LEGACY-DEPENDENCIES.txt. LICENSE, NOTICE and ATTRIBUTIONS accompany the current release as standalone files as well as inside the APK. |

Before another release, compare all three packaged legal files, update the source inventory and review any new resource, dependency, font or product name. A source and packaging audit does not establish worldwide trademark availability.
