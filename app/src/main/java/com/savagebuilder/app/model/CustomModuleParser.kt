package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.JsonSchemaKind
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.data.SchemaVersionHelper

object CustomModuleParser {
    const val SCHEMA_VERSION = 1
    private val MIGRATIONS: Map<Int, (MutableMap<String, Any?>) -> Unit> = emptyMap()
    const val MAX_ITEMS_PER_CATEGORY = 500
    const val MAX_TOTAL_ITEMS = 1500
    private const val CORE_NAMESPACE = "swade_core"

    fun parsePreview(
        rawSource: String,
        fileNameHint: String? = null,
        forcedCategory: CustomModuleCategory? = null,
        coreItemIds: Set<String> = SwadeCatalog.coreItemIds(),
        lang: AppLanguage = AppLanguageHolder.current,
        englishReferenceStrings: Map<String, String> = emptyMap()
    ): CustomModuleParsePreview {
        val trimmed = rawSource.trim()
        if (trimmed.isEmpty()) {
            return errorPreview(
                format = CustomModuleImportFormat.UNIFIED_PACKAGE,
                message = LocalizationCatalog.tr(
                    key = "model_mod_err_empty_file",
                    defaultEn = "Selected file is empty",
                    legacyRu = "Выбранный файл пуст",
                    lang = lang
                )
            )
        }

        val parsedRoot = runCatching { SwadeJsonParser.parseAny(trimmed) }.getOrElse { err ->
            val detail = err.localizedMessage ?: LocalizationCatalog.tr(
                key = "model_mod_err_syntax_fallback",
                defaultEn = "parse error",
                legacyRu = "неверный формат",
                lang = lang
            )
            val msg = LocalizationCatalog.tr(
                key = "model_mod_err_syntax",
                defaultEn = "Invalid JSON/JSONC syntax: %1\$s",
                legacyRu = "Ошибка синтаксиса JSON/JSONC: %1\$s",
                lang = lang,
                detail
            )
            return errorPreview(CustomModuleImportFormat.UNIFIED_PACKAGE, msg)
        }

        val warnings = mutableListOf<String>()
        val fallbackName = deriveNameFromFileName(fileNameHint, lang)

        return when (parsedRoot) {
            is Map<*, *> -> {
                @Suppress("UNCHECKED_CAST")
                val rootMap = parsedRoot as Map<String, Any?>
                if (LocalizationParser.isLocalizationPackageRoot(rootMap)) {
                    return LocalizationParser.parsePreviewFromRoot(
                        rawRoot = rootMap,
                        fileNameHint = fileNameHint,
                        lang = lang,
                        englishReferenceStrings = englishReferenceStrings
                    )
                }
                val looksLikePackage = hasPackageKeys(rootMap)
                if (looksLikePackage) {
                    parseUnifiedPackageObject(
                        rawRoot = rootMap,
                        fallbackName = fallbackName,
                        coreItemIds = coreItemIds,
                        warnings = warnings,
                        lang = lang
                    )
                } else {
                    val detected = forcedCategory ?: detectCategoryFromObjects(listOf(rootMap))
                    if (detected == null) {
                        val msg = LocalizationCatalog.tr(
                            key = "model_mod_err_unknown_format",
                            defaultEn = "Could not determine module format or category. Select a category manually.",
                            legacyRu = "Не удалось определить формат или категорию файла. Выберите категорию вручную.",
                            lang = lang
                        )
                        return errorPreview(CustomModuleImportFormat.SINGLE_CATEGORY, msg)
                    }
                    parseSingleCategoryList(
                        items = listOf(rootMap),
                        category = detected,
                        fallbackName = fallbackName,
                        coreItemIds = coreItemIds,
                        warnings = warnings,
                        lang = lang
                    )
                }
            }

            is List<*> -> {
                val objects = parsedRoot.mapNotNull { it as? Map<String, Any?> }
                if (objects.isEmpty()) {
                    val msg = LocalizationCatalog.tr(
                        key = "model_mod_err_empty_array",
                        defaultEn = "JSON array contains no valid item objects",
                        legacyRu = "JSON-массив не содержит корректных объектов",
                        lang = lang
                    )
                    return errorPreview(CustomModuleImportFormat.SINGLE_CATEGORY, msg)
                }
                if (objects.size < parsedRoot.size) {
                    warnings += LocalizationCatalog.tr(
                        key = "model_mod_warn_skipped_array_items",
                        defaultEn = "Skipped %1\$d non-object array entries",
                        legacyRu = "Пропущено некорректных записей в массиве: %1\$d",
                        lang = lang,
                        parsedRoot.size - objects.size
                    )
                }
                val detected = forcedCategory ?: detectCategoryFromObjects(objects)
                if (detected == null) {
                    val msg = LocalizationCatalog.tr(
                        key = "model_mod_err_unknown_array_cat",
                        defaultEn = "Could not auto-detect category for array. Please select a category.",
                        legacyRu = "Не удалось автоматически определить категорию массива. Выберите её вручную.",
                        lang = lang
                    )
                    return CustomModuleParsePreview(
                        format = CustomModuleImportFormat.SINGLE_CATEGORY,
                        detectedCategory = null,
                        suggestedName = fallbackName,
                        suggestedBadgeText = CustomModuleMetadata.suggestBadgeFromName(fallbackName),
                        suggestedBadgeColorHex = CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX,
                        warnings = warnings,
                        errorMessage = msg
                    )
                }
                parseSingleCategoryList(
                    items = objects,
                    category = detected,
                    fallbackName = fallbackName,
                    coreItemIds = coreItemIds,
                    warnings = warnings,
                    lang = lang
                )
            }

            else -> {
                val msg = LocalizationCatalog.tr(
                    key = "model_mod_err_root_type",
                    defaultEn = "Root JSON value must be an object or array",
                    legacyRu = "Корневой элемент JSON должен быть объектом или массивом",
                    lang = lang
                )
                errorPreview(CustomModuleImportFormat.UNIFIED_PACKAGE, msg)
            }
        }
    }

