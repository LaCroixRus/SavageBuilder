package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

data class AncestryConflictCleanup(
    val character: SwadeCharacter,
    val messages: List<String>
)

object SwadeConflictRules {

    const val BLIND_ID = "swade_core:hindrance_blind_major"

    private val BAD_EYES_IDS = setOf(
        "swade_core:hindrance_bad_eyes_minor",
        "swade_core:hindrance_bad_eyes_major"
    )
    private const val ONE_EYE_ID = "swade_core:hindrance_one_eye_major"

    private val UGLY_IDS = setOf(
        "swade_core:hindrance_ugly_minor",
        "swade_core:hindrance_ugly_major"
    )
    private val ATTRACTIVE_EDGE_IDS = setOf(
        "swade_core:edge_attractive",
        "swade_core:edge_very_attractive"
    )

    private val SLOW_IDS = setOf(
        "swade_core:hindrance_slow_minor",
        "swade_core:hindrance_slow_major"
    )
    private const val FLEET_FOOTED_ID = "swade_core:edge_fleet_footed"

    private const val ELDERLY_ID = "swade_core:hindrance_elderly_major"
    private val YOUNG_IDS = setOf(
        "swade_core:hindrance_young_minor",
        "swade_core:hindrance_young_major"
    )

    private const val SMALL_ID = "swade_core:hindrance_small_minor"
    private const val OBESE_ID = "swade_core:hindrance_obese_minor"

    private const val BAD_LUCK_ID = "swade_core:hindrance_bad_luck_major"
    private val LUCK_EDGE_IDS = setOf(
        "swade_core:edge_luck",
        "swade_core:edge_great_luck"
    )

    private const val YELLOW_ID = "swade_core:hindrance_yellow_major"
    private const val BRAVE_ID = "swade_core:edge_brave"

    private const val POVERTY_ID = "swade_core:hindrance_poverty_minor"
    private val WEALTH_EDGE_IDS = setOf(
        "swade_core:edge_rich",
        "swade_core:edge_filthy_rich"
    )

    private const val ILLITERATE_ID = "swade_core:hindrance_illiterate_minor"
    private const val SCHOLAR_ID = "swade_core:edge_scholar"

    private const val MUTE_ID = "swade_core:hindrance_mute_major"
    private val VOCAL_COMMAND_EDGE_IDS = setOf(
        "swade_core:edge_command",
        "swade_core:edge_command_presence",
        "swade_core:edge_fervor",
        "swade_core:edge_hold_the_line",
        "swade_core:edge_inspire",
        "swade_core:edge_humiliate",
        "swade_core:edge_provoke",
        "swade_core:edge_rabble_rouser",
        "swade_core:edge_retort"
    )

    private const val BLOODTHIRSTY_ID = "swade_core:hindrance_bloodthirsty_major"
    private val PACIFIST_IDS = setOf(
        "swade_core:hindrance_pacifist_minor",
        "swade_core:hindrance_pacifist_major"
    )

    private data class HindrancePairRule(
        val leftIds: Set<String>,
        val rightIds: Set<String>
    )

    private data class HindranceEdgeRule(
        val hindranceIds: Set<String>,
        val edgeIds: Set<String>
    )

    private val HINDRANCE_PAIR_RULES = listOf(
        // Blind is mutually exclusive with Bad Eyes and One Eye,
        // while One Eye + Bad Eyes remains allowed (remaining eye can have bad eyesight).
        HindrancePairRule(
            leftIds = setOf(BLIND_ID),
            rightIds = BAD_EYES_IDS + ONE_EYE_ID
        ),
        HindrancePairRule(
            leftIds = setOf(ELDERLY_ID),
            rightIds = YOUNG_IDS
        ),
        HindrancePairRule(
            leftIds = setOf(SMALL_ID),
            rightIds = setOf(OBESE_ID)
        ),
        HindrancePairRule(
            leftIds = setOf(BLOODTHIRSTY_ID),
            rightIds = PACIFIST_IDS
        )
    )

