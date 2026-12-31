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
                val objects = parsedRoot.mapNotNull { it.asStringKeyedMapOrNull() }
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
        val badgeColorHex = CustomBadgeColors.resolveBadgeColorHex(badgeText, rawColor)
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
        return capped.mapNotNull { it.asStringKeyedMapOrNull() }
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

    fun toJson(pkg: CustomModulePackage): String = CustomModuleJsonWriter.toJson(pkg)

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

    private fun Any?.asStringKeyedMapOrNull(): Map<String, Any?>? {
        val raw = this as? Map<*, *> ?: return null
        val out = LinkedHashMap<String, Any?>(raw.size)
        for ((key, value) in raw) {
            if (key is String) {
                out[key] = value
            }
        }
        return out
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

    internal fun abilityToJson(a: SwadeAbilityDef): LinkedHashMap<String, Any?> =
        CustomModuleJsonWriter.abilityToJson(a)

    internal fun ancestryToJson(a: SwadeAncestry): LinkedHashMap<String, Any?> =
        CustomModuleJsonWriter.ancestryToJson(a)

    internal fun skillToJson(s: SwadeSkillDef): LinkedHashMap<String, Any?> =
        CustomModuleJsonWriter.skillToJson(s)

    internal fun hindranceToJson(h: SwadeHindranceDef): LinkedHashMap<String, Any?> =
        CustomModuleJsonWriter.hindranceToJson(h)

    internal fun edgeToJson(e: SwadeEdgeDef): LinkedHashMap<String, Any?> =
        CustomModuleJsonWriter.edgeToJson(e)

    internal fun gearToJson(g: SwadeGearDef): LinkedHashMap<String, Any?> =
        CustomModuleJsonWriter.gearToJson(g)

    internal fun powerToJson(p: SwadePowerDef): LinkedHashMap<String, Any?> =
        CustomModuleJsonWriter.powerToJson(p)
}
