package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import org.json.JSONArray
import org.json.JSONObject

data class AncestrySnapshot(
    val ancestry: SwadeAncestry,
    val customAbilities: List<SwadeAbilityDef> = emptyList(),
    val sourceModuleId: String? = null,
    val sourceModuleName: String? = null,
    val sourceBadgeText: String? = null,
    val sourceBadgeColorHex: String? = null,
    val contentHash: String = ""
) {
    fun withComputedHash(): AncestrySnapshot {
        val computed = AncestrySnapshotHelper.computeContentHash(ancestry, customAbilities)
        return copy(contentHash = computed)
    }

    fun toModuleBadgeInfo(): ModuleBadgeInfo? = SnapshotJsonCodec.toModuleBadgeInfo(
        sourceModuleId = sourceModuleId,
        sourceModuleName = sourceModuleName,
        sourceBadgeText = sourceBadgeText,
        sourceBadgeColorHex = sourceBadgeColorHex
    )
}

data class AncestryDiffItem(
    val labelEn: String,
    val labelRu: String,
    val localValue: String,
    val importedValue: String
) {
    fun label(lang: AppLanguage = AppLanguageHolder.current): String =
        if (lang == AppLanguage.RU) labelRu else labelEn
}

data class AncestryDiffSummary(
    val items: List<AncestryDiffItem> = emptyList()
) {
    val hasDifferences: Boolean get() = items.isNotEmpty()
}

sealed interface AncestryImportResolution {
    data object Matched : AncestryImportResolution
    data class MissingWithSnapshot(val snapshot: AncestrySnapshot) : AncestryImportResolution
    data class Conflict(
        val localAncestry: SwadeAncestry,
        val localCustomAbilities: List<SwadeAbilityDef>,
        val snapshot: AncestrySnapshot,
        val diff: AncestryDiffSummary
    ) : AncestryImportResolution
    data class MissingWithoutSnapshot(val ancestryId: String) : AncestryImportResolution
}

enum class AncestryConflictChoice {
    KEEP_LOCAL,
    USE_SNAPSHOT,
    SAVE_AS_NEW_MODULE
}

object AncestrySnapshotHelper {
    const val CORE_NAMESPACE_PREFIX = "swade_core:"
    const val MAX_SNAPSHOT_JSON_CHARS = 300_000
    const val MAX_JSON_DEPTH = 10
    const val MAX_ABILITIES = 64
    const val MAX_CUSTOM_ABILITY_DEFS = 64
    const val MAX_EFFECTS_PER_ABILITY = 32
    const val MAX_LIST_ENTRIES = 64
    const val MAX_STRING_LENGTH = 1_200

    fun isCoreAncestryId(id: String): Boolean = id.startsWith(CORE_NAMESPACE_PREFIX)

    fun buildFromCatalog(
        ancestryId: String,
        includeCore: Boolean = false,
        ancestryLookup: (String) -> SwadeAncestry? = { SwadeCatalog.ancestryByIdOrNull(it) },
        abilityLookup: (String) -> SwadeAbilityDef? = { SwadeCatalog.abilityById(it) },
        badgeLookup: (String) -> ModuleBadgeInfo? = { SwadeCatalog.badgeForItem(it) }
    ): AncestrySnapshot? {
        if (ancestryId.isBlank() || (!includeCore && isCoreAncestryId(ancestryId))) return null
        val ancestry = ancestryLookup(ancestryId) ?: return null
        val abilityIds = ancestry.abilities
            .map { it.abilityId }
            .filter { it.isNotBlank() && (includeCore || !isCoreAncestryId(it)) }
            .distinct()
        val abilityDefs = abilityIds
            .mapNotNull(abilityLookup)
            .sortedBy { it.id }
        val badge = badgeLookup(ancestryId)
        val cleanBadgeText = badge?.badgeText?.takeIf { it.isNotBlank() }?.let { CustomBadgeColors.sanitizeBadgeText(it) }
        val cleanBadgeColor = cleanBadgeText?.let {
            CustomBadgeColors.resolveBadgeColorHex(it, badge.badgeColorHex)
        }
        return AncestrySnapshot(
            ancestry = ancestry,
            customAbilities = abilityDefs,
            sourceModuleId = badge?.moduleId,
            sourceModuleName = badge?.moduleName,
            sourceBadgeText = cleanBadgeText,
            sourceBadgeColorHex = cleanBadgeColor
        ).withComputedHash()
    }