    private val HINDRANCE_EDGE_RULES = listOf(
        HindranceEdgeRule(hindranceIds = UGLY_IDS, edgeIds = ATTRACTIVE_EDGE_IDS),
        HindranceEdgeRule(hindranceIds = SLOW_IDS, edgeIds = setOf(FLEET_FOOTED_ID)),
        HindranceEdgeRule(hindranceIds = setOf(BAD_LUCK_ID), edgeIds = LUCK_EDGE_IDS),
        HindranceEdgeRule(hindranceIds = setOf(YELLOW_ID), edgeIds = setOf(BRAVE_ID)),
        HindranceEdgeRule(hindranceIds = setOf(POVERTY_ID), edgeIds = WEALTH_EDGE_IDS),
        HindranceEdgeRule(hindranceIds = setOf(ILLITERATE_ID), edgeIds = setOf(SCHOLAR_ID)),
        HindranceEdgeRule(hindranceIds = setOf(MUTE_ID), edgeIds = VOCAL_COMMAND_EDGE_IDS)
    )

    private data class ConflictIndex(
        val revision: Long,
        val hindranceToHindrances: Map<String, Set<String>>,
        val hindranceToEdges: Map<String, Set<String>>,
        val edgeToHindrances: Map<String, Set<String>>,
        val edgeToEdges: Map<String, Set<String>>
    )

    @Volatile
    private var cachedConflictIndex: ConflictIndex? = null

    private fun conflictIndex(): ConflictIndex {
        val rev = SwadeCatalog.catalogState.value.revision
        cachedConflictIndex?.takeIf { it.revision == rev }?.let { return it }

        val hindToHind = HashMap<String, MutableSet<String>>()
        val hindToEdge = HashMap<String, MutableSet<String>>()
        val edgeToHind = HashMap<String, MutableSet<String>>()
        val edgeToEdge = HashMap<String, MutableSet<String>>()

        fun addPair(map: MutableMap<String, MutableSet<String>>, key: String, value: String) {
            if (key == value) return
            map.getOrPut(key) { linkedSetOf() }.add(value)
        }

        for (rule in HINDRANCE_PAIR_RULES) {
            for (l in rule.leftIds) {
                for (r in rule.rightIds) {
                    addPair(hindToHind, l, r)
                    addPair(hindToHind, r, l)
                }
            }
        }

        for (rule in HINDRANCE_EDGE_RULES) {
            for (h in rule.hindranceIds) {
                for (e in rule.edgeIds) {
                    addPair(hindToEdge, h, e)
                    addPair(edgeToHind, e, h)
                }
            }
        }

        val edgeIds = SwadeCatalog.edges.mapTo(HashSet()) { it.id }

        for (hind in SwadeCatalog.hindrances) {
            for (targetId in hind.conflictsWithIds) {
                if (targetId in edgeIds) {
                    addPair(hindToEdge, hind.id, targetId)
                    addPair(edgeToHind, targetId, hind.id)
                } else {
                    addPair(hindToHind, hind.id, targetId)
                    addPair(hindToHind, targetId, hind.id)
                }
            }
        }

        for (edge in SwadeCatalog.edges) {
            for (targetId in edge.conflictsWithIds) {
                if (targetId in edgeIds) {
                    addPair(edgeToEdge, edge.id, targetId)
                    addPair(edgeToEdge, targetId, edge.id)
                } else {
                    addPair(edgeToHind, edge.id, targetId)
                    addPair(hindToEdge, targetId, edge.id)
                }
            }
        }

        return ConflictIndex(
            revision = rev,
            hindranceToHindrances = hindToHind,
            hindranceToEdges = hindToEdge,
            edgeToHindrances = edgeToHind,
            edgeToEdges = edgeToEdge
        ).also { cachedConflictIndex = it }
    }

    fun conflictingHindranceIdsForHindrance(hindranceId: String): Set<String> =
        conflictIndex().hindranceToHindrances[hindranceId].orEmpty()

    fun conflictingEdgeIdsForHindrance(hindranceId: String): Set<String> =
        conflictIndex().hindranceToEdges[hindranceId].orEmpty()

    fun conflictingHindranceIdsForEdge(edgeId: String): Set<String> =
        conflictIndex().edgeToHindrances[edgeId].orEmpty()

    fun conflictingEdgeIdsForEdge(edgeId: String): Set<String> =
        conflictIndex().edgeToEdges[edgeId].orEmpty()

