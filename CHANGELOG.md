# Changelog / Журнал изменений

All notable changes to Savage Builder are documented in this file.
Every version entry provides `### English` and `### Русский` sections consumed directly by GitHub Actions release notes.

<!--
Template for future releases:

## [X.Y.Z] - YYYY-MM-DD

### English
- Describe added, changed, or fixed features.

### Русский
- Опишите добавленные, изменённые или исправленные возможности.
-->

## [1.1.0] - 2026-12-25

### English
- **First-Launch External Data Folder (`SavageBuilder` via SAF):** On first launch, the app now prompts you to choose a folder on your device (or automatically create `SavageBuilder/` inside a selected directory) where custom modules, characters, portraits, folders, and verified update APKs are stored. You can skip this step and connect or change the folder anytime in Settings. Includes a conflict resolution dialog when both local and external data exist.
- **Human-Readable Folder Sync:** Characters and custom modules in the connected folder are saved under their actual names in their original language and letter case (e.g., `Артём Волков.json`, `Deadlands Weird West.json`) instead of UUIDs, with ID-based matching, collision suffixes, rename cleanup, legacy UUID migration, and hardened coroutine/SAF error handling.
- **Embedded Content Snapshots:** Exported characters now embed read-only snapshots of custom ancestries, skills, hindrances, and edges so sheets stay accurate without the original module installed. Added a unified import conflict dialog, one-tap extraction into custom modules, bounded pre-parse JSON validation, and atomic file writes.
- **Six-Tab Character Sheet & Live Notes Editor:** Reorganized the character sheet into **Character**, **Inventory**, **Combat**, **Powers**, **Notes**, and **Allies** (coming soon) with an expanding Art Deco icon-only tab bar, split Attributes/Skills cards, moved Purse/containers to Inventory, upgraded Notes to a full-height Markdown viewer/editor with live checkboxes, and renamed the Russian **Spirit** attribute to «Характер» («Хар»).
- **Reliable & Faster Auto-Updates:** Added a Settings toggle for unstable (`pre-release`) builds alongside stable releases, automatic saving of verified APKs for manual reinstall on signing-key mismatch (data folder first, with **Downloads** fallback), an explicit `REPO_NOT_FOUND` message when GitHub returns `404` on the releases list (clearing stale cached metadata), protection against overwriting active download/install dialogs, instant HTTP cancellation when switching channels, a `5 MiB` API response cap, HTTP-date `Retry-After` parsing, `ETag` caching to preserve GitHub rate limits, `64 KB` download/SHA-256 buffers, and background I/O cleanup.
- **Performance, Security & Repository Cleanup:** Moved rule tables into JSON assets, converted large drawables to resized WebP (−93.4% disk size), removed unsafe `!!` assertions, enforced `http`/`https` link validation and fail-closed signature checks, centralized theme colors, respected the in-app locale for dates/file sizes, enforced `48dp` minimum touch targets, overhauled CI/CD for bilingual release notes and clean failure reports, and removed unused `CONTRIBUTING.md` and `.env.example`.

