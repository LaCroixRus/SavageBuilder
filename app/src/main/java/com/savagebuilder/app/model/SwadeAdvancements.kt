package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

enum class AdvanceSlotStatus {
    DEFERRED,
    COMPLETED
}

enum class AdvanceRewardType {
    EDGE,
    SKILL_ABOVE_ATTR,
    TWO_SKILLS_BELOW_ATTR,
    ATTRIBUTE,
    REMOVE_MINOR_HINDRANCE,
    REDUCE_MAJOR_HINDRANCE,
    REMOVE_MAJOR_HINDRANCE_PAIR
}

data class AdvanceSkillChange(
    val skillId: String,
    val prevDie: Int,
    val newDie: Int
)

data class AdvanceRecord(
    val stepIndex: Int,
    val status: AdvanceSlotStatus,
    val rewardType: AdvanceRewardType? = null,
    val edgeId: String? = null,
    val unlockedArcaneSkillId: String? = null,
    val attribute: SwadeAttribute? = null,
    val prevAttributeDie: Int? = null,
    val newAttributeDie: Int? = null,
    val skillChanges: List<AdvanceSkillChange> = emptyList(),
    val removedHindranceId: String? = null,
    val reducedToHindranceId: String? = null,
    val removedHindranceIndex: Int? = null,
    val pairedStepIndex: Int? = null
)

sealed interface AdvanceRewardAction {
    data class TakeEdge(val edgeId: String) : AdvanceRewardAction
    data class RaiseHighSkill(val skillId: String) : AdvanceRewardAction
    data class RaiseTwoLowSkills(val firstSkillId: String, val secondSkillId: String) : AdvanceRewardAction
    data class RaiseAttribute(val attr: SwadeAttribute) : AdvanceRewardAction
    data class RemoveMinorHindrance(val hindranceId: String) : AdvanceRewardAction
    data class ReduceMajorHindrance(val majorHindranceId: String) : AdvanceRewardAction
    data class RemoveMajorHindrancePair(
        val majorHindranceId: String,
        val partnerStepIndex: Int
    ) : AdvanceRewardAction
}

object SwadeAdvancementEngine {

    fun rankForStep(stepIndex: Int): SwadeRank = when {
        stepIndex >= 16 -> SwadeRank.LEGENDARY
        stepIndex >= 12 -> SwadeRank.HEROIC
        stepIndex >= 8 -> SwadeRank.VETERAN
        stepIndex >= 4 -> SwadeRank.SEASONED
        else -> SwadeRank.NOVICE
    }

    fun rankLetter(
        rank: SwadeRank,
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        val (enLetter, ruLetter) = when (rank) {
            SwadeRank.NOVICE -> "N" to "Н"
            SwadeRank.SEASONED -> "S" to "З"
            SwadeRank.VETERAN -> "V" to "В"
            SwadeRank.HEROIC -> "H" to "Г"
            SwadeRank.LEGENDARY -> "L" to "Л"
        }
        return LocalizationCatalog.tr("model_rank_letter_${rank.id}", enLetter, ruLetter, lang)
    }

    fun isMilestoneStep(stepIndex: Int): Boolean =
        stepIndex == 4 || stepIndex == 8 || stepIndex == 12 || stepIndex == 16

    fun characterForStepSelection(
        character: SwadeCharacter,
        targetStepIndex: Int
    ): SwadeCharacter {
        val nextCount = maxOf(character.advanceHistory.size, targetStepIndex)
        val nextRank = SwadeRank.fromAdvances(nextCount).id
        return if (character.advances.toInt() == nextCount && character.rank == nextRank) {
            character
        } else {
            character.copy(
                advances = nextCount.toLong(),
                rank = nextRank
            )
        }
    }

    fun canRaiseAttributeOnStep(
        character: SwadeCharacter,
        targetStepIndex: Int,
        lang: AppLanguage = AppLanguageHolder.current
    ): Pair<Boolean, String?> {
        val slotRank = rankForStep(targetStepIndex)
        if (slotRank != SwadeRank.LEGENDARY) {
            val alreadyRaisedInRank = character.advanceHistory.any { rec ->
                rec.stepIndex != targetStepIndex &&
                    rec.status == AdvanceSlotStatus.COMPLETED &&
                    rec.rewardType == AdvanceRewardType.ATTRIBUTE &&
                    rankForStep(rec.stepIndex) == slotRank
            }
            if (alreadyRaisedInRank) {
                return false to LocalizationCatalog.tr(
                    key = "model_adv_err_attr_once_rank",
                    defaultEn = "Attributes may only be raised once per Rank (%1\$s)",
                    legacyRu = "Характеристику можно повышать 1 раз за ранг (%1\$s)",
                    lang = lang,
                    slotRank.title(lang)
                )
            }
            return true to null
        }

        val adjacentRaised = character.advanceHistory.any { rec ->
            rec.status == AdvanceSlotStatus.COMPLETED &&
                rec.rewardType == AdvanceRewardType.ATTRIBUTE &&
                rec.stepIndex >= 16 &&
                (rec.stepIndex == targetStepIndex - 1 || rec.stepIndex == targetStepIndex + 1)
        }
        if (adjacentRaised) {
            return false to LocalizationCatalog.tr(
                key = "model_adv_err_attr_legendary",
                defaultEn = "At Legendary rank, an Attribute can only be raised every other Advance",
                legacyRu = "На ранге Легенда характеристику можно повышать через одно повышение",
                lang = lang
            )
        }
        return true to null
    }

