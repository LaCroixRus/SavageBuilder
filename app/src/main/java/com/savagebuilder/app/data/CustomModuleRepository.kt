package com.savagebuilder.app.data

import android.content.Context
import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.CustomModuleItemCounts
import com.savagebuilder.app.model.CustomModuleMetadata
import com.savagebuilder.app.model.CustomModulePackage
import com.savagebuilder.app.model.CustomModuleParser
import com.savagebuilder.app.model.LocalizationParser
import com.savagebuilder.app.model.SwadeCatalog
import com.savagebuilder.app.model.runCancellableCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class CustomCatalogSnapshot(
    val enabledPackages: List<CustomModulePackage>,
    val disabledItemIds: Set<String>
)

class CustomModuleRepository(
    private val modulesDir: File,
    private val appContext: Context? = null,
    eagerLoadSync: Boolean = true,
    private val seedBuiltinLocalization: Boolean = (appContext != null)
) {
    private val mutex = Mutex()
    private val diskReadLock = Any()

    @Volatile
    private var isLoaded: Boolean = eagerLoadSync
    private val manifestFile: File get() = File(modulesDir, MANIFEST_FILE_NAME)

    private val modulesFlow = MutableStateFlow(
        if (eagerLoadSync) {
            readAndPrepareManifestSync()
        } else {
            emptyList()
        }
    )

    val modules: StateFlow<List<CustomModuleMetadata>> = modulesFlow.asStateFlow()

    init {
        if (eagerLoadSync) {
            syncLocalizationCatalogFromList(modulesFlow.value)
        }
    }

    suspend fun importModule(
        parsedPackage: CustomModulePackage,
        name: String,
        badgeText: String,
        badgeColorHex: String
    ): Result<CustomModuleMetadata> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureDir()
                ensureLoadedLocked()
                val existing = readManifestSafe()
                val uniqueId = resolveUniqueModuleId(parsedPackage.metadata.id, existing)
                val cleanName = name.trim().take(60)
                    .ifBlank { parsedPackage.metadata.name.ifBlank { "Module" } }
                val cleanBadge = CustomBadgeColors.sanitizeBadgeText(badgeText)
                    .ifBlank { CustomModuleMetadata.suggestBadgeFromName(cleanName) }
                val cleanColor = CustomBadgeColors.normalizeHexColor(badgeColorHex)
                    ?: CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX

                val finalMeta = parsedPackage.metadata.copy(
                    id = uniqueId,
                    name = cleanName,
                    badgeText = cleanBadge,
                    badgeColorHex = cleanColor,
                    enabled = true,
                    importedAt = System.currentTimeMillis(),
                    counts = parsedPackage.recomputeCounts()
                )
                val finalPkg = parsedPackage.copy(metadata = finalMeta)
                writeAtomic(moduleFileForId(uniqueId), CustomModuleParser.toJson(finalPkg))

                val updatedList = sortManifest(existing.filterNot { it.id == uniqueId } + finalMeta)
                writeManifestLocked(updatedList)
                modulesFlow.value = updatedList
                notifyCatalogReloadLocked(updatedList)
                finalMeta
            }
        }
    }

    suspend fun importLocalizationModule(
        parsedLocalization: LocalizationPackage,
        name: String,
        badgeText: String,
        badgeColorHex: String
    ): Result<CustomModuleMetadata> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureDir()
                ensureLoadedLocked()
                val existing = readManifestSafe()
                val rawDesiredId = parsedLocalization.moduleId
                    .takeIf { it != LocalizationCatalogState.BUILTIN_RU_MODULE_ID }
                    ?: "loc_${parsedLocalization.languageCode}"
                val uniqueId = resolveUniqueModuleId(rawDesiredId, existing)
                val cleanName = name.trim().take(60)
                    .ifBlank { parsedLocalization.metadata.name.ifBlank { parsedLocalization.languageName } }
                val cleanBadge = CustomBadgeColors.sanitizeBadgeText(badgeText)
                    .ifBlank { parsedLocalization.shortCode.ifBlank { CustomModuleMetadata.suggestBadgeFromName(cleanName) } }
                val cleanColor = CustomBadgeColors.normalizeHexColor(badgeColorHex)
                    ?: CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX
                val cleanShort = CustomBadgeColors.sanitizeBadgeText(cleanBadge)
                    .uppercase()
                    .ifBlank { parsedLocalization.shortCode }

                val finalMeta = parsedLocalization.metadata.copy(
                    id = uniqueId,
                    name = cleanName,
                    badgeText = cleanBadge,
                    badgeColorHex = cleanColor,
                    enabled = true,
                    importedAt = System.currentTimeMillis(),
                    origin = CustomModuleMetadata.MODULE_ORIGIN_LOCALIZATION,
                    languageCode = LocalizationCatalog.normalizeCode(parsedLocalization.languageCode),
                    languageName = parsedLocalization.languageName.ifBlank { cleanName },
                    shortCode = cleanShort,
                    locUiCount = parsedLocalization.uiStrings.size,
                    locCatalogCount = parsedLocalization.catalog.size
                )
                val finalPkg = parsedLocalization.copy(
                    moduleId = uniqueId,
                    shortCode = cleanShort,
                    metadata = finalMeta
                )
                writeAtomic(moduleFileForId(uniqueId), LocalizationParser.toJson(finalPkg))

                val updatedList = sortManifest(existing.filterNot { it.id == uniqueId } + finalMeta)
                writeManifestLocked(updatedList)
                modulesFlow.value = updatedList
                syncLocalizationCatalogFromList(updatedList)
                finalMeta
            }
        }
    }

    suspend fun setModuleEnabled(moduleId: String, enabled: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                runCatching {
                    ensureLoadedLocked()
                    val existing = readManifestSafe()
                    val target = existing.firstOrNull { it.id == moduleId }
                        ?: error("Module not found: $moduleId")
                    if (target.enabled == enabled) return@runCatching
                    val updatedMeta = target.copy(enabled = enabled)
                    val updatedList = existing.map { if (it.id == moduleId) updatedMeta else it }
                    writeManifestLocked(updatedList)
                    if (target.isLocalizationModule) {
                        if (!target.isBuiltinLocalization) {
                            updateLocalizationHeaderMeta(updatedMeta)
                        }
                        modulesFlow.value = updatedList
                        syncLocalizationCatalogFromList(updatedList)
                    } else {
                        updatePackageHeaderMeta(updatedMeta)
                        modulesFlow.value = updatedList
                        notifyCatalogReloadLocked(updatedList)
                    }
                }
            }
        }

    suspend fun updateModuleMetadata(
        moduleId: String,
        name: String,
        badgeText: String,
        badgeColorHex: String
    ): Result<CustomModuleMetadata> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureLoadedLocked()
                val existing = readManifestSafe()
                val target = existing.firstOrNull { it.id == moduleId }
                    ?: error("Module not found: $moduleId")
                val cleanName = name.trim().take(60).ifBlank { target.name }
                val cleanBadge = CustomBadgeColors.sanitizeBadgeText(badgeText)
                    .ifBlank { CustomModuleMetadata.suggestBadgeFromName(cleanName) }
                val cleanColor = CustomBadgeColors.normalizeHexColor(badgeColorHex)
                    ?: target.badgeColorHex
                val updatedMeta = target.copy(
                    name = cleanName,
                    badgeText = cleanBadge,
                    badgeColorHex = cleanColor,
                    shortCode = if (target.isLocalizationModule) {
                        cleanBadge.uppercase().take(5).ifBlank { target.shortCode }
                    } else {
                        target.shortCode
                    }
                )
                val updatedList = existing.map { if (it.id == moduleId) updatedMeta else it }
                writeManifestLocked(updatedList)
                if (target.isLocalizationModule) {
                    if (!target.isBuiltinLocalization) {
                        updateLocalizationHeaderMeta(updatedMeta)
                    }
                    modulesFlow.value = updatedList
                    syncLocalizationCatalogFromList(updatedList)
                } else {
                    updatePackageHeaderMeta(updatedMeta)
                    modulesFlow.value = updatedList
                    notifyCatalogReloadLocked(updatedList)
                }
                updatedMeta
            }
        }
    }

    suspend fun deleteModule(moduleId: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureLoadedLocked()
                val existing = readManifestSafe()
                val target = existing.firstOrNull { it.id == moduleId }
                if (target?.isBuiltinLocalization == true ||
                    moduleId == LocalizationCatalogState.BUILTIN_RU_MODULE_ID
                ) {
                    error(
                        LocalizationCatalog.tr(
                            key = "modules_loc_builtin_delete_forbidden",
                            defaultEn = "Built-in Russian localization cannot be deleted, only disabled.",
                            legacyRu = "Встроенную русскую локализацию нельзя удалить — только отключить."
                        )
                    )
                }
                val updatedList = existing.filterNot { it.id == moduleId }
                val file = moduleFileForId(moduleId)
                if (file.exists()) {
                    file.delete()
                }
                writeManifestLocked(updatedList)
                modulesFlow.value = updatedList
                if (target?.isLocalizationModule == true) {
                    syncLocalizationCatalogFromList(updatedList)
                } else {
                    notifyCatalogReloadLocked(updatedList)
                }
            }
        }
    }

    suspend fun saveConstructedRaceModule(
        existingModuleId: String?,
        parsedPackage: CustomModulePackage
    ): Result<CustomModuleMetadata> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureDir()
                ensureLoadedLocked()
                val existing = readManifestSafe()
                val targetId = existingModuleId?.takeIf { id -> existing.any { it.id == id } }
                    ?: resolveUniqueModuleId(parsedPackage.metadata.id, existing)
                val cleanName = parsedPackage.metadata.name.trim().take(60).ifBlank { "Custom Race" }
                val currentEnabled = existing.firstOrNull { it.id == targetId }?.enabled ?: true
                val finalMeta = parsedPackage.metadata.copy(
                    id = targetId,
                    name = cleanName,
                    badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
                    badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX,
                    enabled = currentEnabled,
                    importedAt = System.currentTimeMillis(),
                    origin = CustomModuleMetadata.MODULE_ORIGIN_RACE_CONSTRUCTOR,
                    counts = parsedPackage.recomputeCounts()
                )
                val remappedAbilityIds = parsedPackage.abilities.associate { ab ->
                    val suffix = ab.id.substringAfter(':').ifBlank { ab.id }
                    ab.id to "$targetId:$suffix"
                }
                val remappedAbilities = parsedPackage.abilities.map { ab ->
                    ab.copy(id = remappedAbilityIds[ab.id] ?: ab.id)
                }
                val remappedAncestries = parsedPackage.ancestries.map { anc ->
                    val suffix = anc.id.substringAfter(':').ifBlank { "race" }
                    val remappedEntries = anc.abilities.map { entry ->
                        val newAbId = remappedAbilityIds[entry.abilityId] ?: entry.abilityId
                        entry.copy(abilityId = newAbId)
                    }
                    anc.copy(
                        id = "$targetId:$suffix",
                        abilities = remappedEntries
                    )
                }
                val finalPkg = parsedPackage.copy(
                    metadata = finalMeta,
                    abilities = remappedAbilities,
                    ancestries = remappedAncestries
                )
                writeAtomic(moduleFileForId(targetId), CustomModuleParser.toJson(finalPkg))

                val updatedList = sortManifest(existing.filterNot { it.id == targetId } + finalMeta)
                writeManifestLocked(updatedList)
                modulesFlow.value = updatedList
                notifyCatalogReloadLocked(updatedList)
                finalMeta
            }
        }
    }

    suspend fun saveExtractedBundleModule(
        bundle: com.savagebuilder.app.model.MissingEmbeddedBundle,
        name: String,
        badgeText: String,
        badgeColorHex: String,
        forceNewIds: Boolean = false
    ): Result<com.savagebuilder.app.model.ExtractedModuleResult> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCancellableCatching {
                require(!bundle.isEmpty) { "Cannot save an empty trait module" }
                ensureDir()
                ensureLoadedLocked()
                val existing = readManifestSafe()
                val draftPkg = com.savagebuilder.app.model.TraitSnapshotModuleBuilder.buildPackage(
                    bundle = bundle,
                    moduleName = name,
                    badgeText = badgeText,
                    badgeColorHex = badgeColorHex,
                    forceNewIds = forceNewIds
                )
                val targetId = resolveUniqueModuleId(draftPkg.metadata.id, existing)
                val cleanName = draftPkg.metadata.name.trim().take(60).ifBlank { "Custom Traits" }
                val cleanBadge = CustomBadgeColors.sanitizeBadgeText(badgeText)
                    .ifBlank { draftPkg.metadata.badgeText }
                val cleanColor = CustomBadgeColors.normalizeHexColor(badgeColorHex)
                    ?: draftPkg.metadata.badgeColorHex

                val (remappedPkg, extractedResult) = com.savagebuilder.app.model.TraitSnapshotModuleBuilder.remapPackageIds(
                    pkg = draftPkg,
                    targetModuleId = targetId,
                    forceNewIds = forceNewIds,
                    existingAncestryIds = SwadeCatalog.ancestries.mapTo(HashSet()) { it.id },
                    existingAbilityIds = SwadeCatalog.abilities.mapTo(HashSet()) { it.id },
                    existingSkillIds = SwadeCatalog.skills.mapTo(HashSet()) { it.id },
                    existingHindranceIds = SwadeCatalog.hindrances.mapTo(HashSet()) { it.id },
                    existingEdgeIds = SwadeCatalog.edges.mapTo(HashSet()) { it.id },
                    existingGroupIds = SwadeCatalog.hindrances.mapNotNullTo(HashSet()) { h -> h.groupId.takeIf { it.isNotBlank() } }
                )
                val finalMeta = remappedPkg.metadata.copy(
                    id = targetId,
                    name = cleanName,
                    badgeText = cleanBadge,
                    badgeColorHex = cleanColor,
                    enabled = true,
                    importedAt = System.currentTimeMillis()
                )
                val finalPkg = remappedPkg.copy(metadata = finalMeta)
                writeAtomic(moduleFileForId(targetId), CustomModuleParser.toJson(finalPkg))
                val updatedList = sortManifest(existing.filterNot { it.id == targetId } + finalMeta)
                writeManifestLocked(updatedList)
                modulesFlow.value = updatedList
                notifyCatalogReloadLocked(updatedList)
                extractedResult.copy(metadata = finalMeta)
            }
        }
    }

    suspend fun saveConstructedTraitModule(
        existingModuleId: String?,
        parsedPackage: CustomModulePackage
    ): Result<CustomModuleMetadata> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                ensureDir()
                ensureLoadedLocked()
                val existing = readManifestSafe()
                val targetId = existingModuleId?.takeIf { id -> existing.any { it.id == id } }
                    ?: resolveUniqueModuleId(parsedPackage.metadata.id, existing)
                val cleanName = parsedPackage.metadata.name.trim().take(60).ifBlank { "Custom Module" }
                val currentEnabled = existing.firstOrNull { it.id == targetId }?.enabled ?: true
                val normalizedOrigin = CustomModuleMetadata.normalizeOrigin(parsedPackage.metadata.origin)

                val remappedAbilities = parsedPackage.abilities.map { ab ->
                    val suffix = ab.id.substringAfter(':').ifBlank { "ability" }
                    ab.copy(id = "$targetId:$suffix")
                }
                val remappedSkills = parsedPackage.skills.map { s ->
                    val suffix = s.id.substringAfter(':').ifBlank { "skill" }
                    s.copy(id = "$targetId:$suffix")
                }
                val remappedHindrances = parsedPackage.hindrances.map { h ->
                    val suffix = h.id.substringAfter(':').ifBlank { h.level.id }
                    val grpSuffix = h.groupId.substringAfter(':').ifBlank { "grp" }
                    h.copy(
                        id = "$targetId:$suffix",
                        groupId = "$targetId:$grpSuffix"
                    )
                }
                val remappedEdges = parsedPackage.edges.map { e ->
                    val suffix = e.id.substringAfter(':').ifBlank { "edge" }
                    e.copy(id = "$targetId:$suffix")
                }
                val remappedGear = parsedPackage.gear.map { g ->
                    val suffix = g.id.substringAfter(':').ifBlank { "gear" }
                    g.copy(id = "$targetId:$suffix")
                }

                val preFinalPkg = parsedPackage.copy(
                    abilities = remappedAbilities,
                    skills = remappedSkills,
                    hindrances = remappedHindrances,
                    edges = remappedEdges,
                    gear = remappedGear
                )
                val finalMeta = parsedPackage.metadata.copy(
                    id = targetId,
                    name = cleanName,
                    badgeText = CustomBadgeColors.THIRD_PARTY_BADGE_TEXT,
                    badgeColorHex = CustomBadgeColors.THIRD_PARTY_BADGE_COLOR_HEX,
                    enabled = currentEnabled,
                    importedAt = System.currentTimeMillis(),
                    origin = normalizedOrigin,
                    counts = preFinalPkg.recomputeCounts()
                )
                val finalPkg = preFinalPkg.copy(metadata = finalMeta)
                writeAtomic(moduleFileForId(targetId), CustomModuleParser.toJson(finalPkg))

                val updatedList = sortManifest(existing.filterNot { it.id == targetId } + finalMeta)
                writeManifestLocked(updatedList)
                modulesFlow.value = updatedList
                notifyCatalogReloadLocked(updatedList)
                finalMeta
            }
        }
    }

    suspend fun loadPackageForModule(moduleId: String): CustomModulePackage? = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val meta = readManifestSafe().firstOrNull { it.id == moduleId } ?: return@withContext null
            if (meta.isLocalizationModule) return@withContext null
            readPackageFile(meta)
        }
    }

    suspend fun exportModuleJson(moduleId: String): String? = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val meta = readManifestSafe().firstOrNull { it.id == moduleId } ?: return@withContext null
            if (meta.isLocalizationModule) {
                val locPkg = readLocalizationPackage(meta) ?: return@withContext null
                LocalizationParser.toJson(locPkg)
            } else {
                val pkg = readPackageFile(meta) ?: return@withContext null
                CustomModuleParser.toJson(pkg)
            }
        }
    }

    suspend fun prepareShareModuleJsonFile(context: Context, moduleId: String): Result<File> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                runCatching {
                    ensureLoadedLocked()
                    val meta = readManifestSafe().firstOrNull { it.id == moduleId }
                        ?: error("Module not found: $moduleId")
                    val jsonText = if (meta.isLocalizationModule) {
                        val locPkg = readLocalizationPackage(meta)
                            ?: error("Localization module not found: $moduleId")
                        LocalizationParser.toJson(locPkg)
                    } else {
                        val pkg = readPackageFile(meta)
                            ?: error("Module not found: $moduleId")
                        CustomModuleParser.toJson(pkg)
                    }
                    val safeName = meta.name
                        .trim()
                        .lowercase()
                        .replace(Regex("[^a-zа-яё0-9_-]+"), "_")
                        .trim('_')
                        .ifBlank { "custom_module" }
                        .take(40)
                    val shareDir = File(context.cacheDir, "shared_modules").apply {
                        if (!exists()) mkdirs()
                    }
                    shareDir.listFiles()
                        ?.filter { it.isFile && it.name.endsWith(".json") }
                        ?.forEach { it.delete() }
                    val file = File(shareDir, "$safeName.json")
                    writeAtomic(file, jsonText)
                    file
                }
            }
        }

    suspend fun loadCatalogSnapshotAsync(): CustomCatalogSnapshot = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val manifest = readManifestSafe()
            syncLocalizationCatalogFromList(manifest)
            loadCatalogSnapshotLocked(manifest)
        }
    }

    fun loadCatalogSnapshot(): CustomCatalogSnapshot = synchronized(diskReadLock) {
        val manifest = if (!isLoaded) {
            val loaded = readAndPrepareManifestSync()
            modulesFlow.value = loaded
            isLoaded = true
            loaded
        } else {
            readManifestSafe()
        }
        syncLocalizationCatalogFromList(manifest)
        loadCatalogSnapshotLocked(manifest)
    }

    private fun ensureLoadedLocked() {
        if (!isLoaded) {
            val loaded = readAndPrepareManifestSync()
            modulesFlow.value = loaded
            isLoaded = true
            syncLocalizationCatalogFromList(loaded)
        }
    }

    private fun readAndPrepareManifestSync(): List<CustomModuleMetadata> {
        val current = readManifestSafe()
        if (!seedBuiltinLocalization) return current

        val builtinRu = LocalizationCatalog.loadBuiltinRuPackage(appContext) ?: return current
        val existingBuiltin = current.firstOrNull {
            it.id == LocalizationCatalogState.BUILTIN_RU_MODULE_ID
        }
        val expectedMeta = if (existingBuiltin != null) {
            existingBuiltin.copy(
                origin = CustomModuleMetadata.MODULE_ORIGIN_BUILTIN_LOCALIZATION,
                languageCode = LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE,
                languageName = builtinRu.languageName,
                shortCode = existingBuiltin.badgeText.uppercase().ifBlank { builtinRu.shortCode },
                locUiCount = builtinRu.uiStrings.size,
                locCatalogCount = builtinRu.catalog.size
            )
        } else {
            builtinRu.metadata.copy(
                id = LocalizationCatalogState.BUILTIN_RU_MODULE_ID,
                enabled = true,
                origin = CustomModuleMetadata.MODULE_ORIGIN_BUILTIN_LOCALIZATION,
                languageCode = LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE,
                languageName = builtinRu.languageName,
                shortCode = builtinRu.shortCode,
                locUiCount = builtinRu.uiStrings.size,
                locCatalogCount = builtinRu.catalog.size
            )
        }

        if (existingBuiltin == expectedMeta) return current

        val updated = sortManifest(
            current.filterNot { it.id == LocalizationCatalogState.BUILTIN_RU_MODULE_ID } + expectedMeta
        )
        runCatching { writeManifestLocked(updated) }
        return updated
    }

    private fun syncLocalizationCatalogFromList(manifest: List<CustomModuleMetadata>) {
        val enabledLocPackages = manifest
            .filter { it.isLocalizationModule && it.enabled }
            .mapNotNull { readLocalizationPackage(it) }

        val requestedCode = appContext?.let {
            AppSettingsRepository.getInstance(it).settings.value.languageCode
        } ?: LocalizationCatalog.activeLanguageCode

        LocalizationCatalog.syncEnabledPackages(
            packages = enabledLocPackages,
            requestedLanguageCode = requestedCode
        )
        appContext?.let { ctx ->
            AppSettingsRepository.getInstance(ctx).syncAvailableLanguageOrFallback()
        }
    }

    private fun loadCatalogSnapshotLocked(
        manifest: List<CustomModuleMetadata> = readManifestSafe()
    ): CustomCatalogSnapshot {
        if (manifest.isEmpty()) {
            return CustomCatalogSnapshot(emptyList(), emptySet())
        }
        val enabledPackages = mutableListOf<CustomModulePackage>()
        val disabledIds = linkedSetOf<String>()
        for (meta in manifest) {
            if (meta.isLocalizationModule) continue
            val pkg = readPackageFile(meta) ?: continue
            if (meta.enabled) {
                enabledPackages += pkg
            } else {
                disabledIds += pkg.allItemIds()
            }
        }
        return CustomCatalogSnapshot(
            enabledPackages = enabledPackages,
            disabledItemIds = disabledIds
        )
    }

    private fun readLocalizationPackage(meta: CustomModuleMetadata): LocalizationPackage? =
        synchronized(diskReadLock) {
            if (meta.isBuiltinLocalization || meta.id == LocalizationCatalogState.BUILTIN_RU_MODULE_ID) {
                val base = LocalizationCatalog.loadBuiltinRuPackage(appContext) ?: return null
                return base.copy(
                    moduleId = meta.id,
                    shortCode = meta.shortCode.ifBlank { base.shortCode },
                    metadata = meta.copy(
                        locUiCount = base.uiStrings.size,
                        locCatalogCount = base.catalog.size
                    )
                )
            }
            val file = moduleFileForId(meta.id)
            if (!file.isFile) return null
            return runCatching {
                val raw = file.readText(Charsets.UTF_8)
                val parsed = LocalizationParser.parseStandaloneLocalizationPackage(raw) ?: return null
                parsed.copy(
                    moduleId = meta.id,
                    metadata = meta.copy(
                        locUiCount = parsed.uiStrings.size,
                        locCatalogCount = parsed.catalog.size
                    )
                )
            }.getOrNull()
        }

    private fun readPackageFile(meta: CustomModuleMetadata): CustomModulePackage? = synchronized(diskReadLock) {
        if (meta.isLocalizationModule) return null
        val file = moduleFileForId(meta.id)
        if (!file.isFile) return null
        return runCatching {
            val raw = file.readText(Charsets.UTF_8)
            val preview = CustomModuleParser.parsePreview(rawSource = raw)
            val pkg = preview.pkg ?: return null
            pkg.copy(metadata = meta.copy(counts = pkg.recomputeCounts()))
        }.getOrNull()
    }

    private fun updatePackageHeaderMeta(meta: CustomModuleMetadata) {
        val file = moduleFileForId(meta.id)
        if (!file.isFile) return
        runCatching {
            val raw = file.readText(Charsets.UTF_8)
            val root = JSONObject(raw)
            val moduleObj = root.optJSONObject("module") ?: JSONObject()
            moduleObj.put("id", meta.id)
            moduleObj.put("name", meta.name)
            moduleObj.put("badgeText", meta.badgeText)
            moduleObj.put("badgeColorHex", meta.badgeColorHex)
            moduleObj.put("enabled", meta.enabled)
            moduleObj.put("importedAt", meta.importedAt)
            if (meta.origin != CustomModuleMetadata.MODULE_ORIGIN_IMPORTED) {
                moduleObj.put("origin", meta.origin)
            }
            root.put("module", moduleObj)
            writeAtomic(file, root.toString(2))
        }
    }

    private fun updateLocalizationHeaderMeta(meta: CustomModuleMetadata) {
        val file = moduleFileForId(meta.id)
        if (!file.isFile) return
        runCatching {
            val raw = file.readText(Charsets.UTF_8)
            val parsed = LocalizationParser.parseStandaloneLocalizationPackage(raw) ?: return
            val updated = parsed.copy(
                shortCode = meta.shortCode.ifBlank { parsed.shortCode },
                metadata = meta
            )
            writeAtomic(file, LocalizationParser.toJson(updated))
        }
    }

    private fun resolveUniqueModuleId(
        desiredId: String,
        existing: List<CustomModuleMetadata>
    ): String {
        val existingIds = existing.map { it.id }.toSet()
        if (desiredId !in existingIds) return desiredId
        var idx = 2
        while ("${desiredId}_$idx" in existingIds) {
            idx++
        }
        return "${desiredId}_$idx"
    }

    private fun notifyCatalogReloadLocked(manifest: List<CustomModuleMetadata>) {
        syncLocalizationCatalogFromList(manifest)
        if (appContext == null) return
        val snapshot = loadCatalogSnapshotLocked(manifest)
        SwadeCatalog.reloadWithCustomPackages(
            packages = snapshot.enabledPackages,
            disabledIds = snapshot.disabledItemIds
        )
    }

    private fun sortManifest(list: List<CustomModuleMetadata>): List<CustomModuleMetadata> =
        list.sortedWith(
            compareByDescending<CustomModuleMetadata> { it.isBuiltinLocalization }
                .thenByDescending { it.importedAt }
        )

    private fun readManifestSafe(): List<CustomModuleMetadata> = synchronized(diskReadLock) {
        if (!manifestFile.isFile) return emptyList()
        return runCatching {
            val raw = manifestFile.readText(Charsets.UTF_8)
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val name = obj.optString("name", "").trim()
                    if (id.isBlank() || name.isBlank()) continue
                    val badge = CustomBadgeColors.sanitizeBadgeText(obj.optString("badgeText", ""))
                        .ifBlank { CustomModuleMetadata.suggestBadgeFromName(name) }
                    val color = CustomBadgeColors.normalizeHexColor(obj.optString("badgeColorHex", ""))
                        ?: CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX
                    val countsObj = obj.optJSONObject("counts")
                    val counts = if (countsObj != null) {
                        CustomModuleItemCounts(
                            ancestries = countsObj.optInt("ancestries", 0),
                            abilities = countsObj.optInt("abilities", 0),
                            skills = countsObj.optInt("skills", 0),
                            hindrances = countsObj.optInt("hindrances", 0),
                            edges = countsObj.optInt("edges", 0),
                            gear = countsObj.optInt("gear", 0),
                            powers = countsObj.optInt("powers", 0)
                        )
                    } else {
                        CustomModuleItemCounts()
                    }
                    val origin = CustomModuleMetadata.normalizeOrigin(
                        obj.optString("origin", CustomModuleMetadata.MODULE_ORIGIN_IMPORTED)
                    )
                    add(
                        CustomModuleMetadata(
                            id = id,
                            name = name,
                            badgeText = badge,
                            badgeColorHex = color,
                            enabled = obj.optBoolean("enabled", true),
                            importedAt = obj.optLong("importedAt", 0L),
                            description = obj.optString("description", ""),
                            author = obj.optString("author", ""),
                            counts = counts,
                            origin = origin,
                            languageCode = obj.optString("languageCode", ""),
                            languageName = obj.optString("languageName", ""),
                            shortCode = obj.optString("shortCode", ""),
                            locUiCount = obj.optInt("locUiCount", 0),
                            locCatalogCount = obj.optInt("locCatalogCount", 0)
                        )
                    )
                }
            }.let(::sortManifest)
        }.getOrDefault(emptyList())
    }

    private fun writeManifestLocked(list: List<CustomModuleMetadata>) {
        ensureDir()
        val arr = JSONArray().apply {
            list.forEach { meta ->
                put(
                    JSONObject().apply {
                        put("id", meta.id)
                        put("name", meta.name)
                        put("badgeText", meta.badgeText)
                        put("badgeColorHex", meta.badgeColorHex)
                        put("enabled", meta.enabled)
                        put("importedAt", meta.importedAt)
                        if (meta.origin != CustomModuleMetadata.MODULE_ORIGIN_IMPORTED) {
                            put("origin", meta.origin)
                        }
                        if (meta.languageCode.isNotBlank()) put("languageCode", meta.languageCode)
                        if (meta.languageName.isNotBlank()) put("languageName", meta.languageName)
                        if (meta.shortCode.isNotBlank()) put("shortCode", meta.shortCode)
                        if (meta.locUiCount > 0) put("locUiCount", meta.locUiCount)
                        if (meta.locCatalogCount > 0) put("locCatalogCount", meta.locCatalogCount)
                        if (meta.description.isNotBlank()) put("description", meta.description)
                        if (meta.author.isNotBlank()) put("author", meta.author)
                        put(
                            "counts",
                            JSONObject().apply {
                                put("ancestries", meta.counts.ancestries)
                                put("abilities", meta.counts.abilities)
                                put("skills", meta.counts.skills)
                                put("hindrances", meta.counts.hindrances)
                                put("edges", meta.counts.edges)
                                put("gear", meta.counts.gear)
                                put("powers", meta.counts.powers)
                            }
                        )
                    }
                )
            }
        }
        writeAtomic(manifestFile, arr.toString(2))
    }

    private fun ensureDir() {
        if (!modulesDir.exists()) {
            modulesDir.mkdirs()
        }
    }

    private fun moduleFileForId(moduleId: String): File {
        val safe = moduleId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(modulesDir, "$safe.json")
    }

    private fun writeAtomic(target: File, content: String) =
        AtomicFileWriter.writeText(target, content)

    companion object {
        private const val MANIFEST_FILE_NAME = "manifest.json"
        private const val DIR_NAME = "custom_modules"

        @Volatile
        private var instance: CustomModuleRepository? = null

        fun getInstance(context: Context): CustomModuleRepository {
            val appCtx = context.applicationContext ?: context
            LocalizationCatalog.attachContext(appCtx)
            return instance ?: synchronized(this) {
                instance ?: run {
                    val dir = File(appCtx.filesDir, DIR_NAME)
                    CustomModuleRepository(dir, appCtx, eagerLoadSync = false).also { instance = it }
                }
            }
        }
    }
}