### Русский
- **Выбор папки данных при первом запуске (`SavageBuilder` через SAF):** при первом запуске приложение теперь предлагает выбрать папку на устройстве (или автоматически создать `SavageBuilder/` внутри выбранной директории), в которой будут храниться пользовательские модули, персонажи, портреты, папки и проверенные APK обновлений. Этот шаг можно пропустить и подключить или сменить папку позже в настройках. При наличии локальных и внешних данных открывается диалог выбора разрешения конфликта.
- **Читаемые имена файлов в синхронизации:** персонажи и пользовательские модули во внешней папке сохраняются под своими реальными именами и названиями на исходном языке с сохранением регистра (например, `Артём Волков.json`, `Deadlands Weird West.json`) вместо UUID — с сопоставлением по ID, суффиксами при совпадении имён, очисткой при переименовании, автомиграцией старых UUID-файлов и усиленной обработкой ошибок SAF и корутин.
- **Встроенные снимки контента:** при экспорте персонажа в файл встраиваются снимки пользовательских рас, навыков, изъянов и черт (только для чтения), чтобы лист корректно открывался даже без исходного модуля. Добавлены единый диалог разрешения конфликтов при импорте, сохранение в пользовательские модули, предварительная проверка лимитов JSON и атомарная запись файлов.
- **Лист персонажа на шесть вкладок и живые заметки:** лист разделён на вкладки **Персонаж**, **Инвентарь**, **Бой**, **Силы**, **Заметки** и **Союзники** (скоро в обновлениях) с компактной расширяемой панелью иконок в стиле Art Deco; Характеристики и Навыки вынесены в отдельные карточки, Кошелёк и контейнеры перенесены в Инвентарь, Заметки получили полноэкранный редактор и живые чекбоксы Markdown, а характеристика «Дух» переименована в «Характер» («Хар»).
- **Надёжная и быстрая система обновлений:** добавлен переключатель нестабильных (`pre-release`) версий в настройках, автоматическое сохранение проверенного APK при несовпадении ключа подписи (в папку данных или в «Загрузки» перед удалением старой версии), честное сообщение о недоступности репозитория при `404` на списке релизов (со сбросом устаревшего кэша), защита активных окон загрузки и установки от перезаписи, мгновенная отмена запросов при смене канала, лимит ответа API `5 МБ`, поддержка `Retry-After` в формате даты HTTP, сохранение `ETag` для экономии лимита GitHub, буферы `64 КБ` для скачивания и SHA-256 и перенос файловых операций в фоновый поток.
- **Производительность, безопасность и очистка проекта:** таблицы правил перенесены в JSON-ассеты, крупные изображения переведены в WebP (−93,4% на диске), удалены небезопасные `!!`, добавлена проверка схем `http`/`https` и строгий отказ при пустых сертификатах, цвета вынесены в единую тему, даты и размеры файлов учитывают язык приложения, закреплены зоны нажатия не ниже `48dp`, переработан CI/CD с двуязычными заметками и отчётами о тестах, удалены лишние `CONTRIBUTING.md` и `.env.example`.

## [1.0.9] - 2026-12-24

### English
- **Human-Readable Sync Filenames:** Characters and custom modules in the external sync folder are now saved using their actual names in their original language and letter case (e.g., `Артём Волков.json`, `Deadlands Weird West.json`) instead of opaque UUID filenames. Internal storage remains ID-keyed, while sync matches files by JSON ID, deterministically disambiguates duplicate names with a short ID suffix, cleans up old filenames on rename, and migrates legacy UUID files automatically.
- **Sync & Coroutine Reliability:** Fixed module `importedAt` timestamp extraction to read the actual `module` JSON header (with `metadata` fallback), prevented `pullAll(..., replaceLocalExtras = true)` from deleting local files when an external read fails, deduplicated SAF document writes with empty-file cleanup and query error guards, and switched suspend operations in folder sync and APK export to `runCancellableCatching`.
- **Theme, UI & Repository Cleanup:** Moved remaining hardcoded colors from roster cards and the dice overlay into centralized theme tokens (`Color.kt`), respected the active in-app locale for update timestamps and file sizes, enforced a `48dp` minimum height on the Settings **Done** button, removed unused `CONTRIBUTING.md`, and fixed a grammar typo in `README.md`.

