package com.savagebuilder.app.data

import com.savagebuilder.app.model.AdvanceRecord
import com.savagebuilder.app.model.AdvanceRewardType
import com.savagebuilder.app.model.AdvanceSkillChange
import com.savagebuilder.app.model.AdvanceSlotStatus
import com.savagebuilder.app.model.AmmoModifiers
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
import com.savagebuilder.app.model.LoadedAmmoSnapshot
import com.savagebuilder.app.model.RollHistoryEntry
import com.savagebuilder.app.model.RollKind
import com.savagebuilder.app.model.ShotgunProfileMode
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.WeaponAttackSkillOverride
import org.json.JSONArray
import org.json.JSONObject

internal object CharacterJsonSectionCodecs {

    fun JSONObject.safeOptString(key: String, fallback: String = ""): String =
        if (has(key) && !isNull(key)) optString(key, fallback) else fallback

    fun readStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                if (array.isNull(i)) continue
                val item = array.optString(i, "")
                if (item.isNotBlank()) add(item)
            }
        }
    }

    fun writeContainers(containers: List<InventoryContainer>): JSONArray = JSONArray().apply {
        containers.forEach { container ->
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

    fun readContainers(array: JSONArray?): List<InventoryContainer> {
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

    fun writeInventoryItems(items: List<InventoryEntry>): JSONArray = JSONArray().apply {
        items.forEach { entry ->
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
                    entry.loadedAmmoTypeId?.takeIf { it.isNotBlank() }?.let { put("loadedAmmoTypeId", it) }
                    entry.loadedAmmoSnapshot?.let { snap ->
                        put("loadedAmmoSnapshot", writeLoadedAmmoSnapshot(snap))
                    }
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

    fun readInventoryItems(
        array: JSONArray?,
        preserveUnresolvedCatalogIds: Boolean = false,
        snapshotGearIds: Set<String> = emptySet()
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
                                SwadeCatalog.isKnownDisabledItemId(it) ||
                                it in snapshotGearIds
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
                        loadedAmmoTypeId = obj.safeOptString("loadedAmmoTypeId", "").takeIf { it.isNotBlank() },
                        loadedAmmoSnapshot = readLoadedAmmoSnapshot(obj.optJSONObject("loadedAmmoSnapshot")),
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
        ov.ammoGearIdsOverride?.let { ids ->
            put("ammoGearIdsOverride", JSONArray().apply {
                ids.take(24).forEach { id -> if (id.isNotBlank()) put(id.take(120)) }
            })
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
            isTrademarkWeapon = obj.optBoolean("isTrademarkWeapon", false),
            ammoGearIdsOverride = if (obj.has("ammoGearIdsOverride") && !obj.isNull("ammoGearIdsOverride")) {
                val arr = obj.optJSONArray("ammoGearIdsOverride")
                if (arr != null) {
                    buildList {
                        for (j in 0 until minOf(arr.length(), 24)) {
                            val s = arr.optString(j, "").trim().take(120)
                            if (s.isNotBlank() && s !in this) add(s)
                        }
                    }
                } else null
            } else null
        )
        return ov.takeIf { !it.isEmpty }
    }

    private fun writeLoadedAmmoSnapshot(snap: LoadedAmmoSnapshot): JSONObject = JSONObject().apply {
        put("catalogGearId", snap.catalogGearId.take(120))
        put("variantKey", snap.variantKey.take(260))
        put("displayName", snap.displayName.take(80))
        if (!snap.modifiers.isEmpty) {
            put("modifiers", JSONObject().apply {
                val m = snap.modifiers
                if (m.apBonus != 0) put("apBonus", m.apBonus)
                if (m.flatDamage != 0) put("flatDamage", m.flatDamage)
                if (m.damageDieStep != 0) put("damageDieStep", m.damageDieStep)
                if (m.attackBonus != 0) put("attackBonus", m.attackBonus)
                if (m.damageType != DamageElementType.NONE) put("damageType", m.damageType.id)
                if (m.customDamageType.isNotBlank()) put("customDamageType", m.customDamageType.take(32))
                if (m.shotgunProfileMode != ShotgunProfileMode.WEAPON_DEFAULT) {
                    put("shotgunProfileMode", m.shotgunProfileMode.id)
                }
            })
        }
    }

    private fun readLoadedAmmoSnapshot(obj: JSONObject?): LoadedAmmoSnapshot? {
        if (obj == null) return null
        val catalogGearId = obj.safeOptString("catalogGearId", "").trim().take(120)
        if (catalogGearId.isBlank()) return null
        val variantKey = obj.safeOptString("variantKey", "").trim().take(260).ifBlank { catalogGearId }
        val displayName = obj.safeOptString("displayName", "").trim().take(80)
        val modObj = obj.optJSONObject("modifiers")
        val mods = if (modObj != null) {
            AmmoModifiers(
                apBonus = modObj.optInt("apBonus", 0).coerceIn(-20, 20),
                flatDamage = modObj.optInt("flatDamage", 0).coerceIn(-20, 20),
                damageDieStep = modObj.optInt("damageDieStep", 0).coerceIn(-6, 6),
                attackBonus = modObj.optInt("attackBonus", 0).coerceIn(-12, 12),
                damageType = DamageElementType.fromId(modObj.safeOptString("damageType", "")),
                customDamageType = modObj.safeOptString("customDamageType", "").trim().take(32),
                shotgunProfileMode = ShotgunProfileMode.fromId(modObj.safeOptString("shotgunProfileMode", ""))
            )
        } else {
            AmmoModifiers()
        }
        return LoadedAmmoSnapshot(
            catalogGearId = catalogGearId,
            variantKey = variantKey,
            displayName = displayName,
            modifiers = mods
        )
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

    fun writeAdvanceHistory(history: List<AdvanceRecord>): JSONArray {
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

    fun readAdvanceHistory(array: JSONArray?): List<AdvanceRecord> {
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

    fun writeRollHistory(history: List<RollHistoryEntry>): JSONArray {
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

    fun readRollHistory(array: JSONArray?): List<RollHistoryEntry> {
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
