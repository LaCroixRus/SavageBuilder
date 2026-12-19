package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import java.util.UUID

data class CustomRaceAbilitySpec(
    val customId: String,
    val name: String,
    val description: String,
    val polarity: String,
    val costMagnitude: Int,
    val maxRepeats: Int?,
    val effects: List<StatEffect> = emptyList()
) {
    val signedCost: Int
        get() = if (polarity == "negative") -costMagnitude.coerceAtLeast(1) else costMagnitude.coerceAtLeast(1)
}

data class RaceAbilitySelection(
    val uid: String = UUID.randomUUID().toString(),
    val templateId: String,
    val targetId: String? = null,
    val tierKey: String? = null,
    val focusText: String? = null,
    val customSpec: CustomRaceAbilitySpec? = null
) {
    val isCustom: Boolean get() = customSpec != null

    val polarity: String
        get() = customSpec?.polarity
            ?: SwadeRaceConstructorCatalog.templateById(templateId)?.polarity
            ?: SwadeCatalog.abilityById(templateId)?.polarity
            ?: "positive"
}

data class RaceBudgetSummary(
    val startingBudget: Int = 2,
    val positivePointsSpent: Int = 0,
    val negativePointsGained: Int = 0,
    val netCost: Int = 0,
    val remaining: Int = 2,
    val isBalanced: Boolean = false
)

data class ConstructedRaceDraft(
    val moduleId: String?,
    val raceName: String,
    val raceSummary: String,
    val selections: List<RaceAbilitySelection>
)

object SwadeRaceConstructorEngine {

    const val STARTING_BUDGET = 2
    private val DIE_LADDER = listOf(4, 6, 8, 10, 12, 13, 14)

    fun edgePointCost(edge: SwadeEdgeDef): Int {
        val highestRank = edge.requirements
            .mapNotNull { it as? EdgeRequirement.RankReq }
            .maxOfOrNull { it.minRank.ordinal }
            ?: 0
        return when (highestRank) {
            0 -> 2 // Novice
            1 -> 3 // Seasoned
            2 -> 4 // Veteran
            else -> 5 // Heroic (max 5 per SWADE rules)
        }
    }

    fun isEdgeEligibleForRacialGrant(edge: SwadeEdgeDef): Boolean {
        val highestRank = edge.requirements
            .mapNotNull { it as? EdgeRequirement.RankReq }
            .maxOfOrNull { it.minRank.ordinal }
            ?: 0
        return highestRank <= SwadeRank.HEROIC.ordinal
    }

    fun templateFromAbilityDef(def: SwadeAbilityDef): RaceAbilityTemplate {
        val signed = CustomTraitModuleBuilder.abilitySignedCost(def)
        val costRu = def.costPointsLabel.ifBlank { formatCostBadge(signed, AppLanguage.RU) }
        val costEn = def.costPointsLabelEn.ifBlank { formatCostBadge(signed, AppLanguage.EN) }
        return RaceAbilityTemplate(
            id = def.id,
            polarity = if (def.polarity == "negative") "negative" else "positive",
            maxRepeats = def.maxRepeats,
            baseCostPoints = signed,
            costLabelRu = costRu,
            costLabelEn = costEn,
            nameRu = def.nameRu,
            nameEn = def.nameEn.ifBlank { def.nameRu },
            descriptionRu = def.descriptionRu,
            descriptionEn = def.descriptionEn.ifBlank { def.descriptionRu },
            paramType = RaceAbilityParamType.NONE,
            isBuiltinTemplate = false
        )
    }

