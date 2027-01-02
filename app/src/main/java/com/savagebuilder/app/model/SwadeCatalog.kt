package com.savagebuilder.app.model

import android.content.Context
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.CustomModuleRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

import com.savagebuilder.app.data.LocalizationCatalog

data class SwadeHindranceGroup(
    val groupId: String,
    val nameRu: String,
    val minor: SwadeHindranceDef?,
    val major: SwadeHindranceDef?,
    val nameEn: String = ""
) {
    fun name(lang: AppLanguage = AppLanguageHolder.current): String =
        minor?.name(lang)
            ?: major?.name(lang)
            ?: LocalizationCatalog.resolveCatalogField(groupId, { it.name }, nameEn, nameRu, lang)
}

data class SwadeCatalogState(
    val revision: Long,
    val abilities: List<SwadeAbilityDef>,
    val ancestries: List<SwadeAncestry>,
    val skills: List<SwadeSkillDef>,
    val hindrances: List<SwadeHindranceDef>,
    val hindranceGroups: List<SwadeHindranceGroup>,
    val edges: List<SwadeEdgeDef>,
    val gear: List<SwadeGearDef>,
    val powers: List<SwadePowerDef>,
    val constructorCustomAbilities: List<SwadeAbilityDef> = emptyList(),
    val itemBadges: Map<String, ModuleBadgeInfo>,
    val disabledItemIds: Set<String>,
    val coreItemIds: Set<String>,
    val abilityMap: Map<String, SwadeAbilityDef>,
    val ancestryMap: Map<String, SwadeAncestry>,
    val skillMap: Map<String, SwadeSkillDef>,
    val hindranceMap: Map<String, SwadeHindranceDef>,
    val edgeMap: Map<String, SwadeEdgeDef>,
    val gearMap: Map<String, SwadeGearDef>,
    val powerMap: Map<String, SwadePowerDef>
)

object SwadeCatalog {
    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var coreDataCache: SwadeCatalogData? = null

    @Volatile
    private var asyncInitPrepared: Boolean = false

    private val lock = Any()
    private val asyncMutex = Mutex()

    private val fallbackAncestry = SwadeAncestry(
        id = "swade_core:race_human",
        nameRu = "Человек",
        summaryRu = "",
        nameEn = "Human",
        summaryEn = ""
    )

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    private val _catalogState = MutableStateFlow(emptyCatalogState(revision = 0L))
    private val _catalogStateReadOnly: StateFlow<SwadeCatalogState> = _catalogState.asStateFlow()

    val catalogState: StateFlow<SwadeCatalogState>
        get() {
            ensureLazyLoadedIfNeeded()
            return _catalogStateReadOnly
        }

    fun prepareAsyncInitialization(context: Context) {
        val resolved = context.applicationContext ?: context
        synchronized(lock) {
            if (appContext == null) {
                appContext = resolved
            }
            asyncInitPrepared = true
        }
    }

    suspend fun initAsync(context: Context) {
        val resolved = context.applicationContext ?: context
        prepareAsyncInitialization(resolved)
        if (_isLoaded.value) return
        asyncMutex.withLock {
            if (_isLoaded.value) return
            try {
                val core = withContext(Dispatchers.IO) {
                    loadCoreDataLocked(resolved)
                }
                val snapshot = try {
                    CustomModuleRepository.getInstance(resolved).loadCatalogSnapshotAsync()
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    null
                }
                synchronized(lock) {
                    val nextRevision = _catalogState.value.revision + 1L
                    _catalogState.value = buildCatalogState(
                        core = core,
                        customPackages = snapshot?.enabledPackages.orEmpty(),
                        disabledIds = snapshot?.disabledItemIds.orEmpty(),
                        revision = nextRevision
                    )
                    _isLoaded.value = true
                }
            } catch (t: Throwable) {
                synchronized(lock) {
                    if (!_isLoaded.value) {
                        asyncInitPrepared = false
                    }
                }
                throw t
            }
        }
    }

    fun init(context: Context) {
        val resolved = context.applicationContext ?: context
        val alreadyLoadedWithContext = appContext != null && _isLoaded.value
        appContext = resolved
        if (!alreadyLoadedWithContext) {
            reload(resolved)
        }
    }

    fun reload(context: Context? = appContext) {
        synchronized(lock) {
            if (context != null && appContext == null) {
                appContext = context.applicationContext ?: context
            }
            val nextRevision = _catalogState.value.revision + 1L
            _catalogState.value = computeState(context ?: appContext, revision = nextRevision)
            _isLoaded.value = true
        }
    }

    internal fun coreCatalogData(context: Context? = appContext): SwadeCatalogData =
        synchronized(lock) {
            loadCoreDataLocked(context ?: appContext)
        }

