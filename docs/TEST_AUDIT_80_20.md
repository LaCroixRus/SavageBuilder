# Объективный аудит тестов 80/20 (`app/src/test`)

Дата снимка: **2026-12-30**
Конфигурация CI: `.github/workflows/android-ci-release.yml` (двухэтапный прогон: **Stage 1 — Critical 20% Smoke**, **Stage 2 — Remaining 80%**).

---

## 1. Методика и заранее заданные критерии

До ранжирования наборов зафиксированы 4 критерия оценки:

1. **Цена сбоя (0–3):** потеря пользовательских данных, битые сохранения, несовместимость схем JSON, неверный SHA-256 при обновлении APK, поломка математики SWADE или нерабочий каталог.
2. **Глубина реальной интеграции (0–2):** прогон через реальные сериализаторы, репозитории, калькуляторы и экраны Compose против проверки констант или параметров по умолчанию.
3. **Уникальность покрытия (0–2):** отсутствие прямого пересечения с более полными наборами.
4. **Чистота сигнала (0–2):** отсутствие `@Ignore`, подавленных исключений, тавтологий и тривиальных заглушек.

Примечание по подсчёту проверок: использовался воспроизводимый regex по `assert*` / `fail(...)` / Compose `onNode*` / `assertIsDisplayed|DoesNotExist|...` (поэтому цифры отражают плотность явных проверок и могут незначительно отличаться от подсчёта только `org.junit.Assert.*`).

---

## 2. Проверенные факты и опровергнутые гипотезы

- **Объём тестовой базы:** **44** файла, **295** `@Test`-методов *(было 41 файл: монолит `ComposeUiCujTest.kt` разбит на 4 логических набора + общий базовый класс `ComposeUiCujTestSupport.kt`, исключённый из discovery `*Test.kt`)*.
- **Типы раннеров (по факту кода на диске):**
  - **9** чистых JVM-наборов (без Robolectric);
  - **24** Robolectric-набора (модель/данные/репозитории/каталог, включая `IdentityAndAncestryAndAcknowledgementsTest` без `createComposeRule`);
  - **11** Compose UI Robolectric-наборов (`createComposeRule`, включая 4 выделенных `*UiCujTest`).
- **Устранение дрейфа SDK:** ранее 2 файла (`Phase1SecurityAndReliabilityTest`, `DataDrivenRulesParityTest`) оставались на `@Config(sdk = [34])`. После аудита оба переведены на **`@Config(sdk = [36])`** — теперь все **35** Robolectric-наборов используют единый `sdk = [36]`.
- **Гипотеза «часть тестов написана, чтобы всегда быть зелёной» — опровергнута по коду:**
  - `@Ignore`: **0**
  - `assertTrue(true)` / `assertFalse(false)` / `assertEquals(x, x)`: **0**
  - `@Test(expected = ...)`: **0**
  - Тестов с `0` проверок (при корректном разборе `runTest`/`runBlocking`): **0**
  - Все `4` блока `catch` в тестах (`AppUpdateLogicTest`, `EncodingAndLocalizationParityTest`, `TraitSnapshotsTest` ×2) либо проверяют ожидаемое исключение безопасности/отмены, либо пробрасывают `AssertionError`.
- **Ограничение данных по времени выполнения (прямое указание):**
  - Локально измерены **10** наборов (все **8** из Stage 1 + `Phase1SecurityAndReliabilityTest` и `DataDrivenRulesParityTest`), суммарное время **Stage 1 = 14.474 с** (`AppUpdateLogicTest` доминирует с `11.774 с`, остальные 7 вместе — `2.700 с`).
  - Точное время остальных **34** наборов (включая 4 разделённых Compose UI-набора `*UiCujTest`) будет собрано автоматически в GitHub Actions Step Summary (`Per-suite timings (sorted slowest first)`) после следующего прогона CI.

---

## 3. Разделение 80/20