    fun computeContentHash(
        ancestry: SwadeAncestry,
        customAbilities: List<SwadeAbilityDef>
    ): String {
        val canonical = buildCanonicalJson(ancestry, customAbilities)
        return SnapshotJsonCodec.sha256Hex(canonical)
    }

    private fun buildCanonicalJson(
        ancestry: SwadeAncestry,
        customAbilities: List<SwadeAbilityDef>
    ): String {
        val root = linkedMapOf<String, Any?>(
            "ancestry" to SnapshotJsonCodec.sortMapRecursively(CustomModuleParser.ancestryToJson(ancestry)),
            "customAbilities" to customAbilities
                .sortedBy { it.id }
                .map { SnapshotJsonCodec.sortMapRecursively(CustomModuleParser.abilityToJson(it)) }
        )
        return SnapshotJsonCodec.toJsonValue(root).toString()
    }

    fun toJsonObject(snapshot: AncestrySnapshot): JSONObject {
        val hash = snapshot.contentHash.ifBlank {
            computeContentHash(snapshot.ancestry, snapshot.customAbilities)
        }
        val obj = JSONObject()
        obj.put("ancestry", SnapshotJsonCodec.toJsonValue(CustomModuleParser.ancestryToJson(snapshot.ancestry)))
        if (snapshot.customAbilities.isNotEmpty()) {
            val arr = JSONArray()
            snapshot.customAbilities.sortedBy { it.id }.forEach { ab ->
                arr.put(SnapshotJsonCodec.toJsonValue(CustomModuleParser.abilityToJson(ab)))
            }
            obj.put("customAbilities", arr)
        }
        snapshot.sourceModuleId?.takeIf { it.isNotBlank() }?.let { obj.put("sourceModuleId", it.take(64)) }
        snapshot.sourceModuleName?.takeIf { it.isNotBlank() }?.let { obj.put("sourceModuleName", it.take(80)) }
        val cleanBadge = snapshot.sourceBadgeText?.takeIf { it.isNotBlank() }
            ?.let { CustomBadgeColors.sanitizeBadgeText(it) }
        cleanBadge?.let { obj.put("sourceBadgeText", it) }
        if (cleanBadge != null) {
            obj.put("sourceBadgeColorHex", CustomBadgeColors.resolveBadgeColorHex(cleanBadge, snapshot.sourceBadgeColorHex))
        } else {
            snapshot.sourceBadgeColorHex?.takeIf { it.isNotBlank() }?.let { raw ->
                CustomBadgeColors.normalizeHexColor(raw)?.let { obj.put("sourceBadgeColorHex", it) }
            }
        }
        obj.put("contentHash", hash)
        return obj
    }

