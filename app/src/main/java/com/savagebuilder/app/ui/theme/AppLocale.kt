package com.savagebuilder.app.ui.theme

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.data.LocalizationCatalogState
import com.savagebuilder.app.data.UnwrappableLocalizedContext

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.EN }
val LocalAppLanguageCode = staticCompositionLocalOf { LocalizationCatalogState.DEFAULT_LANGUAGE_CODE }
val LocalLocalizationRevision = staticCompositionLocalOf { 0L }
val LocalUiStringsOverride = staticCompositionLocalOf<Map<String, String>?> { null }
val LocalUiPluralsOverride = staticCompositionLocalOf<Map<String, Map<String, String>>?> { null }

/**
 * Thin wrapper around the original Activity/base Context so Compose lookups like
 * [LocalActivityResultRegistryOwner] and [LocalOnBackPressedDispatcherOwner] continue
 * walking to the real Activity, while [getResources] returns the genuine Android
 * [Resources] created by [Context.createConfigurationContext] (no Resources subclassing).
 */
private class BaseAwareLocaleContextWrapper(
    private val originalBase: Context,
    private val localizedResources: android.content.res.Resources
) : ContextWrapper(originalBase), UnwrappableLocalizedContext {
    override fun getResources(): android.content.res.Resources = localizedResources
    override fun unwrapBaseContext(): Context = originalBase
}

@Composable
fun ProvideAppLocale(
    languageCode: String,
    revision: Long = LocalizationCatalog.state.value.revision,
    content: @Composable () -> Unit
) {
    val normCode = remember(languageCode) { LocalizationCatalog.normalizeCode(languageCode) }
    val rawContext = LocalContext.current
    val baseContext = remember(rawContext) { LocalizationCatalog.unwrapContext(rawContext) }

    remember(normCode, baseContext) {
        LocalizationCatalog.attachContext(baseContext)
        if (normCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE &&
            LocalizationCatalog.packForCode(normCode) == null
        ) {
            LocalizationCatalog.ensureBuiltinRuAvailable(baseContext)
        }
        true
    }

    val legacyLang = if (normCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE) {
        AppLanguage.RU
    } else {
        AppLanguage.EN
    }

    val baseConfig = LocalConfiguration.current
    // Use real Android resources for built-in EN/RU; fall back to EN resources for custom JSON packs
    val resourceLocaleCode = if (normCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE) {
        LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE
    } else {
        LocalizationCatalogState.DEFAULT_LANGUAGE_CODE
    }
    val resourceLocale = remember(resourceLocaleCode) {
        LocalizationCatalog.localeForCode(resourceLocaleCode)
    }

    val localizedConfig = remember(baseConfig, resourceLocale) {
        Configuration(baseConfig).apply {
            setLocale(resourceLocale)
        }
    }

    val localizedContext = remember(baseContext, localizedConfig) {
        val localizedResources = baseContext.createConfigurationContext(localizedConfig).resources
        BaseAwareLocaleContextWrapper(baseContext, localizedResources)
    }

    val activePack = remember(normCode, revision) {
        if (normCode == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE ||
            normCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE
        ) {
            null
        } else {
            LocalizationCatalog.packForCode(normCode)
        }
    }

    CompositionLocalProvider(
        LocalAppLanguage provides legacyLang,
        LocalAppLanguageCode provides normCode,
        LocalLocalizationRevision provides revision,
        LocalUiStringsOverride provides activePack?.uiStrings,
        LocalUiPluralsOverride provides activePack?.uiPlurals,
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        content = content
    )
}

@Composable
fun ProvideAppLocale(
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    val rawContext = LocalContext.current
    remember(language, rawContext) {
        val clean = LocalizationCatalog.unwrapContext(rawContext)
        LocalizationCatalog.attachContext(clean)
        if (language == AppLanguage.RU) {
            LocalizationCatalog.ensureBuiltinRuAvailable(clean)
        }
        LocalizationCatalog.setActiveLanguageCode(language.code)
        true
    }
    val locState by LocalizationCatalog.state.collectAsStateWithLifecycle()
    ProvideAppLocale(
        languageCode = language.code,
        revision = locState.revision,
        content = content
    )
}