### Русский
- **Читаемые имена файлов в папке синхронизации:** персонажи и пользовательские модули во внешней папке теперь сохраняются под своими реальными именами и названиями на исходном языке с сохранением регистра (например, `Артём Волков.json`, `Deadlands Weird West.json`) вместо UUID. Внутреннее хранилище остаётся привязанным к ID, а синхронизация сопоставляет файлы по ID внутри JSON, добавляет короткий суффикс при совпадении имён, удаляет старый файл при переименовании и автоматически переносит старые UUID-файлы.
- **Надёжность синхронизации и корутин:** исправлено чтение метки времени `importedAt` у модулей из фактического блока `module` (с резервным чтением `metadata`), добавлена защита от удаления локальных файлов в режиме полной замены при ошибке чтения внешнего файла, объединена и защищена запись документов SAF (с очисткой пустого файла и проверкой ошибок запроса), а асинхронные операции папки и сохранения APK переведены на `runCancellableCatching`.
- **Тема, интерфейс и очистка репозитория:** оставшиеся захардкоженные цвета из карточек ростера и оверлея броска кубиков вынесены в централизованную палитру (`Color.kt`), даты и размеры файлов в диалогах обновлений и настроек учитывают выбранный в приложении язык, для кнопки «Готово» в настройках закреплена высота нажатия не ниже `48dp`, удалён неиспользуемый `CONTRIBUTING.md`, исправлена опечатка в `README.md`.

## [1.0.8] - 2026-12-24

### English
- **Pre-release Update Channel:** Added a Settings toggle to receive unstable (`pre-release`) builds alongside stable releases, picking the newest version by SemVer, clearing cached release data on channel switch, and prompting an immediate manual check. Pre-release update dialogs display an explicit warning badge.
- **External Data Folder (`SavageBuilder` via SAF):** Added first-launch onboarding and Settings controls to connect a user-selected folder (or create `SavageBuilder/` inside a chosen parent folder) with automatic sync for characters, portraits, folders, and custom modules, plus a conflict resolution dialog when both local and external data exist.
- **Manual Reinstall APK Export:** When an update passes integrity, package, version, and certificate checks but cannot install in place due to a different signing key, the app now saves the verified APK to `<dataFolder>/updates/` (removing old APKs only after the new write completes) with a fallback save to **Downloads** (`MediaStore.Downloads` on Android 10+, `CreateDocument` on Android 7–9). An **Uninstall current app** action appears only after the APK is confirmed saved.
- **Reliability & Audit Fixes:** Initialized update-channel state from persisted settings even when auto-update is disabled, guarded async manual-reinstall UI updates against stale dialog state, cleaned up newly created empty SAF documents on write failure, returned exact saved display names from `MediaStore.Downloads` and `CreateDocument`, counted file read errors during folder merges, and kept feedback toasts in sync with the live pre-release toggle.

### Русский
- **Канал нестабильных обновлений:** в настройках добавлен переключатель получения нестабильных (`pre-release`) сборок наравне со стабильными — выбирается новейшая версия по SemVer, при переключении кэш сбрасывается и предлагается ручная проверка, а в окне обновления выводится предупреждающая метка.
- **Внешняя папка данных (`SavageBuilder` через SAF):** добавлены диалог первого запуска и управление в настройках для подключения пользовательской папки (или автоматического создания `SavageBuilder/` внутри выбранной директории) с синхронизацией персонажей, портретов, папок и пользовательских модулей, а также диалогом выбора при конфликте данных.
- **Сохранение APK при ручной переустановке:** если проверенное обновление не может установиться поверх из-за другого ключа подписи, APK автоматически сохраняется в `<папка данных>/updates/` (старые APK удаляются только после успешной записи нового), а при отсутствии папки или ошибке записи доступна кнопка сохранения в «Загрузки» (`MediaStore.Downloads` на Android 10+, `CreateDocument` на Android 7–9). Кнопка **«Удалить текущую версию»** появляется только после подтверждённого сохранения файла.
- **Исправления по итогам аудита:** состояние канала обновлений теперь считывается из настроек даже при выключенной автопроверке, добавлена защита асинхронных обновлений диалога от устаревшего состояния, пустые новые документы SAF удаляются при ошибке записи, в баннере отображается фактическое имя сохранённого файла из `MediaStore.Downloads` / `CreateDocument`, ошибки чтения учитываются при слиянии папок, а всплывающие уведомления всегда учитывают актуальный переключатель канала.