    fun fromJsonObjectSafe(
        obj: JSONObject,
        fallbackAncestryId: String,
        warnings: MutableList<String>,
        lang: AppLanguage = AppLanguageHolder.current
    ): AncestrySnapshot? {
        if (!SnapshotJsonGuard.checkStructureLimits(obj, MAX_JSON_DEPTH, SnapshotJsonGuard.MAX_SNAPSHOT_NODES)) {
            warnings += LocalizationCatalog.tr(
                key = "model_ancestry_snap_invalid",
                defaultEn = "Embedded ancestry snapshot is too deeply nested or malformed and was skipped.",
                legacyRu = "Встроенный снимок расы имеет чрезмерную вложенность или повреждён и был пропущен.",
                lang = lang
            )
            return null
        }
        val raw = obj.toString()
        if (raw.length > MAX_SNAPSHOT_JSON_CHARS ||
            SnapshotJsonGuard.utf8ByteLength(raw) > SnapshotJsonGuard.MAX_SNAPSHOT_JSON_BYTES
        ) {
            warnings += LocalizationCatalog.tr(
                key = "model_ancestry_snap_too_large",
                defaultEn = "Embedded ancestry snapshot exceeded the safety size limit and was skipped.",
                legacyRu = "Встроенный снимок расы превысил допустимый размер и был пропущен.",
                lang = lang
            )
            return null
        }

        return runCatching {
            val ancestryJson = obj.optJSONObject("ancestry") ?: error("Missing ancestry object")
            val ancestryMap = SnapshotJsonCodec.sanitizeMap(
                SnapshotJsonCodec.jsonObjectToMap(ancestryJson),
                maxStringLength = MAX_STRING_LENGTH,
                maxListEntries = MAX_LIST_ENTRIES
            )
            val parsedAncestry = SwadeCatalogLoader.parseAncestryObject(
                obj = ancestryMap,
                allowSingleLangFallback = true
            )
            val safeId = parsedAncestry.id.trim().ifBlank { fallbackAncestryId }.take(120)
            if (safeId.isBlank()) {
                error("Empty ancestry id is not allowed in embedded snapshot")
            }
            val safeAncestry = parsedAncestry.copy(
                id = safeId,
                nameRu = parsedAncestry.nameRu.take(120),
                nameEn = parsedAncestry.nameEn.take(120),
                summaryRu = parsedAncestry.summaryRu.take(MAX_STRING_LENGTH),
                summaryEn = parsedAncestry.summaryEn.take(MAX_STRING_LENGTH),
                racialEdgeIds = parsedAncestry.racialEdgeIds.take(MAX_LIST_ENTRIES),
                racialHindranceIds = parsedAncestry.racialHindranceIds.take(MAX_LIST_ENTRIES),
                racialPowerIds = parsedAncestry.racialPowerIds.take(MAX_LIST_ENTRIES),
                disabledCoreSkillIds = parsedAncestry.disabledCoreSkillIds.take(MAX_LIST_ENTRIES),
                abilities = parsedAncestry.abilities.take(MAX_ABILITIES).map { ab ->
                    ab.copy(
                        abilityId = ab.abilityId.take(120),
                        nameRu = ab.nameRu.take(120),
                        nameEn = ab.nameEn.take(120),
                        descriptionRu = ab.descriptionRu.take(MAX_STRING_LENGTH),
                        descriptionEn = ab.descriptionEn.take(MAX_STRING_LENGTH),
                        naturalWeaponDamageRu = ab.naturalWeaponDamageRu?.take(60),
                        naturalWeaponDamageEn = ab.naturalWeaponDamageEn?.take(60),
                        customEffects = ab.customEffects.take(MAX_EFFECTS_PER_ABILITY)
                    )
                }
            )

            val customAbilities = mutableListOf<SwadeAbilityDef>()
            val abilitiesArr = obj.optJSONArray("customAbilities")
            if (abilitiesArr != null) {
                val cap = minOf(abilitiesArr.length(), MAX_CUSTOM_ABILITY_DEFS)
                for (i in 0 until cap) {
                    val abObj = abilitiesArr.optJSONObject(i) ?: continue
                    runCatching {
                        val abMap = SnapshotJsonCodec.sanitizeMap(
                            SnapshotJsonCodec.jsonObjectToMap(abObj),
                            maxStringLength = MAX_STRING_LENGTH,
                            maxListEntries = MAX_LIST_ENTRIES
                        )
                        val parsedAb = SwadeCatalogLoader.parseAbilityObject(
                            obj = abMap,
                            allowSingleLangFallback = true
                        )
                        customAbilities += parsedAb.copy(
                            id = parsedAb.id.take(120),
                            nameRu = parsedAb.nameRu.take(120),
                            nameEn = parsedAb.nameEn.take(120),
                            descriptionRu = parsedAb.descriptionRu.take(MAX_STRING_LENGTH),
                            descriptionEn = parsedAb.descriptionEn.take(MAX_STRING_LENGTH),
                            effects = parsedAb.effects.take(MAX_EFFECTS_PER_ABILITY)
                        )
                    }
                }
            }

            if (parsedAncestry.abilities.size > MAX_ABILITIES ||
                (abilitiesArr != null && abilitiesArr.length() > MAX_CUSTOM_ABILITY_DEFS)
            ) {
                warnings += LocalizationCatalog.tr(
                    key = "model_ancestry_snap_trimmed",
                    defaultEn = "Embedded ancestry snapshot exceeded item limits; extra entries were trimmed.",
                    legacyRu = "Встроенный снимок расы превысил лимит записей; лишние элементы были усечены.",
                    lang = lang
                )
            }

            val parsedBadgeText = SnapshotJsonCodec.safeOptString(obj, "sourceBadgeText").trim()
                .takeIf { it.isNotBlank() }?.let { CustomBadgeColors.sanitizeBadgeText(it) }
            val rawBadgeColor = SnapshotJsonCodec.safeOptString(obj, "sourceBadgeColorHex").trim()
            val parsedBadgeColor = if (parsedBadgeText != null) {
                CustomBadgeColors.resolveBadgeColorHex(parsedBadgeText, rawBadgeColor)
            } else {
                rawBadgeColor.takeIf { it.isNotBlank() }?.let { CustomBadgeColors.normalizeHexColor(it) }
            }
            AncestrySnapshot(
                ancestry = safeAncestry,
                customAbilities = customAbilities.distinctBy { it.id }.sortedBy { it.id },
                sourceModuleId = SnapshotJsonCodec.safeOptString(obj, "sourceModuleId").trim().take(64).ifBlank { null },
                sourceModuleName = SnapshotJsonCodec.safeOptString(obj, "sourceModuleName").trim().take(80).ifBlank { null },
                sourceBadgeText = parsedBadgeText,
                sourceBadgeColorHex = parsedBadgeColor
            ).withComputedHash()
        }.getOrElse {
            warnings += LocalizationCatalog.tr(
                key = "model_ancestry_snap_invalid",
                defaultEn = "Embedded ancestry snapshot could not be parsed and was skipped.",
                legacyRu = "Не удалось прочитать встроенный снимок расы; он был пропущен.",
                lang = lang
            )
            null
        }
    }

