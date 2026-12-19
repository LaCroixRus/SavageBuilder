package com.savagebuilder.app.data

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.icu.text.PluralRules
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.savagebuilder.app.model.LocalizationParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

interface UnwrappableLocalizedContext {
    fun unwrapBaseContext(): Context
}

object LocalizationCatalog {
    private val lock = Any()
    private val resNameCache = ConcurrentHashMap<Int, String>()
    private val pluralNameCache = ConcurrentHashMap<Int, String>()
    private val registeredModelStrings = ConcurrentHashMap<String, Pair<String, String>>()
    private val resourcesCache = ConcurrentHashMap<String, Resources>()

    @Volatile
    private var builtinRuPackCache: LocalizationPackage? = null

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var cachedBaseResourcesRef: Resources? = null

    private val _state = MutableStateFlow(LocalizationCatalogState())
    val state: StateFlow<LocalizationCatalogState> = _state.asStateFlow()

    init {
        ModelStrings.ensureRegistered()
    }

    val activeLanguageCode: String
        get() = _state.value.activeLanguageCode

    val activeLanguageOption: AvailableLanguageOption
        get() {
            val st = _state.value
            return st.availableLanguages.firstOrNull {
                it.code.equals(st.activeLanguageCode, ignoreCase = true)
            } ?: LocalizationCatalogState.ENGLISH_DEFAULT_OPTION
        }

    fun attachContext(context: Context?) {
        val resolved = context?.applicationContext ?: context ?: return
        synchronized(lock) {
            if (appContextRef == null) {
                appContextRef = resolved
            }
        }
    }

    private val builtinLoadLock = Any()
    private val loadingBuiltinRu = ThreadLocal.withInitial { false }

    fun loadBuiltinRuPackage(context: Context? = appContextRef): LocalizationPackage? {
        builtinRuPackCache?.let { return it }
        if (loadingBuiltinRu.get() == true) return null
        synchronized(builtinLoadLock) {
            builtinRuPackCache?.let { return it }
            loadingBuiltinRu.set(true)
            return try {
                val resolvedContext = context?.applicationContext ?: context ?: appContextRef
                val raw = readBuiltinRuJson(resolvedContext) ?: return null
                val parsed = LocalizationParser.parseStandaloneLocalizationPackage(raw) ?: return null
                builtinRuPackCache = parsed
                parsed
            } finally {
                loadingBuiltinRu.set(false)
            }
        }
    }

    fun ensureBuiltinRuAvailable(context: Context? = appContextRef): LocalizationPackage? {
        attachContext(context)
        val loaded = loadBuiltinRuPackage(context) ?: return null
        synchronized(lock) {
            val current = _state.value
            if (LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE !in current.enabledPacksByCode) {
                val updatedMap = current.enabledPacksByCode.toMutableMap().apply {
                    put(LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE, loaded)
                }
                rebuildStateLocked(
                    enabledPacks = updatedMap.values.toList(),
                    requestedCode = current.activeLanguageCode
                )
            }
        }
        return loaded
    }

    fun syncEnabledPackages(
        packages: List<LocalizationPackage>,
        requestedLanguageCode: String = _state.value.activeLanguageCode
    ): String = synchronized(lock) {
        packages.firstOrNull {
            it.moduleId == LocalizationCatalogState.BUILTIN_RU_MODULE_ID ||
                it.languageCode.equals(LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE, ignoreCase = true)
        }?.let { ruPkg ->
            if (ruPkg.moduleId == LocalizationCatalogState.BUILTIN_RU_MODULE_ID) {
                builtinRuPackCache = ruPkg
            }
        }
        rebuildStateLocked(packages, requestedLanguageCode)
    }

