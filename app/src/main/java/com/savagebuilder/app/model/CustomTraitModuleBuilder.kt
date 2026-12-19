package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

data class CustomEdgeDraft(
    val moduleId: String? = null,
    val name: String = "",
    val category: EdgeCategory = EdgeCategory.BACKGROUND,
    val minRank: SwadeRank = SwadeRank.NOVICE,
    val extraRequirements: List<EdgeRequirement> = emptyList(),
    val reqSummary: String = "",
    val description: String = "",
    val effects: List<StatEffect> = emptyList()
)

data class CustomHindranceDraft(
    val moduleId: String? = null,
    val name: String = "",
    val includeMinor: Boolean = true,
    val includeMajor: Boolean = false,
    val minorDescription: String = "",
    val majorDescription: String = "",
    val minorEffects: List<StatEffect> = emptyList(),
    val majorEffects: List<StatEffect> = emptyList()
)

data class CustomSkillDraft(
    val moduleId: String? = null,
    val name: String = "",
    val linkedAttribute: SwadeAttribute = SwadeAttribute.AGILITY,
    val description: String = ""
)

data class CustomAbilityDraft(
    val moduleId: String? = null,
    val name: String = "",
    val description: String = "",
    val polarity: String = "positive",
    val costMagnitude: Int = 1,
    val maxRepeats: Int? = 1,
    val effects: List<StatEffect> = emptyList()
) {
    val signedCost: Int
        get() = if (polarity == "negative") -costMagnitude.coerceAtLeast(1) else costMagnitude.coerceAtLeast(1)
}

object CustomTraitModuleBuilder {

    fun formatSingleEdgeRequirement(
        req: EdgeRequirement,
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        return when (req) {
            is EdgeRequirement.RankReq -> req.minRank.title(lang)
            EdgeRequirement.WildCardReq -> LocalizationCatalog.tr("model_trait_wildcard", "Wild Card", "Дикая карта", lang)
            is EdgeRequirement.AttrReq -> "${req.attr.title(lang)} ${SwadeDie.formatSides(req.minDie)}+"
            is EdgeRequirement.SkillReq -> {
                val skillName = SwadeCatalog.skillById(req.skillId)?.name(lang) ?: req.skillId
                "$skillName ${SwadeDie.formatSides(req.minDie)}+"
            }
            is EdgeRequirement.HindranceReq -> {
                val hind = SwadeCatalog.hindranceById(req.hindranceId)
                val hindName = if (hind != null) {
                    val sameGroupCount = SwadeCatalog.hindrances.count { it.groupId == hind.groupId }
                    if (sameGroupCount > 1) "${hind.name(lang)} (${hind.level.title(lang)})" else hind.name(lang)
                } else {
                    req.hindranceId
                }
                val lbl = LocalizationCatalog.tr("model_trait_hindrance", "Hindrance", "Изъян", lang)
                "$lbl: $hindName"
            }
            is EdgeRequirement.EdgeReq -> {
                val edgeName = SwadeCatalog.edgeById(req.edgeId)?.name(lang) ?: req.edgeId
                val lbl = LocalizationCatalog.tr("model_trait_edge", "Edge", "Черта", lang)
                "$lbl: $edgeName"
            }
            is EdgeRequirement.OrReq -> {
                val sep = LocalizationCatalog.tr("model_prereq_or_sep", " or ", " или ", lang)
                req.children.joinToString(sep) {
                    formatSingleEdgeRequirement(it, lang)
                }
            }
        }
    }

    fun formatEdgeRequirementsSummary(
        minRank: SwadeRank,
        extraRequirements: List<EdgeRequirement>,
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        val extras = extraRequirements
            .filterNot { it is EdgeRequirement.RankReq || it === EdgeRequirement.WildCardReq }
            .distinct()
        val parts = buildList {
            add(minRank.title(lang))
            extras.forEach { add(formatSingleEdgeRequirement(it, lang)) }
        }
        return parts.joinToString(", ")
    }