## [1.0.7] - 2026-12-24

### English
- **Reliability & Security:** Removed unsafe non-null (`!!`) assertions across UI and rule layers, added `http`/`https` scheme validation for external links, bounded APK download size and timeouts, made signature verification fail-closed on empty certificates, preserved coroutine cancellation during catalog loading, and added stable `LazyRow` keys in shop dialogs.
- **Data-Driven Rules:** Moved ammunition compatibility lists, ammo pack sizes, hindrance static modifiers and conflict sets, and ancestry running-die modifiers from Kotlin code into JSON assets for cleaner separation between rules and data.
- **Memory & APK Size:** Converted four large raster drawables to resized WebP assets (-93.4% disk size), removed unused string resources, and preallocated calculator die-step arrays.
- **Architecture & Maintainability:** Split the largest screens, dialogs, serializers, and rule engines into smaller focused modules, consolidated fragmented local UI state inside dialogs and the character sheet, and added regression tests for security, encoding/localization parity, and data-driven rules.

### Русский
- **Надёжность и безопасность:** убраны небезопасные проверки `!!` во всех слоях интерфейса и правил, добавлена проверка схемы `http`/`https` для внешних ссылок, ограничены размер и таймауты загрузки APK, усилена проверка подписи (отказ при пустых сертификатах), сохранена корректная отмена корутин при загрузке каталога и добавлены стабильные ключи списков в диалогах магазинов.
- **Данные правил в JSON:** совместимость боеприпасов, размеры пачек, статические эффекты и конфликты изъянов, а также модификаторы кубика бега рас перенесены из кода в JSON-ассеты для чёткого разделения данных и логики правил.
- **Память и размер APK:** 4 крупных растровых изображения переведены в оптимизированный WebP (−93,4% на диске), удалены неиспользуемые строковые ресурсы, заранее выделен массив ступеней кубиков в калькуляторе.
- **Архитектура и поддержка:** самые крупные экраны, диалоги, сериализаторы и движки правил разделены на компактные модули, разрозненное локальное состояние диалогов и листа персонажа объединено в отдельные классы, добавлены тесты безопасности, кодировки/паритета локализации и JSON-правил.

## [1.0.6] - 2026-12-23

### English
- **Attribute Rename (RU):** Renamed the **Spirit** attribute from «Дух» to «Характер» (short: «Хар») across creation, character cards, character sheet, edges, powers, and module templates, without changing supernatural spirit/ghost references.
- **Builder Fixes:** Removed the non-functional **Abilities** («Особенности») button from Ancestry selection and highlighted the **Ancestry** («Раса») step chip as complete only after entering a character name.
- **Notes & Copy Cleanup:** Simplified the Notes page header to show only the edit pencil icon; trimmed «Введите заметки…» / «Write notes…» from the editor placeholder; removed «(бросок)» / «(tap to roll)» from Attributes and Skills; removed the purse hold-to-edit hint; updated worn-items subtitle, search placeholder («I need a hero...» / «Ищем героя...»), settings dice animation text (without Art Deco wording), module prompt tab («Промпт»), and About text.
- **CI/CD Reliability:** Removed `-develop` from release version and tag names (kept as a commit-message channel marker only), captured full Gradle output on compile/test failures into `.github/workflows/test-reports/latest-failure-report.md`, added pre-release/stable tag collision checks and XML failure guards, and raised the test task timeout to 10 minutes.

