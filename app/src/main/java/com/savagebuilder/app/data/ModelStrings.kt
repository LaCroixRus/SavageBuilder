package com.savagebuilder.app.data

import com.savagebuilder.app.model.ArmorBodyZone
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.ContainerPlacement
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.CustomModuleCategory
import com.savagebuilder.app.model.CustomModuleTemplates
import com.savagebuilder.app.model.DamageElementType
import com.savagebuilder.app.model.EdgeCategory
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.FolderAccentColor
import com.savagebuilder.app.model.FolderIconOption
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearHandedness
import com.savagebuilder.app.model.GearSortOption
import com.savagebuilder.app.model.GearUpgradeKind
import com.savagebuilder.app.model.HindranceSeverity
import com.savagebuilder.app.model.LocalizationParser
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeRaceConstructorCatalog
import com.savagebuilder.app.model.SwadeRank
import com.savagebuilder.app.model.WeaponAttackSkillOverride
import com.savagebuilder.app.viewmodel.BuilderStep

object ModelStrings {
    @Volatile
    private var registered = false

    fun ensureRegistered() {
        if (registered) return
        synchronized(this) {
            if (registered) return
            registerAll()
            registered = true
        }
    }

    private fun reg(key: String, en: String, ru: String) {
        LocalizationCatalog.registerModelString(key, en, ru)
    }