    fun setActiveLanguageCode(code: String): String = synchronized(lock) {
        val normalized = normalizeCode(code)
        val current = _state.value
        val targetPack = if (normalized == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) {
            null
        } else {
            current.enabledPacksByCode[normalized]
                ?: if (normalized == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE) {
                    loadBuiltinRuPackage(appContextRef)
                } else {
                    null
                }
        }
        val effectiveCode = if (normalized == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE || targetPack != null) {
            normalized
        } else {
            LocalizationCatalogState.DEFAULT_LANGUAGE_CODE
        }
        val effectiveMap = if (targetPack != null && effectiveCode !in current.enabledPacksByCode) {
            current.enabledPacksByCode + (effectiveCode to targetPack)
        } else {
            current.enabledPacksByCode
        }
        rebuildStateLocked(effectiveMap.values.toList(), effectiveCode)
    }

    fun availableLanguages(): List<AvailableLanguageOption> = _state.value.availableLanguages

    fun isLanguageCodeEnabled(code: String): Boolean {
        val norm = normalizeCode(code)
        if (norm == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) return true
        return norm in _state.value.enabledPacksByCode
    }

    fun packForCode(code: String): LocalizationPackage? {
        val norm = normalizeCode(code)
        if (norm == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) return null
        return _state.value.enabledPacksByCode[norm]
            ?: if (norm == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE) {
                loadBuiltinRuPackage(appContextRef)
            } else {
                null
            }
    }

    fun registerModelString(key: String, defaultEn: String, legacyRu: String? = null) {
        registeredModelStrings.putIfAbsent(key, defaultEn to (legacyRu ?: defaultEn))
    }

    fun registeredModelEnglishDefaults(): Map<String, String> {
        ModelStrings.ensureRegistered()
        return registeredModelStrings.entries.associate { (k, v) -> k to v.first }
    }

    fun tr(
        key: String,
        defaultEn: String,
        legacyRu: String? = null,
        lang: AppLanguage = AppLanguageHolder.current,
        vararg args: Any
    ): String {
        registerModelString(key, defaultEn, legacyRu)
        val targetCode = effectiveTargetCode(lang)
        val template = resolveByLanguage(
            targetCode = targetCode,
            fromPack = { it.uiStrings[key]?.takeIf(String::isNotBlank) },
            defaultEn = defaultEn,
            legacyRu = legacyRu?.takeIf(String::isNotBlank) ?: defaultEn
        )
        return safeFormat(template, defaultEn, localeForCode(targetCode), *args)
    }

    fun resolveCatalogField(
        itemId: String,
        selector: (LocalizedCatalogEntry) -> String?,
        defaultEn: String,
        legacyRu: String = "",
        lang: AppLanguage = AppLanguageHolder.current
    ): String = resolveByLanguage(
        targetCode = effectiveTargetCode(lang),
        fromPack = { it.catalog[itemId]?.let(selector)?.takeIf(String::isNotBlank) },
        defaultEn = defaultEn.ifBlank { legacyRu },
        legacyRu = legacyRu.ifBlank { defaultEn }
    )

    fun resolveCatalogFieldOrNull(
        itemId: String,
        selector: (LocalizedCatalogEntry) -> String?,
        defaultEn: String?,
        legacyRu: String?,
        lang: AppLanguage = AppLanguageHolder.current
    ): String? = resolveByLanguageNullable(
        targetCode = effectiveTargetCode(lang),
        fromPack = { it.catalog[itemId]?.let(selector)?.takeIf(String::isNotBlank) },
        defaultEn = defaultEn,
        legacyRu = legacyRu
    )

    fun resolveCatalogList(
        itemId: String,
        selector: (LocalizedCatalogEntry) -> List<String>,
        defaultEn: List<String>,
        legacyRu: List<String>,
        lang: AppLanguage = AppLanguageHolder.current
    ): List<String> {
        val targetCode = effectiveTargetCode(lang)
        return when (targetCode) {
            LocalizationCatalogState.DEFAULT_LANGUAGE_CODE -> defaultEn.ifEmpty { legacyRu }
            LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE ->
                packForCode(targetCode)?.catalog?.get(itemId)?.let(selector)?.takeIf { it.isNotEmpty() }
                    ?: legacyRu.ifEmpty { defaultEn }
            else ->
                packForCode(targetCode)?.catalog?.get(itemId)?.let(selector)?.takeIf { it.isNotEmpty() }
                    ?: defaultEn.ifEmpty { legacyRu }
        }
    }

