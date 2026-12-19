# Savage Builder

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
  Неофициальный фанатский конструктор персонажей и интерактивный лист персонажа для Android под <strong>Savage Worlds Adventure Edition (SWADE)</strong>, созданный на Kotlin и Jetpack Compose (Material 3).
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

## Download APK (Open Beta `1.0.0-beta.1`) / Скачать APK (Открытая бета `1.0.0-beta.1`)

### English

Pre-built Android APKs are published automatically via **GitHub Releases** whenever a version tag (such as `v1.0.0-beta.1`) is pushed:

1. Open the [**Releases**](../../releases) page of this repository.
2. Download the latest `savage-builder-*.apk` asset onto your Android device (`Android 7.0` / API 24 or newer).
3. Allow installation from unknown sources if prompted by Android, then install and launch **Savage Builder**.

> **Open Beta Notice:** Version `1.0.0-beta.1 (Open Beta)` is an active public beta. Please export JSON backups of important characters before updating or testing experimental custom modules.

### Русский

Готовые APK для Android публикуются автоматически через **GitHub Releases** при каждом пуше тега версии (например, `v1.0.0-beta.1`):

1. Откройте страницу [**Releases**](../../releases) этого репозитория.
2. Скачайте последний файл `savage-builder-*.apk` на устройство Android (`Android 7.0` / API 24 или новее).
3. При необходимости разрешите установку из неизвестных источников, затем установите и запустите **Savage Builder**.

> **Примечание об открытой бете:** версия `1.0.0-beta.1 (Open Beta)` — это активная публичная бета. Пожалуйста, экспортируйте JSON-резервные копии важных персонажей перед обновлением или тестированием экспериментальных пользовательских модулей.

---

## Features / Возможности

### English

- **Step-by-Step Character Builder**: Ancestry, Attributes, Hindrances (including point allocation and conflict checks), Skills, Edges, Gear, and Summary Preview.
- **Interactive Character Sheet**: Derived stats (Pace, Parry, Toughness, Armor, Power Points, Bennies), Wounds/Fatigue/Status trackers, Advancement progression ribbon & rollback, and persistent player notes.
- **Combat & Inventory**: Two-hand loadout management, weapon range bands, raise damage, ammo & magazine reloading, worn vs. backpack containers, and custom item/weapon modification.
- **Powers & Grimoire**: Arcane Backgrounds, custom traditions, Power Point management, and combat/utility power casting.
- **Dice Roller & History**: Exploding dice, Wild Die, critical failures, optional fullscreen Art Deco overlay, and per-character roll history.
- **Folders, Portraits & JSON Portability**: Multi-level hero folders, portrait cropping/storage, and full character JSON import/export/share.
- **Custom Rule & Localization Modules**: Import JSON/JSONC content packages, built-in Race & Gear constructors, and pluggable UI/catalog localization (English default + built-in Russian module + template export).

### Русский

- **Пошаговый конструктор персонажа**: происхождение, характеристики, изъяны (включая распределение очков и проверку конфликтов), навыки, черты, снаряжение и предпросмотр сводки.
- **Интерактивный лист персонажа**: производные характеристики (шаг, защита, стойкость, броня, очки силы, фишки), трекеры ранений/усталости/состояний, лента прогресса повышений с откатом и постоянные заметки игрока.
- **Бой и инвентарь**: управление двуручной экипировкой, диапазоны дистанции оружия, урон с подъёмом, перезарядка и магазины, носимые и рюкзачные контейнеры, кастомизация предметов и оружия.
- **Силы и гримуар**: мистические дары, кастомные традиции, управление очками силы и применение сил в бою и вне боя.
- **Броски кубов и история**: взрывающиеся кубы, Wild Die, критические провалы, опциональный полноэкранный оверлей в стиле ар-деко и история бросков по каждому персонажу.
- **Папки, портреты и JSON-переносимость**: многоуровневые папки героев, обрезка и хранение портретов, полный импорт/экспорт/шеринг персонажа в JSON.
- **Пользовательские модули правил и локализации**: импорт контент-пакетов JSON/JSONC, встроенные конструкторы рас и снаряжения, подключаемая локализация UI и каталога (английский по умолчанию + встроенный русский модуль + экспорт шаблонов).

