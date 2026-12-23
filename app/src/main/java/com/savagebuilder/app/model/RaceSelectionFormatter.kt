package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.LocalizationCatalog

internal object RaceSelectionFormatter {

    fun formatSelectionTitle(
        selection: RaceAbilitySelection,
        lang: AppLanguage
    ): String {
        selection.customSpec?.let { return it.name }
        val tpl = SwadeRaceConstructorCatalog.templateById(selection.templateId)
            ?: return SwadeCatalog.abilityById(selection.templateId)?.name(lang) ?: selection.templateId
        val base = tpl.name(lang)
        return when (tpl.paramType) {
            RaceAbilityParamType.ATTRIBUTE_INCREASE,
            RaceAbilityParamType.ATTRIBUTE_PENALTY -> {
                val attr = selection.targetId?.let { SwadeAttribute.fromId(it) }
                if (attr != null) "$base (${attr.title(lang)})" else base
            }
            RaceAbilityParamType.SKILL_GAIN,
            RaceAbilityParamType.SKILL_BONUS,
            RaceAbilityParamType.SKILL_PENALTY,
            RaceAbilityParamType.REDUCED_CORE_SKILL -> {
                val skill = selection.targetId?.let { SwadeCatalog.skillById(it) }
                if (skill != null) "$base (${skill.name(lang)})" else base
            }
            RaceAbilityParamType.EDGE -> {
                val edge = selection.targetId?.let { SwadeCatalog.edgeById(it) }
                if (edge != null) "$base: ${edge.name(lang)}" else base
            }
            RaceAbilityParamType.HINDRANCE -> {
                val h = selection.targetId?.let { SwadeCatalog.hindranceById(it) }
                if (h != null) "$base: ${h.name(lang)}" else base
            }
            RaceAbilityParamType.POWER -> {
                val p = selection.targetId?.let { SwadeCatalog.powerById(it) }
                if (p != null) "$base: ${p.name(lang)}" else base
            }
            RaceAbilityParamType.IMMUNITY -> {
                val immLabel = when (selection.targetId) {
                    "poison" -> LocalizationCatalog.tr("model_race_immunity_poison", "Poison", "Яды", lang)
                    "disease" -> LocalizationCatalog.tr("model_race_immunity_disease", "Disease", "Болезни", lang)
                    else -> selection.targetId.orEmpty()
                }
                if (immLabel.isNotBlank()) "$base ($immLabel)" else base
            }
            RaceAbilityParamType.TIERED -> {
                val tier = tpl.tiers.firstOrNull { it.key == selection.tierKey }
                if (tier != null) "$base — ${tier.label(lang)}" else base
            }
            RaceAbilityParamType.SUPER_POWERS,
            RaceAbilityParamType.FOCUS_TEXT -> {
                val focus = selection.focusText?.trim().orEmpty()
                if (focus.isNotBlank()) "$base ($focus)" else base
            }
            RaceAbilityParamType.NONE -> base
        }
    }