    fun attributeEligibility(
        character: SwadeCharacter,
        targetStepIndex: Int,
        attr: SwadeAttribute,
        lang: AppLanguage = AppLanguageHolder.current
    ): Pair<Boolean, String?> {
        val (slotAllowed, slotReason) = canRaiseAttributeOnStep(character, targetStepIndex, lang)
        if (!slotAllowed) return false to slotReason

        val current = character.attributeDie(attr)
        val maxDie = SwadeCalculator.maxAttributeDie(character, attr)
        if (SwadeCalculator.nextDieSides(current, maxDie) == null) {
            return false to LocalizationCatalog.tr(
                key = "model_adv_err_racial_max",
                defaultEn = "Racial maximum reached (%1\$s)",
                legacyRu = "Достигнут расовый максимум (%1\$s)",
                lang = lang,
                SwadeDie.formatSides(maxDie)
            )
        }
        return true to null
    }

    fun edgeEligibility(
        character: SwadeCharacter,
        targetStepIndex: Int,
        edge: SwadeEdgeDef,
        lang: AppLanguage = AppLanguageHolder.current
    ): Pair<Boolean, String?> {
        val evalChar = characterForStepSelection(character, targetStepIndex)
        val effectiveEdges = SwadeCalculator.effectiveEdgeIds(evalChar)
        val slotRank = rankForStep(targetStepIndex)

        when (edge.id) {
            "swade_core:edge_new_powers" -> {
                // Repeatable anytime prerequisites are met
            }
            "swade_core:edge_power_points" -> {
                val takenInSameRankAdvance = evalChar.advanceHistory.any { rec ->
                    rec.stepIndex != targetStepIndex &&
                        rec.status == AdvanceSlotStatus.COMPLETED &&
                        rec.rewardType == AdvanceRewardType.EDGE &&
                        rec.edgeId == edge.id &&
                        rankForStep(rec.stepIndex) == slotRank
                }
                val advancePpCount = evalChar.advanceHistory.count { rec ->
                    rec.status == AdvanceSlotStatus.COMPLETED &&
                        rec.rewardType == AdvanceRewardType.EDGE &&
                        rec.edgeId == edge.id
                }
                val totalPpCount = evalChar.edgeIds.count { it == edge.id }
                val takenAtCreation = totalPpCount > advancePpCount
                if (takenInSameRankAdvance || (slotRank == SwadeRank.NOVICE && takenAtCreation)) {
                    return false to LocalizationCatalog.tr(
                        key = "model_adv_err_pp_once_rank",
                        defaultEn = "Power Points may only be taken once per Rank (%1\$s)",
                        legacyRu = "Черту «Пункты Силы» можно брать 1 раз за ранг (%1\$s)",
                        lang = lang,
                        slotRank.title(lang)
                    )
                }
            }
            else -> {
                if (edge.id in effectiveEdges) {
                    return false to LocalizationCatalog.tr(
                        key = "model_adv_err_edge_owned",
                        defaultEn = "Edge already acquired",
                        legacyRu = "Черта уже получена",
                        lang = lang
                    )
                }
            }
        }

        return SwadeCalculator.checkEdgePrerequisites(edge, evalChar, lang)
    }

    fun highSkillEligibility(
        character: SwadeCharacter,
        skill: SwadeSkillDef,
        lang: AppLanguage = AppLanguageHolder.current
    ): Pair<Boolean, String?> {
        if (skill.id in SwadeMagicRules.ALL_ARCANE_SKILL_IDS &&
            !SwadeMagicRules.isArcaneSkillUnlocked(character, skill.id)
        ) {
            return false to LocalizationCatalog.tr(
                key = "model_adv_err_requires_ab",
                defaultEn = "Requires matching Arcane Background Edge",
                legacyRu = "Требуется соответствующий «Мистический дар»",
                lang = lang
            )
        }
        val cur = character.skillDie(skill.id)
        if (cur < 4) {
            return false to LocalizationCatalog.tr(
                key = "model_adv_err_untrained",
                defaultEn = "Untrained skill (use “2 Skills < Attr”)",
                legacyRu = "Навык не изучен (доступно во вкладке «2 навыка < Хар.»)",
                lang = lang
            )
        }
        val attrDie = character.attributeDie(skill.linkedAttribute)
        if (cur < attrDie) {
            return false to LocalizationCatalog.tr(
                key = "model_adv_err_below_attr",
                defaultEn = "Below %1\$s (%2\$s)",
                legacyRu = "Ниже характеристики %1\$s (%2\$s)",
                lang = lang,
                skill.linkedAttribute.title(lang),
                SwadeDie.formatSides(attrDie)
            )
        }
        val maxDie = SwadeCalculator.maxSkillDie(character.ancestryId, skill.id)
        if (SwadeCalculator.nextDieSides(cur, maxDie) == null) {
            return false to LocalizationCatalog.tr(
                key = "model_adv_err_racial_max",
                defaultEn = "Racial maximum reached (%1\$s)",
                legacyRu = "Достигнут расовый максимум (%1\$s)",
                lang = lang,
                SwadeDie.formatSides(maxDie)
            )
        }
        return true to null
    }

    fun lowSkillEligibility(
        character: SwadeCharacter,
        skill: SwadeSkillDef,
        lang: AppLanguage = AppLanguageHolder.current
    ): Pair<Boolean, String?> {
        if (skill.id in SwadeMagicRules.ALL_ARCANE_SKILL_IDS &&
            !SwadeMagicRules.isArcaneSkillUnlocked(character, skill.id)
        ) {
            return false to LocalizationCatalog.tr(
                key = "model_adv_err_requires_ab",
                defaultEn = "Requires matching Arcane Background Edge",
                legacyRu = "Требуется соответствующий «Мистический дар»",
                lang = lang
            )
        }
        val cur = character.skillDie(skill.id)
        val attrDie = character.attributeDie(skill.linkedAttribute)
        if (cur >= attrDie) {
            return false to LocalizationCatalog.tr(
                key = "model_adv_err_at_or_above_attr",
                defaultEn = "Equal to or above %1\$s (%2\$s)",
                legacyRu = "Равен или выше %1\$s (%2\$s)",
                lang = lang,
                skill.linkedAttribute.title(lang),
                SwadeDie.formatSides(attrDie)
            )
        }
        val maxDie = SwadeCalculator.maxSkillDie(character.ancestryId, skill.id)
        if (SwadeCalculator.nextDieSides(cur, maxDie) == null) {
            return false to LocalizationCatalog.tr(
                key = "model_adv_err_racial_max",
                defaultEn = "Racial maximum reached (%1\$s)",
                legacyRu = "Достигнут расовый максимум (%1\$s)",
                lang = lang,
                SwadeDie.formatSides(maxDie)
            )
        }
        return true to null
    }