    internal fun reloadWithCustomPackages(
        packages: List<CustomModulePackage>,
        disabledIds: Set<String> = emptySet()
    ) {
        synchronized(lock) {
            val core = loadCoreDataLocked(appContext)
            val nextRevision = _catalogState.value.revision + 1L
            _catalogState.value = buildCatalogState(core, packages, disabledIds, nextRevision)
            _isLoaded.value = true
        }
    }

    private fun ensureLazyLoadedIfNeeded() {
        if (_isLoaded.value || asyncInitPrepared) return
        synchronized(lock) {
            if (!_isLoaded.value && !asyncInitPrepared) {
                val nextRevision = _catalogState.value.revision + 1L
                _catalogState.value = computeState(appContext, revision = nextRevision)
                _isLoaded.value = true
            }
        }
    }

    private fun emptyCatalogState(revision: Long): SwadeCatalogState = SwadeCatalogState(
        revision = revision,
        abilities = emptyList(),
        ancestries = emptyList(),
        skills = emptyList(),
        hindrances = emptyList(),
        hindranceGroups = emptyList(),
        edges = emptyList(),
        gear = emptyList(),
        powers = emptyList(),
        constructorCustomAbilities = emptyList(),
        itemBadges = emptyMap(),
        disabledItemIds = emptySet(),
        coreItemIds = emptySet(),
        abilityMap = emptyMap(),
        ancestryMap = emptyMap(),
        skillMap = emptyMap(),
        hindranceMap = emptyMap(),
        edgeMap = emptyMap(),
        gearMap = emptyMap(),
        powerMap = emptyMap()
    )

    private fun computeState(context: Context?, revision: Long): SwadeCatalogState {
        val core = loadCoreDataLocked(context)
        val snapshot = if (context != null) {
            runCatching { CustomModuleRepository.getInstance(context).loadCatalogSnapshot() }
                .getOrNull()
        } else {
            null
        }
        return buildCatalogState(
            core = core,
            customPackages = snapshot?.enabledPackages.orEmpty(),
            disabledIds = snapshot?.disabledItemIds.orEmpty(),
            revision = revision
        )
    }

    @Volatile
    internal var coreLoaderOverrideForTest: ((Context?) -> SwadeCatalogData)? = null

    internal fun resetForTest(clearCoreCache: Boolean = false) {
        synchronized(lock) {
            asyncInitPrepared = false
            _isLoaded.value = false
            _catalogState.value = emptyCatalogState(revision = _catalogState.value.revision + 1L)
            if (clearCoreCache) {
                coreDataCache = null
            }
        }
    }

    private fun loadCoreDataLocked(context: Context?): SwadeCatalogData {
        val cached = coreDataCache
        if (cached != null) return cached
        val loader = coreLoaderOverrideForTest ?: SwadeCatalogLoader::load
        return loader(context).also { coreDataCache = it }
    }

    private fun buildCatalogState(
        core: SwadeCatalogData,
        customPackages: List<CustomModulePackage>,
        disabledIds: Set<String>,
        revision: Long
    ): SwadeCatalogState {
        val coreIds = buildSet {
            core.abilities.forEach { add(it.id) }
            core.ancestries.forEach { add(it.id) }
            core.skills.forEach { add(it.id) }
            core.hindrances.forEach { add(it.id) }
            core.edges.forEach { add(it.id) }
            core.gear.forEach { add(it.id) }
            core.powers.forEach { add(it.id) }
        }

        val badges = linkedMapOf<String, ModuleBadgeInfo>()
        fun <T> mergeUnique(
            coreItems: List<T>,
            customExtractor: (CustomModulePackage) -> List<T>,
            idOf: (T) -> String
        ): List<T> {
            val result = ArrayList<T>(coreItems.size + 16)
            val seen = HashSet<String>(coreItems.size + 16)
            coreItems.forEach { item ->
                if (seen.add(idOf(item))) result.add(item)
            }
            for (pkg in customPackages) {
                val badge = pkg.metadata.toBadgeInfo()
                for (item in customExtractor(pkg)) {
                    val id = idOf(item)
                    if (seen.add(id)) {
                        result.add(item)
                        badges[id] = badge
                    }
                }
            }
            return result
        }

        val mergedAbilities = mergeUnique(core.abilities, { it.abilities }) { it.id }
        val constructorCustomAbilities = buildList {
            val seen = HashSet<String>()
            core.abilities.forEach { seen.add(it.id) }
            for (pkg in customPackages) {
                if (pkg.metadata.origin == CustomModuleMetadata.MODULE_ORIGIN_RACE_CONSTRUCTOR) {
                    continue
                }
                for (ab in pkg.abilities) {
                    if (seen.add(ab.id)) {
                        add(ab)
                    }
                }
            }
        }
        val mergedAncestries = mergeUnique(core.ancestries, { it.ancestries }) { it.id }
        val mergedSkills = mergeUnique(core.skills, { it.skills }) { it.id }
        val mergedHindrances = mergeUnique(core.hindrances, { it.hindrances }) { it.id }
        val mergedEdges = mergeUnique(core.edges, { it.edges }) { it.id }
        val mergedGear = mergeUnique(core.gear, { it.gear }) { it.id }
        val mergedPowers = mergeUnique(core.powers, { it.powers }) { it.id }

        val hindranceGroups = mergedHindrances
            .groupBy { it.groupId }
            .map { (groupId, items) ->
                SwadeHindranceGroup(
                    groupId = groupId,
                    nameRu = items.first().nameRu,
                    minor = items.firstOrNull { it.level == HindranceSeverity.MINOR },
                    major = items.firstOrNull { it.level == HindranceSeverity.MAJOR },
                    nameEn = items.first().nameEn
                )
            }

        return SwadeCatalogState(
            revision = revision,
            abilities = mergedAbilities,
            ancestries = mergedAncestries,
            skills = mergedSkills,
            hindrances = mergedHindrances,
            hindranceGroups = hindranceGroups,
            edges = mergedEdges,
            gear = mergedGear,
            powers = mergedPowers,
            constructorCustomAbilities = constructorCustomAbilities,
            itemBadges = badges,
            disabledItemIds = disabledIds,
            coreItemIds = coreIds,
            abilityMap = mergedAbilities.associateBy { it.id },
            ancestryMap = mergedAncestries.associateBy { it.id },
            skillMap = mergedSkills.associateBy { it.id },
            hindranceMap = mergedHindrances.associateBy { it.id },
            edgeMap = mergedEdges.associateBy { it.id },
            gearMap = mergedGear.associateBy { it.id },
            powerMap = mergedPowers.associateBy { it.id }
        )
    }

