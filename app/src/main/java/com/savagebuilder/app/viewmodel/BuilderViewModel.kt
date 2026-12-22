package com.savagebuilder.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.CharacterFolder
import com.savagebuilder.app.model.DiceRollResult
import com.savagebuilder.app.model.InventoryContainers
import com.savagebuilder.app.model.SwadeAttribute
import com.savagebuilder.app.model.SwadeCalculator
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.model.SwadeConflictRules
import com.savagebuilder.app.model.SwadeDiceRoller
import com.savagebuilder.app.model.SwadeEdgeDef
import com.savagebuilder.app.model.SwadeHindranceDef
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BuilderStep(val index: Int, val titleRu: String, val titleEn: String) {
    CONCEPT_ANCESTRY(0, "Раса", "Ancestry"),
    ATTRIBUTES(1, "Хар-ки", "Attrs"),
    HINDRANCES(2, "Изъяны", "Hindr."),
    SKILLS(3, "Навыки", "Skills"),
    EDGES(4, "Черты", "Edges"),
    GEAR(5, "Снаряжение", "Gear"),
    SHEET(6, "Создание", "Create");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_builder_step_${name.lowercase()}", titleEn, titleRu, lang)
}

enum class HindranceAllocationTarget {
    ATTRIBUTE,
    SKILL,
    WEALTH
}

data class BuilderUiState(
    val character: SwadeCharacter = SwadeCharacter(),
    val currentStep: BuilderStep = BuilderStep.CONCEPT_ANCESTRY,
    val isSaving: Boolean = false,
    val lastDiceRoll: DiceRollResult? = null
)

