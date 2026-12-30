package com.savagebuilder.app.data

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.model.AdvanceRecord
import com.savagebuilder.app.model.AdvanceRewardType
import com.savagebuilder.app.model.AdvanceSkillChange
import com.savagebuilder.app.model.AdvanceSlotStatus
import com.savagebuilder.app.model.ContainerPlacement
import com.savagebuilder.app.model.DamageElementType
import com.savagebuilder.app.model.DualHandRollSummary
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearHandedness
import com.savagebuilder.app.model.GearUpgradeKind
import com.savagebuilder.app.model.GearUpgradeModifier
import com.savagebuilder.app.model.InventoryContainer
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ItemCustomOverrides
import com.savagebuilder.app.model.RollHistoryEntry
import com.savagebuilder.app.model.RollKind
import com.savagebuilder.app.model.AncestryImportResolution
import com.savagebuilder.app.model.AncestrySnapshotHelper
import com.savagebuilder.app.model.CharacterImportResolution
import com.savagebuilder.app.model.SnapshotJsonGuard
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeRank
import com.savagebuilder.app.model.TraitSnapshotsHelper
import com.savagebuilder.app.data.CharacterJsonSectionCodecs.safeOptString
import com.savagebuilder.app.model.WeaponAttackSkillOverride
import org.json.JSONArray
import org.json.JSONObject

data class CharacterImportResult(
    val character: SwadeCharacter,
    val warnings: List<String> = emptyList(),
    val schemaVersion: Int = CharacterJsonSerializer.SCHEMA_VERSION,
    val ancestryResolution: AncestryImportResolution = AncestryImportResolution.Matched,
    val importResolution: CharacterImportResolution = CharacterImportResolution()
)

object CharacterJsonSerializer {
    const val SCHEMA_VERSION = 1
    const val SYSTEM_NAME = "SWADE"

    private val MIGRATIONS: Map<Int, (JSONObject) -> Unit> = emptyMap()

    private val VALID_DICE = setOf(4L, 6L, 8L, 10L, 12L, 13L, 14L)