    fun computeSelectionCost(
        selection: RaceAbilitySelection,
        allSelections: List<RaceAbilitySelection>
    ): Int {
        selection.customSpec?.let { return it.signedCost }
        val template = SwadeRaceConstructorCatalog.templateById(selection.templateId)
        if (template == null) {
            val catalogAbility = SwadeCatalog.abilityById(selection.templateId) ?: return 0
            return CustomTraitModuleBuilder.abilitySignedCost(catalogAbility)
        }
        return when (template.paramType) {
            RaceAbilityParamType.NONE -> template.baseCostPoints
            RaceAbilityParamType.ATTRIBUTE_INCREASE -> 2
            RaceAbilityParamType.ATTRIBUTE_PENALTY -> if (selection.tierKey == "attr_pen_2") -3 else -2
            RaceAbilityParamType.SKILL_GAIN -> {
                val skill = selection.targetId?.let { SwadeCatalog.skillById(it) }
                if (skill?.isCore == true) 1
                else if (selection.tierKey == "skill_d6_max") 2 else 1
            }
            RaceAbilityParamType.SKILL_BONUS -> if (selection.tierKey == "skill_mod_2") 2 else 1
            RaceAbilityParamType.SKILL_PENALTY -> if (selection.tierKey == "skill_pen_2") -2 else -1
            RaceAbilityParamType.REDUCED_CORE_SKILL -> -1
            RaceAbilityParamType.EDGE -> {
                val edge = selection.targetId?.let { SwadeCatalog.edgeById(it) }
                if (edge != null) edgePointCost(edge) else 2
            }
            RaceAbilityParamType.HINDRANCE -> {
                val h = selection.targetId?.let { SwadeCatalog.hindranceById(it) }
                if (h?.level == HindranceSeverity.MAJOR) -2 else -1
            }
            RaceAbilityParamType.POWER -> {
                val firstPowerUid = allSelections
                    .firstOrNull { it.templateId == "swade_core:ability_supernatural_power" }
                    ?.uid
                if (firstPowerUid == null || selection.uid == firstPowerUid) 2 else 1
            }
            RaceAbilityParamType.TIERED -> {
                val tier = template.tiers.firstOrNull { it.key == selection.tierKey }
                tier?.costPoints ?: template.baseCostPoints
            }
            RaceAbilityParamType.IMMUNITY -> 1
            RaceAbilityParamType.SUPER_POWERS -> {
                val extra = selection.tierKey?.removePrefix("super_")?.toIntOrNull()?.coerceIn(1, 20) ?: 1
                2 + extra
            }
            RaceAbilityParamType.FOCUS_TEXT -> template.baseCostPoints
        }
    }

    fun calculateBudget(selections: List<RaceAbilitySelection>): RaceBudgetSummary {
        var pos = 0
        var neg = 0
        for (sel in selections) {
            val cost = computeSelectionCost(sel, selections)
            if (cost >= 0) pos += cost else neg += (-cost)
        }
        val net = pos - neg
        val remaining = STARTING_BUDGET - net
        return RaceBudgetSummary(
            startingBudget = STARTING_BUDGET,
            positivePointsSpent = pos,
            negativePointsGained = neg,
            netCost = net,
            remaining = remaining,
            isBalanced = remaining == 0
        )
    }

    fun countForTemplate(selections: List<RaceAbilitySelection>, templateId: String): Int =
        selections.count { it.templateId == templateId }