### Stage 1 — Критическое ядро (8 из 44 файлов = 18.2%, 64 теста, измерено 14.474 с)

Запускается первым в CI с политикой `fail-fast`: если упало ядро, Stage 2 не тратит время.

| Набор тестов | Раннер | Тестов | Проверок | Измеренное время | Зачем жизненно важен |
| :--- | :---: | ---: | ---: | ---: | :--- |
| `SwadeCalculatorTest` | JVM | 17 | 162 | `0.206s` | Базовая математика SWADE: бюджеты, характеристики, конфликты, перегрузка, раны, производные статы |
| `LocalCharacterRepositoryTest` | Robolectric (36) | 10 | 49 | `1.037s` | Сохранение, чтение, защита от битых файлов, импорт/экспорт, папки |
| `SchemaVersionTest` | Robolectric (36) | 3 | 33 | `0.173s` | Обратная совместимость старых JSON и последовательные миграции |
| `FullCharacterSnapshotTest` | Robolectric (36) | 5 | 55 | `0.300s` | Встроенные снимки героя и союзников (включая силы/снаряжение), бейджи, конфликты |
| `TraitSnapshotsTest` | Robolectric (36) | 12 | 98 | `0.587s` | DoS-защита парсера снимков, diff-анализ, извлечение модулей и ремап ID |
| `AppUpdateLogicTest` | Robolectric (36) | 11 | 86 | `11.774s` | Контракт SHA-256 с CI (включая единое имя `SavageBuilder.v.X.Y.Z.apk` и legacy `SavageBuilderDebug`), каналы, троттлинг, rate-limit |
| `SwadeCatalogIntegrityTest` | Robolectric (36) | 4 | 105 | `0.228s` | Целостность JSON-каталогов, уникальность ID, валидность формул урона и ссылок *(см. замечание о жёстких числах ниже)* |
| `SwadeCatalogRecoveryTest` | Robolectric (36) | 2 | 9 | `0.169s` | Восстановление каталога после временного сбоя чтения |

### Stage 2 — Оставшиеся 80% (36 из 44 файлов = 81.8%, 231 тест)

В CI формируются динамически (вычитанием 8 классов Stage 1 из всех `app/src/test/java/**/*Test.kt`), поэтому новые тестовые файлы автоматически попадают в Stage 2 без ручной правки YAML.

#### Нижние 20% от оставшихся 80% (7 из 36 файлов = 19.4%, 31 тест — кандидаты на пересмотр/консолидацию)

| Набор тестов | Раннер | Тестов | Проверок | Объективная причина низкого приоритета |
| :--- | :---: | ---: | ---: | :--- |
| `Phase1SecurityAndReliabilityTest` | Robolectric (36) | 2 | 2 | 1 тест проверяет константу `50..250 МБ`; второй (URL-схемы) стоит перенести в `AppUpdateLogicTest` и убрать отдельный файл |
| `DataDrivenRulesParityTest` | Robolectric (36) | 4 | 25 | Заметное пересечение с `SwadeCalculatorTest`, `SwadeCatalogIntegrityTest` и `SwadeShotgunRulesTest` |
| `IdentityAndAncestryAndAcknowledgementsTest` | Robolectric (36) | 3 | 27 | Низкая цена сбоя, содержит проверку отсутствия уже удалённого экрана `acknowledgements_dialog` |
| `MarkdownLivePreviewTransformationTest` | JVM | 4 | 25 | Узкий визуальный трансформер предпросмотра; сбой не угрожает данным или правилам |
| `NotesAndPortraitBugfixTest` | Compose UI (36) | 5 | 57 | Точечные фиксы прошлого этапа, пересекаются с `PortraitAndViewModelTest` и `NotesMarkdownCodecTest` |
| `SwadeAuditRegressionTest` | JVM | 5 | 55 | Смешанный архив разовых правок (транслитерация ID, зоны брони), логичнее разнести по профильным тестам |
| `SwadeAllyAuditTest` | Robolectric (36) | 8 | 28 | Низкая плотность проверок (`3.5` A/T по этому regex), частичное пересечение с `SwadeAllyTest` и `AllyQuickStatusAndPagerTest` |