    fun formatSelectionDescription(
        selection: RaceAbilitySelection,
        allSelections: List<RaceAbilitySelection>,
        lang: AppLanguage
    ): String {
        selection.customSpec?.let { spec ->
            val effectsText = formatEffectsSummary(spec.effects, lang)
            return if (effectsText.isBlank()) {
                spec.description.ifBlank { spec.name }
            } else if (spec.description.isBlank()) {
                effectsText
            } else {
                "${spec.description} ($effectsText)"
            }
        }
        val tpl = SwadeRaceConstructorCatalog.templateById(selection.templateId)
        if (tpl == null) {
            val abDef = SwadeCatalog.abilityById(selection.templateId) ?: return ""
            val rawDesc = abDef.description(lang)
            val effectsText = formatEffectsSummary(abDef.effects, lang)
            return if (effectsText.isBlank()) {
                rawDesc.ifBlank { abDef.name(lang) }
            } else if (rawDesc.isBlank()) {
                effectsText
            } else {
                "$rawDesc ($effectsText)"
            }
        }
        val cost = SwadeRaceConstructorEngine.computeSelectionCost(selection, allSelections)
        return when (tpl.paramType) {
            RaceAbilityParamType.ATTRIBUTE_INCREASE -> {
                val attr = selection.targetId?.let { SwadeAttribute.fromId(it) }?.title(lang) ?: ""
                LocalizationCatalog.tr(
                    key = "model_race_desc_attr_inc",
                    defaultEn = "%1\$s starts one die type higher and max increases by +1 step.",
                    legacyRu = "%1\$s начинается на ступень выше, предел возрастает на +1 ступень.",
                    lang = lang,
                    attr
                )
            }
            RaceAbilityParamType.ATTRIBUTE_PENALTY -> {
                val attr = selection.targetId?.let { SwadeAttribute.fromId(it) }
                val penalty = if (selection.tierKey == "attr_pen_2") -2 else -1
                val attrTitle = attr?.title(lang).orEmpty()
                val strNote = if (attr == SwadeAttribute.STRENGTH) {
                    LocalizationCatalog.tr(
                        key = "model_race_desc_attr_pen_str_note",
                        defaultEn = " Also applies to melee damage.",
                        legacyRu = " Также применяется к урону в ближнем бою.",
                        lang = lang
                    )
                } else ""
                LocalizationCatalog.tr(
                    key = "model_race_desc_attr_pen",
                    defaultEn = "%1\$d penalty to %2\$s Trait rolls.%3\$s",
                    legacyRu = "Штраф %1\$d к проверкам «%2\$s».%3\$s",
                    lang = lang,
                    penalty,
                    attrTitle,
                    strNote
                )
            }
            RaceAbilityParamType.SKILL_GAIN -> {
                val skill = selection.targetId?.let { SwadeCatalog.skillById(it) }
                val sName = skill?.name(lang).orEmpty()
                if (skill?.isCore == true || selection.tierKey == "skill_d6_max") {
                    LocalizationCatalog.tr(
                        key = "model_race_desc_skill_d6",
                        defaultEn = "%1\$s starts at d6 with maximum increased to d12+1.",
                        legacyRu = "«%1\$s» стартует с d6, предел увеличен до d12+1.",
                        lang = lang,
                        sName
                    )
                } else {
                    LocalizationCatalog.tr(
                        key = "model_race_desc_skill_d4",
                        defaultEn = "%1\$s starts at d4.",
                        legacyRu = "«%1\$s» стартует с d4.",
                        lang = lang,
                        sName
                    )
                }
            }
            RaceAbilityParamType.SKILL_BONUS -> {
                val sName = selection.targetId?.let { SwadeCatalog.skillById(it)?.name(lang) }.orEmpty()
                val bonus = if (selection.tierKey == "skill_mod_2") "+2" else "+1"
                LocalizationCatalog.tr(
                    key = "model_race_desc_skill_bonus",
                    defaultEn = "Permanent %1\$s bonus to %2\$s rolls.",
                    legacyRu = "Постоянный бонус %1\$s к проверкам «%2\$s».",
                    lang = lang,
                    bonus,
                    sName
                )
            }
            RaceAbilityParamType.SKILL_PENALTY -> {
                val sName = selection.targetId?.let { SwadeCatalog.skillById(it)?.name(lang) }.orEmpty()
                val pen = if (selection.tierKey == "skill_pen_2") "−2" else "−1"
                LocalizationCatalog.tr(
                    key = "model_race_desc_skill_penalty",
                    defaultEn = "Permanent %1\$s penalty to %2\$s rolls.",
                    legacyRu = "Штраф %1\$s к проверкам «%2\$s».",
                    lang = lang,
                    pen,
                    sName
                )
            }
            RaceAbilityParamType.REDUCED_CORE_SKILL -> {
                val sName = selection.targetId?.let { SwadeCatalog.skillById(it)?.name(lang) }.orEmpty()
                LocalizationCatalog.tr(
                    key = "model_race_desc_reduced_core",
                    defaultEn = "Core skill %1\$s does not start at d4.",
                    legacyRu = "Базовый навык «%1\$s» не начинается с d4.",
                    lang = lang,
                    sName
                )
            }
            RaceAbilityParamType.EDGE -> {
                val edge = selection.targetId?.let { SwadeCatalog.edgeById(it) }
                edge?.description(lang) ?: tpl.description(lang)
            }
            RaceAbilityParamType.HINDRANCE -> {
                val h = selection.targetId?.let { SwadeCatalog.hindranceById(it) }
                if (h != null) "${h.level.title(lang)}: ${h.description(lang)}" else tpl.description(lang)
            }
            RaceAbilityParamType.POWER -> {
                val p = selection.targetId?.let { SwadeCatalog.powerById(it) }
                if (p != null) {
                    if (cost >= 2) {
                        LocalizationCatalog.tr(
                            key = "model_race_desc_power_first",
                            defaultEn = "Grants Arcane Background (Gifted) and innate power: %1\$s — %2\$s",
                            legacyRu = "Даёт «Мистический дар (Феномен)» и врождённую силу: %1\$s — %2\$s",
                            lang = lang,
                            p.name(lang),
                            p.summary(lang)
                        )
                    } else {
                        LocalizationCatalog.tr(
                            key = "model_race_desc_power_next",
                            defaultEn = "Innate power: %1\$s — %2\$s",
                            legacyRu = "Врождённая сила: %1\$s — %2\$s",
                            lang = lang,
                            p.name(lang),
                            p.summary(lang)
                        )
                    }
                } else {
                    tpl.description(lang)
                }
            }
            RaceAbilityParamType.TIERED -> {
                val tier = tpl.tiers.firstOrNull { it.key == selection.tierKey }
                tier?.detail(lang)?.ifBlank { tpl.description(lang) } ?: tpl.description(lang)
            }
            RaceAbilityParamType.IMMUNITY -> {
                when (selection.targetId) {
                    "poison" -> LocalizationCatalog.tr(
                        key = "model_race_desc_immunity_poison",
                        defaultEn = "Complete immunity to all poisons.",
                        legacyRu = "Абсолютный иммунитет ко всем ядам.",
                        lang = lang
                    )
                    "disease" -> LocalizationCatalog.tr(
                        key = "model_race_desc_immunity_disease",
                        defaultEn = "Complete immunity to all diseases.",
                        legacyRu = "Абсолютный иммунитет ко всем болезням.",
                        lang = lang
                    )
                    else -> tpl.description(lang)
                }
            }
            RaceAbilityParamType.SUPER_POWERS -> {
                val extra = (cost - 2).coerceAtLeast(1)
                val focus = selection.focusText?.trim().orEmpty()
                val focusPart = if (focus.isNotBlank()) ": $focus" else ""
                LocalizationCatalog.tr(
                    key = "model_race_desc_super_powers",
                    defaultEn = "Arcane Background (Super Powers) + %1\$d power pts%2\$s.",
                    legacyRu = "Мистический дар (Суперсилы) + %1\$d п. способности%2\$s.",
                    lang = lang,
                    extra,
                    focusPart
                )
            }
            RaceAbilityParamType.FOCUS_TEXT -> {
                val focus = selection.focusText?.trim().orEmpty()
                if (focus.isNotBlank()) "$focus — ${tpl.description(lang)}" else tpl.description(lang)
            }
            RaceAbilityParamType.NONE -> tpl.description(lang)
        }
    }