    fun toJson(
        character: SwadeCharacter,
        includePortraitBase64: Boolean = true,
        lang: AppLanguage = AppLanguageHolder.current,
        prettyPrint: Boolean = includePortraitBase64,
        forceFullSnapshots: Boolean = false
    ): String {
        val includeCoreSnapshots = forceFullSnapshots || character.isFinalized
        val defaultHeroName = LocalizationCatalog.tr("model_char_default_new_hero", "New Hero", "Новый герой", lang)
        val root = JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("system", SYSTEM_NAME)
            put("id", character.id)
            put("name", character.name.trim().ifEmpty { defaultHeroName }.take(60))
            put("concept", character.concept.trim().take(80))
            put("background", character.background.trim().take(1000))
            put("ancestryId", character.ancestryId)
            put("halfElfHeritage", character.halfElfHeritage.takeIf { it == "human" || it == "elven" } ?: "human")
            val effectiveSnapshot = when {
                character.useEmbeddedAncestrySnapshot && character.ancestrySnapshot != null ->
                    character.ancestrySnapshot
                includeCoreSnapshots || !AncestrySnapshotHelper.isCoreAncestryId(character.ancestryId) ->
                    AncestrySnapshotHelper.buildFromCatalog(
                        ancestryId = character.ancestryId,
                        includeCore = includeCoreSnapshots
                    ) ?: character.ancestrySnapshot
                else -> character.ancestrySnapshot
            }
            if (effectiveSnapshot != null) {
                put("ancestrySnapshot", AncestrySnapshotHelper.toJsonObject(effectiveSnapshot))
            }
            if (character.useEmbeddedAncestrySnapshot && effectiveSnapshot != null) {
                put("useEmbeddedAncestrySnapshot", true)
            }
            val effectiveTraitSnapshots = TraitSnapshotsHelper.buildForCharacter(
                character = character.copy(
                    ancestrySnapshot = effectiveSnapshot,
                    useEmbeddedAncestrySnapshot = character.useEmbeddedAncestrySnapshot && effectiveSnapshot != null
                ),
                includeCore = includeCoreSnapshots
            )
            if (effectiveTraitSnapshots != null && !effectiveTraitSnapshots.isEmpty) {
                put("traitSnapshots", TraitSnapshotsHelper.toJsonObject(effectiveTraitSnapshots))
            }
            put("rank", SwadeRank.fromId(character.rank).id)
            put("advances", character.advances.coerceIn(0L, 50L))
            put(
                "attributes",
                JSONObject().apply {
                    put("agility", sanitizeDie(character.agilityDie))
                    put("smarts", sanitizeDie(character.smartsDie))
                    put("spirit", sanitizeDie(character.spiritDie))
                    put("strength", sanitizeDie(character.strengthDie))
                    put("vigor", sanitizeDie(character.vigorDie))
                }
            )
            put(
                "skills",
                JSONObject().apply {
                    character.skills.toSortedMap().forEach { (skillId, die) ->
                        put(skillId, sanitizeDie(die))
                    }
                }
            )
            put("hindrances", JSONArray(character.hindrances))
            put("edgeIds", JSONArray(character.edgeIds))
            put("gearIds", JSONArray(character.gearIds))
            if (character.powerIds.isNotEmpty()) {
                put("powerIds", JSONArray(character.powerIds))
            }
            put(
                "hindranceAllocation",
                JSONObject().apply {
                    put("attribute", character.hindrancePtsAttr.coerceIn(0L, 4L))
                    put("skill", character.hindrancePtsSkill.coerceIn(0L, 4L))
                    put("wealth", character.hindrancePtsWealth.coerceIn(0L, 4L))
                }
            )
            put(
                "tracker",
                JSONObject().apply {
                    put("wounds", character.wounds.coerceIn(0L, 5L))
                    put("fatigue", character.fatigue.coerceIn(0L, 3L))
                    put("bennies", character.bennies.coerceIn(0L, 10L))
                    put("shaken", character.shaken)
                    put("distracted", character.distracted)
                    put("vulnerable", character.vulnerable)
                    put("powerPointsUsed", character.powerPointsUsed.coerceIn(-999L, 999L))
                    put("notes", character.notes.take(1000))
                }
            )
            put("isFinalized", character.isFinalized)
            put("handsInitialized", character.handsInitialized)
            character.purseMoney?.let { put("purseMoney", it.coerceAtLeast(0L)) }
            if (character.inventoryContainers.isNotEmpty()) {
                put("inventoryContainers", CharacterJsonSectionCodecs.writeContainers(character.inventoryContainers))
            }
            if (character.inventoryItems.isNotEmpty()) {
                put("inventoryItems", CharacterJsonSectionCodecs.writeInventoryItems(character.inventoryItems))
            }
            if (includePortraitBase64) {
                character.portraitCroppedBase64?.takeIf { it.isNotBlank() }?.let {
                    put("portraitCroppedBase64", it.take(600_000))
                }
                character.portraitFullBase64?.takeIf { it.isNotBlank() }?.let {
                    put("portraitFullBase64", it.take(1_200_000))
                }
            } else {
                character.portraitCroppedPath?.let { java.io.File(it).name }?.takeIf { it.isNotBlank() }?.let {
                    put("portraitCroppedFile", it.take(120))
                }
                character.portraitFullPath?.let { java.io.File(it).name }?.takeIf { it.isNotBlank() }?.let {
                    put("portraitFullFile", it.take(120))
                }
            }
            if (character.advanceHistory.isNotEmpty()) {
                put("advanceHistory", CharacterJsonSectionCodecs.writeAdvanceHistory(character.advanceHistory))
            }
            if (character.rollHistory.isNotEmpty()) {
                put("rollHistory", CharacterJsonSectionCodecs.writeRollHistory(character.rollHistory))
            }
            if (character.allies.isNotEmpty()) {
                put("allies", CharacterJsonAlliesCodec.writeAllies(character.allies, lang))
            }
            character.createdAt?.let { put("createdAt", it) }
            character.updatedAt?.let { put("updatedAt", it) }
            if (!includePortraitBase64) {
                character.folderId?.takeIf { it.isNotBlank() }?.let { put("folderId", it) }
            }
        }
        return if (prettyPrint) root.toString(2) else root.toString()
    }

    fun fromJson(
        rawJson: String,
        lang: AppLanguage = AppLanguageHolder.current,
        preserveUnresolvedCatalogIds: Boolean = false
    ): Result<SwadeCharacter> = fromJsonWithWarnings(
        rawJson = rawJson,
        lang = lang,
        preserveUnresolvedCatalogIds = preserveUnresolvedCatalogIds
    ).map { it.character }

    fun fromJsonWithWarnings(
        rawJson: String,
        lang: AppLanguage = AppLanguageHolder.current,
        preserveUnresolvedCatalogIds: Boolean = false
    ): Result<CharacterImportResult> {
        return try {
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty() || !trimmed.startsWith("{")) {
                val msg = LocalizationCatalog.tr(
                    key = "model_json_err_not_object",
                    defaultEn = "File does not contain a valid character JSON object",
                    legacyRu = "Файл не содержит корректный JSON-объект персонажа",
                    lang = lang
                )
                return Result.failure(IllegalArgumentException(msg))
            }
            if (!SnapshotJsonGuard.checkRawJsonLimits(trimmed)) {
                val msg = LocalizationCatalog.tr(
                    key = "model_json_err_not_object",
                    defaultEn = "File does not contain a valid character JSON object",
                    legacyRu = "Файл не содержит корректный JSON-объект персонажа",
                    lang = lang
                )
                return Result.failure(IllegalArgumentException(msg))
            }
            val root = JSONObject(trimmed)
            val schemaCheck = SchemaVersionHelper.checkAndMigrate(
                root = root,
                kind = JsonSchemaKind.CHARACTER,
                currentVersion = SCHEMA_VERSION,
                lang = lang,
                migrations = MIGRATIONS
            )

            val systemVal = root.safeOptString("system", "")
            if (systemVal.isNotBlank() &&
                !systemVal.equals(SYSTEM_NAME, ignoreCase = true) &&
                !systemVal.equals("Savage Worlds", ignoreCase = true)
            ) {
                val msg = LocalizationCatalog.tr(
                    key = "model_json_err_unsupported_system",
                    defaultEn = "Unsupported game system: %1\$s",
                    legacyRu = "Неподдерживаемая игровая система: %1\$s",
                    lang = lang,
                    systemVal
                )
                return Result.failure(IllegalArgumentException(msg))
            }

            val hasSwadeMarkers = root.has("attributes") ||
                root.has("agilityDie") ||
                root.has("ancestryId") ||
                root.has("skills") ||
                root.has("name")
            if (!hasSwadeMarkers) {
                val msg = LocalizationCatalog.tr(
                    key = "model_json_err_not_swade",
                    defaultEn = "JSON file is not a SWADE character sheet",
                    legacyRu = "JSON-файл не является листом персонажа SWADE",
                    lang = lang
                )
                return Result.failure(IllegalArgumentException(msg))
            }

            val attrObj = root.optJSONObject("attributes")
            val agility = sanitizeDie(attrObj?.optLong("agility", -1L)?.takeIf { it > 0 } ?: root.optLong("agilityDie", 4L))
            val smarts = sanitizeDie(attrObj?.optLong("smarts", -1L)?.takeIf { it > 0 } ?: root.optLong("smartsDie", 4L))
            val spirit = sanitizeDie(attrObj?.optLong("spirit", -1L)?.takeIf { it > 0 } ?: root.optLong("spiritDie", 4L))
            val strength = sanitizeDie(attrObj?.optLong("strength", -1L)?.takeIf { it > 0 } ?: root.optLong("strengthDie", 4L))
            val vigor = sanitizeDie(attrObj?.optLong("vigor", -1L)?.takeIf { it > 0 } ?: root.optLong("vigorDie", 4L))

            val allWarnings = schemaCheck.warnings.toMutableList()
            val rawTraitSnapshotsObj = root.optJSONObject("traitSnapshots")
            val parsedTraitSnapshots = if (rawTraitSnapshotsObj != null) {
                TraitSnapshotsHelper.fromJsonObjectSafe(
                    obj = rawTraitSnapshotsObj,
                    warnings = allWarnings,
                    lang = lang
                )
            } else if (root.has("traitSnapshots") && !root.isNull("traitSnapshots")) {
                allWarnings += LocalizationCatalog.tr(
                    key = "model_trait_snap_invalid",
                    defaultEn = "Embedded custom trait snapshots are malformed and were skipped.",
                    legacyRu = "Встроенные снимки пользовательских черт/навыков/изъянов повреждены и были пропущены.",
                    lang = lang
                )
                null
            } else {
                null
            }
            val snapshotSkillIds = parsedTraitSnapshots?.skills?.mapTo(HashSet()) { it.item.id }.orEmpty()
            val snapshotHindranceIds = parsedTraitSnapshots?.hindrances?.mapTo(HashSet()) { it.item.id }.orEmpty()
            val snapshotEdgeIds = parsedTraitSnapshots?.edges?.mapTo(HashSet()) { it.item.id }.orEmpty()
            val snapshotPowerIds = parsedTraitSnapshots?.powers?.mapTo(HashSet()) { it.item.id }.orEmpty()
            val snapshotGearIds = parsedTraitSnapshots?.gear?.mapTo(HashSet()) { it.item.id }.orEmpty()

            val skillsMap = linkedMapOf<String, Long>()
            val skillsObj = root.optJSONObject("skills")
            if (skillsObj != null) {
                val keys = skillsObj.keys()
                while (keys.hasNext()) {
                    val skillId = keys.next()
                    if (preserveUnresolvedCatalogIds ||
                        SwadeCatalog.skillById(skillId) != null ||
                        SwadeCatalog.isKnownDisabledItemId(skillId) ||
                        skillId in snapshotSkillIds
                    ) {
                        skillsMap[skillId] = sanitizeDie(skillsObj.optLong(skillId, 4L))
                    }
                }
            } else {
                skillsMap.putAll(SwadeCharacter.defaultCoreSkillsMap())
            }

            val hindrances = CharacterJsonSectionCodecs.readStringList(root.optJSONArray("hindrances"))
                .filter { entry ->
                    if (preserveUnresolvedCatalogIds ||
                        SwadeCatalog.hindranceById(entry) != null ||
                        SwadeCatalog.isKnownDisabledItemId(entry) ||
                        entry in snapshotHindranceIds
                    ) return@filter true
                    val parts = entry.split(":")
                    parts.size == 2 &&
                        SwadeCatalog.hindranceById("swade_core:hindrance_${parts[0]}_${parts[1]}") != null
                }
                .take(15)
            val edgeIds = CharacterJsonSectionCodecs.readStringList(root.optJSONArray("edgeIds"))
                .filter {
                    preserveUnresolvedCatalogIds ||
                        SwadeCatalog.edgeById(it) != null ||
                        SwadeCatalog.isKnownDisabledItemId(it) ||
                        it in snapshotEdgeIds
                }
                .take(140)
            val gearIds = CharacterJsonSectionCodecs.readStringList(root.optJSONArray("gearIds"))
                .filter {
                    preserveUnresolvedCatalogIds ||
                        SwadeCatalog.gearById(it) != null ||
                        SwadeCatalog.isKnownDisabledItemId(it) ||
                        it in snapshotGearIds
                }
                .take(60)
            val powerIds = CharacterJsonSectionCodecs.readStringList(root.optJSONArray("powerIds"))
                .filter {
                    preserveUnresolvedCatalogIds ||
                        SwadeCatalog.powerById(it) != null ||
                        SwadeCatalog.isKnownDisabledItemId(it) ||
                        it in snapshotPowerIds
                }
                .distinct()
                .take(80)

            val allocObj = root.optJSONObject("hindranceAllocation")
            val ptsAttr = (allocObj?.optLong("attribute", -1L)?.takeIf { it >= 0 } ?: root.optLong("hindrancePtsAttr", 0L)).coerceIn(0L, 4L)
            val ptsSkill = (allocObj?.optLong("skill", -1L)?.takeIf { it >= 0 } ?: root.optLong("hindrancePtsSkill", 0L)).coerceIn(0L, 4L)
            val ptsWealth = (allocObj?.optLong("wealth", -1L)?.takeIf { it >= 0 } ?: root.optLong("hindrancePtsWealth", 0L)).coerceIn(0L, 4L)

            val trackerObj = root.optJSONObject("tracker")
            val wounds = (trackerObj?.optLong("wounds", -1L)?.takeIf { it >= 0 } ?: root.optLong("wounds", 0L)).coerceIn(0L, 5L)
            val fatigue = (trackerObj?.optLong("fatigue", -1L)?.takeIf { it >= 0 } ?: root.optLong("fatigue", 0L)).coerceIn(0L, 3L)
            val bennies = (trackerObj?.optLong("bennies", -1L)?.takeIf { it >= 0 } ?: root.optLong("bennies", 3L)).coerceIn(0L, 10L)
            val shaken = trackerObj?.optBoolean("shaken", root.optBoolean("shaken", false)) ?: root.optBoolean("shaken", false)
            val distracted = trackerObj?.optBoolean("distracted", root.optBoolean("distracted", false)) ?: root.optBoolean("distracted", false)
            val vulnerable = trackerObj?.optBoolean("vulnerable", root.optBoolean("vulnerable", false)) ?: root.optBoolean("vulnerable", false)
            val rawPpUsed = if (trackerObj != null && trackerObj.has("powerPointsUsed")) {
                trackerObj.optLong("powerPointsUsed", 0L)
            } else {
                root.optLong("powerPointsUsed", 0L)
            }
            val ppUsed = rawPpUsed.coerceIn(-999L, 999L)
            val notes = (trackerObj?.safeOptString("notes", "")?.takeIf { it.isNotEmpty() } ?: root.safeOptString("notes", "")).take(1000)

            val rawAncestry = root.safeOptString("ancestryId", "swade_core:race_human").trim()
            val validAncestry = rawAncestry.ifBlank { "swade_core:race_human" }
            val rawHeritage = root.safeOptString("halfElfHeritage", "human")
            val validHeritage = if (rawHeritage == "elven") "elven" else "human"

            val rawSnapshotObj = root.optJSONObject("ancestrySnapshot")
            val parsedSnapshot = if (rawSnapshotObj != null) {
                AncestrySnapshotHelper.fromJsonObjectSafe(
                    obj = rawSnapshotObj,
                    fallbackAncestryId = validAncestry,
                    warnings = allWarnings,
                    lang = lang
                )
            } else if (root.has("ancestrySnapshot") && !root.isNull("ancestrySnapshot")) {
                allWarnings += LocalizationCatalog.tr(
                    key = "model_ancestry_snap_invalid",
                    defaultEn = "Embedded ancestry snapshot could not be parsed and was skipped.",
                    legacyRu = "Не удалось прочитать встроенный снимок расы; он был пропущен.",
                    lang = lang
                )
                null
            } else {
                null
            }
            val rawUseEmbedded = root.optBoolean("useEmbeddedAncestrySnapshot", false) &&
                parsedSnapshot != null
            val ancestryResolution = AncestrySnapshotHelper.analyzeImport(
                ancestryId = validAncestry,
                snapshot = parsedSnapshot
            )
            if (!preserveUnresolvedCatalogIds &&
                ancestryResolution is AncestryImportResolution.MissingWithoutSnapshot
            ) {
                allWarnings += LocalizationCatalog.tr(
                    key = "model_json_warn_missing_ancestry",
                    defaultEn = "Ancestry \"%1\$s\" is not installed on this device. Its ID was preserved without resetting to Human.",
                    legacyRu = "Раса «%1\$s» не установлена на устройстве. Её ID сохранён без сброса до Человека.",
                    lang = lang,
                    validAncestry.substringAfter(':')
                )
            }

            val advanceHistory = CharacterJsonSectionCodecs.readAdvanceHistory(root.optJSONArray("advanceHistory"))
            val rollHistory = CharacterJsonSectionCodecs.readRollHistory(root.optJSONArray("rollHistory"))
            val allies = CharacterJsonAlliesCodec.readAllies(
                array = root.optJSONArray("allies"),
                preserveUnresolvedCatalogIds = preserveUnresolvedCatalogIds,
                warnings = allWarnings,
                lang = lang
            )
            val parsedName = root.safeOptString("name", "").trim()
                .ifEmpty {
                    LocalizationCatalog.tr(
                        key = "model_char_default_imported_hero",
                        defaultEn = "Imported Hero",
                        legacyRu = "Импортированный герой",
                        lang = lang
                    )
                }.take(60)
            val unifiedResolution = TraitSnapshotsHelper.analyzeCharacterWithAlliesImport(
                heroName = parsedName,
                ancestryId = validAncestry,
                ancestrySnapshot = parsedSnapshot,
                ancestryResolution = ancestryResolution,
                traitSnapshots = parsedTraitSnapshots,
                allies = allies,
                lang = lang
            )
            val rawAdvances = root.optLong("advances", 0L).coerceIn(0L, 100L)
            val advances = if (advanceHistory.isNotEmpty()) advanceHistory.size.toLong() else rawAdvances
            val rawRank = root.safeOptString("rank", "")
            val validRank = when {
                advanceHistory.isNotEmpty() -> SwadeRank.fromAdvances(advanceHistory.size).id
                rawRank.isNotBlank() -> SwadeRank.fromId(rawRank).id
                else -> SwadeRank.fromAdvances(advances.toInt()).id
            }

            val isFinalized = root.optBoolean("isFinalized", false)
            val handsInitialized = root.optBoolean("handsInitialized", false)
            val purseMoney = if (root.has("purseMoney") && !root.isNull("purseMoney")) {
                root.optLong("purseMoney", 0L).coerceAtLeast(0L)
            } else null
            val inventoryContainers = CharacterJsonSectionCodecs.readContainers(root.optJSONArray("inventoryContainers"))
            val inventoryItems = CharacterJsonSectionCodecs.readInventoryItems(
                array = root.optJSONArray("inventoryItems"),
                preserveUnresolvedCatalogIds = preserveUnresolvedCatalogIds,
                snapshotGearIds = snapshotGearIds
            )

            val portraitCroppedFile = root.safeOptString("portraitCroppedFile", "")
                .takeIf { it.isNotBlank() }?.let { java.io.File(it).name }?.takeIf { it.isNotBlank() }
            val portraitFullFile = root.safeOptString("portraitFullFile", "")
                .takeIf { it.isNotBlank() }?.let { java.io.File(it).name }?.takeIf { it.isNotBlank() }
            val portraitCroppedBase64 = root.safeOptString("portraitCroppedBase64", "")
                .takeIf { it.isNotBlank() }?.take(600_000)
            val portraitFullBase64 = root.safeOptString("portraitFullBase64", "")
                .takeIf { it.isNotBlank() }?.take(1_200_000)

            val createdAt = if (root.has("createdAt") && !root.isNull("createdAt")) {
                root.optLong("createdAt", -1L).takeIf { it >= 0L }
            } else null
            val updatedAt = if (root.has("updatedAt") && !root.isNull("updatedAt")) {
                root.optLong("updatedAt", -1L).takeIf { it >= 0L }
            } else null
            val folderId = root.safeOptString("folderId", "").trim().takeIf { it.isNotBlank() }

            Result.success(
                CharacterImportResult(
                    character = SwadeCharacter(
                        id = root.safeOptString("id", ""),
                        name = root.safeOptString("name", "").trim()
                            .ifEmpty {
                                LocalizationCatalog.tr(
                                    key = "model_char_default_imported_hero",
                                    defaultEn = "Imported Hero",
                                    legacyRu = "Импортированный герой",
                                    lang = lang
                                )
                            }.take(60),
                        concept = root.safeOptString("concept", "").trim().take(80),
                        background = root.safeOptString("background", "").trim().take(1000),
                        ancestryId = validAncestry,
                        halfElfHeritage = validHeritage,
                        ancestrySnapshot = parsedSnapshot,
                        useEmbeddedAncestrySnapshot = rawUseEmbedded,
                        traitSnapshots = parsedTraitSnapshots,
                        rank = validRank,
                        advances = advances,
                        agilityDie = agility,
                        smartsDie = smarts,
                        spiritDie = spirit,
                        strengthDie = strength,
                        vigorDie = vigor,
                        skills = skillsMap,
                        hindrances = hindrances,
                        edgeIds = edgeIds,
                        gearIds = gearIds,
                        powerIds = powerIds,
                        hindrancePtsAttr = ptsAttr,
                        hindrancePtsSkill = ptsSkill,
                        hindrancePtsWealth = ptsWealth,
                        wounds = wounds,
                        fatigue = fatigue,
                        bennies = bennies,
                        shaken = shaken,
                        distracted = distracted,
                        vulnerable = vulnerable,
                        powerPointsUsed = ppUsed,
                        notes = notes,
                        isFinalized = isFinalized,
                        purseMoney = purseMoney,
                        inventoryContainers = inventoryContainers,
                        inventoryItems = inventoryItems,
                        handsInitialized = handsInitialized,
                        portraitCroppedPath = portraitCroppedFile,
                        portraitFullPath = portraitFullFile,
                        portraitCroppedBase64 = portraitCroppedBase64,
                        portraitFullBase64 = portraitFullBase64,
                        advanceHistory = advanceHistory,
                        rollHistory = rollHistory,
                        allies = allies,
                        createdAt = createdAt,
                        updatedAt = updatedAt,
                        folderId = folderId
                    ),
                    warnings = allWarnings,
                    schemaVersion = schemaCheck.originalVersion,
                    ancestryResolution = ancestryResolution,
                    importResolution = unifiedResolution
                )
            )
        } catch (e: Exception) {
            val fallback = LocalizationCatalog.tr("model_json_err_invalid_format", "invalid format", "неверный формат", lang)
            val errMsg = LocalizationCatalog.tr(
                key = "model_json_err_read_failed",
                defaultEn = "Failed to read JSON file: %1\$s",
                legacyRu = "Ошибка чтения JSON-файла: %1\$s",
                lang = lang,
                e.localizedMessage ?: fallback
            )
            Result.failure(IllegalArgumentException(errMsg, e))
        }
    }

    fun suggestedFileName(character: SwadeCharacter): String {
        val raw = character.name.trim().ifEmpty { "swade_character" }
        val sanitized = raw
            .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
            .trim('_')
            .take(40)
            .ifEmpty { "swade_character" }
        return "$sanitized.json"
    }

    internal fun sanitizeDiePublic(raw: Long): Long = sanitizeDie(raw)

    private fun sanitizeDie(raw: Long): Long {
        if (raw in VALID_DICE) return raw
        return VALID_DICE.minByOrNull { kotlin.math.abs(it - raw) } ?: 4L
    }
}
