package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import java.util.UUID

enum class AllyNaturalAttackType(
    val id: String,
    val skillId: String,
    val titleEn: String,
    val titleRu: String,
    val shortEn: String,
    val shortRu: String
) {
    MELEE("melee", "swade_core:skill_fighting", "Melee", "Ближний бой", "Melee", "Ближ."),
    RANGED("ranged", "swade_core:skill_shooting", "Ranged", "Дистанционный", "Ranged", "Дист."),
    THROWN("thrown", "swade_core:skill_athletics", "Thrown", "Метательный", "Thrown", "Метат.");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_ally_nat_atk_$id", titleEn, titleRu, lang)

    fun shortTitle(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_ally_nat_atk_short_$id", shortEn, shortRu, lang)

    companion object {
        fun fromId(raw: String?): AllyNaturalAttackType =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: MELEE
    }
}

data class AllyNaturalWeapon(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val damage: String,
    val notes: String = "",
    val attackType: AllyNaturalAttackType = AllyNaturalAttackType.MELEE,
    val damageAttribute: SwadeAttribute? = null,
    val damageDieSides: Int? = null,
    val damageFlatBonus: Int = 0
) {
    companion object {
        val AVAILABLE_DAMAGE_DICE = listOf(4, 6, 8, 10, 12)

        fun sanitizeDamageDie(dieSides: Int): Int =
            if (dieSides in AVAILABLE_DAMAGE_DICE) dieSides
            else AVAILABLE_DAMAGE_DICE.minByOrNull { kotlin.math.abs(it - dieSides) } ?: 6

        fun formatFormula(
            attribute: SwadeAttribute?,
            dieSides: Int,
            flatBonus: Int = 0,
            lang: AppLanguage = AppLanguageHolder.current
        ): String {
            val safeDie = sanitizeDamageDie(dieSides)
            val attrToken = attribute?.let { attr ->
                when (attr) {
                    SwadeAttribute.AGILITY -> LocalizationCatalog.tr("model_attr_short_agi", "Agi", "Лов", lang)
                    SwadeAttribute.SMARTS -> LocalizationCatalog.tr("model_attr_short_sma", "Sma", "Смек", lang)
                    SwadeAttribute.SPIRIT -> LocalizationCatalog.tr("model_attr_short_spi", "Spi", "Хар", lang)
                    SwadeAttribute.STRENGTH -> LocalizationCatalog.tr("model_attr_short_str", "Str", "Сила", lang)
                    SwadeAttribute.VIGOR -> LocalizationCatalog.tr("model_attr_short_vig", "Vig", "Вын", lang)
                }
            }
            val base = if (attrToken != null) "$attrToken+d$safeDie" else "d$safeDie"
            return when {
                flatBonus > 0 -> "$base+$flatBonus"
                flatBonus < 0 -> "$base$flatBonus"
                else -> base
            }
        }
    }
}

data class SwadeAlly(
    val id: String = UUID.randomUUID().toString(),
    val isWildCard: Boolean = false,
    val customNaturalWeapons: List<AllyNaturalWeapon> = emptyList(),
    val character: SwadeCharacter
) {
    /**
     * Switches between Extra and Wild Card mode, clamping wounds and syncing bennies safely.
     * Returns the updated ally and true if wounds were clamped down from a higher Wild Card value.
     */
    fun withWildCardMode(targetWildCard: Boolean): Pair<SwadeAlly, Boolean> {
        if (targetWildCard == isWildCard) return this to false
        val maxWounds = if (targetWildCard) {
            SwadeCalculator.calculateDerivedStats(character, isWildCard = true).maxWounds.toLong()
        } else {
            1L
        }
        val clampedWounds = character.wounds.coerceIn(0L, maxWounds)
        val wasClamped = clampedWounds < character.wounds
        val nextBennies = if (targetWildCard) {
            if (character.bennies > 0L) {
                character.bennies.coerceIn(0L, 10L)
            } else {
                SwadeCalculator.calculateDerivedStats(character, isWildCard = true).maxBennies.toLong().coerceAtLeast(1L)
            }
        } else {
            0L
        }
        return copy(
            isWildCard = targetWildCard,
            character = character.copy(
                wounds = clampedWounds,
                bennies = nextBennies
            )
        ) to wasClamped
    }

    /** Clamps current wounds to the effective maximum (1 for Extra, derived maxWounds for Wild Card). */
    fun clampWoundsToMax(): Pair<SwadeAlly, Boolean> {
        val maxWounds = SwadeCalculator.calculateDerivedStats(character, isWildCard).maxWounds.toLong()
        val clampedWounds = character.wounds.coerceIn(0L, maxWounds)
        if (clampedWounds == character.wounds) return this to false
        return copy(character = character.copy(wounds = clampedWounds)) to (clampedWounds < character.wounds)
    }

    /** Returns true when this ally is an Extra with 1 wound (Out of Action). */
    val isOutOfAction: Boolean
        get() = !isWildCard && character.wounds >= 1L
}

enum class AllyTemplateType(
    val id: String,
    val titleEn: String,
    val titleRu: String,
    val summaryEn: String,
    val summaryRu: String
) {
    SOLDIER(
        id = "soldier",
        titleEn = "Soldier",
        titleRu = "Солдат",
        summaryEn = "Agi d6, Sma d4, Spi d6, Str d6, Vig d6 • Pace 6, Parry 5, Tough 5 • Edge: Soldier",
        summaryRu = "Ловк d6, Смек d4, Хар d6, Сила d6, Вын d6 • Шаг 6, Защ 5, Ст 5 • Черта: Солдат"
    ),
    VETERAN_SOLDIER(
        id = "veteran_soldier",
        titleEn = "Veteran Soldier",
        titleRu = "Опытный солдат",
        summaryEn = "Agi d6, Sma d6, Spi d6, Str d8, Vig d8 • Pace 6, Parry 6, Tough 6 • Soldier + 2 Combat Edges",
        summaryRu = "Ловк d6, Смек d6, Хар d6, Сила d8, Вын d8 • Шаг 6, Защ 6, Ст 6 • Солдат + 2 боевые черты"
    ),
    BLANK(
        id = "blank",
        titleEn = "Blank",
        titleRu = "Пустой",
        summaryEn = "All attributes d4 • Core skills d4 • Customize freely",
        summaryRu = "Все характеристики d4 • Базовые навыки d4 • Свободная настройка"
    );

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_ally_tpl_${id}_title", titleEn, titleRu, lang)

    fun summary(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_ally_tpl_${id}_summary", summaryEn, summaryRu, lang)
}

object SwadeAllyTemplates {
    const val EDGE_SOLDIER_ID = "swade_core:edge_soldier"
    const val MAX_ALLIES = 20
    const val MAX_CUSTOM_NATURAL_WEAPONS = 12

    private const val SKILL_ATHLETICS = "swade_core:skill_athletics"
    private const val SKILL_NOTICE = "swade_core:skill_notice"
    private const val SKILL_FIGHTING = "swade_core:skill_fighting"
    private const val SKILL_INTIMIDATION = "swade_core:skill_intimidation"
    private const val SKILL_COMMON_KNOWLEDGE = "swade_core:skill_common_knowledge"
    private const val SKILL_STEALTH = "swade_core:skill_stealth"
    private const val SKILL_SHOOTING = "swade_core:skill_shooting"
    private const val SKILL_PERSUASION = "swade_core:skill_persuasion"

    fun soldierSkills(): Map<String, Long> = mapOf(
        SKILL_ATHLETICS to 6L,
        SKILL_NOTICE to 6L,
        SKILL_FIGHTING to 6L,
        SKILL_INTIMIDATION to 6L,
        SKILL_COMMON_KNOWLEDGE to 6L,
        SKILL_STEALTH to 4L,
        SKILL_SHOOTING to 6L,
        SKILL_PERSUASION to 6L
    )

    fun veteranSoldierSkills(): Map<String, Long> = mapOf(
        SKILL_ATHLETICS to 6L,
        SKILL_NOTICE to 6L,
        SKILL_FIGHTING to 8L,
        SKILL_INTIMIDATION to 6L,
        SKILL_COMMON_KNOWLEDGE to 6L,
        SKILL_STEALTH to 6L,
        SKILL_SHOOTING to 8L,
        SKILL_PERSUASION to 6L
    )

    fun buildBaseCharacter(
        template: AllyTemplateType,
        selectedCombatEdgeIds: List<String> = emptyList()
    ): SwadeCharacter {
        val now = System.currentTimeMillis()
        val extraEdges = if (template == AllyTemplateType.VETERAN_SOLDIER) {
            selectedCombatEdgeIds
                .filter { it.isNotBlank() && it != EDGE_SOLDIER_ID }
                .distinct()
                .take(2)
        } else {
            emptyList()
        }
        return when (template) {
            AllyTemplateType.SOLDIER -> SwadeCharacter(
                id = UUID.randomUUID().toString(),
                agilityDie = 6L,
                smartsDie = 4L,
                spiritDie = 6L,
                strengthDie = 6L,
                vigorDie = 6L,
                skills = soldierSkills(),
                edgeIds = listOf(EDGE_SOLDIER_ID),
                hindrances = emptyList(),
                isFinalized = true,
                createdAt = now,
                updatedAt = now
            )
            AllyTemplateType.VETERAN_SOLDIER -> SwadeCharacter(
                id = UUID.randomUUID().toString(),
                agilityDie = 6L,
                smartsDie = 6L,
                spiritDie = 6L,
                strengthDie = 8L,
                vigorDie = 8L,
                skills = veteranSoldierSkills(),
                edgeIds = listOf(EDGE_SOLDIER_ID) + extraEdges,
                hindrances = emptyList(),
                isFinalized = true,
                createdAt = now,
                updatedAt = now
            )
            AllyTemplateType.BLANK -> SwadeCharacter(
                id = UUID.randomUUID().toString(),
                agilityDie = 4L,
                smartsDie = 4L,
                spiritDie = 4L,
                strengthDie = 4L,
                vigorDie = 4L,
                skills = SwadeCharacter.defaultCoreSkillsMap(),
                edgeIds = emptyList(),
                hindrances = emptyList(),
                isFinalized = true,
                createdAt = now,
                updatedAt = now
            )
        }
    }

    fun build(
        type: AllyTemplateType,
        isWildCard: Boolean,
        nameOverride: String = "",
        conceptOverride: String = "",
        selectedCombatEdgeIds: List<String> = emptyList(),
        lang: AppLanguage = AppLanguageHolder.current
    ): SwadeAlly {
        val base = buildBaseCharacter(type, selectedCombatEdgeIds)
        val defaultName = type.title(lang)
        val initialBennies = if (isWildCard) {
            SwadeCalculator.calculateDerivedStats(base, isWildCard = true).maxBennies.toLong().coerceAtLeast(1L)
        } else {
            0L
        }
        val named = base.copy(
            name = nameOverride.trim().ifBlank { defaultName },
            concept = conceptOverride.trim(),
            bennies = initialBennies,
            purseMoney = 0L,
            rollHistory = emptyList(),
            allies = emptyList(),
            portraitCroppedBase64 = null,
            portraitFullBase64 = null
        )
        val finished = InventoryContainers.ensureFinishedState(named).copy(
            bennies = initialBennies,
            allies = emptyList(),
            rollHistory = emptyList()
        )
        return SwadeAlly(
            id = UUID.randomUUID().toString(),
            isWildCard = isWildCard,
            customNaturalWeapons = emptyList(),
            character = finished
        )
    }

    fun duplicate(ally: SwadeAlly, copySuffix: String = ""): SwadeAlly {
        val now = System.currentTimeMillis()
        val baseName = ally.character.name.trim()
        val suffix = copySuffix.trim().ifBlank { "(копия)" }
        val newName = if (baseName.isNotBlank()) "$baseName $suffix".take(64) else suffix
        val clonedItems = ally.character.inventoryItems.map { item ->
            item.copy(uid = UUID.randomUUID().toString())
        }
        val clonedNatural = ally.customNaturalWeapons.map { nw ->
            nw.copy(id = UUID.randomUUID().toString())
        }
        val clonedChar = ally.character.copy(
            id = UUID.randomUUID().toString(),
            name = newName,
            inventoryItems = clonedItems,
            allies = emptyList(),
            rollHistory = emptyList(),
            portraitCroppedBase64 = null,
            portraitFullBase64 = null,
            createdAt = now,
            updatedAt = now
        )
        return ally.copy(
            id = UUID.randomUUID().toString(),
            customNaturalWeapons = clonedNatural,
            character = clonedChar
        )
    }
}

object SwadeAllyAncestryRules {

    fun raiseTraitsToAncestryMinimums(character: SwadeCharacter): SwadeCharacter {
        fun raiseAttr(attr: SwadeAttribute, value: Long): Long {
            val min = SwadeCalculator.minAttributeDie(character, attr).toLong()
            return maxOf(value, min).coerceAtMost(14L)
        }

        val updatedSkills = character.skills.toMutableMap()
        val ancestry = SwadeCatalog.resolveAncestry(character)
        for ((skillId, startDie) in ancestry.skillStarts) {
            val cur = updatedSkills[skillId]?.toInt() ?: 0
            if (cur < startDie) updatedSkills[skillId] = startDie.toLong()
        }
        for (skill in SwadeCatalog.skills) {
            val minSkill = SwadeCalculator.minSkillDie(character, skill.id, skill.isCore)
            if (minSkill > 0) {
                val cur = updatedSkills[skill.id]?.toInt() ?: 0
                if (cur < minSkill) updatedSkills[skill.id] = minSkill.toLong()
            }
        }

        return character.copy(
            agilityDie = raiseAttr(SwadeAttribute.AGILITY, character.agilityDie),
            smartsDie = raiseAttr(SwadeAttribute.SMARTS, character.smartsDie),
            spiritDie = raiseAttr(SwadeAttribute.SPIRIT, character.spiritDie),
            strengthDie = raiseAttr(SwadeAttribute.STRENGTH, character.strengthDie),
            vigorDie = raiseAttr(SwadeAttribute.VIGOR, character.vigorDie),
            skills = updatedSkills
        )
    }

    fun applyAncestry(
        ally: SwadeAlly,
        newAncestryId: String,
        lang: AppLanguage = AppLanguageHolder.current
    ): Pair<SwadeAlly, List<String>> {
        val cleanId = newAncestryId.trim()
        if (cleanId.isBlank() || cleanId == ally.character.ancestryId) {
            return ally to emptyList()
        }
        val prevAncestry = SwadeCatalog.resolveAncestry(ally.character)
        val newAncestry = SwadeCatalog.ancestryByIdOrNull(cleanId) ?: return ally to emptyList()

        val preCleanedSkills = ally.character.skills.toMutableMap()
        for (skillId in newAncestry.disabledCoreSkillIds) {
            val prevMin = SwadeCalculator.minSkillDie(prevAncestry.id, skillId)
            val current = preCleanedSkills[skillId]?.toInt() ?: 0
            if (current <= prevMin && current <= 4) {
                preCleanedSkills.remove(skillId)
            }
        }

        var updated = raiseTraitsToAncestryMinimums(
            ally.character.copy(
                ancestryId = cleanId,
                ancestrySnapshot = null,
                useEmbeddedAncestrySnapshot = false,
                halfElfHeritage = if (newAncestry.hasHeritageChoice) ally.character.halfElfHeritage else "human",
                skills = preCleanedSkills
            )
        )

        val messages = mutableListOf<String>()
        val racialGroupIds = newAncestry.racialHindranceIds
            .mapNotNull { SwadeCatalog.hindranceById(it)?.groupId }
            .toSet()

        val filteredHindrances = updated.hindrances.filterNot { id ->
            id in newAncestry.racialHindranceIds ||
                (SwadeCatalog.hindranceById(id)?.groupId in racialGroupIds)
        }
        if (filteredHindrances.size != updated.hindrances.size) {
            updated = updated.copy(hindrances = filteredHindrances)
            messages.add(
                LocalizationCatalog.tr(
                    key = "model_builder_dup_hindrances_removed",
                    defaultEn = "Duplicate innate Hindrances removed",
                    legacyRu = "Дублирующие расовые изъяны сняты",
                    lang = lang
                )
            )
        }

        val autoGrantedEdges = SwadeCalculator.autoGrantedEdgeIds(updated)
        val filteredEdges = updated.edgeIds.filterNot { it in autoGrantedEdges }
        if (filteredEdges.size != updated.edgeIds.size) {
            updated = updated.copy(edgeIds = filteredEdges)
            messages.add(
                LocalizationCatalog.tr(
                    key = "model_builder_ancestry_edges_free",
                    defaultEn = "Ancestry Edges are now granted free",
                    legacyRu = "Расовые черты теперь даны бесплатно",
                    lang = lang
                )
            )
        }

        val cleanup = SwadeConflictRules.cleanupConflictsForAncestry(updated, lang)
        updated = cleanup.character
        messages.addAll(cleanup.messages)

        val maxWounds = SwadeCalculator.calculateDerivedStats(updated, ally.isWildCard).maxWounds.toLong()
        val clampedWounds = updated.wounds.coerceIn(0L, maxWounds)
        val nextBennies = if (ally.isWildCard) {
            updated.bennies.coerceIn(0L, 10L)
        } else {
            0L
        }
        updated = updated.copy(wounds = clampedWounds, bennies = nextBennies)
        return ally.copy(character = updated) to messages
    }

    fun applyHalfElfHeritage(ally: SwadeAlly, heritage: String): SwadeAlly {
        val valid = if (heritage == "elven") "elven" else "human"
        val updated = raiseTraitsToAncestryMinimums(
            ally.character.copy(halfElfHeritage = valid)
        )
        return ally.copy(character = updated)
    }
}

