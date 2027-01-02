package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import org.json.JSONArray
import org.json.JSONObject

enum class TraitSnapshotCategory {
    ANCESTRY,
    SKILL,
    HINDRANCE,
    EDGE,
    POWER,
    GEAR
}

data class TraitSnapshotEntry<T>(
    val item: T,
    val sourceModuleId: String? = null,
    val sourceModuleName: String? = null,
    val sourceBadgeText: String? = null,
    val sourceBadgeColorHex: String? = null,
    val contentHash: String = ""
) {
    fun toModuleBadgeInfo(): ModuleBadgeInfo? = SnapshotJsonCodec.toModuleBadgeInfo(
        sourceModuleId = sourceModuleId,
        sourceModuleName = sourceModuleName,
        sourceBadgeText = sourceBadgeText,
        sourceBadgeColorHex = sourceBadgeColorHex
    )
}

data class TraitSnapshots(
    val skills: List<TraitSnapshotEntry<SwadeSkillDef>> = emptyList(),
    val hindrances: List<TraitSnapshotEntry<SwadeHindranceDef>> = emptyList(),
    val edges: List<TraitSnapshotEntry<SwadeEdgeDef>> = emptyList(),
    val powers: List<TraitSnapshotEntry<SwadePowerDef>> = emptyList(),
    val gear: List<TraitSnapshotEntry<SwadeGearDef>> = emptyList(),
    val useEmbeddedIds: Set<String> = emptySet(),
    val contentHash: String = ""
) {
    private val skillsById: Map<String, TraitSnapshotEntry<SwadeSkillDef>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        skills.associateBy { it.item.id }
    }
    private val hindrancesById: Map<String, TraitSnapshotEntry<SwadeHindranceDef>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        hindrances.associateBy { it.item.id }
    }
    private val edgesById: Map<String, TraitSnapshotEntry<SwadeEdgeDef>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        edges.associateBy { it.item.id }
    }
    private val powersById: Map<String, TraitSnapshotEntry<SwadePowerDef>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        powers.associateBy { it.item.id }
    }
    private val gearById: Map<String, TraitSnapshotEntry<SwadeGearDef>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        gear.associateBy { it.item.id }
    }

    val isEmpty: Boolean
        get() = skills.isEmpty() && hindrances.isEmpty() && edges.isEmpty() && powers.isEmpty() && gear.isEmpty()

    fun skillEntry(id: String): TraitSnapshotEntry<SwadeSkillDef>? = skillsById[id]

    fun hindranceEntry(id: String): TraitSnapshotEntry<SwadeHindranceDef>? = hindrancesById[id]

    fun edgeEntry(id: String): TraitSnapshotEntry<SwadeEdgeDef>? = edgesById[id]

    fun powerEntry(id: String): TraitSnapshotEntry<SwadePowerDef>? = powersById[id]

    fun gearEntry(id: String): TraitSnapshotEntry<SwadeGearDef>? = gearById[id]

    fun withComputedHash(): TraitSnapshots {
        val sb = StringBuilder()
        skills.sortedBy { it.item.id }.forEach { sb.append("S:").append(it.item.id).append('=').append(it.contentHash).append(';') }
        hindrances.sortedBy { it.item.id }.forEach { sb.append("H:").append(it.item.id).append('=').append(it.contentHash).append(';') }
        edges.sortedBy { it.item.id }.forEach { sb.append("E:").append(it.item.id).append('=').append(it.contentHash).append(';') }
        powers.sortedBy { it.item.id }.forEach { sb.append("P:").append(it.item.id).append('=').append(it.contentHash).append(';') }
        gear.sortedBy { it.item.id }.forEach { sb.append("G:").append(it.item.id).append('=').append(it.contentHash).append(';') }
        useEmbeddedIds.sorted().forEach { sb.append("U:").append(it).append(';') }
        return copy(contentHash = SnapshotJsonCodec.sha256Hex(sb.toString()))
    }
}

data class TraitConflictItem(
    val category: TraitSnapshotCategory,
    val itemId: String,
    val displayNameEn: String,
    val displayNameRu: String,
    val sourceBadge: ModuleBadgeInfo?,
    val diff: AncestryDiffSummary,
    val ancestryConflict: AncestryImportResolution.Conflict? = null,
    val skillSnapshot: TraitSnapshotEntry<SwadeSkillDef>? = null,
    val hindranceSnapshot: TraitSnapshotEntry<SwadeHindranceDef>? = null,
    val edgeSnapshot: TraitSnapshotEntry<SwadeEdgeDef>? = null,
    val powerSnapshot: TraitSnapshotEntry<SwadePowerDef>? = null,
    val gearSnapshot: TraitSnapshotEntry<SwadeGearDef>? = null,
    val ownerLabels: List<String> = emptyList()
) {
    val key: String get() = "${category.name}:$itemId"

    fun displayName(lang: AppLanguage = AppLanguageHolder.current): String =
        if (lang == AppLanguage.RU) displayNameRu.ifBlank { displayNameEn }
        else displayNameEn.ifBlank { displayNameRu }
}

data class CharacterImportResolution(
    val ancestryResolution: AncestryImportResolution = AncestryImportResolution.Matched,
    val traitConflicts: List<TraitConflictItem> = emptyList(),
    val missingEmbeddedCount: Int = 0
) {
    val hasConflicts: Boolean get() = traitConflicts.isNotEmpty()
}