    fun analyzeImport(
        ancestryId: String,
        snapshot: AncestrySnapshot?,
        localAncestry: SwadeAncestry? = SwadeCatalog.ancestryByIdOrNull(ancestryId),
        localAbilityLookup: (String) -> SwadeAbilityDef? = { SwadeCatalog.abilityById(it) }
    ): AncestryImportResolution {
        if (snapshot == null) {
            return if (localAncestry != null || isCoreAncestryId(ancestryId)) {
                AncestryImportResolution.Matched
            } else {
                AncestryImportResolution.MissingWithoutSnapshot(ancestryId)
            }
        }
        if (localAncestry == null) {
            return AncestryImportResolution.MissingWithSnapshot(snapshot)
        }
        val includesCoreAbilities = snapshot.customAbilities.any { isCoreAncestryId(it.id) }
        val localAbilityIds = localAncestry.abilities
            .map { it.abilityId }
            .filter { it.isNotBlank() && (includesCoreAbilities || !isCoreAncestryId(it)) }
            .distinct()
        val localCustomAbilities = localAbilityIds.mapNotNull(localAbilityLookup).sortedBy { it.id }
        val localHash = computeContentHash(localAncestry, localCustomAbilities)
        val snapHash = snapshot.contentHash.ifBlank {
            computeContentHash(snapshot.ancestry, snapshot.customAbilities)
        }
        if (localHash == snapHash) {
            return AncestryImportResolution.Matched
        }
        val localAbilityMap = localCustomAbilities.associateBy { it.id }
        val diff = computeDiff(localAncestry, localAbilityMap, snapshot)
        return if (diff.hasDifferences) {
            AncestryImportResolution.Conflict(
                localAncestry = localAncestry,
                localCustomAbilities = localCustomAbilities,
                snapshot = snapshot,
                diff = diff
            )
        } else {
            AncestryImportResolution.Matched
        }
    }