    fun minorVersionForMajor(majorDef: SwadeHindranceDef): SwadeHindranceDef? {
        if (majorDef.level != HindranceSeverity.MAJOR) return null
        return SwadeCatalog.hindrances.firstOrNull {
            it.groupId == majorDef.groupId && it.level == HindranceSeverity.MINOR
        }
    }

    fun deferredStepIndices(character: SwadeCharacter): List<Int> =
        character.advanceHistory
            .filter { it.status == AdvanceSlotStatus.DEFERRED }
            .map { it.stepIndex }
            .sorted()

    fun deferNextAdvance(
        character: SwadeCharacter,
        lang: AppLanguage = AppLanguageHolder.current
    ): Pair<SwadeCharacter, String> {
        val nextStep = character.advanceHistory.size + 1
        val newRecord = AdvanceRecord(
            stepIndex = nextStep,
            status = AdvanceSlotStatus.DEFERRED
        )
        val nextHistory = character.advanceHistory + newRecord
        val newRank = SwadeRank.fromAdvances(nextHistory.size)
        val updated = character.copy(
            advanceHistory = nextHistory,
            advances = nextHistory.size.toLong(),
            rank = newRank.id
        )
        val msg = LocalizationCatalog.tr(
            key = "model_adv_msg_deferred",
            defaultEn = "Advance #%1\$d deferred (%2\$s)",
            legacyRu = "Продвижение #%1\$d отложено (%2\$s)",
            lang = lang,
            nextStep,
            newRank.title(lang)
        )
        return updated to msg
    }

    fun applyAdvanceReward(
        character: SwadeCharacter,
        targetStepIndex: Int,
        action: AdvanceRewardAction,
        lang: AppLanguage = AppLanguageHolder.current
    ): Result<Pair<SwadeCharacter, String>> {
        val isNewStep = targetStepIndex == character.advanceHistory.size + 1
        val existingRecord = character.advanceHistory.firstOrNull { it.stepIndex == targetStepIndex }
        if (!isNewStep && existingRecord?.status != AdvanceSlotStatus.DEFERRED) {
            return Result.failure(
                IllegalStateException(
                    LocalizationCatalog.tr(
                        key = "model_adv_err_not_editable",
                        defaultEn = "Advance #%1\$d cannot be edited",
                        legacyRu = "Продвижение #%1\$d недоступно для редактирования",
                        lang = lang,
                        targetStepIndex
                    )
                )
            )
        }

        val baseChar = if (isNewStep) {
            val nextHistory = character.advanceHistory + AdvanceRecord(
                stepIndex = targetStepIndex,
                status = AdvanceSlotStatus.DEFERRED
            )
            character.copy(
                advanceHistory = nextHistory,
                advances = nextHistory.size.toLong(),
                rank = SwadeRank.fromAdvances(nextHistory.size).id
            )
        } else {
            character
        }

        return when (action) {
            is AdvanceRewardAction.TakeEdge -> applyEdgeReward(baseChar, targetStepIndex, action.edgeId, lang)
            is AdvanceRewardAction.RaiseHighSkill -> applyHighSkillReward(baseChar, targetStepIndex, action.skillId, lang)
            is AdvanceRewardAction.RaiseTwoLowSkills -> applyTwoLowSkillsReward(
                baseChar,
                targetStepIndex,
                action.firstSkillId,
                action.secondSkillId,
                lang
            )
            is AdvanceRewardAction.RaiseAttribute -> applyAttributeReward(baseChar, targetStepIndex, action.attr, lang)
            is AdvanceRewardAction.RemoveMinorHindrance -> applyRemoveMinorReward(baseChar, targetStepIndex, action.hindranceId, lang)
            is AdvanceRewardAction.ReduceMajorHindrance -> applyReduceMajorReward(baseChar, targetStepIndex, action.majorHindranceId, lang)
            is AdvanceRewardAction.RemoveMajorHindrancePair -> applyRemoveMajorPairReward(
                baseChar,
                targetStepIndex,
                action.partnerStepIndex,
                action.majorHindranceId,
                lang
            )
        }
    }