data class MissingEmbeddedBundle(
    val ancestry: AncestrySnapshot? = null,
    val skills: List<TraitSnapshotEntry<SwadeSkillDef>> = emptyList(),
    val hindrances: List<TraitSnapshotEntry<SwadeHindranceDef>> = emptyList(),
    val edges: List<TraitSnapshotEntry<SwadeEdgeDef>> = emptyList(),
    val powers: List<TraitSnapshotEntry<SwadePowerDef>> = emptyList(),
    val gear: List<TraitSnapshotEntry<SwadeGearDef>> = emptyList()
) {
    val totalCount: Int
        get() = (if (ancestry != null) 1 else 0) + skills.size + hindrances.size + edges.size + powers.size + gear.size

    val isEmpty: Boolean get() = totalCount == 0
}

object TraitSnapshotsHelper {
    const val MAX_TRAIT_SNAPSHOTS_JSON_CHARS = 1_000_000
    const val MAX_JSON_DEPTH = 12
    const val MAX_SKILLS = 64
    const val MAX_HINDRANCES = 32
    const val MAX_EDGES = 140
    const val MAX_POWERS = TraitSnapshotsExtendedCodec.MAX_POWERS
    const val MAX_GEAR = TraitSnapshotsExtendedCodec.MAX_GEAR
    const val MAX_STRING_LENGTH = 1_200
    const val MAX_LIST_ENTRIES = 64

    fun isCoreId(id: String): Boolean = id.startsWith(AncestrySnapshotHelper.CORE_NAMESPACE_PREFIX)

    fun buildForCharacter(
        character: SwadeCharacter,
        includeCore: Boolean = false,
        skillLookup: (String) -> SwadeSkillDef? = { SwadeCatalog.skillById(it) },
        hindranceLookup: (String) -> SwadeHindranceDef? = { SwadeCatalog.hindranceById(it) },
        edgeLookup: (String) -> SwadeEdgeDef? = { SwadeCatalog.edgeById(it) },
        powerLookup: (String) -> SwadePowerDef? = { SwadeCatalog.powerById(it) },
        gearLookup: (String) -> SwadeGearDef? = { SwadeCatalog.gearById(it) },
        badgeLookup: (String) -> ModuleBadgeInfo? = { SwadeCatalog.badgeForItem(it) }
    ): TraitSnapshots? {
        val existing = character.traitSnapshots
        val activeAncestry = SwadeCatalog.effectiveAncestryOrNull(character)

        fun keepId(id: String): Boolean = id.isNotBlank() && (includeCore || !isCoreId(id))

        val activeHindranceIds = buildSet {
            addAll(character.hindrances)
            activeAncestry?.racialHindranceIds?.let(::addAll)
        }.filter(::keepId).sorted()

        val activeEdgeIds = buildSet {
            addAll(character.edgeIds)
            activeAncestry?.racialEdgeIds?.let(::addAll)
        }.filter(::keepId).sorted()

        val keptExistingUseEmbedded = existing?.useEmbeddedIds.orEmpty()
        val resolvedEdgeDefs = activeEdgeIds.mapNotNull { id ->
            val prev = existing?.edgeEntry(id)?.item
            if (id in keptExistingUseEmbedded && prev != null) prev else edgeLookup(id) ?: prev
        }
        val arcaneSkillIds = resolvedEdgeDefs.mapNotNull { it.arcaneTradition?.skillId?.takeIf(String::isNotBlank) }

        val activeSkillIds = buildSet {
            addAll(character.skills.keys)
            activeAncestry?.skillStarts?.keys?.let(::addAll)
            addAll(arcaneSkillIds)
        }.filter(::keepId).sorted()

        val activePowerIds = buildSet {
            addAll(character.powerIds)
            activeAncestry?.racialPowerIds?.let(::addAll)
        }.filter(::keepId).sorted()

        val directGearIds = buildSet {
            addAll(character.gearIds)
            character.inventoryItems.forEach { entry ->
                entry.catalogGearId?.takeIf(String::isNotBlank)?.let(::add)
                entry.loadedAmmoTypeId?.takeIf(String::isNotBlank)?.let(::add)
                entry.loadedAmmoSnapshot?.catalogGearId?.takeIf(String::isNotBlank)?.let(::add)
                entry.overrides?.ammoGearIdsOverride?.forEach { aid ->
                    if (aid.isNotBlank()) add(aid)
                }
            }
        }
        val transitiveAmmoIds = buildSet {
            directGearIds.forEach { gid ->
                val prev = existing?.gearEntry(gid)?.item
                val def = if (gid in keptExistingUseEmbedded && prev != null) prev else gearLookup(gid) ?: prev
                def?.ammoGearIds?.forEach { aid ->
                    if (aid.isNotBlank()) add(aid)
                }
            }
        }
        val activeGearIds = (directGearIds + transitiveAmmoIds).filter(::keepId).sorted()

        val activeIdSet = HashSet<String>(
            activeSkillIds.size + activeHindranceIds.size + activeEdgeIds.size + activePowerIds.size + activeGearIds.size
        ).apply {
            addAll(activeSkillIds)
            addAll(activeHindranceIds)
            addAll(activeEdgeIds)
            addAll(activePowerIds)
            addAll(activeGearIds)
        }
        val keptUseEmbedded = keptExistingUseEmbedded.filterTo(LinkedHashSet()) { it in activeIdSet }

        val skills = activeSkillIds.mapNotNull { id ->
            val prev = existing?.skillEntry(id)
            if (id in keptUseEmbedded && prev != null) prev
            else buildSkillEntryFromCatalog(id, skillLookup, badgeLookup, includeCore) ?: prev
        }
        val hindrances = activeHindranceIds.mapNotNull { id ->
            val prev = existing?.hindranceEntry(id)
            if (id in keptUseEmbedded && prev != null) prev
            else buildHindranceEntryFromCatalog(id, hindranceLookup, badgeLookup, includeCore) ?: prev
        }
        val edges = activeEdgeIds.mapNotNull { id ->
            val prev = existing?.edgeEntry(id)
            if (id in keptUseEmbedded && prev != null) prev
            else buildEdgeEntryFromCatalog(id, edgeLookup, badgeLookup, includeCore) ?: prev
        }
        val powers = activePowerIds.mapNotNull { id ->
            val prev = existing?.powerEntry(id)
            if (id in keptUseEmbedded && prev != null) prev
            else TraitSnapshotsExtendedCodec.buildPowerEntryFromCatalog(id, includeCore, powerLookup, badgeLookup) ?: prev
        }
        val gear = activeGearIds.mapNotNull { id ->
            val prev = existing?.gearEntry(id)
            if (id in keptUseEmbedded && prev != null) prev
            else TraitSnapshotsExtendedCodec.buildGearEntryFromCatalog(id, includeCore, gearLookup, badgeLookup) ?: prev
        }

        if (skills.isEmpty() && hindrances.isEmpty() && edges.isEmpty() && powers.isEmpty() && gear.isEmpty()) return null
        return TraitSnapshots(
            skills = skills,
            hindrances = hindrances,
            edges = edges,
            powers = powers,
            gear = gear,
            useEmbeddedIds = keptUseEmbedded
        ).withComputedHash()
    }