    fun resolveAncestryAbilityField(
        ancestryId: String,
        abilityIndex: Int,
        abilityId: String,
        selector: (LocalizedAbilityEntry) -> String?,
        defaultEn: String,
        legacyRu: String = "",
        lang: AppLanguage = AppLanguageHolder.current
    ): String = resolveByLanguage(
        targetCode = effectiveTargetCode(lang),
        fromPack = { pkg ->
            val entry = pkg.catalog[ancestryId]
            val abilityEntry = entry?.abilities?.getOrNull(abilityIndex) ?: entry?.abilitiesById?.get(abilityId)
            abilityEntry?.let(selector)?.takeIf(String::isNotBlank)
        },
        defaultEn = defaultEn.ifBlank { legacyRu },
        legacyRu = legacyRu.ifBlank { defaultEn }
    )

    fun resolveAncestryAbilityFieldOrNull(
        ancestryId: String,
        abilityIndex: Int,
        abilityId: String,
        selector: (LocalizedAbilityEntry) -> String?,
        defaultEn: String?,
        legacyRu: String?,
        lang: AppLanguage = AppLanguageHolder.current
    ): String? = resolveByLanguageNullable(
        targetCode = effectiveTargetCode(lang),
        fromPack = { pkg ->
            val entry = pkg.catalog[ancestryId]
            val abilityEntry = entry?.abilities?.getOrNull(abilityIndex) ?: entry?.abilitiesById?.get(abilityId)
            abilityEntry?.let(selector)?.takeIf(String::isNotBlank)
        },
        defaultEn = defaultEn,
        legacyRu = legacyRu
    )

    fun resolvePowerCastOptionField(
        powerId: String,
        optionIndex: Int,
        selector: (LocalizedCastOptionEntry) -> String?,
        defaultEn: String,
        legacyRu: String = "",
        lang: AppLanguage = AppLanguageHolder.current
    ): String = resolveByLanguage(
        targetCode = effectiveTargetCode(lang),
        fromPack = { pkg ->
            pkg.catalog[powerId]?.castOptions?.getOrNull(optionIndex)?.let(selector)?.takeIf(String::isNotBlank)
        },
        defaultEn = defaultEn.ifBlank { legacyRu },
        legacyRu = legacyRu.ifBlank { defaultEn }
    )

    fun resolvePowerCastOptionFieldOrNull(
        powerId: String,
        optionIndex: Int,
        selector: (LocalizedCastOptionEntry) -> String?,
        defaultEn: String?,
        legacyRu: String?,
        lang: AppLanguage = AppLanguageHolder.current
    ): String? = resolveByLanguageNullable(
        targetCode = effectiveTargetCode(lang),
        fromPack = { pkg ->
            pkg.catalog[powerId]?.castOptions?.getOrNull(optionIndex)?.let(selector)?.takeIf(String::isNotBlank)
        },
        defaultEn = defaultEn,
        legacyRu = legacyRu
    )

    private inline fun resolveByLanguage(
        targetCode: String,
        fromPack: (LocalizationPackage) -> String?,
        defaultEn: String,
        legacyRu: String
    ): String = when (targetCode) {
        LocalizationCatalogState.DEFAULT_LANGUAGE_CODE -> defaultEn
        LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE ->
            packForCode(targetCode)?.let(fromPack) ?: legacyRu
        else ->
            packForCode(targetCode)?.let(fromPack) ?: defaultEn
    }

