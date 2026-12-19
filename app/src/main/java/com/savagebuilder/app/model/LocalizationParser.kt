package com.savagebuilder.app.model

import android.content.Context
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.JsonSchemaKind
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.data.LocalizationCatalogState
import com.savagebuilder.app.data.LocalizationPackage
import com.savagebuilder.app.data.LocalizationPreviewInfo
import com.savagebuilder.app.data.LocalizedAbilityEntry
import com.savagebuilder.app.data.LocalizedCastOptionEntry
import com.savagebuilder.app.data.LocalizedCatalogEntry
import com.savagebuilder.app.data.ModelStrings
import com.savagebuilder.app.data.SchemaVersionHelper
import java.lang.reflect.Modifier

object LocalizationParser {
    private val FORMAT_SPECIFIER_REGEX = Regex("%(\\d+\\$)?[-#+ 0,(]*\\d*(\\.\\d+)?[a-zA-Z%]")
    private val MIGRATIONS: Map<Int, (MutableMap<String, Any?>) -> Unit> = emptyMap()

    private val englishStringResourceFields: List<Pair<String, Int>> by lazy {
        R.string::class.java.fields.mapNotNull { field ->
            if (Modifier.isStatic(field.modifiers) && field.type == Int::class.javaPrimitiveType) {
                val key = field.name
                if (key != "app_name") {
                    runCatching { key to field.getInt(null) }.getOrNull()
                } else null
            } else null
        }
    }

    private val englishPluralResourceFields: List<Pair<String, Int>> by lazy {
        com.savagebuilder.app.R.plurals::class.java.fields.mapNotNull { field ->
            if (Modifier.isStatic(field.modifiers) && field.type == Int::class.javaPrimitiveType) {
                runCatching { field.name to field.getInt(null) }.getOrNull()
            } else null
        }
    }

    fun isLocalizationPackageRoot(root: Map<String, Any?>): Boolean {
        val format = (root["format"] as? String)?.trim().orEmpty()
        if (format.equals("localization", ignoreCase = true)) return true
        @Suppress("UNCHECKED_CAST")
        val metaObj = root["module"] as? Map<String, Any?>
        val origin = (metaObj?.get("origin") as? String)?.trim().orEmpty()
        if (origin in CustomModuleMetadata.LOCALIZATION_ORIGINS) return true
        val hasLocPayload = root["uiStrings"] is Map<*, *> ||
            root["uiPlurals"] is Map<*, *> ||
            root["catalog"] is Map<*, *>
        val hasRuleArrays = listOf("abilities", "ancestries", "skills", "hindrances", "edges", "gear", "powers")
            .any { root[it] is List<*> }
        return hasLocPayload && !hasRuleArrays
    }

    fun parseStandaloneLocalizationPackage(rawSource: String): LocalizationPackage? {
        val parsed = runCatching { SwadeJsonParser.parseAny(rawSource.trim()) }.getOrNull() as? Map<*, *>
            ?: return null
        @Suppress("UNCHECKED_CAST")
        val root = parsed as Map<String, Any?>
        val preview = parsePreviewFromRoot(
            rawRoot = root,
            fileNameHint = null,
            lang = AppLanguage.EN,
            englishReferenceStrings = emptyMap()
        )
        return preview.localizationPreview?.localizationPackage
    }