    fun buildEdgePackage(draft: CustomEdgeDraft): CustomModulePackage {
        val cleanName = draft.name.trim().take(60).ifBlank { "Custom Edge" }
        val moduleId = draft.moduleId?.takeIf { it.isNotBlank() }
            ?: buildModuleId(prefix = "custom_edge", rawName = cleanName)
        val nonRankExtras = draft.extraRequirements
            .filterNot { it is EdgeRequirement.RankReq || it === EdgeRequirement.WildCardReq }
            .distinct()
        val requirements = buildList {
            add(EdgeRequirement.RankReq(draft.minRank))
            addAll(nonRankExtras)
        }
        val cleanReqRu = if (nonRankExtras.isNotEmpty() || draft.reqSummary.isBlank()) {
            formatEdgeRequirementsSummary(draft.minRank, nonRankExtras, AppLanguage.RU)
        } else {
            draft.reqSummary.trim()
        }
        val cleanReqEn = if (nonRankExtras.isNotEmpty() || draft.reqSummary.isBlank()) {
            formatEdgeRequirementsSummary(draft.minRank, nonRankExtras, AppLanguage.EN)
        } else {
            draft.reqSummary.trim()
        }
        val cleanDesc = draft.description.trim().ifBlank { cleanName }
        val edge = SwadeEdgeDef(
            id = "$moduleId:edge",
            nameRu = cleanName,
            category = draft.category,
            requirements = requirements,
            effects = draft.effects,
            reqSummaryRu = cleanReqRu,
            descriptionRu = cleanDesc,
            nameEn = cleanName,
            reqSummaryEn = cleanReqEn,
            descriptionEn = cleanDesc
        )
        val meta = CustomModuleMetadata(
            id = moduleId,
            name = cleanName,
            badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
            badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX,
            enabled = true,
            importedAt = System.currentTimeMillis(),
            description = cleanDesc.take(200),
            origin = CustomModuleMetadata.MODULE_ORIGIN_EDGE_CONSTRUCTOR,
            counts = CustomModuleItemCounts(edges = 1)
        )
        return CustomModulePackage(
            metadata = meta,
            edges = listOf(edge)
        )
    }

    fun extractEdgeDraft(pkg: CustomModulePackage): CustomEdgeDraft? {
        val edge = pkg.edges.firstOrNull() ?: return null
        val minRank = edge.requirements
            .filterIsInstance<EdgeRequirement.RankReq>()
            .maxByOrNull { it.minRank.minAdvances }
            ?.minRank ?: SwadeRank.NOVICE
        val extraReqs = edge.requirements.filterNot {
            it is EdgeRequirement.RankReq || it === EdgeRequirement.WildCardReq
        }
        return CustomEdgeDraft(
            moduleId = pkg.metadata.id,
            name = edge.name(),
            category = edge.category,
            minRank = minRank,
            extraRequirements = extraReqs,
            reqSummary = if (extraReqs.isEmpty()) edge.reqSummary() else "",
            description = edge.description(),
            effects = edge.effects
        )
    }

    fun buildHindrancePackage(draft: CustomHindranceDraft): CustomModulePackage {
        val cleanName = draft.name.trim().take(60).ifBlank { "Custom Hindrance" }
        val moduleId = draft.moduleId?.takeIf { it.isNotBlank() }
            ?: buildModuleId(prefix = "custom_hindrance", rawName = cleanName)
        val groupId = "$moduleId:grp"
        val useMinor = draft.includeMinor || !draft.includeMajor
        val useMajor = draft.includeMajor
        val minorDesc = draft.minorDescription.trim().ifBlank {
            draft.majorDescription.trim().ifBlank { cleanName }
        }
        val majorDesc = draft.majorDescription.trim().ifBlank {
            draft.minorDescription.trim().ifBlank { cleanName }
        }

        val list = buildList {
            if (useMinor) {
                add(
                    SwadeHindranceDef(
                        id = "$moduleId:minor",
                        groupId = groupId,
                        nameRu = cleanName,
                        level = HindranceSeverity.MINOR,
                        descriptionRu = minorDesc,
                        effects = draft.minorEffects,
                        nameEn = cleanName,
                        descriptionEn = minorDesc
                    )
                )
            }
            if (useMajor) {
                add(
                    SwadeHindranceDef(
                        id = "$moduleId:major",
                        groupId = groupId,
                        nameRu = cleanName,
                        level = HindranceSeverity.MAJOR,
                        descriptionRu = majorDesc,
                        effects = draft.majorEffects,
                        nameEn = cleanName,
                        descriptionEn = majorDesc
                    )
                )
            }
        }
        val summaryDesc = list.firstOrNull()?.descriptionRu.orEmpty().take(200)
        val meta = CustomModuleMetadata(
            id = moduleId,
            name = cleanName,
            badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
            badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX,
            enabled = true,
            importedAt = System.currentTimeMillis(),
            description = summaryDesc,
            origin = CustomModuleMetadata.MODULE_ORIGIN_HINDRANCE_CONSTRUCTOR,
            counts = CustomModuleItemCounts(hindrances = list.size)
        )
        return CustomModulePackage(
            metadata = meta,
            hindrances = list
        )
    }

    fun extractHindranceDraft(pkg: CustomModulePackage): CustomHindranceDraft? {
        if (pkg.hindrances.isEmpty()) return null
        val minor = pkg.hindrances.firstOrNull { it.level == HindranceSeverity.MINOR }
        val major = pkg.hindrances.firstOrNull { it.level == HindranceSeverity.MAJOR }
        val primary = minor ?: major ?: return null
        return CustomHindranceDraft(
            moduleId = pkg.metadata.id,
            name = primary.name(),
            includeMinor = minor != null,
            includeMajor = major != null,
            minorDescription = minor?.description().orEmpty(),
            majorDescription = major?.description().orEmpty(),
            minorEffects = minor?.effects.orEmpty(),
            majorEffects = major?.effects.orEmpty()
        )
    }