    private fun applyEdgeReward(
        char: SwadeCharacter,
        stepIndex: Int,
        edgeId: String,
        lang: AppLanguage
    ): Result<Pair<SwadeCharacter, String>> {
        val edge = SwadeCatalog.edgeById(edgeId)
            ?: return Result.failure(
                IllegalArgumentException(
                    LocalizationCatalog.tr("model_adv_err_edge_not_found", "Edge not found", "Черта не найдена", lang)
                )
            )
        val (ok, reason) = edgeEligibility(char, stepIndex, edge, lang)
        if (!ok) {
            return Result.failure(
                IllegalStateException(
                    reason ?: LocalizationCatalog.tr("model_adv_err_edge_unavailable", "Edge unavailable", "Черта недоступна", lang)
                )
            )
        }

        val nextEdges = char.edgeIds + edge.id
        val nextSkills = char.skills.toMutableMap()
        val tradition = SwadeMagicRules.traditionForEdge(edge.id)
        var unlockedSkillId: String? = null
        if (tradition != null && (nextSkills[tradition.skillId]?.toInt() ?: 0) < 4) {
            nextSkills[tradition.skillId] = 4L
            unlockedSkillId = tradition.skillId
        }

        val completedRecord = AdvanceRecord(
            stepIndex = stepIndex,
            status = AdvanceSlotStatus.COMPLETED,
            rewardType = AdvanceRewardType.EDGE,
            edgeId = edge.id,
            unlockedArcaneSkillId = unlockedSkillId
        )
        val nextHistory = char.advanceHistory.map { if (it.stepIndex == stepIndex) completedRecord else it }
        val updated = char.copy(
            edgeIds = nextEdges,
            skills = nextSkills,
            advanceHistory = nextHistory
        )
        val msg = LocalizationCatalog.tr(
            key = "model_adv_msg_edge_gained",
            defaultEn = "Advance #%1\$d: gained Edge \"%2\$s\"",
            legacyRu = "Продвижение #%1\$d: получена черта «%2\$s»",
            lang = lang,
            stepIndex,
            edge.name(lang)
        )
        return Result.success(updated to msg)
    }

    private fun applyHighSkillReward(
        char: SwadeCharacter,
        stepIndex: Int,
        skillId: String,
        lang: AppLanguage
    ): Result<Pair<SwadeCharacter, String>> {
        val skill = SwadeCatalog.skillById(skillId)
            ?: return Result.failure(
                IllegalArgumentException(
                    LocalizationCatalog.tr("model_adv_err_skill_not_found", "Skill not found", "Навык не найден", lang)
                )
            )
        val (ok, reason) = highSkillEligibility(char, skill, lang)
        if (!ok) {
            return Result.failure(
                IllegalStateException(
                    reason ?: LocalizationCatalog.tr("model_adv_err_skill_unavailable", "Skill unavailable", "Навык недоступен", lang)
                )
            )
        }

        val curDie = char.skillDie(skill.id)
        val maxDie = SwadeCalculator.maxSkillDie(char.ancestryId, skill.id)
        val nextDie = SwadeCalculator.nextDieSides(curDie, maxDie)
            ?: return Result.failure(
                IllegalStateException(
                    LocalizationCatalog.tr("model_adv_err_max_reached", "Maximum reached", "Достигнут максимум", lang)
                )
            )
        val rawPrevDie = char.skills[skill.id]?.toInt() ?: curDie

        val nextSkills = char.skills.toMutableMap()
        nextSkills[skill.id] = nextDie.toLong()
        val completedRecord = AdvanceRecord(
            stepIndex = stepIndex,
            status = AdvanceSlotStatus.COMPLETED,
            rewardType = AdvanceRewardType.SKILL_ABOVE_ATTR,
            skillChanges = listOf(AdvanceSkillChange(skill.id, rawPrevDie, nextDie))
        )
        val nextHistory = char.advanceHistory.map { if (it.stepIndex == stepIndex) completedRecord else it }
        val updated = char.copy(skills = nextSkills, advanceHistory = nextHistory)
        val msg = LocalizationCatalog.tr(
            key = "model_adv_msg_high_skill",
            defaultEn = "Advance #%1\$d: %2\$s %3\$s → %4\$s",
            legacyRu = "Продвижение #%1\$d: %2\$s %3\$s → %4\$s",
            lang = lang,
            stepIndex,
            skill.name(lang),
            SwadeDie.formatSides(curDie),
            SwadeDie.formatSides(nextDie)
        )
        return Result.success(updated to msg)
    }

    private fun applyTwoLowSkillsReward(
        char: SwadeCharacter,
        stepIndex: Int,
        firstSkillId: String,
        secondSkillId: String,
        lang: AppLanguage
    ): Result<Pair<SwadeCharacter, String>> {
        if (firstSkillId == secondSkillId) {
            return Result.failure(
                IllegalArgumentException(
                    LocalizationCatalog.tr("model_adv_err_two_distinct_skills", "Select two different skills", "Выберите два разных навыка", lang)
                )
            )
        }
        val firstSkill = SwadeCatalog.skillById(firstSkillId)
            ?: return Result.failure(
                IllegalArgumentException(
                    LocalizationCatalog.tr("model_adv_err_skill_not_found", "Skill not found", "Навык не найден", lang)
                )
            )
        val secondSkill = SwadeCatalog.skillById(secondSkillId)
            ?: return Result.failure(
                IllegalArgumentException(
                    LocalizationCatalog.tr("model_adv_err_skill_not_found", "Skill not found", "Навык не найден", lang)
                )
            )

        val unavail = LocalizationCatalog.tr("model_adv_err_unavailable", "Unavailable", "Недоступно", lang)
        val (ok1, reason1) = lowSkillEligibility(char, firstSkill, lang)
        if (!ok1) return Result.failure(IllegalStateException(reason1 ?: unavail))
        val (ok2, reason2) = lowSkillEligibility(char, secondSkill, lang)
        if (!ok2) return Result.failure(IllegalStateException(reason2 ?: unavail))

        val nextSkills = char.skills.toMutableMap()
        val changes = mutableListOf<AdvanceSkillChange>()
        listOf(firstSkill, secondSkill).forEach { skill ->
            val curDie = char.skillDie(skill.id)
            val maxDie = SwadeCalculator.maxSkillDie(char.ancestryId, skill.id)
            val nextDie = SwadeCalculator.nextDieSides(curDie, maxDie)
                ?: return Result.failure(
                    IllegalStateException(
                        LocalizationCatalog.tr("model_adv_err_max_reached", "Maximum reached", "Достигнут максимум", lang)
                    )
                )
            val rawPrev = char.skills[skill.id]?.toInt() ?: 0
            nextSkills[skill.id] = nextDie.toLong()
            changes.add(AdvanceSkillChange(skill.id, rawPrev, nextDie))
        }

        val completedRecord = AdvanceRecord(
            stepIndex = stepIndex,
            status = AdvanceSlotStatus.COMPLETED,
            rewardType = AdvanceRewardType.TWO_SKILLS_BELOW_ATTR,
            skillChanges = changes
        )
        val nextHistory = char.advanceHistory.map { if (it.stepIndex == stepIndex) completedRecord else it }
        val updated = char.copy(skills = nextSkills, advanceHistory = nextHistory)
        val msg = LocalizationCatalog.tr(
            key = "model_adv_msg_two_skills",
            defaultEn = "Advance #%1\$d: %2\$s & %3\$s raised",
            legacyRu = "Продвижение #%1\$d: повышены %2\$s и %3\$s",
            lang = lang,
            stepIndex,
            firstSkill.name(lang),
            secondSkill.name(lang)
        )
        return Result.success(updated to msg)
    }

