# Changelog / Журнал изменений

All notable changes to Savage Builder are documented in this file.
Every version entry provides `### English` and `### Русский` sections consumed directly by GitHub Actions release notes.

<!--
Template for future releases:

## [X.Y.Z] - YYYY-MM-DD (or ## [X.Y.Z-develop] - YYYY-MM-DD)

### English
- Describe added, changed, or fixed features.

### Русский
- Опишите добавленные, изменённые или исправленные возможности.
-->

## [1.0.5-develop] - 2026-12-22

### English
- **Six-Tab Character Sheet Layout:** Split the Character screen into dedicated **Character**, **Inventory**, **Notes**, and **Allies** (coming soon) tabs alongside **Combat** and **Powers**, in order: Character, Inventory, Combat, Powers, Notes, Allies.
- **Expanding Icon-Only Tab Bar:** Inactive tabs display icons only with accessible `≥ 48.dp` touch targets, while the active tab smoothly expands to show both icon and full label; scrolls cleanly on narrow screens and large font scales.
- **Character, Inventory, Notes & Allies Screens:** Split Attributes and Skills into separate cards on Character; moved Purse and all containers to Inventory; upgraded Notes to a full-height Markdown viewer with live checkbox toggling and tap-to-edit; added a clean Art Deco placeholder for Allies.
- **Art Deco Tab Icons & Tab Rename:** Added custom vector icons for Combat (crossed swords), Powers (magic wand), and Inventory (twin-clasp purse), and renamed the Russian Powers tab from «Мистические Силы» to «Силы».
- **Modern Android Compatibility Polish:** Synced status and navigation bar icon contrast with the in-app Dark/Light theme override, applied `safeDrawing` cutout insets to the character sheet screen, and constrained Notes width on tablets and foldables for better readability.

### Русский
- **Шесть вкладок листа персонажа:** экран «Персонаж» разделён на отдельные разделы **Персонаж**, **Инвентарь**, **Заметки** и **Союзники** (скоро в обновлениях) в дополнение к **Бой** и **Силы**. Порядок вкладок: Персонаж, Инвентарь, Бой, Силы, Заметки, Союзники.
- **Компактная расширяемая панель вкладок:** неактивные вкладки отображаются только иконками (зона нажатия `≥ 48.dp`), а активная плавно раскрывается с полным названием; панель удобно прокручивается на узких экранах и при крупном шрифте.
- **Экраны Персонаж, Инвентарь, Заметки и Союзники:** Характеристики и Навыки вынесены в отдельные карточки; Кошелёк и все контейнеры перенесены в Инвентарь; Заметки открываются на весь экран с живыми чекбоксами и переходом в редактор по тапу; добавлена заглушка в стиле Art Deco для вкладки «Союзники».
- **Иконки в стиле Art Deco и переименование вкладки:** добавлены векторные иконки для вкладок «Бой» (скрещённые мечи), «Силы» (волшебная палочка) и «Инвентарь» (ридикюль с двойной застёжкой), а вкладка «Мистические Силы» переименована в «Силы».
- **Совместимость с современным Android:** синхронизирован контраст иконок системных панелей при ручном переключении тёмной/светлой темы, добавлены отступы `safeDrawing` для вырезов экрана на листе персонажа и ограничена максимальная ширина текста заметок на планшетах и складных устройствах.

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