    private inline fun resolveByLanguageNullable(
        targetCode: String,
        fromPack: (LocalizationPackage) -> String?,
        defaultEn: String?,
        legacyRu: String?
    ): String? = when (targetCode) {
        LocalizationCatalogState.DEFAULT_LANGUAGE_CODE ->
            defaultEn?.takeIf(String::isNotBlank) ?: legacyRu
        LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE ->
            packForCode(targetCode)?.let(fromPack)
                ?: legacyRu?.takeIf(String::isNotBlank)
                ?: defaultEn
        else ->
            packForCode(targetCode)?.let(fromPack)
                ?: defaultEn?.takeIf(String::isNotBlank)
                ?: legacyRu
    }

    fun resolveUiString(
        resId: Int,
        baseResources: Resources,
        languageCode: String = activeLanguageCode,
        uiStringsOverride: Map<String, String>? = null,
        vararg formatArgs: Any
    ): String {
        val normCode = normalizeCode(languageCode)
        val baseEn = runCatching { baseResources.getString(resId) }.getOrDefault("")
        if (normCode == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) {
            return safeFormat(baseEn, baseEn, Locale.ENGLISH, *formatArgs)
        }
        // Built-in Russian resolves directly from standard Android res/values-ru/strings.xml
        if (normCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE && uiStringsOverride == null) {
            val ruRes = appContextRef?.let { ensureLocalizedResources(it, normCode) } ?: baseResources
            val ruTemplate = runCatching { ruRes.getString(resId) }.getOrDefault(baseEn)
            return safeFormat(ruTemplate, baseEn, localeForCode(normCode), *formatArgs)
        }
        val entryName = resNameCache.getOrPut(resId) {
            runCatching { baseResources.getResourceEntryName(resId) }.getOrDefault("")
        }
        val uiMap = uiStringsOverride ?: packForCode(normCode)?.uiStrings
        val translated = if (entryName.isNotEmpty()) {
            uiMap?.get(entryName)?.takeIf { it.isNotEmpty() }
        } else {
            null
        }
        val template = translated ?: baseEn
        return safeFormat(template, baseEn, localeForCode(normCode), *formatArgs)
    }

    fun resolveQuantityString(
        @PluralsRes resId: Int,
        quantity: Int,
        baseResources: Resources,
        languageCode: String = activeLanguageCode,
        uiPluralsOverride: Map<String, Map<String, String>>? = null,
        vararg formatArgs: Any
    ): String {
        val normCode = normalizeCode(languageCode)
        val args = if (formatArgs.isEmpty()) arrayOf<Any>(quantity) else formatArgs
        if (normCode == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) {
            return runCatching { baseResources.getQuantityString(resId, quantity, *args) }
                .getOrDefault(quantity.toString())
        }
        if (normCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE && uiPluralsOverride == null) {
            val ruRes = appContextRef?.let { ensureLocalizedResources(it, normCode) } ?: baseResources
            return runCatching { ruRes.getQuantityString(resId, quantity, *args) }
                .getOrElse {
                    runCatching { baseResources.getQuantityString(resId, quantity, *args) }
                        .getOrDefault(quantity.toString())
                }
        }
        val entryName = pluralNameCache.getOrPut(resId) {
            runCatching { baseResources.getResourceEntryName(resId) }.getOrDefault("")
        }
        val pluralsMap = uiPluralsOverride ?: packForCode(normCode)?.uiPlurals
        val forms = if (entryName.isNotEmpty()) pluralsMap?.get(entryName) else null
        if (!forms.isNullOrEmpty()) {
            val locale = localeForCode(normCode)
            val category = runCatching { PluralRules.forLocale(locale).select(quantity.toDouble()) }
                .getOrDefault("other")
            val template = forms[category] ?: forms["other"] ?: forms.values.first()
            val fallback = runCatching { baseResources.getQuantityString(resId, quantity, *args) }
                .getOrDefault(template)
            return safeFormat(template, fallback, locale, *args)
        }
        return runCatching { baseResources.getQuantityString(resId, quantity, *args) }
            .getOrDefault(quantity.toString())
    }

    fun getString(context: Context, @StringRes resId: Int, vararg formatArgs: Any): String {
        return getString(context, activeLanguageCode, resId, *formatArgs)
    }

