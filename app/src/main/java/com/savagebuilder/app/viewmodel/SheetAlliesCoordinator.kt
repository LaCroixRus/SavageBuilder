package com.savagebuilder.app.viewmodel

import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.AdvanceRewardAction
import com.savagebuilder.app.model.AllyNaturalAttackType
import com.savagebuilder.app.model.AllyStatusMessages
import com.savagebuilder.app.model.AllyTemplateType
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.NaturalWeaponDef
import com.savagebuilder.app.model.SwadeAdvancementEngine
import com.savagebuilder.app.model.SwadeAlly
import com.savagebuilder.app.model.SwadeAllyAncestryRules
import com.savagebuilder.app.model.SwadeAllyTemplates
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeConflictRules

internal class SheetAlliesCoordinator(
    private val host: SheetCoordinatorHost,
    weaponCombat: SheetWeaponCombatCoordinator
) {
    private val gear = AllyGearCoordinator(
        host = host,
        weaponCombat = weaponCombat,
        findAlly = ::findAlly,
        updateAlly = ::updateAlly
    )

    private val rolls = AllyRollsCoordinator(
        host = host,
        weaponCombat = weaponCombat,
        findAlly = ::findAlly,
        sanitizeAllyCharacter = ::sanitizeAllyCharacter
    )

    private fun findAlly(allyId: String): SwadeAlly? =
        host.currentCharacter.allies.firstOrNull { it.id == allyId }

    private fun sanitizeAllyCharacter(character: SwadeCharacter): SwadeCharacter = character.copy(
        updatedAt = System.currentTimeMillis(),
        allies = emptyList(),
        rollHistory = emptyList(),
        portraitCroppedBase64 = null,
        portraitFullBase64 = null
    )

    private fun updateAlly(
        allyId: String,
        toastMessage: String? = null,
        transform: (SwadeAlly) -> SwadeAlly
    ): Boolean {
        val current = host.currentCharacter
        val idx = current.allies.indexOfFirst { it.id == allyId }
        if (idx < 0) return false
        val existing = current.allies[idx]
        val transformed = transform(existing)
        val (clamped, _) = transformed.clampWoundsToMax()
        if (transformed === existing && clamped === existing && toastMessage == null) return false
        val updatedAlly = clamped.copy(character = sanitizeAllyCharacter(clamped.character))
        val nextAllies = current.allies.toMutableList().apply { set(idx, updatedAlly) }
        host.persistUpdatedCharacter(
            updated = current.copy(allies = nextAllies),
            toastMessage = toastMessage
        )
        return true
    }

    /** Pure transform for ViewModel-level debounced ally notes saving. */
    fun applyNotesUpdate(current: SwadeCharacter, allyId: String, rawNotes: String): SwadeCharacter? {
        val idx = current.allies.indexOfFirst { it.id == allyId }
        if (idx < 0) return null
        val clamped = rawNotes.take(1000)
        val existing = current.allies[idx]
        if (clamped == existing.character.notes) return null
        val updatedAlly = existing.copy(
            character = sanitizeAllyCharacter(existing.character.copy(notes = clamped))
        )
        val nextAllies = current.allies.toMutableList().apply { set(idx, updatedAlly) }
        return current.copy(allies = nextAllies)
    }

    // ---- CRUD ----

    fun addAlly(
        template: AllyTemplateType,
        isWildCard: Boolean,
        name: String,
        concept: String,
        selectedCombatEdgeIds: List<String> = emptyList()
    ): String? {
        val lang = AppLanguageHolder.current
        val current = host.currentCharacter
        if (current.allies.size >= SwadeAllyTemplates.MAX_ALLIES) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_ally_err_max_count",
                    "Maximum %d allies reached",
                    "Достигнут лимит союзников (%d)",
                    lang,
                    SwadeAllyTemplates.MAX_ALLIES
                )
            )
            return null
        }
        val created = SwadeAllyTemplates.build(
            type = template,
            isWildCard = isWildCard,
            nameOverride = name,
            conceptOverride = concept,
            selectedCombatEdgeIds = selectedCombatEdgeIds,
            lang = lang
        )
        val msg = LocalizationCatalog.tr(
            "model_ally_msg_added",
            "Added ally \"%s\"",
            "Добавлен союзник «%s»",
            lang,
            created.character.name
        )
        host.persistUpdatedCharacter(
            updated = current.copy(allies = current.allies + created),
            toastMessage = msg
        )
        return created.id
    }

    fun duplicateAlly(allyId: String) {
        val lang = AppLanguageHolder.current
        val current = host.currentCharacter
        if (current.allies.size >= SwadeAllyTemplates.MAX_ALLIES) {
            host.emitError(
                LocalizationCatalog.tr(
                    "model_ally_err_max_count",
                    "Maximum %d allies reached",
                    "Достигнут лимит союзников (%d)",
                    lang,
                    SwadeAllyTemplates.MAX_ALLIES
                )
            )
            return
        }
        val source = current.allies.firstOrNull { it.id == allyId } ?: return
        val copySuffix = LocalizationCatalog.tr("model_ally_copy_suffix", "(copy)", "(копия)", lang)
        val copy = SwadeAllyTemplates.duplicate(source, copySuffix)
        host.persistUpdatedCharacter(
            updated = current.copy(allies = current.allies + copy),
            toastMessage = LocalizationCatalog.tr(
                "model_ally_msg_duplicated",
                "Duplicated: %s",
                "Создана копия: %s",
                lang,
                copy.character.name
            )
        )
    }

    fun deleteAlly(allyId: String) {
        val lang = AppLanguageHolder.current
        val current = host.currentCharacter
        val target = current.allies.firstOrNull { it.id == allyId } ?: return
        host.persistUpdatedCharacter(
            updated = current.copy(allies = current.allies.filterNot { it.id == allyId }),
            toastMessage = LocalizationCatalog.tr(
                "model_ally_msg_deleted",
                "Removed ally \"%s\"",
                "Союзник «%s» удалён",
                lang,
                target.character.name
            )
        )
    }

    // ---- Identity, Ancestry & Tracker ----

    fun updateAllyIdentity(
        allyId: String,
        name: String? = null,
        concept: String? = null,
        ancestryId: String? = null,
        isWildCard: Boolean? = null
    ) {
        val lang = AppLanguageHolder.current
        if (findAlly(allyId) == null) return
        val notifications = mutableListOf<String>()
        val updated = updateAlly(allyId) { ally ->
            var next = ally
            if (isWildCard != null && isWildCard != next.isWildCard) {
                val (switched, wasClamped) = next.withWildCardMode(isWildCard)
                next = switched
                if (wasClamped) {
                    notifications.add(
                        LocalizationCatalog.tr(
                            "model_ally_msg_wounds_clamped",
                            "Wounds clamped to Extra limit (1)",
                            "Раны ограничены пределом Статиста (1)",
                            lang
                        )
                    )
                }
            }
            if (!ancestryId.isNullOrBlank() && ancestryId.trim() != next.character.ancestryId) {
                val (withAncestry, messages) = SwadeAllyAncestryRules.applyAncestry(next, ancestryId, lang)
                next = withAncestry
                notifications.addAll(messages)
            }
            next.copy(
                character = next.character.copy(
                    name = name?.trim()?.take(60)?.ifBlank { next.character.name } ?: next.character.name,
                    concept = concept?.trim()?.take(80) ?: next.character.concept
                )
            )
        }
        if (updated) {
            val joined = notifications.filter { it.isNotBlank() }.joinToString(". ")
            if (joined.isNotBlank()) host.emitMessage(joined)
        }
    }

    fun updateAllyHalfElfHeritage(allyId: String, heritage: String) {
        updateAlly(allyId) { ally -> SwadeAllyAncestryRules.applyHalfElfHeritage(ally, heritage) }
    }

    fun toggleAllyWildCard(allyId: String) {
        val existing = findAlly(allyId) ?: return
        updateAllyIdentity(allyId = allyId, isWildCard = !existing.isWildCard)
    }

    fun updateAllyTracker(
        allyId: String,
        wounds: Long? = null,
        fatigue: Long? = null,
        bennies: Long? = null,
        shaken: Boolean? = null,
        distracted: Boolean? = null,
        vulnerable: Boolean? = null,
        notifyStatusChange: Boolean = false
    ) {
        val lang = AppLanguageHolder.current
        var statusMsg: String? = null
        val changed = updateAlly(allyId) { ally ->
            val maxWoundsInt = SwadeCalculator.calculateDerivedStats(ally.character, ally.isWildCard).maxWounds
            val maxWounds = maxWoundsInt.toLong()
            val nextBennies = if (ally.isWildCard) {
                (bennies ?: ally.character.bennies).coerceIn(0L, 10L)
            } else {
                0L
            }
            val nextWounds = (wounds ?: ally.character.wounds).coerceIn(0L, maxWounds)
            val nextFatigue = (fatigue ?: ally.character.fatigue).coerceIn(0L, 3L)
            val nextShaken = shaken ?: ally.character.shaken
            val nextDistracted = distracted ?: ally.character.distracted
            val nextVulnerable = vulnerable ?: ally.character.vulnerable

            val prev = ally.character
            if (nextWounds == prev.wounds &&
                nextFatigue == prev.fatigue &&
                nextBennies == prev.bennies &&
                nextShaken == prev.shaken &&
                nextDistracted == prev.distracted &&
                nextVulnerable == prev.vulnerable
            ) {
                return@updateAlly ally
            }

            val updatedChar = prev.copy(
                wounds = nextWounds,
                fatigue = nextFatigue,
                bennies = nextBennies,
                shaken = nextShaken,
                distracted = nextDistracted,
                vulnerable = nextVulnerable
            )
            if (notifyStatusChange) {
                statusMsg = AllyStatusMessages.trackerChangeMessage(
                    prev = prev,
                    updated = updatedChar,
                    maxWounds = maxWoundsInt,
                    isWildCard = ally.isWildCard,
                    woundsChanged = wounds != null,
                    shakenChanged = shaken != null,
                    distractedChanged = distracted != null,
                    vulnerableChanged = vulnerable != null,
                    lang = lang
                )
            }
            ally.copy(character = updatedChar)
        }
        if (changed) statusMsg?.let(host::emitMessage)
    }

    // ---- Traits ----

    fun setAllyAttributeDie(allyId: String, attr: SwadeAttribute, dieSides: Int) {
        val validDie = dieSides.coerceIn(4, 14).toLong()
        updateAlly(allyId) { ally ->
            val c = ally.character
            val nextChar = when (attr) {
                SwadeAttribute.AGILITY -> c.copy(agilityDie = validDie)
                SwadeAttribute.SMARTS -> c.copy(smartsDie = validDie)
                SwadeAttribute.SPIRIT -> c.copy(spiritDie = validDie)
                SwadeAttribute.STRENGTH -> c.copy(strengthDie = validDie)
                SwadeAttribute.VIGOR -> c.copy(vigorDie = validDie)
            }
            ally.copy(character = nextChar)
        }
    }

    fun setAllySkillDie(allyId: String, skillId: String, dieSides: Int) {
        val validDie = dieSides.coerceIn(4, 14).toLong()
        updateAlly(allyId) { ally ->
            val nextSkills = ally.character.skills.toMutableMap().apply { put(skillId, validDie) }
            ally.copy(character = ally.character.copy(skills = nextSkills))
        }
    }

    fun removeAllySkill(allyId: String, skillId: String) {
        updateAlly(allyId) { ally ->
            val nextSkills = ally.character.skills.toMutableMap().apply { remove(skillId) }
            ally.copy(character = ally.character.copy(skills = nextSkills))
        }
    }

    fun toggleAllyEdge(allyId: String, edgeId: String) {
        updateAlly(allyId) { ally ->
            val racialEdges = SwadeCatalog.resolveAncestry(ally.character).racialEdgeIds.toSet()
            if (edgeId in racialEdges) return@updateAlly ally
            val currentEdges = ally.character.edgeIds
            val nextEdges = if (edgeId in currentEdges) {
                currentEdges - edgeId
            } else {
                (currentEdges + edgeId).take(140)
            }
            ally.copy(character = ally.character.copy(edgeIds = nextEdges))
        }
    }

    fun toggleAllyHindrance(allyId: String, hindranceId: String) {
        val lang = AppLanguageHolder.current
        var conflictMessage: String? = null
        updateAlly(allyId) { ally ->
            val ancestry = SwadeCatalog.resolveAncestry(ally.character)
            if (hindranceId in ancestry.racialHindranceIds) return@updateAlly ally
            val targetDef = SwadeCatalog.resolveHindrance(ally.character, hindranceId)
            val racialGroups = ancestry.racialHindranceIds
                .mapNotNullTo(HashSet()) { SwadeCatalog.resolveHindrance(ally.character, it)?.groupId }
            if (targetDef != null && targetDef.groupId in racialGroups) return@updateAlly ally

            val currentHind = ally.character.hindrances
            val nextHind = if (hindranceId in currentHind) {
                currentHind - hindranceId
            } else {
                val conflictingIds = SwadeConflictRules.conflictingHindranceIdsForHindrance(hindranceId)
                val withoutSameGroupAndConflicts = currentHind.filterNot { existingId ->
                    val existingGroup = SwadeCatalog.resolveHindrance(ally.character, existingId)?.groupId
                    (targetDef != null && existingGroup == targetDef.groupId) || existingId in conflictingIds
                }
                if (withoutSameGroupAndConflicts.size < currentHind.size && targetDef != null) {
                    val replacedConflict = currentHind.any { it in conflictingIds }
                    if (replacedConflict) {
                        conflictMessage = LocalizationCatalog.tr(
                            "model_ally_msg_hindrance_replaced",
                            "Conflicting hindrance replaced by \"%s\"",
                            "Конфликтующий изъян заменён на «%s»",
                            lang,
                            targetDef.name(lang)
                        )
                    }
                }
                (withoutSameGroupAndConflicts + hindranceId).take(15)
            }
            ally.copy(character = ally.character.copy(hindrances = nextHind))
        }
        conflictMessage?.let(host::emitMessage)
    }

    // ---- Gear Delegation ----

    fun addAllyCustomNaturalWeapon(
        allyId: String, name: String, damage: String, notes: String = "",
        attackType: AllyNaturalAttackType = AllyNaturalAttackType.MELEE,
        damageAttribute: SwadeAttribute? = null, damageDieSides: Int? = null, damageFlatBonus: Int = 0
    ) = gear.addAllyCustomNaturalWeapon(allyId, name, damage, notes, attackType, damageAttribute, damageDieSides, damageFlatBonus)

    fun removeAllyCustomNaturalWeapon(allyId: String, naturalWeaponId: String) = gear.removeAllyCustomNaturalWeapon(allyId, naturalWeaponId)

    fun applyAllyGearShopTransaction(allyId: String, changes: List<GearShopChange>, targetContainerId: String? = null) =
        gear.applyAllyGearShopTransaction(allyId, changes, targetContainerId)

    fun addAllyCustomGear(
        allyId: String, name: String, category: GearCategory, quantity: Int = 1, weightKg: Double = 0.0,
        damage: String? = null, range: String? = null, ap: Int? = null, rof: Int? = null, shots: Int? = null,
        armorBonus: Int = 0, parryBonus: Int = 0, notes: String = ""
    ) = gear.addAllyCustomGear(allyId, name, category, quantity, weightKg, damage, range, ap, rof, shots, armorBonus, parryBonus, notes)

    fun equipAllyItemToHand(allyId: String, uid: String, hand: EquippedHandState? = null) = gear.equipAllyItemToHand(allyId, uid, hand)
    fun stowAllyItemToBelt(allyId: String, uid: String) = gear.stowAllyItemToBelt(allyId, uid)
    fun removeAllyItem(allyId: String, uid: String) = gear.removeAllyItem(allyId, uid)
    fun reloadAllyWeapon(allyId: String, entry: InventoryEntry) = gear.reloadAllyWeapon(allyId, entry)
    fun switchAllyShotgunAmmo(allyId: String, entry: InventoryEntry) = gear.switchAllyShotgunAmmo(allyId, entry)
    fun switchAllyWeaponAmmoVariant(
        allyId: String,
        entry: InventoryEntry,
        targetVariant: com.savagebuilder.app.model.AmmoVariantOption
    ) = gear.switchAllyWeaponAmmoVariant(allyId, entry, targetVariant)

    // ---- Rolls Delegation ----

    fun rollAllyTrait(allyId: String, label: String, dieSides: Int, bonusModifier: Int = 0) = rolls.rollAllyTrait(allyId, label, dieSides, bonusModifier)
    fun rollAllyExtraCritFailCheck(sourceLabel: String) = rolls.rollAllyExtraCritFailCheck(sourceLabel)
    fun rollAllyRunning(allyId: String) = rolls.rollAllyRunning(allyId)
    fun rollAllyWeaponAttack(
        allyId: String, entry: InventoryEntry,
        rangeBand: CombatRangeBand = CombatRangeBand.SHORT, doubleBarrel: Boolean = false
    ) = rolls.rollAllyWeaponAttack(allyId, entry, rangeBand, doubleBarrel)
    fun rollAllyWeaponDamage(
        allyId: String, entry: InventoryEntry,
        withRaise: Boolean = false, rangeBandOverride: CombatRangeBand? = null, doubleBarrel: Boolean = false
    ) = rolls.rollAllyWeaponDamage(allyId, entry, withRaise, rangeBandOverride, doubleBarrel)
    fun rollAllyNaturalWeaponAttack(allyId: String, name: String, attackType: AllyNaturalAttackType = AllyNaturalAttackType.MELEE) =
        rolls.rollAllyNaturalWeaponAttack(allyId, name, attackType)
    fun rollAllyNaturalWeaponDamage(allyId: String, name: String, damageSpec: String, withRaise: Boolean = false) =
        rolls.rollAllyNaturalWeaponDamage(allyId, name, damageSpec, withRaise)
    fun rollAllyRacialNaturalAttack(allyId: String, nw: NaturalWeaponDef) = rolls.rollAllyRacialNaturalAttack(allyId, nw)
    fun rollAllyRacialNaturalDamage(allyId: String, nw: NaturalWeaponDef, withRaise: Boolean = false) =
        rolls.rollAllyRacialNaturalDamage(allyId, nw, withRaise)

    // ---- Advancement ----

    fun deferAllyAdvance(allyId: String) {
        val lang = AppLanguageHolder.current
        val ally = findAlly(allyId) ?: return
        val (updatedChar, msg) = SwadeAdvancementEngine.deferNextAdvance(ally.character, lang)
        updateAlly(allyId, toastMessage = msg) { it.copy(character = updatedChar) }
    }

    fun applyAllyAdvanceReward(allyId: String, targetStepIndex: Int, action: AdvanceRewardAction) {
        val lang = AppLanguageHolder.current
        val ally = findAlly(allyId) ?: return
        SwadeAdvancementEngine.applyAdvanceReward(
            character = ally.character,
            targetStepIndex = targetStepIndex,
            action = action,
            lang = lang,
            isWildCard = ally.isWildCard
        ).onSuccess { (updatedChar, msg) ->
            updateAlly(allyId, toastMessage = msg) { it.copy(character = updatedChar) }
        }.onFailure { err ->
            host.emitError(err.localizedMessage ?: err.message.orEmpty())
        }
    }

    fun cancelAllyDeferredAdvance(allyId: String) {
        val lang = AppLanguageHolder.current
        val ally = findAlly(allyId) ?: return
        val stepIndex = ally.character.advanceHistory.lastOrNull()?.stepIndex ?: return
        SwadeAdvancementEngine.cancelDeferredLatestAdvance(ally.character, stepIndex, lang)
            .onSuccess { (updatedChar, msg) ->
                updateAlly(allyId, toastMessage = msg) { it.copy(character = updatedChar) }
            }.onFailure { err ->
                host.emitError(err.localizedMessage ?: err.message.orEmpty())
            }
    }

    fun revertAllyLatestAdvance(allyId: String) {
        val lang = AppLanguageHolder.current
        val ally = findAlly(allyId) ?: return
        SwadeAdvancementEngine.revertLatestAdvance(ally.character, lang)
            .onSuccess { (updatedChar, msg) ->
                updateAlly(allyId, toastMessage = msg) { it.copy(character = updatedChar) }
            }.onFailure { err ->
                host.emitError(err.localizedMessage ?: err.message.orEmpty())
            }
    }
}
