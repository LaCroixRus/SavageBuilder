package com.savagebuilder.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.AdvanceRewardAction
import com.savagebuilder.app.model.CombatRangeBand
import com.savagebuilder.app.model.ContainerPlacement
import com.savagebuilder.app.model.DiceRollResult
import com.savagebuilder.app.model.EquippedHandState
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearUpgradeModifier
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.InventoryEntry
import com.savagebuilder.app.model.ItemCustomOverrides
import com.savagebuilder.app.model.NaturalWeaponDef
import com.savagebuilder.app.model.RollHistoryEntry
import com.savagebuilder.app.model.AllyNaturalAttackType
import com.savagebuilder.app.model.AllyTemplateType
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeGearDef
import com.savagebuilder.app.model.SwadeHandRules
import com.savagebuilder.app.model.SwadePowerDef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

data class GearShopChange(
    val gear: SwadeGearDef,
    val packDelta: Int,
    val targetContainerId: String? = null
)

data class CharacterSheetUiState(
    val character: SwadeCharacter = SwadeCharacter(),
    val isLoading: Boolean = true,
    val lastDiceRoll: DiceRollResult? = null
)

class CharacterSheetViewModel(
    private val repository: CharacterRepository,
    private val characterId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(CharacterSheetUiState())
    val uiState: StateFlow<CharacterSheetUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()

    private val persistMutex = Mutex()
    private var notesSaveJob: Job? = null
    private var rollSaveJob: Job? = null
    private var lastPersistJob: Job? = null
    @Volatile
    private var persistGeneration: Long = 0L
    @Volatile
    private var hasPendingSave: Boolean = false

    private val host = object : SheetCoordinatorHost {
        override val currentCharacter: SwadeCharacter
            get() = _uiState.value.character

        override val fallbackCharacterId: String
            get() = characterId

        override val scope: CoroutineScope
            get() = viewModelScope

        override fun emitMessage(message: String) = this@CharacterSheetViewModel.emitMessage(message)

        override fun emitError(message: String) = this@CharacterSheetViewModel.emitError(message)

        override fun persistUpdatedCharacter(
            updated: SwadeCharacter,
            toastMessage: String?,
            diceRoll: DiceRollResult?
        ) = this@CharacterSheetViewModel.persistUpdatedCharacter(updated, toastMessage, diceRoll)

        override fun recordRollResult(result: DiceRollResult, updatedCharacter: SwadeCharacter) =
            this@CharacterSheetViewModel.recordRollResult(result, updatedCharacter)
    }

    private val weaponCombat = SheetWeaponCombatCoordinator(host)
    private val diceRolls = SheetDiceRollCoordinator(
        host = host,
        lastAttackRangeProvider = { uid -> weaponCombat.lastAttackRange("hero", uid) },
        lastFiredAmmoSnapshotProvider = { uid -> weaponCombat.lastFiredAmmo("hero", uid) }
    )
    private val inventory = SheetInventoryCoordinator(host)
    private val gearShopAndMod = SheetGearShopAndModCoordinator(host)
    private val magic = SheetMagicCoordinator(host)
    private val progression = SheetProgressionCoordinator(host, repository)
    private val alliesCoordinator = SheetAlliesCoordinator(host, weaponCombat)

    init {
        loadCharacter()
    }

    private fun emitMessage(message: String) {
        _uiEvents.trySend(UiEvent.ShowMessage(message = message, isError = false))
    }

    private fun emitError(message: String) {
        _uiEvents.trySend(UiEvent.ShowMessage(message = message, isError = true))
    }

    private fun loadCharacter() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.getCharacter(characterId)
                .onSuccess { loaded ->
                    if (loaded == null) {
                        _uiState.update { it.copy(isLoading = false) }
                        emitError(
                            LocalizationCatalog.tr(
                                "model_sheet_vm_err_not_found",
                                "Character not found",
                                "Персонаж не найден"
                            )
                        )
                    } else {
                        val hasUnnormalizedAmmo = loaded.inventoryItems.any {
                            it.resolvedCategory() == GearCategory.AMMO && !it.isAmmoNormalized
                        }
                        val needsMigration = !loaded.isFinalized ||
                            loaded.purseMoney == null ||
                            hasUnnormalizedAmmo ||
                            !loaded.handsInitialized
                        val heroFinalized = if (needsMigration) {
                            SwadeHandRules.autoEquipInitialHandsIfNeeded(
                                InventoryContainers.ensureFinishedState(loaded)
                            )
                        } else {
                            SwadeHandRules.sanitizeHandLoadout(loaded)
                        }
                        val (finalized, alliesMigrated) = migrateAlliesIfNeeded(heroFinalized)
                        if (needsMigration || alliesMigrated || finalized != loaded) {
                            persistMutex.withLock {
                                repository.updateCharacter(finalized)
                            }
                        }
                        _uiState.update {
                            it.copy(
                                character = finalized,
                                isLoading = false
                            )
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false) }
                    emitError(
                        err.localizedMessage
                            ?: LocalizationCatalog.tr(
                                "model_sheet_vm_err_load",
                                "Failed to load character sheet",
                                "Не удалось загрузить лист персонажа"
                            )
                    )
                }
        }
    }

    private fun persistUpdatedCharacter(
        updated: SwadeCharacter,
        toastMessage: String? = null,
        diceRoll: DiceRollResult? = null
    ) {
        notesSaveJob?.cancel()
        rollSaveJob?.cancel()
        val generation = ++persistGeneration
        hasPendingSave = true
        _uiState.update {
            it.copy(
                character = updated,
                lastDiceRoll = diceRoll ?: it.lastDiceRoll
            )
        }
        toastMessage?.let(::emitMessage)
        lastPersistJob = viewModelScope.launch {
            persistLatestSnapshotLocked(generation)
        }
    }

    internal suspend fun awaitPendingSavesForTest() {
        flushPendingSaves()
        lastPersistJob?.join()
    }

    fun flushPendingSaves() {
        if (!hasPendingSave) return
        notesSaveJob?.cancel()
        rollSaveJob?.cancel()
        val generation = ++persistGeneration
        lastPersistJob = viewModelScope.launch {
            persistLatestSnapshotLocked(generation)
        }
    }

    private suspend fun persistLatestSnapshotLocked(generation: Long) {
        persistMutex.withLock {
            val latest = _uiState.value.character
            if (latest.id.isBlank()) {
                if (generation == persistGeneration) hasPendingSave = false
                return
            }
            repository.updateCharacter(latest)
                .onSuccess {
                    if (generation == persistGeneration) {
                        hasPendingSave = false
                    }
                }
                .onFailure { err ->
                    emitError(
                        err.localizedMessage
                            ?: LocalizationCatalog.tr(
                                "model_sheet_vm_err_save_json",
                                "Error saving JSON",
                                "Ошибка сохранения в JSON"
                            )
                    )
                }
        }
    }

    private fun recordRollResult(
        result: DiceRollResult,
        updatedCharacter: SwadeCharacter = _uiState.value.character
    ) {
        val historyEntry = RollHistoryEntry.fromResult(result)
        val nextHistory = RollHistoryEntry.prependAndCap(updatedCharacter.rollHistory, historyEntry)
        val charWithHistory = updatedCharacter.copy(rollHistory = nextHistory)
        val generation = ++persistGeneration
        hasPendingSave = true
        _uiState.update {
            it.copy(
                character = charWithHistory,
                lastDiceRoll = result
            )
        }
        rollSaveJob?.cancel()
        rollSaveJob = viewModelScope.launch {
            delay(ROLL_SAVE_DEBOUNCE_MS)
            persistLatestSnapshotLocked(generation)
        }
    }

    fun updateNotes(rawNotes: String) {
        val clamped = rawNotes.take(1000)
        if (clamped == _uiState.value.character.notes) return
        val generation = ++persistGeneration
        hasPendingSave = true
        _uiState.update { state ->
            state.copy(character = state.character.copy(notes = clamped))
        }
        notesSaveJob?.cancel()
        notesSaveJob = viewModelScope.launch {
            delay(NOTES_DEBOUNCE_MS)
            persistLatestSnapshotLocked(generation)
        }
    }

    fun updateTracker(
        wounds: Long? = null,
        fatigue: Long? = null,
        bennies: Long? = null,
        shaken: Boolean? = null,
        distracted: Boolean? = null,
        vulnerable: Boolean? = null,
        powerPointsUsed: Long? = null,
        notes: String? = null
    ) {
        val current = _uiState.value.character
        val maxWounds = SwadeCalculator.calculateDerivedStats(current).maxWounds.toLong()
        val updated = current.copy(
            wounds = (wounds ?: current.wounds).coerceIn(0L, maxWounds),
            fatigue = (fatigue ?: current.fatigue).coerceIn(0L, 3L),
            bennies = (bennies ?: current.bennies).coerceIn(0L, 10L),
            shaken = shaken ?: current.shaken,
            distracted = distracted ?: current.distracted,
            vulnerable = vulnerable ?: current.vulnerable,
            powerPointsUsed = (powerPointsUsed ?: current.powerPointsUsed).coerceIn(-999L, 999L),
            notes = (notes ?: current.notes).take(1000)
        )
        persistUpdatedCharacter(updated)
    }

    fun renameCharacter(newName: String, onRenamed: () -> Unit = {}) =
        progression.renameCharacter(newName, onRenamed)

    fun updateCharacterIdentity(
        newName: String,
        newConcept: String,
        newBackground: String,
        onSaved: () -> Unit = {}
    ) = progression.updateCharacterIdentity(newName, newConcept, newBackground, onSaved)

    fun rollDice(label: String, dieSides: Int, bonusModifier: Int = 0) =
        diceRolls.rollDice(label, dieSides, bonusModifier)

    fun equipItemToHand(entryUid: String, targetHand: EquippedHandState? = null) =
        inventory.equipItemToHand(entryUid, targetHand)

    fun stowItemToBelt(entryUid: String) =
        inventory.stowItemToBelt(entryUid)

    fun rollWeaponAttack(
        entry: InventoryEntry,
        rangeBand: CombatRangeBand = CombatRangeBand.SHORT,
        doubleBarrel: Boolean = false
    ) = weaponCombat.rollWeaponAttack(entry, rangeBand, doubleBarrel)

    fun rollDualAttack(
        mainRangeBand: CombatRangeBand = CombatRangeBand.SHORT,
        offRangeBand: CombatRangeBand = CombatRangeBand.SHORT
    ) = weaponCombat.rollDualAttack(mainRangeBand, offRangeBand)

    fun reloadWeapon(entry: InventoryEntry) =
        weaponCombat.reloadWeapon(entry)

    fun switchShotgunAmmo(entry: InventoryEntry) =
        weaponCombat.switchShotgunAmmo(entry)

    fun switchWeaponAmmoVariant(entry: InventoryEntry, variant: com.savagebuilder.app.model.AmmoVariantOption) =
        weaponCombat.switchWeaponAmmoVariant(entry, variant)

    fun rollNaturalWeaponAttack(naturalWeapon: NaturalWeaponDef) =
        diceRolls.rollNaturalWeaponAttack(naturalWeapon)

    fun rollNaturalWeaponDamage(naturalWeapon: NaturalWeaponDef, withRaise: Boolean = false) =
        diceRolls.rollNaturalWeaponDamage(naturalWeapon, withRaise)

    fun rollWeaponDamage(
        entry: InventoryEntry,
        withRaise: Boolean = false,
        rangeBandOverride: CombatRangeBand? = null,
        doubleBarrel: Boolean = false
    ) = diceRolls.rollWeaponDamage(entry, withRaise, rangeBandOverride, doubleBarrel)

    fun rollRunning() =
        diceRolls.rollRunning()

    fun updatePortrait(croppedJpeg: ByteArray, fullJpeg: ByteArray) =
        progression.updatePortrait(croppedJpeg, fullJpeg)

    fun removePortrait() =
        progression.removePortrait()

    fun clearDiceRoll() {
        _uiState.update { it.copy(lastDiceRoll = null) }
    }

    fun addPurseMoney(amount: Long) = inventory.addPurseMoney(amount)

    fun subtractPurseMoney(amount: Long) = inventory.subtractPurseMoney(amount)

    fun setPurseMoney(amount: Long) = inventory.setPurseMoney(amount)

    fun addCustomContainer(
        rawName: String,
        placement: ContainerPlacement = ContainerPlacement.WORN
    ) = inventory.addCustomContainer(rawName, placement)

    fun deleteCustomContainer(containerId: String) =
        inventory.deleteCustomContainer(containerId)

    fun addCatalogItem(
        gearDef: SwadeGearDef,
        quantity: Int = 1,
        targetContainerId: String? = null,
        purchase: Boolean = false
    ) = gearShopAndMod.addCatalogItem(gearDef, quantity, targetContainerId, purchase)

    fun applyGearShopTransaction(
        changes: List<GearShopChange>,
        purchase: Boolean,
        onApplied: () -> Unit = {}
    ) = gearShopAndMod.applyGearShopTransaction(changes, purchase, onApplied)

    fun modifyInventoryItem(
        targetUid: String,
        overrides: ItemCustomOverrides?,
        upgrades: List<GearUpgradeModifier>,
        splitSingleFromStack: Boolean = true,
        newCost: Int? = null,
        newWeightKg: Double? = null
    ) = gearShopAndMod.modifyInventoryItem(
        targetUid = targetUid,
        overrides = overrides,
        upgrades = upgrades,
        splitSingleFromStack = splitSingleFromStack,
        newCost = newCost,
        newWeightKg = newWeightKg
    )

    fun resetInventoryItemModifications(targetUid: String) =
        gearShopAndMod.resetInventoryItemModifications(targetUid)

    fun addCustomItem(
        rawName: String,
        quantity: Int,
        unitWeightKg: Double,
        unitCost: Int,
        category: GearCategory,
        targetContainerId: String,
        purchase: Boolean
    ) = inventory.addCustomItem(
        rawName = rawName,
        quantity = quantity,
        unitWeightKg = unitWeightKg,
        unitCost = unitCost,
        category = category,
        targetContainerId = targetContainerId,
        purchase = purchase
    )

    fun adjustItemQuantity(entryUid: String, delta: Int) =
        inventory.adjustItemQuantity(entryUid, delta)

    fun setItemQuantity(entryUid: String, newQuantity: Int, emitToast: Boolean = true) =
        inventory.setItemQuantity(entryUid, newQuantity, emitToast)

    fun moveItemToContainer(entryUid: String, targetContainerId: String) =
        inventory.moveItemToContainer(entryUid, targetContainerId)

    fun removeItem(entryUid: String) =
        inventory.removeItem(entryUid)

    fun togglePowerSelection(power: SwadePowerDef) =
        magic.togglePowerSelection(power)

    fun castPower(
        power: SwadePowerDef,
        castCost: Int = power.ppCost,
        optionLabel: String? = null,
        skillIdOverride: String? = null
    ) = magic.castPower(power, castCost, optionLabel, skillIdOverride)

    fun rollPowerDamage(
        power: SwadePowerDef,
        damageSpecOverride: String? = null,
        optionLabel: String? = null,
        withRaise: Boolean = false
    ) = magic.rollPowerDamage(power, damageSpecOverride, optionLabel, withRaise)

    fun addPowerPoints(amount: Long) = magic.addPowerPoints(amount)

    fun subtractPowerPoints(amount: Long) = magic.subtractPowerPoints(amount)

    fun setPowerPoints(amount: Long) = magic.setPowerPoints(amount)

    fun restorePowerPointsWithBenny() = magic.restorePowerPointsWithBenny()

    fun restoreFullPowerPoints() = magic.restoreFullPowerPoints()

    fun deferNextAdvance() = progression.deferNextAdvance()

    fun applyAdvanceReward(
        targetStepIndex: Int,
        action: AdvanceRewardAction,
        onApplied: () -> Unit = {}
    ) = progression.applyAdvanceReward(targetStepIndex, action, onApplied)

    fun cancelDeferredLatestAdvance(
        stepIndex: Int,
        onCancelled: () -> Unit = {}
    ) = progression.cancelDeferredLatestAdvance(stepIndex, onCancelled)

    fun revertLatestAdvance(onReverted: () -> Unit = {}) =
        progression.revertLatestAdvance(onReverted)

    fun linkExtractedAncestryModule(
        newAncestryId: String,
        moduleName: String
    ) {
        val current = _uiState.value.character
        val updated = current.copy(
            ancestryId = newAncestryId,
            ancestrySnapshot = null,
            useEmbeddedAncestrySnapshot = false
        )
        val msg = LocalizationCatalog.tr(
            key = "ancestry_save_module_success",
            defaultEn = "Saved \"%1\$s\" as a custom module",
            legacyRu = "Раса «%1\$s» сохранена как пользовательский модуль",
            args = arrayOf(moduleName)
        )
        persistUpdatedCharacter(updated, toastMessage = msg)
    }

    fun linkExtractedBundleModule(
        result: com.savagebuilder.app.model.ExtractedModuleResult
    ) {
        val resolvedIds = result.skillIdMap.keys +
            result.hindranceIdMap.keys +
            result.edgeIdMap.keys +
            result.powerIdMap.keys +
            result.gearIdMap.keys

        fun remapCharacter(src: SwadeCharacter): SwadeCharacter {
            val newAncestryId = result.ancestryIdMap[src.ancestryId]
            val remappedSkills = if (result.skillIdMap.isEmpty()) {
                src.skills
            } else {
                val merged = linkedMapOf<String, Long>()
                src.skills.forEach { (k, v) ->
                    val targetKey = result.skillIdMap[k] ?: k
                    val existingDie = merged[targetKey]
                    merged[targetKey] = if (existingDie == null) v else maxOf(existingDie, v)
                }
                merged
            }
            val remappedHindrances = if (result.hindranceIdMap.isEmpty()) {
                src.hindrances
            } else {
                src.hindrances.map { result.hindranceIdMap[it] ?: it }.distinct()
            }
            val remappedEdges = if (result.edgeIdMap.isEmpty()) {
                src.edgeIds
            } else {
                src.edgeIds.map { result.edgeIdMap[it] ?: it }.distinct()
            }
            val remappedPowers = if (result.powerIdMap.isEmpty()) {
                src.powerIds
            } else {
                src.powerIds.map { result.powerIdMap[it] ?: it }.distinct()
            }
            val remappedGearIds = if (result.gearIdMap.isEmpty()) {
                src.gearIds
            } else {
                src.gearIds.map { result.gearIdMap[it] ?: it }
            }
            val remappedInventory = if (result.gearIdMap.isEmpty()) {
                src.inventoryItems
            } else {
                src.inventoryItems.map { item ->
                    val nextCatalogId = item.catalogGearId?.let { result.gearIdMap[it] ?: it }
                    val nextAmmoId = item.loadedAmmoTypeId?.let { result.gearIdMap[it] ?: it }
                    val nextSnap = item.loadedAmmoSnapshot?.let { snap ->
                        val newId = result.gearIdMap[snap.catalogGearId] ?: snap.catalogGearId
                        if (newId == snap.catalogGearId) snap
                        else snap.copy(
                            catalogGearId = newId,
                            variantKey = if (snap.variantKey.startsWith("${snap.catalogGearId}|")) {
                                "$newId|${snap.variantKey.removePrefix("${snap.catalogGearId}|")}"
                            } else newId
                        )
                    }
                    val nextOv = item.overrides?.ammoGearIdsOverride?.let { list ->
                        val remapped = list.map { result.gearIdMap[it] ?: it }.distinct()
                        if (remapped == list) item.overrides else item.overrides.copy(ammoGearIdsOverride = remapped)
                    } ?: item.overrides
                    if (nextCatalogId == item.catalogGearId && nextAmmoId == item.loadedAmmoTypeId && nextSnap == item.loadedAmmoSnapshot && nextOv == item.overrides) item
                    else item.copy(
                        catalogGearId = nextCatalogId,
                        loadedAmmoTypeId = nextAmmoId,
                        loadedAmmoSnapshot = nextSnap,
                        overrides = nextOv
                    )
                }
            }
            val updatedSnaps = src.traitSnapshots?.let { snaps ->
                val nextSkills = snaps.skills.filterNot { it.item.id in result.skillIdMap.keys }
                val nextHindrances = snaps.hindrances.filterNot { it.item.id in result.hindranceIdMap.keys }
                val nextEdges = snaps.edges.filterNot { it.item.id in result.edgeIdMap.keys }
                val nextPowers = snaps.powers.filterNot { it.item.id in result.powerIdMap.keys }
                val nextGear = snaps.gear.filterNot { it.item.id in result.gearIdMap.keys }
                val nextUseEmbedded = snaps.useEmbeddedIds - resolvedIds
                if (
                    nextSkills.isEmpty() &&
                    nextHindrances.isEmpty() &&
                    nextEdges.isEmpty() &&
                    nextPowers.isEmpty() &&
                    nextGear.isEmpty()
                ) {
                    null
                } else {
                    snaps.copy(
                        skills = nextSkills,
                        hindrances = nextHindrances,
                        edges = nextEdges,
                        powers = nextPowers,
                        gear = nextGear,
                        useEmbeddedIds = nextUseEmbedded
                    ).withComputedHash()
                }
            }
            return src.copy(
                ancestryId = newAncestryId ?: src.ancestryId,
                ancestrySnapshot = if (newAncestryId != null) null else src.ancestrySnapshot,
                useEmbeddedAncestrySnapshot = if (newAncestryId != null) false else src.useEmbeddedAncestrySnapshot,
                skills = remappedSkills,
                hindrances = remappedHindrances,
                edgeIds = remappedEdges,
                powerIds = remappedPowers,
                gearIds = remappedGearIds,
                inventoryItems = remappedInventory,
                traitSnapshots = updatedSnaps
            )
        }

        val current = _uiState.value.character
        val updated = remapCharacter(current).let { hero ->
            if (hero.allies.isEmpty()) hero
            else hero.copy(allies = hero.allies.map { ally -> ally.copy(character = remapCharacter(ally.character)) })
        }
        val msg = LocalizationCatalog.tr(
            key = "module_save_success",
            defaultEn = "Saved module \"%1\$s\"",
            legacyRu = "Модуль «%1\$s» сохранён",
            args = arrayOf(result.metadata.name)
        )
        persistUpdatedCharacter(updated, toastMessage = msg)
    }

    fun showSaveModuleError(detail: String?) {
        val fallback = LocalizationCatalog.tr(
            key = "ancestry_save_module_error",
            defaultEn = "Failed to save custom module",
            legacyRu = "Не удалось сохранить пользовательский модуль"
        )
        emitError(detail?.takeIf { it.isNotBlank() } ?: fallback)
    }

    fun exportCharacterJson(): String =
        repository.exportToJson(_uiState.value.character)

    suspend fun prepareShareJsonFile(): Result<File> =
        repository.prepareShareFile(_uiState.value.character)

    override fun onCleared() {
        notesSaveJob?.cancel()
        rollSaveJob?.cancel()
        lastPersistJob?.cancel()
        if (hasPendingSave) {
            hasPendingSave = false
            val latest = _uiState.value.character
            if (latest.id.isNotBlank()) {
                repository.flushCharacterAsync(latest)
            }
        }
        super.onCleared()
    }

    // ---- Allies ----

    fun addAlly(
        template: AllyTemplateType,
        isWildCard: Boolean,
        name: String,
        concept: String,
        selectedCombatEdgeIds: List<String> = emptyList()
    ): String? = alliesCoordinator.addAlly(template, isWildCard, name, concept, selectedCombatEdgeIds)

    fun duplicateAlly(allyId: String) = alliesCoordinator.duplicateAlly(allyId)

    fun deleteAlly(allyId: String) = alliesCoordinator.deleteAlly(allyId)

    fun updateAllyIdentity(
        allyId: String,
        name: String? = null,
        concept: String? = null,
        ancestryId: String? = null,
        isWildCard: Boolean? = null
    ) = alliesCoordinator.updateAllyIdentity(allyId, name, concept, ancestryId, isWildCard)

    fun toggleAllyWildCard(allyId: String) = alliesCoordinator.toggleAllyWildCard(allyId)

    fun updateAllyTracker(
        allyId: String,
        wounds: Long? = null,
        fatigue: Long? = null,
        bennies: Long? = null,
        shaken: Boolean? = null,
        distracted: Boolean? = null,
        vulnerable: Boolean? = null,
        notifyStatusChange: Boolean = false
    ) = alliesCoordinator.updateAllyTracker(
        allyId, wounds, fatigue, bennies, shaken, distracted, vulnerable, notifyStatusChange
    )

    fun updateAllyNotes(allyId: String, rawNotes: String) {
        val updated = alliesCoordinator.applyNotesUpdate(_uiState.value.character, allyId, rawNotes) ?: return
        val generation = ++persistGeneration
        hasPendingSave = true
        _uiState.update { state -> state.copy(character = updated) }
        notesSaveJob?.cancel()
        notesSaveJob = viewModelScope.launch {
            delay(NOTES_DEBOUNCE_MS)
            persistLatestSnapshotLocked(generation)
        }
    }

    fun updateAllyHalfElfHeritage(allyId: String, heritage: String) =
        alliesCoordinator.updateAllyHalfElfHeritage(allyId, heritage)

    fun setAllyAttributeDie(allyId: String, attr: SwadeAttribute, dieSides: Int) =
        alliesCoordinator.setAllyAttributeDie(allyId, attr, dieSides)

    fun setAllySkillDie(allyId: String, skillId: String, dieSides: Int) =
        alliesCoordinator.setAllySkillDie(allyId, skillId, dieSides)

    fun removeAllySkill(allyId: String, skillId: String) = alliesCoordinator.removeAllySkill(allyId, skillId)

    fun toggleAllyEdge(allyId: String, edgeId: String) = alliesCoordinator.toggleAllyEdge(allyId, edgeId)

    fun toggleAllyHindrance(allyId: String, hindranceId: String) =
        alliesCoordinator.toggleAllyHindrance(allyId, hindranceId)

    fun addAllyCustomNaturalWeapon(
        allyId: String,
        name: String,
        damage: String,
        notes: String = "",
        attackType: AllyNaturalAttackType = AllyNaturalAttackType.MELEE,
        damageAttribute: SwadeAttribute? = null,
        damageDieSides: Int? = null,
        damageFlatBonus: Int = 0
    ) = alliesCoordinator.addAllyCustomNaturalWeapon(
        allyId, name, damage, notes, attackType, damageAttribute, damageDieSides, damageFlatBonus
    )

    fun removeAllyCustomNaturalWeapon(allyId: String, naturalWeaponId: String) =
        alliesCoordinator.removeAllyCustomNaturalWeapon(allyId, naturalWeaponId)

    fun applyAllyGearShopTransaction(
        allyId: String,
        changes: List<GearShopChange>,
        targetContainerId: String? = null
    ) = alliesCoordinator.applyAllyGearShopTransaction(allyId, changes, targetContainerId)

    fun addAllyCustomGear(
        allyId: String,
        name: String,
        category: GearCategory,
        quantity: Int = 1,
        weightKg: Double = 0.0,
        damage: String? = null,
        range: String? = null,
        ap: Int? = null,
        rof: Int? = null,
        shots: Int? = null,
        armorBonus: Int = 0,
        parryBonus: Int = 0,
        notes: String = ""
    ) = alliesCoordinator.addAllyCustomGear(
        allyId, name, category, quantity, weightKg, damage, range, ap, rof, shots, armorBonus, parryBonus, notes
    )

    fun equipAllyItemToHand(allyId: String, uid: String, hand: EquippedHandState? = null) =
        alliesCoordinator.equipAllyItemToHand(allyId, uid, hand)

    fun stowAllyItemToBelt(allyId: String, uid: String) = alliesCoordinator.stowAllyItemToBelt(allyId, uid)

    fun removeAllyItem(allyId: String, uid: String) = alliesCoordinator.removeAllyItem(allyId, uid)

    fun reloadAllyWeapon(allyId: String, entry: InventoryEntry) = alliesCoordinator.reloadAllyWeapon(allyId, entry)

    fun switchAllyShotgunAmmo(allyId: String, entry: InventoryEntry) =
        alliesCoordinator.switchAllyShotgunAmmo(allyId, entry)

    fun switchAllyWeaponAmmoVariant(
        allyId: String,
        entry: InventoryEntry,
        variant: com.savagebuilder.app.model.AmmoVariantOption
    ) = alliesCoordinator.switchAllyWeaponAmmoVariant(allyId, entry, variant)

    fun rollAllyTrait(allyId: String, label: String, dieSides: Int, bonusModifier: Int = 0) =
        alliesCoordinator.rollAllyTrait(allyId, label, dieSides, bonusModifier)

    fun rollAllyExtraCritFailCheck(sourceLabel: String) =
        alliesCoordinator.rollAllyExtraCritFailCheck(sourceLabel)

    fun rollAllyRunning(allyId: String) = alliesCoordinator.rollAllyRunning(allyId)

    fun rollAllyWeaponAttack(
        allyId: String,
        entry: InventoryEntry,
        rangeBand: CombatRangeBand = CombatRangeBand.SHORT,
        doubleBarrel: Boolean = false
    ) = alliesCoordinator.rollAllyWeaponAttack(allyId, entry, rangeBand, doubleBarrel)

    fun rollAllyWeaponDamage(
        allyId: String,
        entry: InventoryEntry,
        withRaise: Boolean = false,
        rangeBandOverride: CombatRangeBand? = null,
        doubleBarrel: Boolean = false
    ) = alliesCoordinator.rollAllyWeaponDamage(allyId, entry, withRaise, rangeBandOverride, doubleBarrel)

    fun rollAllyNaturalWeaponAttack(
        allyId: String,
        name: String,
        attackType: AllyNaturalAttackType = AllyNaturalAttackType.MELEE
    ) = alliesCoordinator.rollAllyNaturalWeaponAttack(allyId, name, attackType)

    fun rollAllyNaturalWeaponDamage(allyId: String, name: String, damageSpec: String, withRaise: Boolean = false) =
        alliesCoordinator.rollAllyNaturalWeaponDamage(allyId, name, damageSpec, withRaise)

    fun rollAllyRacialNaturalAttack(allyId: String, nw: NaturalWeaponDef) =
        alliesCoordinator.rollAllyRacialNaturalAttack(allyId, nw)

    fun rollAllyRacialNaturalDamage(allyId: String, nw: NaturalWeaponDef, withRaise: Boolean = false) =
        alliesCoordinator.rollAllyRacialNaturalDamage(allyId, nw, withRaise)

    fun deferAllyAdvance(allyId: String) = alliesCoordinator.deferAllyAdvance(allyId)

    fun applyAllyAdvanceReward(allyId: String, targetStepIndex: Int, action: AdvanceRewardAction) =
        alliesCoordinator.applyAllyAdvanceReward(allyId, targetStepIndex, action)

    fun cancelAllyDeferredAdvance(allyId: String) = alliesCoordinator.cancelAllyDeferredAdvance(allyId)

    fun revertAllyLatestAdvance(allyId: String) = alliesCoordinator.revertAllyLatestAdvance(allyId)

    private fun migrateAlliesIfNeeded(character: SwadeCharacter): Pair<SwadeCharacter, Boolean> {
        if (character.allies.isEmpty()) return character to false
        var changed = false
        val migrated = character.allies.map { ally ->
            val rawChar = ally.character
            val hasUnnormalizedAmmo = rawChar.inventoryItems.any {
                it.resolvedCategory() == GearCategory.AMMO && !it.isAmmoNormalized
            }
            val needsAllyMigration = !rawChar.isFinalized || hasUnnormalizedAmmo || !rawChar.handsInitialized
            val handSynced = if (needsAllyMigration) {
                SwadeHandRules.autoEquipInitialHandsIfNeeded(
                    InventoryContainers.ensureFinishedState(rawChar)
                )
            } else {
                SwadeHandRules.sanitizeHandLoadout(rawChar)
            }
            val (clampedAlly, wasClamped) = ally.copy(character = handSynced).clampWoundsToMax()
            if (needsAllyMigration || wasClamped || handSynced != rawChar) {
                changed = true
            }
            clampedAlly
        }
        return if (changed) character.copy(allies = migrated) to true else character to false
    }

    private companion object {
        const val NOTES_DEBOUNCE_MS = 450L
        const val ROLL_SAVE_DEBOUNCE_MS = 350L
    }
}