    private fun registerAll() {
        // --- Enum & catalog-driven dynamic keys ---
        AppThemeMode.entries.forEach {
            reg("model_theme_${it.id}", it.titleEn, it.titleRu)
        }
        RollPopupDuration.entries.forEach {
            reg("model_popup_duration_${it.id}", it.labelEn, it.labelRu)
        }
        BuilderStep.entries.forEach {
            reg("model_builder_step_${it.name.lowercase()}", it.titleEn, it.titleRu)
        }
        CustomModuleCategory.entries.forEach {
            reg("model_mod_cat_${it.jsonKey}", it.titleEn, it.titleRu)
        }
        CustomBadgeColors.PALETTE.forEach {
            reg("model_badge_color_${it.hex.removePrefix("#").lowercase()}", it.nameEn, it.nameRu)
        }
        SwadeRank.entries.forEach {
            reg("model_rank_${it.id}", it.titleEn, it.titleRu)
        }
        reg("model_rank_letter_novice", "N", "Н")
        reg("model_rank_letter_seasoned", "S", "З")
        reg("model_rank_letter_veteran", "V", "В")
        reg("model_rank_letter_heroic", "H", "Г")
        reg("model_rank_letter_legendary", "L", "Л")

        SwadeAttribute.entries.forEach {
            val k = it.name.lowercase()
            reg("model_attr_${k}_title", it.titleEn, it.titleRu)
            reg("model_attr_${k}_short", it.shortEn, it.shortRu)
            reg("model_attr_${k}_desc", it.descriptionEn, it.descriptionRu)
        }
        HindranceSeverity.entries.forEach {
            reg("model_hindrance_severity_${it.id}", it.titleEn, it.titleRu)
        }
        EdgeCategory.entries.forEach {
            reg("model_edge_category_${it.id}", it.titleEn, it.titleRu)
        }
        GearCategory.entries.forEach {
            reg("model_gear_category_${it.id}", it.titleEn, it.titleRu)
        }
        GearHandedness.entries.forEach {
            reg("model_gear_handedness_${it.id}_short", it.shortEn, it.shortRu)
            reg("model_gear_handedness_${it.id}", it.titleEn, it.titleRu)
        }
        EquippedHandState.entries.forEach {
            reg("model_hand_state_${it.id}", it.titleEn, it.titleRu)
            reg("model_hand_state_${it.id}_short", it.shortEn, it.shortRu)
        }
        ArmorBodyZone.entries.forEach {
            reg("model_armor_zone_${it.id}", it.titleEn.ifBlank { it.titleRu }, it.titleRu)
        }
        CombatRangeBand.entries.forEach {
            reg("model_range_band_${it.id}", it.titleEn.ifBlank { it.titleRu }, it.titleRu)
        }
        GearSortOption.entries.forEach {
            reg("model_gear_sort_${it.name.lowercase()}", it.titleEn.ifBlank { it.titleRu }, it.titleRu)
        }
        ContainerPlacement.entries.forEach {
            reg("model_container_placement_${it.name.lowercase()}", it.titleEn.ifBlank { it.titleRu }, it.titleRu)
        }
        FolderAccentColor.entries.forEach {
            reg("model_folder_color_${it.key}", it.titleEn, it.titleRu)
        }
        FolderIconOption.entries.forEach {
            reg("model_folder_icon_${it.key}", it.titleEn, it.titleRu)
        }
        WeaponAttackSkillOverride.entries.forEach {
            reg("model_attack_skill_${it.id}", it.titleEn, it.titleRu)
        }
        DamageElementType.entries.forEach {
            if (it != DamageElementType.NONE && it != DamageElementType.CUSTOM) {
                reg("model_dmg_elem_${it.id}", it.titleEn, it.titleRu)
            }
        }
        GearUpgradeKind.entries.forEach {
            reg("model_upgrade_kind_${it.id}", it.titleEn, it.titleRu)
        }
        SwadeRaceConstructorCatalog.TEMPLATES.forEach { tpl ->
            val slug = tpl.id.substringAfter(':')
            reg("model_race_tpl_${slug}_name", tpl.nameEn, tpl.nameRu)
            reg("model_race_tpl_${slug}_desc", tpl.descriptionEn, tpl.descriptionRu)
            reg("model_race_tpl_${slug}_cost", tpl.costLabelEn, tpl.costLabelRu)
            tpl.tiers.forEach { tier ->
                reg("model_race_tier_${tier.key}_label", tier.labelEn, tier.labelRu)
                reg("model_race_tier_${tier.key}_detail", tier.detailEn, tier.detailRu)
            }
        }

        // --- Data & File I/O ---
        reg("model_file_err_cannot_open", "Could not open the selected file", "Не удалось открыть выбранный файл")
        reg("model_file_err_too_large", "File is too large (max 2 MB)", "Файл слишком большой (максимум 2 МБ)")
        reg("model_file_err_empty", "Selected file is empty", "Выбранный файл пуст")
        reg("model_file_err_cannot_write", "Could not write file to the selected path", "Не удалось записать файл по выбранному пути")
        reg("model_share_default_char_title", "SWADE Character", "Персонаж SWADE")
        reg("model_share_char_chooser", "Share character JSON file", "Поделиться JSON-файлом персонажа")
        reg("model_share_default_mod_title", "SWADE Custom Race", "Пользовательская раса SWADE")
        reg("model_share_mod_chooser", "Share custom race module JSON", "Поделиться JSON-файлом расы")
        reg("model_char_default_new_hero", "New Hero", "Новый герой")
        reg("model_char_default_imported_hero", "Imported Hero", "Импортированный герой")
        reg("model_json_err_not_object", "File does not contain a valid character JSON object", "Файл не содержит корректный JSON-объект персонажа")
        reg("model_json_err_unsupported_system", "Unsupported game system: %1\$s", "Неподдерживаемая игровая система: %1\$s")
        reg("model_json_err_not_swade", "JSON file is not a SWADE character sheet", "JSON-файл не является листом персонажа SWADE")
        reg("model_json_err_invalid_format", "invalid format", "неверный формат")
        reg("model_json_err_read_failed", "Failed to read JSON file: %1\$s", "Ошибка чтения JSON-файла: %1\$s")
        reg("model_schema_kind_character", "character", "персонажа")
        reg("model_schema_kind_rule_module", "rule module", "модуля правил")
        reg("model_schema_kind_localization", "localization package", "пакета локализации")
        reg("model_schema_kind_folders", "folders", "папок")
        reg(
            "model_schema_newer_warning",
            "This %1\$s file uses a newer format (v%2\$d, app supports v%3\$d). It was imported, but some new fields may be ignored.",
            "Файл %1\$s использует более новую версию формата (v%2\$d, приложение поддерживает v%3\$d). Импорт выполнен, но часть новых полей могла быть проигнорирована."
        )
        reg(
            "model_schema_invalid_warning",
            "Invalid schemaVersion field detected; treated as format v1.",
            "Обнаружено некорректное поле schemaVersion; файл прочитан как формат v1."
        )
        reg("model_repo_err_missing_char_id", "Character ID is missing", "Идентификатор персонажа не задан")
        reg("model_repo_err_target_folder_missing", "Target folder not found", "Целевая папка не найдена")
        reg("model_repo_err_char_file_missing", "Local character file not found", "Локальный файл персонажа не найден")
        reg("model_repo_err_empty_folder_name", "Enter a folder name", "Введите название папки")
        reg("model_repo_err_parent_folder_missing", "Parent folder not found", "Родительская папка не найдена")
        reg("model_repo_err_folder_max_depth", "Maximum folder nesting depth (%1\$d levels) reached", "Достигнута максимальная глубина вложенности папок (%1\$d уровней)")
        reg("model_repo_err_folder_not_found", "Folder not found", "Папка не найдена")
        reg("model_repo_err_folder_move_depth", "Cannot move folder here (max depth %1\$d levels or invalid parent)", "Нельзя переместить папку сюда (максимальная глубина — %1\$d уровней)")
        reg("model_repo_err_invalid_target_folder", "Invalid target folder", "Некорректная целевая папка")
        reg("model_repo_err_delete_char_failed", "Could not delete character file", "Не удалось удалить файл персонажа")
        reg("modules_loc_builtin_delete_forbidden", "Built-in Russian localization cannot be deleted, only disabled.", "Встроенную русскую локализацию нельзя удалить — только отключить.")

        // --- Custom Modules & Localization ---
        reg("model_mod_err_empty_file", "Selected file is empty", "Выбранный файл пуст")
        reg("model_mod_err_syntax_fallback", "parse error", "неверный формат")
        reg("model_mod_err_syntax", "Invalid JSON/JSONC syntax: %1\$s", "Ошибка синтаксиса JSON/JSONC: %1\$s")
        reg("model_mod_err_unknown_format", "Could not determine module format or category. Select a category manually.", "Не удалось определить формат или категорию файла. Выберите категорию вручную.")
        reg("model_mod_err_empty_array", "JSON array contains no valid item objects", "JSON-массив не содержит корректных объектов")
        reg("model_mod_warn_skipped_array_items", "Skipped %1\$d non-object array entries", "Пропущено некорректных записей в массиве: %1\$d")
        reg("model_mod_err_unknown_array_cat", "Could not auto-detect category for array. Please select a category.", "Не удалось автоматически определить категорию массива. Выберите её вручную.")
        reg("model_mod_err_root_type", "Root JSON value must be an object or array", "Корневой элемент JSON должен быть объектом или массивом")
        reg("model_mod_err_no_items", "No valid SWADE items found in this module file", "В файле модуля не найдено ни одной корректной записи правил")
        reg("model_mod_err_cat_parse", "Could not parse any valid %1\$s entries from file", "Не удалось прочитать корректные записи категории «%1\$s»")
        reg("model_mod_warn_not_array", "Field '%1\$s' is not an array and was ignored", "Поле '%1\$s' не является массивом и пропущено")
        reg("model_mod_warn_cat_limit", "Category '%1\$s' exceeded limit of %2\$d items and was truncated", "Категория '%1\$s' превысила лимит %2\$d записей и была обрезана")
        reg("model_mod_warn_cat_truncated", "Category '%1\$s' truncated to %2\$d items", "Категория '%1\$s' ограничена до %2\$d записей")
        reg("model_mod_warn_invalid_entry", "invalid entry", "ошибка формата")
        reg("model_mod_warn_skipped_item", "Skipped %1\$s[%2\$s]: %3\$s", "Пропущено %1\$s[%2\$s]: %3\$s")
        reg("model_mod_warn_duplicate_id", "Duplicate %1\$s id '%2\$s' ignored", "Дубликат ID '%2\$s' в категории %1\$s пропущен")
        reg("model_mod_warn_core_collision", "Auto-prefixed %1\$d ID(s) that collided with core swade_core:* namespace", "Автоматически переименовано ID с конфликтом пространства имён swade_core:*: %1\$d")
        reg("model_mod_warn_total_limit", "Module exceeded %1\$d total items and extra entries were omitted", "Модуль превысил лимит %1\$d элементов; лишние записи не загружены")
        reg("model_mod_default_name", "Custom Module", "Пользовательский модуль")

        reg("model_loc_err_missing_code", "Localization file must define a non-empty \"languageCode\" (e.g. \"de\", \"es\", \"fr\")", "Файл локализации должен содержать поле \"languageCode\" (например \"de\", \"es\", \"fr\")")
        reg("model_loc_err_en_reserved", "English ('en') is the built-in default base and cannot be overridden by a localization module.", "Английский ('en') является базовым языком по умолчанию и не может быть перезаписан модулем.")
        reg("model_loc_err_empty_payload", "Localization file contains no uiStrings or catalog entries", "Файл локализации не содержит ни ключей uiStrings, ни записей catalog")
        reg("model_loc_warn_placeholder_mismatch", "Placeholder mismatch for \"%1\$s\" (expected %2\$s, got %3\$s)", "Несовпадение подстановок в \"%1\$s\" (ожидалось %2\$s, найдено %3\$s)")

        reg("model_guide_module_user", CustomModuleTemplates.USER_GUIDE_EN, CustomModuleTemplates.USER_GUIDE_RU)
        reg("model_guide_module_ai_prompt", CustomModuleTemplates.AI_PROMPT_EN, CustomModuleTemplates.AI_PROMPT_RU)
        reg("model_loc_guide_text", LocalizationParser.LOC_GUIDE_EN, LocalizationParser.LOC_GUIDE_RU)
        reg("model_loc_ai_prompt", LocalizationParser.LOC_AI_PROMPT_EN, LocalizationParser.LOC_AI_PROMPT_RU)

        // --- Traits, Prerequisites, Conflicts, Magic, Calculator ---
        reg("model_trait_wildcard", "Wild Card", "Дикая карта")
        reg("model_trait_hindrance", "Hindrance", "Изъян")
        reg("model_trait_edge", "Edge", "Черта")
        reg("model_prereq_rank", "Requires Rank: %1\$s", "Требуется ранг: %1\$s")
        reg("model_prereq_attr", "Requires %1\$s %2\$s+", "Требуется %1\$s %2\$s+")
        reg("model_prereq_skill", "Requires skill \"%1\$s\" %2\$s+", "Требуется навык «%1\$s» %2\$s+")
        reg("model_prereq_edge", "Requires Edge \"%1\$s\"", "Требуется черта «%1\$s»")
        reg("model_prereq_hindrance", "Requires Hindrance \"%1\$s\"", "Требуется изъян «%1\$s»")
        reg("model_prereq_or_sep", " or ", " или ")
        reg("model_prereq_requires_colon", "Requires: %1\$s", "Требуется: %1\$s")

        reg("model_conflict_hindrance", "Incompatible with Hindrance \"%1\$s\"", "Несовместимо с изъяном «%1\$s»")
        reg("model_conflict_edge", "Incompatible with Edge \"%1\$s\"", "Несовместимо с чертой «%1\$s»")
        reg("model_cleanup_hindrance_removed", "Hindrance \"%1\$s\" removed: incompatible with ancestry traits", "Изъян «%1\$s» снят: несовместим с чертами расы")
        reg("model_cleanup_edge_removed", "Edge \"%1\$s\" removed: incompatible with ancestry hindrances", "Черта «%1\$s» снята: несовместима с расовыми изъянами")

        reg("model_arcane_trad_edge_edge_arcane_background_magic", "Magic", "Магия")
        reg("model_arcane_trad_edge_edge_arcane_background_miracles", "Miracles", "Чудеса")
        reg("model_arcane_trad_edge_edge_arcane_background_psionics", "Psionics", "Псионика")
        reg("model_arcane_trad_edge_edge_arcane_background_weird_science", "Weird Science", "Безумная наука")
        reg("model_arcane_trad_edge_edge_arcane_background_gifted", "Gifted", "Феномен")
        reg("model_arcane_trad_skill_skill_spellcasting", "Spellcasting", "Колдовство")
        reg("model_arcane_trad_skill_skill_faith", "Faith", "Вера")
        reg("model_arcane_trad_skill_skill_psionics", "Psionics", "Псионика")
        reg("model_arcane_trad_skill_skill_weird_science", "Weird Science", "Безумная наука")
        reg("model_arcane_trad_skill_skill_focus", "Focus", "Талант")
        reg("model_magic_requires_ab", "Requires any Arcane Background Edge", "Требуется любая черта «Мистический дар»")
        reg("model_magic_requires_rank", "Requires Rank: %1\$s", "Требуется ранг: %1\$s")

        reg("model_calc_edge_already_free", "Edge \"%1\$s\" is already granted for free", "Черта «%1\$s» уже получена бесплатно")
        reg("model_calc_edge_prereq_fallback", "Edge prerequisites not met", "Требования черты не выполнены")
        reg("model_calc_edge_limit", "Maximum Edge limit reached", "Достигнут лимит черт")
        reg("model_calc_edge_over_budget", "Edge added beyond budget (%1\$d/%2\$d). Take Hindrances or Advances.", "Черта добавлена сверх лимита (%1\$d/%2\$d). Возьмите изъяны или продвижения.")

        // --- Gear, Ammo, Containers, Natural Weapons ---
        reg("model_ammo_label_gear_arrows_bolts", "Arrows / Bolts", "Стрелы / Болты")
        reg("model_ammo_label_gear_sling_stones", "Sling Stones", "Камни для пращи")
        reg("model_ammo_label_gear_shot_powder", "Shot & Powder", "Пули и порох")
        reg("model_ammo_label_gear_small_bullets", "Small Bullets (.22–.32)", "Патроны .22–.32")
        reg("model_ammo_label_gear_medium_bullets", "Medium Bullets (9mm–.45)", "Патроны 9 мм–.45")
        reg("model_ammo_label_gear_heavy_bullets", "Heavy / Rifle Bullets", "Винтовочные / крупн.")
        reg("model_ammo_label_gear_shotgun_buckshot", "Shotgun Buckshot 12G", "Картечь 12G")
        reg("model_ammo_label_gear_shotgun_slugs", "Shotgun Slugs 12G", "Пули 12G")
        reg("model_ammo_label_gear_laser_battery_pistol", "Laser Battery (Pistol)", "Батарея лаз. (пист.)")
        reg("model_ammo_label_gear_laser_battery_rifle", "Laser Battery (Rifle)", "Батарея лаз. (винт.)")
        reg("model_ammo_label_gear_laser_battery_gatling", "Gatling Power Pack", "Энергоблок гатлинга")
        reg("model_ammo_label_12g", "12G Shotgun Ammo", "Боеприпасы 12G")

        reg("model_skill_fallback_fighting", "Fighting", "Драка")
        reg("model_skill_fallback_shooting", "Shooting", "Стрельба")
        reg("model_skill_fallback_athletics", "Athletics", "Атлетика")

        reg("model_container_worn", "Worn", "На себе")
        reg("model_container_backpack", "Backpack", "Рюкзак")

        reg("model_upgrade_word_damage", "damage", "урона")
        reg("model_upgrade_lbl_attack", "Attack", "Попадание")
        reg("model_upgrade_lbl_ap", "AP", "ББ")
        reg("model_upgrade_lbl_magazine", "Magazine", "Магазин")
        reg("model_upgrade_lbl_armor", "Armor", "Броня")
        reg("model_upgrade_lbl_parry", "Parry", "Парирование")
        reg("model_gear_default_item", "Item", "Предмет")

        reg("model_natural_bite", "Bite", "Зубы")
        reg("model_natural_claws", "Claws", "Когти")
        reg("model_natural_horns", "Horns", "Рога")
        reg("model_natural_weapon", "Natural Weapon", "Естественное оружие")
        reg("model_natural_default_dmg", "Str+d4", "Сил+d4")

        // --- Dice Roller ---
        reg("model_roll_run_detail_encumb", "Pace %1\$d + (d%2\$d [%3\$d] %4\$s → %5\$d) = %6\$d (encumb.)", "Шаг %1\$d + (d%2\$d [%3\$d] %4\$s → %5\$d) = %6\$d (перегруз)")
        reg("model_roll_run_detail", "Pace %1\$d + d%2\$d [%3\$d] = %4\$d", "Шаг %1\$d + d%2\$d [%3\$d] = %4\$d")
        reg("model_roll_run", "Run", "Бег")
        reg("model_roll_raise_title_suffix", " (Raise +1d6)", " (Подъём +1d6)")
        reg("model_roll_raise_d6_part", " + Raise d6 [%1\$s]", " + Подъём d6 [%1\$s]")
        reg("model_roll_shotgun_detail", "3d6 (short): [%1\$s]%2\$s%3\$s%4\$s = %5\$d • med. 2d6, long 1d6", "3d6 (ближняя): [%1\$s]%2\$s%3\$s%4\$s = %5\$d • ср. 2d6, дальн. 1d6")
        reg("model_roll_str_short", "Str", "Сил")
        reg("model_roll_raise_d6_label", "Raise d6", "Подъём d6")

        // --- Advancements ---
        reg("model_adv_err_attr_once_rank", "Attributes may only be raised once per Rank (%1\$s)", "Характеристику можно повышать 1 раз за ранг (%1\$s)")
        reg("model_adv_err_attr_legendary", "At Legendary rank, an Attribute can only be raised every other Advance", "На ранге Легенда характеристику можно повышать через одно повышение")
        reg("model_adv_err_racial_max", "Racial maximum reached (%1\$s)", "Достигнут расовый максимум (%1\$s)")
        reg("model_adv_err_pp_once_rank", "Power Points may only be taken once per Rank (%1\$s)", "Черту «Пункты Силы» можно брать 1 раз за ранг (%1\$s)")
        reg("model_adv_err_edge_owned", "Edge already acquired", "Черта уже получена")
        reg("model_adv_err_requires_ab", "Requires matching Arcane Background Edge", "Требуется соответствующий «Мистический дар»")
        reg("model_adv_err_untrained", "Untrained skill (use “2 Skills < Attr”)", "Навык не изучен (доступно во вкладке «2 навыка < Хар.»)")
        reg("model_adv_err_below_attr", "Below %1\$s (%2\$s)", "Ниже характеристики %1\$s (%2\$s)")
        reg("model_adv_err_at_or_above_attr", "Equal to or above %1\$s (%2\$s)", "Равен или выше %1\$s (%2\$s)")
        reg("model_adv_msg_deferred", "Advance #%1\$d deferred (%2\$s)", "Продвижение #%1\$d отложено (%2\$s)")
        reg("model_adv_err_not_editable", "Advance #%1\$d cannot be edited", "Продвижение #%1\$d недоступно для редактирования")
        reg("model_adv_err_edge_not_found", "Edge not found", "Черта не найдена")
        reg("model_adv_err_edge_unavailable", "Edge unavailable", "Черта недоступна")
        reg("model_adv_msg_edge_gained", "Advance #%1\$d: gained Edge \"%2\$s\"", "Продвижение #%1\$d: получена черта «%2\$s»")
        reg("model_adv_err_skill_not_found", "Skill not found", "Навык не найден")
        reg("model_adv_err_skill_unavailable", "Skill unavailable", "Навык недоступен")
        reg("model_adv_err_max_reached", "Maximum reached", "Достигнут максимум")
        reg("model_adv_msg_high_skill", "Advance #%1\$d: %2\$s %3\$s → %4\$s", "Продвижение #%1\$d: %2\$s %3\$s → %4\$s")
        reg("model_adv_err_two_distinct_skills", "Select two different skills", "Выберите два разных навыка")
        reg("model_adv_err_unavailable", "Unavailable", "Недоступно")
        reg("model_adv_msg_two_skills", "Advance #%1\$d: %2\$s & %3\$s raised", "Продвижение #%1\$d: повышены %2\$s и %3\$s")
        reg("model_adv_err_attr_unavailable", "Attribute unavailable", "Характеристика недоступна")
        reg("model_adv_msg_attr", "Advance #%1\$d: %2\$s %3\$s → %4\$s", "Продвижение #%1\$d: %2\$s %3\$s → %4\$s")
        reg("model_adv_err_minor_not_found", "Minor Hindrance not found on character", "Мелкий изъян не найден у персонажа")
        reg("model_adv_msg_minor_removed", "Advance #%1\$d: removed Minor Hindrance \"%2\$s\"", "Продвижение #%1\$d: убран мелкий изъян «%2\$s»")
        reg("model_adv_err_major_not_reducible", "This Major Hindrance cannot be reduced to Minor", "Этот крупный изъян нельзя понизить до мелкого")
        reg("model_adv_msg_major_reduced", "Advance #%1\$d: reduced \"%2\$s\" to Minor", "Продвижение #%1\$d: «%2\$s» понижен до мелкого")
        reg("model_adv_err_pair_distinct", "Two distinct deferred advances are required", "Требуются два разных отложенных повышения")
        reg("model_adv_err_pair_deferred", "Both advances must be deferred to remove a Major Hindrance", "Оба повышения должны быть отложенными для снятия крупного изъяна")
        reg("model_adv_err_major_not_found", "Major Hindrance not found on character", "Крупный изъян не найден у персонажа")
        reg("model_adv_msg_major_removed_pair", "Advances #%1\$d & #%2\$d: removed Major Hindrance \"%3\$s\"", "Повышения #%1\$d и #%2\$d: убран крупный изъян «%3\$s»")
        reg("model_adv_err_cancel_latest_only", "Only the latest deferred advance can be cancelled", "Отменить можно только крайнее отложенное повышение")
        reg("model_adv_msg_deferred_cancelled", "Deferred Advance #%1\$d cancelled", "Отложенное продвижение #%1\$d отменено")
        reg("model_adv_err_no_revert", "No advances to revert", "Нет продвижений для отката")
        reg("model_adv_msg_reverted", "Reverted Advance #%1\$d", "Откачено продвижение #%1\$d")
        reg("model_adv_desc_deferred", "Deferred (reward not selected yet)", "Отложено (награда ещё не выбрана)")
        reg("model_adv_desc_edge", "Gained Edge: %1\$s", "Получена черта: «%1\$s»")
        reg("model_adv_desc_skill_generic", "Raised skill", "Повышен навык")
        reg("model_adv_desc_skill", "Raised %1\$s: %2\$s → %3\$s", "Повышен навык «%1\$s»: %2\$s → %3\$s")
        reg("model_adv_skill_none", "none", "—")
        reg("model_adv_desc_two_skills", "Raised 2 skills: %1\$s", "Повышены 2 навыка: %1\$s")
        reg("model_adv_desc_attr", "Raised %1\$s: %2\$s → %3\$s", "Повышена характеристика «%1\$s»: %2\$s → %3\$s")
        reg("model_adv_desc_minor_removed", "Removed Minor Hindrance: %1\$s", "Убран мелкий изъян: «%1\$s»")
        reg("model_adv_desc_major_reduced", "Reduced Major Hindrance to Minor: %1\$s", "Крупный изъян «%1\$s» понижен до мелкого")
        reg("model_adv_desc_major_removed", "Removed Major Hindrance \"%1\$s\" (steps #%2\$d & #%3\$d)", "Убран крупный изъян «%1\$s» за шаги #%2\$d и #%3\$d")
        reg("model_adv_desc_completed", "Completed", "Выполнено")

        // --- Race & Gear Constructors ---
        reg("model_race_err_artificial_no_breath", "Incompatible with \"Doesn't Breathe\" (already included in Construct)", "Несовместимо с «Не дышит» (уже включено в «Искусственный»)")
        reg("model_race_err_no_breath_artificial", "Incompatible with \"Construct\" (already includes Doesn't Breathe)", "Несовместимо с «Искусственный» (уже не нуждается в дыхании)")
        reg("model_race_err_max_repeats", "Maximum selections reached (%1\$d/%2\$d)", "Достигнут лимит выбора (%1\$d/%2\$d)")
        reg("model_race_err_already_selected_target", "Already selected for this target", "Уже выбрано для этого параметра")
        reg("model_race_err_reduce_core_conflict", "Cannot reduce a Core Skill that already has a racial Skill gain", "Нельзя убрать базовый навык, уже выбранный в «Навык»")
        reg("model_race_err_gain_reduced_conflict", "Core Skill is marked as Reduced Core Skill", "Этот навык отмечен в «Меньше базовых навыков»")
        reg("model_race_immunity_poison", "Poison", "Яды")
        reg("model_race_immunity_disease", "Disease", "Болезни")
        reg("model_race_desc_attr_inc", "%1\$s starts one die type higher and max increases by +1 step.", "%1\$s начинается на ступень выше, предел возрастает на +1 ступень.")
        reg("model_race_desc_attr_pen_str_note", " Also applies to melee damage.", " Также применяется к урону в ближнем бою.")
        reg("model_race_desc_attr_pen", "%1\$d penalty to %2\$s Trait rolls.%3\$s", "Штраф %1\$d к проверкам «%2\$s».%3\$s")
        reg("model_race_desc_skill_d6", "%1\$s starts at d6 with maximum increased to d12+1.", "«%1\$s» стартует с d6, предел увеличен до d12+1.")
        reg("model_race_desc_skill_d4", "%1\$s starts at d4.", "«%1\$s» стартует с d4.")
        reg("model_race_desc_skill_bonus", "Permanent %1\$s bonus to %2\$s rolls.", "Постоянный бонус %1\$s к проверкам «%2\$s».")
        reg("model_race_desc_skill_penalty", "Permanent %1\$s penalty to %2\$s rolls.", "Штраф %1\$s к проверкам «%2\$s».")
        reg("model_race_desc_reduced_core", "Core skill %1\$s does not start at d4.", "Базовый навык «%1\$s» не начинается с d4.")
        reg("model_race_desc_power_first", "Grants Arcane Background (Gifted) and innate power: %1\$s — %2\$s", "Даёт «Мистический дар (Феномен)» и врождённую силу: %1\$s — %2\$s")
        reg("model_race_desc_power_next", "Innate power: %1\$s — %2\$s", "Врождённая сила: %1\$s — %2\$s")
        reg("model_race_desc_immunity_poison", "Complete immunity to all poisons.", "Абсолютный иммунитет ко всем ядам.")
        reg("model_race_desc_immunity_disease", "Complete immunity to all diseases.", "Абсолютный иммунитет ко всем болезням.")
        reg("model_race_desc_super_powers", "Arcane Background (Super Powers) + %1\$d power pts%2\$s.", "Мистический дар (Суперсилы) + %1\$d п. способности%2\$s.")
        reg("model_stat_pace", "Pace", "Шаг")
        reg("model_stat_toughness", "Toughness", "Стойкость")
        reg("model_stat_armor", "Armor", "Броня")
        reg("model_stat_parry", "Parry", "Защита")
        reg("model_stat_persuasion", "Persuasion", "Убеждение")
        reg("model_race_default_name", "Custom Race", "Пользовательская раса")
        reg("model_race_default_summary", "Custom constructed ancestry.", "Пользовательский народ.")
        reg("model_race_cost_badge", "%1\$s pt.", "%1\$s п.")

        reg("model_gear_full_body", "Full body", "Всё тело")
        reg("model_gear_err_name", "Enter item name", "Укажите название предмета")
        reg("model_gear_err_damage_melee", "Enter a valid damage formula (e.g. Str+d6)", "Укажите формулу урона (напр., Сил+d6)")
        reg("model_gear_err_damage_ranged", "Enter a valid damage formula (e.g. 2d6)", "Укажите формулу урона (напр., 2d6)")
        reg("model_gear_err_range", "Range must use Short/Med/Long format (e.g. 12/24/48)", "Дистанция должна быть в формате К/С/Д (напр., 12/24/48)")
        reg("model_gear_err_armor_bonus", "Armor bonus must be at least +1", "Бонус брони должен быть не меньше +1")
        reg("model_gear_err_coverage", "Select at least one protected body zone", "Выберите хотя бы одну зону защиты")
        reg("model_gear_err_shield_bonus", "Shield should grant at least +1 Parry", "Щит должен давать хотя бы +1 к Парированию")
        reg("model_gear_ctor_armor_summary", "Armor +%1\$d", "Броня +%1\$d")
        reg("model_gear_ctor_parry_summary", "Parry +%1\$d", "Парир. +%1\$d")

        // --- ViewModels ---
        reg("model_vm_folder_created", "Folder \"%1\$s\" created", "Папка «%1\$s» создана")
        reg("model_vm_err_create_folder", "Failed to create folder", "Не удалось создать папку")
        reg("model_vm_folder_updated", "Folder \"%1\$s\" updated", "Папка «%1\$s» обновлена")
        reg("model_vm_err_update_folder", "Failed to update folder", "Не удалось обновить папку")
        reg("model_vm_folder_deleted_moved", "Folder deleted and heroes moved", "Папка удалена, герои перенесены")
        reg("model_vm_err_delete_folder", "Failed to delete folder", "Не удалось удалить папку")
        reg("model_vm_folder_deleted_all", "Folder and its heroes deleted", "Папка и её персонажи удалены")
        reg("model_vm_no_folder", "No Folder", "Без папки")
        reg("model_vm_char_moved_folder", "Moved \"%1\$s\" to \"%2\$s\"", "Персонаж «%1\$s» перемещён в «%2\$s»")
        reg("model_vm_err_move_char", "Failed to move character", "Не удалось переместить персонажа")
        reg("model_vm_err_delete_char", "Error deleting character", "Ошибка удаления персонажа")
        reg("model_vm_copy_suffix", " (copy)", " (копия)")
        reg("model_vm_copy_created", "Created copy \"%1\$s\"", "Создана копия «%1\$s»")
        reg("model_vm_err_copy_char", "Error copying character", "Ошибка копирования персонажа")
        reg("model_vm_char_imported", "Imported hero \"%1\$s\"", "Персонаж «%1\$s» импортирован")
        reg("model_vm_err_import_json", "Failed to import JSON file", "Не удалось импортировать JSON-файл")
        reg("model_roster_err_load", "Failed to load characters", "Не удалось загрузить персонажей")

        reg("model_preset_knight_name", "Sir Roland", "Сэр Роланд")
        reg("model_preset_knight_concept", "Paladin Knight", "Рыцарь-паладин")
        reg("model_preset_knight_bg", "Wandering defender of the borderlands, sworn to a knightly order.", "Странствующий защитник границ, давший клятву ордену.")
        reg("model_preset_gunslinger_name", "Cassidy Kane", "Кэссиди Кейн")
        reg("model_preset_gunslinger_concept", "Ranger & Duelist", "Следопыт и дуэлянт")
        reg("model_preset_gunslinger_bg", "Quick and lucky bounty hunter from the frontier trails.", "Быстрая и удачливая охотница за головами с лесных трактов.")
        reg("model_preset_mystic_name", "Elias Vale", "Элиас Вейл")
        reg("model_preset_mystic_concept", "Arcane Scholar", "Маг-арканист")
        reg("model_preset_mystic_bg", "Researcher of forbidden tomes and arcane anomalies.", "Исследователь запретных фолиантов и аномалий.")

        reg("model_builder_dup_hindrances_removed", "Duplicate innate Hindrances removed", "Дублирующие расовые изъяны сняты")
        reg("model_builder_ancestry_edges_free", "Ancestry Edges are now granted free", "Расовые черты теперь даны бесплатно")
        reg("model_builder_hindrance_innate", "Hindrance \"%1\$s\" is already innate to this ancestry", "Изъян «%1\$s» уже есть у выбранной расы")
        reg("model_builder_err_max_hindrances", "Maximum 15 Hindrances on sheet", "Максимум 15 изъянов в листе")
        reg("model_builder_err_not_enough_hindr_pts", "Not enough free Hindrance points", "Недостаточно свободных очков Изъянов")
        reg("model_builder_err_pack_full", "Pack is full (max 60 items)", "Рюкзак переполнен (макс. 60 предметов)")
        reg("model_builder_err_enter_name", "Enter character name before creating", "Введите имя персонажа перед созданием")
        reg("model_builder_msg_char_created", "Character created and saved to JSON", "Персонаж создан и сохранён в JSON")
        reg("model_builder_err_create_char", "Failed to create character", "Не удалось создать персонажа")

        reg("model_gear_ctor_err_load", "Could not load gear item for editing", "Не удалось загрузить снаряжение для редактирования")
        reg("model_gear_ctor_default_melee_dmg", "Str+d6", "Сил+d6")
        reg("model_gear_ctor_msg_saved", "Gear \"%1\$s\" saved as a 3rd module", "Снаряжение «%1\$s» сохранено как модуль 3rd")
        reg("model_gear_ctor_err_save", "Failed to save gear", "Не удалось сохранить снаряжение")

        reg("model_race_ctor_err_load", "Could not load custom race for editing", "Не удалось загрузить расу для редактирования")
        reg("model_race_ctor_err_ability_name", "Enter a name for the custom ability", "Введите название особенности")
        reg("model_race_ctor_msg_ability_saved", "Racial ability “%1\$s” added to catalog with 3rd badge", "Особенность «%1\$s» добавлена в каталог с бейджем 3rd")
        reg("model_race_ctor_err_save_ability", "Failed to save custom ability", "Не удалось сохранить особенность")
        reg("model_race_ctor_err_race_name", "Enter a name for your race", "Введите название расы")
        reg("model_race_ctor_err_no_abilities", "Select at least one racial ability", "Выберите хотя бы одну особенность расы")
        reg("model_race_ctor_msg_race_saved", "Race \"%1\$s\" saved as a 3rd module", "Раса «%1\$s» сохранена как модуль 3rd")
        reg("model_race_ctor_err_save_race", "Failed to save race", "Не удалось сохранить расу")

        reg("model_sheet_vm_err_not_found", "Character not found", "Персонаж не найден")
        reg("model_sheet_vm_err_load", "Failed to load character sheet", "Не удалось загрузить лист персонажа")
        reg("model_sheet_vm_err_save_json", "Error saving JSON", "Ошибка сохранения в JSON")
        reg("model_sheet_vm_err_empty_name", "Character name cannot be empty", "Имя персонажа не может быть пустым")
        reg("model_sheet_vm_msg_renamed", "Character renamed to \"%s\"", "Персонаж переименован в «%s»")
        reg("model_sheet_vm_mod_bonus", "Bonus", "Бонус")
        reg("model_sheet_vm_mod_untrained", "Untrained %s", "Неизуч. %s")
        reg("model_sheet_vm_mod_skill", "Skill", "Навык")
        reg("model_sheet_vm_mod_item", "Mod %s", "Улучш. %s")
        reg("model_sheet_vm_mod_wounds", "Wounds %s", "Раны %s")
        reg("model_sheet_vm_mod_fatigue", "Fatigue %s", "Усталость %s")
        reg("model_sheet_vm_mod_distracted", "Distracted %s", "Отвлечён %s")
        reg("model_sheet_vm_mod_range", "Range %s", "Дистанция %s")
        reg("model_sheet_vm_ammo_magazine", "Magazine: %d/%d", "Магазин: %d/%d")
        reg("model_sheet_vm_ammo_empty_warn", "Out of ammo, reload required.", "Патроны закончились, нужна перезарядка.")
        reg("model_sheet_vm_ammo_last_warn", "Last round in magazine!", "Последний патрон в магазине!")
        reg("model_sheet_vm_err_out_of_ammo", "Shot failed: out of ammo (%s)", "Выстрел не удался: отсутствуют боеприпасы (%s)")
        reg("model_sheet_vm_ammo_spent", "Ammo: −%d (%d left)", "Боеприпасы: −%d (осталось %d)")
        reg("model_sheet_vm_range_note", "Range: %s (%d)", "Дистанция: %s (%d)")
        reg("model_sheet_vm_fallback_attack", "Attack", "Атака")
        reg("model_sheet_vm_fallback_fighting", "Fighting", "Драка")
        reg("model_sheet_vm_untrained_suffix", ", untrained", ", неизуч.")
        reg("model_sheet_vm_verb_attack", "Attack", "Попадание")
        reg("model_sheet_vm_verb_cast", "Cast", "Применение")
        reg("model_sheet_vm_msg_mag_full", "Magazine is already full (%d/%d)", "Магазин уже заряжен (%d/%d)")
        reg("model_sheet_vm_err_no_ammo_reload", "No ammo to reload (%s)", "Нет боеприпасов для перезарядки (%s)")
        reg("model_sheet_vm_msg_reloaded", "Reloaded: %s (%d/%d)", "Перезаряжено: %s (%d/%d)")
        reg("model_sheet_vm_msg_identity_updated", "Character details updated", "Данные персонажа обновлены")
        reg("model_sheet_vm_err_weapon_no_dmg", "Weapon \"%s\" has no rollable damage formula", "У оружия «%s» нет числовой формулы урона")
        reg("model_sheet_vm_msg_portrait_updated", "Portrait updated", "Портрет обновлён")
        reg("model_sheet_vm_err_portrait_save", "Failed to save portrait", "Не удалось сохранить портрет")
        reg("model_sheet_vm_msg_portrait_removed", "Portrait removed", "Портрет удалён")
        reg("model_sheet_vm_msg_purse_added", "Added $%d to Purse", "В Кошелёк добавлено $%d")
        reg("model_sheet_vm_msg_purse_emptied", "Purse emptied (had $%d)", "Кошелёк обнулён (было $%d)")
        reg("model_sheet_vm_msg_purse_spent", "Spent $%d from Purse", "Из Кошелька списано $%d")
        reg("model_sheet_vm_msg_purse_set", "Purse balance set to $%d", "Баланс Кошелька установлен: $%d")
        reg("model_sheet_vm_err_container_empty", "Enter container name", "Введите название категории")
        reg("model_sheet_vm_err_container_exists", "Container \"%s\" already exists", "Категория «%s» уже существует")
        reg("model_sheet_vm_msg_container_added", "Container \"%s\" added", "Категория «%s» добавлена")
        reg("model_sheet_vm_msg_container_deleted", "Container \"%s\" deleted", "Категория «%s» удалена")
        reg("model_sheet_vm_err_purse_insufficient", "Not enough money in Purse: need $%d, have $%d", "Недостаточно денег в Кошельке: нужно $%d, есть $%d")
        reg("model_sheet_vm_unit_pcs", "+%d pcs", "+%d шт.")
        reg("model_sheet_vm_msg_item_purchased", "Purchased: %s (%s, −$%d)", "Куплено: %s (%s, −$%d)")
        reg("model_sheet_vm_msg_item_added", "Added: %s (%s)", "Добавлено: %s (%s)")
        reg("model_sheet_vm_msg_shop_purchased", "Purchase complete (−$%d)", "Покупка завершена (−$%d)")
        reg("model_sheet_vm_msg_shop_sold", "Sold gear (+$%d)", "Снаряжение продано (+$%d)")
        reg("model_sheet_vm_msg_shop_exchanged", "Gear exchanged", "Снаряжение обновлено")
        reg("model_sheet_vm_msg_shop_loot", "Loot inventory updated", "Трофеи обновлены")
        reg("model_sheet_vm_msg_item_modified", "Updated: %s", "Модифицировано: %s")
        reg("model_sheet_vm_msg_item_reset", "Reset modifications: %s", "Модификации сброшены: %s")
        reg("model_sheet_vm_err_item_name_empty", "Enter item name", "Введите название предмета")
        reg("model_sheet_vm_msg_custom_purchased", "Purchased: %s ×%d (−$%d)", "Куплено: %s ×%d (−$%d)")
        reg("model_sheet_vm_msg_custom_added", "Added: %s ×%d", "Добавлено: %s ×%d")
        reg("model_sheet_vm_msg_item_removed", "Removed: %s", "Удалено: %s")
        reg("model_sheet_vm_msg_item_qty", "Quantity \"%s\": %d", "Количество «%s»: %d")
        reg("model_sheet_vm_msg_item_moved", "Moved to \"%s\"", "Перемещено в «%s»")
        reg("model_sheet_vm_msg_power_innate", "Power \"%s\" is innate to your ancestry", "Сила «%s» является врождённой особенностью расы")
        reg("model_sheet_vm_err_power_unavailable", "Power \"%s\" is unavailable", "Сила «%s» недоступна")
        reg("model_sheet_vm_msg_power_over_limit", "Added power \"%s\" (over limit: %d/%d)", "Добавлена сила «%s» (сверх лимита: %d/%d)")
        reg("model_sheet_vm_err_no_arcane_bg", "Arcane Background Edge required to cast powers", "Нет черты «Мистический дар» для сотворения сил")
        reg("model_sheet_vm_err_not_enough_pp", "Not enough Power Points: need %d PP, available %d PP", "Недостаточно Пунктов Силы: нужно %d ПС, доступно %d ПС")
        reg("model_sheet_vm_pp_spent", "Spent: −%d PP (%d left)", "Списано: −%d ПС (осталось %d)")
        reg("model_sheet_vm_err_power_no_dmg", "Power \"%s\" has no rollable damage formula", "У силы «%s» нет числовой формулы урона")
        reg("model_sheet_vm_err_no_bennies_pp", "Not enough Bennies to restore Power Points", "Недостаточно Фишек для восстановления Пунктов Силы")
        reg("model_sheet_vm_err_adv_apply", "Failed to apply advance", "Не удалось применить продвижение")
        reg("model_sheet_vm_err_adv_cancel", "Failed to cancel advance", "Не удалось отменить продвижение")
        reg("model_sheet_vm_err_adv_revert", "Failed to revert advance", "Не удалось откатить продвижение")

        // --- Two-Hands & Dual Attack ---
        reg("model_hands_err_dual_no_edge", "Requires Two-Fisted or Two-Gun Kid Edge", "Требуется черта «Два клинка» или «Два ствола»")
        reg("model_hands_err_dual_one_arm", "Dual attack is unavailable with the One Arm hindrance", "Парная атака недоступна с изъяном «Отсутствие руки»")
        reg("model_hands_err_dual_need_two_weapons", "Equip a weapon in both the Main Hand and Off-Hand", "Возьмите по оружию в ведущую и вторую руку")
        reg("model_hands_err_dual_shield", "Dual attack requires weapons in both hands (shields cannot attack)", "Для парной атаки нужно оружие в обеих руках (щит не атакует)")
        reg("model_hands_err_dual_skill_mismatch", "Equipped weapons do not match your Two-Fisted / Two-Gun Kid Edge", "Выбранное оружие не подходит под вашу черту «Два клинка» / «Два ствола»")
        reg("model_hands_err_one_arm_two_handed", "Cannot wield two-handed gear with the One Arm hindrance", "С изъяном «Отсутствие руки» нельзя использовать двуручное оружие")
        reg("model_hands_err_one_arm_off_hand", "Off-hand is unavailable with the One Arm hindrance", "Вторая рука недоступна с изъяном «Отсутствие руки»")
        reg("model_hands_dual_roll_title", "Dual Attack", "Парная атака")
        reg("model_hands_dual_detail_line", "%1\$s: %2\$s (%3\$d) • %4\$s: %5\$s (%6\$d)", "%1\$s: %2\$s (%3\$d) • %4\$s: %5\$s (%6\$d)")
        reg("model_hands_dual_breakdown", "%1\$s: %2\$s | %3\$s: %4\$s", "%1\$s: %2\$s | %3\$s: %4\$s")
        reg("model_hands_hand_main_full", "Main Hand", "Ведущая рука")
        reg("model_hands_hand_main_short", "Main", "Вед.")
        reg("model_hands_hand_off_full", "Off-Hand", "Вторая рука")
        reg("model_hands_hand_off_short", "Off", "2-я")
        reg("model_sheet_vm_mod_off_hand", "Off-hand %s", "Вторая рука %s")
        reg("model_sheet_vm_mod_off_hand_ambi", "Off-hand 0 (Ambidextrous)", "Вторая рука 0 (Амбидекстр)")
        reg("model_sheet_vm_err_weapon_on_belt", "Equip \"%s\" into a hand before attacking", "Возьмите «%s» в руку перед атакой")
        reg("model_sheet_vm_off_hand_note", "Off-hand (%d)", "Вторая рука (%d)")
        reg("model_sheet_vm_off_hand_ambi_note", "Off-hand (Ambidextrous: 0)", "Вторая рука (Амбидекстр: 0)")
    }
}