---

## Tech Stack / Технологический стек

### English

- **Language**: Kotlin
- **UI**: Jetpack Compose + Material Design 3 + Navigation Compose
- **Architecture**: MVVM + Coordinators + Local JSON file repositories
- **Testing**: JUnit 4, Kotlin Coroutines Test, Robolectric, Compose UI Test

### Русский

- **Язык**: Kotlin
- **UI**: Jetpack Compose + Material Design 3 + Navigation Compose
- **Архитектура**: MVVM + координаторы + локальные JSON-репозитории
- **Тестирование**: JUnit 4, Kotlin Coroutines Test, Robolectric, Compose UI Test

---

## Build, Test & Release CI / Сборка, тесты и CI-релизы

### English

No external API keys or backend accounts are required — Savage Builder runs 100% locally on device.

```bash
# Run all unit and Robolectric tests
./gradlew :app:testDebugUnitTest

# Build a debug APK (output: app/build/outputs/apk/debug/app-debug.apk)
./gradlew :app:assembleDebug

# Run Android Lint
./gradlew :app:lintDebug
```

**Automated GitHub Actions Releases**

- Every push and pull request runs `:app:testDebugUnitTest` and builds a debug APK artifact.
- Pushing a `v*` tag (e.g. `git tag v1.0.0-beta.1 && git push origin v1.0.0-beta.1`) automatically creates a **GitHub Release** and attaches the compiled APK.
- If `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` repository secrets are configured, the workflow signs a release APK; otherwise it attaches an Open Beta debug-signed APK automatically.

### Русский

Внешние API-ключи и бэкенд-аккаунты не требуются — Savage Builder работает полностью локально на устройстве.

```bash
# Запустить все юнит-тесты и тесты Robolectric
./gradlew :app:testDebugUnitTest

# Собрать debug-APK (результат: app/build/outputs/apk/debug/app-debug.apk)
./gradlew :app:assembleDebug

# Запустить Android Lint
./gradlew :app:lintDebug
```

**Автоматические релизы через GitHub Actions**

- Каждый push и pull request запускает `:app:testDebugUnitTest` и собирает артефакт debug-APK.
- Пуш тега `v*` (например, `git tag v1.0.0-beta.1 && git push origin v1.0.0-beta.1`) автоматически создаёт **GitHub Release** и прикрепляет собранный APK.
- Если настроены секреты репозитория `KEYSTORE_BASE64`, `STORE_PASSWORD` и `KEY_PASSWORD`, workflow подписывает release-APK; иначе автоматически прикрепляется Open Beta APK с debug-подписью.

---

## Licensing & Scope (`LICENSE`) / Лицензирование и область применения (`LICENSE`)

### English

- **Application Source Code**: Licensed under **GNU Affero General Public License v3.0 (AGPLv3)** — `Copyright 2026 Savage Builder Contributors`.
- **Savage Worlds Rules, Terminology, Mechanics & Graphics**: **NOT** covered by AGPLv3. All system references, catalog data/translations, and the official *Savage Worlds Fan* emblem remain the property of **Pinnacle Entertainment Group** (`www.peginc.com`) and are distributed strictly free of charge ($0, non-commercial) under the Pinnacle Fan Product License. See [`LICENSE`](LICENSE) for full boundary terms.

### Русский

- **Исходный код приложения**: лицензирован под **GNU Affero General Public License v3.0 (AGPLv3)** — `Copyright 2026 Savage Builder Contributors`.
- **Правила, терминология, механики и графика Savage Worlds**: **НЕ** покрываются AGPLv3. Все ссылки на систему, данные и переводы каталогов, а также официальная эмблема *Savage Worlds Fan* остаются собственностью **Pinnacle Entertainment Group** (`www.peginc.com`) и распространяются строго бесплатно ($0, некоммерчески) в соответствии с Pinnacle Fan Product License. Полные условия разграничения см. в [`LICENSE`](LICENSE).