class BuilderViewModel(
    private val repository: CharacterRepository,
    initialStep: BuilderStep = BuilderStep.CONCEPT_ANCESTRY,
    presetArchetype: String? = null,
    initialFolderId: String? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        BuilderUiState(
            character = buildInitialCharacter(presetArchetype).copy(
                folderId = initialFolderId?.takeIf { it.isNotBlank() }
            ),
            currentStep = initialStep
        )
    )
    val uiState: StateFlow<BuilderUiState> = _uiState.asStateFlow()

    val folders: StateFlow<List<CharacterFolder>> = repository.observeFolders()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()

    private fun emitMessage(message: String) {
        _uiEvents.trySend(UiEvent.ShowMessage(message = message, isError = false))
    }

    fun notifyMessage(message: String) {
        emitMessage(message)
    }

    private fun emitError(message: String) {
        _uiEvents.trySend(UiEvent.ShowMessage(message = message, isError = true))
    }

    private fun buildInitialCharacter(preset: String?): SwadeCharacter {
        return when (preset) {
            "knight" -> SwadeCharacter(
                name = LocalizationCatalog.tr("model_preset_knight_name", "Sir Roland", "Сэр Роланд"),
                concept = LocalizationCatalog.tr("model_preset_knight_concept", "Paladin Knight", "Рыцарь-паладин"),
                background = LocalizationCatalog.tr(
                    key = "model_preset_knight_bg",
                    defaultEn = "Wandering defender of the borderlands, sworn to a knightly order.",
                    legacyRu = "Странствующий защитник границ, давший клятву ордену."
                ),
                ancestryId = "swade_core:race_human",
                agilityDie = 6L,
                smartsDie = 4L,
                spiritDie = 6L,
                strengthDie = 8L,
                vigorDie = 8L,
                skills = mapOf(
                    "swade_core:skill_athletics" to 6L,
                    "swade_core:skill_notice" to 4L,
                    "swade_core:skill_common_knowledge" to 4L,
                    "swade_core:skill_stealth" to 4L,
                    "swade_core:skill_persuasion" to 6L,
                    "swade_core:skill_fighting" to 8L,
                    "swade_core:skill_riding" to 6L,
                    "swade_core:skill_intimidation" to 6L
                ),
                hindrances = listOf(
                    "swade_core:hindrance_code_of_honor_major",
                    "swade_core:hindrance_loyal_minor",
                    "swade_core:hindrance_stubborn_minor"
                ),
                edgeIds = listOf("swade_core:edge_brawny", "swade_core:edge_iron_jaw"),
                gearIds = listOf(
                    "swade_core:gear_rapier",
                    "swade_core:gear_chain_mail",
                    "swade_core:gear_buckler"
                ),
                hindrancePtsSkill = 2L,
                bennies = 3L
            )
            "gunslinger" -> SwadeCharacter(
                name = LocalizationCatalog.tr("model_preset_gunslinger_name", "Cassidy Kane", "Кэссиди Кейн"),
                concept = LocalizationCatalog.tr("model_preset_gunslinger_concept", "Ranger & Duelist", "Следопыт и дуэлянт"),
                background = LocalizationCatalog.tr(
                    key = "model_preset_gunslinger_bg",
                    defaultEn = "Quick and lucky bounty hunter from the frontier trails.",
                    legacyRu = "Быстрая и удачливая охотница за головами с лесных трактов."
                ),
                ancestryId = "swade_core:race_elf",
                agilityDie = 10L,
                smartsDie = 6L,
                spiritDie = 6L,
                strengthDie = 4L,
                vigorDie = 6L,
                skills = mapOf(
                    "swade_core:skill_athletics" to 6L,
                    "swade_core:skill_notice" to 6L,
                    "swade_core:skill_common_knowledge" to 4L,
                    "swade_core:skill_stealth" to 6L,
                    "swade_core:skill_persuasion" to 4L,
                    "swade_core:skill_shooting" to 10L,
                    "swade_core:skill_riding" to 6L
                ),
                hindrances = listOf(
                    "swade_core:hindrance_overconfident_major",
                    "swade_core:hindrance_curious_major"
                ),
                edgeIds = listOf("swade_core:edge_quick", "swade_core:edge_luck"),
                gearIds = listOf(
                    "swade_core:gear_colt_peacemaker",
                    "swade_core:gear_medium_bullets",
                    "swade_core:gear_dagger",
                    "swade_core:gear_leather_armor",
                    "swade_core:gear_hemp_rope"
                ),
                bennies = 4L
            )
            "mystic" -> SwadeCharacter(
                name = LocalizationCatalog.tr("model_preset_mystic_name", "Elias Vale", "Элиас Вейл"),
                concept = LocalizationCatalog.tr("model_preset_mystic_concept", "Arcane Scholar", "Маг-арканист"),
                background = LocalizationCatalog.tr(
                    key = "model_preset_mystic_bg",
                    defaultEn = "Researcher of forbidden tomes and arcane anomalies.",
                    legacyRu = "Исследователь запретных фолиантов и аномалий."
                ),
                ancestryId = "swade_core:race_human",
                agilityDie = 4L,
                smartsDie = 10L,
                spiritDie = 8L,
                strengthDie = 4L,
                vigorDie = 6L,
                skills = mapOf(
                    "swade_core:skill_athletics" to 4L,
                    "swade_core:skill_notice" to 6L,
                    "swade_core:skill_common_knowledge" to 6L,
                    "swade_core:skill_stealth" to 4L,
                    "swade_core:skill_persuasion" to 6L,
                    "swade_core:skill_spellcasting" to 8L,
                    "swade_core:skill_occult" to 8L
                ),
                hindrances = listOf(
                    "swade_core:hindrance_curious_major",
                    "swade_core:hindrance_cautious_minor"
                ),
                edgeIds = listOf(
                    "swade_core:edge_arcane_background_magic",
                    "swade_core:edge_power_points"
                ),
                gearIds = listOf(
                    "swade_core:gear_staff",
                    "swade_core:gear_dagger",
                    "swade_core:gear_cloth_robes",
                    "swade_core:gear_backpack"
                ),
                hindrancePtsAttr = 2L,
                hindrancePtsSkill = 1L,
                bennies = 3L
            )
            else -> SwadeCharacter(
                name = "",
                ancestryId = "swade_core:race_human",
                rank = "novice",
                advances = 0L
            )
        }
    }

    fun setStep(step: BuilderStep) {
        _uiState.update { it.copy(currentStep = step) }
    }

    fun updateName(name: String) {
        _uiState.update { state ->
            state.copy(character = state.character.copy(name = name.take(60)))
        }
    }

    fun updateFolderId(folderId: String?) {
        _uiState.update { state ->
            state.copy(character = state.character.copy(folderId = folderId?.takeIf { it.isNotBlank() }))
        }
    }

    fun createFolderAndSelect(
        name: String,
        parentId: String?,
        colorKey: String,
        iconKey: String
    ) {
        viewModelScope.launch {
            repository.createFolder(
                name = name,
                parentId = parentId,
                colorKey = colorKey,
                iconKey = iconKey
            )
                .onSuccess { created ->
                    _uiState.update { state ->
                        state.copy(character = state.character.copy(folderId = created.id))
                    }
                    emitMessage(
                        LocalizationCatalog.tr(
                            key = "model_vm_folder_created",
                            defaultEn = "Folder \"%1\$s\" created",
                            legacyRu = "Папка «%1\$s» создана",
                            args = arrayOf(created.name)
                        )
                    )
                }
                .onFailure { err ->
                    emitError(
                        err.localizedMessage
                            ?: LocalizationCatalog.tr("model_vm_err_create_folder", "Failed to create folder", "Не удалось создать папку")
                    )
                }
        }
    }

    fun updateConcept(concept: String) {
        _uiState.update { state ->
            state.copy(character = state.character.copy(concept = concept.take(80)))
        }
    }

    fun updateBackground(background: String) {
        _uiState.update { state ->
            state.copy(character = state.character.copy(background = background.take(1000)))
        }
    }

    private fun clampCharacterTraitsForAncestry(char: SwadeCharacter): SwadeCharacter {
        fun clampAttr(attr: SwadeAttribute, value: Long): Long {
            val min = SwadeCalculator.minAttributeDie(char, attr).toLong()
            val max = SwadeCalculator.maxAttributeDie(char, attr).toLong()
            return value.coerceIn(min, max)
        }

        val updatedSkills = char.skills.toMutableMap()
        val ancestry = SwadeCatalog.resolveAncestry(char)
        for ((skillId, startDie) in ancestry.skillStarts) {
            val cur = updatedSkills[skillId]?.toInt() ?: 0
            if (cur < startDie) updatedSkills[skillId] = startDie.toLong()
        }
        for (skill in SwadeCatalog.skills) {
            val minSkill = SwadeCalculator.minSkillDie(char, skill.id, skill.isCore)
            val maxSkill = SwadeCalculator.maxSkillDie(char, skill.id)
            val cur = updatedSkills[skill.id]?.toInt() ?: 0
            if (cur > 0 || minSkill > 0) {
                val clamped = cur.coerceIn(minSkill, maxSkill)
                if (clamped == 0) updatedSkills.remove(skill.id)
                else updatedSkills[skill.id] = clamped.toLong()
            }
        }

        return char.copy(
            agilityDie = clampAttr(SwadeAttribute.AGILITY, char.agilityDie),
            smartsDie = clampAttr(SwadeAttribute.SMARTS, char.smartsDie),
            spiritDie = clampAttr(SwadeAttribute.SPIRIT, char.spiritDie),
            strengthDie = clampAttr(SwadeAttribute.STRENGTH, char.strengthDie),
            vigorDie = clampAttr(SwadeAttribute.VIGOR, char.vigorDie),
            skills = updatedSkills
        )
    }

    fun selectAncestry(ancestryId: String) {
        var notification: String? = null
        val lang = AppLanguageHolder.current
        _uiState.update { state ->
            val prevAncestry = SwadeCatalog.resolveAncestry(state.character)
            val newAncestry = SwadeCatalog.ancestryById(ancestryId)
            val preCleanedSkills = state.character.skills.toMutableMap()
            for (skillId in newAncestry.disabledCoreSkillIds) {
                val prevMin = SwadeCalculator.minSkillDie(prevAncestry.id, skillId)
                val current = preCleanedSkills[skillId]?.toInt() ?: 0
                if (current <= prevMin && current <= 4) {
                    preCleanedSkills.remove(skillId)
                }
            }
            var updated = clampCharacterTraitsForAncestry(
                state.character.copy(
                    ancestryId = ancestryId,
                    ancestrySnapshot = null,
                    useEmbeddedAncestrySnapshot = false,
                    skills = preCleanedSkills
                )
            )
            val racialGroupIds = newAncestry.racialHindranceIds
                .mapNotNull { SwadeCatalog.hindranceById(it)?.groupId }
                .toSet()

            val conflictMessages = mutableListOf<String>()
            val filteredHindrances = updated.hindrances.filterNot { id ->
                id in newAncestry.racialHindranceIds ||
                    (SwadeCatalog.hindranceById(id)?.groupId in racialGroupIds)
            }
            if (filteredHindrances.size != updated.hindrances.size) {
                updated = updated.copy(hindrances = filteredHindrances)
                conflictMessages.add(
                    LocalizationCatalog.tr(
                        key = "model_builder_dup_hindrances_removed",
                        defaultEn = "Duplicate innate Hindrances removed",
                        legacyRu = "Дублирующие расовые изъяны сняты",
                        lang = lang
                    )
                )
            }

            val autoGrantedEdges = SwadeCalculator.autoGrantedEdgeIds(updated)
            val filteredEdges = updated.edgeIds.filterNot { it in autoGrantedEdges }
            if (filteredEdges.size != updated.edgeIds.size) {
                updated = updated.copy(edgeIds = filteredEdges)
                conflictMessages.add(
                    LocalizationCatalog.tr(
                        key = "model_builder_ancestry_edges_free",
                        defaultEn = "Ancestry Edges are now granted free",
                        legacyRu = "Расовые черты теперь даны бесплатно",
                        lang = lang
                    )
                )
            }

            val cleanup = SwadeConflictRules.cleanupConflictsForAncestry(updated, lang)
            updated = cleanup.character
            conflictMessages.addAll(cleanup.messages)

            val earned = SwadeCalculator.calculateHindranceEarned(updated)
            val allocated = updated.hindrancePtsAttr +
                updated.hindrancePtsSkill +
                updated.hindrancePtsWealth
            if (allocated > earned) {
                updated = updated.copy(
                    hindrancePtsAttr = 0L,
                    hindrancePtsSkill = 0L,
                    hindrancePtsWealth = 0L
                )
            }

            if (!updated.isFinalized) {
                updated = updated.copy(
                    bennies = SwadeCalculator.calculateDerivedStats(updated).maxBennies.toLong().coerceAtLeast(1L)
                )
            }
            notification = conflictMessages.joinToString(". ").ifBlank { null }
            state.copy(character = updated)
        }
        notification?.let(::emitMessage)
    }

    fun setHalfElfHeritage(heritage: String) {
        val valid = if (heritage == "elven") "elven" else "human"
        _uiState.update { state ->
            val updated = clampCharacterTraitsForAncestry(
                state.character.copy(halfElfHeritage = valid)
            )
            state.copy(character = updated)
        }
    }


    fun stepAttribute(attr: SwadeAttribute, delta: Int) {
        _uiState.update { state ->
            val char = state.character
            val minDie = SwadeCalculator.minAttributeDie(char, attr)
            val maxDie = SwadeCalculator.maxAttributeDie(char, attr)
            val currentSides = char.attributeDie(attr).coerceIn(minDie, maxDie)
            val targetSides = if (delta > 0) {
                SwadeCalculator.nextDieSides(currentSides, maxDie)
            } else {
                SwadeCalculator.prevDieSides(currentSides, minDie)
            } ?: return@update state

            val updated = when (attr) {
                SwadeAttribute.AGILITY -> char.copy(agilityDie = targetSides.toLong())
                SwadeAttribute.SMARTS -> char.copy(smartsDie = targetSides.toLong())
                SwadeAttribute.SPIRIT -> char.copy(spiritDie = targetSides.toLong())
                SwadeAttribute.STRENGTH -> char.copy(strengthDie = targetSides.toLong())
                SwadeAttribute.VIGOR -> char.copy(vigorDie = targetSides.toLong())
            }
            state.copy(character = updated)
        }
    }

    fun stepSkill(skillId: String, delta: Int) {
        _uiState.update { state ->
            val char = state.character
            val def = SwadeCatalog.skillById(skillId) ?: return@update state
            val minDie = SwadeCalculator.minSkillDie(char, skillId, def.isCore)
            val maxDie = SwadeCalculator.maxSkillDie(char.ancestryId, skillId)
            val currentSides = char.skillDie(skillId)
            val newSides = if (delta > 0) {
                SwadeCalculator.nextDieSides(currentSides, maxDie)
            } else {
                SwadeCalculator.prevDieSides(currentSides, minDie)
            } ?: return@update state

            val updatedMap = char.skills.toMutableMap()
            if (newSides == 0) {
                updatedMap.remove(skillId)
            } else {
                updatedMap[skillId] = newSides.toLong()
            }
            state.copy(character = char.copy(skills = updatedMap))
        }
    }

    fun toggleHindrance(def: SwadeHindranceDef) {
        var blockedMsg: String? = null
        val lang = AppLanguageHolder.current
        _uiState.update { state ->
            val char = state.character
            val list = char.hindrances.toMutableList()
            val alreadyExact = def.id in list
            if (alreadyExact) {
                list.remove(def.id)
            } else {
                val ancestry = SwadeCatalog.resolveAncestry(char)
                val racialGroupIds = ancestry.racialHindranceIds
                    .mapNotNull { SwadeCatalog.hindranceById(it)?.groupId }
                    .toSet()
                if (def.id in ancestry.racialHindranceIds || def.groupId in racialGroupIds) {
                    blockedMsg = LocalizationCatalog.tr(
                        key = "model_builder_hindrance_innate",
                        defaultEn = "Hindrance \"%1\$s\" is already innate to this ancestry",
                        legacyRu = "Изъян «%1\$s» уже есть у выбранной расы",
                        lang = lang,
                        def.name(lang)
                    )
                    return@update state
                }
                val conflictReason = SwadeConflictRules.hindranceConflictReason(def.id, char, lang)
                if (conflictReason != null) {
                    blockedMsg = conflictReason
                    return@update state
                }
                val sameGroupIds = SwadeCatalog.hindrances
                    .filter { it.groupId == def.groupId }
                    .map { it.id }
                    .toSet()
                list.removeAll { it in sameGroupIds }
                if (list.size >= 15) {
                    blockedMsg = LocalizationCatalog.tr(
                        key = "model_builder_err_max_hindrances",
                        defaultEn = "Maximum 15 Hindrances on sheet",
                        legacyRu = "Максимум 15 изъянов в листе",
                        lang = lang
                    )
                    return@update state
                }
                list.add(def.id)
            }

            var updatedChar = char.copy(hindrances = list)
            val earned = SwadeCalculator.calculateHindranceEarned(updatedChar)
            val allocated = updatedChar.hindrancePtsAttr +
                updatedChar.hindrancePtsSkill +
                updatedChar.hindrancePtsWealth
            if (allocated > earned) {
                updatedChar = updatedChar.copy(
                    hindrancePtsAttr = 0L,
                    hindrancePtsSkill = 0L,
                    hindrancePtsWealth = 0L
                )
            }
            if (!updatedChar.isFinalized) {
                updatedChar = updatedChar.copy(
                    bennies = SwadeCalculator.calculateDerivedStats(updatedChar).maxBennies.toLong().coerceAtLeast(1L)
                )
            }
            state.copy(character = updatedChar)
        }
        blockedMsg?.let(::emitMessage)
    }

    fun adjustHindranceAllocation(target: HindranceAllocationTarget, increase: Boolean) {
        var blockedMsg: String? = null
        val lang = AppLanguageHolder.current
        _uiState.update { state ->
            val char = state.character
            val budget = SwadeCalculator.calculateBudget(char)
            val remaining = (budget.hindranceEarned - budget.hindranceAllocated).coerceAtLeast(0)
            val step = when (target) {
                HindranceAllocationTarget.ATTRIBUTE -> 2L
                HindranceAllocationTarget.SKILL, HindranceAllocationTarget.WEALTH -> 1L
            }

            if (increase && remaining < step) {
                blockedMsg = LocalizationCatalog.tr(
                    key = "model_builder_err_not_enough_hindr_pts",
                    defaultEn = "Not enough free Hindrance points",
                    legacyRu = "Недостаточно свободных очков Изъянов",
                    lang = lang
                )
                return@update state
            }

            val updated = when (target) {
                HindranceAllocationTarget.ATTRIBUTE -> {
                    val next = if (increase) char.hindrancePtsAttr + 2L else (char.hindrancePtsAttr - 2L).coerceAtLeast(0L)
                    char.copy(hindrancePtsAttr = next.coerceAtMost(4L))
                }
                HindranceAllocationTarget.SKILL -> {
                    val next = if (increase) char.hindrancePtsSkill + 1L else (char.hindrancePtsSkill - 1L).coerceAtLeast(0L)
                    char.copy(hindrancePtsSkill = next.coerceAtMost(4L))
                }
                HindranceAllocationTarget.WEALTH -> {
                    val next = if (increase) char.hindrancePtsWealth + 1L else (char.hindrancePtsWealth - 1L).coerceAtLeast(0L)
                    char.copy(hindrancePtsWealth = next.coerceAtMost(4L))
                }
            }
            state.copy(character = updated)
        }
        blockedMsg?.let(::emitMessage)
    }

    fun toggleEdge(edge: SwadeEdgeDef) {
        var notification: String? = null
        val lang = AppLanguageHolder.current
        _uiState.update { state ->
            val (updated, msg) = SwadeCalculator.toggleEdgeSelection(state.character, edge, lang)
            notification = msg
            state.copy(character = updated)
        }
        notification?.let(::emitMessage)
    }

    fun addGear(gearId: String) {
        var blockedMsg: String? = null
        val lang = AppLanguageHolder.current
        _uiState.update { state ->
            val char = state.character
            if (char.gearIds.size >= 60) {
                blockedMsg = LocalizationCatalog.tr(
                    key = "model_builder_err_pack_full",
                    defaultEn = "Pack is full (max 60 items)",
                    legacyRu = "Рюкзак переполнен (макс. 60 предметов)",
                    lang = lang
                )
                return@update state
            }
            val list = char.gearIds.toMutableList()
            list.add(gearId)
            state.copy(character = char.copy(gearIds = list))
        }
        blockedMsg?.let(::emitMessage)
    }

    fun removeGear(gearId: String) {
        _uiState.update { state ->
            val char = state.character
            val list = char.gearIds.toMutableList()
            val idx = list.lastIndexOf(gearId)
            if (idx >= 0) {
                list.removeAt(idx)
            }
            state.copy(character = char.copy(gearIds = list))
        }
    }

    fun rollDice(label: String, dieSides: Int, bonusModifier: Int = 0) {
        val char = _uiState.value.character
        val woundPenalty = SwadeCalculator.woundPenalty(char)
        val fatiguePenalty = -char.fatigue.toInt().coerceAtMost(2)
        val result = SwadeDiceRoller.rollTrait(
            label = label,
            dieSides = dieSides,
            modifier = bonusModifier + woundPenalty + fatiguePenalty
        )
        _uiState.update { it.copy(lastDiceRoll = result) }
    }

    fun clearDiceRoll() {
        _uiState.update { it.copy(lastDiceRoll = null) }
    }

    fun saveCharacter(onSaved: (String) -> Unit = {}) {
        val currentState = _uiState.value
        if (currentState.isSaving) return
        val current = currentState.character
        val lang = AppLanguageHolder.current
        if (current.name.trim().isEmpty()) {
            _uiState.update { it.copy(currentStep = BuilderStep.CONCEPT_ANCESTRY) }
            emitMessage(
                LocalizationCatalog.tr(
                    key = "model_builder_err_enter_name",
                    defaultEn = "Enter character name before creating",
                    legacyRu = "Введите имя персонажа перед созданием",
                    lang = lang
                )
            )
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val finalized = InventoryContainers.ensureFinishedState(current)
            val res = repository.createCharacter(finalized)
            res.onSuccess { newId ->
                val reloaded = repository.getCharacter(newId).getOrNull()
                _uiState.update {
                    it.copy(
                        character = reloaded ?: finalized.copy(id = newId),
                        isSaving = false
                    )
                }
                emitMessage(
                    LocalizationCatalog.tr(
                        key = "model_builder_msg_char_created",
                        defaultEn = "Character created and saved to JSON",
                        legacyRu = "Персонаж создан и сохранён в JSON",
                        lang = lang
                    )
                )
                onSaved(newId)
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false) }
                emitError(
                    err.localizedMessage ?: LocalizationCatalog.tr(
                        key = "model_builder_err_create_char",
                        defaultEn = "Failed to create character",
                        legacyRu = "Не удалось создать персонажа",
                        lang = lang
                    )
                )
            }
        }
    }
}