    fun collectMissingEmbeddedBundle(character: SwadeCharacter): MissingEmbeddedBundle {
        val ancestry = if (SwadeCatalog.isUsingEmbeddedAncestry(character)) {
            character.ancestrySnapshot
        } else {
            null
        }
        val snaps = character.traitSnapshots ?: return MissingEmbeddedBundle(ancestry = ancestry)
        return MissingEmbeddedBundle(
            ancestry = ancestry,
            skills = snaps.skills.filter { SwadeCatalog.isUsingEmbeddedSkill(character, it.item.id) },
            hindrances = snaps.hindrances.filter { SwadeCatalog.isUsingEmbeddedHindrance(character, it.item.id) },
            edges = snaps.edges.filter { SwadeCatalog.isUsingEmbeddedEdge(character, it.item.id) },
            powers = snaps.powers.filter { SwadeCatalog.isUsingEmbeddedPower(character, it.item.id) },
            gear = snaps.gear.filter { SwadeCatalog.isUsingEmbeddedGear(character, it.item.id) }
        )
    }

    fun buildSkillEntryFromCatalog(
        id: String,
        lookup: (String) -> SwadeSkillDef? = { SwadeCatalog.skillById(it) },
        badgeLookup: (String) -> ModuleBadgeInfo? = { SwadeCatalog.badgeForItem(it) },
        includeCore: Boolean = false
    ): TraitSnapshotEntry<SwadeSkillDef>? {
        if (id.isBlank() || (!includeCore && isCoreId(id))) return null
        val def = lookup(id) ?: return null
        return buildEntryWithBadge(def, badgeLookup(id), computeSkillHash(def))
    }

    fun buildHindranceEntryFromCatalog(
        id: String,
        lookup: (String) -> SwadeHindranceDef? = { SwadeCatalog.hindranceById(it) },
        badgeLookup: (String) -> ModuleBadgeInfo? = { SwadeCatalog.badgeForItem(it) },
        includeCore: Boolean = false
    ): TraitSnapshotEntry<SwadeHindranceDef>? {
        if (id.isBlank() || (!includeCore && isCoreId(id))) return null
        val def = lookup(id) ?: return null
        return buildEntryWithBadge(def, badgeLookup(id), computeHindranceHash(def))
    }

    fun buildEdgeEntryFromCatalog(
        id: String,
        lookup: (String) -> SwadeEdgeDef? = { SwadeCatalog.edgeById(it) },
        badgeLookup: (String) -> ModuleBadgeInfo? = { SwadeCatalog.badgeForItem(it) },
        includeCore: Boolean = false
    ): TraitSnapshotEntry<SwadeEdgeDef>? {
        if (id.isBlank() || (!includeCore && isCoreId(id))) return null
        val def = lookup(id) ?: return null
        return buildEntryWithBadge(def, badgeLookup(id), computeEdgeHash(def))
    }

    private fun <T> buildEntryWithBadge(
        def: T,
        badge: ModuleBadgeInfo?,
        contentHash: String
    ): TraitSnapshotEntry<T> {
        val cleanBadge = badge?.badgeText?.takeIf { it.isNotBlank() }?.let { CustomBadgeColors.sanitizeBadgeText(it) }
        return TraitSnapshotEntry(
            item = def,
            sourceModuleId = badge?.moduleId,
            sourceModuleName = badge?.moduleName,
            sourceBadgeText = cleanBadge,
            sourceBadgeColorHex = cleanBadge?.let { CustomBadgeColors.resolveBadgeColorHex(it, badge.badgeColorHex) },
            contentHash = contentHash
        )
    }