/**
 * Hybrid string lookup:
 * - For built-in EN / RU: delegates directly to standard Android Resources (`values/` and `values-ru/`).
 * - For custom imported JSON languages: resolves via [LocalUiStringsOverride] with English fallback.
 */
@Composable
@ReadOnlyComposable
fun stringResource(@StringRes id: Int): String {
    val languageCode = LocalAppLanguageCode.current
    val uiOverride = LocalUiStringsOverride.current
    val context = LocalContext.current
    // Keep subscription to revision for live updates when a custom language pack changes in place
    @Suppress("UNUSED_VARIABLE")
    val revision = LocalLocalizationRevision.current
    if (uiOverride == null &&
        (languageCode == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE ||
            languageCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE)
    ) {
        return LocalizationCatalog.ensureLocalizedResources(context, languageCode).getString(id)
    }
    val baseResources = LocalizationCatalog.ensureEnglishBaseResources(context)
    return LocalizationCatalog.resolveUiString(
        resId = id,
        baseResources = baseResources,
        languageCode = languageCode,
        uiStringsOverride = uiOverride
    )
}

@Composable
@ReadOnlyComposable
fun stringResource(@StringRes id: Int, vararg formatArgs: Any): String {
    val languageCode = LocalAppLanguageCode.current
    val uiOverride = LocalUiStringsOverride.current
    val context = LocalContext.current
    @Suppress("UNUSED_VARIABLE")
    val revision = LocalLocalizationRevision.current
    if (uiOverride == null &&
        (languageCode == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE ||
            languageCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE)
    ) {
        val localizedRes = LocalizationCatalog.ensureLocalizedResources(context, languageCode)
        val template = localizedRes.getString(id)
        val fallback = LocalizationCatalog.ensureEnglishBaseResources(context).getString(id)
        return LocalizationCatalog.safeFormat(
            template = template,
            fallbackEn = fallback,
            locale = LocalizationCatalog.localeForCode(languageCode),
            *formatArgs
        )
    }
    val baseResources = LocalizationCatalog.ensureEnglishBaseResources(context)
    return LocalizationCatalog.resolveUiString(
        resId = id,
        baseResources = baseResources,
        languageCode = languageCode,
        uiStringsOverride = uiOverride,
        formatArgs = formatArgs
    )
}

/**
 * Hybrid plural string lookup:
 * - For built-in EN / RU: delegates directly to standard Android `<plurals>` resources.
 * - For custom imported JSON languages: resolves via [LocalUiPluralsOverride] + CLDR [android.icu.text.PluralRules].
 */
@Composable
@ReadOnlyComposable
fun pluralStringResource(@PluralsRes id: Int, quantity: Int, vararg formatArgs: Any): String {
    val languageCode = LocalAppLanguageCode.current
    val uiPluralsOverride = LocalUiPluralsOverride.current
    val context = LocalContext.current
    @Suppress("UNUSED_VARIABLE")
    val revision = LocalLocalizationRevision.current
    val args = if (formatArgs.isEmpty()) arrayOf<Any>(quantity) else formatArgs
    if (uiPluralsOverride == null &&
        (languageCode == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE ||
            languageCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE)
    ) {
        return LocalizationCatalog.ensureLocalizedResources(context, languageCode)
            .getQuantityString(id, quantity, *args)
    }
    val baseResources = LocalizationCatalog.ensureEnglishBaseResources(context)
    return LocalizationCatalog.resolveQuantityString(
        resId = id,
        quantity = quantity,
        baseResources = baseResources,
        languageCode = languageCode,
        uiPluralsOverride = uiPluralsOverride,
        formatArgs = args
    )
}