### Русский
- **Переименование характеристики:** характеристика «Дух» заменена на «Характер» (сокращённо «Хар») при создании, на карточках, в листе персонажа, чертах, силах и шаблонах модулей (упоминания духов/призраков не затронуты).
- **Правки конструктора персонажа:** из выбора расы убрана кнопка «Особенности», а верхняя вкладка «Раса» теперь подсвечивается зелёным только после ввода имени.
- **Заметки и тексты интерфейса:** на экране заметок убраны заголовок, подсказка и разделитель — оставлена только иконка карандаша; из подсказки редактора убрано «Введите заметки…»; убраны «(бросок)» из «Характеристик» и «Навыков» и подсказка у кошелька; обновлены подпись надетых вещей, поиск («Ищем героя...» / «I need a hero...»), описание анимации броска в настройках (без упоминания арт-деко), вкладка модулей («Промпт») и описание «О приложении».
- **Надёжность CI/CD:** суффикс `-develop` убран из самой версии и тега (работает только в сообщении коммита), при ошибках компиляции и тестов сохраняется подробный отчёт с логом Gradle в `.github/workflows/test-reports/latest-failure-report.md`, добавлены проверка конфликта pre-release/stable тегов и защита от пропуска ошибок XML, увеличен таймаут тестов до 10 минут.

## [1.0.5] - 2026-12-22

### English
- **Six-Tab Character Sheet Layout:** Split the Character screen into dedicated **Character**, **Inventory**, **Notes**, and **Allies** (coming soon) tabs alongside **Combat** and **Powers**, in order: Character, Inventory, Combat, Powers, Notes, Allies.
- **Expanding Icon-Only Tab Bar:** Inactive tabs display icons only with accessible `≥ 48.dp` touch targets, while the active tab smoothly expands to show both icon and full label; scrolls cleanly on narrow screens and large font scales.
- **Character, Inventory, Notes & Allies Screens:** Split Attributes and Skills into separate cards on Character; moved Purse and all containers to Inventory; upgraded Notes to a full-height Markdown viewer with live checkbox toggling, tap-to-edit, and a clean header showing only the edit pencil icon; added a clean Art Deco placeholder for Allies.
- **Art Deco Tab Icons & Copy Polish:** Added custom vector icons for Combat (crossed swords), Powers (magic wand), and Inventory (twin-clasp purse); renamed Russian **Powers** tab to «Силы» and **Spirit** attribute to «Характер» («Хар»); updated search placeholder («I need a hero...» / «Ищем героя...»), worn items hint, notes editor placeholder, settings dice roll description, modules prompt tab, and About text.
- **Builder Fixes:** Removed the non-functional **Abilities** («Особенности») button from Ancestry selection and highlighted the **Ancestry** («Раса») step chip as complete only after a character name is entered.
- **Modern Android & CI/CD Improvements:** Synced status/navigation bar icon contrast with the in-app Dark/Light theme override, applied `safeDrawing` cutout insets to the character sheet, constrained Notes width on tablets/foldables, removed `-develop` from release version/tag names (kept as a commit-message channel marker only), captured full Gradle logs on CI failures, and saved detailed failure reports into `.github/workflows/test-reports/latest-failure-report.md`.

### Русский
- **Шесть вкладок листа персонажа:** экран «Персонаж» разделён на отдельные разделы **Персонаж**, **Инвентарь**, **Заметки** и **Союзники** (скоро в обновлениях) в дополнение к **Бой** и **Силы**. Порядок вкладок: Персонаж, Инвентарь, Бой, Силы, Заметки, Союзники.
- **Компактная расширяемая панель вкладок:** неактивные вкладки отображаются только иконками (зона нажатия `≥ 48.dp`), а активная плавно раскрывается с полным названием; панель удобно прокручивается на узких экранах и при крупном шрифте.
- **Экраны Персонаж, Инвентарь, Заметки и Союзники:** Характеристики и Навыки вынесены в отдельные карточки; Кошелёк и все контейнеры перенесены в Инвентарь; в Заметках убраны лишний заголовок, подсказка и разделитель — оставлена только иконка карандаша, живые чекбоксы и открытие редактора по тапу; добавлена заглушка для вкладки «Союзники».
- **Иконки в стиле Art Deco и правки текстов:** добавлены векторные иконки для вкладок «Бой» (скрещённые мечи), «Силы» (волшебная палочка) и «Инвентарь» (ридикюль с двойной застёжкой); вкладка «Мистические Силы» переименована в «Силы», характеристика «Дух» — в «Характер» («Хар»); убраны подсказка у кошелька, «(бросок)» и «Введите заметки…»; обновлены поиск («Ищем героя...» / «I need a hero...»), подпись надетых вещей, описание броска в настройках, вкладка модулей («Промпт») и описание «О приложении».
- **Правки конструктора персонажа:** из выбора расы убрана кнопка «Особенности», а верхняя вкладка «Раса» теперь подсвечивается зелёным только после ввода имени.
- **Совместимость с современным Android и CI/CD:** синхронизирован контраст системных панелей с тёмной/светлой темой, добавлены отступы `safeDrawing` для вырезов экрана и ограничена ширина текста заметок на планшетах; убран суффикс `-develop` из самой версии и тега (он используется только в сообщении коммита для определения ветки); при падении тестов в CI сохраняется подробный отчёт с логом Gradle в `.github/workflows/test-reports/latest-failure-report.md`.