    private fun parseUnifiedPackageObject(
        rawRoot: Map<String, Any?>,
        fallbackName: String,
        coreItemIds: Set<String>,
        warnings: MutableList<String>,
        lang: AppLanguage
    ): CustomModuleParsePreview {
        val (root, schemaCheck) = SchemaVersionHelper.checkAndMigrateMap(
            root = rawRoot,
            kind = JsonSchemaKind.RULE_MODULE,
            currentVersion = SCHEMA_VERSION,
            lang = lang,
            migrations = MIGRATIONS
        )
        warnings.addAll(schemaCheck.warnings)
        @Suppress("UNCHECKED_CAST")
        val metaObj = (root["module"] as? Map<String, Any?>) ?: root
        val rawName = (metaObj["name"] as? String)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: fallbackName
        val rawId = (metaObj["id"] as? String)?.trim().orEmpty()
        val moduleId = buildSafeModuleId(rawId.ifBlank { rawName })
        val rawBadge = (metaObj["badgeText"] as? String)
            ?: (metaObj["badge"] as? String)
            ?: (metaObj["tag"] as? String)
            ?: ""
        val badgeText = CustomBadgeColors.sanitizeBadgeText(rawBadge)
            .ifBlank { CustomModuleMetadata.suggestBadgeFromName(rawName) }
        val rawColor = (metaObj["badgeColorHex"] as? String)
            ?: (metaObj["badgeColor"] as? String)
            ?: (metaObj["color"] as? String)
            ?: CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX
        val badgeColorHex = CustomBadgeColors.normalizeHexColor(rawColor)
            ?: CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX
        val description = (metaObj["description"] as? String).orEmpty().trim().take(600)
        val author = (metaObj["author"] as? String).orEmpty().trim().take(80)
        val enabled = (metaObj["enabled"] as? Boolean) ?: true
        val importedAt = (metaObj["importedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
        val origin = CustomModuleMetadata.normalizeOrigin(metaObj["origin"] as? String)

        val abilities = parseListSafe(
            objects = extractObjectList(root, "abilities", warnings, lang),
            categoryLabel = "abilities",
            warnings = warnings,
            lang = lang
        ) { SwadeCatalogLoader.parseAbilityObject(it, allowSingleLangFallback = true) }

        val ancestries = parseListSafe(
            objects = extractObjectList(root, "ancestries", warnings, lang),
            categoryLabel = "ancestries",
            warnings = warnings,
            lang = lang
        ) { SwadeCatalogLoader.parseAncestryObject(it, allowSingleLangFallback = true) }

        val skills = parseListSafe(
            objects = extractObjectList(root, "skills", warnings, lang),
            categoryLabel = "skills",
            warnings = warnings,
            lang = lang
        ) { SwadeCatalogLoader.parseSkillObject(it, allowSingleLangFallback = true) }

        val hindrances = parseListSafe(
            objects = extractObjectList(root, "hindrances", warnings, lang),
            categoryLabel = "hindrances",
            warnings = warnings,
            lang = lang
        ) { SwadeCatalogLoader.parseHindranceObject(it, allowSingleLangFallback = true) }

        val edges = parseListSafe(
            objects = extractObjectList(root, "edges", warnings, lang),
            categoryLabel = "edges",
            warnings = warnings,
            lang = lang
        ) { SwadeCatalogLoader.parseEdgeObject(it, allowSingleLangFallback = true) }

        val gear = parseGearCombined(root, warnings, lang)

        val powers = parseListSafe(
            objects = extractObjectList(root, "powers", warnings, lang),
            categoryLabel = "powers",
            warnings = warnings,
            lang = lang
        ) { SwadeCatalogLoader.parsePowerObject(it, allowSingleLangFallback = true) }

        val normalized = normalizeAndNamespacePackage(
            rawPackage = CustomModulePackage(
                metadata = CustomModuleMetadata(
                    id = moduleId,
                    name = rawName.take(60),
                    badgeText = badgeText,
                    badgeColorHex = badgeColorHex,
                    enabled = enabled,
                    importedAt = importedAt,
                    description = description,
                    author = author,
                    origin = origin
                ),
                abilities = abilities,
                ancestries = ancestries,
                skills = skills,
                hindrances = hindrances,
                edges = edges,
                gear = gear,
                powers = powers
            ),
            coreItemIds = coreItemIds,
            warnings = warnings,
            lang = lang
        )

        val counts = normalized.recomputeCounts()
        val finalPkg = normalized.copy(metadata = normalized.metadata.copy(counts = counts))
        if (counts.total == 0) {
            val msg = LocalizationCatalog.tr(
                key = "model_mod_err_no_items",
                defaultEn = "No valid SWADE items found in this module file",
                legacyRu = "В файле модуля не найдено ни одной корректной записи правил",
                lang = lang
            )
            return CustomModuleParsePreview(
                format = CustomModuleImportFormat.UNIFIED_PACKAGE,
                detectedCategory = null,
                suggestedName = finalPkg.metadata.name,
                suggestedBadgeText = finalPkg.metadata.badgeText,
                suggestedBadgeColorHex = finalPkg.metadata.badgeColorHex,
                suggestedDescription = description,
                suggestedAuthor = author,
                counts = counts,
                warnings = warnings,
                errorMessage = msg
            )
        }

        return CustomModuleParsePreview(
            format = CustomModuleImportFormat.UNIFIED_PACKAGE,
            detectedCategory = null,
            suggestedName = finalPkg.metadata.name,
            suggestedBadgeText = finalPkg.metadata.badgeText,
            suggestedBadgeColorHex = finalPkg.metadata.badgeColorHex,
            suggestedDescription = description,
            suggestedAuthor = author,
            counts = counts,
            warnings = warnings,
            errorMessage = null,
            pkg = finalPkg
        )
    }

    private fun parseSingleCategoryList(
        items: List<Map<String, Any?>>,
        category: CustomModuleCategory,
        fallbackName: String,
        coreItemIds: Set<String>,
        warnings: MutableList<String>,
        lang: AppLanguage
    ): CustomModuleParsePreview {
        val moduleId = buildSafeModuleId(fallbackName)
        var abilities = emptyList<SwadeAbilityDef>()
        var ancestries = emptyList<SwadeAncestry>()
        var skills = emptyList<SwadeSkillDef>()
        var hindrances = emptyList<SwadeHindranceDef>()
        var edges = emptyList<SwadeEdgeDef>()
        var gear = emptyList<SwadeGearDef>()
        var powers = emptyList<SwadePowerDef>()

        when (category) {
            CustomModuleCategory.ABILITIES -> abilities = parseListSafe(items, "abilities", warnings, lang) {
                SwadeCatalogLoader.parseAbilityObject(it, allowSingleLangFallback = true)
            }
            CustomModuleCategory.ANCESTRIES -> ancestries = parseListSafe(items, "ancestries", warnings, lang) {
                SwadeCatalogLoader.parseAncestryObject(it, allowSingleLangFallback = true)
            }
            CustomModuleCategory.SKILLS -> skills = parseListSafe(items, "skills", warnings, lang) {
                SwadeCatalogLoader.parseSkillObject(it, allowSingleLangFallback = true)
            }
            CustomModuleCategory.HINDRANCES -> hindrances = parseListSafe(items, "hindrances", warnings, lang) {
                SwadeCatalogLoader.parseHindranceObject(it, allowSingleLangFallback = true)
            }
            CustomModuleCategory.EDGES -> edges = parseListSafe(items, "edges", warnings, lang) {
                SwadeCatalogLoader.parseEdgeObject(it, allowSingleLangFallback = true)
            }
            CustomModuleCategory.GEAR -> gear = parseListSafe(items, "gear", warnings, lang) {
                SwadeCatalogLoader.parseGearObject(it, allowSingleLangFallback = true)
            }
            CustomModuleCategory.POWERS -> powers = parseListSafe(items, "powers", warnings, lang) {
                SwadeCatalogLoader.parsePowerObject(it, allowSingleLangFallback = true)
            }
        }

        val normalized = normalizeAndNamespacePackage(
            rawPackage = CustomModulePackage(
                metadata = CustomModuleMetadata(
                    id = moduleId,
                    name = fallbackName.take(60),
                    badgeText = CustomModuleMetadata.suggestBadgeFromName(fallbackName),
                    badgeColorHex = CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX,
                    enabled = true,
                    importedAt = System.currentTimeMillis()
                ),
                abilities = abilities,
                ancestries = ancestries,
                skills = skills,
                hindrances = hindrances,
                edges = edges,
                gear = gear,
                powers = powers
            ),
            coreItemIds = coreItemIds,
            warnings = warnings,
            lang = lang
        )
        val counts = normalized.recomputeCounts()
        val finalPkg = normalized.copy(metadata = normalized.metadata.copy(counts = counts))

        if (counts.total == 0) {
            val msg = LocalizationCatalog.tr(
                key = "model_mod_err_cat_parse",
                defaultEn = "Could not parse any valid %1\$s entries from file",
                legacyRu = "Не удалось прочитать корректные записи категории «%1\$s»",
                lang = lang,
                category.title(lang)
            )
            return CustomModuleParsePreview(
                format = CustomModuleImportFormat.SINGLE_CATEGORY,
                detectedCategory = category,
                suggestedName = finalPkg.metadata.name,
                suggestedBadgeText = finalPkg.metadata.badgeText,
                suggestedBadgeColorHex = finalPkg.metadata.badgeColorHex,
                counts = counts,
                warnings = warnings,
                errorMessage = msg
            )
        }

        return CustomModuleParsePreview(
            format = CustomModuleImportFormat.SINGLE_CATEGORY,
            detectedCategory = category,
            suggestedName = finalPkg.metadata.name,
            suggestedBadgeText = finalPkg.metadata.badgeText,
            suggestedBadgeColorHex = finalPkg.metadata.badgeColorHex,
            counts = counts,
            warnings = warnings,
            errorMessage = null,
            pkg = finalPkg
        )
    }

    private fun parseGearCombined(
        root: Map<String, Any?>,
        warnings: MutableList<String>,
        lang: AppLanguage
    ): List<SwadeGearDef> {
        val gearKeys = listOf("gear", "gear_melee", "gear_ranged", "gear_armor", "gear_misc")
        val combined = mutableListOf<Map<String, Any?>>()
        for (key in gearKeys) {
            combined.addAll(extractObjectList(root, key, warnings, lang))
        }
        return parseListSafe(combined, "gear", warnings, lang) {
            SwadeCatalogLoader.parseGearObject(it, allowSingleLangFallback = true)
        }
    }

    private fun extractObjectList(
        root: Map<String, Any?>,
        key: String,
        warnings: MutableList<String>,
        lang: AppLanguage
    ): List<Map<String, Any?>> {
        val raw = root[key] ?: return emptyList()
        val list = raw as? List<*> ?: run {
            warnings += LocalizationCatalog.tr(
                key = "model_mod_warn_not_array",
                defaultEn = "Field '%1\$s' is not an array and was ignored",
                legacyRu = "Поле '%1\$s' не является массивом и пропущено",
                lang = lang,
                key
            )
            return emptyList()
        }
        val capped = if (list.size > MAX_ITEMS_PER_CATEGORY) {
            warnings += LocalizationCatalog.tr(
                key = "model_mod_warn_cat_limit",
                defaultEn = "Category '%1\$s' exceeded limit of %2\$d items and was truncated",
                legacyRu = "Категория '%1\$s' превысила лимит %2\$d записей и была обрезана",
                lang = lang,
                key,
                MAX_ITEMS_PER_CATEGORY
            )
            list.take(MAX_ITEMS_PER_CATEGORY)
        } else {
            list
        }
        return capped.mapNotNull { it as? Map<String, Any?> }
    }

    private fun <T> parseListSafe(
        objects: List<Map<String, Any?>>,
        categoryLabel: String,
        warnings: MutableList<String>,
        lang: AppLanguage,
        parser: (Map<String, Any?>) -> T
    ): List<T> {
        if (objects.isEmpty()) return emptyList()
        val limited = if (objects.size > MAX_ITEMS_PER_CATEGORY) {
            warnings += LocalizationCatalog.tr(
                key = "model_mod_warn_cat_truncated",
                defaultEn = "Category '%1\$s' truncated to %2\$d items",
                legacyRu = "Категория '%1\$s' ограничена до %2\$d записей",
                lang = lang,
                categoryLabel,
                MAX_ITEMS_PER_CATEGORY
            )
            objects.take(MAX_ITEMS_PER_CATEGORY)
        } else {
            objects
        }
        return buildList(limited.size) {
            limited.forEachIndexed { idx, obj ->
                runCatching { parser(obj) }
                    .onSuccess { add(it) }
                    .onFailure { err ->
                        val itemId = (obj["id"] as? String)?.takeIf { it.isNotBlank() } ?: "#${idx + 1}"
                        val errMsg = err.message ?: LocalizationCatalog.tr(
                            key = "model_mod_warn_invalid_entry",
                            defaultEn = "invalid entry",
                            legacyRu = "ошибка формата",
                            lang = lang
                        )
                        warnings += LocalizationCatalog.tr(
                            key = "model_mod_warn_skipped_item",
                            defaultEn = "Skipped %1\$s[%2\$s]: %3\$s",
                            legacyRu = "Пропущено %1\$s[%2\$s]: %3\$s",
                            lang = lang,
                            categoryLabel,
                            itemId,
                            errMsg
                        )
                    }
            }
        }
    }

    private fun normalizeAndNamespacePackage(
        rawPackage: CustomModulePackage,
        coreItemIds: Set<String>,
        warnings: MutableList<String>,
        lang: AppLanguage
    ): CustomModulePackage {
        val moduleId = buildSafeModuleId(rawPackage.metadata.id)
        val idRemap = mutableMapOf<String, String>()
        var renamedCoreCollisions = 0

        fun resolveItemId(rawId: String): String {
            val trimmed = rawId.trim()
            val needsNamespace = trimmed.startsWith("$CORE_NAMESPACE:") ||
                trimmed in coreItemIds ||
                !trimmed.contains(':')
            val candidate = if (needsNamespace) {
                val localPart = trimmed.substringAfter(':').ifBlank { "item" }
                    .replace(Regex("[^a-zA-Z0-9_.-]"), "_")
                if (trimmed.startsWith("$CORE_NAMESPACE:") || trimmed in coreItemIds) {
                    renamedCoreCollisions++
                }
                "$moduleId:$localPart"
            } else {
                trimmed
            }
            if (candidate != trimmed) {
                idRemap[trimmed] = candidate
            }
            return candidate
        }

        fun <T> dedup(items: List<T>, categoryLabel: String, idOf: (T) -> String): List<T> {
            val seen = HashSet<String>(items.size)
            val out = mutableListOf<T>()
            for (item in items) {
                val id = idOf(item)
                if (seen.add(id)) {
                    out.add(item)
                } else {
                    warnings += LocalizationCatalog.tr(
                        key = "model_mod_warn_duplicate_id",
                        defaultEn = "Duplicate %1\$s id '%2\$s' ignored",
                        legacyRu = "Дубликат ID '%2\$s' в категории %1\$s пропущен",
                        lang = lang,
                        categoryLabel,
                        id
                    )
                }
            }
            return out
        }

        // First pass: assign safe IDs for every entity so cross-references inside this package can remap.
        val mappedAbilities = dedup(
            rawPackage.abilities.map { it.copy(id = resolveItemId(it.id)) },
            "abilities"
        ) { it.id }

        val mappedSkills = dedup(
            rawPackage.skills.map { it.copy(id = resolveItemId(it.id)) },
            "skills"
        ) { it.id }

        val mappedHindrances = dedup(
            rawPackage.hindrances.map { it.copy(id = resolveItemId(it.id)) },
            "hindrances"
        ) { it.id }

        val mappedEdges = dedup(
            rawPackage.edges.map { it.copy(id = resolveItemId(it.id)) },
            "edges"
        ) { it.id }

        val mappedGear = dedup(
            rawPackage.gear.map { it.copy(id = resolveItemId(it.id)) },
            "gear"
        ) { it.id }

        val mappedPowers = dedup(
            rawPackage.powers.map { it.copy(id = resolveItemId(it.id)) },
            "powers"
        ) { it.id }

        val mappedAncestries = dedup(
            rawPackage.ancestries.map { it.copy(id = resolveItemId(it.id)) },
            "ancestries"
        ) { it.id }

        if (renamedCoreCollisions > 0) {
            warnings += LocalizationCatalog.tr(
                key = "model_mod_warn_core_collision",
                defaultEn = "Auto-prefixed %1\$d ID(s) that collided with core swade_core:* namespace",
                legacyRu = "Автоматически переименовано ID с конфликтом пространства имён swade_core:*: %1\$d",
                lang = lang,
                renamedCoreCollisions
            )
        }

        fun remapRef(id: String): String = idRemap[id] ?: id

        fun remapEffect(effect: StatEffect): StatEffect {
            if (!effect.key.startsWith("skill:")) return effect
            val skillId = effect.key.removePrefix("skill:")
            val remapped = remapRef(skillId)
            return if (remapped != skillId) effect.copy(key = "skill:$remapped") else effect
        }

        fun remapRequirement(req: EdgeRequirement): EdgeRequirement = when (req) {
            is EdgeRequirement.SkillReq -> req.copy(skillId = remapRef(req.skillId))
            is EdgeRequirement.EdgeReq -> req.copy(edgeId = remapRef(req.edgeId))
            is EdgeRequirement.HindranceReq -> req.copy(hindranceId = remapRef(req.hindranceId))
            is EdgeRequirement.OrReq -> req.copy(children = req.children.map(::remapRequirement))
            is EdgeRequirement.AttrReq,
            is EdgeRequirement.RankReq,
            EdgeRequirement.WildCardReq -> req
        }

        val finalHindrances = mappedHindrances.map { h ->
            h.copy(
                groupId = remapRef(h.groupId),
                effects = h.effects.map(::remapEffect),
                conflictsWithIds = h.conflictsWithIds.map(::remapRef)
            )
        }

        val finalEdges = mappedEdges.map { e ->
            e.copy(
                requirements = e.requirements.map(::remapRequirement),
                effects = e.effects.map(::remapEffect),
                arcaneTradition = e.arcaneTradition?.let { it.copy(skillId = remapRef(it.skillId)) },
                conflictsWithIds = e.conflictsWithIds.map(::remapRef)
            )
        }

        val finalGear = mappedGear.map { g ->
            g.copy(
                effects = g.effects.map(::remapEffect),
                ammoGearIds = g.ammoGearIds.map(::remapRef)
            )
        }

        val finalAncestries = mappedAncestries.map { a ->
            a.copy(
                skillStarts = a.skillStarts.mapKeys { (k, _) -> remapRef(k) },
                skillMaxOverrides = a.skillMaxOverrides.mapKeys { (k, _) -> remapRef(k) },
                racialEdgeIds = a.racialEdgeIds.map(::remapRef),
                racialHindranceIds = a.racialHindranceIds.map(::remapRef),
                skillModifiers = a.skillModifiers.mapKeys { (k, _) -> remapRef(k) },
                disabledCoreSkillIds = a.disabledCoreSkillIds.map(::remapRef),
                racialPowerIds = a.racialPowerIds.map(::remapRef),
                abilities = a.abilities.map { ab ->
                    ab.copy(
                        abilityId = remapRef(ab.abilityId),
                        targetId = ab.targetId?.let(::remapRef),
                        customEffects = ab.customEffects.map(::remapEffect)
                    )
                }
            )
        }

        // Enforce global item cap across all categories
        var remaining = MAX_TOTAL_ITEMS
        fun <T> takeWithinBudget(list: List<T>): List<T> {
            if (remaining <= 0) return emptyList()
            val taken = if (list.size > remaining) list.take(remaining) else list
            remaining -= taken.size
            return taken
        }

        val cappedAncestries = takeWithinBudget(finalAncestries)
        val cappedAbilities = takeWithinBudget(mappedAbilities)
        val cappedSkills = takeWithinBudget(mappedSkills)
        val cappedHindrances = takeWithinBudget(finalHindrances)
        val cappedEdges = takeWithinBudget(finalEdges)
        val cappedGear = takeWithinBudget(finalGear)
        val cappedPowers = takeWithinBudget(mappedPowers)

        if (remaining == 0 &&
            (finalAncestries.size + mappedAbilities.size + mappedSkills.size +
                finalHindrances.size + finalEdges.size + finalGear.size + mappedPowers.size) > MAX_TOTAL_ITEMS
        ) {
            warnings += LocalizationCatalog.tr(
                key = "model_mod_warn_total_limit",
                defaultEn = "Module exceeded %1\$d total items and extra entries were omitted",
                legacyRu = "Модуль превысил лимит %1\$d элементов; лишние записи не загружены",
                lang = lang,
                MAX_TOTAL_ITEMS
            )
        }

        return rawPackage.copy(
            metadata = rawPackage.metadata.copy(id = moduleId),
            abilities = cappedAbilities,
            ancestries = cappedAncestries,
            skills = cappedSkills,
            hindrances = cappedHindrances,
            edges = cappedEdges,
            gear = cappedGear,
            powers = cappedPowers
        )
    }

    fun toJson(pkg: CustomModulePackage): String {
        val counts = pkg.recomputeCounts()
        val meta = pkg.metadata.copy(counts = counts)
        val root = JsonObj().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put(
                "module",
                JsonObj().apply {
                    put("id", meta.id)
                    put("name", meta.name)
                    put("badgeText", meta.badgeText)
                    put("badgeColorHex", meta.badgeColorHex)
                    put("enabled", meta.enabled)
                    put("importedAt", meta.importedAt)
                    if (meta.origin != CustomModuleMetadata.MODULE_ORIGIN_IMPORTED) {
                        put("origin", meta.origin)
                    }
                    if (meta.description.isNotBlank()) put("description", meta.description)
                    if (meta.author.isNotBlank()) put("author", meta.author)
                }
            )
            if (pkg.abilities.isNotEmpty()) put("abilities", JsonArr(pkg.abilities.map(::abilityToJson)))
            if (pkg.ancestries.isNotEmpty()) put("ancestries", JsonArr(pkg.ancestries.map(::ancestryToJson)))
            if (pkg.skills.isNotEmpty()) put("skills", JsonArr(pkg.skills.map(::skillToJson)))
            if (pkg.hindrances.isNotEmpty()) put("hindrances", JsonArr(pkg.hindrances.map(::hindranceToJson)))
            if (pkg.edges.isNotEmpty()) put("edges", JsonArr(pkg.edges.map(::edgeToJson)))
            if (pkg.gear.isNotEmpty()) put("gear", JsonArr(pkg.gear.map(::gearToJson)))
            if (pkg.powers.isNotEmpty()) put("powers", JsonArr(pkg.powers.map(::powerToJson)))
        }
        return SwadeJsonWriter.format(root)
    }

    private fun hasPackageKeys(map: Map<String, Any?>): Boolean {
        val packageKeys = setOf(
            "module", "abilities", "ancestries", "skills", "hindrances",
            "edges", "gear", "gear_melee", "gear_ranged", "gear_armor", "gear_misc", "powers"
        )
        return map.keys.any { it in packageKeys }
    }

    private fun detectCategoryFromObjects(objects: List<Map<String, Any?>>): CustomModuleCategory? {
        val sample = objects.firstOrNull() ?: return null
        return when {
            sample.containsKey("linkedAttribute") -> CustomModuleCategory.SKILLS
            sample.containsKey("level") && (sample["level"] == "minor" || sample["level"] == "major") ->
                CustomModuleCategory.HINDRANCES
            sample.containsKey("requirements") || sample.containsKey("reqSummaryRu") ||
                sample.containsKey("reqSummaryEn") || sample.containsKey("arcaneTradition") ->
                CustomModuleCategory.EDGES
            sample.containsKey("ppCost") || sample.containsKey("isCombat") ||
                sample.containsKey("castOptions") -> CustomModuleCategory.POWERS
            sample.containsKey("attributeStarts") || sample.containsKey("abilities") ||
                sample.containsKey("summaryRu") && !sample.containsKey("ppCost") && !sample.containsKey("cost") ->
                CustomModuleCategory.ANCESTRIES
            sample.containsKey("cost") && sample.containsKey("category") -> CustomModuleCategory.GEAR
            sample.containsKey("costPointsLabel") || sample.containsKey("origin") ->
                CustomModuleCategory.ABILITIES
            else -> null
        }
    }

    private fun buildSafeModuleId(raw: String): String {
        val cleaned = SwadeIdUtils.transliterateCyrillicToAscii(raw)
            .trim()
            .lowercase()
            .replace(Regex("[^a-z0-9_]+"), "_")
            .trim('_')
            .take(36)
        val base = when {
            cleaned.isBlank() -> "module_${System.currentTimeMillis() % 100_000}"
            cleaned == CORE_NAMESPACE || cleaned.startsWith("${CORE_NAMESPACE}_") -> "mod_$cleaned"
            else -> cleaned
        }
        return if (base.startsWith("custom_")) base else "custom_$base"
    }

    private fun deriveNameFromFileName(fileNameHint: String?, lang: AppLanguage): String {
        val stem = fileNameHint
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            ?.replace('_', ' ')
            ?.trim()
            ?.take(60)
        return if (!stem.isNullOrBlank()) {
            stem
        } else {
            LocalizationCatalog.tr(
                key = "model_mod_default_name",
                defaultEn = "Custom Module",
                legacyRu = "Пользовательский модуль",
                lang = lang
            )
        }
    }

    private fun errorPreview(format: CustomModuleImportFormat, message: String): CustomModuleParsePreview =
        CustomModuleParsePreview(
            format = format,
            detectedCategory = null,
            suggestedName = "",
            suggestedBadgeText = "",
            suggestedBadgeColorHex = CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX,
            errorMessage = message
        )

    private fun JsonObj(): LinkedHashMap<String, Any?> = linkedMapOf()

    private fun JsonArr(items: List<Any?>): List<Any?> = items

    private fun effectToJson(e: StatEffect): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("key", e.key)
        put("operator", e.operator)
        put("value", e.value)
    }

