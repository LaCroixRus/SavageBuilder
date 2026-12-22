# Savage Builder — Документация JSON/JSONC-схем (`schemaVersion: 1`)

Документ описывает четыре формата данных, которые Savage Builder экспортирует и принимает при импорте: **персонаж**, **модуль правил**, **пакет локализации** и **дерево папок**.

---

## Политика версионирования (`schemaVersion`)

Во всех четырёх форматах используется целочисленное поле `schemaVersion` в корневом объекте. Текущая версия — **`1`**.

| Случай при импорте | Поведение приложения |
|---|---|
| `schemaVersion` отсутствует или `null` | Трактуется как устаревший формат `v1`, импортируется без предупреждений. |
| `schemaVersion == 1` | Штатный импорт без предупреждений. |
| `schemaVersion < current` (в будущих версиях приложения) | Прогоняется цепочка миграций `vN -> ... -> current`. |
| `schemaVersion > 1` (файл из более новой версии) | Импорт **не блокируется**: данные загружаются с пропуском неизвестных полей, пользователю показывается предупреждение на активном языке (EN/RU). |
| Некорректное значение (не число или `< 1`) | Файл читается как `v1` с предупреждением пользователю. |

Парсер модулей и локализаций (`SwadeJsonParser`) поддерживает **JSONC**: однострочные комментарии `// ...`, блочные комментарии `/* ... */`, висячие запятые (trailing commas) и UTF-8 BOM. Комментарии пропускаются только вне строковых литералов — последовательности `//` и `/* */` внутри строк (например, в URL) сохраняются без изменений.

---

## 1. Персонаж (`.json`)

**Сериализатор:** `CharacterJsonSerializer` (`system: "SWADE"`, `schemaVersion: 1`).
Импорт использует стандартный JSON (`org.json.JSONObject`). При отсутствии `system` допускаются файлы с маркерами SWADE (`attributes`, `agilityDie`, `ancestryId`, `skills`, `name`).

### Корневые поля

| Поле | Тип | Обяз. | Ограничения / по умолчанию |
|---|---|---|---|
| `schemaVersion` | `Int` | нет | По умолчанию `1`. |
| `system` | `String` | нет | `"SWADE"` (также принимается `"Savage Worlds"`). |
| `id` | `String` | нет | При импорте всегда назначается новый UUID. |
| `name` | `String` | нет | До 60 символов. |
| `concept` | `String` | нет | До 80 символов. |
| `background` | `String` | нет | До 1000 символов. |
| `ancestryId` | `String` | нет | ID расы (например, `swade_core:race_human`). |
| `halfElfHeritage` | `String` | нет | `"human"` \| `"elven"`. |
| `ancestrySnapshot` | `Object` | нет | Встроенный снимок пользовательской расы (`ancestry`, `customAbilities[]`, метаданные источника, `contentHash`). Только чтение при отсутствии расы на устройстве; системные `swade_core:*` ID отклоняются. |
| `useEmbeddedAncestrySnapshot` | `Boolean` | нет | Признак того, что для расчётов и отображения используется встроенный снимок расы вместо локальной версии с тем же ID. |
| `traitSnapshots` | `Object` | нет | Встроенные снимки активных пользовательских `skills[]`, `hindrances[]`, `edges[]` (каждая запись: `{ def, sourceModuleId?, sourceModuleName?, sourceBadgeText?, sourceBadgeColorHex?, contentHash }`) и `useEmbeddedIds[]`. |
| `rank` | `String` | нет | `novice`, `seasoned`, `veteran`, `heroic`, `legendary`. |
| `advances` | `Int` | нет | `0..50`. |
| `attributes` | `Object` | нет | `agility`, `smarts`, `spirit`, `strength`, `vigor` (`4, 6, 8, 10, 12, 13, 14`). |
| `skills` | `Map<String, Int>` | нет | Ключ — ID навыка, значение — размер кости. |
| `hindrances` | `String[]` | нет | До 15 записей. |
| `edgeIds` | `String[]` | нет | До 140 записей. |
| `gearIds` | `String[]` | нет | До 60 записей. |
| `powerIds` | `String[]` | нет | До 80 уникальных записей. |
| `hindranceAllocation` | `Object` | нет | `{ "attribute": 0..4, "skill": 0..4, "wealth": 0..4 }`. |
| `tracker` | `Object` | нет | `wounds` (0..5), `fatigue` (0..3), `bennies` (0..10), `shaken`, `distracted`, `vulnerable`, `powerPointsUsed` (-999..999), `notes` (до 1000 символов). |
| `isFinalized` | `Boolean` | нет | Флаг завершённого создания героя. |
| `handsInitialized` | `Boolean` | нет | Флаг первичной экипировки рук. |
| `purseMoney` | `Int` | нет | `>= 0`. |
| `inventoryContainers` | `Object[]` | нет | `{ id, name (<=40), isSystem, placement }`. |
| `inventoryItems` | `Object[]` | нет | `{ uid, catalogGearId?, customName (<=80), category, quantity (1..9999), unitCost, unitWeightKg, containerId, parryBonus, armorBonus, isAmmoNormalized, loadedAmmo?, handState?, overrides?, upgrades? }`. |
| `portraitCroppedBase64` / `portraitFullBase64` | `String` | нет | В переносимом экспорте (лимиты 600 KB / 1.2 MB). |
| `portraitCroppedFile` / `portraitFullFile` | `String` | нет | Только в локальном сохранении на устройстве. |
| `folderId` | `String` | нет | Только в локальном сохранении (сбрасывается при экспорте). |
| `advanceHistory` | `Object[]` | нет | История продвижений персонажа. |
| `rollHistory` | `Object[]` | нет | История последних бросков (ограничивается лимитом приложения). |