    fun computeDiff(
        localAncestry: SwadeAncestry,
        localAbilities: Map<String, SwadeAbilityDef>,
        snapshot: AncestrySnapshot,
        lang: AppLanguage = AppLanguageHolder.current
    ): AncestryDiffSummary {
        val imp = snapshot.ancestry
        val items = mutableListOf<AncestryDiffItem>()

        fun addIfDiff(labelEn: String, labelRu: String, localVal: String, impVal: String) {
            if (localVal != impVal) {
                items += AncestryDiffItem(labelEn, labelRu, localVal, impVal)
            }
        }

        addIfDiff("Name (RU)", "Название (RU)", localAncestry.nameRu, imp.nameRu)
        addIfDiff("Name (EN)", "Название (EN)", localAncestry.nameEn, imp.nameEn)
        addIfDiff("Summary (RU)", "Описание (RU)", localAncestry.summaryRu.trim(), imp.summaryRu.trim())
        addIfDiff("Summary (EN)", "Описание (EN)", localAncestry.summaryEn.trim(), imp.summaryEn.trim())
        addIfDiff("Pace modifier", "Модификатор шага", signed(localAncestry.paceModifier), signed(imp.paceModifier))
        addIfDiff("Parry modifier", "Модификатор защиты", signed(localAncestry.parryModifier), signed(imp.parryModifier))
        addIfDiff("Toughness modifier", "Модификатор стойкости", signed(localAncestry.toughnessModifier), signed(imp.toughnessModifier))
        addIfDiff("Natural armor", "Природная броня", localAncestry.naturalArmor.toString(), imp.naturalArmor.toString())
        addIfDiff("Size modifier", "Модификатор размера", signed(localAncestry.sizeModifier), signed(imp.sizeModifier))
        addIfDiff("Persuasion modifier", "Модификатор убеждения", signed(localAncestry.persuasionModifier), signed(imp.persuasionModifier))
        addIfDiff("Bonus edges", "Бонусные черты", localAncestry.bonusEdges.toString(), imp.bonusEdges.toString())
        addIfDiff("Running die modifier", "Модификатор бега", signed(localAncestry.runningDieModifier), signed(imp.runningDieModifier))
        addIfDiff("Heritage choice", "Выбор наследия", localAncestry.hasHeritageChoice.toString(), imp.hasHeritageChoice.toString())
        addIfDiff("Starting attributes", "Стартовые характеристики", formatAttrMap(localAncestry.attributeStarts, lang), formatAttrMap(imp.attributeStarts, lang))
        addIfDiff("Max attributes", "Предел характеристик", formatAttrMap(localAncestry.attributeMaxOverrides, lang), formatAttrMap(imp.attributeMaxOverrides, lang))
        addIfDiff("Attribute penalties", "Штрафы характеристик", formatAttrMap(localAncestry.attributePenalties, lang), formatAttrMap(imp.attributePenalties, lang))
        addIfDiff("Starting skills", "Стартовые навыки", formatStringIntMap(localAncestry.skillStarts), formatStringIntMap(imp.skillStarts))
        addIfDiff("Max skills", "Предел навыков", formatStringIntMap(localAncestry.skillMaxOverrides), formatStringIntMap(imp.skillMaxOverrides))
        addIfDiff("Skill modifiers", "Модификаторы навыков", formatStringIntMap(localAncestry.skillModifiers), formatStringIntMap(imp.skillModifiers))
        addIfDiff("Disabled core skills", "Отключённые базовые навыки", localAncestry.disabledCoreSkillIds.sorted().joinToString(", ").ifBlank { "—" }, imp.disabledCoreSkillIds.sorted().joinToString(", ").ifBlank { "—" })
        addIfDiff("Innate edges", "Врождённые черты", localAncestry.racialEdgeIds.sorted().joinToString(", ").ifBlank { "—" }, imp.racialEdgeIds.sorted().joinToString(", ").ifBlank { "—" })
        addIfDiff("Innate hindrances", "Врождённые изъяны", localAncestry.racialHindranceIds.sorted().joinToString(", ").ifBlank { "—" }, imp.racialHindranceIds.sorted().joinToString(", ").ifBlank { "—" })
        addIfDiff("Innate powers", "Врождённые силы", localAncestry.racialPowerIds.sorted().joinToString(", ").ifBlank { "—" }, imp.racialPowerIds.sorted().joinToString(", ").ifBlank { "—" })

        val localAbSig = localAncestry.abilities.map { abilityDiffSignature(it, lang) }
        val impAbSig = imp.abilities.map { abilityDiffSignature(it, lang) }
        if (localAbSig != impAbSig) {
            val localSet = localAbSig.groupingBy { it }.eachCount()
            val impSet = impAbSig.groupingBy { it }.eachCount()
            val added = mutableListOf<String>()
            val removed = mutableListOf<String>()
            (localSet.keys + impSet.keys).distinct().forEach { sig ->
                val l = localSet[sig] ?: 0
                val r = impSet[sig] ?: 0
                if (r > l) repeat(r - l) { added += sig }
                if (l > r) repeat(l - r) { removed += sig }
            }
            if (added.isNotEmpty() || removed.isNotEmpty()) {
                items += AncestryDiffItem(
                    labelEn = "Racial abilities",
                    labelRu = "Расовые способности",
                    localValue = removed.joinToString("\n").ifBlank { localAbSig.joinToString("\n").ifBlank { "—" } },
                    importedValue = added.joinToString("\n").ifBlank { impAbSig.joinToString("\n").ifBlank { "—" } }
                )
            } else {
                items += AncestryDiffItem(
                    labelEn = "Racial abilities order",
                    labelRu = "Порядок расовых способностей",
                    localValue = "${localAbSig.size}",
                    importedValue = "${impAbSig.size}"
                )
            }
        }

        val impAbMap = snapshot.customAbilities.associateBy { it.id }
        val allDefIds = (localAbilities.keys + impAbMap.keys).sorted()
        allDefIds.forEach { defId ->
            val lDef = localAbilities[defId]
            val rDef = impAbMap[defId]
            if (lDef != rDef) {
                val lText = lDef?.let { "${it.name(lang)} (${it.effects.size} eff.)" } ?: "—"
                val rText = rDef?.let { "${it.name(lang)} (${it.effects.size} eff.)" } ?: "—"
                val shortId = defId.substringAfter(':')
                items += AncestryDiffItem(
                    labelEn = "Ability def ($shortId)",
                    labelRu = "Определение способности ($shortId)",
                    localValue = lText,
                    importedValue = rText
                )
            }
        }

        return AncestryDiffSummary(items)
    }