    fun buildSkillPackage(draft: CustomSkillDraft): CustomModulePackage {
        val cleanName = draft.name.trim().take(60).ifBlank { "Custom Skill" }
        val moduleId = draft.moduleId?.takeIf { it.isNotBlank() }
            ?: buildModuleId(prefix = "custom_skill", rawName = cleanName)
        val cleanDesc = draft.description.trim().ifBlank { cleanName }
        val skill = SwadeSkillDef(
            id = "$moduleId:skill",
            nameRu = cleanName,
            linkedAttribute = draft.linkedAttribute,
            isCore = false,
            descriptionRu = cleanDesc,
            nameEn = cleanName,
            descriptionEn = cleanDesc
        )
        val meta = CustomModuleMetadata(
            id = moduleId,
            name = cleanName,
            badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
            badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX,
            enabled = true,
            importedAt = System.currentTimeMillis(),
            description = "${draft.linkedAttribute.short()} • ${cleanDesc.take(160)}",
            origin = CustomModuleMetadata.MODULE_ORIGIN_SKILL_CONSTRUCTOR,
            counts = CustomModuleItemCounts(skills = 1)
        )
        return CustomModulePackage(
            metadata = meta,
            skills = listOf(skill)
        )
    }

    fun extractSkillDraft(pkg: CustomModulePackage): CustomSkillDraft? {
        val skill = pkg.skills.firstOrNull() ?: return null
        return CustomSkillDraft(
            moduleId = pkg.metadata.id,
            name = skill.name(),
            linkedAttribute = skill.linkedAttribute,
            description = skill.description()
        )
    }

    fun buildAbilityPackage(draft: CustomAbilityDraft): CustomModulePackage {
        val cleanName = draft.name.trim().take(60).ifBlank { "Custom Ability" }
        val moduleId = draft.moduleId?.takeIf { it.isNotBlank() }
            ?: buildModuleId(prefix = "custom_ability", rawName = cleanName)
        val cleanDesc = draft.description.trim().ifBlank { cleanName }
        val signedCost = draft.signedCost
        val costRu = SwadeRaceConstructorEngine.formatCostBadge(signedCost, AppLanguage.RU)
        val costEn = SwadeRaceConstructorEngine.formatCostBadge(signedCost, AppLanguage.EN)
        val ability = SwadeAbilityDef(
            id = "$moduleId:ability",
            nameRu = cleanName,
            descriptionRu = cleanDesc,
            origin = "constructor",
            polarity = if (draft.polarity == "negative") "negative" else "positive",
            maxRepeats = draft.maxRepeats,
            costPointsLabel = costRu,
            effects = draft.effects,
            nameEn = cleanName,
            descriptionEn = cleanDesc,
            costPointsLabelEn = costEn
        )
        val costHeader = if (AppLanguageHolder.current == AppLanguage.EN) costEn else costRu
        val metaDesc = "$costHeader • $cleanDesc".take(200)
        val meta = CustomModuleMetadata(
            id = moduleId,
            name = cleanName,
            badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
            badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX,
            enabled = true,
            importedAt = System.currentTimeMillis(),
            description = metaDesc,
            origin = CustomModuleMetadata.MODULE_ORIGIN_ABILITY_CONSTRUCTOR,
            counts = CustomModuleItemCounts(abilities = 1)
        )
        return CustomModulePackage(
            metadata = meta,
            abilities = listOf(ability)
        )
    }

    fun extractAbilityDraft(pkg: CustomModulePackage): CustomAbilityDraft? {
        val ability = pkg.abilities.firstOrNull() ?: return null
        val signedCost = abilitySignedCost(ability)
        return CustomAbilityDraft(
            moduleId = pkg.metadata.id,
            name = ability.name(),
            description = ability.description(),
            polarity = if (ability.polarity == "negative") "negative" else "positive",
            costMagnitude = kotlin.math.abs(signedCost).coerceIn(1, 10),
            maxRepeats = ability.maxRepeats,
            effects = ability.effects
        )
    }

    fun abilitySignedCost(def: SwadeAbilityDef): Int {
        val raw = def.costPointsLabel.ifBlank { def.costPointsLabelEn }
        val match = Regex("[0-9]+").find(raw)
        val mag = match?.value?.toIntOrNull()?.coerceIn(1, 20) ?: 1
        return if (def.polarity == "negative") -mag else mag
    }

    fun formatStatEffects(
        effects: List<StatEffect>,
        lang: AppLanguage = AppLanguageHolder.current
    ): String = SwadeRaceConstructorEngine.formatEffectsSummary(effects, lang)

    private fun buildModuleId(prefix: String, rawName: String): String {
        val asciiSlug = SwadeIdUtils.buildSafeAsciiSlug(
            raw = rawName,
            maxLength = 28,
            fallbackPrefix = "item"
        )
        return "${prefix}_$asciiSlug"
    }
}