    private fun applyAttributeReward(
        char: SwadeCharacter,
        stepIndex: Int,
        attr: SwadeAttribute,
        lang: AppLanguage
    ): Result<Pair<SwadeCharacter, String>> {
        val (ok, reason) = attributeEligibility(char, stepIndex, attr, lang)
        if (!ok) {
            return Result.failure(
                IllegalStateException(
                    reason ?: LocalizationCatalog.tr("model_adv_err_attr_unavailable", "Attribute unavailable", "Характеристика недоступна", lang)
                )
            )
        }

        val curDie = char.attributeDie(attr)
        val maxDie = SwadeCalculator.maxAttributeDie(char, attr)
        val nextDie = SwadeCalculator.nextDieSides(curDie, maxDie)
            ?: return Result.failure(
                IllegalStateException(
                    LocalizationCatalog.tr("model_adv_err_max_reached", "Maximum reached", "Достигнут максимум", lang)
                )
            )

        val completedRecord = AdvanceRecord(
            stepIndex = stepIndex,
            status = AdvanceSlotStatus.COMPLETED,
            rewardType = AdvanceRewardType.ATTRIBUTE,
            attribute = attr,
            prevAttributeDie = curDie,
            newAttributeDie = nextDie
        )
        val nextHistory = char.advanceHistory.map { if (it.stepIndex == stepIndex) completedRecord else it }
        val updated = setAttributeDie(char, attr, nextDie).copy(advanceHistory = nextHistory)
        val msg = LocalizationCatalog.tr(
            key = "model_adv_msg_attr",
            defaultEn = "Advance #%1\$d: %2\$s %3\$s → %4\$s",
            legacyRu = "Продвижение #%1\$d: %2\$s %3\$s → %4\$s",
            lang = lang,
            stepIndex,
            attr.title(lang),
            SwadeDie.formatSides(curDie),
            SwadeDie.formatSides(nextDie)
        )
        return Result.success(updated to msg)
    }

    private fun applyRemoveMinorReward(
        char: SwadeCharacter,
        stepIndex: Int,
        hindranceId: String,
        lang: AppLanguage
    ): Result<Pair<SwadeCharacter, String>> {
        val idx = char.hindrances.indexOf(hindranceId)
        val def = SwadeCatalog.hindranceById(hindranceId)
        if (idx < 0 || def == null || def.level != HindranceSeverity.MINOR) {
            return Result.failure(
                IllegalStateException(
                    LocalizationCatalog.tr(
                        key = "model_adv_err_minor_not_found",
                        defaultEn = "Minor Hindrance not found on character",
                        legacyRu = "Мелкий изъян не найден у персонажа",
                        lang = lang
                    )
                )
            )
        }
        val nextHindrances = char.hindrances.toMutableList().apply { removeAt(idx) }
        val completedRecord = AdvanceRecord(
            stepIndex = stepIndex,
            status = AdvanceSlotStatus.COMPLETED,
            rewardType = AdvanceRewardType.REMOVE_MINOR_HINDRANCE,
            removedHindranceId = def.id,
            removedHindranceIndex = idx
        )
        val nextHistory = char.advanceHistory.map { if (it.stepIndex == stepIndex) completedRecord else it }
        val updated = char.copy(hindrances = nextHindrances, advanceHistory = nextHistory)
        val msg = LocalizationCatalog.tr(
            key = "model_adv_msg_minor_removed",
            defaultEn = "Advance #%1\$d: removed Minor Hindrance \"%2\$s\"",
            legacyRu = "Продвижение #%1\$d: убран мелкий изъян «%2\$s»",
            lang = lang,
            stepIndex,
            def.name(lang)
        )
        return Result.success(updated to msg)
    }

    private fun applyReduceMajorReward(
        char: SwadeCharacter,
        stepIndex: Int,
        majorHindranceId: String,
        lang: AppLanguage
    ): Result<Pair<SwadeCharacter, String>> {
        val idx = char.hindrances.indexOf(majorHindranceId)
        val majorDef = SwadeCatalog.hindranceById(majorHindranceId)
        val minorDef = majorDef?.let { minorVersionForMajor(it) }
        if (idx < 0 || majorDef == null || minorDef == null) {
            return Result.failure(
                IllegalStateException(
                    LocalizationCatalog.tr(
                        key = "model_adv_err_major_not_reducible",
                        defaultEn = "This Major Hindrance cannot be reduced to Minor",
                        legacyRu = "Этот крупный изъян нельзя понизить до мелкого",
                        lang = lang
                    )
                )
            )
        }
        val nextHindrances = char.hindrances.toMutableList().apply { set(idx, minorDef.id) }
        val completedRecord = AdvanceRecord(
            stepIndex = stepIndex,
            status = AdvanceSlotStatus.COMPLETED,
            rewardType = AdvanceRewardType.REDUCE_MAJOR_HINDRANCE,
            removedHindranceId = majorDef.id,
            reducedToHindranceId = minorDef.id,
            removedHindranceIndex = idx
        )
        val nextHistory = char.advanceHistory.map { if (it.stepIndex == stepIndex) completedRecord else it }
        val updated = char.copy(hindrances = nextHindrances, advanceHistory = nextHistory)
        val msg = LocalizationCatalog.tr(
            key = "model_adv_msg_major_reduced",
            defaultEn = "Advance #%1\$d: reduced \"%2\$s\" to Minor",
            legacyRu = "Продвижение #%1\$d: «%2\$s» понижен до мелкого",
            lang = lang,
            stepIndex,
            majorDef.name(lang)
        )
        return Result.success(updated to msg)
    }