    private val current: SwadeCatalogState
        get() {
            ensureLazyLoadedIfNeeded()
            return _catalogState.value
        }

    val abilities: List<SwadeAbilityDef> get() = current.abilities
    val ancestries: List<SwadeAncestry> get() = current.ancestries
    val skills: List<SwadeSkillDef> get() = current.skills
    val hindrances: List<SwadeHindranceDef> get() = current.hindrances
    val hindranceGroups: List<SwadeHindranceGroup> get() = current.hindranceGroups
    val edges: List<SwadeEdgeDef> get() = current.edges
    val gear: List<SwadeGearDef> get() = current.gear
    val powers: List<SwadePowerDef> get() = current.powers

    fun badgeForItem(id: String?): ModuleBadgeInfo? =
        if (id == null) null else current.itemBadges[id]

    fun isKnownDisabledItemId(id: String): Boolean =
        id in current.disabledItemIds

    fun coreItemIds(): Set<String> = current.coreItemIds

    fun ancestryByIdOrNull(id: String): SwadeAncestry? = current.ancestryMap[id]

    fun ancestryById(id: String): SwadeAncestry =
        current.ancestryMap[id] ?: current.ancestries.firstOrNull() ?: fallbackAncestry

    fun effectiveAncestryOrNull(character: SwadeCharacter): SwadeAncestry? {
        val snapshot = character.ancestrySnapshot?.ancestry
        if (character.useEmbeddedAncestrySnapshot && snapshot != null) return snapshot
        return current.ancestryMap[character.ancestryId] ?: snapshot
    }

    fun resolveAncestry(character: SwadeCharacter): SwadeAncestry =
        effectiveAncestryOrNull(character) ?: current.ancestries.firstOrNull() ?: fallbackAncestry

    fun isUsingEmbeddedAncestry(character: SwadeCharacter): Boolean {
        val snapshot = character.ancestrySnapshot ?: return false
        return character.useEmbeddedAncestrySnapshot || current.ancestryMap[character.ancestryId] == null
    }

    fun resolveAbilityForCharacter(character: SwadeCharacter, abilityId: String): SwadeAbilityDef? {
        val fromSnapshot = character.ancestrySnapshot?.customAbilities?.firstOrNull { it.id == abilityId }
        if (isUsingEmbeddedAncestry(character) && fromSnapshot != null) return fromSnapshot
        return current.abilityMap[abilityId] ?: fromSnapshot
    }

    fun isUsingEmbeddedSkill(character: SwadeCharacter, skillId: String): Boolean {
        val snaps = character.traitSnapshots ?: return false
        snaps.skillEntry(skillId) ?: return false
        return skillId in snaps.useEmbeddedIds || current.skillMap[skillId] == null
    }

    fun isUsingEmbeddedHindrance(character: SwadeCharacter, hindranceId: String): Boolean {
        val snaps = character.traitSnapshots ?: return false
        snaps.hindranceEntry(hindranceId) ?: return false
        return hindranceId in snaps.useEmbeddedIds || current.hindranceMap[hindranceId] == null
    }