    fun formatEffectsSummary(effects: List<StatEffect>, lang: AppLanguage): String {
        return effects.mapNotNull { eff ->
            val v = eff.value.toInt()
            if (v == 0) return@mapNotNull null
            val sign = if (v > 0) "+$v" else "$v"
            when {
                eff.key == "derived:pace" ->
                    "$sign ${LocalizationCatalog.tr("model_stat_pace", "Pace", "Шаг", lang)}"
                eff.key == "derived:toughness" ->
                    "$sign ${LocalizationCatalog.tr("model_stat_toughness", "Toughness", "Стойкость", lang)}"
                eff.key == "derived:armor" ->
                    "$sign ${LocalizationCatalog.tr("model_stat_armor", "Armor", "Броня", lang)}"
                eff.key == "derived:parry" ->
                    "$sign ${LocalizationCatalog.tr("model_stat_parry", "Parry", "Защита", lang)}"
                eff.key == "derived:persuasion" ->
                    "$sign ${LocalizationCatalog.tr("model_stat_persuasion", "Persuasion", "Убеждение", lang)}"
                eff.key.startsWith("skill:") -> {
                    val skillName = SwadeCatalog.skillById(eff.key.removePrefix("skill:"))?.name(lang) ?: ""
                    if (skillName.isNotBlank()) "$sign $skillName" else null
                }
                else -> null
            }
        }.joinToString(", ")
    }

    fun buildAutoSummary(selections: List<RaceAbilitySelection>, lang: AppLanguage): String {
        if (selections.isEmpty()) {
            return LocalizationCatalog.tr(
                key = "model_race_default_summary",
                defaultEn = "Custom constructed ancestry.",
                legacyRu = "Пользовательский народ.",
                lang = lang
            )
        }
        val names = selections.map { formatSelectionTitle(it, lang) }.distinct().take(4)
        val suffix = if (selections.size > 4) "…" else ""
        return names.joinToString(", ") + suffix
    }

    fun formatCostBadge(costPoints: Int, lang: AppLanguage): String {
        val signed = when {
            costPoints > 0 -> "+$costPoints"
            costPoints < 0 -> "−${-costPoints}"
            else -> "0"
        }
        return LocalizationCatalog.tr(
            key = "model_race_cost_badge",
            defaultEn = "%1\$s pt.",
            legacyRu = "%1\$s п.",
            lang = lang,
            signed
        )
    }
}