    fun parsePreviewFromRoot(
        rawRoot: Map<String, Any?>,
        fileNameHint: String? = null,
        lang: AppLanguage = AppLanguageHolder.current,
        englishReferenceStrings: Map<String, String> = LocalizationCatalog.registeredModelEnglishDefaults()
    ): CustomModuleParsePreview {
        val (root, schemaCheck) = SchemaVersionHelper.checkAndMigrateMap(
            root = rawRoot,
            kind = JsonSchemaKind.LOCALIZATION,
            currentVersion = CustomModuleParser.SCHEMA_VERSION,
            lang = lang,
            migrations = MIGRATIONS
        )
        @Suppress("UNCHECKED_CAST")
        val metaObj = (root["module"] as? Map<String, Any?>) ?: root
        val rawOrigin = CustomModuleMetadata.normalizeOrigin(metaObj["origin"] as? String)
        val rawId = (metaObj["id"] as? String)?.trim().orEmpty()
        val isBuiltinRu = rawOrigin == CustomModuleMetadata.MODULE_ORIGIN_BUILTIN_LOCALIZATION ||
            rawId == LocalizationCatalogState.BUILTIN_RU_MODULE_ID
        val finalOrigin = if (isBuiltinRu) {
            CustomModuleMetadata.MODULE_ORIGIN_BUILTIN_LOCALIZATION
        } else {
            CustomModuleMetadata.MODULE_ORIGIN_LOCALIZATION
        }

        val rawLangCode = (metaObj["languageCode"] as? String)
            ?: (root["languageCode"] as? String)
            ?: ""
        val languageCode = rawLangCode.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "")
        if (languageCode.isBlank()) {
            val msg = LocalizationCatalog.tr(
                key = "model_loc_err_missing_code",
                defaultEn = "Localization file must define a non-empty \"languageCode\" (e.g. \"de\", \"es\", \"fr\")",
                legacyRu = "Файл локализации должен содержать поле \"languageCode\" (например \"de\", \"es\", \"fr\")",
                lang = lang
            )
            return CustomModuleParsePreview(
                format = CustomModuleImportFormat.LOCALIZATION_PACKAGE,
                detectedCategory = null,
                suggestedName = fileNameHint.orEmpty().ifBlank { "Localization" },
                suggestedBadgeText = "LOC",
                suggestedBadgeColorHex = "#1E88E5",
                errorMessage = msg
            )
        }
        if (languageCode == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) {
            val msg = LocalizationCatalog.tr(
                key = "model_loc_err_en_reserved",
                defaultEn = "English ('en') is the built-in default base and cannot be overridden by a localization module.",
                legacyRu = "Английский ('en') является базовым языком по умолчанию и не может быть перезаписан модулем.",
                lang = lang
            )
            return CustomModuleParsePreview(
                format = CustomModuleImportFormat.LOCALIZATION_PACKAGE,
                detectedCategory = null,
                suggestedName = "English",
                suggestedBadgeText = "EN",
                suggestedBadgeColorHex = "#1E88E5",
                errorMessage = msg
            )
        }

        val languageName = ((metaObj["languageName"] as? String)
            ?: (root["languageName"] as? String)
            ?: languageCode.uppercase()).trim().take(40)
        val rawShort = ((metaObj["shortCode"] as? String)
            ?: (root["shortCode"] as? String)
            ?: languageCode.uppercase()).trim().uppercase()
        val shortCode = rawShort.replace(Regex("[^\\p{L}\\p{N}]"), "").take(5)
            .ifBlank { languageCode.uppercase().take(4) }

        val fallbackTitle = "$languageName ($shortCode)"
        val rawName = ((metaObj["name"] as? String)?.trim()?.takeIf { it.isNotBlank() } ?: fallbackTitle).take(60)
        val moduleId = if (isBuiltinRu) {
            LocalizationCatalogState.BUILTIN_RU_MODULE_ID
        } else {
            val baseSlug = rawId.ifBlank { "loc_$languageCode" }
                .lowercase()
                .replace(Regex("[^a-z0-9_]+"), "_")
                .trim('_')
                .ifBlank { "loc_$languageCode" }
            if (baseSlug == LocalizationCatalogState.BUILTIN_RU_MODULE_ID) "loc_custom_$languageCode" else baseSlug
        }