    private fun requirementToJson(req: EdgeRequirement): LinkedHashMap<String, Any?> = when (req) {
        is EdgeRequirement.RankReq -> JsonObj().apply {
            put("type", "rank")
            put("minRank", req.minRank.id)
        }
        EdgeRequirement.WildCardReq -> JsonObj().apply {
            put("type", "wild_card")
        }
        is EdgeRequirement.AttrReq -> JsonObj().apply {
            put("type", "attr")
            put("attr", req.attr.id)
            put("minDie", req.minDie)
        }
        is EdgeRequirement.SkillReq -> JsonObj().apply {
            put("type", "skill")
            put("skillId", req.skillId)
            put("minDie", req.minDie)
        }
        is EdgeRequirement.EdgeReq -> JsonObj().apply {
            put("type", "edge")
            put("edgeId", req.edgeId)
        }
        is EdgeRequirement.HindranceReq -> JsonObj().apply {
            put("type", "hindrance")
            put("hindranceId", req.hindranceId)
        }
        is EdgeRequirement.OrReq -> JsonObj().apply {
            put("type", "or")
            put("children", JsonArr(req.children.map(::requirementToJson)))
        }
    }

    internal fun abilityToJson(a: SwadeAbilityDef): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", a.id)
        put("nameRu", a.nameRu)
        put("descriptionRu", a.descriptionRu)
        put("origin", a.origin)
        put("polarity", a.polarity)
        a.maxRepeats?.let { put("maxRepeats", it) }
        put("costPointsLabel", a.costPointsLabel)
        put("effects", JsonArr(a.effects.map(::effectToJson)))
        if (a.nameEn.isNotBlank()) put("nameEn", a.nameEn)
        if (a.descriptionEn.isNotBlank()) put("descriptionEn", a.descriptionEn)
        if (a.costPointsLabelEn.isNotBlank()) put("costPointsLabelEn", a.costPointsLabelEn)
    }

    internal fun ancestryToJson(a: SwadeAncestry): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", a.id)
        put("nameRu", a.nameRu)
        put("summaryRu", a.summaryRu)
        put("attributeStarts", JsonObj().apply {
            a.attributeStarts.forEach { (k, v) -> put(k.id, v) }
        })
        put("attributeMaxOverrides", JsonObj().apply {
            a.attributeMaxOverrides.forEach { (k, v) -> put(k.id, v) }
        })
        put("skillStarts", JsonObj().apply {
            a.skillStarts.forEach { (k, v) -> put(k, v) }
        })
        put("skillMaxOverrides", JsonObj().apply {
            a.skillMaxOverrides.forEach { (k, v) -> put(k, v) }
        })
        put("bonusEdges", a.bonusEdges)
        put("racialEdgeIds", JsonArr(a.racialEdgeIds))
        put("racialHindranceIds", JsonArr(a.racialHindranceIds))
        put("paceModifier", a.paceModifier)
        put("toughnessModifier", a.toughnessModifier)
        put("naturalArmor", a.naturalArmor)
        put("persuasionModifier", a.persuasionModifier)
        put("hasHeritageChoice", a.hasHeritageChoice)
        if (a.parryModifier != 0) put("parryModifier", a.parryModifier)
        if (a.sizeModifier != 0) put("sizeModifier", a.sizeModifier)
        if (a.runningDieModifier != 0) put("runningDieModifier", a.runningDieModifier)
        if (a.skillModifiers.isNotEmpty()) {
            put("skillModifiers", JsonObj().apply {
                a.skillModifiers.forEach { (k, v) -> put(k, v) }
            })
        }
        if (a.attributePenalties.isNotEmpty()) {
            put("attributePenalties", JsonObj().apply {
                a.attributePenalties.forEach { (k, v) -> put(k.id, v) }
            })
        }
        if (a.disabledCoreSkillIds.isNotEmpty()) {
            put("disabledCoreSkillIds", JsonArr(a.disabledCoreSkillIds))
        }
        if (a.racialPowerIds.isNotEmpty()) {
            put("racialPowerIds", JsonArr(a.racialPowerIds))
        }
        put("abilities", JsonArr(a.abilities.map { ab ->
            JsonObj().apply {
                put("abilityId", ab.abilityId)
                put("nameRu", ab.nameRu)
                put("descriptionRu", ab.descriptionRu)
                put("polarity", ab.polarity)
                ab.targetId?.let { put("targetId", it) }
                if (ab.nameEn.isNotBlank()) put("nameEn", ab.nameEn)
                if (ab.descriptionEn.isNotBlank()) put("descriptionEn", ab.descriptionEn)
                ab.naturalWeaponDamageRu?.let { put("naturalWeaponDamageRu", it) }
                ab.naturalWeaponDamageEn?.let { put("naturalWeaponDamageEn", it) }
                if (ab.costPoints != 0) put("costPoints", ab.costPoints)
                ab.maxRepeats?.let { put("maxRepeats", it) }
                ab.tierKey?.let { put("tierKey", it) }
                if (ab.customEffects.isNotEmpty()) {
                    put("customEffects", JsonArr(ab.customEffects.map(::effectToJson)))
                }
                if (ab.isCustomAbility) put("isCustomAbility", true)
            }
        }))
        if (a.nameEn.isNotBlank()) put("nameEn", a.nameEn)
        if (a.summaryEn.isNotBlank()) put("summaryEn", a.summaryEn)
    }

    internal fun skillToJson(s: SwadeSkillDef): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", s.id)
        put("nameRu", s.nameRu)
        put("linkedAttribute", s.linkedAttribute.id)
        put("isCore", s.isCore)
        put("descriptionRu", s.descriptionRu)
        if (s.nameEn.isNotBlank()) put("nameEn", s.nameEn)
        if (s.descriptionEn.isNotBlank()) put("descriptionEn", s.descriptionEn)
    }

    internal fun hindranceToJson(h: SwadeHindranceDef): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", h.id)
        put("groupId", h.groupId)
        put("nameRu", h.nameRu)
        put("level", h.level.id)
        put("descriptionRu", h.descriptionRu)
        h.creationBudget?.let { b ->
            put("creationBudget", JsonObj().apply {
                b.attributePoints?.let { put("attributePoints", it) }
                b.skillPoints?.let { put("skillPoints", it) }
                put("skillPointBonus", b.skillPointBonus)
                b.skillPointBonusAttribute?.let { put("skillPointBonusAttribute", it.id) }
            })
        }
        put("effects", JsonArr(h.effects.map(::effectToJson)))
        if (h.nameEn.isNotBlank()) put("nameEn", h.nameEn)
        if (h.descriptionEn.isNotBlank()) put("descriptionEn", h.descriptionEn)
        if (h.conflictsWithIds.isNotEmpty()) put("conflictsWithIds", JsonArr(h.conflictsWithIds))
    }

    internal fun edgeToJson(e: SwadeEdgeDef): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", e.id)
        put("nameRu", e.nameRu)
        put("category", e.category.id)
        put("requirements", JsonArr(e.requirements.map(::requirementToJson)))
        put("effects", JsonArr(e.effects.map(::effectToJson)))
        put("reqSummaryRu", e.reqSummaryRu)
        put("descriptionRu", e.descriptionRu)
        if (e.nameEn.isNotBlank()) put("nameEn", e.nameEn)
        if (e.reqSummaryEn.isNotBlank()) put("reqSummaryEn", e.reqSummaryEn)
        if (e.descriptionEn.isNotBlank()) put("descriptionEn", e.descriptionEn)
        e.arcaneTradition?.let { t ->
            put("arcaneTradition", JsonObj().apply {
                put("skillId", t.skillId)
                put("startingPowers", t.startingPowers)
                put("startingPp", t.startingPp)
                if (t.nameRu.isNotBlank()) put("nameRu", t.nameRu)
                if (t.nameEn.isNotBlank()) put("nameEn", t.nameEn)
            })
        }
        if (e.conflictsWithIds.isNotEmpty()) put("conflictsWithIds", JsonArr(e.conflictsWithIds))
    }

    private fun gearToJson(g: SwadeGearDef): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", g.id)
        put("nameRu", g.nameRu)
        put("category", g.category.id)
        put("cost", g.cost)
        put("weightKg", g.weightKg)
        put("effects", JsonArr(g.effects.map(::effectToJson)))
        put("descriptionRu", g.descriptionRu)
        put("groupRu", g.groupRu)
        g.damageRu?.let { put("damageRu", it) }
        g.rangeRu?.let { put("rangeRu", it) }
        g.ap?.let { put("ap", it) }
        g.rof?.let { put("rof", it) }
        g.shots?.let { put("shots", it) }
        g.minStr?.let { put("minStr", it) }
        g.coverageRu?.let { put("coverageRu", it) }
        if (g.nameEn.isNotBlank()) put("nameEn", g.nameEn)
        if (g.descriptionEn.isNotBlank()) put("descriptionEn", g.descriptionEn)
        if (g.groupEn.isNotBlank()) put("groupEn", g.groupEn)
        g.damageEn?.let { put("damageEn", it) }
        g.rangeEn?.let { put("rangeEn", it) }
        g.coverageEn?.let { put("coverageEn", it) }
        g.ammoPackSize?.let { put("ammoPackSize", it) }
        if (g.ammoGearIds.isNotEmpty()) put("ammoGearIds", JsonArr(g.ammoGearIds))
        g.handedness?.let { put("handedness", it.id) }
    }

    private fun powerToJson(p: SwadePowerDef): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", p.id)
        put("nameRu", p.nameRu)
        put("nameEn", p.nameEn)
        put("rank", p.rank.id)
        put("ppCost", p.ppCost)
        put("ppCostLabel", p.ppCostLabel)
        put("rangeRu", p.rangeRu)
        put("durationRu", p.durationRu)
        put("requirementsRu", p.requirementsRu)
        put("isCombat", p.isCombat)
        p.damageRu?.let { put("damageRu", it) }
        put("summaryRu", p.summaryRu)
        put("descriptionRu", p.descriptionRu)
        put("modifiersRu", JsonArr(p.modifiersRu))
        put("castOptions", JsonArr(p.castOptions.map { opt ->
            JsonObj().apply {
                put("labelRu", opt.labelRu)
                put("ppCost", opt.ppCost)
                opt.damageOverride?.let { put("damageOverride", it) }
                opt.noteRu?.let { put("noteRu", it) }
                if (opt.labelEn.isNotBlank()) put("labelEn", opt.labelEn)
                opt.noteEn?.let { put("noteEn", it) }
            }
        }))
        p.ppCostLabelEn?.let { put("ppCostLabelEn", it) }
        if (p.rangeEn.isNotBlank()) put("rangeEn", p.rangeEn)
        if (p.durationEn.isNotBlank()) put("durationEn", p.durationEn)
        if (p.requirementsEn.isNotBlank()) put("requirementsEn", p.requirementsEn)
        p.damageEn?.let { put("damageEn", it) }
        if (p.summaryEn.isNotBlank()) put("summaryEn", p.summaryEn)
        if (p.descriptionEn.isNotBlank()) put("descriptionEn", p.descriptionEn)
        if (p.modifiersEn.isNotEmpty()) put("modifiersEn", JsonArr(p.modifiersEn))
    }
}