    fun computeSkillHash(skill: SwadeSkillDef): String =
        SnapshotJsonCodec.hashCanonicalMap(CustomModuleParser.skillToJson(skill))

    fun computeHindranceHash(h: SwadeHindranceDef): String =
        SnapshotJsonCodec.hashCanonicalMap(CustomModuleParser.hindranceToJson(h))

    fun computeEdgeHash(e: SwadeEdgeDef): String =
        SnapshotJsonCodec.hashCanonicalMap(CustomModuleParser.edgeToJson(e))

    fun computePowerHash(p: SwadePowerDef): String =
        TraitSnapshotsExtendedCodec.computePowerHash(p)

    fun computeGearHash(g: SwadeGearDef): String =
        TraitSnapshotsExtendedCodec.computeGearHash(g)

    fun toJsonObject(snapshots: TraitSnapshots): JSONObject {
        val obj = JSONObject()
        if (snapshots.skills.isNotEmpty()) {
            val arr = JSONArray()
            snapshots.skills.sortedBy { it.item.id }.forEach { entry ->
                arr.put(entryToJson(CustomModuleParser.skillToJson(entry.item), entry, entry.contentHash.ifBlank { computeSkillHash(entry.item) }))
            }
            obj.put("skills", arr)
        }
        if (snapshots.hindrances.isNotEmpty()) {
            val arr = JSONArray()
            snapshots.hindrances.sortedBy { it.item.id }.forEach { entry ->
                arr.put(entryToJson(CustomModuleParser.hindranceToJson(entry.item), entry, entry.contentHash.ifBlank { computeHindranceHash(entry.item) }))
            }
            obj.put("hindrances", arr)
        }
        if (snapshots.edges.isNotEmpty()) {
            val arr = JSONArray()
            snapshots.edges.sortedBy { it.item.id }.forEach { entry ->
                arr.put(entryToJson(CustomModuleParser.edgeToJson(entry.item), entry, entry.contentHash.ifBlank { computeEdgeHash(entry.item) }))
            }
            obj.put("edges", arr)
        }
        if (snapshots.powers.isNotEmpty()) {
            val arr = JSONArray()
            snapshots.powers.sortedBy { it.item.id }.forEach { entry ->
                arr.put(entryToJson(CustomModuleParser.powerToJson(entry.item), entry, entry.contentHash.ifBlank { computePowerHash(entry.item) }))
            }
            obj.put("powers", arr)
        }
        if (snapshots.gear.isNotEmpty()) {
            val arr = JSONArray()
            snapshots.gear.sortedBy { it.item.id }.forEach { entry ->
                arr.put(entryToJson(CustomModuleParser.gearToJson(entry.item), entry, entry.contentHash.ifBlank { computeGearHash(entry.item) }))
            }
            obj.put("gear", arr)
        }
        if (snapshots.useEmbeddedIds.isNotEmpty()) {
            obj.put("useEmbeddedIds", JSONArray(snapshots.useEmbeddedIds.sorted()))
        }
        return obj
    }

    private fun entryToJson(
        defMap: Map<String, Any?>,
        entry: TraitSnapshotEntry<*>,
        contentHash: String
    ): JSONObject = JSONObject().apply {
        put("def", SnapshotJsonCodec.toJsonValue(defMap))
        entry.sourceModuleId?.takeIf { it.isNotBlank() }?.let { put("sourceModuleId", it.take(64)) }
        entry.sourceModuleName?.takeIf { it.isNotBlank() }?.let { put("sourceModuleName", it.take(80)) }
        val cleanBadge = entry.sourceBadgeText?.takeIf { it.isNotBlank() }?.let { CustomBadgeColors.sanitizeBadgeText(it) }
        cleanBadge?.let { put("sourceBadgeText", it) }
        if (cleanBadge != null) {
            put("sourceBadgeColorHex", CustomBadgeColors.resolveBadgeColorHex(cleanBadge, entry.sourceBadgeColorHex))
        } else {
            entry.sourceBadgeColorHex?.takeIf { it.isNotBlank() }?.let { raw ->
                CustomBadgeColors.normalizeHexColor(raw)?.let { put("sourceBadgeColorHex", it) }
            }
        }
        put("contentHash", contentHash)
    }

