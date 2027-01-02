package com.savagebuilder.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.AmmoModifiers
import com.savagebuilder.app.model.AmmoPresetDef
import com.savagebuilder.app.model.ArmorBodyZone
import com.savagebuilder.app.model.CustomGearDraft
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearHandedness
import com.savagebuilder.app.model.SwadeAmmoPresets
import com.savagebuilder.app.model.SwadeGearConstructorEngine
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GearConstructorUiState(
    val editingModuleId: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val draft: CustomGearDraft = CustomGearDraft(),
    val costText: String = "100",
    val weightText: String = "1",
    val apText: String = "",
    val rofText: String = "1",
    val shotsText: String = "",
    val armorBonusText: String = "2",
    val parryBonusText: String = "0",
    val ammoPackSizeText: String = "20",
    val ammoApBonusText: String = "0",
    val ammoFlatDmgText: String = "0",
    val ammoDieStepText: String = "0",
    val ammoAttackBonusText: String = "0",
    val selectedAmmoPresetId: String? = null,
    val ammoBaseCost: Int? = null
)

class GearConstructorViewModel(
    private val moduleRepository: CustomModuleRepository,
    editingModuleId: String? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        GearConstructorUiState(
            editingModuleId = editingModuleId?.takeIf { it.isNotBlank() },
            isLoading = !editingModuleId.isNullOrBlank(),
            draft = CustomGearDraft(
                damage = LocalizationCatalog.tr("model_gear_ctor_default_melee_dmg", "Str+d6", "Сил+d6")
            )
        )
    )
    val uiState: StateFlow<GearConstructorUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()

    init {
        val idToLoad = editingModuleId?.takeIf { it.isNotBlank() }
        if (idToLoad != null) {
            loadExistingGear(idToLoad)
        }
    }

    private fun emitMessage(message: String, isError: Boolean = false) {
        _uiEvents.trySend(UiEvent.ShowMessage(message = message, isError = isError))
    }

    private fun loadExistingGear(moduleId: String) {
        viewModelScope.launch {
            val lang = AppLanguageHolder.current
            val pkg = moduleRepository.loadPackageForModule(moduleId)
            val draft = pkg?.let { SwadeGearConstructorEngine.extractGearDraft(it) }
            if (draft != null) {
                _uiState.update {
                    it.copy(
                        editingModuleId = draft.moduleId ?: moduleId,
                        isLoading = false,
                        draft = draft,
                        costText = draft.cost.toString(),
                        weightText = formatWeightForInput(draft.weightKg),
                        apText = draft.ap?.takeIf { ap -> ap > 0 }?.toString().orEmpty(),
                        rofText = (draft.rof ?: 1).toString(),
                        shotsText = draft.shots?.takeIf { s -> s > 0 }?.toString().orEmpty(),
                        armorBonusText = draft.armorBonus.coerceAtLeast(0).toString(),
                        parryBonusText = draft.parryBonus.toString(),
                        ammoPackSizeText = draft.ammoPackSize.coerceIn(1, 999).toString(),
                        ammoApBonusText = draft.ammoModifiers.apBonus.toString(),
                        ammoFlatDmgText = draft.ammoModifiers.flatDamage.toString(),
                        ammoDieStepText = draft.ammoModifiers.damageDieStep.toString(),
                        ammoAttackBonusText = draft.ammoModifiers.attackBonus.toString()
                    )
                }
            } else {
                _uiState.update { it.copy(isLoading = false) }
                emitMessage(
                    LocalizationCatalog.tr(
                        key = "model_gear_ctor_err_load",
                        defaultEn = "Could not load gear item for editing",
                        legacyRu = "Не удалось загрузить снаряжение для редактирования",
                        lang = lang
                    ),
                    isError = true
                )
            }
        }
    }

    fun selectCategory(category: GearCategory) {
        if (category !in SwadeGearConstructorEngine.SUPPORTED_CATEGORIES) return
        _uiState.update { state ->
            val current = state.draft
            if (current.category == category) return@update state
            val nextDamage = when (category) {
                GearCategory.MELEE -> {
                    if (current.damage.isBlank() || current.damage == "2d6") {
                        LocalizationCatalog.tr("model_gear_ctor_default_melee_dmg", "Str+d6", "Сил+d6")
                    } else current.damage
                }
                GearCategory.RANGED -> {
                    if (current.damage.isBlank() || current.damage.contains("сил", ignoreCase = true) ||
                        current.damage.contains("str", ignoreCase = true)
                    ) {
                        "2d6"
                    } else current.damage
                }
                else -> current.damage
            }
            val nextRange = if (category == GearCategory.RANGED && current.range.isBlank()) {
                "12/24/48"
            } else {
                current.range
            }
            val nextArmorBonus = if (category == GearCategory.ARMOR && current.armorBonus <= 0) {
                2
            } else if (category != GearCategory.ARMOR && category != GearCategory.SHIELD) {
                0
            } else {
                current.armorBonus
            }
            val nextParryBonus = if (category == GearCategory.SHIELD && current.parryBonus <= 0) {
                2
            } else if (category == GearCategory.RANGED) {
                0
            } else {
                current.parryBonus
            }
            val nextHandedness = when (category) {
                GearCategory.ARMOR, GearCategory.AMMO -> null
                GearCategory.SHIELD -> GearHandedness.ONE_HANDED
                else -> current.handedness ?: GearHandedness.ONE_HANDED
            }
            val nextZones = if (category == GearCategory.ARMOR && current.coverageZones.isEmpty()) {
                setOf(ArmorBodyZone.TORSO, ArmorBodyZone.ARMS)
            } else {
                current.coverageZones
            }
            val nextRof = if (category == GearCategory.RANGED) (current.rof ?: 1).coerceIn(1, 10) else current.rof
            state.copy(
                draft = current.copy(
                    category = category,
                    damage = nextDamage,
                    range = nextRange,
                    armorBonus = nextArmorBonus,
                    parryBonus = nextParryBonus,
                    handedness = nextHandedness,
                    coverageZones = nextZones,
                    rof = nextRof
                ),
                armorBonusText = nextArmorBonus.toString(),
                parryBonusText = nextParryBonus.toString(),
                rofText = (nextRof ?: 1).toString()
            )
        }
    }

    fun updateName(name: String) {
        _uiState.update { it.copy(draft = it.draft.copy(name = name.take(60))) }
    }

    fun updateGroup(group: String) {
        _uiState.update { it.copy(draft = it.draft.copy(group = group.take(40))) }
    }

    fun updateCostText(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(7)
        val parsed = (digits.toIntOrNull() ?: 0).coerceAtLeast(0)
        _uiState.update {
            it.copy(
                costText = digits,
                ammoBaseCost = if (it.selectedAmmoPresetId == null) parsed else it.ammoBaseCost,
                draft = it.draft.copy(cost = parsed)
            )
        }
    }

    fun updateWeightText(raw: String) {
        val filtered = raw.replace(',', '.').filter { it.isDigit() || it == '.' }.take(7)
        val parsed = filtered.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        _uiState.update {
            it.copy(
                weightText = filtered,
                draft = it.draft.copy(weightKg = parsed)
            )
        }
    }

    fun updateDescription(desc: String) {
        _uiState.update { it.copy(draft = it.draft.copy(description = desc.take(500))) }
    }

    fun updateDamage(damage: String) {
        _uiState.update { it.copy(draft = it.draft.copy(damage = damage.take(40))) }
    }

    fun updateRange(range: String) {
        _uiState.update { it.copy(draft = it.draft.copy(range = range.take(24))) }
    }

    fun updateApText(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(3)
        val parsed = digits.toIntOrNull()?.takeIf { it > 0 }
        _uiState.update {
            it.copy(
                apText = digits,
                draft = it.draft.copy(ap = parsed)
            )
        }
    }

    fun updateRofText(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(2)
        val parsed = digits.toIntOrNull()?.coerceIn(1, 10)
        _uiState.update {
            it.copy(
                rofText = digits,
                draft = it.draft.copy(rof = parsed)
            )
        }
    }

    fun updateShotsText(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(4)
        val parsed = digits.toIntOrNull()?.takeIf { it > 0 }
        _uiState.update {
            it.copy(
                shotsText = digits,
                draft = it.draft.copy(shots = parsed)
            )
        }
    }

    fun selectMinStr(minStr: String?) {
        _uiState.update { it.copy(draft = it.draft.copy(minStr = minStr)) }
    }

    fun selectHandedness(handedness: GearHandedness?) {
        _uiState.update { it.copy(draft = it.draft.copy(handedness = handedness)) }
    }

    fun setThrownWeapon(isThrown: Boolean) {
        _uiState.update {
            it.copy(
                draft = it.draft.copy(
                    isThrownWeapon = isThrown,
                    ammoGearIds = if (isThrown) emptyList() else it.draft.ammoGearIds
                )
            )
        }
    }

    fun toggleAmmoGearId(ammoId: String) {
        _uiState.update { state ->
            val current = state.draft.ammoGearIds
            val next = if (ammoId in current) current - ammoId else current + ammoId
            state.copy(draft = state.draft.copy(ammoGearIds = next))
        }
    }

    fun updateArmorBonusText(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(3)
        val parsed = (digits.toIntOrNull() ?: 0).coerceIn(0, 30)
        _uiState.update {
            it.copy(
                armorBonusText = digits,
                draft = it.draft.copy(armorBonus = parsed)
            )
        }
    }

    fun updateParryBonusText(raw: String) {
        val cleaned = raw.filter { it.isDigit() || it == '-' }.take(3)
        val parsed = (cleaned.toIntOrNull() ?: 0).coerceIn(-10, 20)
        _uiState.update {
            it.copy(
                parryBonusText = cleaned,
                draft = it.draft.copy(parryBonus = parsed)
            )
        }
    }

    fun toggleCoverageZone(zone: ArmorBodyZone) {
        _uiState.update { state ->
            val current = state.draft.coverageZones
            val next = if (zone in current) current - zone else current + zone
            state.copy(draft = state.draft.copy(coverageZones = next))
        }
    }

    fun updateAmmoPackSizeText(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(3)
        val parsed = (digits.toIntOrNull() ?: 1).coerceIn(1, 999)
        _uiState.update {
            it.copy(
                ammoPackSizeText = digits,
                draft = it.draft.copy(ammoPackSize = parsed)
            )
        }
    }

    fun updateAmmoApBonusText(raw: String) {
        val cleaned = raw.filter { it.isDigit() || it == '-' }.take(3)
        val parsed = (cleaned.toIntOrNull() ?: 0).coerceIn(-20, 20)
        _uiState.update {
            it.copy(
                ammoApBonusText = cleaned,
                draft = it.draft.copy(ammoModifiers = it.draft.ammoModifiers.copy(apBonus = parsed))
            )
        }
    }

    fun updateAmmoFlatDmgText(raw: String) {
        val cleaned = raw.filter { it.isDigit() || it == '-' }.take(3)
        val parsed = (cleaned.toIntOrNull() ?: 0).coerceIn(-20, 20)
        _uiState.update {
            it.copy(
                ammoFlatDmgText = cleaned,
                draft = it.draft.copy(ammoModifiers = it.draft.ammoModifiers.copy(flatDamage = parsed))
            )
        }
    }

    fun updateAmmoDieStepText(raw: String) {
        val cleaned = raw.filter { it.isDigit() || it == '-' }.take(2)
        val parsed = (cleaned.toIntOrNull() ?: 0).coerceIn(-6, 6)
        _uiState.update {
            it.copy(
                ammoDieStepText = cleaned,
                draft = it.draft.copy(ammoModifiers = it.draft.ammoModifiers.copy(damageDieStep = parsed))
            )
        }
    }

    fun updateAmmoAttackBonusText(raw: String) {
        val cleaned = raw.filter { it.isDigit() || it == '-' }.take(3)
        val parsed = (cleaned.toIntOrNull() ?: 0).coerceIn(-12, 12)
        _uiState.update {
            it.copy(
                ammoAttackBonusText = cleaned,
                draft = it.draft.copy(ammoModifiers = it.draft.ammoModifiers.copy(attackBonus = parsed))
            )
        }
    }

    fun selectAmmoDamageType(elem: com.savagebuilder.app.model.DamageElementType) {
        _uiState.update {
            it.copy(
                draft = it.draft.copy(
                    ammoModifiers = it.draft.ammoModifiers.copy(
                        damageType = elem,
                        customDamageType = if (elem == com.savagebuilder.app.model.DamageElementType.CUSTOM) {
                            it.draft.ammoModifiers.customDamageType
                        } else ""
                    )
                )
            )
        }
    }

    fun updateAmmoCustomDamageType(raw: String) {
        _uiState.update {
            it.copy(
                draft = it.draft.copy(
                    ammoModifiers = it.draft.ammoModifiers.copy(customDamageType = raw.take(32))
                )
            )
        }
    }

    fun selectAmmoShotgunProfileMode(mode: com.savagebuilder.app.model.ShotgunProfileMode) {
        _uiState.update {
            it.copy(
                draft = it.draft.copy(
                    ammoModifiers = it.draft.ammoModifiers.copy(shotgunProfileMode = mode)
                )
            )
        }
    }

    fun selectAmmoPreset(preset: AmmoPresetDef?) {
        val lang = AppLanguageHolder.current
        _uiState.update { state ->
            val baseCost = state.ammoBaseCost ?: state.draft.cost
            val existingSgMode = state.draft.ammoModifiers.shotgunProfileMode
            val isShotgun12G = existingSgMode != com.savagebuilder.app.model.ShotgunProfileMode.WEAPON_DEFAULT ||
                preset?.group == com.savagebuilder.app.model.AmmoPresetGroup.SHOT_SHELL
            val nextMods = if (preset == null) {
                AmmoModifiers(shotgunProfileMode = existingSgMode)
            } else {
                preset.toAmmoModifiers(
                    isShotgun12G = isShotgun12G,
                    existingShotgunProfileMode = existingSgMode
                )
            }
            val nextCost = if (preset == null) {
                baseCost
            } else {
                SwadeAmmoPresets.computeMultipliedCost(baseCost, preset.costMultiplier)
            }
            val nextName = SwadeAmmoPresets.applyNameSuffix(
                currentName = state.draft.name,
                baseName = state.draft.name,
                preset = preset,
                lang = lang
            ).take(60)
            val nextDesc = SwadeAmmoPresets.applyNotesPreset(
                currentNotes = state.draft.description,
                preset = preset,
                lang = lang
            ).take(500)
            state.copy(
                selectedAmmoPresetId = preset?.id,
                ammoBaseCost = baseCost,
                costText = nextCost.toString(),
                ammoApBonusText = nextMods.apBonus.toString(),
                ammoFlatDmgText = nextMods.flatDamage.toString(),
                ammoDieStepText = nextMods.damageDieStep.toString(),
                ammoAttackBonusText = nextMods.attackBonus.toString(),
                draft = state.draft.copy(
                    name = nextName,
                    description = nextDesc,
                    cost = nextCost,
                    ammoModifiers = nextMods
                )
            )
        }
    }

    fun saveGear(onSaved: () -> Unit) {
        val state = _uiState.value
        val lang = AppLanguageHolder.current
        val validation = SwadeGearConstructorEngine.validateDraft(state.draft, lang)
        if (!validation.isValid) {
            emitMessage(validation.issues.first(), isError = true)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val pkg = SwadeGearConstructorEngine.buildGearPackage(
                draft = state.draft.copy(moduleId = state.editingModuleId),
                lang = lang
            )
            moduleRepository.saveConstructedTraitModule(
                existingModuleId = state.editingModuleId,
                parsedPackage = pkg
            ).onSuccess { savedMeta ->
                _uiState.update {
                    it.copy(
                        editingModuleId = savedMeta.id,
                        isSaving = false
                    )
                }
                emitMessage(
                    LocalizationCatalog.tr(
                        key = "model_gear_ctor_msg_saved",
                        defaultEn = "Gear \"%1\$s\" saved as a 3rd module",
                        legacyRu = "Снаряжение «%1\$s» сохранено как модуль 3rd",
                        lang = lang,
                        savedMeta.name
                    )
                )
                onSaved()
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false) }
                emitMessage(
                    err.localizedMessage ?: LocalizationCatalog.tr(
                        key = "model_gear_ctor_err_save",
                        defaultEn = "Failed to save gear",
                        legacyRu = "Не удалось сохранить снаряжение",
                        lang = lang
                    ),
                    isError = true
                )
            }
        }
    }

    private fun formatWeightForInput(weightKg: Double): String {
        return if (weightKg % 1.0 == 0.0) {
            weightKg.toInt().toString()
        } else {
            weightKg.toString()
        }
    }
}
