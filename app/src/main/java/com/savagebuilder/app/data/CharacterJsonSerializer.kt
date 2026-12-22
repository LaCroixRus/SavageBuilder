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
        prettyPrint: Boolean = includePortraitBase64
    ): String {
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
                !AncestrySnapshotHelper.isCoreAncestryId(character.ancestryId) ->
                    AncestrySnapshotHelper.buildFromCatalog(character.ancestryId)
                        ?: character.ancestrySnapshot
                else -> character.ancestrySnapshot?.takeIf {
                    !AncestrySnapshotHelper.isCoreAncestryId(it.ancestry.id)
                }
            }
            if (effectiveSnapshot != null) {
                put("ancestrySnapshot", AncestrySnapshotHelper.toJsonObject(effectiveSnapshot))
            }
            if (character.useEmbeddedAncestrySnapshot && effectiveSnapshot != null) {
                put("useEmbeddedAncestrySnapshot", true)
            }
            val effectiveTraitSnapshots = TraitSnapshotsHelper.buildForCharacter(character)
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
                put(
                    "inventoryContainers",
                    JSONArray().apply {
                        character.inventoryContainers.forEach { container ->
                            put(
                                JSONObject().apply {
                                    put("id", container.id)
                                    put("name", container.name.trim().take(40))
                                    put("isSystem", container.isSystem)
                                    put("placement", container.placement.name)
                                }
                            )
                        }
                    }
                )
            }
            if (character.inventoryItems.isNotEmpty()) {
                put(
                    "inventoryItems",
                    JSONArray().apply {
                        character.inventoryItems.forEach { entry ->
                            put(
                                JSONObject().apply {
                                    put("uid", entry.uid)
                                    entry.catalogGearId?.let { put("catalogGearId", it) }
                                    put("customName", entry.customName.take(80))
                                    put("category", entry.category.name)
                                    put("quantity", entry.quantity.coerceIn(1, 9999))
                                    put("unitCost", entry.unitCost.coerceAtLeast(0))
                                    put("unitWeightKg", entry.unitWeightKg.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0)
                                    put("containerId", entry.containerId)
                                    put("parryBonus", entry.parryBonus)
                                    put("armorBonus", entry.armorBonus)
                                    put("isAmmoNormalized", entry.isAmmoNormalized)
                                    entry.loadedAmmo?.let { put("loadedAmmo", it.coerceAtLeast(0)) }
                                    if (entry.handState != EquippedHandState.ON_BELT) {
                                        put("handState", entry.handState.id)
                                    }
                                    entry.overrides?.takeIf { !it.isEmpty }?.let { ov ->
                                        put("overrides", writeItemOverrides(ov))
                                    }
                                    if (entry.upgrades.isNotEmpty()) {
                                        put("upgrades", writeItemUpgrades(entry.upgrades))
                                    }
                                }
                            )
                        }
                    }
                )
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
                put("advanceHistory", writeAdvanceHistory(character.advanceHistory))
            }
            if (character.rollHistory.isNotEmpty()) {
                put("rollHistory", writeRollHistory(character.rollHistory))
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

            val hindrances = readStringList(root.optJSONArray("hindrances"))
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
            val edgeIds = readStringList(root.optJSONArray("edgeIds"))
                .filter {
                    preserveUnresolvedCatalogIds ||
                        SwadeCatalog.edgeById(it) != null ||
                        SwadeCatalog.isKnownDisabledItemId(it) ||
                        it in snapshotEdgeIds
                }
                .take(140)
            val gearIds = readStringList(root.optJSONArray("gearIds"))
                .filter {
                    preserveUnresolvedCatalogIds ||
                        SwadeCatalog.gearById(it) != null ||
                        SwadeCatalog.isKnownDisabledItemId(it)
                }
                .take(60)
            val powerIds = readStringList(root.optJSONArray("powerIds"))
                .filter {
                    preserveUnresolvedCatalogIds ||
                        SwadeCatalog.powerById(it) != null ||
                        SwadeCatalog.isKnownDisabledItemId(it)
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
            val unifiedResolution = TraitSnapshotsHelper.analyzeImport(
                ancestryId = validAncestry,
                ancestrySnapshot = parsedSnapshot,
                ancestryResolution = ancestryResolution,
                traitSnapshots = parsedTraitSnapshots,
                lang = lang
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

            val advanceHistory = readAdvanceHistory(root.optJSONArray("advanceHistory"))
            val rollHistory = readRollHistory(root.optJSONArray("rollHistory"))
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
            val inventoryContainers = readContainers(root.optJSONArray("inventoryContainers"))
            val inventoryItems = readInventoryItems(
                array = root.optJSONArray("inventoryItems"),
                preserveUnresolvedCatalogIds = preserveUnresolvedCatalogIds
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

    private fun sanitizeDie(raw: Long): Long {
        if (raw in VALID_DICE) return raw
        return VALID_DICE.minByOrNull { kotlin.math.abs(it - raw) } ?: 4L
    }

    private fun JSONObject.safeOptString(key: String, fallback: String = ""): String =
        if (has(key) && !isNull(key)) optString(key, fallback) else fallback

    private fun readStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                if (array.isNull(i)) continue
                val item = array.optString(i, "")
                if (item.isNotBlank()) add(item)
            }
        }
    }

    private fun readContainers(array: JSONArray?): List<InventoryContainer> {
        if (array == null) return emptyList()
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.safeOptString("id", "").trim()
                val name = obj.safeOptString("name", "").trim().take(40)
                if (id.isNotBlank() && name.isNotBlank()) {
                    val rawPlacement = obj.safeOptString("placement", "")
                    val placement = runCatching { ContainerPlacement.valueOf(rawPlacement) }
                        .getOrElse { InventoryContainer.inferDefaultPlacement(id, name) }
                    add(
                        InventoryContainer(
                            id = id,
                            name = name,
                            isSystem = obj.optBoolean("isSystem", false),
                            placement = placement
                        )
                    )
                }
            }
        }
    }

    private fun readInventoryItems(
        array: JSONArray?,
        preserveUnresolvedCatalogIds: Boolean = false
    ): List<InventoryEntry> {
        if (array == null) return emptyList()
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val uid = obj.safeOptString("uid", "").ifBlank { "item_$i" }
                val catalogGearId = obj.safeOptString("catalogGearId", "")
                    .takeIf {
                        it.isNotBlank() && (
                            preserveUnresolvedCatalogIds ||
                                SwadeCatalog.gearById(it) != null ||
                                SwadeCatalog.isKnownDisabledItemId(it)
                            )
                    }
                val customName = obj.safeOptString("customName", "").trim().take(80)
                if (catalogGearId == null && customName.isBlank()) continue
                val catName = obj.safeOptString("category", GearCategory.MISC.name)
                val category = runCatching { GearCategory.valueOf(catName) }.getOrDefault(GearCategory.MISC)
                add(
                    InventoryEntry(
                        uid = uid,
                        catalogGearId = catalogGearId,
                        customName = customName,
                        category = category,
                        quantity = obj.optInt("quantity", 1).coerceIn(1, 9999),
                        unitCost = obj.optInt("unitCost", 0).coerceAtLeast(0),
                        unitWeightKg = obj.optDouble("unitWeightKg", 0.0)
                            .takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0,
                        containerId = obj.safeOptString("containerId", "worn").ifBlank { "worn" },
                        parryBonus = obj.optInt("parryBonus", 0),
                        armorBonus = obj.optInt("armorBonus", 0),
                        isAmmoNormalized = obj.optBoolean("isAmmoNormalized", false),
                        loadedAmmo = if (obj.has("loadedAmmo") && !obj.isNull("loadedAmmo")) {
                            obj.optInt("loadedAmmo", 0).coerceAtLeast(0)
                        } else null,
                        handState = EquippedHandState.fromId(obj.safeOptString("handState", "")),
                        overrides = readItemOverrides(obj.optJSONObject("overrides")),
                        upgrades = readItemUpgrades(obj.optJSONArray("upgrades"))
                    )
                )
            }
        }
    }

    private fun writeItemOverrides(ov: ItemCustomOverrides): JSONObject = JSONObject().apply {
        ov.displayNameOverride?.takeIf { it.isNotBlank() }?.let { put("displayNameOverride", it.take(80)) }
        ov.customNotes?.takeIf { it.isNotBlank() }?.let { put("customNotes", it.take(400)) }
        ov.damageOverride?.takeIf { it.isNotBlank() }?.let { put("damageOverride", it.take(40)) }
        ov.rangeOverride?.takeIf { it.isNotBlank() }?.let { put("rangeOverride", it.take(30)) }
        ov.apOverride?.let { put("apOverride", it) }
        ov.rofOverride?.let { put("rofOverride", it) }
        ov.shotsOverride?.let { put("shotsOverride", it) }
        ov.minStrOverride?.takeIf { it.isNotBlank() }?.let { put("minStrOverride", it.take(12)) }
        ov.handednessOverride?.let { put("handednessOverride", it.id) }
        if (ov.attackSkillOverride != WeaponAttackSkillOverride.AUTO) {
            put("attackSkillOverride", ov.attackSkillOverride.id)
        }
        ov.coverageOverrideRu?.takeIf { it.isNotBlank() }?.let { put("coverageOverrideRu", it.take(60)) }
        ov.coverageOverrideEn?.takeIf { it.isNotBlank() }?.let { put("coverageOverrideEn", it.take(60)) }
        ov.armorOverride?.let { put("armorOverride", it) }
        ov.parryOverride?.let { put("parryOverride", it) }
        ov.costOverride?.let { put("costOverride", it) }
        ov.weightOverrideKg?.let { put("weightOverrideKg", it) }
        if (ov.isTrademarkWeapon) {
            put("isTrademarkWeapon", true)
        }
    }

    private fun readItemOverrides(obj: JSONObject?): ItemCustomOverrides? {
        if (obj == null) return null
        fun optStr(key: String): String? =
            obj.safeOptString(key, "").trim().takeIf { it.isNotBlank() }
        fun optNullableInt(key: String): Int? =
            if (obj.has(key) && !obj.isNull(key)) obj.optInt(key) else null
        fun optNullableDouble(key: String): Double? =
            if (obj.has(key) && !obj.isNull(key)) {
                obj.optDouble(key).takeIf { it.isFinite() && it >= 0.0 }
            } else null

        val ov = ItemCustomOverrides(
            displayNameOverride = optStr("displayNameOverride")?.take(80),
            customNotes = optStr("customNotes")?.take(400),
            damageOverride = optStr("damageOverride")?.take(40),
            rangeOverride = optStr("rangeOverride")?.take(30),
            apOverride = optNullableInt("apOverride"),
            rofOverride = optNullableInt("rofOverride"),
            shotsOverride = optNullableInt("shotsOverride"),
            minStrOverride = optStr("minStrOverride")?.take(12),
            handednessOverride = GearHandedness.fromId(optStr("handednessOverride")),
            attackSkillOverride = WeaponAttackSkillOverride.fromId(optStr("attackSkillOverride")),
            coverageOverrideRu = optStr("coverageOverrideRu")?.take(60),
            coverageOverrideEn = optStr("coverageOverrideEn")?.take(60),
            armorOverride = optNullableInt("armorOverride"),
            parryOverride = optNullableInt("parryOverride"),
            costOverride = optNullableInt("costOverride"),
            weightOverrideKg = optNullableDouble("weightOverrideKg"),
            isTrademarkWeapon = obj.optBoolean("isTrademarkWeapon", false)
        )
        return ov.takeIf { !it.isEmpty }
    }

    private fun writeItemUpgrades(upgrades: List<GearUpgradeModifier>): JSONArray = JSONArray().apply {
        upgrades.take(32).forEach { up ->
            put(
                JSONObject().apply {
                    put("id", up.id)
                    if (up.label.isNotBlank()) put("label", up.label.take(60))
                    put("kind", up.kind.id)
                    put("value", up.value)
                    put("dieCount", up.dieCount)
                    put("dieSides", up.dieSides)
                    if (up.damageType != DamageElementType.NONE) put("damageType", up.damageType.id)
                    if (up.customDamageType.isNotBlank()) put("customDamageType", up.customDamageType.take(32))
                    put("enabled", up.enabled)
                }
            )
        }
    }

    private fun readItemUpgrades(array: JSONArray?): List<GearUpgradeModifier> {
        if (array == null) return emptyList()
        return buildList {
            val limit = minOf(array.length(), 32)
            for (i in 0 until limit) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.safeOptString("id", "").ifBlank { "upg_$i" }
                add(
                    GearUpgradeModifier(
                        id = id,
                        label = obj.safeOptString("label", "").trim().take(60),
                        kind = GearUpgradeKind.fromId(obj.safeOptString("kind", "")),
                        value = obj.optInt("value", 1).coerceIn(-50, 50),
                        dieCount = obj.optInt("dieCount", 1).coerceIn(1, 6),
                        dieSides = obj.optInt("dieSides", 6).coerceIn(4, 20),
                        damageType = DamageElementType.fromId(obj.safeOptString("damageType", "")),
                        customDamageType = obj.safeOptString("customDamageType", "").trim().take(32),
                        enabled = obj.optBoolean("enabled", true)
                    )
                )
            }
        }
    }

    private fun writeAdvanceHistory(history: List<AdvanceRecord>): JSONArray {
        return JSONArray().apply {
            history.forEach { rec ->
                put(
                    JSONObject().apply {
                        put("stepIndex", rec.stepIndex)
                        put("status", rec.status.name)
                        rec.rewardType?.let { put("rewardType", it.name) }
                        rec.edgeId?.let { put("edgeId", it) }
                        rec.unlockedArcaneSkillId?.let { put("unlockedArcaneSkillId", it) }
                        rec.attribute?.let { put("attribute", it.id) }
                        rec.prevAttributeDie?.let { put("prevAttributeDie", it) }
                        rec.newAttributeDie?.let { put("newAttributeDie", it) }
                        if (rec.skillChanges.isNotEmpty()) {
                            put(
                                "skillChanges",
                                JSONArray().apply {
                                    rec.skillChanges.forEach { ch ->
                                        put(
                                            JSONObject().apply {
                                                put("skillId", ch.skillId)
                                                put("prevDie", ch.prevDie)
                                                put("newDie", ch.newDie)
                                            }
                                        )
                                    }
                                }
                            )
                        }
                        rec.removedHindranceId?.let { put("removedHindranceId", it) }
                        rec.reducedToHindranceId?.let { put("reducedToHindranceId", it) }
                        rec.removedHindranceIndex?.let { put("removedHindranceIndex", it) }
                        rec.pairedStepIndex?.let { put("pairedStepIndex", it) }
                    }
                )
            }
        }
    }

    private fun readAdvanceHistory(array: JSONArray?): List<AdvanceRecord> {
        if (array == null) return emptyList()
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val stepIndex = obj.optInt("stepIndex", i + 1).coerceAtLeast(1)
                val status = runCatching {
                    AdvanceSlotStatus.valueOf(obj.safeOptString("status", AdvanceSlotStatus.DEFERRED.name))
                }.getOrDefault(AdvanceSlotStatus.DEFERRED)
                val rewardType = obj.safeOptString("rewardType", "")
                    .takeIf { it.isNotBlank() }
                    ?.let { raw -> runCatching { AdvanceRewardType.valueOf(raw) }.getOrNull() }
                val edgeId = obj.safeOptString("edgeId", "").takeIf { it.isNotBlank() }
                val unlockedArcaneSkillId = obj.safeOptString("unlockedArcaneSkillId", "").takeIf { it.isNotBlank() }
                val attribute = obj.safeOptString("attribute", "")
                    .takeIf { it.isNotBlank() }
                    ?.let { SwadeAttribute.fromId(it) }
                val prevAttributeDie = if (obj.has("prevAttributeDie") && !obj.isNull("prevAttributeDie")) {
                    obj.optInt("prevAttributeDie", 4)
                } else null
                val newAttributeDie = if (obj.has("newAttributeDie") && !obj.isNull("newAttributeDie")) {
                    obj.optInt("newAttributeDie", 6)
                } else null
                val skillChangesArray = obj.optJSONArray("skillChanges")
                val skillChanges = if (skillChangesArray == null) emptyList() else buildList {
                    for (j in 0 until skillChangesArray.length()) {
                        val chObj = skillChangesArray.optJSONObject(j) ?: continue
                        val sId = chObj.safeOptString("skillId", "").takeIf { it.isNotBlank() } ?: continue
                        add(
                            AdvanceSkillChange(
                                skillId = sId,
                                prevDie = chObj.optInt("prevDie", 0),
                                newDie = chObj.optInt("newDie", 4)
                            )
                        )
                    }
                }
                val removedHindranceId = obj.safeOptString("removedHindranceId", "").takeIf { it.isNotBlank() }
                val reducedToHindranceId = obj.safeOptString("reducedToHindranceId", "").takeIf { it.isNotBlank() }
                val removedHindranceIndex = if (obj.has("removedHindranceIndex") && !obj.isNull("removedHindranceIndex")) {
                    obj.optInt("removedHindranceIndex", 0).coerceAtLeast(0)
                } else null
                val pairedStepIndex = if (obj.has("pairedStepIndex") && !obj.isNull("pairedStepIndex")) {
                    obj.optInt("pairedStepIndex", 0).takeIf { it >= 1 }
                } else null

                add(
                    AdvanceRecord(
                        stepIndex = stepIndex,
                        status = status,
                        rewardType = rewardType,
                        edgeId = edgeId,
                        unlockedArcaneSkillId = unlockedArcaneSkillId,
                        attribute = attribute,
                        prevAttributeDie = prevAttributeDie,
                        newAttributeDie = newAttributeDie,
                        skillChanges = skillChanges,
                        removedHindranceId = removedHindranceId,
                        reducedToHindranceId = reducedToHindranceId,
                        removedHindranceIndex = removedHindranceIndex,
                        pairedStepIndex = pairedStepIndex
                    )
                )
            }
        }.sortedBy { it.stepIndex }
    }

    private fun writeRollHistory(history: List<RollHistoryEntry>): JSONArray {
        return JSONArray().apply {
            history.take(RollHistoryEntry.MAX_HISTORY_SIZE).forEach { entry ->
                put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("timestampMs", entry.timestampMs)
                        put("kind", entry.kind.name)
                        put("label", entry.label.take(120))
                        put("traitDieSides", entry.traitDieSides)
                        put("traitRolls", JSONArray(entry.traitRolls))
                        if (entry.wildRolls.isNotEmpty()) {
                            put("wildRolls", JSONArray(entry.wildRolls))
                        }
                        put("modifier", entry.modifier)
                        put("traitTotal", entry.traitTotal)
                        put("wildTotal", entry.wildTotal)
                        put("finalResult", entry.finalResult)
                        put("isCriticalFailure", entry.isCriticalFailure)
                        put("raises", entry.raises)
                        entry.detailText?.takeIf { it.isNotBlank() }?.let { put("detailText", it.take(280)) }
                        entry.modifierBreakdown?.takeIf { it.isNotBlank() }?.let { put("modifierBreakdown", it.take(200)) }
                        entry.magazineWarning?.takeIf { it.isNotBlank() }?.let { put("magazineWarning", it.take(160)) }
                        if (entry.isMagazineEmptyWarning) put("isMagazineEmptyWarning", true)
                        entry.dualHandRolls?.takeIf { it.isNotEmpty() }?.let { hands ->
                            put("dualHandRolls", JSONArray().apply {
                                hands.forEach { hand ->
                                    put(JSONObject().apply {
                                        put("handLabel", hand.handLabel.take(40))
                                        put("weaponName", hand.weaponName.take(80))
                                        put("dieSides", hand.dieSides)
                                        put("traitRolls", JSONArray(hand.traitRolls))
                                        if (hand.wildRolls.isNotEmpty()) {
                                            put("wildRolls", JSONArray(hand.wildRolls))
                                        }
                                        put("modifier", hand.modifier)
                                        put("traitTotal", hand.traitTotal)
                                        put("wildTotal", hand.wildTotal)
                                        put("finalResult", hand.finalResult)
                                        put("isCriticalFailure", hand.isCriticalFailure)
                                        put("raises", hand.raises)
                                        hand.modifierBreakdown?.takeIf { it.isNotBlank() }?.let { put("modifierBreakdown", it.take(180)) }
                                        hand.detailText?.takeIf { it.isNotBlank() }?.let { put("detailText", it.take(180)) }
                                        hand.magazineWarning?.takeIf { it.isNotBlank() }?.let { put("magazineWarning", it.take(140)) }
                                        if (hand.isMagazineEmptyWarning) put("isMagazineEmptyWarning", true)
                                    })
                                }
                            })
                        }
                    }
                )
            }
        }
    }

    private fun readRollHistory(array: JSONArray?): List<RollHistoryEntry> {
        if (array == null) return emptyList()
        return buildList(minOf(array.length(), RollHistoryEntry.MAX_HISTORY_SIZE)) {
            for (i in 0 until array.length()) {
                if (size >= RollHistoryEntry.MAX_HISTORY_SIZE) break
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.safeOptString("id", "").ifBlank { "roll_$i" }
                val label = obj.safeOptString("label", "").trim().take(120)
                if (label.isBlank()) continue
                val rawKind = obj.safeOptString("kind", RollKind.TRAIT.name)
                val kind = runCatching { RollKind.valueOf(rawKind) }.getOrDefault(RollKind.TRAIT)
                val traitRolls = readIntList(obj.optJSONArray("traitRolls"))
                val wildRolls = readIntList(obj.optJSONArray("wildRolls"))
                val dualHandArray = obj.optJSONArray("dualHandRolls")
                val dualHandRolls = if (dualHandArray != null && dualHandArray.length() > 0) {
                    buildList(minOf(dualHandArray.length(), 4)) {
                        for (h in 0 until dualHandArray.length()) {
                            val handObj = dualHandArray.optJSONObject(h) ?: continue
                            val handLabel = handObj.safeOptString("handLabel", "").trim().take(40)
                            val weaponName = handObj.safeOptString("weaponName", "").trim().take(80)
                            if (weaponName.isBlank()) continue
                            add(
                                DualHandRollSummary(
                                    handLabel = handLabel,
                                    weaponName = weaponName,
                                    dieSides = handObj.optInt("dieSides", 4).coerceIn(4, 20),
                                    traitRolls = readIntList(handObj.optJSONArray("traitRolls")),
                                    wildRolls = readIntList(handObj.optJSONArray("wildRolls")),
                                    modifier = handObj.optInt("modifier", 0).coerceIn(-99, 99),
                                    traitTotal = handObj.optInt("traitTotal", 0),
                                    wildTotal = handObj.optInt("wildTotal", 0),
                                    finalResult = handObj.optInt("finalResult", 0),
                                    isCriticalFailure = handObj.optBoolean("isCriticalFailure", false),
                                    raises = handObj.optInt("raises", 0).coerceAtLeast(0),
                                    modifierBreakdown = handObj.safeOptString("modifierBreakdown", "").trim().take(180).ifBlank { null },
                                    detailText = handObj.safeOptString("detailText", "").trim().take(180).ifBlank { null },
                                    magazineWarning = handObj.safeOptString("magazineWarning", "").trim().take(140).ifBlank { null },
                                    isMagazineEmptyWarning = handObj.optBoolean("isMagazineEmptyWarning", false)
                                )
                            )
                        }
                    }.takeIf { it.isNotEmpty() }
                } else {
                    null
                }
                add(
                    RollHistoryEntry(
                        id = id,
                        timestampMs = obj.optLong("timestampMs", 0L).coerceAtLeast(0L),
                        kind = kind,
                        label = label,
                        traitDieSides = obj.optInt("traitDieSides", 4).coerceIn(4, 20),
                        traitRolls = traitRolls,
                        wildRolls = wildRolls,
                        modifier = obj.optInt("modifier", 0).coerceIn(-99, 99),
                        traitTotal = obj.optInt("traitTotal", 0),
                        wildTotal = obj.optInt("wildTotal", 0),
                        finalResult = obj.optInt("finalResult", 0),
                        isCriticalFailure = obj.optBoolean("isCriticalFailure", false),
                        raises = obj.optInt("raises", 0).coerceAtLeast(0),
                        detailText = obj.safeOptString("detailText", "").trim().take(280).ifBlank { null },
                        modifierBreakdown = obj.safeOptString("modifierBreakdown", "").trim().take(200).ifBlank { null },
                        magazineWarning = obj.safeOptString("magazineWarning", "").trim().take(160).ifBlank { null },
                        isMagazineEmptyWarning = obj.optBoolean("isMagazineEmptyWarning", false),
                        dualHandRolls = dualHandRolls
                    )
                )
            }
        }
    }

    private fun readIntList(array: JSONArray?): List<Int> {
        if (array == null) return emptyList()
        return buildList(minOf(array.length(), 32)) {
            for (i in 0 until array.length()) {
                if (size >= 32) break
                if (array.isNull(i)) continue
                add(array.optInt(i, 0))
            }
        }
    }
}