    private fun extraConflictPair(
        character: SwadeCharacter,
        sourceId: String,
        effectiveHindrances: Set<String>,
        effectiveEdges: Set<String>
    ): Pair<String?, String?> {
        if (character.traitSnapshots == null) return null to null
        val sourceHind = SwadeCatalog.resolveHindrance(character, sourceId)
        val sourceEdge = SwadeCatalog.resolveEdge(character, sourceId)
        val declaredTargets = buildSet {
            sourceHind?.conflictsWithIds?.let(::addAll)
            sourceEdge?.conflictsWithIds?.let(::addAll)
        }
        for (target in declaredTargets) {
            if (target == sourceId) continue
            if (target in effectiveHindrances) return target to null
            if (target in effectiveEdges) return null to target
        }
        for (hId in effectiveHindrances) {
            if (hId == sourceId) continue
            val h = SwadeCatalog.resolveHindrance(character, hId) ?: continue
            if (sourceId in h.conflictsWithIds) {
                return hId to null
            }
        }
        for (eId in effectiveEdges) {
            if (eId == sourceId) continue
            val e = SwadeCatalog.resolveEdge(character, eId) ?: continue
            if (sourceId in e.conflictsWithIds) {
                return null to eId
            }
        }
        return null to null
    }

    fun hindranceConflictReason(
        hindranceId: String,
        character: SwadeCharacter,
        lang: AppLanguage = AppLanguageHolder.current
    ): String? {
        val effectiveHindrances = SwadeCalculator.effectiveHindranceIds(character)
        val effectiveEdges = SwadeCalculator.effectiveEdgeIds(character)

        val matchedHindranceId = conflictingHindranceIdsForHindrance(hindranceId)
            .firstOrNull { it != hindranceId && it in effectiveHindrances }
        if (matchedHindranceId != null) {
            val otherName = SwadeCatalog.resolveHindrance(character, matchedHindranceId)?.name(lang)
                ?: matchedHindranceId
            return LocalizationCatalog.tr(
                key = "model_conflict_hindrance",
                defaultEn = "Incompatible with Hindrance \"%1\$s\"",
                legacyRu = "Несовместимо с изъяном «%1\$s»",
                lang = lang,
                otherName
            )
        }

        val matchedEdgeId = conflictingEdgeIdsForHindrance(hindranceId)
            .firstOrNull { it in effectiveEdges }
        if (matchedEdgeId != null) {
            val otherName = SwadeCatalog.resolveEdge(character, matchedEdgeId)?.name(lang)
                ?: matchedEdgeId
            return LocalizationCatalog.tr(
                key = "model_conflict_edge",
                defaultEn = "Incompatible with Edge \"%1\$s\"",
                legacyRu = "Несовместимо с чертой «%1\$s»",
                lang = lang,
                otherName
            )
        }

        val (extraHind, extraEdge) = extraConflictPair(character, hindranceId, effectiveHindrances, effectiveEdges)
        if (extraHind != null) {
            val otherName = SwadeCatalog.resolveHindrance(character, extraHind)?.name(lang) ?: extraHind
            return LocalizationCatalog.tr(
                key = "model_conflict_hindrance",
                defaultEn = "Incompatible with Hindrance \"%1\$s\"",
                legacyRu = "Несовместимо с изъяном «%1\$s»",
                lang = lang,
                otherName
            )
        }
        if (extraEdge != null) {
            val otherName = SwadeCatalog.resolveEdge(character, extraEdge)?.name(lang) ?: extraEdge
            return LocalizationCatalog.tr(
                key = "model_conflict_edge",
                defaultEn = "Incompatible with Edge \"%1\$s\"",
                legacyRu = "Несовместимо с чертой «%1\$s»",
                lang = lang,
                otherName
            )
        }

        return null
    }