    fun fromJsonObjectSafe(
        obj: JSONObject,
        warnings: MutableList<String>,
        lang: AppLanguage = AppLanguageHolder.current
    ): TraitSnapshots? {
        if (!SnapshotJsonGuard.checkStructureLimits(obj, MAX_JSON_DEPTH, SnapshotJsonGuard.MAX_TRAIT_SNAPSHOTS_NODES)) {
            warnings += LocalizationCatalog.tr(
                key = "model_trait_snap_invalid",
                defaultEn = "Embedded custom trait snapshots are too deeply nested or malformed and were skipped.",
                legacyRu = "Встроенные снимки пользовательских черт/навыков/изъянов повреждены или чрезмерно вложены и были пропущены.",
                lang = lang
            )
            return null
        }
        val raw = obj.toString()
        if (raw.length > MAX_TRAIT_SNAPSHOTS_JSON_CHARS ||
            SnapshotJsonGuard.utf8ByteLength(raw) > SnapshotJsonGuard.MAX_TRAIT_SNAPSHOTS_JSON_BYTES
        ) {
            warnings += LocalizationCatalog.tr(
                key = "model_trait_snap_too_large",
                defaultEn = "Embedded custom trait snapshots exceeded the safety size limit and were skipped.",
                legacyRu = "Встроенные снимки пользовательских черт/навыков/изъянов превысили допустимый размер и были пропущены.",
                lang = lang
            )
            return null
        }

        val skills = parseEntryList(obj.optJSONArray("skills"), MAX_SKILLS, warnings, lang) { map ->
            val parsed = SwadeCatalogLoader.parseSkillObject(map, allowSingleLangFallback = true)
            if (parsed.id.isBlank()) error("Invalid skill id")
            parsed.copy(
                id = parsed.id.take(120),
                nameRu = parsed.nameRu.take(120),
                nameEn = parsed.nameEn.take(120),
                descriptionRu = parsed.descriptionRu.take(MAX_STRING_LENGTH),
                descriptionEn = parsed.descriptionEn.take(MAX_STRING_LENGTH)
            )
        }?.map { it.copy(contentHash = computeSkillHash(it.item)) }.orEmpty().distinctBy { it.item.id }

        val hindrances = parseEntryList(obj.optJSONArray("hindrances"), MAX_HINDRANCES, warnings, lang) { map ->
            val parsed = SwadeCatalogLoader.parseHindranceObject(map, allowSingleLangFallback = true)
            if (parsed.id.isBlank()) error("Invalid hindrance id")
            parsed.copy(
                id = parsed.id.take(120),
                groupId = parsed.groupId.take(120),
                nameRu = parsed.nameRu.take(120),
                nameEn = parsed.nameEn.take(120),
                descriptionRu = parsed.descriptionRu.take(MAX_STRING_LENGTH),
                descriptionEn = parsed.descriptionEn.take(MAX_STRING_LENGTH),
                effects = parsed.effects.take(MAX_LIST_ENTRIES),
                conflictsWithIds = parsed.conflictsWithIds.take(MAX_LIST_ENTRIES)
            )
        }?.map { it.copy(contentHash = computeHindranceHash(it.item)) }.orEmpty().distinctBy { it.item.id }

        val edges = parseEntryList(obj.optJSONArray("edges"), MAX_EDGES, warnings, lang) { map ->
            val parsed = SwadeCatalogLoader.parseEdgeObject(map, allowSingleLangFallback = true)
            if (parsed.id.isBlank()) error("Invalid edge id")
            parsed.copy(
                id = parsed.id.take(120),
                nameRu = parsed.nameRu.take(120),
                nameEn = parsed.nameEn.take(120),
                reqSummaryRu = parsed.reqSummaryRu.take(MAX_STRING_LENGTH),
                reqSummaryEn = parsed.reqSummaryEn.take(MAX_STRING_LENGTH),
                descriptionRu = parsed.descriptionRu.take(MAX_STRING_LENGTH),
                descriptionEn = parsed.descriptionEn.take(MAX_STRING_LENGTH),
                requirements = parsed.requirements.take(MAX_LIST_ENTRIES),
                effects = parsed.effects.take(MAX_LIST_ENTRIES),
                conflictsWithIds = parsed.conflictsWithIds.take(MAX_LIST_ENTRIES)
            )
        }?.map { it.copy(contentHash = computeEdgeHash(it.item)) }.orEmpty().distinctBy { it.item.id }

        val powers = parseEntryList(obj.optJSONArray("powers"), MAX_POWERS, warnings, lang) { map ->
            TraitSnapshotsExtendedCodec.sanitizePower(
                SwadeCatalogLoader.parsePowerObject(map, allowSingleLangFallback = true)
            )
        }?.map { it.copy(contentHash = computePowerHash(it.item)) }.orEmpty().distinctBy { it.item.id }

        val gear = parseEntryList(obj.optJSONArray("gear"), MAX_GEAR, warnings, lang) { map ->
            TraitSnapshotsExtendedCodec.sanitizeGear(
                SwadeCatalogLoader.parseGearObject(map, allowSingleLangFallback = true)
            )
        }?.map { it.copy(contentHash = computeGearHash(it.item)) }.orEmpty().distinctBy { it.item.id }

        val validIds = buildSet {
            skills.forEach { add(it.item.id) }
            hindrances.forEach { add(it.item.id) }
            edges.forEach { add(it.item.id) }
            powers.forEach { add(it.item.id) }
            gear.forEach { add(it.item.id) }
        }
        val useEmbedded = mutableSetOf<String>()
        val useArr = obj.optJSONArray("useEmbeddedIds")
        if (useArr != null) {
            val maxUse = MAX_EDGES + MAX_SKILLS + MAX_HINDRANCES + MAX_POWERS + MAX_GEAR
            for (i in 0 until minOf(useArr.length(), maxUse)) {
                val id = SnapshotJsonCodec.safeOptString(useArr, i).trim()
                if (id in validIds) useEmbedded += id
            }
        }

        if (skills.isEmpty() && hindrances.isEmpty() && edges.isEmpty() && powers.isEmpty() && gear.isEmpty()) return null
        return TraitSnapshots(
            skills = skills,
            hindrances = hindrances,
            edges = edges,
            powers = powers,
            gear = gear,
            useEmbeddedIds = useEmbedded
        ).withComputedHash()
    }