    private fun applyRemoveMajorPairReward(
        char: SwadeCharacter,
        stepIndex: Int,
        partnerStepIndex: Int,
        majorHindranceId: String,
        lang: AppLanguage
    ): Result<Pair<SwadeCharacter, String>> {
        if (stepIndex == partnerStepIndex) {
            return Result.failure(
                IllegalArgumentException(
                    LocalizationCatalog.tr(
                        key = "model_adv_err_pair_distinct",
                        defaultEn = "Two distinct deferred advances are required",
                        legacyRu = "Требуются два разных отложенных повышения",
                        lang = lang
                    )
                )
            )
        }
        val slotA = char.advanceHistory.firstOrNull { it.stepIndex == stepIndex }
        val slotB = char.advanceHistory.firstOrNull { it.stepIndex == partnerStepIndex }
        if (slotA?.status != AdvanceSlotStatus.DEFERRED || slotB?.status != AdvanceSlotStatus.DEFERRED) {
            return Result.failure(
                IllegalStateException(
                    LocalizationCatalog.tr(
                        key = "model_adv_err_pair_deferred",
                        defaultEn = "Both advances must be deferred to remove a Major Hindrance",
                        legacyRu = "Оба повышения должны быть отложенными для снятия крупного изъяна",
                        lang = lang
                    )
                )
            )
        }
        val idx = char.hindrances.indexOf(majorHindranceId)
        val majorDef = SwadeCatalog.hindranceById(majorHindranceId)
        if (idx < 0 || majorDef == null || majorDef.level != HindranceSeverity.MAJOR) {
            return Result.failure(
                IllegalStateException(
                    LocalizationCatalog.tr(
                        key = "model_adv_err_major_not_found",
                        defaultEn = "Major Hindrance not found on character",
                        legacyRu = "Крупный изъян не найден у персонажа",
                        lang = lang
                    )
                )
            )
        }
        val nextHindrances = char.hindrances.toMutableList().apply { removeAt(idx) }
        val nextHistory = char.advanceHistory.map { rec ->
            when (rec.stepIndex) {
                stepIndex -> AdvanceRecord(
                    stepIndex = stepIndex,
                    status = AdvanceSlotStatus.COMPLETED,
                    rewardType = AdvanceRewardType.REMOVE_MAJOR_HINDRANCE_PAIR,
                    removedHindranceId = majorDef.id,
                    removedHindranceIndex = idx,
                    pairedStepIndex = partnerStepIndex
                )
                partnerStepIndex -> AdvanceRecord(
                    stepIndex = partnerStepIndex,
                    status = AdvanceSlotStatus.COMPLETED,
                    rewardType = AdvanceRewardType.REMOVE_MAJOR_HINDRANCE_PAIR,
                    removedHindranceId = majorDef.id,
                    removedHindranceIndex = idx,
                    pairedStepIndex = stepIndex
                )
                else -> rec
            }
        }
        val updated = char.copy(hindrances = nextHindrances, advanceHistory = nextHistory)
        val firstNum = minOf(stepIndex, partnerStepIndex)
        val secondNum = maxOf(stepIndex, partnerStepIndex)
        val msg = LocalizationCatalog.tr(
            key = "model_adv_msg_major_removed_pair",
            defaultEn = "Advances #%1\$d & #%2\$d: removed Major Hindrance \"%3\$s\"",
            legacyRu = "Повышения #%1\$d и #%2\$d: убран крупный изъян «%3\$s»",
            lang = lang,
            firstNum,
            secondNum,
            majorDef.name(lang)
        )
        return Result.success(updated to msg)
    }

    fun cancelDeferredLatestAdvance(
        character: SwadeCharacter,
        stepIndex: Int,
        lang: AppLanguage = AppLanguageHolder.current
    ): Result<Pair<SwadeCharacter, String>> {
        val last = character.advanceHistory.lastOrNull()
        if (last == null || last.stepIndex != stepIndex || last.status != AdvanceSlotStatus.DEFERRED) {
            return Result.failure(
                IllegalStateException(
                    LocalizationCatalog.tr(
                        key = "model_adv_err_cancel_latest_only",
                        defaultEn = "Only the latest deferred advance can be cancelled",
                        legacyRu = "Отменить можно только крайнее отложенное повышение",
                        lang = lang
                    )
                )
            )
        }
        val nextHistory = character.advanceHistory.dropLast(1)
        val newRank = SwadeRank.fromAdvances(nextHistory.size)
        val updated = character.copy(
            advanceHistory = nextHistory,
            advances = nextHistory.size.toLong(),
            rank = newRank.id
        )
        val msg = LocalizationCatalog.tr(
            key = "model_adv_msg_deferred_cancelled",
            defaultEn = "Deferred Advance #%1\$d cancelled",
            legacyRu = "Отложенное продвижение #%1\$d отменено",
            lang = lang,
            stepIndex
        )
        return Result.success(updated to msg)
    }