    fun edgeConflictReason(
        edgeId: String,
        character: SwadeCharacter,
        lang: AppLanguage = AppLanguageHolder.current
    ): String? {
        val effectiveHindrances = SwadeCalculator.effectiveHindranceIds(character)
        val matchedHindranceId = conflictingHindranceIdsForEdge(edgeId)
            .firstOrNull { it in effectiveHindrances }
        if (matchedHindranceId != null) {
            val hindName = SwadeCatalog.resolveHindrance(character, matchedHindranceId)?.name(lang)
                ?: matchedHindranceId
            return LocalizationCatalog.tr(
                key = "model_conflict_hindrance",
                defaultEn = "Incompatible with Hindrance \"%1\$s\"",
                legacyRu = "Несовместимо с изъяном «%1\$s»",
                lang = lang,
                hindName
            )
        }
        val effectiveEdges = SwadeCalculator.effectiveEdgeIds(character)
        val matchedEdgeId = conflictingEdgeIdsForEdge(edgeId)
            .firstOrNull { it in effectiveEdges }
        if (matchedEdgeId != null) {
            val edgeName = SwadeCatalog.resolveEdge(character, matchedEdgeId)?.name(lang)
                ?: matchedEdgeId
            return LocalizationCatalog.tr(
                key = "model_conflict_edge",
                defaultEn = "Incompatible with Edge \"%1\$s\"",
                legacyRu = "Несовместимо с чертой «%1\$s»",
                lang = lang,
                edgeName
            )
        }
        val (extraHind, extraEdge) = extraConflictPair(character, edgeId, effectiveHindrances, effectiveEdges)
        if (extraHind != null) {
            val otherName = SwadeCatalog.resolveHindrance(character, extraHind)?.name(lang) ?: extraHind
            return LocalizationCatalog.tr(
                key = "model_conflict_hindrance",
                defaultEn = "Incompatible with Hindrance \"%1\$s\"",
                legacyRu = "Несовместимо с изъяном «%1\$s»",
                lang = lang,
                otherName
            )
        }
        if (extraEdge != null) {
            val otherName = SwadeCatalog.resolveEdge(character, extraEdge)?.name(lang) ?: extraEdge
            return LocalizationCatalog.tr(
                key = "model_conflict_edge",
                defaultEn = "Incompatible with Edge \"%1\$s\"",
                legacyRu = "Несовместимо с чертой «%1\$s»",
                lang = lang,
                otherName
            )
        }
        return null
    }

    fun cleanupConflictsForAncestry(
        character: SwadeCharacter,
        lang: AppLanguage = AppLanguageHolder.current
    ): AncestryConflictCleanup {
        val ancestry = SwadeCatalog.resolveAncestry(character)
        val racialHindrances = ancestry.racialHindranceIds.toSet()
        val racialEdges = SwadeCalculator.autoGrantedEdgeIds(character)
        val messages = mutableListOf<String>()

        val conflictingHindrances = linkedSetOf<String>()
        racialHindrances.forEach { rhId ->
            conflictingHindrances.addAll(conflictingHindranceIdsForHindrance(rhId))
        }
        racialEdges.forEach { reId ->
            conflictingHindrances.addAll(conflictingHindranceIdsForEdge(reId))
        }

        val removedHindrances = character.hindrances.filter { it in conflictingHindrances }
        var updated = if (removedHindrances.isNotEmpty()) {
            removedHindrances.forEach { id ->
                val name = SwadeCatalog.resolveHindrance(character, id)?.name(lang) ?: id
                messages.add(
                    LocalizationCatalog.tr(
                        key = "model_cleanup_hindrance_removed",
                        defaultEn = "Hindrance \"%1\$s\" removed: incompatible with ancestry traits",
                        legacyRu = "Изъян «%1\$s» снят: несовместим с чертами расы",
                        lang = lang,
                        name
                    )
                )
            }
            character.copy(hindrances = character.hindrances.filterNot { it in conflictingHindrances })
        } else {
            character
        }

        val conflictingEdges = linkedSetOf<String>()
        racialHindrances.forEach { rhId ->
            conflictingEdges.addAll(conflictingEdgeIdsForHindrance(rhId))
        }
        val removedEdges = updated.edgeIds.filter { it in conflictingEdges }
        if (removedEdges.isNotEmpty()) {
            removedEdges.forEach { id ->
                val name = SwadeCatalog.resolveEdge(character, id)?.name(lang) ?: id
                messages.add(
                    LocalizationCatalog.tr(
                        key = "model_cleanup_edge_removed",
                        defaultEn = "Edge \"%1\$s\" removed: incompatible with ancestry hindrances",
                        legacyRu = "Черта «%1\$s» снята: несовместима с расовыми изъянами",
                        lang = lang,
                        name
                    )
                )
            }
            updated = updated.copy(edgeIds = updated.edgeIds.filterNot { it in conflictingEdges })
        }

        return AncestryConflictCleanup(character = updated, messages = messages)
    }
}