        val rawBadge = (metaObj["badgeText"] as? String)
            ?: (metaObj["badge"] as? String)
            ?: shortCode
        val badgeText = CustomBadgeColors.sanitizeBadgeText(rawBadge).ifBlank { shortCode }
        val rawColor = (metaObj["badgeColorHex"] as? String)
            ?: (metaObj["badgeColor"] as? String)
            ?: if (isBuiltinRu) "#D4AF37" else "#1E88E5"
        val badgeColorHex = CustomBadgeColors.normalizeHexColor(rawColor) ?: "#1E88E5"
        val description = (metaObj["description"] as? String).orEmpty().trim().take(600)
        val author = (metaObj["author"] as? String).orEmpty().trim().take(80)
        val enabled = (metaObj["enabled"] as? Boolean) ?: true
        val importedAt = (metaObj["importedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()

        val uiStrings = linkedMapOf<String, String>()
        val rawUi = root["uiStrings"] as? Map<*, *>
        rawUi?.forEach { (k, v) ->
            val key = (k as? String)?.trim().orEmpty()
            val value = v as? String
            if (key.isNotBlank() && value != null) {
                uiStrings[key] = value
            }
        }

        val uiPlurals = linkedMapOf<String, Map<String, String>>()
        val rawPlurals = root["uiPlurals"] as? Map<*, *>
        rawPlurals?.forEach { (k, v) ->
            val key = (k as? String)?.trim().orEmpty()
            val formsRaw = v as? Map<*, *>
            if (key.isNotBlank() && formsRaw != null) {
                val forms = linkedMapOf<String, String>()
                formsRaw.forEach { (fk, fv) ->
                    val formKey = (fk as? String)?.trim()?.lowercase().orEmpty()
                    val formVal = fv as? String
                    if (formKey in VALID_PLURAL_QUANTITIES && !formVal.isNullOrBlank()) {
                        forms[formKey] = formVal
                    }
                }
                if (forms.isNotEmpty()) {
                    uiPlurals[key] = forms
                }
            }
        }

        val catalog = linkedMapOf<String, LocalizedCatalogEntry>()
        val rawCatalog = root["catalog"] as? Map<*, *>
        rawCatalog?.forEach { (k, v) ->
            val itemId = (k as? String)?.trim().orEmpty()
            @Suppress("UNCHECKED_CAST")
            val obj = v as? Map<String, Any?>
            if (itemId.isNotBlank() && obj != null) {
                catalog[itemId] = parseCatalogEntry(obj)
            }
        }

        val warnings = schemaCheck.warnings.toMutableList()
        if (uiStrings.isEmpty() && uiPlurals.isEmpty() && catalog.isEmpty()) {
            val msg = LocalizationCatalog.tr(
                key = "model_loc_err_empty_payload",
                defaultEn = "Localization file contains no uiStrings, uiPlurals, or catalog entries",
                legacyRu = "Файл локализации не содержит ключей uiStrings, uiPlurals или записей catalog",
                lang = lang
            )
            return CustomModuleParsePreview(
                format = CustomModuleImportFormat.LOCALIZATION_PACKAGE,
                detectedCategory = null,
                suggestedName = rawName,
                suggestedBadgeText = badgeText,
                suggestedBadgeColorHex = badgeColorHex,
                errorMessage = msg
            )
        }

        if (englishReferenceStrings.isNotEmpty()) {
            uiStrings.forEach { (key, translated) ->
                val expected = englishReferenceStrings[key] ?: return@forEach
                val expectedPlaceholders = extractPlaceholders(expected)
                val actualPlaceholders = extractPlaceholders(translated)
                if (!placeholdersMatch(expectedPlaceholders, actualPlaceholders)) {
                    warnings += LocalizationCatalog.tr(
                        key = "model_loc_warn_placeholder_mismatch",
                        defaultEn = "Placeholder mismatch for \"%1\$s\" (expected %2\$s, got %3\$s)",
                        legacyRu = "Несовпадение подстановок в \"%1\$s\" (ожидалось %2\$s, найдено %3\$s)",
                        lang = lang,
                        key,
                        expectedPlaceholders.toString(),
                        actualPlaceholders.toString()
                    )
                }
            }
        }

        val meta = CustomModuleMetadata(
            id = moduleId,
            name = rawName,
            badgeText = badgeText,
            badgeColorHex = badgeColorHex,
            enabled = enabled,
            importedAt = importedAt,
            description = description,
            author = author,
            counts = CustomModuleItemCounts(),
            origin = finalOrigin,
            languageCode = languageCode,
            languageName = languageName,
            shortCode = shortCode,
            locUiCount = uiStrings.size,
            locCatalogCount = catalog.size
        )

        val locPkg = LocalizationPackage(
            moduleId = moduleId,
            languageCode = languageCode,
            languageName = languageName,
            shortCode = shortCode,
            metadata = meta,
            uiStrings = uiStrings,
            uiPlurals = uiPlurals,
            catalog = catalog
        )

        return CustomModuleParsePreview(
            format = CustomModuleImportFormat.LOCALIZATION_PACKAGE,
            detectedCategory = null,
            suggestedName = meta.name,
            suggestedBadgeText = meta.badgeText,
            suggestedBadgeColorHex = meta.badgeColorHex,
            suggestedDescription = meta.description,
            suggestedAuthor = meta.author,
            counts = CustomModuleItemCounts(),
            warnings = warnings,
            errorMessage = null,
            pkg = null,
            localizationPreview = LocalizationPreviewInfo(
                languageCode = languageCode,
                languageName = languageName,
                shortCode = shortCode,
                uiStringCount = uiStrings.size,
                catalogEntryCount = catalog.size,
                localizationPackage = locPkg,
                uiPluralCount = uiPlurals.size
            )
        )
    }

    private fun parseCatalogEntry(obj: Map<String, Any?>): LocalizedCatalogEntry {
        val modifiers = (obj["modifiers"] as? List<*>)
            ?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } }
            .orEmpty()