    private fun abilityDiffSignature(entry: RacialAbilityEntry, lang: AppLanguage): String {
        val name = if (lang == AppLanguage.RU) entry.nameRu.ifBlank { entry.nameEn } else entry.nameEn.ifBlank { entry.nameRu }
        val desc = if (lang == AppLanguage.RU) entry.descriptionRu.ifBlank { entry.descriptionEn } else entry.descriptionEn.ifBlank { entry.descriptionRu }
        val parts = buildList {
            add(name.ifBlank { entry.abilityId.substringAfter(':') })
            if (entry.costPoints != 0) add("${signed(entry.costPoints)} pt")
            entry.targetId?.takeIf { it.isNotBlank() }?.let { add("target=$it") }
            entry.tierKey?.takeIf { it.isNotBlank() }?.let { add("tier=$it") }
            val dmg = entry.naturalWeaponDamageRu ?: entry.naturalWeaponDamageEn
            if (!dmg.isNullOrBlank()) add("dmg=$dmg")
            if (entry.customEffects.isNotEmpty()) {
                add("eff=${entry.customEffects.joinToString(",") { "${it.key}:${it.operator}:${it.value}" }}")
            }
            if (desc.isNotBlank()) add(desc.take(60))
        }
        return "[${entry.polarity}] ${parts.joinToString(" • ")}"
    }

    private fun signed(value: Int): String = if (value > 0) "+$value" else "$value"

    private fun formatAttrMap(map: Map<SwadeAttribute, Int>, lang: AppLanguage): String =
        if (map.isEmpty()) "—" else map.entries.sortedBy { it.key.id }
            .joinToString(", ") { "${it.key.title(lang)}=${it.value}" }

    private fun formatStringIntMap(map: Map<String, Int>): String =
        if (map.isEmpty()) "—" else map.entries.sortedBy { it.key }
            .joinToString(", ") { "${it.key.substringAfter(':')}=${it.value}" }
}
