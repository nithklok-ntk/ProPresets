# Pro Presets

<p align="center"><img src="app/src/main/res/drawable-nodpi/pro_presets_logo.jpg" alt="Pro Presets logo" width="360"></p>

Pro Presets is a free, local, informational Android app for viewing recommendations while manually configuring the native camera. It does not control the camera or apply settings automatically.

## Download
[Pro Presets 1.0.2 — GitHub Release](https://github.com/nithklok-ntk/ProPresets/releases/tag/v1.0.2) · [Download APK](https://github.com/nithklok-ntk/ProPresets/releases/download/v1.0.2/ProPresets-v1.0.2.apk)

[Release notes in English](docs/releases/v1.0.2/RELEASE-NOTES.en.md) · [Notas de lanzamiento en español](docs/releases/v1.0.2/RELEASE-NOTES.es.md)

Android 12 or later (API 31+), target SDK 36. Package `com.propresets.camera`, version 1.0.2, code 92.

- APK SHA-256: 2A2EA5AE7EC3FA37DB3C4FE739D170C79AD1C9DC43873A024B751CDC11465E8F
- Signing certificate SHA-256: 734E46DBDDE6F068AA6DCED006F214B5962E548270FD2EBB203530E448D2E4C5

Keep Play Protect enabled and verify the checksum before installation.

## Features
- 348 profiles and 1,570 configurations with reviewed defaults.
- Nine appearances in the app and floating panel.
- Multiple configurations for custom profiles and improved catalog persistence.
- Informational interoperability contract for a future independent project.
- 348 local profiles and images for photography, video, time-lapse, and slow motion.
- Categories, subcategories, search, filters, favorites, and history.
- Main and advanced recommendations with units and alternatives.
- Custom profiles: create, edit, duplicate, compare, import, and export.
- Optional resizable manual floating panel for consulting recommendations alongside the camera.
- Built-in help, instructions, and credits. Works offline.

Recommendations are starting points and depend on the camera and device. The app does not capture images or provide its own camera. The floating panel requires Android's special overlay permission only if the user chooses to enable it.

Native camera launch depends on Android and the device manufacturer. It was physically validated on Redmi Note 11 and Samsung Galaxy A16; universal compatibility is not claimed.

## Screenshots
| Catalog | Recommendations |
|---|---|
| <img src="docs/releases/v1.0.0/screenshots/01-catalog.png" alt="Catalog" width="240"> | <img src="docs/releases/v1.0.0/screenshots/03-characteristics.png" alt="Recommendations" width="240"> |

| Search | Categories |
|---|---|
| <img src="docs/releases/v1.0.0/screenshots/04-search.png" alt="Search" width="240"> | <img src="docs/releases/v1.0.0/screenshots/06-categories.png" alt="Categories" width="240"> |

| Panel over camera | Resized panel |
|---|---|
| <img src="docs/releases/v1.0.0/screenshots/10-floating-camera.png" alt="Floating panel over the native camera" width="240"> | <img src="docs/releases/v1.0.0/screenshots/11-floating-resized.png" alt="Resized floating panel" width="240"> |

[Profile characteristics in the panel](docs/releases/v1.0.0/screenshots/12-floating-profile.png) · [Screenshot inventory](docs/releases/v1.0.0/screenshots/README.md)

## Build
Requirements: JDK 17 and Android SDK Platform 36, Build Tools 36.0.0, and Platform Tools.

~~~powershell
.\gradlew.bat :app:testManualQaUnitTest
.\gradlew.bat :app:lintManualRelease :app:assembleManualRelease
~~~

A release build from source is unsigned; the official signed APK is distributed through GitHub Releases. See [installation](docs/INSTALL.md), [build](docs/BUILDING.md), [testing](docs/TESTING.md), [privacy](docs/PRIVACY.md), and [security](SECURITY.md).

## Architecture and Future Development

Pro Presets is an independent photography assistant for Android, designed to provide camera configuration recommendations, photography presets, and practical tools for capturing photographs and videos.

Version 1.0.1 operates entirely in manual mode, without relying on external services or automation engines. Recommended settings must be applied manually using the device's camera.

### Lux Noctis — Photography Engine

During the development of Pro Presets, experimental photography assistance and automation mechanisms were explored under an internal development phase previously identified as F6V.

This research will continue as an independent technology project named Lux Noctis — Photography Engine.

Lux Noctis will have its own architecture, repository, documentation, identity, versioning, and development lifecycle.

Its objective will be to investigate safe and compatible photography assistance and automation mechanisms while respecting device capabilities, user permissions, and Android platform restrictions.

Future integration of Lux Noctis with Pro Presets will depend on technical feasibility, stability, security, and compatibility.

Pro Presets will always retain its independent manual functionality without requiring Lux Noctis to provide its core features.

Lux Noctis — Photography Engine is not included in Pro Presets 1.0.1. Its independent development is planned, and no publication or integration date has been committed.

The public source retains some internal compatibility/diagnostic classes inherited from the public 1.0.0 source. The manual variant declares no AccessibilityService and does not automatically apply camera settings; profile details do show informational compatibility/adaptation state, which can remain unknown when Android has no evidence. See the [static review of inherited components](docs/MAINT-V1.0.1-COMPONENT-REVIEW.md).
## License and credits
The project's own code is under Apache License 2.0. The logo and each image have separate terms. The catalog has 19 AltPhotos assets under its CC0 statement, 27 Wikimedia Commons assets with per-file terms, 300 SDXL Turbo illustrations, and two synthetic illustrations supplied by the owner. Illustrations do not claim that a real photo was captured using the recommended settings.

See the [provenance manifest](docs/manual-catalog-v2/image-provenance-v2.csv), [asset licenses](docs/ASSET_LICENSES.md), [third-party notices](docs/THIRD_PARTY_NOTICES.md), [brand policy](docs/TRADEMARKS.md), and [credits](CREDITS.md). Apache-2.0 does not automatically cover the images or logo.

Author: Johan Nicolas Amaya Acuña, Nithklok (NTK) · nithklok-ntk@outlook.com · “Built with curiosity, shared with purpose”.