Перед разбором JSON персонажа выполняется потоковый предпроход `SnapshotJsonGuard` (лимиты размера в байтах UTF-8, глубины вложенности и числа узлов). Повреждённые, перевложенные или превышающие лимиты снимки пропускаются с предупреждением; явный JSON `null` в строковых метаданных не преобразуется в `"null"`.

### Минимальный пример персонажа

```json
{
  "schemaVersion": 1,
  "system": "SWADE",
  "name": "Morgan",
  "ancestryId": "swade_core:race_human",
  "rank": "novice",
  "advances": 0,
  "attributes": { "agility": 6, "smarts": 6, "spirit": 6, "strength": 6, "vigor": 6 },
  "skills": { "swade_core:skill_notice": 4, "swade_core:skill_fighting": 6 },
  "tracker": { "wounds": 0, "fatigue": 0, "bennies": 3 }
}
```

---

## 2. Модуль правил (`.json` / `.jsonc`)

**Парсер:** `CustomModuleParser` (`schemaVersion: 1`).
Лимиты: до **500** элементов в категории и до **1500** элементов в модуле суммарно.

### Корневые поля

| Поле | Тип | Обяз. | Описание |
|---|---|---|---|
| `schemaVersion` | `Int` | нет | По умолчанию `1`. |
| `module` | `Object` | реком. | Метаданные модуля: `id`, `name`, `badgeText`, `badgeColorHex` (`#RRGGBB`), `enabled`, `importedAt`, `origin`, `description` (<=600), `author` (<=80). |
| `abilities` | `Object[]` | нет | Расовые способности. |
| `ancestries` | `Object[]` | нет | Расы / происхождения. |
| `skills` | `Object[]` | нет | Навыки. |
| `hindrances` | `Object[]` | нет | Изъяны. |
| `edges` | `Object[]` | нет | Черты (в т.ч. мистические дары и `arcaneTradition`). |
| `gear` | `Object[]` | нет | Снаряжение (также поддерживаются раздельные массивы `gear_melee`, `gear_ranged`, `gear_armor`, `gear_misc`). |
| `powers` | `Object[]` | нет | Мистические силы. |

Все ссылки на базовую книгу правил используют префикс `swade_core:*` (например, `swade_core:skill_shooting`). Локальные ID внутри модуля автоматически привязываются к namespace модуля при импорте.

### Минимальный пример модуля правил

