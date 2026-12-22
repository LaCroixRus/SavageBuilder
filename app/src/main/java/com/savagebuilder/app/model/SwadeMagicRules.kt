package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

data class ArcaneTraditionInfo(
    val edgeId: String,
    val edgeNameRu: String,
    val skillId: String,
    val skillNameRu: String,
    val startingPowers: Int,
    val startingPp: Int,
    val edgeNameEn: String = "",
    val skillNameEn: String = ""
) {
    fun edgeName(lang: AppLanguage = AppLanguageHolder.current): String {
        LocalizationCatalog.resolveCatalogFieldOrNull(
            itemId = edgeId,
            selector = { it.arcaneTraditionName },
            defaultEn = null,
            legacyRu = null,
            lang = lang
        )?.takeIf { it.isNotBlank() }?.let { return it }

        if (edgeId.startsWith("swade_core:")) {
            return LocalizationCatalog.tr(
                key = "model_arcane_trad_edge_${edgeId.substringAfterLast(':')}",
                defaultEn = edgeNameEn.ifBlank { edgeNameRu },
                legacyRu = edgeNameRu,
                lang = lang
            )
        }
        return if (lang == AppLanguage.EN && edgeNameEn.isNotBlank()) edgeNameEn else edgeNameRu
    }

    fun skillName(
        lang: AppLanguage = AppLanguageHolder.current,
        skillLookup: (String) -> SwadeSkillDef? = { SwadeCatalog.skillById(it) }
    ): String {
        skillLookup(skillId)?.name(lang)?.takeIf { it.isNotBlank() }?.let { return it }
        if (skillId.startsWith("swade_core:")) {
            return LocalizationCatalog.tr(
                key = "model_arcane_trad_skill_${skillId.substringAfterLast(':')}",
                defaultEn = skillNameEn.ifBlank { skillNameRu },
                legacyRu = skillNameRu,
                lang = lang
            )
        }
        return if (lang == AppLanguage.EN && skillNameEn.isNotBlank()) skillNameEn else skillNameRu
    }
}

object SwadeMagicRules {

    val ARCANE_BACKGROUND_EDGE_IDS: Set<String> = setOf(
        "swade_core:edge_arcane_background_gifted",
        "swade_core:edge_arcane_background_magic",
        "swade_core:edge_arcane_background_miracles",
        "swade_core:edge_arcane_background_psionics",
        "swade_core:edge_arcane_background_weird_science"
    )

    private val TRADITIONS_BY_EDGE: Map<String, ArcaneTraditionInfo> = listOf(
        ArcaneTraditionInfo(
            edgeId = "swade_core:edge_arcane_background_magic",
            edgeNameRu = "Магия",
            skillId = "swade_core:skill_spellcasting",
            skillNameRu = "Колдовство",
            startingPowers = 3,
            startingPp = 10,
            edgeNameEn = "Magic",
            skillNameEn = "Spellcasting"
        ),
        ArcaneTraditionInfo(
            edgeId = "swade_core:edge_arcane_background_miracles",
            edgeNameRu = "Чудеса",
            skillId = "swade_core:skill_faith",
            skillNameRu = "Вера",
            startingPowers = 3,
            startingPp = 10,
            edgeNameEn = "Miracles",
            skillNameEn = "Faith"
        ),
        ArcaneTraditionInfo(
            edgeId = "swade_core:edge_arcane_background_psionics",
            edgeNameRu = "Псионика",
            skillId = "swade_core:skill_psionics",
            skillNameRu = "Псионика",
            startingPowers = 2,
            startingPp = 10,
            edgeNameEn = "Psionics",
            skillNameEn = "Psionics"
        ),
        ArcaneTraditionInfo(
            edgeId = "swade_core:edge_arcane_background_weird_science",
            edgeNameRu = "Безумная наука",
            skillId = "swade_core:skill_weird_science",
            skillNameRu = "Безумная наука",
            startingPowers = 2,
            startingPp = 15,
            edgeNameEn = "Weird Science",
            skillNameEn = "Weird Science"
        ),
        ArcaneTraditionInfo(
            edgeId = "swade_core:edge_arcane_background_gifted",
            edgeNameRu = "Феномен",
            skillId = "swade_core:skill_focus",
            skillNameRu = "Талант",
            startingPowers = 1,
            startingPp = 15,
            edgeNameEn = "Gifted",
            skillNameEn = "Focus"
        )
    ).associateBy { it.edgeId }

