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

    remember(baseContext) {
        LocalizationCatalog.attachContext(baseContext)
        true
    }

    val effectiveCode = remember(normCode, revision) {
        if (normCode == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE ||
            LocalizationCatalog.isLanguageCodeEnabled(normCode)
        ) {
            normCode
        } else {
            LocalizationCatalogState.DEFAULT_LANGUAGE_CODE
        }
    }

    val legacyLang = if (effectiveCode == LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE) {
        AppLanguage.RU
    } else {
        AppLanguage.EN
    }

    val baseConfig = LocalConfiguration.current
    // Base Android resources remain English; all non-English packs (including built-in RU) come from JSON.
    val resourceLocale = remember {
        LocalizationCatalog.localeForCode(LocalizationCatalogState.DEFAULT_LANGUAGE_CODE)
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

    val activePack = remember(effectiveCode, revision) {
        if (effectiveCode == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) {
            null
        } else {
            LocalizationCatalog.packForCode(effectiveCode)
        }
    }

    CompositionLocalProvider(
        LocalAppLanguage provides legacyLang,
        LocalAppLanguageCode provides effectiveCode,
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
    val locState by LocalizationCatalog.state.collectAsStateWithLifecycle()
    remember(language, rawContext, locState.enabledPacksByCode) {
        val clean = LocalizationCatalog.unwrapContext(rawContext)
        LocalizationCatalog.attachContext(clean)
        LocalizationCatalog.setActiveLanguageCode(language.code)
        true
    }
    ProvideAppLocale(
        languageCode = language.code,
        revision = locState.revision,
        content = content
    )
}

/**
 * Unified string lookup:
 * - Default English resolves directly from Android `values/strings.xml`.
 * - Every other language (including built-in Russian) resolves from [LocalUiStringsOverride] with English fallback.
 */
@Composable
@ReadOnlyComposable
fun stringResource(@StringRes id: Int): String {
    val languageCode = LocalAppLanguageCode.current
    val uiOverride = LocalUiStringsOverride.current
    val context = LocalContext.current
    @Suppress("UNUSED_VARIABLE")
    val revision = LocalLocalizationRevision.current
    val baseResources = LocalizationCatalog.ensureEnglishBaseResources(context)
    if (languageCode == LocalizationCatalogState.DEFAULT_LANGUAGE_CODE) {
        return baseResources.getString(id)
    }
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
 * Unified plural lookup:
 * - Default English resolves directly from Android `values/plurals.xml`.
 * - Every other language (including built-in Russian) resolves from [LocalUiPluralsOverride] + CLDR [android.icu.text.PluralRules].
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