    fun canAddSelection(
        selections: List<RaceAbilitySelection>,
        template: RaceAbilityTemplate,
        targetId: String? = null,
        editingUid: String? = null,
        lang: AppLanguage = AppLanguageHolder.current
    ): Pair<Boolean, String?> {
        val others = if (editingUid == null) selections else selections.filterNot { it.uid == editingUid }

        if (template.id == "swade_core:ability_artificial" &&
            others.any { it.templateId == "swade_core:ability_no_breath" }
        ) {
            return false to LocalizationCatalog.tr(
                key = "model_race_err_artificial_no_breath",
                defaultEn = "Incompatible with \"Doesn't Breathe\" (already included in Construct)",
                legacyRu = "Несовместимо с «Не дышит» (уже включено в «Искусственный»)",
                lang = lang
            )
        }
        if (template.id == "swade_core:ability_no_breath" &&
            others.any { it.templateId == "swade_core:ability_artificial" }
        ) {
            return false to LocalizationCatalog.tr(
                key = "model_race_err_no_breath_artificial",
                defaultEn = "Incompatible with \"Construct\" (already includes Doesn't Breathe)",
                legacyRu = "Несовместимо с «Искусственный» (уже не нуждается в дыхании)",
                lang = lang
            )
        }

        val maxRepeats = template.maxRepeats
        if (maxRepeats != null) {
            val existingCount = others.count { it.templateId == template.id }
            if (existingCount >= maxRepeats) {
                return false to LocalizationCatalog.tr(
                    key = "model_race_err_max_repeats",
                    defaultEn = "Maximum selections reached (%1\$d/%2\$d)",
                    legacyRu = "Достигнут лимит выбора (%1\$d/%2\$d)",
                    lang = lang,
                    existingCount,
                    maxRepeats
                )
            }
        }

        val perTarget = template.perTargetLimit
        if (perTarget != null && !targetId.isNullOrBlank()) {
            val targetCount = others.count { it.templateId == template.id && it.targetId == targetId }
            if (targetCount >= perTarget) {
                return false to LocalizationCatalog.tr(
                    key = "model_race_err_already_selected_target",
                    defaultEn = "Already selected for this target",
                    legacyRu = "Уже выбрано для этого параметра",
                    lang = lang
                )
            }
        }

        if (template.id == "swade_core:ability_fewer_core_skills" && !targetId.isNullOrBlank()) {
            val hasGain = others.any {
                it.templateId == "swade_core:ability_skill_bonus" && it.targetId == targetId
            }
            if (hasGain) {
                return false to LocalizationCatalog.tr(
                    key = "model_race_err_reduce_core_conflict",
                    defaultEn = "Cannot reduce a Core Skill that already has a racial Skill gain",
                    legacyRu = "Нельзя убрать базовый навык, уже выбранный в «Навык»",
                    lang = lang
                )
            }
        }
        if (template.id == "swade_core:ability_skill_bonus" && !targetId.isNullOrBlank()) {
            val hasReduced = others.any {
                it.templateId == "swade_core:ability_fewer_core_skills" && it.targetId == targetId
            }
            if (hasReduced) {
                return false to LocalizationCatalog.tr(
                    key = "model_race_err_gain_reduced_conflict",
                    defaultEn = "Core Skill is marked as Reduced Core Skill",
                    legacyRu = "Этот навык отмечен в «Меньше базовых навыков»",
                    lang = lang
                )
            }
        }

        return true to null
    }