    private fun <T> parseEntryList(
        arr: JSONArray?,
        maxCount: Int,
        warnings: MutableList<String>,
        lang: AppLanguage,
        parser: (Map<String, Any?>) -> T
    ): List<TraitSnapshotEntry<T>>? {
        if (arr == null) return null
        if (arr.length() > maxCount) {
            warnings += LocalizationCatalog.tr(
                key = "model_trait_snap_trimmed",
                defaultEn = "Embedded custom trait snapshots exceeded item limits; extra entries were trimmed.",
                legacyRu = "Встроенные снимки черт/навыков/изъянов превысили лимит; лишние записи были усечены.",
                lang = lang
            )
        }
        val cap = minOf(arr.length(), maxCount)
        val result = mutableListOf<TraitSnapshotEntry<T>>()
        var skipped = 0
        for (i in 0 until cap) {
            val wrapper = arr.optJSONObject(i) ?: run { skipped++; continue }
            val defObj = wrapper.optJSONObject("def") ?: run { skipped++; continue }
            val parsed = runCatching {
                parser(
                    SnapshotJsonCodec.sanitizeMap(
                        SnapshotJsonCodec.jsonObjectToMap(defObj),
                        maxStringLength = MAX_STRING_LENGTH,
                        maxListEntries = MAX_LIST_ENTRIES
                    )
                )
            }.getOrNull()
            if (parsed == null) {
                skipped++
                continue
            }
            val parsedBadgeText = SnapshotJsonCodec.safeOptString(wrapper, "sourceBadgeText").trim()
                .takeIf { it.isNotBlank() }?.let { CustomBadgeColors.sanitizeBadgeText(it) }
            val rawBadgeColor = SnapshotJsonCodec.safeOptString(wrapper, "sourceBadgeColorHex").trim()
            val parsedBadgeColor = if (parsedBadgeText != null) {
                CustomBadgeColors.resolveBadgeColorHex(parsedBadgeText, rawBadgeColor)
            } else {
                rawBadgeColor.takeIf { it.isNotBlank() }?.let { CustomBadgeColors.normalizeHexColor(it) }
            }
            result += TraitSnapshotEntry(
                item = parsed,
                sourceModuleId = SnapshotJsonCodec.safeOptString(wrapper, "sourceModuleId").trim().take(64).ifBlank { null },
                sourceModuleName = SnapshotJsonCodec.safeOptString(wrapper, "sourceModuleName").trim().take(80).ifBlank { null },
                sourceBadgeText = parsedBadgeText,
                sourceBadgeColorHex = parsedBadgeColor
            )
        }
        if (skipped > 0) {
            warnings += LocalizationCatalog.tr(
                key = "model_trait_snap_invalid",
                defaultEn = "Some embedded custom trait snapshots were malformed and were skipped.",
                legacyRu = "Часть встроенных снимков черт/навыков/изъянов повреждена и была пропущена.",
                lang = lang
            )
        }
        return result
    }