    fun isUsingEmbeddedEdge(character: SwadeCharacter, edgeId: String): Boolean {
        val snaps = character.traitSnapshots ?: return false
        snaps.edgeEntry(edgeId) ?: return false
        return edgeId in snaps.useEmbeddedIds || current.edgeMap[edgeId] == null
    }

    fun isUsingEmbeddedPower(character: SwadeCharacter, powerId: String): Boolean {
        val snaps = character.traitSnapshots ?: return false
        snaps.powerEntry(powerId) ?: return false
        return powerId in snaps.useEmbeddedIds || current.powerMap[powerId] == null
    }

    fun isUsingEmbeddedGear(character: SwadeCharacter, gearId: String): Boolean {
        val snaps = character.traitSnapshots ?: return false
        snaps.gearEntry(gearId) ?: return false
        return gearId in snaps.useEmbeddedIds || current.gearMap[gearId] == null
    }

    fun isUsingEmbeddedTrait(character: SwadeCharacter, itemId: String): Boolean =
        isUsingEmbeddedSkill(character, itemId) ||
            isUsingEmbeddedHindrance(character, itemId) ||
            isUsingEmbeddedEdge(character, itemId) ||
            isUsingEmbeddedPower(character, itemId) ||
            isUsingEmbeddedGear(character, itemId)

    fun resolveSkill(character: SwadeCharacter, skillId: String): SwadeSkillDef? {
        val snap = character.traitSnapshots?.skillEntry(skillId)?.item
        if (snap != null && skillId in character.traitSnapshots.useEmbeddedIds) return snap
        return current.skillMap[skillId] ?: snap
    }

    fun resolveHindrance(character: SwadeCharacter, hindranceId: String): SwadeHindranceDef? {
        val snap = character.traitSnapshots?.hindranceEntry(hindranceId)?.item
        if (snap != null && hindranceId in character.traitSnapshots.useEmbeddedIds) return snap
        return current.hindranceMap[hindranceId] ?: snap
    }

    fun resolveEdge(character: SwadeCharacter, edgeId: String): SwadeEdgeDef? {
        val snap = character.traitSnapshots?.edgeEntry(edgeId)?.item
        if (snap != null && edgeId in character.traitSnapshots.useEmbeddedIds) return snap
        return current.edgeMap[edgeId] ?: snap
    }

    fun resolvePower(character: SwadeCharacter, powerId: String): SwadePowerDef? {
        val snap = character.traitSnapshots?.powerEntry(powerId)?.item
        if (snap != null && powerId in character.traitSnapshots.useEmbeddedIds) return snap
        return current.powerMap[powerId] ?: snap
    }

    fun resolveGear(character: SwadeCharacter, gearId: String): SwadeGearDef? {
        val snap = character.traitSnapshots?.gearEntry(gearId)?.item
        if (snap != null && gearId in character.traitSnapshots.useEmbeddedIds) return snap
        return current.gearMap[gearId] ?: snap
    }

    fun badgeForCharacterItem(character: SwadeCharacter, itemId: String): ModuleBadgeInfo? {
        current.itemBadges[itemId]?.let { if (!isUsingEmbeddedTrait(character, itemId)) return it }
        val snaps = character.traitSnapshots ?: return current.itemBadges[itemId]
        snaps.skillEntry(itemId)?.toModuleBadgeInfo()?.let { return it }
        snaps.hindranceEntry(itemId)?.toModuleBadgeInfo()?.let { return it }
        snaps.edgeEntry(itemId)?.toModuleBadgeInfo()?.let { return it }
        snaps.powerEntry(itemId)?.toModuleBadgeInfo()?.let { return it }
        snaps.gearEntry(itemId)?.toModuleBadgeInfo()?.let { return it }
        return current.itemBadges[itemId]
    }

    fun badgeForCharacterAncestry(character: SwadeCharacter): ModuleBadgeInfo? {
        if (isUsingEmbeddedAncestry(character)) {
            return character.ancestrySnapshot?.toModuleBadgeInfo()
        }
        return current.itemBadges[character.ancestryId]
            ?: character.ancestrySnapshot?.toModuleBadgeInfo()
    }

    fun skillById(id: String): SwadeSkillDef? = current.skillMap[id]
    fun hindranceById(id: String): SwadeHindranceDef? = current.hindranceMap[id]
    fun edgeById(id: String): SwadeEdgeDef? = current.edgeMap[id]
    fun gearById(id: String): SwadeGearDef? = current.gearMap[id]
    fun abilityById(id: String): SwadeAbilityDef? = current.abilityMap[id]
    fun powerById(id: String): SwadePowerDef? = current.powerMap[id]
}