## [1.0.4] - 2026-12-22

### English
- **Embedded Ancestry Snapshots:** Exported characters now embed a read-only snapshot of custom ancestries so sheets open accurately even without the original module installed.
- **Embedded Active Trait Snapshots:** Active custom skills, hindrances, and edges are embedded into character exports with per-item snapshot metadata and integrity hashes.
- **Unified Conflict Resolution & Module Saving:** Added a combined import conflict dialog with per-item choices and a dialog to save missing custom traits individually or bundled as one module.
- **JSON Safety & Reliability Fixes:** Added bounded pre-parse JSON validation (`SnapshotJsonGuard`), atomic file writes, strict core-ID rejection, and `org.json` null-coercion protection.
- **Rules & State Consistency Fixes:** Updated skill point calculations, conflict rules, and arcane skill lookups to account for embedded snapshots, with automatic rollback if saving an extracted module fails.
- **UI & Localization Improvements:** Migrated snapshot conflict/bundle dialogs to `LazyColumn` for large lists and localized module import/save messages in English and Russian.
- **CI/CD Overhaul:** Switched release channel detection to the explicit `-develop` marker, stopped committing APKs into git branches, separated `Develop` (pre-releases) and `Production` (stable releases), added bilingual release notes from `CHANGELOG.md`, ignored `README.md`/`LICENSE` changes, and enabled full test failure reports.

### Русский
- **Встроенные снимки рас:** экспортируемые персонажи теперь содержат снимок пользовательской расы в режиме «только чтение», чтобы лист корректно открывался даже без исходного модуля.
- **Встроенные снимки активных черт:** активные пользовательские навыки, изъяны и черты встраиваются в экспорт персонажа с метаданными и контрольными хэшами.
- **Единый диалог конфликтов и сохранения в модуль:** добавлен общий экран разрешения конфликтов при импорте с выбором для каждого элемента и диалог сохранения недостающих черт по отдельности или одним модулем.
- **Безопасность JSON и надёжность записи:** добавлена предварительная проверка лимитов JSON (`SnapshotJsonGuard`), атомарная запись файлов, запрет перезаписи базовых ID и защита от преобразования `null` в строку `"null"` в `org.json`.
- **Исправления правил и состояния:** расчёт очков навыков, проверка конфликтов и определение магических навыков теперь учитывают встроенные снимки; добавлен откат при ошибке сохранения извлечённого модуля.
- **Интерфейс и локализация:** диалоги конфликтов и сохранения переведены на `LazyColumn` для больших списков, добавлена локализация сообщений об импорте и сохранении модулей (RU/EN).
- **Переработка CI/CD:** переход на явный маркер `-develop`, отказ от коммитов APK в ветки git, чёткое разделение `Develop` (pre-release) и `Production` (стабильные релизы), двуязычные заметки из `CHANGELOG.md`, пропуск CI при правках `README.md`/`LICENSE` и детализированные отчёты о тестах.