    fun getString(
        context: Context,
        languageCode: String,
        @StringRes resId: Int,
        vararg formatArgs: Any
    ): String {
        attachContext(context)
        val normCode = normalizeCode(languageCode)
        val baseEnRes = ensureEnglishBaseResources(context)
        if (normCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE) {
            val ruRes = ensureLocalizedResources(context, normCode)
            val baseEn = runCatching { baseEnRes.getString(resId) }.getOrDefault("")
            val ruTemplate = runCatching { ruRes.getString(resId) }.getOrDefault(baseEn)
            return safeFormat(ruTemplate, baseEn, localeForCode(normCode), *formatArgs)
        }
        return resolveUiString(
            resId = resId,
            baseResources = baseEnRes,
            languageCode = normCode,
            uiStringsOverride = null,
            formatArgs = formatArgs
        )
    }

    fun getQuantityString(
        context: Context,
        @PluralsRes resId: Int,
        quantity: Int,
        vararg formatArgs: Any
    ): String = getQuantityString(context, activeLanguageCode, resId, quantity, *formatArgs)

    fun getQuantityString(
        context: Context,
        languageCode: String,
        @PluralsRes resId: Int,
        quantity: Int,
        vararg formatArgs: Any
    ): String {
        attachContext(context)
        val normCode = normalizeCode(languageCode)
        val baseEnRes = ensureEnglishBaseResources(context)
        if (normCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE) {
            val ruRes = ensureLocalizedResources(context, normCode)
            val args = if (formatArgs.isEmpty()) arrayOf<Any>(quantity) else formatArgs
            return runCatching { ruRes.getQuantityString(resId, quantity, *args) }
                .getOrElse {
                    runCatching { baseEnRes.getQuantityString(resId, quantity, *args) }
                        .getOrDefault(quantity.toString())
                }
        }
        return resolveQuantityString(
            resId = resId,
            quantity = quantity,
            baseResources = baseEnRes,
            languageCode = normCode,
            uiPluralsOverride = null,
            formatArgs = formatArgs
        )
    }

    fun unwrapContext(context: Context): Context {
        var current = context
        while (current is UnwrappableLocalizedContext) {
            current = current.unwrapBaseContext()
        }
        return current
    }

    fun ensureEnglishBaseResources(context: Context): Resources =
        ensureLocalizedResources(context, LocalizationCatalogState.DEFAULT_LANGUAGE_CODE)

    fun ensureLocalizedResources(context: Context, languageCode: String): Resources {
        val cleanContext = unwrapContext(context)
        val baseRes = cleanContext.resources
        if (cachedBaseResourcesRef !== baseRes) {
            resourcesCache.clear()
            cachedBaseResourcesRef = baseRes
        }
        val normCode = normalizeCode(languageCode)
        // Custom imported JSON languages fall back to standard English Android resources for missing keys
        val resourceLocaleCode = if (normCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE) {
            LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE
        } else {
            LocalizationCatalogState.DEFAULT_LANGUAGE_CODE
        }
        val currentTag = baseRes.configuration.locales.let {
            if (it.isEmpty) "" else it[0].language
        }
        if (currentTag.equals(resourceLocaleCode, ignoreCase = true)) {
            return baseRes
        }
        return resourcesCache.getOrPut(resourceLocaleCode) {
            val cfg = Configuration(baseRes.configuration).apply {
                setLocale(localeForCode(resourceLocaleCode))
            }
            cleanContext.createConfigurationContext(cfg).resources
        }
    }

    fun localeForCode(code: String): Locale {
        val norm = normalizeCode(code)
        return if (norm == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) {
            Locale.ENGLISH
        } else {
            Locale.forLanguageTag(norm)
        }
    }

    fun safeFormat(
        template: String,
        fallbackEn: String,
        locale: Locale,
        vararg args: Any
    ): String {
        if (args.isEmpty()) return template
        return try {
            String.format(locale, template, *args)
        } catch (_: Throwable) {
            try {
                String.format(Locale.US, fallbackEn, *args)
            } catch (_: Throwable) {
                fallbackEn
            }
        }
    }