    fun revertLatestAdvance(
        character: SwadeCharacter,
        lang: AppLanguage = AppLanguageHolder.current
    ): Result<Pair<SwadeCharacter, String>> {
        val last = character.advanceHistory.lastOrNull()
            ?: return Result.failure(
                IllegalStateException(
                    LocalizationCatalog.tr(
                        key = "model_adv_err_no_revert",
                        defaultEn = "No advances to revert",
                        legacyRu = "Нет продвижений для отката",
                        lang = lang
                    )
                )
            )

        if (last.status == AdvanceSlotStatus.DEFERRED) {
            return cancelDeferredLatestAdvance(character, last.stepIndex, lang)
        }

        var workingChar = character
        var nextHistory = character.advanceHistory.dropLast(1)

        when (last.rewardType) {
            AdvanceRewardType.EDGE -> {
                val edgeId = last.edgeId
                if (edgeId != null) {
                    val nextEdges = workingChar.edgeIds.toMutableList()
                    val idx = nextEdges.lastIndexOf(edgeId)
                    if (idx >= 0) nextEdges.removeAt(idx)
                    workingChar = workingChar.copy(edgeIds = nextEdges)
                }
                val unlockedSkill = last.unlockedArcaneSkillId
                if (unlockedSkill != null) {
                    val curDie = workingChar.skills[unlockedSkill]?.toInt() ?: 0
                    val stillUnlocked = SwadeMagicRules.isArcaneSkillUnlocked(workingChar, unlockedSkill)
                    if (!stillUnlocked && curDie <= 4) {
                        val nextSkills = workingChar.skills.toMutableMap()
                        val floor = SwadeCalculator.minSkillDie(workingChar, unlockedSkill)
                        if (floor == 0) nextSkills.remove(unlockedSkill) else nextSkills[unlockedSkill] = floor.toLong()
                        workingChar = workingChar.copy(skills = nextSkills)
                    }
                }
            }
            AdvanceRewardType.SKILL_ABOVE_ATTR,
            AdvanceRewardType.TWO_SKILLS_BELOW_ATTR -> {
                val nextSkills = workingChar.skills.toMutableMap()
                last.skillChanges.forEach { change ->
                    if (change.prevDie <= 0) {
                        nextSkills.remove(change.skillId)
                    } else {
                        nextSkills[change.skillId] = change.prevDie.toLong()
                    }
                }
                workingChar = workingChar.copy(skills = nextSkills)
            }
            AdvanceRewardType.ATTRIBUTE -> {
                val attr = last.attribute
                val prevDie = last.prevAttributeDie
                if (attr != null && prevDie != null) {
                    workingChar = setAttributeDie(workingChar, attr, prevDie)
                }
            }
            AdvanceRewardType.REMOVE_MINOR_HINDRANCE -> {
                val hindId = last.removedHindranceId
                if (hindId != null && hindId !in workingChar.hindrances) {
                    val nextHindrances = workingChar.hindrances.toMutableList()
                    val insertIdx = (last.removedHindranceIndex ?: nextHindrances.size).coerceIn(0, nextHindrances.size)
                    nextHindrances.add(insertIdx, hindId)
                    workingChar = workingChar.copy(hindrances = nextHindrances)
                }
            }
            AdvanceRewardType.REDUCE_MAJOR_HINDRANCE -> {
                val origMajor = last.removedHindranceId
                val minorId = last.reducedToHindranceId
                if (origMajor != null) {
                    val nextHindrances = workingChar.hindrances.toMutableList()
                    val minorIdx = if (minorId != null) nextHindrances.indexOf(minorId) else -1
                    if (minorIdx >= 0) {
                        nextHindrances[minorIdx] = origMajor
                    } else if (origMajor !in nextHindrances) {
                        val insertIdx = (last.removedHindranceIndex ?: nextHindrances.size).coerceIn(0, nextHindrances.size)
                        nextHindrances.add(insertIdx, origMajor)
                    }
                    workingChar = workingChar.copy(hindrances = nextHindrances)
                }
            }
            AdvanceRewardType.REMOVE_MAJOR_HINDRANCE_PAIR -> {
                val origMajor = last.removedHindranceId
                if (origMajor != null && origMajor !in workingChar.hindrances) {
                    val nextHindrances = workingChar.hindrances.toMutableList()
                    val insertIdx = (last.removedHindranceIndex ?: nextHindrances.size).coerceIn(0, nextHindrances.size)
                    nextHindrances.add(insertIdx, origMajor)
                    workingChar = workingChar.copy(hindrances = nextHindrances)
                }
                val partnerIdx = last.pairedStepIndex
                if (partnerIdx != null) {
                    nextHistory = nextHistory.map { rec ->
                        if (rec.stepIndex == partnerIdx) {
                            AdvanceRecord(stepIndex = partnerIdx, status = AdvanceSlotStatus.DEFERRED)
                        } else {
                            rec
                        }
                    }
                }
            }
            null -> Unit
        }

        val newRank = SwadeRank.fromAdvances(nextHistory.size)
        val finalChar = workingChar.copy(
            advanceHistory = nextHistory,
            advances = nextHistory.size.toLong(),
            rank = newRank.id
        )
        val msg = LocalizationCatalog.tr(
            key = "model_adv_msg_reverted",
            defaultEn = "Reverted Advance #%1\$d",
            legacyRu = "Откачено продвижение #%1\$d",
            lang = lang,
            last.stepIndex
        )
        return Result.success(finalChar to msg)
    }

