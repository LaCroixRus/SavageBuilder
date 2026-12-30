package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.LocalizationCatalog

internal object SwadeAdvancementEligibility {

    fun canRaiseAttributeOnStep(
        character: SwadeCharacter,
        targetStepIndex: Int,
        lang: AppLanguage
    ): Pair<Boolean, String?> {
        val slotRank = SwadeAdvancementEngine.rankForStep(targetStepIndex)
        if (slotRank != SwadeRank.LEGENDARY) {
            val alreadyRaisedInRank = character.advanceHistory.any { rec ->
                rec.stepIndex != targetStepIndex &&
                    rec.status == AdvanceSlotStatus.COMPLETED &&
                    rec.rewardType == AdvanceRewardType.ATTRIBUTE &&
                    SwadeAdvancementEngine.rankForStep(rec.stepIndex) == slotRank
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
        lang: AppLanguage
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
        lang: AppLanguage,
        isWildCard: Boolean = true
    ): Pair<Boolean, String?> {
        val evalChar = SwadeAdvancementEngine.characterForStepSelection(character, targetStepIndex)
        val effectiveEdges = SwadeCalculator.effectiveEdgeIds(evalChar)
        val slotRank = SwadeAdvancementEngine.rankForStep(targetStepIndex)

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
                        SwadeAdvancementEngine.rankForStep(rec.stepIndex) == slotRank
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

        return SwadeCalculator.checkEdgePrerequisites(edge, evalChar, lang, isWildCard)
    }

    fun highSkillEligibility(
        character: SwadeCharacter,
        skill: SwadeSkillDef,
        lang: AppLanguage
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
        lang: AppLanguage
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
}