Дополнительно отмечен один тривиальный метод в полезном UI-наборе:
- `UpdateAndDataFolderUiTest.apkVerificationFailed_defaultsCanSaveForManualReinstallToFalse` — проверяет значение параметра по умолчанию в Kotlin data-классе.

---

## 4. Реальные риски и шероховатости для будущих правок

1. **Хрупкие жёсткие количества в `SwadeCatalogIntegrityTest`:** наряду с критически важными инвариантами тест проверяет точное число сущностей базового каталога и будет падать при любом штатном добавлении нового предмета/черты в JSON.
2. **Контракт `AppUpdateLogicTest.sha256Extractor_matchesCiReleaseBodyContract`:** обновлён, чтобы проверять **и** новое единое имя подписанной предварительной сборки (`SavageBuilder.v.1.1.1.apk`), **и** совместимость со старым форматом `SavageBuilderDebug.v.1.0.6.apk` для исторических релизов.
3. **Кандидат на повышение в Stage 1:** после получения полных CI-таймингов первым кандидатом является `SwadeInventoryTest` (23 теста, 201 проверка — крупнейший модельный набор).

---

## 5. Полная таблица всех 41 тестовых файлов (проверено по диску)

| № | Файл | Раннер | SDK | Тестов | Проверок | Строк | `@Ignore` | Время |
| ---: | :--- | :---: | :---: | ---: | ---: | ---: | ---: | ---: |
| 1 | `AllyQuickStatusAndPagerTest` | Robolectric | 36 | 4 | 29 | 159 | 0 | — |
| 2 | `AncestrySnapshotTest` | Robolectric | 36 | 6 | 63 | 386 | 0 | — |
| 3 | `AppUpdateLogicTest` *(Stage 1)* | Robolectric | 36 | 11 | 86 | 517 | 0 | `11.774s` |
| 4 | `BuilderUiCujTest` | Compose UI | 36 | 8 | 157 | 562 | 0 | — |
| 5 | `CharacterSheetSixTabsTest` | Compose UI | 36 | 8 | 74 | 374 | 0 | — |
| 6 | `CharacterSheetUiCujTest` | Compose UI | 36 | 8 | 225 | 653 | 0 | — |
| 7 | `CombatAndShopsUiCujTest` | Compose UI | 36 | 7 | 309 | 843 | 0 | — |
| 8 | `RosterUiCujTest` | Compose UI | 36 | 8 | 247 | 578 | 0 | — |
| 9 | `CustomModuleTest` | Robolectric | 36 | 7 | 117 | 562 | 0 | — |
| 10 | `CustomTraitModuleBuilderTest` | JVM | - | 5 | 107 | 357 | 0 | — |
| 11 | `DataDrivenRulesParityTest` | Robolectric | 36 | 4 | 25 | 122 | 0 | `0.197s` |
| 12 | `DiceAndWeaponVisualsTest` | Compose UI | 36 | 4 | 56 | 227 | 0 | — |
| 13 | `EncodingAndLocalizationParityTest` | JVM | - | 2 | 4 | 69 | 0 | — |
| 14 | `ExternalDataFolderSyncEngineTest` | Robolectric | 36 | 11 | 76 | 399 | 0 | — |
| 15 | `FullCharacterSnapshotTest` *(Stage 1)* | Robolectric | 36 | 5 | 55 | 540 | 0 | `0.300s` |
| 16 | `IdentityAndAncestryAndAcknowledgementsTest` | Robolectric | 36 | 3 | 27 | 111 | 0 | — |
| 17 | `LocalCharacterRepositoryTest` *(Stage 1)* | Robolectric | 36 | 10 | 49 | 325 | 0 | `1.037s` |
| 18 | `LocalizationModuleTest` | Robolectric | 36 | 5 | 93 | 356 | 0 | — |
| 19 | `MarkdownLivePreviewTransformationTest` | JVM | - | 4 | 25 | 144 | 0 | — |
| 20 | `NotesAndPortraitBugfixTest` | Compose UI | 36 | 5 | 57 | 221 | 0 | — |
| 21 | `NotesMarkdownCodecTest` | JVM | - | 16 | 74 | 245 | 0 | — |
| 22 | `Phase1SecurityAndReliabilityTest` | Robolectric | 36 | 2 | 2 | 36 | 0 | `0.103s` |
| 23 | `PortraitAndViewModelTest` | Robolectric | 36 | 5 | 48 | 334 | 0 | — |
| 24 | `RaceConstructorTest` | JVM | - | 4 | 70 | 398 | 0 | — |
| 25 | `RollHistoryTest` | Robolectric | 36 | 2 | 10 | 218 | 0 | — |
| 26 | `RollHistoryUiTest` | Compose UI | 36 | 1 | 33 | 164 | 0 | — |
| 27 | `SchemaVersionTest` *(Stage 1)* | Robolectric | 36 | 3 | 33 | 152 | 0 | `0.173s` |
| 28 | `SwadeAdvancementEngineTest` | JVM | - | 6 | 46 | 260 | 0 | — |
| 29 | `SwadeAllyAuditTest` | Robolectric | 36 | 8 | 28 | 396 | 0 | — |
| 30 | `SwadeAllyTest` | Robolectric | 36 | 17 | 144 | 520 | 0 | — |
| 31 | `SwadeAuditRegressionTest` | JVM | - | 5 | 55 | 297 | 0 | — |
| 32 | `SwadeCalculatorTest` *(Stage 1)* | JVM | - | 17 | 162 | 631 | 0 | `0.206s` |
| 33 | `SwadeCatalogIntegrityTest` *(Stage 1)* | Robolectric | 36 | 4 | 105 | 329 | 0 | `0.228s` |
| 34 | `SwadeCatalogRecoveryTest` *(Stage 1)* | Robolectric | 36 | 2 | 9 | 76 | 0 | `0.169s` |
| 35 | `SwadeGearConstructorAndModifierTest` | JVM | - | 4 | 74 | 329 | 0 | — |
| 36 | `SwadeGearRequirementsTest` | Robolectric | 36 | 3 | 25 | 99 | 0 | — |
| 37 | `SwadeHandRulesTest` | Robolectric | 36 | 6 | 66 | 396 | 0 | — |
| 38 | `SwadeInventoryTest` | Robolectric | 36 | 23 | 201 | 1361 | 0 | — |
| 39 | `SwadeJsonWriterAndKeysTest` | JVM | - | 4 | 58 | 280 | 0 | — |
| 40 | `SwadeMagicRulesTest` | Robolectric | 36 | 3 | 50 | 244 | 0 | — |
| 41 | `SwadeShotgunRulesTest` | Robolectric | 36 | 10 | 83 | 409 | 0 | — |
| 42 | `TrademarkWeaponTest` | Compose UI | 36 | 6 | 26 | 246 | 0 | — |
| 43 | `TraitSnapshotsTest` *(Stage 1)* | Robolectric | 36 | 12 | 98 | 695 | 0 | `0.587s` |
| 44 | `UpdateAndDataFolderUiTest` | Compose UI | 36 | 7 | 34 | 232 | 0 | — |
| **Итого** | **44 файла** *(+ `ComposeUiCujTestSupport.kt`)* | **9 JVM / 24 Robo / 11 UI** | **36** | **295** | — | — | **0** | **Stage 1: 14.474s** |

*(Примечание: `—` означает отсутствие актуального локального XML-отчёта для этого класса; полная сортированная таблица длительностей будет публиковаться в GitHub Actions Step Summary на каждом прогоне.)*