        val castOptions = (obj["castOptions"] as? List<*>)?.map { item ->
            @Suppress("UNCHECKED_CAST")
            val optMap = item as? Map<String, Any?>
            LocalizedCastOptionEntry(
                label = (optMap?.get("label") as? String)?.takeIf { it.isNotBlank() },
                note = (optMap?.get("note") as? String)?.takeIf { it.isNotBlank() }
            )
        }.orEmpty()

        val abilitiesList = mutableListOf<LocalizedAbilityEntry>()
        val abilitiesById = linkedMapOf<String, LocalizedAbilityEntry>()
        when (val rawAbilities = obj["abilities"]) {
            is List<*> -> {
                rawAbilities.forEach { item ->
                    @Suppress("UNCHECKED_CAST")
                    val abMap = item as? Map<String, Any?>
                    val entry = LocalizedAbilityEntry(
                        name = (abMap?.get("name") as? String)?.takeIf { it.isNotBlank() },
                        description = (abMap?.get("description") as? String)?.takeIf { it.isNotBlank() },
                        naturalWeaponDamage = (abMap?.get("naturalWeaponDamage") as? String)?.takeIf { it.isNotBlank() }
                    )
                    abilitiesList += entry
                    val abId = (abMap?.get("abilityId") as? String)?.trim().orEmpty()
                    if (abId.isNotBlank()) {
                        abilitiesById[abId] = entry
                    }
                }
            }
            is Map<*, *> -> {
                rawAbilities.forEach { (k, v) ->
                    val abId = (k as? String)?.trim().orEmpty()
                    @Suppress("UNCHECKED_CAST")
                    val abMap = v as? Map<String, Any?>
                    if (abId.isNotBlank() && abMap != null) {
                        abilitiesById[abId] = LocalizedAbilityEntry(
                            name = (abMap["name"] as? String)?.takeIf { it.isNotBlank() },
                            description = (abMap["description"] as? String)?.takeIf { it.isNotBlank() },
                            naturalWeaponDamage = (abMap["naturalWeaponDamage"] as? String)?.takeIf { it.isNotBlank() }
                        )
                    }
                }
            }
        }

        @Suppress("UNCHECKED_CAST")
        val arcaneTraditionObj = obj["arcaneTradition"] as? Map<String, Any?>
        val arcaneTraditionName = ((obj["arcaneTraditionName"] as? String)
            ?: (arcaneTraditionObj?.get("name") as? String))?.takeIf { it.isNotBlank() }