    fun analyzeImport(
        ancestryId: String,
        ancestrySnapshot: AncestrySnapshot?,
        ancestryResolution: AncestryImportResolution,
        traitSnapshots: TraitSnapshots?,
        lang: AppLanguage = AppLanguageHolder.current,
        ownerLabel: String? = null,
        skillLookup: (String) -> SwadeSkillDef? = { SwadeCatalog.skillById(it) },
        hindranceLookup: (String) -> SwadeHindranceDef? = { SwadeCatalog.hindranceById(it) },
        edgeLookup: (String) -> SwadeEdgeDef? = { SwadeCatalog.edgeById(it) },
        powerLookup: (String) -> SwadePowerDef? = { SwadeCatalog.powerById(it) },
        gearLookup: (String) -> SwadeGearDef? = { SwadeCatalog.gearById(it) }
    ): CharacterImportResolution {
        val conflicts = mutableListOf<TraitConflictItem>()
        var missingCount = 0
        val owners = listOfNotNull(ownerLabel?.takeIf { it.isNotBlank() })

        if (ancestryResolution is AncestryImportResolution.MissingWithSnapshot) {
            missingCount++
        } else if (ancestryResolution is AncestryImportResolution.Conflict) {
            conflicts += TraitConflictItem(
                category = TraitSnapshotCategory.ANCESTRY,
                itemId = ancestryId,
                displayNameEn = ancestryResolution.snapshot.ancestry.nameEn.ifBlank { ancestryResolution.snapshot.ancestry.nameRu },
                displayNameRu = ancestryResolution.snapshot.ancestry.nameRu.ifBlank { ancestryResolution.snapshot.ancestry.nameEn },
                sourceBadge = ancestryResolution.snapshot.toModuleBadgeInfo(),
                diff = ancestryResolution.diff,
                ancestryConflict = ancestryResolution,
                ownerLabels = owners
            )
        }

        if (traitSnapshots != null) {
            traitSnapshots.skills.forEach { entry ->
                val local = skillLookup(entry.item.id)
                if (local == null) {
                    missingCount++
                } else if (computeSkillHash(local) != entry.contentHash.ifBlank { computeSkillHash(entry.item) }) {
                    val diff = computeSkillDiff(local, entry.item, lang)
                    if (diff.hasDifferences) {
                        conflicts += TraitConflictItem(
                            category = TraitSnapshotCategory.SKILL,
                            itemId = entry.item.id,
                            displayNameEn = entry.item.nameEn.ifBlank { entry.item.nameRu },
                            displayNameRu = entry.item.nameRu.ifBlank { entry.item.nameEn },
                            sourceBadge = entry.toModuleBadgeInfo(),
                            diff = diff,
                            skillSnapshot = entry,
                            ownerLabels = owners
                        )
                    }
                }
            }

            traitSnapshots.hindrances.forEach { entry ->
                val local = hindranceLookup(entry.item.id)
                if (local == null) {
                    missingCount++
                } else if (computeHindranceHash(local) != entry.contentHash.ifBlank { computeHindranceHash(entry.item) }) {
                    val diff = computeHindranceDiff(local, entry.item, lang)
                    if (diff.hasDifferences) {
                        conflicts += TraitConflictItem(
                            category = TraitSnapshotCategory.HINDRANCE,
                            itemId = entry.item.id,
                            displayNameEn = entry.item.nameEn.ifBlank { entry.item.nameRu },
                            displayNameRu = entry.item.nameRu.ifBlank { entry.item.nameEn },
                            sourceBadge = entry.toModuleBadgeInfo(),
                            diff = diff,
                            hindranceSnapshot = entry,
                            ownerLabels = owners
                        )
                    }
                }
            }

            traitSnapshots.edges.forEach { entry ->
                val local = edgeLookup(entry.item.id)
                if (local == null) {
                    missingCount++
                } else if (computeEdgeHash(local) != entry.contentHash.ifBlank { computeEdgeHash(entry.item) }) {
                    val diff = computeEdgeDiff(local, entry.item, lang)
                    if (diff.hasDifferences) {
                        conflicts += TraitConflictItem(
                            category = TraitSnapshotCategory.EDGE,
                            itemId = entry.item.id,
                            displayNameEn = entry.item.nameEn.ifBlank { entry.item.nameRu },
                            displayNameRu = entry.item.nameRu.ifBlank { entry.item.nameEn },
                            sourceBadge = entry.toModuleBadgeInfo(),
                            diff = diff,
                            edgeSnapshot = entry,
                            ownerLabels = owners
                        )
                    }
                }
            }

            val (powerConflicts, missingPowers) = TraitSnapshotsExtendedCodec.analyzePowerConflicts(
                entries = traitSnapshots.powers,
                powerLookup = powerLookup,
                lang = lang,
                ownerLabel = ownerLabel
            )
            conflicts += powerConflicts
            missingCount += missingPowers

            val (gearConflicts, missingGear) = TraitSnapshotsExtendedCodec.analyzeGearConflicts(
                entries = traitSnapshots.gear,
                gearLookup = gearLookup,
                lang = lang,
                ownerLabel = ownerLabel
            )
            conflicts += gearConflicts
            missingCount += missingGear
        }

        return CharacterImportResolution(
            ancestryResolution = ancestryResolution,
            traitConflicts = conflicts,
            missingEmbeddedCount = missingCount
        )
    }

    fun analyzeCharacterWithAlliesImport(
        heroName: String,
        ancestryId: String,
        ancestrySnapshot: AncestrySnapshot?,
        ancestryResolution: AncestryImportResolution,
        traitSnapshots: TraitSnapshots?,
        allies: List<SwadeAlly>,
        lang: AppLanguage = AppLanguageHolder.current
    ): CharacterImportResolution {
        val heroRes = analyzeImport(
            ancestryId = ancestryId,
            ancestrySnapshot = ancestrySnapshot,
            ancestryResolution = ancestryResolution,
            traitSnapshots = traitSnapshots,
            lang = lang,
            ownerLabel = heroName.ifBlank { null }
        )
        if (allies.isEmpty()) return heroRes

        val merged = linkedMapOf<String, TraitConflictItem>()
        heroRes.traitConflicts.forEach { merged[it.key] = it }
        var missingTotal = heroRes.missingEmbeddedCount

        allies.forEach { ally ->
            val allyChar = ally.character
            val allyAncRes = AncestrySnapshotHelper.analyzeImport(
                ancestryId = allyChar.ancestryId,
                snapshot = allyChar.ancestrySnapshot
            )
            val allyOwner = allyChar.name.trim().ifBlank { null }
            val allyRes = analyzeImport(
                ancestryId = allyChar.ancestryId,
                ancestrySnapshot = allyChar.ancestrySnapshot,
                ancestryResolution = allyAncRes,
                traitSnapshots = allyChar.traitSnapshots,
                lang = lang,
                ownerLabel = allyOwner
            )
            missingTotal += allyRes.missingEmbeddedCount
            allyRes.traitConflicts.forEach { conflict ->
                val existing = merged[conflict.key]
                if (existing == null) {
                    merged[conflict.key] = conflict
                } else {
                    val combinedOwners = (existing.ownerLabels + conflict.ownerLabels).distinct()
                    merged[conflict.key] = existing.copy(ownerLabels = combinedOwners)
                }
            }
        }

        return CharacterImportResolution(
            ancestryResolution = ancestryResolution,
            traitConflicts = merged.values.toList(),
            missingEmbeddedCount = missingTotal
        )
    }