    private fun effectiveTargetCode(langParam: AppLanguage): String {
        val current = _state.value.activeLanguageCode
        if (langParam != AppLanguageHolder.current) {
            return langParam.code
        }
        if (langParam == AppLanguage.RU && current == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) {
            return LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE
        }
        return current
    }

    private fun rebuildStateLocked(
        enabledPacks: List<LocalizationPackage>,
        requestedCode: String
    ): String {
        val byCode = linkedMapOf<String, LocalizationPackage>()
        for (pkg in enabledPacks) {
            val code = normalizeCode(pkg.languageCode)
            if (code.isBlank() || code == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) continue
            byCode[code] = pkg
        }

        val options = buildList {
            add(LocalizationCatalogState.ENGLISH_DEFAULT_OPTION)
            byCode.values
                .sortedWith(
                    compareBy<LocalizationPackage> {
                        if (it.languageCode.equals(LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE, ignoreCase = true)) 0 else 1
                    }.thenBy { it.languageName.lowercase() }
                )
                .forEach { pkg ->
                    add(
                        AvailableLanguageOption(
                            code = normalizeCode(pkg.languageCode),
                            displayName = pkg.languageName.ifBlank { pkg.shortCode },
                            shortCode = pkg.shortCode.ifBlank { pkg.languageCode.uppercase().take(4) },
                            moduleId = pkg.moduleId,
                            isDefault = false
                        )
                    )
                }
        }

        val requestedNorm = normalizeCode(requestedCode)
        val effectiveCode = if (requestedNorm == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE || requestedNorm in byCode) {
            requestedNorm
        } else {
            LocalizationCatalogState.DEFAULT_LANGUAGE_CODE
        }
        val activePack = byCode[effectiveCode]

        AppLanguageHolder.currentCode = effectiveCode
        AppLanguageHolder.current = if (effectiveCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE) {
            AppLanguage.RU
        } else {
            AppLanguage.EN
        }

        val prevRevision = _state.value.revision
        _state.value = LocalizationCatalogState(
            revision = prevRevision + 1L,
            activeLanguageCode = effectiveCode,
            activePack = activePack,
            enabledPacksByCode = byCode,
            availableLanguages = options
        )
        return effectiveCode
    }

    fun normalizeCode(raw: String?): String {
        val clean = raw?.trim()?.lowercase()?.replace(Regex("[^a-z0-9_-]"), "").orEmpty()
        return clean.ifBlank { LocalizationCatalogState.DEFAULT_LANGUAGE_CODE }
    }

    private fun readBuiltinRuJson(context: Context?): String? {
        val assetPath = "swade/${LocalizationCatalogState.BUILTIN_RU_ASSET_NAME}"
        if (context != null) {
            runCatching {
                context.assets.open(assetPath).use { stream ->
                    return stream.readBytes().toString(Charsets.UTF_8)
                }
            }
        }
        val classLoader = LocalizationCatalog::class.java.classLoader
        for (resPath in listOf(assetPath, "assets/$assetPath")) {
            val stream: InputStream? = classLoader?.getResourceAsStream(resPath)
            if (stream != null) {
                stream.use { return it.readBytes().toString(Charsets.UTF_8) }
            }
        }
        for (candidate in listOf(File("src/main/assets/$assetPath"), File("app/src/main/assets/$assetPath"))) {
            if (candidate.isFile) {
                return candidate.readText(Charsets.UTF_8)
            }
        }
        return null
    }
}

fun Context.trString(@StringRes id: Int, vararg formatArgs: Any): String =
    LocalizationCatalog.getString(this, id, *formatArgs)

fun Context.trQuantityString(@PluralsRes id: Int, quantity: Int, vararg formatArgs: Any): String =
    LocalizationCatalog.getQuantityString(this, id, quantity, *formatArgs)