        return LocalizedCatalogEntry(
            name = (obj["name"] as? String)?.takeIf { it.isNotBlank() },
            description = (obj["description"] as? String)?.takeIf { it.isNotBlank() },
            summary = (obj["summary"] as? String)?.takeIf { it.isNotBlank() },
            reqSummary = (obj["reqSummary"] as? String)?.takeIf { it.isNotBlank() },
            group = (obj["group"] as? String)?.takeIf { it.isNotBlank() },
            damage = (obj["damage"] as? String)?.takeIf { it.isNotBlank() },
            range = (obj["range"] as? String)?.takeIf { it.isNotBlank() },
            duration = (obj["duration"] as? String)?.takeIf { it.isNotBlank() },
            requirements = (obj["requirements"] as? String)?.takeIf { it.isNotBlank() },
            coverage = (obj["coverage"] as? String)?.takeIf { it.isNotBlank() },
            costPointsLabel = (obj["costPointsLabel"] as? String)?.takeIf { it.isNotBlank() },
            ppCostLabel = (obj["ppCostLabel"] as? String)?.takeIf { it.isNotBlank() },
            modifiers = modifiers,
            castOptions = castOptions,
            abilities = abilitiesList,
            abilitiesById = abilitiesById,
            arcaneTraditionName = arcaneTraditionName
        )
    }

    fun toJson(pkg: LocalizationPackage): String {
        val root = linkedMapOf<String, Any?>(
            "schemaVersion" to CustomModuleParser.SCHEMA_VERSION,
            "format" to "localization",
            "module" to linkedMapOf<String, Any?>(
                "id" to pkg.moduleId,
                "name" to pkg.metadata.name,
                "languageCode" to pkg.languageCode,
                "languageName" to pkg.languageName,
                "shortCode" to pkg.shortCode,
                "badgeText" to pkg.metadata.badgeText,
                "badgeColorHex" to pkg.metadata.badgeColorHex,
                "enabled" to pkg.metadata.enabled,
                "importedAt" to pkg.metadata.importedAt,
                "origin" to pkg.metadata.origin,
                "description" to pkg.metadata.description,
                "author" to pkg.metadata.author
            ),
            "uiStrings" to pkg.uiStrings.toSortedMap(),
            "uiPlurals" to pkg.uiPlurals.toSortedMap().mapValues { (_, forms) -> forms.toSortedMap() },
            "catalog" to pkg.catalog.toSortedMap().mapValues { (_, entry) -> catalogEntryToMap(entry) }
        )
        return SwadeJsonWriter.format(root)
    }

    fun collectEnglishReferenceStrings(context: Context?): Map<String, String> {
        ModelStrings.ensureRegistered()
        val uiMap = sortedMapOf<String, String>()
        if (context != null) {
            val baseRes = LocalizationCatalog.ensureEnglishBaseResources(context)
            englishStringResourceFields.forEach { (key, resId) ->
                runCatching {
                    uiMap[key] = baseRes.getString(resId)
                }
            }
        }
        LocalizationCatalog.registeredModelEnglishDefaults().forEach { (k, v) ->
            uiMap.putIfAbsent(k, v)
        }
        return uiMap
    }

    fun exportEnglishTemplateJson(
        context: Context?,
        extraUiStrings: Map<String, String> = emptyMap()
    ): String {
        val uiMap = sortedMapOf<String, String>()
        uiMap.putAll(collectEnglishReferenceStrings(context))
        extraUiStrings.forEach { (k, v) ->
            uiMap.putIfAbsent(k, v)
        }
        val pluralsMap = sortedMapOf<String, Map<String, String>>()
        if (context != null) {
            val baseRes = LocalizationCatalog.ensureEnglishBaseResources(context)
            englishPluralResourceFields.forEach { (key, resId) ->
                val one = runCatching { baseRes.getQuantityString(resId, 1, 1) }.getOrNull()
                    ?.replace(Regex("(?<!%)\\b1\\b"), "%d")
                val other = runCatching { baseRes.getQuantityString(resId, 5, 5) }.getOrNull()
                    ?.replace(Regex("(?<!%)\\b5\\b"), "%d")
                if (!one.isNullOrBlank() || !other.isNullOrBlank()) {
                    pluralsMap[key] = linkedMapOf<String, String>().apply {
                        if (!one.isNullOrBlank()) put("one", one)
                        if (!other.isNullOrBlank()) put("other", other)
                    }
                }
            }
        }

        val coreData = SwadeCatalog.coreCatalogData(context)
        val catalogMap = linkedMapOf<String, LocalizedCatalogEntry>()

        coreData.abilities.forEach { ab ->
            catalogMap[ab.id] = LocalizedCatalogEntry(
                name = ab.nameEn.ifBlank { ab.nameRu },
                description = ab.descriptionEn.ifBlank { ab.descriptionRu },
                costPointsLabel = ab.costPointsLabelEn.ifBlank { ab.costPointsLabel }
            )
        }
        coreData.ancestries.forEach { anc ->
            catalogMap[anc.id] = LocalizedCatalogEntry(
                name = anc.nameEn.ifBlank { anc.nameRu },
                summary = anc.summaryEn.ifBlank { anc.summaryRu },
                abilities = anc.abilities.map { entry ->
                    LocalizedAbilityEntry(
                        name = entry.nameEn.ifBlank { entry.nameRu },
                        description = entry.descriptionEn.ifBlank { entry.descriptionRu },
                        naturalWeaponDamage = entry.naturalWeaponDamageEn?.takeIf { it.isNotBlank() }
                            ?: entry.naturalWeaponDamageRu
                    )
                }
            )
        }
        coreData.skills.forEach { sk ->
            catalogMap[sk.id] = LocalizedCatalogEntry(
                name = sk.nameEn.ifBlank { sk.nameRu },
                description = sk.descriptionEn.ifBlank { sk.descriptionRu }
            )
        }
        coreData.hindrances.forEach { h ->
            catalogMap[h.id] = LocalizedCatalogEntry(
                name = h.nameEn.ifBlank { h.nameRu },
                description = h.descriptionEn.ifBlank { h.descriptionRu }
            )
        }
        coreData.edges.forEach { e ->
            catalogMap[e.id] = LocalizedCatalogEntry(
                name = e.nameEn.ifBlank { e.nameRu },
                reqSummary = e.reqSummaryEn.ifBlank { e.reqSummaryRu },
                description = e.descriptionEn.ifBlank { e.descriptionRu },
                arcaneTraditionName = e.arcaneTradition?.let { it.nameEn.ifBlank { it.nameRu } }
            )
        }
        coreData.gear.forEach { g ->
            catalogMap[g.id] = LocalizedCatalogEntry(
                name = g.nameEn.ifBlank { g.nameRu },
                description = g.descriptionEn.ifBlank { g.descriptionRu },
                group = (g.groupEn.ifBlank { g.groupRu }).takeIf { it.isNotBlank() },
                damage = g.damageEn?.takeIf { it.isNotBlank() } ?: g.damageRu,
                range = g.rangeEn?.takeIf { it.isNotBlank() } ?: g.rangeRu,
                coverage = g.coverageEn?.takeIf { it.isNotBlank() } ?: g.coverageRu
            )
        }
        coreData.powers.forEach { p ->
            catalogMap[p.id] = LocalizedCatalogEntry(
                name = p.nameEn.ifBlank { p.nameRu },
                ppCostLabel = p.ppCostLabelEn?.takeIf { it.isNotBlank() } ?: p.ppCostLabel,
                range = p.rangeEn.ifBlank { p.rangeRu },
                duration = p.durationEn.ifBlank { p.durationRu },
                requirements = p.requirementsEn.ifBlank { p.requirementsRu },
                damage = p.damageEn?.takeIf { it.isNotBlank() } ?: p.damageRu,
                summary = p.summaryEn.ifBlank { p.summaryRu },
                description = p.descriptionEn.ifBlank { p.descriptionRu },
                modifiers = p.modifiersEn.ifEmpty { p.modifiersRu },
                castOptions = p.castOptions.map { opt ->
                    LocalizedCastOptionEntry(
                        label = opt.labelEn.ifBlank { opt.labelRu },
                        note = opt.noteEn?.takeIf { it.isNotBlank() } ?: opt.noteRu
                    )
                }
            )
        }

        val templateMeta = CustomModuleMetadata(
            id = "loc_template_xx",
            name = "Custom Language (SWADE)",
            badgeText = "XX",
            badgeColorHex = "#1E88E5",
            enabled = true,
            importedAt = 0L,
            description = "Template for creating a Savage Builder localization module. Replace 'xx' with your ISO language code.",
            author = "Your Name",
            origin = CustomModuleMetadata.MODULE_ORIGIN_LOCALIZATION,
            languageCode = "xx",
            languageName = "Language Name",
            shortCode = "XX",
            locUiCount = uiMap.size,
            locCatalogCount = catalogMap.size
        )
        return toJson(
            LocalizationPackage(
                moduleId = templateMeta.id,
                languageCode = "xx",
                languageName = "Language Name",
                shortCode = "XX",
                metadata = templateMeta,
                uiStrings = uiMap,
                uiPlurals = pluralsMap,
                catalog = catalogMap
            )
        )
    }

    private val VALID_PLURAL_QUANTITIES = setOf("zero", "one", "two", "few", "many", "other")

    fun localizationGuideText(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr(
            key = "model_loc_guide_text",
            defaultEn = LOC_GUIDE_EN,
            legacyRu = LOC_GUIDE_RU,
            lang = lang
        )

    fun localizationAiPrompt(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr(
            key = "model_loc_ai_prompt",
            defaultEn = LOC_AI_PROMPT_EN,
            legacyRu = LOC_AI_PROMPT_RU,
            lang = lang
        )

    private val POSITIONAL_SPECIFIER_REGEX = Regex("^%\\d+\\$.*")

    private fun extractPlaceholders(text: String): List<String> =
        FORMAT_SPECIFIER_REGEX.findAll(text)
            .map { it.value }
            .filter { it != "%%" }
            .toList()

    private fun placeholdersMatch(expected: List<String>, actual: List<String>): Boolean {
        if (expected == actual) return true
        if (expected.size != actual.size) return false
        val allPositional = expected.all { POSITIONAL_SPECIFIER_REGEX.matches(it) } &&
            actual.all { POSITIONAL_SPECIFIER_REGEX.matches(it) }
        return allPositional && expected.sorted() == actual.sorted()
    }

    private fun catalogEntryToMap(entry: LocalizedCatalogEntry): Map<String, Any?> = linkedMapOf<String, Any?>().apply {
        entry.name?.let { put("name", it) }
        entry.summary?.let { put("summary", it) }
        entry.reqSummary?.let { put("reqSummary", it) }
        entry.description?.let { put("description", it) }
        entry.group?.let { put("group", it) }
        entry.damage?.let { put("damage", it) }
        entry.range?.let { put("range", it) }
        entry.duration?.let { put("duration", it) }
        entry.requirements?.let { put("requirements", it) }
        entry.coverage?.let { put("coverage", it) }
        entry.costPointsLabel?.let { put("costPointsLabel", it) }
        entry.ppCostLabel?.let { put("ppCostLabel", it) }
        entry.arcaneTraditionName?.let { put("arcaneTraditionName", it) }
        if (entry.modifiers.isNotEmpty()) {
            put("modifiers", entry.modifiers)
        }
        if (entry.castOptions.isNotEmpty()) {
            put(
                "castOptions",
                entry.castOptions.map { opt ->
                    linkedMapOf<String, Any?>().apply {
                        opt.label?.let { put("label", it) }
                        opt.note?.let { put("note", it) }
                    }
                }
            )
        }
        if (entry.abilities.isNotEmpty()) {
            put(
                "abilities",
                entry.abilities.map { ab ->
                    linkedMapOf<String, Any?>().apply {
                        ab.name?.let { put("name", it) }
                        ab.description?.let { put("description", it) }
                        ab.naturalWeaponDamage?.let { put("naturalWeaponDamage", it) }
                    }
                }
            )
        }
    }

    internal val LOC_GUIDE_EN = """
HOW TO CREATE & IMPORT LOCALIZATION MODULES

1. Base English Template:
   • English is the built-in default language of Savage Builder.
   • Tap "Download EN Template (.json)" below to export a complete JSON file containing all UI strings, rule messages, and SWADE core catalog items (ancestries, abilities, skills, hindrances, edges, gear, powers).

2. Translating Manually or with AI:
   • Keep every JSON key and every "swade_core:*" ID unchanged.
   • Update the "module" header:
     - "languageCode": ISO code (e.g. "de", "es", "fr", "pl")
     - "languageName": Native language name (e.g. "Deutsch", "Español")
     - "shortCode": 2–5 character badge shown in the top switcher (e.g. "DE", "ES")
   • Preserve formatting placeholders like %1${'$'}s, %1${'$'}d, %2${'$'}s in translated strings.
   • Partial translations are completely safe: any missing key automatically falls back to English.

3. Installing & Switching Languages:
   • Import the finished .json file via "Import Module" in the Module Manager.
   • Enable or disable localization modules anytime. Only currently enabled languages appear in the Roster switcher and Settings dialog.
""".trimIndent()

    internal val LOC_GUIDE_RU = """
КАК СОЗДАВАТЬ И ПОДКЛЮЧАТЬ МОДУЛИ ЛОКАЛИЗАЦИИ

1. Базовый английский шаблон:
   • Английский язык является неразрушимой базой Savage Builder по умолчанию.
   • Нажмите «Скачать EN-шаблон (.json)» ниже, чтобы выгрузить полный JSON со всеми строками интерфейса, сообщениями правил и всем базовым справочником SWADE (расы, способности, навыки, изъяны, черты, снаряжение, силы).

2. Перевод вручную или через нейросеть:
   • Не меняйте ключи JSON и идентификаторы "swade_core:*".
   • Заполните секцию "module":
     - "languageCode": код языка (например, "de", "es", "fr", "uk")
     - "languageName": название языка (например, "Deutsch", "Español")
     - "shortCode": короткий код из 2–5 символов для переключателя (например, "DE")
   • Обязательно сохраняйте подстановки вроде %1${'$'}s, %1${'$'}d, %2${'$'}s в переведённых строках.
   • Частичные переводы полностью поддерживаются: для любого отсутствующего ключа автоматически используется английский оригинал.

3. Установка и переключение:
   • Загрузите готовый .json файл через кнопку «Загрузить модуль» в Менеджере модулей.
   • Любой языковой модуль (включая встроенный русский) можно в любой момент включить или выключить. В переключателях отображаются только активные языки.
""".trimIndent()

    internal val LOC_AI_PROMPT_EN = """
### AI TRANSLATION PROMPT FOR SAVAGE BUILDER LOCALIZATION MODULE

Translate the attached Savage Builder English localization template JSON into [TARGET LANGUAGE, e.g. German / Spanish / French].

STRICT RULES:
1. Output ONLY valid JSON (matching the exact schema of the template). No markdown commentary outside the JSON block.
2. NEVER rename or translate JSON keys inside "uiStrings" or entity IDs ("swade_core:*") inside "catalog".
3. Update the "module" header metadata:
   - "id": "loc_<iso_code>" (e.g. "loc_de", "loc_es")
   - "name": "<Language Name> (SWADE)"
   - "languageCode": "<iso_code>" (must NOT be "en")
   - "languageName": "<Native language name>"
   - "shortCode": "<2-4 uppercase chars>" (e.g. "DE", "ES")
   - "badgeText": same as shortCode
   - "badgeColorHex": "#1E88E5" (or another #RRGGBB hex)
   - "origin": "localization"
4. Preserve all printf format specifiers EXACTLY as in English: %1${'$'}s, %1${'$'}d, %2${'$'}s, %2${'$'}d, etc., and newline escapes (\n).
5. Keep array lengths identical for "modifiers", "castOptions", and ancestry "abilities" so indices align 1-to-1 with the English base.
6. Use official Savage Worlds Adventure Edition (SWADE) terminology in the target language where established; keep die notation like d4, d6, d8, d10, d12, d12+1, d12+2 clear and consistent.
""".trimIndent()

    internal val LOC_AI_PROMPT_RU = """
### ПРОМПТ ДЛЯ ПЕРЕВОДА ЛОКАЛИЗАЦИИ SAVAGE BUILDER ЧЕРЕЗ НЕЙРОСЕТЬ

Переведи приложенный базовый английский JSON-шаблон Savage Builder на [ЦЕЛЕВОЙ ЯЗЫК, например: немецкий / испанский / французский].

СТРОГИЕ ПРАВИЛА:
1. Выводи ТОЛЬКО валидный JSON по точной схеме шаблона, без лишнего текста вне блока кода.
2. НИКОГДА не переводи и не переименовывай ключи внутри "uiStrings" и идентификаторы "swade_core:*" внутри "catalog".
3. Заполни заголовок "module":
   - "id": "loc_<код_языка>" (например, "loc_de", "loc_es")
   - "name": "<Название языка> (SWADE)"
   - "languageCode": "<код_языка>" (НЕ "en")
   - "languageName": "<Само название языка>"
   - "shortCode": "<2-4 заглавные буквы>" (например, "DE", "ES")
   - "badgeText": такой же, как shortCode
   - "badgeColorHex": "#1E88E5" (или другой цвет #RRGGBB)
   - "origin": "localization"
4. ТОЧНО сохраняй все подстановки форматирования: %1${'$'}s, %1${'$'}d, %2${'$'}s, %2${'$'}d и переносы строк (\n).
5. Сохраняй точное количество и порядок элементов в массивах "modifiers", "castOptions" и "abilities" у рас.
6. Используй устоявшуюся терминологию Savage Worlds Adventure Edition (SWADE) целевого языка; обозначения костей (d4, d6, d8, d10, d12) оставляй понятными.
""".trimIndent()
}