    private data class MagicIndexCache(
        val revision: Long,
        val byEdge: Map<String, ArcaneTraditionInfo>,
        val bySkill: Map<String, List<ArcaneTraditionInfo>>,
        val allSkillIds: Set<String>
    )

    @Volatile
    private var cachedIndex: MagicIndexCache? = null

    private fun index(): MagicIndexCache {
        val rev = SwadeCatalog.catalogState.value.revision
        cachedIndex?.takeIf { it.revision == rev }?.let { return it }
        val customEdges = SwadeCatalog.edges.filter { it.arcaneTradition != null }
        val byEdge = if (customEdges.isEmpty()) {
            TRADITIONS_BY_EDGE
        } else {
            val merged = LinkedHashMap(TRADITIONS_BY_EDGE)
            for (edge in customEdges) {
                val trad = edge.arcaneTradition ?: continue
                val skill = SwadeCatalog.skillById(trad.skillId)
                val resolvedSkillRu = skill?.nameRu?.ifBlank { trad.nameRu } ?: trad.nameRu.ifBlank { trad.skillId }
                val resolvedSkillEn = skill?.nameEn?.ifBlank { trad.nameEn } ?: trad.nameEn.ifBlank { resolvedSkillRu }
                merged[edge.id] = ArcaneTraditionInfo(
                    edgeId = edge.id,
                    edgeNameRu = edge.nameRu,
                    skillId = trad.skillId,
                    skillNameRu = resolvedSkillRu,
                    startingPowers = trad.startingPowers.coerceAtLeast(0),
                    startingPp = trad.startingPp.coerceAtLeast(0),
                    edgeNameEn = edge.nameEn,
                    skillNameEn = resolvedSkillEn
                )
            }
            merged
        }
        val bySkill = byEdge.values.groupBy { it.skillId }
        val allSkillIds = bySkill.keys.toSet()
        return MagicIndexCache(
            revision = rev,
            byEdge = byEdge,
            bySkill = bySkill,
            allSkillIds = allSkillIds
        ).also { cachedIndex = it }
    }

    val ALL_ARCANE_SKILL_IDS: Set<String>
        get() = index().allSkillIds

    fun traditionForEdge(edgeId: String): ArcaneTraditionInfo? = index().byEdge[edgeId]

    fun traditionForSkill(skillId: String): ArcaneTraditionInfo? =
        index().bySkill[skillId]?.firstOrNull()

    private fun embeddedTraditionsByEdge(character: SwadeCharacter): Map<String, ArcaneTraditionInfo> {
        if (character.traitSnapshots == null) return emptyMap()
        val out = linkedMapOf<String, ArcaneTraditionInfo>()
        for (edgeId in SwadeCalculator.effectiveEdgeIds(character)) {
            val edge = SwadeCatalog.resolveEdge(character, edgeId) ?: continue
            val trad = edge.arcaneTradition ?: continue
            val skill = SwadeCatalog.resolveSkill(character, trad.skillId)
            val resolvedSkillRu = skill?.nameRu?.ifBlank { trad.nameRu } ?: trad.nameRu.ifBlank { trad.skillId }
            val resolvedSkillEn = skill?.nameEn?.ifBlank { trad.nameEn } ?: trad.nameEn.ifBlank { resolvedSkillRu }
            out[edge.id] = ArcaneTraditionInfo(
                edgeId = edge.id,
                edgeNameRu = edge.nameRu,
                skillId = trad.skillId,
                skillNameRu = resolvedSkillRu,
                startingPowers = trad.startingPowers.coerceAtLeast(0),
                startingPp = trad.startingPp.coerceAtLeast(0),
                edgeNameEn = edge.nameEn,
                skillNameEn = resolvedSkillEn
            )
        }
        return out
    }

    fun traditionForEdge(character: SwadeCharacter, edgeId: String): ArcaneTraditionInfo? =
        embeddedTraditionsByEdge(character)[edgeId] ?: traditionForEdge(edgeId)