```jsonc
{
  "schemaVersion": 1,
  "module": {
    "id": "my_setting",
    "name": "My Setting",
    "badgeText": "MS",
    "badgeColorHex": "#2E7D32",
    "description": "Custom edges and gear",
    "author": "Author"
  },
  // Поддерживаются комментарии JSONC и висячие запятые
  "edges": [
    {
      "id": "edge_fast_draw",
      "nameEn": "Fast Draw",
      "descriptionEn": "Quickly draw a weapon.",
    }
  ]
}
```

---

## 3. Пакет локализации (`.json` / `.jsonc`)

**Парсер:** `LocalizationParser` (`format: "localization"`, `schemaVersion: 1`).
Позволяет динамически добавлять новые языки в переключатель интерфейса. Код `"en"` зарезервирован под встроенную английскую базу. Частичные переводы полностью поддерживаются — любой отсутствующий ключ автоматически откатывается к английскому оригиналу.

### Корневые поля

| Поле | Тип | Обяз. | Описание |
|---|---|---|---|
| `schemaVersion` | `Int` | нет | По умолчанию `1`. |
| `format` | `String` | да | `"localization"`. |
| `module` | `Object` | да | `id`, `name`, `languageCode` (например `"de"`, `"es"`), `languageName`, `shortCode` (2–5 символов), `badgeText`, `badgeColorHex`, `origin: "localization"`, `description`, `author`. |
| `uiStrings` | `Map<String, String>` | нет | Строки интерфейса и доменных моделей (`model_*`). Плейсхолдеры `%1$s`, `%1$d` должны совпадать с английским оригиналом (при несовпадении выводится предупреждение). |
| `uiPlurals` | `Map<String, Map<String, String>>` | нет | Формы множественного числа по категориям CLDR: `zero`, `one`, `two`, `few`, `many`, `other`. Выбор формы выполняется через `android.icu.text.PluralRules`. |
| `catalog` | `Map<String, Object>` | нет | Переводы сущностей каталога по их ID (например, `"swade_core:race_human"`, `"swade_core:power_bolt"`). Поддерживаются поля `name`, `summary`, `description`, `reqSummary`, `group`, `damage`, `range`, `duration`, `requirements`, `coverage`, `costPointsLabel`, `ppCostLabel`, `modifiers`, `castOptions`, `abilities`, `abilitiesById`, `arcaneTraditionName`. |

Должна быть заполнена хотя бы одна из секций: `uiStrings`, `uiPlurals` или `catalog`.

### Минимальный пример пакета локализации

```json
{
  "schemaVersion": 1,
  "format": "localization",
  "module": {
    "id": "loc_de",
    "name": "Deutsch (SWADE)",
    "languageCode": "de",
    "languageName": "Deutsch",
    "shortCode": "DE",
    "badgeText": "DE",
    "badgeColorHex": "#1E88E5",
    "origin": "localization"
  },
  "uiStrings": {
    "roster_empty_create_cta": "Ersten Helden erstellen"
  },
  "uiPlurals": {
    "plural_levels": {
      "one": "%d Stufe",
      "other": "%d Stufen"
    }
  },
  "catalog": {
    "swade_core:race_human": {
      "name": "Mensch",
      "summary": "Vielseitiger Mensch"
    }
  }
}
```

---

## 4. Дерево папок (`.json`)

**Сериализатор:** `FolderJsonSerializer` (`schemaVersion: 1`). Используется локально для иерархии папок персонажей.

| Поле | Тип | Обяз. | Описание |
|---|---|---|---|
| `schemaVersion` | `Int` | нет | По умолчанию `1`. |
| `folders` | `Object[]` | да | Массив папок: `id`, `name` (<=40), `parentId?`, `colorKey`, `iconKey`, `createdAt`, `updatedAt`. |

### Пример

```json
{
  "schemaVersion": 1,
  "folders": [
    {
      "id": "folder_1",
      "name": "Deadlands",
      "colorKey": "gold",
      "iconKey": "folder",
      "createdAt": 1700000000000,
      "updatedAt": 1700000000000
    }
  ]
}
```
