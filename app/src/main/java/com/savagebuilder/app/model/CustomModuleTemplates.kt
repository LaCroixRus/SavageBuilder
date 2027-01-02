package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

object CustomModuleTemplates {

    fun userGuideText(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_guide_module_user", USER_GUIDE_EN, USER_GUIDE_RU, lang)

    fun aiPromptAndSchema(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_guide_module_ai_prompt", AI_PROMPT_EN, AI_PROMPT_RU, lang)

    fun sampleModuleJsonc(): String = SAMPLE_TEST_WORLD_JSONC

    internal val USER_GUIDE_RU = """
КАК СОЗДАВАТЬ И ЗАГРУЖАТЬ ПОЛЬЗОВАТЕЛЬСКИЕ МОДУЛИ

1. Два поддерживаемых формата (с поддержкой комментариев // и /* ... */):
   • Единый пакет модуля (.json / .jsonc) — один файл, содержащий секцию "module" (название мира, бейдж, цвет) и массивы нужных категорий: "ancestries", "abilities", "skills", "hindrances", "edges", "gear", "powers".
   • Отдельный файл категории (.json / .jsonc) — JSON-массив [...] с объектами одной категории (например, только расы или только оружие). При загрузке приложение само определит категорию (или даст выбрать вручную).

2. Бейдж модуля (маркер контента):
   • Длина текста бейджа — до 6 символов (например: "TestW" для «Тестового мира», "FRNT" для «Пограничья»).
   • Цвет выбирается из готовой палитры или задаётся произвольным HEX-кодом (#7B1FA2).
   • Цвет текста (белый или тёмный) подбирается автоматически для читаемости в любой теме.
   • Бейдж отображается рядом с каждым добавленным объектом: в конструкторе персонажа, магазинах, карточке ростера и на листе персонажа.

3. Правила идентификаторов (ID):
   • Используйте префикс вашего мира: например, "myworld:race_sylph", "myworld:gear_starblade".
   • Префикс "swade_core:*" зарезервирован за базовой книгой правил. Если в файле встретится конфликтный или пустой префикс, загрузчик автоматически выделит его в безопасное пространство имён.
   • В полях с требованиями и связями можно свободно ссылаться как на базовые ID ("swade_core:skill_shooting"), так и на новые ID из вашего модуля.

4. Локальное хранение и безопасность данных:
   • Все загруженные модули сохраняются локально на устройстве.
   • В менеджере модулей можно в любой момент включить/выключить модуль тумблером, переименовать его, изменить бейдж или удалить.
   • Если временно отключить модуль, персонажи этого мира НЕ потеряют свои расы, черты или вещи — они аккуратно пометятся до повторного включения модуля.

5. Как сгенерировать модуль через нейросеть:
   • Откройте соседнюю вкладку «Промпт», нажмите «Копировать промпт + схему» и вставьте в любую нейросеть вместе со страницами вашей книги правил или текстовым описанием сеттинга.
   • Сохраните выданный JSON/JSONC в файл и загрузите через кнопку «Загрузить модуль».
""".trimIndent()

    internal val USER_GUIDE_EN = """
HOW TO CREATE AND IMPORT CUSTOM MODULES

1. Two supported formats (with JSONC comments // and /* ... */ allowed):
   • Unified Module Package (.json / .jsonc) — a single file containing a "module" header (world name, badge text, badge color) and arrays for any needed categories: "ancestries", "abilities", "skills", "hindrances", "edges", "gear", "powers".
   • Standalone Category File (.json / .jsonc) — a JSON array [...] containing objects of a single category (e.g. only ancestries or only weapons). The importer auto-detects the category or lets you pick it manually.

2. Module Badge:
   • Up to 6 characters (e.g. "TestW" for Test World, "FRNT" for Frontier).
   • Pick any color from the built-in palette or enter a custom HEX color (#7B1FA2).
   • Text contrast (light/dark) is automatically calculated for readability in both themes.
   • Badges appear next to every imported item across the builder, gear/power shops, roster cards, and character sheet.

3. ID Naming Rules:
   • Prefix your custom IDs with your setting slug, e.g. "myworld:race_sylph", "myworld:gear_starblade".
   • "swade_core:*" is reserved for the core rulebook. Colliding or unprefixed IDs are safely namespaced automatically on import.
   • Cross-references can freely target both core IDs (e.g. "swade_core:skill_fighting") and new IDs defined inside your module.

4. Local Storage & Character Safety:
   • Imported modules are stored locally on your device.
   • You can toggle modules on/off live, edit their name/badge/color, or delete them at any time in the Module Manager.
   • Disabling a module never erases custom traits/gear from existing characters; they remain preserved until you re-enable the module.

5. Generating Modules with AI:
   • Switch to the "AI Prompt & Schema" tab, tap "Copy Prompt + Schema", and paste it into your LLM along with rulebook excerpts or homebrew notes.
   • Save the generated JSON/JSONC response as a file and import it via "Import Module".
""".trimIndent()

    internal val AI_PROMPT_RU = """
### ИНСТРУКЦИЯ ДЛЯ НЕЙРОСЕТИ (ГЕНЕРАЦИЯ МОДУЛЯ SAVAGE BUILDER / SWADE)

Твоя задача — преобразовать предоставленный текст книги правил, сеттинга или хоумбрю-заметок в валидный JSONC-пакет модуля для приложения Savage Builder (система SWADE / Дневник авантюриста).

ОБЯЗАТЕЛЬНЫЕ ПРАВИЛА ФОРМАТИОВАНИЯ:
1. Выводи ТОЛЬКО один блок кода JSON (или JSONC с краткими // комментариями). Никакого лишнего текста вне JSON.
2. Все пользовательские ID должны иметь единый префикс сеттинга в snake_case, например `"myworld:race_name"`, `"myworld:edge_name"`, `"myworld:gear_name"`. НИКОГДА не используй префикс `"swade_core:"` для новых сущностей, но свободно ссылайся на существующие базовые ID вроде `"swade_core:attr_agility"`, `"swade_core:skill_fighting"`, `"swade_core:skill_shooting"`, `"swade_core:skill_notice"`, `"swade_core:skill_athletics"`, `"swade_core:skill_stealth"`, `"swade_core:skill_persuasion"`, `"swade_core:skill_arcane"` и др.
3. Поле `module.badgeText` — строго до 6 символов (например `"TestW"`). `module.badgeColorHex` — цвет в формате `#RRGGBB` (например `"#7B1FA2"`).
4. Мультиязычность: модуль, названия и описания должны быть адаптированы как минимум под несколько языков — в первую очередь английский (`*En`), русский (`*Ru`) и, самое важное, под язык автора запроса. Если автор пишет на другом языке или неясно, какие языки нужны, сначала задай дополнительный вопрос о требуемых языках.
5. Кости характеристик и навыков задаются чётными числами: `4` (d4), `6` (d6), `8` (d8), `10` (d10), `12` (d12), `13` (d12+1), `14` (d12+2).
6. Атрибуты (`linkedAttribute`, `attr`):
   - `"swade_core:attr_agility"` (Ловкость)
   - `"swade_core:attr_smarts"` (Смекалка)
   - `"swade_core:attr_spirit"` (Характер)
   - `"swade_core:attr_strength"` (Сила)
   - `"swade_core:attr_vigor"` (Выносливость)
7. Ранги (`rank`, `minRank`): `"novice"` | `"seasoned"` | `"veteran"` | `"heroic"` | `"legendary"`.
8. Категории черт (`category`): `"background"` | `"combat"` | `"leadership"` | `"power"` | `"professional"` | `"social"` | `"weird"` | `"legendary"`.
9. Категории снаряжения (`category`): `"melee"` | `"ranged"` | `"armor"` | `"shield"` | `"ammo"` | `"misc"`.
10. Эффекты (`effects`): `[{ "key": "<ключ>", "operator": "add", "value": <число> }]`.
    Поддерживаемые ключи: `"derived:pace"`, `"derived:parry"`, `"derived:toughness"`, `"derived:armor"`, `"skill:<id_навыка>"`.
11. Для естественного оружия расы можно указать в `ancestries[].abilities[]` поля `"naturalWeaponDamageRu": "Сил+d6"` и `"naturalWeaponDamageEn": "Str+d6"`.
12. Для нового мистического дара (черты) укажи `"arcaneTradition": { "skillId": "...", "startingPowers": 3, "startingPp": 10, "nameRu": "...", "nameEn": "..." }`.
13. Для кастомного стрелкового оружия и патронов можно указать `"ammoGearIds": ["myworld:gear_ammo_id"]` на оружии и `"ammoPackSize": 20` на боеприпасах. На патронах также поддерживается необязательный объект `"ammoModifiers": { "apBonus": 1, "flatDamage": 0, "damageDieStep": 0, "attackBonus": 0, "damageType": "none|fire|cold|electric|acid|poison|sonic|magic|silver|cold_iron|energy|custom", "customDamageType": "", "shotgunProfileMode": "weapon_default|buckshot|slugs" }`.
14. Для несовместимости черт и изъянов используй массив `"conflictsWithIds": ["..."]`.

ЭТАЛОННАЯ JSONC-СХЕМА ПАКЕТА МОДУЛЯ:
{
  "schemaVersion": 1,
  "module": {
    "id": "custom_world_slug",
    "name": "Название мира",
    "badgeText": "Tag",
    "badgeColorHex": "#7B1FA2",
    "description": "Краткое описание дополнения",
    "author": "Автор"
  },
  "abilities": [
    {
      "id": "world:ability_example",
      "nameRu": "Название способности",
      "nameEn": "Ability Name",
      "descriptionRu": "Эффект способности.",
      "descriptionEn": "Ability effect.",
      "origin": "constructor", // "constructor" | "racial"
      "polarity": "positive",  // "positive" | "negative"
      "maxRepeats": 1,
      "costPointsLabel": "2 п.",
      "costPointsLabelEn": "2 pts.",
      "effects": []
    }
  ],
  "ancestries": [
    {
      "id": "world:race_example",
      "nameRu": "Название расы",
      "nameEn": "Ancestry Name",
      "summaryRu": "Художественное описание расы.",
      "summaryEn": "Ancestry lore summary.",
      "attributeStarts": { "swade_core:attr_agility": 6 },
      "attributeMaxOverrides": {},
      "skillStarts": { "swade_core:skill_notice": 6 },
      "skillMaxOverrides": {},
      "bonusEdges": 0,
      "racialEdgeIds": [],
      "racialHindranceIds": [],
      "paceModifier": 0,
      "toughnessModifier": 0,
      "naturalArmor": 0,
      "persuasionModifier": 0,
      "hasHeritageChoice": false,
      "abilities": [
        {
          "abilityId": "world:ability_example",
          "nameRu": "Способность расы",
          "nameEn": "Racial Trait",
          "descriptionRu": "Описание механики.",
          "descriptionEn": "Mechanics description.",
          "polarity": "positive",
          "targetId": null,
          "naturalWeaponDamageRu": null,
          "naturalWeaponDamageEn": null
        }
      ]
    }
  ],
  "skills": [
    {
      "id": "world:skill_example",
      "nameRu": "Название навыка",
      "nameEn": "Skill Name",
      "linkedAttribute": "swade_core:attr_smarts",
      "isCore": false,
      "descriptionRu": "Когда применяется навык.",
      "descriptionEn": "When the skill is used."
    }
  ],
  "hindrances": [
    {
      "id": "world:hindrance_example_minor",
      "groupId": "world:hindrance_example",
      "nameRu": "Название изъяна",
      "nameEn": "Hindrance Name",
      "level": "minor", // "minor" | "major"
      "descriptionRu": "Механический и ролевой эффект.",
      "descriptionEn": "Mechanical and roleplay effect.",
      "creationBudget": null,
      "effects": [],
      "conflictsWithIds": []
    }
  ],
  "edges": [
    {
      "id": "world:edge_example",
      "nameRu": "Название черты",
      "nameEn": "Edge Name",
      "category": "combat",
      "requirements": [
        { "type": "rank", "minRank": "novice" },
        { "type": "attr", "attr": "swade_core:attr_agility", "minDie": 8 },
        { "type": "skill", "skillId": "swade_core:skill_fighting", "minDie": 6 }
      ],
      "effects": [
        { "key": "derived:parry", "operator": "add", "value": 1.0 }
      ],
      "reqSummaryRu": "Новичок, Ловкость d8+, Драка d6+",
      "reqSummaryEn": "Novice, Agility d8+, Fighting d6+",
      "descriptionRu": "Эффект черты.",
      "descriptionEn": "Edge effect.",
      "arcaneTradition": null,
      "conflictsWithIds": []
    }
  ],
  "gear": [
    {
      "id": "world:gear_example_weapon",
      "nameRu": "Название предмета",
      "nameEn": "Item Name",
      "category": "melee", // melee|ranged|armor|shield|ammo|misc
      "cost": 150,
      "weightKg": 1.5,
      "effects": [],
      "descriptionRu": "Свойства предмета.",
      "descriptionEn": "Item properties.",
      "groupRu": "Мир",
      "groupEn": "Setting",
      "damageRu": "Сил+d6",
      "damageEn": "Str+d6",
      "rangeRu": null,
      "ap": 1,
      "rof": null,
      "shots": null,
      "minStr": "d6",
      "coverageRu": null,
      "ammoPackSize": null,
      "ammoGearIds": [],
      "ammoModifiers": null
    }
  ],
  "powers": [
    {
      "id": "world:power_example",
      "nameRu": "Название силы",
      "nameEn": "Power Name",
      "rank": "novice",
      "ppCost": 2,
      "ppCostLabel": "2",
      "rangeRu": "Смекалка",
      "rangeEn": "Smarts",
      "durationRu": "5 (1/раунд)",
      "durationEn": "5 (1/round)",
      "requirementsRu": "Ранг: Новичок",
      "requirementsEn": "Rank: Novice",
      "isCombat": true,
      "damageRu": "2d6",
      "damageEn": "2d6",
      "summaryRu": "Краткое описание эффекта.",
      "summaryEn": "Short summary.",
      "descriptionRu": "Полное описание правил силы.",
      "descriptionEn": "Full power rules.",
      "modifiersRu": ["+1 ПС: усиленный эффект"],
      "modifiersEn": ["+1 PP: enhanced effect"],
      "castOptions": [
        { "labelRu": "Базовый эффект", "labelEn": "Base cast", "ppCost": 2, "damageOverride": "2d6" }
      ]
    }
  ]
}
""".trimIndent()

    internal val AI_PROMPT_EN = """
### MACHINE-READABLE AI PROMPT (SAVAGE BUILDER / SWADE MODULE GENERATOR)

Convert the provided rulebook excerpt, campaign setting doc, or homebrew notes into a valid JSONC module package for the Savage Builder (SWADE) Android app.

STRICT RULES:
1. Output ONLY a single JSON/JSONC code block (with optional // comments). No prose outside the JSON.
2. Prefix every new entity ID with your setting slug in snake_case, e.g. "myworld:race_sylph", "myworld:edge_duelist". NEVER use "swade_core:" for newly created IDs, while referencing existing core IDs like "swade_core:attr_agility", "swade_core:skill_fighting", "swade_core:skill_shooting", "swade_core:skill_notice", etc.
3. "module.badgeText" MUST be 6 characters or fewer (e.g. "TestW"). "module.badgeColorHex" MUST be "#RRGGBB" (e.g. "#7B1FA2").
4. Multilingual support: modules, names, and descriptions must be adapted for at least multiple languages — primarily English (*En), Russian (*Ru), and most importantly the language of the requester. If the requester uses another language or it is unclear which languages are needed, ask a follow-up question regarding the required languages first.
5. Die steps are integers: 4 (d4), 6 (d6), 8 (d8), 10 (d10), 12 (d12), 13 (d12+1), 14 (d12+2).
6. Attribute IDs: "swade_core:attr_agility", "swade_core:attr_smarts", "swade_core:attr_spirit", "swade_core:attr_strength", "swade_core:attr_vigor".
7. Ranks: "novice" | "seasoned" | "veteran" | "heroic" | "legendary".
8. Edge categories: "background" | "combat" | "leadership" | "power" | "professional" | "social" | "weird" | "legendary".
9. Gear categories: "melee" | "ranged" | "armor" | "shield" | "ammo" | "misc".
10. Effects array: [{ "key": "...", "operator": "add", "value": 1.0 }]. Supported keys: "derived:pace", "derived:parry", "derived:toughness", "derived:armor", "skill:<skillId>".
11. Optional custom mechanics:
    - Racial natural weapons: set "naturalWeaponDamageRu" / "naturalWeaponDamageEn" (e.g. "Str+d6") on ancestry abilities[].
    - Custom Arcane Background Edge: set "arcaneTradition": { "skillId": "...", "startingPowers": 3, "startingPp": 10, "nameRu": "...", "nameEn": "..." }.
    - Custom weapon ammo link: set "ammoGearIds": ["..."] on ranged weapons and "ammoPackSize": 20 on ammo items. Ammo items also support optional "ammoModifiers": { "apBonus": 1, "flatDamage": 0, "damageDieStep": 0, "attackBonus": 0, "damageType": "none|fire|...", "customDamageType": "", "shotgunProfileMode": "weapon_default|buckshot|slugs" }.
    - Mutual exclusions: set "conflictsWithIds": ["..."] on edges or hindrances.

REFERENCE JSONC PACKAGE SCHEMA:
{
  "schemaVersion": 1,
  "module": {
    "id": "custom_world_slug",
    "name": "World Name",
    "badgeText": "Tag",
    "badgeColorHex": "#7B1FA2",
    "description": "Short module overview",
    "author": "Author"
  },
  "abilities": [
    {
      "id": "world:ability_example",
      "nameRu": "Способность",
      "nameEn": "Ability Name",
      "descriptionRu": "Описание.",
      "descriptionEn": "Mechanical description.",
      "origin": "constructor",
      "polarity": "positive",
      "maxRepeats": 1,
      "costPointsLabel": "2 п.",
      "costPointsLabelEn": "2 pts.",
      "effects": []
    }
  ],
  "ancestries": [
    {
      "id": "world:race_example",
      "nameRu": "Раса",
      "nameEn": "Ancestry Name",
      "summaryRu": "Описание расы.",
      "summaryEn": "Ancestry summary.",
      "attributeStarts": { "swade_core:attr_agility": 6 },
      "attributeMaxOverrides": {},
      "skillStarts": { "swade_core:skill_notice": 6 },
      "skillMaxOverrides": {},
      "bonusEdges": 0,
      "racialEdgeIds": [],
      "racialHindranceIds": [],
      "paceModifier": 0,
      "toughnessModifier": 0,
      "naturalArmor": 0,
      "persuasionModifier": 0,
      "hasHeritageChoice": false,
      "abilities": [
        {
          "abilityId": "world:ability_example",
          "nameRu": "Черта расы",
          "nameEn": "Racial Trait",
          "descriptionRu": "Эффект.",
          "descriptionEn": "Trait mechanics.",
          "polarity": "positive",
          "targetId": null
        }
      ]
    }
  ],
  "skills": [
    {
      "id": "world:skill_example",
      "nameRu": "Навык",
      "nameEn": "Skill Name",
      "linkedAttribute": "swade_core:attr_smarts",
      "isCore": false,
      "descriptionRu": "Применение навыка.",
      "descriptionEn": "Skill usage."
    }
  ],
  "hindrances": [
    {
      "id": "world:hindrance_example_minor",
      "groupId": "world:hindrance_example",
      "nameRu": "Изъян",
      "nameEn": "Hindrance Name",
      "level": "minor",
      "descriptionRu": "Эффект изъяна.",
      "descriptionEn": "Hindrance effect.",
      "creationBudget": null,
      "effects": [],
      "conflictsWithIds": []
    }
  ],
  "edges": [
    {
      "id": "world:edge_example",
      "nameRu": "Черта",
      "nameEn": "Edge Name",
      "category": "combat",
      "requirements": [
        { "type": "rank", "minRank": "novice" },
        { "type": "attr", "attr": "swade_core:attr_agility", "minDie": 8 }
      ],
      "effects": [{ "key": "derived:parry", "operator": "add", "value": 1.0 }],
      "reqSummaryRu": "Новичок, Ловкость d8+",
      "reqSummaryEn": "Novice, Agility d8+",
      "descriptionRu": "Эффект черты.",
      "descriptionEn": "Edge effect.",
      "arcaneTradition": null,
      "conflictsWithIds": []
    }
  ],
  "gear": [
    {
      "id": "world:gear_example",
      "nameRu": "Предмет",
      "nameEn": "Item Name",
      "category": "melee",
      "cost": 150,
      "weightKg": 1.5,
      "effects": [],
      "descriptionRu": "Свойства.",
      "descriptionEn": "Item notes.",
      "groupRu": "Мир",
      "groupEn": "Setting",
      "damageRu": "Сил+d6",
      "damageEn": "Str+d6",
      "ap": 1,
      "minStr": "d6"
    }
  ],
  "powers": [
    {
      "id": "world:power_example",
      "nameRu": "Сила",
      "nameEn": "Power Name",
      "rank": "novice",
      "ppCost": 2,
      "ppCostLabel": "2",
      "rangeRu": "Смк",
      "rangeEn": "Smarts",
      "durationRu": "5 (1/раунд)",
      "durationEn": "5 (1/round)",
      "requirementsRu": "Новичок",
      "requirementsEn": "Novice",
      "isCombat": true,
      "damageRu": "2d6",
      "damageEn": "2d6",
      "summaryRu": "Кратко.",
      "summaryEn": "Short summary.",
      "descriptionRu": "Полное описание.",
      "descriptionEn": "Full power rules.",
      "modifiersRu": ["+1 ПС: усиление"],
      "modifiersEn": ["+1 PP: boost"],
      "castOptions": [
        { "labelRu": "Базовый бросок", "labelEn": "Standard cast", "ppCost": 2, "damageOverride": "2d6" }
      ]
    }
  ]
}
""".trimIndent()

    private val SAMPLE_TEST_WORLD_JSONC = """
/*
 * Пример пользовательского модуля: «Тестовый мир» (Test World)
 * Демонстрирует единый JSONC-пакет с комментариями, бейджем TestW (#7B1FA2),
 * новой расой, навыком, мистической чертой, изъяном, оружием и силой.
 */
{
  "schemaVersion": 1,
  "module": {
    "id": "custom_test_world",
    "name": "Тестовый мир",
    "badgeText": "TestW",
    "badgeColorHex": "#7B1FA2",
    "description": "Демонстрационный модуль правил: звёздная магия резонанса и крылатые сильфы.",
    "author": "Тестовый шаблон"
  },
  "skills": [
    {
      "id": "custom_test_world:skill_resonance",
      "nameRu": "Резонанс",
      "nameEn": "Resonance",
      "linkedAttribute": "swade_core:attr_spirit",
      "isCore": false,
      "descriptionRu": "Управление гармоническими потоками эфира и астральных кристаллов.",
      "descriptionEn": "Channeling harmonic ether currents and astral crystals."
    }
  ],
  "ancestries": [
    {
      "id": "custom_test_world:race_sylph",
      "nameRu": "Крылатый сильф",
      "nameEn": "Winged Sylph",
      "summaryRu": "Грациозные уроженцы парящих шпилей, слышащие музыку эфира и владеющие стремительными клинками.",
      "summaryEn": "Graceful dwellers of the floating spires who hear the music of ether.",
      "attributeStarts": {
        "swade_core:attr_agility": 6
      },
      "skillStarts": {
        "swade_core:skill_notice": 6
      },
      "paceModifier": 1,
      "abilities": [
        {
          "abilityId": "swade_core:ability_attr_bonus",
          "nameRu": "Лёгкость ветра",
          "nameEn": "Windborne Grace",
          "descriptionRu": "Ловкость начинается с d6 и может расти до d12+1.",
          "descriptionEn": "Agility starts at d6 and can reach d12+1.",
          "polarity": "positive"
        },
        {
          "abilityId": "custom_test_world:ability_astral_talons",
          "nameRu": "Эфирные когти",
          "nameEn": "Astral Talons",
          "descriptionRu": "Естественное оружие ближнего боя (Сил+d6).",
          "descriptionEn": "Natural melee weapon dealing Str+d6.",
          "polarity": "positive",
          "naturalWeaponDamageRu": "Сил+d6",
          "naturalWeaponDamageEn": "Str+d6"
        }
      ],
      "attributeMaxOverrides": {
        "swade_core:attr_agility": 13
      }
    }
  ],
  "hindrances": [
    {
      "id": "custom_test_world:hindrance_ether_echo_minor",
      "groupId": "custom_test_world:hindrance_ether_echo",
      "nameRu": "Эхо эфира",
      "nameEn": "Ether Echo",
      "level": "minor",
      "descriptionRu": "Светящийся след вокруг персонажа выдаёт его в полной темноте (−1 к Скрытности).",
      "descriptionEn": "Faint harmonic aura makes hiding harder in darkness (-1 Stealth).",
      "effects": [
        { "key": "skill:swade_core:skill_stealth", "operator": "add", "value": -1.0 }
      ]
    }
  ],
  "edges": [
    {
      "id": "custom_test_world:edge_harmonic_weaver",
      "nameRu": "Мистический дар: Хор эфира",
      "nameEn": "Arcane Background: Ether Choir",
      "category": "power",
      "requirements": [
        { "type": "rank", "minRank": "novice" },
        { "type": "attr", "attr": "swade_core:attr_spirit", "minDie": 6 }
      ],
      "effects": [],
      "reqSummaryRu": "Новичок, Характер d6+",
      "reqSummaryEn": "Novice, Spirit d6+",
      "descriptionRu": "Открывает навык «Резонанс», даёт 3 стартовые силы и 15 ПС.",
      "descriptionEn": "Unlocks Resonance skill with 3 starting powers and 15 Power Points.",
      "arcaneTradition": {
        "skillId": "custom_test_world:skill_resonance",
        "startingPowers": 3,
        "startingPp": 15,
        "nameRu": "Хор эфира",
        "nameEn": "Ether Choir"
      }
    }
  ],
  "gear": [
    {
      "id": "custom_test_world:gear_chorus_rapier",
      "nameRu": "Резонансная рапира",
      "nameEn": "Chorus Rapier",
      "category": "melee",
      "cost": 350,
      "weightKg": 1.2,
      "effects": [
        { "key": "derived:parry", "operator": "add", "value": 1.0 }
      ],
      "descriptionRu": "Поющий клинок (+1 к Защите).",
      "descriptionEn": "Singing crystal blade (+1 Parry).",
      "groupRu": "Тестовый мир",
      "groupEn": "Test World",
      "damageRu": "Сил+d6",
      "damageEn": "Str+d6",
      "ap": 2,
      "minStr": "d6"
    }
  ],
  "powers": [
    {
      "id": "custom_test_world:power_harmonic_lance",
      "nameRu": "Гармоническое копьё",
      "nameEn": "Harmonic Lance",
      "rank": "novice",
      "ppCost": 2,
      "ppCostLabel": "2",
      "rangeRu": "Смекалка x2",
      "rangeEn": "Smarts x2",
      "durationRu": "Мгновенная",
      "durationEn": "Instant",
      "requirementsRu": "Ранг: Новичок • Резонанс",
      "requirementsEn": "Rank: Novice • Resonance",
      "isCombat": true,
      "damageRu": "2d8",
      "damageEn": "2d8",
      "summaryRu": "Пронзающий луч чистого звука с ББ 2.",
      "summaryEn": "Piercing beam of pure sound with AP 2.",
      "descriptionRu": "Выпускает сфокусированный импульс резонанса на дистанцию Смк×2, нанося 2d8 урона (при повышении 3d8).",
      "descriptionEn": "Fires a focused pulse of resonance dealing 2d8 damage (3d8 on a raise).",
      "modifiersRu": ["+1 ПС: Бронебойность 4"],
      "modifiersEn": ["+1 PP: AP 4"],
      "castOptions": [
        { "labelRu": "Импульс (2d8)", "labelEn": "Pulse (2d8)", "ppCost": 2, "damageOverride": "2d8" },
        { "labelRu": "С повышением (3d8)", "labelEn": "With Raise (3d8)", "ppCost": 2, "damageOverride": "3d8" }
      ]
    }
  ]
}
""".trimIndent()
}