    fun describeRecord(
        record: AdvanceRecord,
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        if (record.status == AdvanceSlotStatus.DEFERRED) {
            return LocalizationCatalog.tr(
                key = "model_adv_desc_deferred",
                defaultEn = "Deferred (reward not selected yet)",
                legacyRu = "Отложено (награда ещё не выбрана)",
                lang = lang
            )
        }
        return when (record.rewardType) {
            AdvanceRewardType.EDGE -> {
                val edgeName = record.edgeId?.let { SwadeCatalog.edgeById(it)?.name(lang) } ?: record.edgeId.orEmpty()
                LocalizationCatalog.tr(
                    key = "model_adv_desc_edge",
                    defaultEn = "Gained Edge: %1\$s",
                    legacyRu = "Получена черта: «%1\$s»",
                    lang = lang,
                    edgeName
                )
            }
            AdvanceRewardType.SKILL_ABOVE_ATTR -> {
                val change = record.skillChanges.firstOrNull()
                if (change == null) {
                    LocalizationCatalog.tr("model_adv_desc_skill_generic", "Raised skill", "Повышен навык", lang)
                } else {
                    val name = SwadeCatalog.skillById(change.skillId)?.name(lang) ?: change.skillId
                    val fromStr = SwadeDie.formatSides(change.prevDie)
                    val toStr = SwadeDie.formatSides(change.newDie)
                    LocalizationCatalog.tr(
                        key = "model_adv_desc_skill",
                        defaultEn = "Raised %1\$s: %2\$s → %3\$s",
                        legacyRu = "Повышен навык «%1\$s»: %2\$s → %3\$s",
                        lang = lang,
                        name,
                        fromStr,
                        toStr
                    )
                }
            }
            AdvanceRewardType.TWO_SKILLS_BELOW_ATTR -> {
                val noneStr = LocalizationCatalog.tr("model_adv_skill_none", "none", "—", lang)
                val parts = record.skillChanges.joinToString(", ") { change ->
                    val name = SwadeCatalog.skillById(change.skillId)?.name(lang) ?: change.skillId
                    val fromStr = if (change.prevDie <= 0) noneStr else SwadeDie.formatSides(change.prevDie)
                    val toStr = SwadeDie.formatSides(change.newDie)
                    "$name $fromStr → $toStr"
                }
                LocalizationCatalog.tr(
                    key = "model_adv_desc_two_skills",
                    defaultEn = "Raised 2 skills: %1\$s",
                    legacyRu = "Повышены 2 навыка: %1\$s",
                    lang = lang,
                    parts
                )
            }
            AdvanceRewardType.ATTRIBUTE -> {
                val attrName = record.attribute?.title(lang).orEmpty()
                val fromStr = SwadeDie.formatSides(record.prevAttributeDie ?: 4)
                val toStr = SwadeDie.formatSides(record.newAttributeDie ?: 6)
                LocalizationCatalog.tr(
                    key = "model_adv_desc_attr",
                    defaultEn = "Raised %1\$s: %2\$s → %3\$s",
                    legacyRu = "Повышена характеристика «%1\$s»: %2\$s → %3\$s",
                    lang = lang,
                    attrName,
                    fromStr,
                    toStr
                )
            }
            AdvanceRewardType.REMOVE_MINOR_HINDRANCE -> {
                val name = record.removedHindranceId?.let { SwadeCatalog.hindranceById(it)?.name(lang) }
                    ?: record.removedHindranceId.orEmpty()
                LocalizationCatalog.tr(
                    key = "model_adv_desc_minor_removed",
                    defaultEn = "Removed Minor Hindrance: %1\$s",
                    legacyRu = "Убран мелкий изъян: «%1\$s»",
                    lang = lang,
                    name
                )
            }
            AdvanceRewardType.REDUCE_MAJOR_HINDRANCE -> {
                val name = record.removedHindranceId?.let { SwadeCatalog.hindranceById(it)?.name(lang) }
                    ?: record.removedHindranceId.orEmpty()
                LocalizationCatalog.tr(
                    key = "model_adv_desc_major_reduced",
                    defaultEn = "Reduced Major Hindrance to Minor: %1\$s",
                    legacyRu = "Крупный изъян «%1\$s» понижен до мелкого",
                    lang = lang,
                    name
                )
            }
            AdvanceRewardType.REMOVE_MAJOR_HINDRANCE_PAIR -> {
                val name = record.removedHindranceId?.let { SwadeCatalog.hindranceById(it)?.name(lang) }
                    ?: record.removedHindranceId.orEmpty()
                val s1 = minOf(record.stepIndex, record.pairedStepIndex ?: record.stepIndex)
                val s2 = maxOf(record.stepIndex, record.pairedStepIndex ?: record.stepIndex)
                LocalizationCatalog.tr(
                    key = "model_adv_desc_major_removed",
                    defaultEn = "Removed Major Hindrance \"%1\$s\" (steps #%2\$d & #%3\$d)",
                    legacyRu = "Убран крупный изъян «%1\$s» за шаги #%2\$d и #%3\$d",
                    lang = lang,
                    name,
                    s1,
                    s2
                )
            }
            null -> LocalizationCatalog.tr("model_adv_desc_completed", "Completed", "Выполнено", lang)
        }
    }

    private fun setAttributeDie(
        char: SwadeCharacter,
        attr: SwadeAttribute,
        newDie: Int
    ): SwadeCharacter = when (attr) {
        SwadeAttribute.AGILITY -> char.copy(agilityDie = newDie.toLong())
        SwadeAttribute.SMARTS -> char.copy(smartsDie = newDie.toLong())
        SwadeAttribute.SPIRIT -> char.copy(spiritDie = newDie.toLong())
        SwadeAttribute.STRENGTH -> char.copy(strengthDie = newDie.toLong())
        SwadeAttribute.VIGOR -> char.copy(vigorDie = newDie.toLong())
    }
}
