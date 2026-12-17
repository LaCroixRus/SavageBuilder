package com.example.data

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import com.example.model.LocalizationParser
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
    private val registeredModelStrings = ConcurrentHashMap<String, Pair<String, String>>()

    @Volatile
    private var builtinRuPackCache: LocalizationPackage? = null

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var cachedEnglishResources: Triple<android.content.res.Resources, String, android.content.res.Resources>? = null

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
        val template = when (targetCode) {
            LocalizationCatalogState.DEFAULT_LANGUAGE_CODE -> defaultEn
            LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE -> {
                packForCode(targetCode)?.uiStrings?.get(key)?.takeIf { it.isNotBlank() }
                    ?: legacyRu?.takeIf { it.isNotBlank() }
                    ?: defaultEn
            }
            else -> {
                packForCode(targetCode)?.uiStrings?.get(key)?.takeIf { it.isNotBlank() }
                    ?: defaultEn
            }
        }
        return safeFormat(template, defaultEn, localeForCode(targetCode), *args)
    }

    fun resolveCatalogField(
        itemId: String,
        selector: (LocalizedCatalogEntry) -> String?,
        defaultEn: String,
        legacyRu: String = "",
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        val targetCode = effectiveTargetCode(lang)
        return when (targetCode) {
            LocalizationCatalogState.DEFAULT_LANGUAGE_CODE -> defaultEn.ifBlank { legacyRu }
            LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE -> {
                val fromPack = packForCode(targetCode)?.catalog?.get(itemId)?.let(selector)
                    ?.takeIf { it.isNotBlank() }
                fromPack ?: legacyRu.ifBlank { defaultEn }
            }
            else -> {
                val fromPack = packForCode(targetCode)?.catalog?.get(itemId)?.let(selector)
                    ?.takeIf { it.isNotBlank() }
                fromPack ?: defaultEn.ifBlank { legacyRu }
            }
        }
    }

    fun resolveCatalogFieldOrNull(
        itemId: String,
        selector: (LocalizedCatalogEntry) -> String?,
        defaultEn: String?,
        legacyRu: String?,
        lang: AppLanguage = AppLanguageHolder.current
    ): String? {
        val targetCode = effectiveTargetCode(lang)
        return when (targetCode) {
            LocalizationCatalogState.DEFAULT_LANGUAGE_CODE ->
                defaultEn?.takeIf { it.isNotBlank() } ?: legacyRu
            LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE -> {
                val fromPack = packForCode(targetCode)?.catalog?.get(itemId)?.let(selector)
                    ?.takeIf { it.isNotBlank() }
                fromPack ?: legacyRu?.takeIf { it.isNotBlank() } ?: defaultEn
            }
            else -> {
                val fromPack = packForCode(targetCode)?.catalog?.get(itemId)?.let(selector)
                    ?.takeIf { it.isNotBlank() }
                fromPack ?: defaultEn?.takeIf { it.isNotBlank() } ?: legacyRu
            }
        }
    }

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
            LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE -> {
                val fromPack = packForCode(targetCode)?.catalog?.get(itemId)?.let(selector)
                    ?.takeIf { it.isNotEmpty() }
                fromPack ?: legacyRu.ifEmpty { defaultEn }
            }
            else -> {
                val fromPack = packForCode(targetCode)?.catalog?.get(itemId)?.let(selector)
                    ?.takeIf { it.isNotEmpty() }
                fromPack ?: defaultEn.ifEmpty { legacyRu }
            }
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
    ): String {
        val targetCode = effectiveTargetCode(lang)
        return when (targetCode) {
            LocalizationCatalogState.DEFAULT_LANGUAGE_CODE -> defaultEn.ifBlank { legacyRu }
            LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE -> {
                val entry = packForCode(targetCode)?.catalog?.get(ancestryId)
                val abilityEntry = entry?.abilities?.getOrNull(abilityIndex)
                    ?: entry?.abilitiesById?.get(abilityId)
                abilityEntry?.let(selector)?.takeIf { it.isNotBlank() }
                    ?: legacyRu.ifBlank { defaultEn }
            }
            else -> {
                val entry = packForCode(targetCode)?.catalog?.get(ancestryId)
                val abilityEntry = entry?.abilities?.getOrNull(abilityIndex)
                    ?: entry?.abilitiesById?.get(abilityId)
                abilityEntry?.let(selector)?.takeIf { it.isNotBlank() }
                    ?: defaultEn.ifBlank { legacyRu }
            }
        }
    }

    fun resolveAncestryAbilityFieldOrNull(
        ancestryId: String,
        abilityIndex: Int,
        abilityId: String,
        selector: (LocalizedAbilityEntry) -> String?,
        defaultEn: String?,
        legacyRu: String?,
        lang: AppLanguage = AppLanguageHolder.current
    ): String? {
        val targetCode = effectiveTargetCode(lang)
        return when (targetCode) {
            LocalizationCatalogState.DEFAULT_LANGUAGE_CODE ->
                defaultEn?.takeIf { it.isNotBlank() } ?: legacyRu
            LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE -> {
                val entry = packForCode(targetCode)?.catalog?.get(ancestryId)
                val abilityEntry = entry?.abilities?.getOrNull(abilityIndex)
                    ?: entry?.abilitiesById?.get(abilityId)
                abilityEntry?.let(selector)?.takeIf { it.isNotBlank() }
                    ?: legacyRu?.takeIf { it.isNotBlank() } ?: defaultEn
            }
            else -> {
                val entry = packForCode(targetCode)?.catalog?.get(ancestryId)
                val abilityEntry = entry?.abilities?.getOrNull(abilityIndex)
                    ?: entry?.abilitiesById?.get(abilityId)
                abilityEntry?.let(selector)?.takeIf { it.isNotBlank() }
                    ?: defaultEn?.takeIf { it.isNotBlank() } ?: legacyRu
            }
        }
    }

    fun resolvePowerCastOptionField(
        powerId: String,
        optionIndex: Int,
        selector: (LocalizedCastOptionEntry) -> String?,
        defaultEn: String,
        legacyRu: String = "",
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        val targetCode = effectiveTargetCode(lang)
        return when (targetCode) {
            LocalizationCatalogState.DEFAULT_LANGUAGE_CODE -> defaultEn.ifBlank { legacyRu }
            LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE -> {
                val opt = packForCode(targetCode)?.catalog?.get(powerId)?.castOptions?.getOrNull(optionIndex)
                opt?.let(selector)?.takeIf { it.isNotBlank() } ?: legacyRu.ifBlank { defaultEn }
            }
            else -> {
                val opt = packForCode(targetCode)?.catalog?.get(powerId)?.castOptions?.getOrNull(optionIndex)
                opt?.let(selector)?.takeIf { it.isNotBlank() } ?: defaultEn.ifBlank { legacyRu }
            }
        }
    }

    fun resolvePowerCastOptionFieldOrNull(
        powerId: String,
        optionIndex: Int,
        selector: (LocalizedCastOptionEntry) -> String?,
        defaultEn: String?,
        legacyRu: String?,
        lang: AppLanguage = AppLanguageHolder.current
    ): String? {
        val targetCode = effectiveTargetCode(lang)
        return when (targetCode) {
            LocalizationCatalogState.DEFAULT_LANGUAGE_CODE ->
                defaultEn?.takeIf { it.isNotBlank() } ?: legacyRu
            LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE -> {
                val opt = packForCode(targetCode)?.catalog?.get(powerId)?.castOptions?.getOrNull(optionIndex)
                opt?.let(selector)?.takeIf { it.isNotBlank() }
                    ?: legacyRu?.takeIf { it.isNotBlank() } ?: defaultEn
            }
            else -> {
                val opt = packForCode(targetCode)?.catalog?.get(powerId)?.castOptions?.getOrNull(optionIndex)
                opt?.let(selector)?.takeIf { it.isNotBlank() }
                    ?: defaultEn?.takeIf { it.isNotBlank() } ?: legacyRu
            }
        }
    }

    fun resolveUiString(
        resId: Int,
        baseResources: android.content.res.Resources,
        languageCode: String = activeLanguageCode,
        uiStringsOverride: Map<String, String>? = null,
        vararg formatArgs: Any
    ): String {
        val normCode = normalizeCode(languageCode)
        val baseEn = try {
            baseResources.getString(resId)
        } catch (_: Throwable) {
            return ""
        }
        if (normCode == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) {
            return safeFormat(baseEn, baseEn, Locale.ENGLISH, *formatArgs)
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

    fun getString(context: Context, @StringRes resId: Int, vararg formatArgs: Any): String {
        attachContext(context)
        val baseResources = ensureEnglishBaseResources(context)
        return resolveUiString(
            resId = resId,
            baseResources = baseResources,
            languageCode = activeLanguageCode,
            uiStringsOverride = null,
            formatArgs = formatArgs
        )
    }

    fun getString(
        context: Context,
        languageCode: String,
        @StringRes resId: Int,
        vararg formatArgs: Any
    ): String {
        attachContext(context)
        val baseResources = ensureEnglishBaseResources(context)
        return resolveUiString(
            resId = resId,
            baseResources = baseResources,
            languageCode = languageCode,
            uiStringsOverride = null,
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

    fun ensureEnglishBaseResources(context: Context): android.content.res.Resources {
        val cleanContext = unwrapContext(context)
        val res = cleanContext.resources
        val localeTag = res.configuration.locales.let {
            if (it.isEmpty) "" else it[0].language
        }
        if (localeTag.equals("en", ignoreCase = true)) {
            return res
        }
        val cached = cachedEnglishResources
        if (cached != null && cached.first === res && cached.second == localeTag) {
            return cached.third
        }
        val cfg = Configuration(res.configuration).apply { setLocale(Locale.ENGLISH) }
        val enRes = cleanContext.createConfigurationContext(cfg).resources
        cachedEnglishResources = Triple(res, localeTag, enRes)
        return enRes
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
            // Latest enabled pack for a given language code wins if multiple packs exist for one language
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
