package com.example.ui.theme

import android.annotation.SuppressLint
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetFileDescriptor
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.content.res.Resources
import android.content.res.TypedArray
import android.content.res.XmlResourceParser
import android.graphics.Movie
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.TypedValue
import androidx.annotation.RequiresApi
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
import com.example.data.AppLanguage
import com.example.data.AppLanguageHolder
import com.example.data.LocalizationCatalog
import com.example.data.LocalizationCatalogState
import com.example.data.UnwrappableLocalizedContext
import java.io.InputStream
import java.util.Locale

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.EN }
val LocalAppLanguageCode = staticCompositionLocalOf { LocalizationCatalogState.DEFAULT_LANGUAGE_CODE }
val LocalLocalizationRevision = staticCompositionLocalOf { 0L }

@Suppress("DEPRECATION")
private class LocalizedResources(
    private val englishBaseResources: Resources,
    localizedConfig: Configuration,
    private val languageCode: String,
    private val uiStringsOverride: Map<String, String>?
) : Resources(englishBaseResources.assets, englishBaseResources.displayMetrics, localizedConfig) {

    override fun getString(id: Int): String {
        val typeName = runCatching { englishBaseResources.getResourceTypeName(id) }.getOrNull()
        if (typeName == "string") {
            return LocalizationCatalog.resolveUiString(
                resId = id,
                baseResources = englishBaseResources,
                languageCode = languageCode,
                uiStringsOverride = uiStringsOverride
            )
        }
        return englishBaseResources.getString(id)
    }

    override fun getString(id: Int, vararg formatArgs: Any): String {
        val typeName = runCatching { englishBaseResources.getResourceTypeName(id) }.getOrNull()
        if (typeName == "string") {
            return LocalizationCatalog.resolveUiString(
                resId = id,
                baseResources = englishBaseResources,
                languageCode = languageCode,
                uiStringsOverride = uiStringsOverride,
                formatArgs = formatArgs
            )
        }
        return englishBaseResources.getString(id, *formatArgs)
    }

    override fun getText(id: Int): CharSequence {
        val typeName = runCatching { englishBaseResources.getResourceTypeName(id) }.getOrNull()
        if (typeName == "string") {
            return getString(id)
        }
        return englishBaseResources.getText(id)
    }

    override fun getText(id: Int, def: CharSequence?): CharSequence? {
        val typeName = runCatching { englishBaseResources.getResourceTypeName(id) }.getOrNull()
        if (typeName == "string") {
            return runCatching { getString(id) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: def
        }
        return englishBaseResources.getText(id, def)
    }

    override fun getTextArray(id: Int): Array<CharSequence> = englishBaseResources.getTextArray(id)
    override fun getStringArray(id: Int): Array<String> = englishBaseResources.getStringArray(id)
    override fun getIntArray(id: Int): IntArray = englishBaseResources.getIntArray(id)
    override fun obtainTypedArray(id: Int): TypedArray = englishBaseResources.obtainTypedArray(id)
    override fun getDimension(id: Int): Float = englishBaseResources.getDimension(id)
    override fun getDimensionPixelOffset(id: Int): Int = englishBaseResources.getDimensionPixelOffset(id)
    override fun getDimensionPixelSize(id: Int): Int = englishBaseResources.getDimensionPixelSize(id)
    override fun getFraction(id: Int, base: Int, pbase: Int): Float = englishBaseResources.getFraction(id, base, pbase)

    @Deprecated("Deprecated in Java")
    override fun getDrawable(id: Int): Drawable = englishBaseResources.getDrawable(id)
    override fun getDrawable(id: Int, theme: Theme?): Drawable = englishBaseResources.getDrawable(id, theme)

    @Deprecated("Deprecated in Java")
    override fun getDrawableForDensity(id: Int, density: Int): Drawable? =
        englishBaseResources.getDrawableForDensity(id, density)

    override fun getDrawableForDensity(id: Int, density: Int, theme: Theme?): Drawable? =
        englishBaseResources.getDrawableForDensity(id, density, theme)

    @Deprecated("Deprecated in Java")
    override fun getMovie(id: Int): Movie = englishBaseResources.getMovie(id)

    @Deprecated("Deprecated in Java")
    override fun getColor(id: Int): Int = englishBaseResources.getColor(id)
    override fun getColor(id: Int, theme: Theme?): Int = englishBaseResources.getColor(id, theme)

    @Deprecated("Deprecated in Java")
    override fun getColorStateList(id: Int): ColorStateList = englishBaseResources.getColorStateList(id)
    override fun getColorStateList(id: Int, theme: Theme?): ColorStateList =
        englishBaseResources.getColorStateList(id, theme)

    override fun getBoolean(id: Int): Boolean = englishBaseResources.getBoolean(id)
    override fun getInteger(id: Int): Int = englishBaseResources.getInteger(id)

    @RequiresApi(Build.VERSION_CODES.O)
    override fun getFont(id: Int): Typeface = englishBaseResources.getFont(id)

    override fun getLayout(id: Int): XmlResourceParser = englishBaseResources.getLayout(id)
    override fun getAnimation(id: Int): XmlResourceParser = englishBaseResources.getAnimation(id)
    override fun getXml(id: Int): XmlResourceParser = englishBaseResources.getXml(id)
    override fun openRawResource(id: Int): InputStream = englishBaseResources.openRawResource(id)
    override fun openRawResource(id: Int, value: TypedValue?): InputStream =
        englishBaseResources.openRawResource(id, value)

    override fun openRawResourceFd(id: Int): AssetFileDescriptor = englishBaseResources.openRawResourceFd(id)
    override fun getValue(id: Int, outValue: TypedValue?, resolveRefs: Boolean) =
        englishBaseResources.getValue(id, outValue, resolveRefs)

    override fun getValueForDensity(id: Int, density: Int, outValue: TypedValue?, resolveRefs: Boolean) =
        englishBaseResources.getValueForDensity(id, density, outValue, resolveRefs)

    override fun getValue(name: String?, outValue: TypedValue?, resolveRefs: Boolean) =
        englishBaseResources.getValue(name, outValue, resolveRefs)

    @SuppressLint("DiscouragedApi")
    override fun getIdentifier(name: String?, defType: String?, defPackage: String?): Int =
        englishBaseResources.getIdentifier(name, defType, defPackage)

    override fun getResourceName(resid: Int): String = englishBaseResources.getResourceName(resid)
    override fun getResourcePackageName(resid: Int): String = englishBaseResources.getResourcePackageName(resid)
    override fun getResourceTypeName(resid: Int): String = englishBaseResources.getResourceTypeName(resid)
    override fun getResourceEntryName(resid: Int): String = englishBaseResources.getResourceEntryName(resid)
}

private class LocalizedContextWrapper(
    base: Context,
    private val localizedRes: Resources
) : ContextWrapper(base), UnwrappableLocalizedContext {
    override fun unwrapBaseContext(): Context = baseContext

    override fun getResources(): Resources = localizedRes

    override fun createConfigurationContext(overrideConfiguration: Configuration): Context =
        baseContext.createConfigurationContext(overrideConfiguration)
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
    AppLanguageHolder.currentCode = normCode
    AppLanguageHolder.current = legacyLang

    val baseConfig = LocalConfiguration.current
    val locale = remember(normCode) { LocalizationCatalog.localeForCode(normCode) }
    remember(locale) {
        Locale.setDefault(locale)
        true
    }

    val localizedConfig = remember(baseConfig, locale) {
        Configuration(baseConfig).apply {
            setLocale(locale)
        }
    }

    val englishBaseResources = remember(baseContext, baseConfig) {
        LocalizationCatalog.ensureEnglishBaseResources(baseContext)
    }

    val uiOverride = remember(normCode, revision) {
        LocalizationCatalog.packForCode(normCode)?.uiStrings
    }

    val localizedContext = remember(baseContext, englishBaseResources, localizedConfig, normCode, revision, uiOverride) {
        val res = LocalizedResources(
            englishBaseResources = englishBaseResources,
            localizedConfig = localizedConfig,
            languageCode = normCode,
            uiStringsOverride = uiOverride
        )
        LocalizedContextWrapper(baseContext, res)
    }

    CompositionLocalProvider(
        LocalAppLanguage provides legacyLang,
        LocalAppLanguageCode provides normCode,
        LocalLocalizationRevision provides revision,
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

@Composable
@ReadOnlyComposable
fun stringResource(@StringRes id: Int): String {
    val languageCode = LocalAppLanguageCode.current
    // Subscribe to localization pack changes even when the active language code stays the same
    @Suppress("UNUSED_VARIABLE")
    val revision = LocalLocalizationRevision.current
    val baseResources = LocalizationCatalog.ensureEnglishBaseResources(LocalContext.current)
    return LocalizationCatalog.resolveUiString(
        resId = id,
        baseResources = baseResources,
        languageCode = languageCode
    )
}

@Composable
@ReadOnlyComposable
fun stringResource(@StringRes id: Int, vararg formatArgs: Any): String {
    val languageCode = LocalAppLanguageCode.current
    @Suppress("UNUSED_VARIABLE")
    val revision = LocalLocalizationRevision.current
    val baseResources = LocalizationCatalog.ensureEnglishBaseResources(LocalContext.current)
    return LocalizationCatalog.resolveUiString(
        resId = id,
        baseResources = baseResources,
        languageCode = languageCode,
        uiStringsOverride = null,
        formatArgs = formatArgs
    )
}
