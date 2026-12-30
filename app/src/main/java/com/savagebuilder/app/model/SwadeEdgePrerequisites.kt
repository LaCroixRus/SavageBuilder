package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

internal object SwadeEdgePrerequisites {

    fun checkEdgePrerequisites(
        edge: SwadeEdgeDef,
        character: SwadeCharacter,
        lang: AppLanguage = AppLanguageHolder.current,
        isWildCard: Boolean = true
    ): Pair<Boolean, String?> {
        val conflictReason = SwadeConflictRules.edgeConflictReason(edge.id, character, lang)
        if (conflictReason != null) {
            return false to conflictReason
        }

        for (req in edge.requirements) {
            val (ok, reason) = evaluateRequirement(req, character, lang, isWildCard)
            if (!ok) return false to reason
        }
        return true to null
    }

    private fun evaluateRequirement(
        req: EdgeRequirement,
        character: SwadeCharacter,
        lang: AppLanguage,
        isWildCard: Boolean
    ): Pair<Boolean, String?> {
        return when (req) {
            EdgeRequirement.WildCardReq -> if (isWildCard) {
                true to null
            } else {
                false to LocalizationCatalog.tr(
                    key = "model_prereq_wild_card",
                    defaultEn = "Requires Wild Card",
                    legacyRu = "Требуется Дикая Карта",
                    lang = lang
                )
            }
            is EdgeRequirement.RankReq -> {
                val rank = SwadeRank.fromId(character.rank)
                if (rank.ordinal >= req.minRank.ordinal) true to null
                else false to LocalizationCatalog.tr(
                    key = "model_prereq_rank",
                    defaultEn = "Requires Rank: %1\$s",
                    legacyRu = "Требуется ранг: %1\$s",
                    lang = lang,
                    req.minRank.title(lang)
                )
            }
            is EdgeRequirement.AttrReq -> {
                if (character.attributeDie(req.attr) >= req.minDie) true to null
                else false to LocalizationCatalog.tr(
                    key = "model_prereq_attr",
                    defaultEn = "Requires %1\$s %2\$s+",
                    legacyRu = "Требуется %1\$s %2\$s+",
                    lang = lang,
                    req.attr.title(lang),
                    SwadeDie.formatSides(req.minDie)
                )
            }
            is EdgeRequirement.SkillReq -> {
                if (character.skillDie(req.skillId) >= req.minDie) true to null
                else {
                    val skillName = SwadeCatalog.resolveSkill(character, req.skillId)?.name(lang) ?: req.skillId
                    false to LocalizationCatalog.tr(
                        key = "model_prereq_skill",
                        defaultEn = "Requires skill \"%1\$s\" %2\$s+",
                        legacyRu = "Требуется навык «%1\$s» %2\$s+",
                        lang = lang,
                        skillName,
                        SwadeDie.formatSides(req.minDie)
                    )
                }
            }
            is EdgeRequirement.EdgeReq -> {
                if (req.edgeId in SwadeCalculator.effectiveEdgeIds(character)) true to null
                else {
                    val edgeName = SwadeCatalog.resolveEdge(character, req.edgeId)?.name(lang) ?: req.edgeId
                    false to LocalizationCatalog.tr(
                        key = "model_prereq_edge",
                        defaultEn = "Requires Edge \"%1\$s\"",
                        legacyRu = "Требуется черта «%1\$s»",
                        lang = lang,
                        edgeName
                    )
                }
            }
            is EdgeRequirement.HindranceReq -> {
                if (req.hindranceId in SwadeCalculator.effectiveHindranceIds(character)) true to null
                else {
                    val hindName = SwadeCatalog.resolveHindrance(character, req.hindranceId)?.name(lang)
                        ?: req.hindranceId
                    false to LocalizationCatalog.tr(
                        key = "model_prereq_hindrance",
                        defaultEn = "Requires Hindrance \"%1\$s\"",
                        legacyRu = "Требуется изъян «%1\$s»",
                        lang = lang,
                        hindName
                    )
                }
            }
            is EdgeRequirement.OrReq -> {
                val results = req.children.map { evaluateRequirement(it, character, lang, isWildCard) }
                if (results.any { it.first }) true to null
                else {
                    val orSep = LocalizationCatalog.tr("model_prereq_or_sep", " or ", " или ", lang)
                    val joined = req.children.joinToString(orSep) { describeCondition(it, character, lang) }
                    false to LocalizationCatalog.tr(
                        key = "model_prereq_requires_colon",
                        defaultEn = "Requires: %1\$s",
                        legacyRu = "Требуется: %1\$s",
                        lang = lang,
                        joined
                    )
                }
            }
        }
    }

    private fun describeCondition(req: EdgeRequirement, character: SwadeCharacter, lang: AppLanguage): String = when (req) {
        EdgeRequirement.WildCardReq -> LocalizationCatalog.tr(
            key = "model_trait_wildcard",
            defaultEn = "Wild Card",
            legacyRu = "Дикая карта",
            lang = lang
        )
        is EdgeRequirement.RankReq -> req.minRank.title(lang)
        is EdgeRequirement.AttrReq -> "${req.attr.title(lang)} ${SwadeDie.formatSides(req.minDie)}+"
        is EdgeRequirement.SkillReq -> {
            val skillName = SwadeCatalog.resolveSkill(character, req.skillId)?.name(lang) ?: req.skillId
            "«$skillName» ${SwadeDie.formatSides(req.minDie)}+"
        }
        is EdgeRequirement.EdgeReq -> SwadeCatalog.resolveEdge(character, req.edgeId)?.name(lang) ?: req.edgeId
        is EdgeRequirement.HindranceReq -> SwadeCatalog.resolveHindrance(character, req.hindranceId)?.name(lang) ?: req.hindranceId
        is EdgeRequirement.OrReq -> {
            val orSep = LocalizationCatalog.tr("model_prereq_or_sep", " or ", " или ", lang)
            req.children.joinToString(orSep) { describeCondition(it, character, lang) }
        }
    }
}