    fun formatSelectionTitle(
        selection: RaceAbilitySelection,
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        selection.customSpec?.let { return it.name }
        val tpl = SwadeRaceConstructorCatalog.templateById(selection.templateId)
            ?: return SwadeCatalog.abilityById(selection.templateId)?.name(lang) ?: selection.templateId
        val base = tpl.name(lang)
        val en = lang == AppLanguage.EN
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
            RaceAbilityParamType.SUPER_POWERS -> {
                val focus = selection.focusText?.trim().orEmpty()
                if (focus.isNotBlank()) "$base ($focus)" else base
            }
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
        lang: AppLanguage = AppLanguageHolder.current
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
        val cost = computeSelectionCost(selection, allSelections)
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

    fun compileAncestryModule(
        existingModuleId: String?,
        raceName: String,
        raceSummary: String,
        selections: List<RaceAbilitySelection>
    ): CustomModulePackage {
        val defaultName = LocalizationCatalog.tr("model_race_default_name", "Custom Race", "Пользовательская раса")
        val cleanName = raceName.trim().take(60).ifBlank { defaultName }
        val cleanSummary = raceSummary.trim().take(400).ifBlank {
            buildAutoSummary(selections, AppLanguageHolder.current)
        }

        val slug = SwadeIdUtils.buildSafeAsciiSlug(
            raw = cleanName,
            maxLength = 24,
            fallbackPrefix = "race"
        )
        val moduleId = existingModuleId?.takeIf { it.isNotBlank() } ?: "custom_race_$slug"
        val ancestryId = "$moduleId:race"

        val attrStarts = linkedMapOf<SwadeAttribute, Int>()
        val attrMaxOverrides = linkedMapOf<SwadeAttribute, Int>()
        val attrPenalties = linkedMapOf<SwadeAttribute, Int>()
        val skillStarts = linkedMapOf<String, Int>()
        val skillMaxOverrides = linkedMapOf<String, Int>()
        val skillModifiers = linkedMapOf<String, Int>()
        val disabledCoreSkills = linkedSetOf<String>()
        val racialEdgeIds = mutableListOf<String>()
        val racialHindranceIds = mutableListOf<String>()
        val racialPowerIds = mutableListOf<String>()

        var bonusEdges = 0
        var paceModifier = 0
        var toughnessModifier = 0
        var naturalArmor = 0
        var persuasionModifier = 0
        var parryModifier = 0
        var sizeModifier = 0
        var runningDieModifier = 0
        var strengthMaxBonusSteps = 0

        val customAbilityDefs = linkedMapOf<String, SwadeAbilityDef>()
        val entries = mutableListOf<RacialAbilityEntry>()

        for (sel in selections) {
            val signedCost = computeSelectionCost(sel, selections)
            val custom = sel.customSpec
            if (custom != null) {
                val defId = "$moduleId:${custom.customId}"
                customAbilityDefs.putIfAbsent(
                    defId,
                    SwadeAbilityDef(
                        id = defId,
                        nameRu = custom.name,
                        nameEn = custom.name,
                        descriptionRu = custom.description.ifBlank { custom.name },
                        descriptionEn = custom.description.ifBlank { custom.name },
                        origin = "constructor",
                        polarity = custom.polarity,
                        maxRepeats = custom.maxRepeats,
                        costPointsLabel = formatCostBadge(signedCost, AppLanguage.RU),
                        costPointsLabelEn = formatCostBadge(signedCost, AppLanguage.EN),
                        effects = custom.effects
                    )
                )
                for (eff in custom.effects) {
                    val delta = eff.value.toInt()
                    when {
                        eff.key == "derived:pace" -> paceModifier += delta
                        eff.key == "derived:toughness" -> toughnessModifier += delta
                        eff.key == "derived:armor" -> naturalArmor += delta
                        eff.key == "derived:parry" -> parryModifier += delta
                        eff.key == "derived:persuasion" -> persuasionModifier += delta
                        eff.key.startsWith("skill:") -> {
                            val sId = eff.key.removePrefix("skill:")
                            skillModifiers[sId] = (skillModifiers[sId] ?: 0) + delta
                        }
                    }
                }
                val summaryEffectsRu = formatEffectsSummary(custom.effects, AppLanguage.RU)
                val summaryEffectsEn = formatEffectsSummary(custom.effects, AppLanguage.EN)
                val descRu = listOf(custom.description.trim(), summaryEffectsRu).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { custom.name }
                val descEn = listOf(custom.description.trim(), summaryEffectsEn).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { custom.name }
                entries += RacialAbilityEntry(
                    abilityId = defId,
                    nameRu = custom.name,
                    nameEn = custom.name,
                    descriptionRu = descRu,
                    descriptionEn = descEn,
                    polarity = custom.polarity,
                    costPoints = signedCost,
                    maxRepeats = custom.maxRepeats,
                    customEffects = custom.effects,
                    isCustomAbility = true
                )
                continue
            }

            val tpl = SwadeRaceConstructorCatalog.templateById(sel.templateId)
            if (tpl == null) {
                val abDef = SwadeCatalog.abilityById(sel.templateId) ?: continue
                for (eff in abDef.effects) {
                    val delta = eff.value.toInt()
                    when {
                        eff.key == "derived:pace" -> paceModifier += delta
                        eff.key == "derived:toughness" -> toughnessModifier += delta
                        eff.key == "derived:armor" -> naturalArmor += delta
                        eff.key == "derived:parry" -> parryModifier += delta
                        eff.key == "derived:persuasion" -> persuasionModifier += delta
                        eff.key.startsWith("skill:") -> {
                            val sId = eff.key.removePrefix("skill:")
                            skillModifiers[sId] = (skillModifiers[sId] ?: 0) + delta
                        }
                    }
                }
                val summaryEffectsRu = formatEffectsSummary(abDef.effects, AppLanguage.RU)
                val summaryEffectsEn = formatEffectsSummary(abDef.effects, AppLanguage.EN)
                val descRu = listOf(abDef.descriptionRu.trim(), summaryEffectsRu)
                    .filter { it.isNotBlank() }.joinToString(" • ").ifBlank { abDef.nameRu }
                val descEn = listOf(abDef.description(AppLanguage.EN).trim(), summaryEffectsEn)
                    .filter { it.isNotBlank() }.joinToString(" • ").ifBlank { abDef.name(AppLanguage.EN) }
                entries += RacialAbilityEntry(
                    abilityId = abDef.id,
                    nameRu = abDef.nameRu,
                    nameEn = abDef.nameEn.ifBlank { abDef.nameRu },
                    descriptionRu = descRu,
                    descriptionEn = descEn,
                    polarity = if (abDef.polarity == "negative") "negative" else "positive",
                    costPoints = signedCost,
                    maxRepeats = abDef.maxRepeats,
                    customEffects = abDef.effects,
                    isCustomAbility = true
                )
                continue
            }
            var naturalDmgRu: String? = null
            var naturalDmgEn: String? = null
            var effectiveTargetId = sel.targetId

            when (sel.templateId) {
                "swade_core:ability_adaptable" -> bonusEdges += 1
                "swade_core:ability_armor" -> naturalArmor += 2
                "swade_core:ability_parry_bonus" -> parryModifier += 1
                "swade_core:ability_weak_parry" -> parryModifier -= 1
                "swade_core:ability_tough" -> toughnessModifier += 1
                "swade_core:ability_frail" -> toughnessModifier -= 1
                "swade_core:ability_size_increase" -> {
                    sizeModifier += 1
                    toughnessModifier += 1
                    strengthMaxBonusSteps += 1
                }
                "swade_core:ability_size_reduction" -> {
                    sizeModifier -= 1
                    toughnessModifier -= 1
                }
                "swade_core:ability_speed" -> {
                    paceModifier += 2
                    runningDieModifier += 1
                }
                "swade_core:ability_short_stride" -> {
                    if (sel.tierKey == "short_pace_2") {
                        paceModifier -= 3
                        runningDieModifier -= 1
                    } else {
                        paceModifier -= 1
                        runningDieModifier -= 1
                    }
                }
                "swade_core:ability_bite" -> {
                    naturalDmgRu = "Сил+d4"
                    naturalDmgEn = "Str+d4"
                }
                "swade_core:ability_horns" -> {
                    if (sel.tierKey == "horns_2") {
                        naturalDmgRu = "Сил+d6"
                        naturalDmgEn = "Str+d6"
                    } else {
                        naturalDmgRu = "Сил+d4"
                        naturalDmgEn = "Str+d4"
                    }
                }
                "swade_core:ability_claws" -> {
                    when (sel.tierKey) {
                        "claws_3_d6", "claws_4" -> {
                            naturalDmgRu = "Сил+d6"
                            naturalDmgEn = "Str+d6"
                        }
                        else -> {
                            naturalDmgRu = "Сил+d4"
                            naturalDmgEn = "Str+d4"
                        }
                    }
                }
                "swade_core:ability_outstanding_attribute" -> {
                    val attr = sel.targetId?.let { SwadeAttribute.fromId(it) }
                    if (attr != null) {
                        val curStart = attrStarts[attr] ?: 4
                        val idx = DIE_LADDER.indexOf(curStart).coerceAtLeast(0)
                        attrStarts[attr] = DIE_LADDER[(idx + 1).coerceAtMost(DIE_LADDER.lastIndex)]
                        val curMax = attrMaxOverrides[attr] ?: 12
                        attrMaxOverrides[attr] = (curMax + 1).coerceAtMost(14)
                    }
                }
                "swade_core:ability_attribute_penalty" -> {
                    val attr = sel.targetId?.let { SwadeAttribute.fromId(it) }
                    if (attr != null) {
                        val pen = if (sel.tierKey == "attr_pen_2") -2 else -1
                        attrPenalties[attr] = (attrPenalties[attr] ?: 0) + pen
                    }
                }
                "swade_core:ability_skill_bonus" -> {
                    val sId = sel.targetId
                    val skill = sId?.let { SwadeCatalog.skillById(it) }
                    if (sId != null && skill != null) {
                        if (skill.isCore || sel.tierKey == "skill_d6_max") {
                            skillStarts[sId] = maxOf(skillStarts[sId] ?: 0, 6)
                            skillMaxOverrides[sId] = maxOf(skillMaxOverrides[sId] ?: 12, 13)
                        } else {
                            skillStarts[sId] = maxOf(skillStarts[sId] ?: 0, 4)
                        }
                    }
                }
                "swade_core:ability_skill_advantage" -> {
                    val sId = sel.targetId
                    if (!sId.isNullOrBlank()) {
                        val delta = if (sel.tierKey == "skill_mod_2") 2 else 1
                        skillModifiers[sId] = (skillModifiers[sId] ?: 0) + delta
                    }
                }
                "swade_core:ability_skill_penalty" -> {
                    val sId = sel.targetId
                    if (!sId.isNullOrBlank()) {
                        val delta = if (sel.tierKey == "skill_pen_2") -2 else -1
                        skillModifiers[sId] = (skillModifiers[sId] ?: 0) + delta
                    }
                }
                "swade_core:ability_fewer_core_skills" -> {
                    val sId = sel.targetId
                    if (!sId.isNullOrBlank()) {
                        disabledCoreSkills += sId
                    }
                }
                "swade_core:ability_grant_edge" -> {
                    val eId = sel.targetId
                    if (!eId.isNullOrBlank() && eId !in racialEdgeIds) {
                        racialEdgeIds += eId
                    }
                }
                "swade_core:ability_grant_hindrance" -> {
                    val hId = sel.targetId
                    if (!hId.isNullOrBlank() && hId !in racialHindranceIds) {
                        racialHindranceIds += hId
                    }
                }
                "swade_core:ability_supernatural_power" -> {
                    if ("swade_core:edge_arcane_background_gifted" !in racialEdgeIds) {
                        racialEdgeIds += "swade_core:edge_arcane_background_gifted"
                    }
                    val pId = sel.targetId
                    if (!pId.isNullOrBlank() && pId !in racialPowerIds) {
                        racialPowerIds += pId
                    }
                }
                "swade_core:ability_resistance",
                "swade_core:ability_dependency",
                "swade_core:ability_vulnerability",
                "swade_core:ability_blood_feud",
                "swade_core:ability_super_powers" -> {
                    effectiveTargetId = sel.focusText?.trim()?.takeIf { it.isNotBlank() } ?: sel.targetId
                }
            }

            entries += RacialAbilityEntry(
                abilityId = tpl.id,
                nameRu = formatSelectionTitle(sel, AppLanguage.RU),
                nameEn = formatSelectionTitle(sel, AppLanguage.EN),
                descriptionRu = formatSelectionDescription(sel, selections, AppLanguage.RU),
                descriptionEn = formatSelectionDescription(sel, selections, AppLanguage.EN),
                polarity = tpl.polarity,
                targetId = effectiveTargetId,
                naturalWeaponDamageRu = naturalDmgRu,
                naturalWeaponDamageEn = naturalDmgEn,
                costPoints = signedCost,
                maxRepeats = tpl.maxRepeats,
                tierKey = sel.tierKey,
                isCustomAbility = false
            )
        }

        if (strengthMaxBonusSteps > 0) {
            val baseStrMax = attrMaxOverrides[SwadeAttribute.STRENGTH] ?: 12
            attrMaxOverrides[SwadeAttribute.STRENGTH] = (baseStrMax + strengthMaxBonusSteps).coerceAtMost(14)
        }

        val ancestry = SwadeAncestry(
            id = ancestryId,
            nameRu = cleanName,
            nameEn = cleanName,
            summaryRu = cleanSummary,
            summaryEn = cleanSummary,
            attributeStarts = attrStarts,
            attributeMaxOverrides = attrMaxOverrides,
            skillStarts = skillStarts,
            skillMaxOverrides = skillMaxOverrides,
            bonusEdges = bonusEdges,
            racialEdgeIds = racialEdgeIds,
            racialHindranceIds = racialHindranceIds,
            paceModifier = paceModifier,
            toughnessModifier = toughnessModifier,
            naturalArmor = naturalArmor,
            persuasionModifier = persuasionModifier,
            hasHeritageChoice = false,
            abilities = entries,
            parryModifier = parryModifier,
            sizeModifier = sizeModifier,
            runningDieModifier = runningDieModifier,
            skillModifiers = skillModifiers,
            attributePenalties = attrPenalties,
            disabledCoreSkillIds = disabledCoreSkills.toList(),
            racialPowerIds = racialPowerIds
        )

        val pkg = CustomModulePackage(
            metadata = CustomModuleMetadata(
                id = moduleId,
                name = cleanName,
                badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
                badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX,
                enabled = true,
                importedAt = System.currentTimeMillis(),
                description = cleanSummary,
                origin = CustomModuleMetadata.MODULE_ORIGIN_RACE_CONSTRUCTOR
            ),
            abilities = customAbilityDefs.values.toList(),
            ancestries = listOf(ancestry)
        )
        return pkg.copy(metadata = pkg.metadata.copy(counts = pkg.recomputeCounts()))
    }

    fun decompileAncestryModule(pkg: CustomModulePackage): ConstructedRaceDraft? {
        val ancestry = pkg.ancestries.firstOrNull() ?: return null
        val customDefMap = pkg.abilities.associateBy { it.id }
        val selections = ancestry.abilities.mapIndexed { idx, entry ->
            if (entry.isCustomAbility) {
                val linkedDef = customDefMap[entry.abilityId]
                val catalogDef = if (linkedDef == null) SwadeCatalog.abilityById(entry.abilityId) else null
                if (catalogDef != null) {
                    RaceAbilitySelection(templateId = entry.abilityId)
                } else {
                    val localId = entry.abilityId.substringAfter(':').ifBlank { "custom_ab_${idx + 1}" }
                    val signed = entry.costPoints.takeIf { it != 0 }
                        ?: if (entry.polarity == "negative") -1 else 1
                    val spec = CustomRaceAbilitySpec(
                        customId = localId,
                        name = entry.nameRu.ifBlank { entry.nameEn },
                        description = linkedDef?.descriptionRu ?: entry.descriptionRu,
                        polarity = entry.polarity,
                        costMagnitude = kotlin.math.abs(signed).coerceAtLeast(1),
                        maxRepeats = entry.maxRepeats ?: linkedDef?.maxRepeats,
                        effects = entry.customEffects.ifEmpty { linkedDef?.effects.orEmpty() }
                    )
                    RaceAbilitySelection(
                        templateId = "custom:$localId",
                        customSpec = spec
                    )
                }
            } else {
                val tpl = SwadeRaceConstructorCatalog.templateById(entry.abilityId)
                val focusText = if (tpl?.paramType == RaceAbilityParamType.FOCUS_TEXT ||
                    tpl?.paramType == RaceAbilityParamType.SUPER_POWERS
                ) {
                    entry.targetId
                } else {
                    null
                }
                RaceAbilitySelection(
                    templateId = entry.abilityId,
                    targetId = entry.targetId,
                    tierKey = entry.tierKey,
                    focusText = focusText
                )
            }
        }
        return ConstructedRaceDraft(
            moduleId = pkg.metadata.id,
            raceName = ancestry.nameRu.ifBlank { pkg.metadata.name },
            raceSummary = ancestry.summaryRu.ifBlank { pkg.metadata.description },
            selections = selections
        )
    }

    private fun buildAutoSummary(selections: List<RaceAbilitySelection>, lang: AppLanguage): String {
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

    fun formatCostBadge(costPoints: Int, lang: AppLanguage = AppLanguageHolder.current): String {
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
