<p align="center">
  <img src="app/src/main/res/drawable/img_sw_fan_product.png" alt="Savage Worlds Fan Product" width="220" />
</p>

<h1 align="center">Savage Builder</h1>

<p align="center">
  <strong>Open Beta — v1.0.0-beta.1</strong>
</p>

<p align="center">
  Unofficial fan-made Android character builder and interactive character sheet for <strong>Savage Worlds Adventure Edition (SWADE)</strong>, built with Kotlin and Jetpack Compose (Material 3).
</p>

<p align="center">
  <a href="../../releases"><img src="https://img.shields.io/badge/Download-Open%20Beta%20APK%20(v1.0.0--beta.1)-D4AF37?style=for-the-badge&logo=android&logoColor=171411" alt="Download Open Beta APK" /></a>
</p>

---

## Fan Product Disclaimer / Уведомление фанатского продукта

> **EN:** This application references the Savage Worlds game system, available from Pinnacle Entertainment Group at [www.peginc.com](https://www.peginc.com). Savage Worlds and all associated logos and trademarks are copyrights of Pinnacle Entertainment Group. Used with permission. Pinnacle makes no representation or warranty as to the quality, viability, or suitability for purpose of this product.
>
> **RU:** Это неофициальное фанатское приложение использует игровую систему Savage Worlds («Дневник авантюриста»), доступную от компании Pinnacle Entertainment Group на сайте [www.peginc.com](https://www.peginc.com). Savage Worlds и все связанные логотипы и товарные знаки являются объектами авторского права Pinnacle Entertainment Group и используются с разрешения. Продукт распространяется полностью бесплатно (некоммерчески). Pinnacle не даёт никаких гарантий относительно качества, работоспособности или пригодности данного продукта для каких-либо целей.

---

## Download APK (Open Beta `1.0.0-beta.1`)

Pre-built Android APKs are published automatically via **GitHub Releases** whenever a version tag (such as `v1.0.0-beta.1`) is pushed:

1. Open the [**Releases**](../../releases) page of this repository.
2. Download the latest `savage-builder-*.apk` asset onto your Android device (`Android 7.0` / API 24 or newer).
3. Allow installation from unknown sources if prompted by Android, then install and launch **Savage Builder**.

> **Open Beta Notice:** Version `1.0.0-beta.1 (Open Beta)` is an active public beta. Please export JSON backups of important characters before updating or testing experimental custom modules.

---

## Features

- **Step-by-Step Character Builder**: Ancestry, Attributes, Hindrances (including point allocation and conflict checks), Skills, Edges, Gear, and Summary Preview.
- **Interactive Character Sheet**: Derived stats (Pace, Parry, Toughness, Armor, Power Points, Bennies), Wounds/Fatigue/Status trackers, Advancement progression ribbon & rollback, and persistent player notes.
- **Combat & Inventory**: Two-hand loadout management, weapon range bands, raise damage, ammo & magazine reloading, worn vs. backpack containers, and custom item/weapon modification.
- **Powers & Grimoire**: Arcane Backgrounds, custom traditions, Power Point management, and combat/utility power casting.
- **Dice Roller & History**: Exploding dice, Wild Die, critical failures, optional fullscreen Art Deco overlay, and per-character roll history.
- **Folders, Portraits & JSON Portability**: Multi-level hero folders, portrait cropping/storage, and full character JSON import/export/share.
- **Custom Rule & Localization Modules**: Import JSON/JSONC content packages, built-in Race & Gear constructors, and pluggable UI/catalog localization (English default + built-in Russian module + template export).

---

## Tech Stack

- **Language**: Kotlin
- **UI**: Jetpack Compose + Material Design 3 + Navigation Compose
- **Architecture**: MVVM + Coordinators + Local JSON file repositories
- **Testing**: JUnit 4, Kotlin Coroutines Test, Robolectric, Compose UI Test

---

## Build, Test & Release CI

No external API keys or backend accounts are required — Savage Builder runs 100% locally on device.

```bash
# Run all unit and Robolectric tests
./gradlew :app:testDebugUnitTest

# Build a debug APK (output: app/build/outputs/apk/debug/app-debug.apk)
./gradlew :app:assembleDebug

# Run Android Lint
./gradlew :app:lintDebug
```

### Automated GitHub Actions Releases

- Every push and pull request runs `:app:testDebugUnitTest` and builds a debug APK artifact.
- Pushing a `v*` tag (e.g. `git tag v1.0.0-beta.1 && git push origin v1.0.0-beta.1`) automatically creates a **GitHub Release** and attaches the compiled APK.
- If `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` repository secrets are configured, the workflow signs a release APK; otherwise it attaches an Open Beta debug-signed APK automatically.

---

## Licensing & Scope (`LICENSE`)

- **Application Source Code**: Licensed under **GNU Affero General Public License v3.0 (AGPLv3)** — `Copyright 2026 Savage Builder Contributors`.
- **Savage Worlds Rules, Terminology, Mechanics & Graphics**: **NOT** covered by AGPLv3. All system references, catalog data/translations, and the official *Savage Worlds Fan* emblem remain the property of **Pinnacle Entertainment Group** (`www.peginc.com`) and are distributed strictly free of charge ($0, non-commercial) under the Pinnacle Fan Product License. See [`LICENSE`](LICENSE) for full boundary terms.
