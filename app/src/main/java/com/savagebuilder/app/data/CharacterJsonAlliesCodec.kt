package com.savagebuilder.app.data

import com.savagebuilder.app.data.CharacterJsonSectionCodecs.safeOptString
import com.savagebuilder.app.model.AllyNaturalAttackType
import com.savagebuilder.app.model.AllyNaturalWeapon
import com.savagebuilder.app.model.AncestrySnapshotHelper
import com.savagebuilder.app.model.SwadeAlly
import com.savagebuilder.app.model.SwadeAllyTemplates
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeRank
import com.savagebuilder.app.model.TraitSnapshotsHelper
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal object CharacterJsonAlliesCodec {

    private fun hasAnyNonCoreTrait(char: SwadeCharacter): Boolean {
        if (char.skills.keys.any { it.isNotBlank() && !TraitSnapshotsHelper.isCoreId(it) }) return true
        if (char.hindrances.any { it.isNotBlank() && !TraitSnapshotsHelper.isCoreId(it) }) return true
        if (char.edgeIds.any { it.isNotBlank() && !TraitSnapshotsHelper.isCoreId(it) }) return true
        val anc = SwadeCatalog.effectiveAncestryOrNull(char) ?: return false
        return anc.skillStarts.keys.any { !TraitSnapshotsHelper.isCoreId(it) } ||
            anc.racialHindranceIds.any { !TraitSnapshotsHelper.isCoreId(it) } ||
            anc.racialEdgeIds.any { !TraitSnapshotsHelper.isCoreId(it) }
    }

    fun writeAllies(allies: List<SwadeAlly>, lang: AppLanguage): JSONArray = JSONArray().apply {
        allies.take(SwadeAllyTemplates.MAX_ALLIES).forEach { ally ->
            val char = ally.character.copy(
                allies = emptyList(),
                rollHistory = emptyList(),
                portraitCroppedBase64 = null,
                portraitFullBase64 = null
            )
            val charObj = JSONObject().apply {
                put("id", char.id.ifBlank { UUID.randomUUID().toString() })
                put("name", char.name.trim().take(60))
                put("concept", char.concept.trim().take(80))
                put("background", char.background.trim().take(1000))
                put("ancestryId", char.ancestryId)
                put("halfElfHeritage", char.halfElfHeritage.takeIf { it == "human" || it == "elven" } ?: "human")
                val effectiveSnapshot = when {
                    char.useEmbeddedAncestrySnapshot && char.ancestrySnapshot != null -> char.ancestrySnapshot
                    else -> AncestrySnapshotHelper.buildFromCatalog(
                        ancestryId = char.ancestryId,
                        includeCore = true
                    ) ?: char.ancestrySnapshot?.takeIf { it.ancestry.id == char.ancestryId }
                }
                if (effectiveSnapshot != null) {
                    put("ancestrySnapshot", AncestrySnapshotHelper.toJsonObject(effectiveSnapshot))
                }
                if (char.useEmbeddedAncestrySnapshot && effectiveSnapshot != null) {
                    put("useEmbeddedAncestrySnapshot", true)
                }
                val charWithSnap = char.copy(
                    ancestrySnapshot = effectiveSnapshot,
                    useEmbeddedAncestrySnapshot = char.useEmbeddedAncestrySnapshot && effectiveSnapshot != null
                )
                val effectiveTraitSnapshots = TraitSnapshotsHelper.buildForCharacter(
                    character = charWithSnap,
                    includeCore = true
                )
                if (effectiveTraitSnapshots != null && !effectiveTraitSnapshots.isEmpty) {
                    put("traitSnapshots", TraitSnapshotsHelper.toJsonObject(effectiveTraitSnapshots))
                }
                put("rank", SwadeRank.fromId(char.rank).id)
                put("advances", char.advances.coerceIn(0L, 50L))
                put(
                    "attributes",
                    JSONObject().apply {
                        put("agility", CharacterJsonSerializer.sanitizeDiePublic(char.agilityDie))
                        put("smarts", CharacterJsonSerializer.sanitizeDiePublic(char.smartsDie))
                        put("spirit", CharacterJsonSerializer.sanitizeDiePublic(char.spiritDie))
                        put("strength", CharacterJsonSerializer.sanitizeDiePublic(char.strengthDie))
                        put("vigor", CharacterJsonSerializer.sanitizeDiePublic(char.vigorDie))
                    }
                )
                put(
                    "skills",
                    JSONObject().apply {
                        char.skills.toSortedMap().forEach { (skillId, die) ->
                            put(skillId, CharacterJsonSerializer.sanitizeDiePublic(die))
                        }
                    }
                )
                put("hindrances", JSONArray(char.hindrances))
                put("edgeIds", JSONArray(char.edgeIds))
                put("gearIds", JSONArray(char.gearIds))
                if (char.powerIds.isNotEmpty()) {
                    put("powerIds", JSONArray(char.powerIds))
                }
                put(
                    "tracker",
                    JSONObject().apply {
                        put("wounds", char.wounds.coerceIn(0L, if (ally.isWildCard) 5L else 1L))
                        put("fatigue", char.fatigue.coerceIn(0L, 3L))
                        put("bennies", if (ally.isWildCard) char.bennies.coerceIn(0L, 10L) else 0L)
                        put("shaken", char.shaken)
                        put("distracted", char.distracted)
                        put("vulnerable", char.vulnerable)
                        put("notes", char.notes.take(1000))
                    }
                )
                put("isFinalized", true)
                put("handsInitialized", char.handsInitialized)
                if (char.inventoryContainers.isNotEmpty()) {
                    put("inventoryContainers", CharacterJsonSectionCodecs.writeContainers(char.inventoryContainers))
                }
                if (char.inventoryItems.isNotEmpty()) {
                    put("inventoryItems", CharacterJsonSectionCodecs.writeInventoryItems(char.inventoryItems))
                }
                if (char.advanceHistory.isNotEmpty()) {
                    put("advanceHistory", CharacterJsonSectionCodecs.writeAdvanceHistory(char.advanceHistory))
                }
                char.createdAt?.let { put("createdAt", it) }
                char.updatedAt?.let { put("updatedAt", it) }
            }
            val allyObj = JSONObject().apply {
                put("id", ally.id.ifBlank { UUID.randomUUID().toString() })
                put("isWildCard", ally.isWildCard)
                if (ally.customNaturalWeapons.isNotEmpty()) {
                    put(
                        "customNaturalWeapons",
                        JSONArray().apply {
                            ally.customNaturalWeapons.take(SwadeAllyTemplates.MAX_CUSTOM_NATURAL_WEAPONS).forEach { nw ->
                                put(
                                    JSONObject().apply {
                                        put("id", nw.id.ifBlank { UUID.randomUUID().toString() })
                                        put("name", nw.name.trim().take(60))
                                        put("damage", nw.damage.trim().take(40))
                                        if (nw.notes.isNotBlank()) put("notes", nw.notes.trim().take(160))
                                        if (nw.attackType != AllyNaturalAttackType.MELEE) {
                                            put("attackType", nw.attackType.id)
                                        }
                                        nw.damageAttribute?.let { put("damageAttribute", it.id) }
                                        nw.damageDieSides?.let {
                                            put("damageDieSides", AllyNaturalWeapon.sanitizeDamageDie(it))
                                        }
                                        if (nw.damageFlatBonus != 0) put("damageFlatBonus", nw.damageFlatBonus)
                                    }
                                )
                            }
                        }
                    )
                }
                put("character", charObj)
            }
            put(allyObj)
        }
    }

    fun readAllies(
        array: JSONArray?,
        preserveUnresolvedCatalogIds: Boolean,
        warnings: MutableList<String>,
        lang: AppLanguage
    ): List<SwadeAlly> {
        if (array == null) return emptyList()
        return buildList(minOf(array.length(), SwadeAllyTemplates.MAX_ALLIES)) {
            for (i in 0 until array.length()) {
                if (size >= SwadeAllyTemplates.MAX_ALLIES) break
                val allyObj = array.optJSONObject(i) ?: continue
                val charObj = allyObj.optJSONObject("character") ?: continue
                val allyId = allyObj.safeOptString("id", "").trim().ifBlank { UUID.randomUUID().toString() }
                val isWildCard = allyObj.optBoolean("isWildCard", false)

                val naturalWeapons = buildList {
                    val nwArr = allyObj.optJSONArray("customNaturalWeapons")
                    if (nwArr != null) {
                        for (j in 0 until nwArr.length()) {
                            if (size >= SwadeAllyTemplates.MAX_CUSTOM_NATURAL_WEAPONS) break
                            val nwObj = nwArr.optJSONObject(j) ?: continue
                            val nwName = nwObj.safeOptString("name", "").trim().take(60)
                            val nwDmg = nwObj.safeOptString("damage", "").trim().take(40)
                            if (nwName.isBlank() || nwDmg.isBlank()) continue
                            val attrId = nwObj.safeOptString("damageAttribute", "").trim()
                            val parsedAttr = SwadeAttribute.entries.firstOrNull {
                                it.id.equals(attrId, ignoreCase = true) || it.name.equals(attrId, ignoreCase = true)
                            }
                            val parsedDie = if (nwObj.has("damageDieSides") && !nwObj.isNull("damageDieSides")) {
                                nwObj.optInt("damageDieSides", 6).takeIf { it in AllyNaturalWeapon.AVAILABLE_DAMAGE_DICE }
                            } else {
                                null
                            }
                            add(
                                AllyNaturalWeapon(
                                    id = nwObj.safeOptString("id", "").trim().ifBlank { UUID.randomUUID().toString() },
                                    name = nwName,
                                    damage = nwDmg,
                                    notes = nwObj.safeOptString("notes", "").trim().take(160),
                                    attackType = AllyNaturalAttackType.fromId(nwObj.safeOptString("attackType", "melee")),
                                    damageAttribute = parsedAttr,
                                    damageDieSides = parsedDie,
                                    damageFlatBonus = nwObj.optInt("damageFlatBonus", 0).coerceIn(-20, 99)
                                )
                            )
                        }
                    }
                }

                val parsedChar = runCatching {
                    readAllyCharacter(charObj, isWildCard, preserveUnresolvedCatalogIds, warnings, lang)
                }.getOrNull() ?: continue

                add(
                    SwadeAlly(
                        id = allyId,
                        isWildCard = isWildCard,
                        customNaturalWeapons = naturalWeapons,
                        character = parsedChar
                    )
                )
            }
        }
    }

    private fun readAllyCharacter(
        root: JSONObject,
        isWildCard: Boolean,
        preserveUnresolvedCatalogIds: Boolean,
        warnings: MutableList<String>,
        lang: AppLanguage
    ): SwadeCharacter {
        val attrObj = root.optJSONObject("attributes")
        val agility = CharacterJsonSerializer.sanitizeDiePublic(attrObj?.optLong("agility", 4L) ?: 4L)
        val smarts = CharacterJsonSerializer.sanitizeDiePublic(attrObj?.optLong("smarts", 4L) ?: 4L)
        val spirit = CharacterJsonSerializer.sanitizeDiePublic(attrObj?.optLong("spirit", 4L) ?: 4L)
        val strength = CharacterJsonSerializer.sanitizeDiePublic(attrObj?.optLong("strength", 4L) ?: 4L)
        val vigor = CharacterJsonSerializer.sanitizeDiePublic(attrObj?.optLong("vigor", 4L) ?: 4L)

        val validAncestry = root.safeOptString("ancestryId", "swade_core:race_human").trim()
            .ifBlank { "swade_core:race_human" }
        val validHeritage = if (root.safeOptString("halfElfHeritage", "human") == "elven") "elven" else "human"

        val parsedSnapshot = root.optJSONObject("ancestrySnapshot")?.let {
            AncestrySnapshotHelper.fromJsonObjectSafe(
                obj = it,
                fallbackAncestryId = validAncestry,
                warnings = warnings,
                lang = lang
            )
        }
        val useEmbedded = root.optBoolean("useEmbeddedAncestrySnapshot", false) && parsedSnapshot != null

        val parsedTraitSnapshots = root.optJSONObject("traitSnapshots")?.let {
            TraitSnapshotsHelper.fromJsonObjectSafe(
                obj = it,
                warnings = warnings,
                lang = lang
            )
        }
        val snapSkillIds = parsedTraitSnapshots?.skills?.mapTo(HashSet()) { it.item.id }.orEmpty()
        val snapHindIds = parsedTraitSnapshots?.hindrances?.mapTo(HashSet()) { it.item.id }.orEmpty()
        val snapEdgeIds = parsedTraitSnapshots?.edges?.mapTo(HashSet()) { it.item.id }.orEmpty()
        val snapPowerIds = parsedTraitSnapshots?.powers?.mapTo(HashSet()) { it.item.id }.orEmpty()
        val snapGearIds = parsedTraitSnapshots?.gear?.mapTo(HashSet()) { it.item.id }.orEmpty()

        val skillsMap = linkedMapOf<String, Long>()
        val skillsObj = root.optJSONObject("skills")
        if (skillsObj != null) {
            val keys = skillsObj.keys()
            while (keys.hasNext()) {
                val skillId = keys.next()
                if (preserveUnresolvedCatalogIds ||
                    SwadeCatalog.skillById(skillId) != null ||
                    SwadeCatalog.isKnownDisabledItemId(skillId) ||
                    skillId in snapSkillIds
                ) {
                    skillsMap[skillId] = CharacterJsonSerializer.sanitizeDiePublic(skillsObj.optLong(skillId, 4L))
                }
            }
        } else {
            skillsMap.putAll(SwadeCharacter.defaultCoreSkillsMap())
        }

        val hindrances = CharacterJsonSectionCodecs.readStringList(root.optJSONArray("hindrances"))
            .filter { entry ->
                preserveUnresolvedCatalogIds ||
                    SwadeCatalog.hindranceById(entry) != null ||
                    SwadeCatalog.isKnownDisabledItemId(entry) ||
                    entry in snapHindIds
            }
            .take(15)
        val edgeIds = CharacterJsonSectionCodecs.readStringList(root.optJSONArray("edgeIds"))
            .filter {
                preserveUnresolvedCatalogIds ||
                    SwadeCatalog.edgeById(it) != null ||
                    SwadeCatalog.isKnownDisabledItemId(it) ||
                    it in snapEdgeIds
            }
            .take(140)
        val gearIds = CharacterJsonSectionCodecs.readStringList(root.optJSONArray("gearIds"))
            .filter {
                preserveUnresolvedCatalogIds ||
                    SwadeCatalog.gearById(it) != null ||
                    SwadeCatalog.isKnownDisabledItemId(it) ||
                    it in snapGearIds
            }
            .take(60)
        val powerIds = CharacterJsonSectionCodecs.readStringList(root.optJSONArray("powerIds"))
            .filter {
                preserveUnresolvedCatalogIds ||
                    SwadeCatalog.powerById(it) != null ||
                    SwadeCatalog.isKnownDisabledItemId(it) ||
                    it in snapPowerIds
            }
            .distinct()
            .take(80)

        val trackerObj = root.optJSONObject("tracker")
        val maxWounds = if (isWildCard) 5L else 1L
        val wounds = (trackerObj?.optLong("wounds", 0L) ?: 0L).coerceIn(0L, maxWounds)
        val fatigue = (trackerObj?.optLong("fatigue", 0L) ?: 0L).coerceIn(0L, 3L)
        val hasExplicitBennies = trackerObj != null && trackerObj.has("bennies") && !trackerObj.isNull("bennies")
        val shaken = trackerObj?.optBoolean("shaken", false) ?: false
        val distracted = trackerObj?.optBoolean("distracted", false) ?: false
        val vulnerable = trackerObj?.optBoolean("vulnerable", false) ?: false
        val notes = (trackerObj?.safeOptString("notes", "") ?: "").take(1000)

        val advanceHistory = CharacterJsonSectionCodecs.readAdvanceHistory(root.optJSONArray("advanceHistory"))
        val rawAdvances = root.optLong("advances", 0L).coerceIn(0L, 50L)
        val advances = if (advanceHistory.isNotEmpty()) advanceHistory.size.toLong() else rawAdvances
        val rawRank = root.safeOptString("rank", "")
        val validRank = when {
            advanceHistory.isNotEmpty() -> SwadeRank.fromAdvances(advanceHistory.size).id
            rawRank.isNotBlank() -> SwadeRank.fromId(rawRank).id
            else -> SwadeRank.fromAdvances(advances.toInt()).id
        }

        val inventoryContainers = CharacterJsonSectionCodecs.readContainers(root.optJSONArray("inventoryContainers"))
        val inventoryItems = CharacterJsonSectionCodecs.readInventoryItems(
            array = root.optJSONArray("inventoryItems"),
            preserveUnresolvedCatalogIds = preserveUnresolvedCatalogIds,
            snapshotGearIds = snapGearIds
        )
        val defaultAllyName = LocalizationCatalog.tr("model_ally_default_name", "Ally", "Союзник", lang)

        val baseChar = SwadeCharacter(
            id = root.safeOptString("id", "").trim().ifBlank { UUID.randomUUID().toString() },
            name = root.safeOptString("name", "").trim().ifEmpty { defaultAllyName }.take(60),
            concept = root.safeOptString("concept", "").trim().take(80),
            background = root.safeOptString("background", "").trim().take(1000),
            ancestryId = validAncestry,
            halfElfHeritage = validHeritage,
            ancestrySnapshot = parsedSnapshot,
            useEmbeddedAncestrySnapshot = useEmbedded,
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
            wounds = wounds,
            fatigue = fatigue,
            bennies = 0L,
            shaken = shaken,
            distracted = distracted,
            vulnerable = vulnerable,
            notes = notes,
            isFinalized = true,
            purseMoney = 0L,
            inventoryContainers = inventoryContainers,
            inventoryItems = inventoryItems,
            handsInitialized = root.optBoolean("handsInitialized", false),
            advanceHistory = advanceHistory,
            rollHistory = emptyList(),
            allies = emptyList(),
            createdAt = if (root.has("createdAt") && !root.isNull("createdAt")) root.optLong("createdAt", -1L).takeIf { it >= 0L } else null,
            updatedAt = if (root.has("updatedAt") && !root.isNull("updatedAt")) root.optLong("updatedAt", -1L).takeIf { it >= 0L } else null
        )
        val derived = SwadeCalculator.calculateDerivedStats(baseChar, isWildCard)
        val bennies = when {
            !isWildCard -> 0L
            hasExplicitBennies -> trackerObj!!.optLong("bennies", derived.maxBennies.toLong()).coerceIn(0L, 10L)
            else -> derived.maxBennies.toLong().coerceIn(0L, 10L)
        }
        val clampedWounds = baseChar.wounds.coerceIn(0L, derived.maxWounds.toLong())
        return baseChar.copy(wounds = clampedWounds, bennies = bennies)
    }
}