    fun embeddedArcaneSkillIds(character: SwadeCharacter): Set<String> =
        embeddedTraditionsByEdge(character).values.mapTo(HashSet()) { it.skillId }

    fun traditionForSkill(character: SwadeCharacter, skillId: String): ArcaneTraditionInfo? {
        embeddedTraditionsByEdge(character).values.firstOrNull { it.skillId == skillId }?.let { return it }
        return traditionForSkill(skillId)
    }

    fun isArcaneSkillUnlocked(
        character: SwadeCharacter,
        skillId: String,
        precomputedEmbeddedSkillIds: Set<String>? = null,
        precomputedEffectiveEdges: Set<String>? = null
    ): Boolean {
        val matching = index().bySkill[skillId].orEmpty()
        val embeddedMatch = if (precomputedEmbeddedSkillIds != null) {
            skillId in precomputedEmbeddedSkillIds
        } else {
            embeddedTraditionsByEdge(character).values.any { it.skillId == skillId }
        }
        if (matching.isEmpty() && !embeddedMatch) return true
        if (embeddedMatch) return true
        val effective = precomputedEffectiveEdges ?: SwadeCalculator.effectiveEdgeIds(character)
        return matching.any { it.edgeId in effective }
    }

    fun arcaneTraditions(character: SwadeCharacter): List<ArcaneTraditionInfo> {
        val byEdge = index().byEdge
        val embedded = embeddedTraditionsByEdge(character)
        val effective = SwadeCalculator.effectiveEdgeIds(character)
        return effective.mapNotNull { embedded[it] ?: byEdge[it] }
    }

    fun hasArcaneBackground(character: SwadeCharacter): Boolean =
        arcaneTraditions(character).isNotEmpty()

    fun primaryArcaneTradition(character: SwadeCharacter): ArcaneTraditionInfo? {
        val traditions = arcaneTraditions(character)
        if (traditions.isEmpty()) return null
        return traditions.maxByOrNull { character.skillDie(it.skillId) } ?: traditions.first()
    }

    fun autoGrantedPowerIds(character: SwadeCharacter): Set<String> {
        val ancestry = SwadeCatalog.resolveAncestry(character)
        return ancestry.racialPowerIds.toSet()
    }

    fun effectivePowerIds(character: SwadeCharacter): List<String> {
        val ancestry = SwadeCatalog.resolveAncestry(character)
        return (ancestry.racialPowerIds + character.powerIds).distinct()
    }

    fun powerLimit(character: SwadeCharacter): Int {
        val traditions = arcaneTraditions(character)
        if (traditions.isEmpty()) return 0
        val ancestry = SwadeCatalog.resolveAncestry(character)
        val newPowersCount = character.edgeIds.count { it == "swade_core:edge_new_powers" } +
            ancestry.racialEdgeIds.count { it == "swade_core:edge_new_powers" }
        val basePowers = traditions.sumOf { it.startingPowers }
        val extraInnatePowers = (ancestry.racialPowerIds.size - 1).coerceAtLeast(0)
        return basePowers + extraInnatePowers + newPowersCount * 2
    }

    fun availablePowerPoints(character: SwadeCharacter, maxPp: Int): Int {
        return (maxPp - character.powerPointsUsed.toInt()).coerceAtLeast(0)
    }

    fun canLearnPower(
        power: SwadePowerDef,
        character: SwadeCharacter,
        lang: AppLanguage = AppLanguageHolder.current
    ): Pair<Boolean, String?> {
        if (!hasArcaneBackground(character)) {
            return false to LocalizationCatalog.tr(
                key = "model_magic_requires_ab",
                defaultEn = "Requires any Arcane Background Edge",
                legacyRu = "Требуется любая черта «Мистический дар»",
                lang = lang
            )
        }
        val charRank = SwadeRank.fromId(character.rank)
        if (charRank.ordinal < power.rank.ordinal) {
            return false to LocalizationCatalog.tr(
                key = "model_magic_requires_rank",
                defaultEn = "Requires Rank: %1\$s",
                legacyRu = "Требуется ранг: %1\$s",
                lang = lang,
                power.rank.title(lang)
            )
        }
        return true to null
    }
}