    fun computeSkillDiff(local: SwadeSkillDef, imp: SwadeSkillDef, lang: AppLanguage): AncestryDiffSummary {
        val items = mutableListOf<AncestryDiffItem>()
        fun add(en: String, ru: String, l: String, r: String) {
            if (l != r) items += AncestryDiffItem(en, ru, l, r)
        }
        add("Name (RU)", "Название (RU)", local.nameRu, imp.nameRu)
        add("Name (EN)", "Название (EN)", local.nameEn, imp.nameEn)
        add("Linked attribute", "Связанная характеристика", local.linkedAttribute.title(lang), imp.linkedAttribute.title(lang))
        add("Core skill", "Базовый навык", local.isCore.toString(), imp.isCore.toString())
        add("Description (RU)", "Описание (RU)", local.descriptionRu.trim(), imp.descriptionRu.trim())
        add("Description (EN)", "Описание (EN)", local.descriptionEn.trim(), imp.descriptionEn.trim())
        return AncestryDiffSummary(items)
    }

    fun computeHindranceDiff(local: SwadeHindranceDef, imp: SwadeHindranceDef, lang: AppLanguage): AncestryDiffSummary {
        val items = mutableListOf<AncestryDiffItem>()
        fun add(en: String, ru: String, l: String, r: String) {
            if (l != r) items += AncestryDiffItem(en, ru, l, r)
        }
        add("Name (RU)", "Название (RU)", local.nameRu, imp.nameRu)
        add("Name (EN)", "Название (EN)", local.nameEn, imp.nameEn)
        add("Severity", "Степень", local.level.title(lang), imp.level.title(lang))
        add("Group ID", "ID группы", local.groupId, imp.groupId)
        add("Description (RU)", "Описание (RU)", local.descriptionRu.trim(), imp.descriptionRu.trim())
        add("Description (EN)", "Описание (EN)", local.descriptionEn.trim(), imp.descriptionEn.trim())
        add("Effects", "Эффекты", formatEffects(local.effects), formatEffects(imp.effects))
        add("Creation budget", "Бюджет создания", formatCreationBudget(local.creationBudget), formatCreationBudget(imp.creationBudget))
        add("Conflicts", "Конфликты", local.conflictsWithIds.sorted().joinToString(", ").ifBlank { "—" }, imp.conflictsWithIds.sorted().joinToString(", ").ifBlank { "—" })
        return AncestryDiffSummary(items)
    }

    fun computeEdgeDiff(local: SwadeEdgeDef, imp: SwadeEdgeDef, lang: AppLanguage): AncestryDiffSummary {
        val items = mutableListOf<AncestryDiffItem>()
        fun add(en: String, ru: String, l: String, r: String) {
            if (l != r) items += AncestryDiffItem(en, ru, l, r)
        }
        add("Name (RU)", "Название (RU)", local.nameRu, imp.nameRu)
        add("Name (EN)", "Название (EN)", local.nameEn, imp.nameEn)
        add("Category", "Категория", local.category.title(lang), imp.category.title(lang))
        add("Requirements summary (RU)", "Требования (RU)", local.reqSummaryRu.trim(), imp.reqSummaryRu.trim())
        add("Requirements summary (EN)", "Требования (EN)", local.reqSummaryEn.trim(), imp.reqSummaryEn.trim())
        add("Description (RU)", "Описание (RU)", local.descriptionRu.trim(), imp.descriptionRu.trim())
        add("Description (EN)", "Описание (EN)", local.descriptionEn.trim(), imp.descriptionEn.trim())
        add("Requirements", "Структура требований", formatRequirements(local.requirements, lang), formatRequirements(imp.requirements, lang))
        add("Effects", "Эффекты", formatEffects(local.effects), formatEffects(imp.effects))
        add("Arcane tradition", "Мистическая традиция", local.arcaneTradition?.let { "${it.skillId}, PP=${it.startingPp}, powers=${it.startingPowers}" } ?: "—", imp.arcaneTradition?.let { "${it.skillId}, PP=${it.startingPp}, powers=${it.startingPowers}" } ?: "—")
        add("Conflicts", "Конфликты", local.conflictsWithIds.sorted().joinToString(", ").ifBlank { "—" }, imp.conflictsWithIds.sorted().joinToString(", ").ifBlank { "—" })
        return AncestryDiffSummary(items)
    }

    private fun formatRequirements(reqs: List<EdgeRequirement>, lang: AppLanguage): String =
        if (reqs.isEmpty()) "—" else reqs.joinToString(", ") { SnapshotJsonCodec.formatEdgeRequirement(it, lang) }

    private fun formatEffects(effects: List<StatEffect>): String =
        if (effects.isEmpty()) "—" else effects.joinToString(", ") { "${it.key}:${it.operator}:${it.value}" }

    private fun formatCreationBudget(budget: HindranceCreationBudget?): String =
        if (budget == null) "—" else buildList {
            budget.attributePoints?.let { add("attr=$it") }
            budget.skillPoints?.let { add("skill=$it") }
            if (budget.skillPointBonus != 0) add("bonus=${budget.skillPointBonus}")
            budget.skillPointBonusAttribute?.let { add("bonusAttr=${it.id}") }
        }.joinToString(", ").ifBlank { "—" }
}
