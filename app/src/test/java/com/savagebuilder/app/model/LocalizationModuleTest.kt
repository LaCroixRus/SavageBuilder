package com.savagebuilder.app.model

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.R
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.CustomModuleRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.data.LocalizationCatalogState
import com.savagebuilder.app.data.ModelStrings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalizationModuleTest {

    private lateinit var context: Context
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        SwadeCatalog.init(context)
        ModelStrings.ensureRegistered()
        AppSettingsRepository.getInstance(context).resetToDefaults()
        tempDir = Files.createTempDirectory("localization_module_test").toFile()
    }

    @After
    fun tearDown() {
        LocalizationCatalog.loadBuiltinRuPackage(context)?.let { ru ->
            LocalizationCatalog.syncEnabledPackages(
                packages = listOf(ru),
                requestedLanguageCode = LocalizationCatalogState.DEFAULT_LANGUAGE_CODE
            )
        }
        AppSettingsRepository.getInstance(context).resetToDefaults()
        tempDir.deleteRecursively()
    }

    @Test
    fun `first launch defaults to English with builtin Russian enabled and protected from deletion`() = runBlocking {
        val repo = CustomModuleRepository(tempDir, appContext = context, eagerLoadSync = true)
        val settingsRepo = AppSettingsRepository.getInstance(context)

        assertEquals(LocalizationCatalogState.DEFAULT_LANGUAGE_CODE, settingsRepo.settings.value.languageCode)
        assertEquals(AppLanguage.EN, settingsRepo.settings.value.language)
        assertEquals(LocalizationCatalogState.DEFAULT_LANGUAGE_CODE, LocalizationCatalog.activeLanguageCode)

        val builtinRu = repo.modules.value.firstOrNull {
            it.id == LocalizationCatalogState.BUILTIN_RU_MODULE_ID
        }
        assertNotNull("Expected builtin Russian localization module to be seeded", builtinRu)
        assertTrue(builtinRu!!.enabled)
        assertTrue(builtinRu.isBuiltinLocalization)
        assertTrue(builtinRu.isLocalizationModule)
        assertEquals("ru", builtinRu.languageCode)

        val availableCodes = LocalizationCatalog.availableLanguages().map { it.code }
        assertEquals(listOf("en", "ru"), availableCodes)

        val deleteResult = repo.deleteModule(LocalizationCatalogState.BUILTIN_RU_MODULE_ID)
        assertTrue("Built-in Russian localization must not be deletable", deleteResult.isFailure)
        assertTrue(repo.modules.value.any { it.id == LocalizationCatalogState.BUILTIN_RU_MODULE_ID })
    }

    @Test
    fun `builtin Russian JSON module covers all R strings, plurals, ModelStrings, ammo presets, and SWADE core catalog`() {
        val ruPack = LocalizationCatalog.loadBuiltinRuPackage(context)
        assertNotNull("Expected assets/swade/localization_ru.json to load", ruPack)
        ruPack!!

        val modelDefaults = LocalizationCatalog.registeredModelEnglishDefaults()
        val missingModelKeys = modelDefaults.keys.filter { it !in ruPack.uiStrings }
        assertTrue("Missing ModelStrings keys in localization_ru.json: $missingModelKeys", missingModelKeys.isEmpty())

        val rStringNames = R.string::class.java.fields
            .filter {
                java.lang.reflect.Modifier.isStatic(it.modifiers) &&
                    it.type == Int::class.javaPrimitiveType &&
                    it.name != "app_name"
            }
            .map { it.name }

        val missingRStrings = rStringNames.filter { it !in ruPack.uiStrings }
        assertTrue("Missing R.string keys in localization_ru.json: $missingRStrings", missingRStrings.isEmpty())

        val rPluralNames = R.plurals::class.java.fields
            .filter {
                java.lang.reflect.Modifier.isStatic(it.modifiers) &&
                    it.type == Int::class.javaPrimitiveType
            }
            .map { it.name }

        val missingRPlurals = rPluralNames.filter { it !in ruPack.uiPlurals }
        assertTrue("Missing R.plurals keys in localization_ru.json: $missingRPlurals", missingRPlurals.isEmpty())

        val coreIds = SwadeCatalog.coreItemIds()
        val missingCatalog = coreIds.filter { it !in ruPack.catalog }
        assertTrue("Missing core catalog entries in localization_ru.json: $missingCatalog", missingCatalog.isEmpty())

        val emptyUi = ruPack.uiStrings.filterValues { it.isBlank() }.keys
        assertTrue("Blank UI strings in localization_ru.json: $emptyUi", emptyUi.isEmpty())

        val enUi = LocalizationParser.collectEnglishReferenceStrings(context)
        val ruAssetJson = context.assets.open("swade/${LocalizationCatalogState.BUILTIN_RU_ASSET_NAME}")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val ruPreview = CustomModuleParser.parsePreview(
            rawSource = ruAssetJson,
            fileNameHint = LocalizationCatalogState.BUILTIN_RU_ASSET_NAME,
            englishReferenceStrings = enUi
        )
        assertTrue("Expected zero placeholder warnings in localization_ru.json, got: ${ruPreview.warnings}", ruPreview.warnings.isEmpty())

        // Cold-loading standalone Russian package while RU is already active must never recurse
        AppLanguageHolder.current = AppLanguage.RU
        AppLanguageHolder.currentCode = LocalizationCatalogState.BUILTIN_RU_LANGUAGE_CODE
        val coldParsed = LocalizationParser.parseStandaloneLocalizationPackage(ruAssetJson)
        assertNotNull(coldParsed)
        AppLanguageHolder.current = AppLanguage.EN
        AppLanguageHolder.currentCode = LocalizationCatalogState.DEFAULT_LANGUAGE_CODE

        // Ensure Android base resources stay English even when RU is requested
        val localizedRes = LocalizationCatalog.ensureLocalizedResources(context, "ru")
        assertEquals("Create First Hero", localizedRes.getString(R.string.roster_empty_create_cta))

        // Verify live switching EN -> RU -> EN across R.string, R.plurals, ModelStrings, SwadeAmmoPresets, and SwadeCatalog
        val settingsRepo = AppSettingsRepository.getInstance(context)
        val sampleAmmo = SwadeAmmoPresets.all.first()
        assertEquals("Create First Hero", LocalizationCatalog.getString(context, R.string.roster_empty_create_cta))
        assertEquals("1 level", LocalizationCatalog.getQuantityString(context, R.plurals.plural_levels, 1))
        assertEquals("5 levels", LocalizationCatalog.getQuantityString(context, R.plurals.plural_levels, 5))
        assertEquals("Veteran", SwadeRank.VETERAN.title())
        assertEquals(sampleAmmo.nameEn, sampleAmmo.name())
        assertEquals("Human", SwadeCatalog.ancestryById("swade_core:race_human").name())
        assertEquals("Bolt", SwadeCatalog.powerById("swade_core:power_bolt")!!.name())

        settingsRepo.setLanguageCode("ru")
        assertEquals("ru", LocalizationCatalog.activeLanguageCode)
        assertEquals("Создать первого героя", LocalizationCatalog.getString(context, R.string.roster_empty_create_cta))
        assertEquals("1 уровень", LocalizationCatalog.getQuantityString(context, R.plurals.plural_levels, 1))
        assertEquals("2 уровня", LocalizationCatalog.getQuantityString(context, R.plurals.plural_levels, 2))
        assertEquals("5 уровней", LocalizationCatalog.getQuantityString(context, R.plurals.plural_levels, 5))
        assertEquals("Ветеран", SwadeRank.VETERAN.title())
        assertEquals(sampleAmmo.nameRu, sampleAmmo.name())
        assertEquals("Человек", SwadeCatalog.ancestryById("swade_core:race_human").name())
        assertEquals("Стрела", SwadeCatalog.powerById("swade_core:power_bolt")!!.name())

        settingsRepo.setLanguageCode("en")
        assertEquals("en", LocalizationCatalog.activeLanguageCode)
        assertEquals("Create First Hero", LocalizationCatalog.getString(context, R.string.roster_empty_create_cta))
        assertEquals("Human", SwadeCatalog.ancestryById("swade_core:race_human").name())
    }

    @Test
    fun `custom localization module translates partial UI and catalog with English fallback and falls back when disabled`() = runBlocking {
        val repo = CustomModuleRepository(tempDir, appContext = context, eagerLoadSync = true)
        val settingsRepo = AppSettingsRepository.getInstance(context)
        val enRef = LocalizationParser.collectEnglishReferenceStrings(context)

        // Reject overriding reserved 'en' base
        val reservedEnPreview = CustomModuleParser.parsePreview(
            rawSource = """
                {
                  "format": "localization",
                  "module": { "languageCode": "en", "languageName": "English", "shortCode": "EN" },
                  "uiStrings": { "roster_empty_create_cta": "Modified" }
                }
            """.trimIndent(),
            englishReferenceStrings = enRef
        )
        assertFalse(reservedEnPreview.isValid)

        // Import partial German ('de') localization with one intentionally mismatched placeholder to test warning
        val germanJson = """
            {
              "schemaVersion": 1,
              "format": "localization",
              "module": {
                "id": "loc_de",
                "name": "Deutsch (SWADE)",
                "languageCode": "de",
                "languageName": "Deutsch",
                "shortCode": "DE",
                "badgeText": "DE",
                "badgeColorHex": "#1E88E5",
                "origin": "localization"
              },
              "uiStrings": {
                "roster_empty_create_cta": "Ersten Helden erstellen",
                "model_rank_veteran": "Veteran (DE)",
                "roster_file_saved": "Gespeichert ohne Platzhalter"
              },
              "uiPlurals": {
                "plural_levels": {
                  "one": "%d Stufe",
                  "other": "%d Stufen"
                }
              },
              "catalog": {
                "swade_core:race_human": {
                  "name": "Mensch",
                  "summary": "Vielseitiger Mensch"
                },
                "swade_core:power_bolt": {
                  "name": "Geschoss",
                  "castOptions": [
                    { "label": "Einzelner Strahl (DE)" }
                  ]
                }
              }
            }
        """.trimIndent()

        val preview = CustomModuleParser.parsePreview(
            rawSource = germanJson,
            fileNameHint = "de_swade.json",
            englishReferenceStrings = enRef
        )
        assertTrue("Expected valid German preview: ${preview.errorMessage}", preview.isValid)
        assertEquals(CustomModuleImportFormat.LOCALIZATION_PACKAGE, preview.format)
        assertEquals(1, preview.localizationPreview!!.uiPluralCount)
        assertTrue("Expected placeholder mismatch warning for roster_file_saved", preview.warnings.isNotEmpty())

        val imported = repo.importLocalizationModule(
            parsedLocalization = preview.localizationPreview!!.localizationPackage,
            name = preview.suggestedName,
            badgeText = preview.suggestedBadgeText,
            badgeColorHex = preview.suggestedBadgeColorHex
        ).getOrThrow()

        assertTrue("de" in LocalizationCatalog.availableLanguages().map { it.code })

        // Activate German ('de')
        settingsRepo.setLanguageCode("de")
        assertEquals("de", LocalizationCatalog.activeLanguageCode)
        assertEquals("de", AppLanguageHolder.currentCode)

        // Translated keys and plurals return German
        assertEquals("Ersten Helden erstellen", LocalizationCatalog.getString(context, R.string.roster_empty_create_cta))
        assertEquals("1 Stufe", LocalizationCatalog.getQuantityString(context, R.plurals.plural_levels, 1))
        assertEquals("3 Stufen", LocalizationCatalog.getQuantityString(context, R.plurals.plural_levels, 3))
        assertEquals("Veteran (DE)", SwadeRank.VETERAN.title())
        val human = SwadeCatalog.ancestryById("swade_core:race_human")
        assertEquals("Mensch", human.name())
        assertEquals("Vielseitiger Mensch", human.summary())
        val bolt = SwadeCatalog.powerById("swade_core:power_bolt")!!
        assertEquals("Geschoss", bolt.name())
        assertEquals("Einzelner Strahl (DE)", bolt.castOptions.first().label(bolt.id, 0))

        // Untranslated keys/plurals/fields cleanly fall back to English (NOT Russian!)
        assertEquals("Settings", LocalizationCatalog.getString(context, R.string.settings_title))
        assertEquals("2 entries", LocalizationCatalog.getQuantityString(context, R.plurals.plural_entries, 2))
        assertEquals("Novice", SwadeRank.NOVICE.title())
        assertEquals("Elf", SwadeCatalog.ancestryById("swade_core:race_elf").name())
        assertFalse(bolt.description().isBlank())
        assertEquals(bolt.descriptionEn, bolt.description())

        // Disabling active 'de' module removes 'de' from switcher and falls back to 'en' WITHOUT overwriting saved preference
        repo.setModuleEnabled(imported.id, enabled = false).getOrThrow()
        assertFalse("de" in LocalizationCatalog.availableLanguages().map { it.code })
        assertEquals("en", LocalizationCatalog.activeLanguageCode)
        assertEquals("de", settingsRepo.settings.value.languageCode)
        assertEquals("Create First Hero", LocalizationCatalog.getString(context, R.string.roster_empty_create_cta))

        // Re-enable 'de' -> saved preference 'de' is automatically restored
        repo.setModuleEnabled(imported.id, enabled = true).getOrThrow()
        assertEquals("de", LocalizationCatalog.activeLanguageCode)
        assertEquals("Ersten Helden erstellen", LocalizationCatalog.getString(context, R.string.roster_empty_create_cta))

        // Delete 'de' -> runtime falls back to 'en'
        repo.deleteModule(imported.id).getOrThrow()
        assertFalse("de" in LocalizationCatalog.availableLanguages().map { it.code })
        assertEquals("en", LocalizationCatalog.activeLanguageCode)

        // Disabling builtin Russian module removes 'ru' everywhere, blocks silent re-loading, and keeps preference for auto-restore
        settingsRepo.setLanguageCode("ru")
        assertEquals("ru", LocalizationCatalog.activeLanguageCode)
        repo.setModuleEnabled(LocalizationCatalogState.BUILTIN_RU_MODULE_ID, enabled = false).getOrThrow()
        assertEquals(listOf("en"), LocalizationCatalog.availableLanguages().map { it.code })
        assertEquals("en", LocalizationCatalog.activeLanguageCode)
        assertEquals("ru", settingsRepo.settings.value.languageCode)
        assertEquals(null, LocalizationCatalog.packForCode("ru"))
        assertEquals("en", LocalizationCatalog.setActiveLanguageCode("ru"))
        assertEquals("Create First Hero", LocalizationCatalog.getString(context, R.string.roster_empty_create_cta))
        assertEquals("1 level", LocalizationCatalog.getQuantityString(context, R.plurals.plural_levels, 1))
        assertEquals("Veteran", SwadeRank.VETERAN.title())
        assertEquals(SwadeAmmoPresets.all.first().nameEn, SwadeAmmoPresets.all.first().name())
        assertEquals("Human", SwadeCatalog.ancestryById("swade_core:race_human").name())

        // Verify builtin RU pack cache was released on disable
        val cacheField = LocalizationCatalog::class.java.getDeclaredField("builtinRuPackCache").apply { isAccessible = true }
        assertEquals(null, cacheField.get(LocalizationCatalog))

        // Re-enabling builtin Russian module restores 'ru' automatically
        repo.setModuleEnabled(LocalizationCatalogState.BUILTIN_RU_MODULE_ID, enabled = true).getOrThrow()
        assertEquals(listOf("en", "ru"), LocalizationCatalog.availableLanguages().map { it.code })
        assertEquals("ru", LocalizationCatalog.activeLanguageCode)
        assertEquals("Создать первого героя", LocalizationCatalog.getString(context, R.string.roster_empty_create_cta))
    }

    @Test
    fun `English template export covers UI, uiPlurals, ModelStrings, and SWADE catalog and re-imports cleanly for another language`() {
        val extraUi = LocalizationCatalog.loadBuiltinRuPackage(context)?.uiStrings
            ?.mapValues { (k, _) -> LocalizationParser.collectEnglishReferenceStrings(context)[k] ?: "" }
            ?.filterValues { it.isNotBlank() }
            .orEmpty()
        val templateJson = LocalizationParser.exportEnglishTemplateJson(context, extraUiStrings = extraUi)
        assertTrue(templateJson.contains("\"format\": \"localization\""))
        assertTrue(templateJson.contains("\"languageCode\": \"xx\""))
        assertTrue(templateJson.contains("\"uiPlurals\""))
        assertTrue(templateJson.contains("\"plural_levels\""))
        assertTrue(templateJson.contains("\"swade_core:race_human\""))
        assertTrue(templateJson.contains("\"swade_core:power_bolt\""))

        // Template as-is with languageCode = "es" parses cleanly with 0 errors and 0 placeholder warnings
        val spanishDraft = templateJson
            .replace("\"id\": \"loc_template_xx\"", "\"id\": \"loc_es\"")
            .replace("\"languageCode\": \"xx\"", "\"languageCode\": \"es\"")
            .replace("\"languageName\": \"Language Name\"", "\"languageName\": \"Español\"")
            .replace("\"shortCode\": \"XX\"", "\"shortCode\": \"ES\"")
            .replace("\"badgeText\": \"XX\"", "\"badgeText\": \"ES\"")

        val preview = CustomModuleParser.parsePreview(
            rawSource = spanishDraft,
            fileNameHint = "es_template.json",
            englishReferenceStrings = LocalizationParser.collectEnglishReferenceStrings(context)
        )
        assertTrue("Expected Spanish draft template to parse cleanly: ${preview.errorMessage}", preview.isValid)
        assertEquals(CustomModuleImportFormat.LOCALIZATION_PACKAGE, preview.format)
        assertTrue("Expected zero placeholder warnings in unmodified template, got: ${preview.warnings}", preview.warnings.isEmpty())
        assertTrue(preview.localizationPreview!!.uiStringCount >= 1400)
        assertTrue(preview.localizationPreview!!.uiPluralCount >= 8)
        assertEquals(SwadeCatalog.coreItemIds().size, preview.localizationPreview!!.catalogEntryCount)
    }

    @Test
    fun `first launch language detection maps only ru uk be kk to Russian and never overwrites LocaleManager`() {
        val settingsRepo = AppSettingsRepository.getInstance(context)
        val localeManager = context.getSystemService(android.app.LocaleManager::class.java)
        val sysConfig = android.content.res.Resources.getSystem().configuration
        val originalLocales = sysConfig.locales
        try {
            for (tag in listOf("ru", "ru-RU", "uk", "uk-UA", "be", "kk", "kk-KZ")) {
                sysConfig.setLocales(android.os.LocaleList.forLanguageTags(tag))
                assertEquals("Expected $tag to auto-select ru on first launch", "ru", settingsRepo.resolveFirstLaunchLanguageCode())
            }
            for (tag in listOf("en", "en-US", "de", "fr", "et", "lv", "lt", "de,ru")) {
                sysConfig.setLocales(android.os.LocaleList.forLanguageTags(tag))
                assertEquals("Expected $tag to stay en on first launch", "en", settingsRepo.resolveFirstLaunchLanguageCode())
            }

            // Manual choice & non-destructive fallback must never mutate Android 13 LocaleManager
            if (localeManager != null) {
                localeManager.applicationLocales = android.os.LocaleList.getEmptyLocaleList()
                settingsRepo.setLanguageCode("ru")
                assertTrue(localeManager.applicationLocales.isEmpty)
                settingsRepo.setLanguageCode("en")
                assertTrue(localeManager.applicationLocales.isEmpty)
            }
        } finally {
            sysConfig.setLocales(originalLocales)
        }
    }

    @Test
    fun `partial custom localization always falls back to English even when Russian module is enabled`() = runBlocking {
        val repo = CustomModuleRepository(tempDir, appContext = context, eagerLoadSync = true)
        val settingsRepo = AppSettingsRepository.getInstance(context)
        val enRef = LocalizationParser.collectEnglishReferenceStrings(context)
        val esJson = """
            {
              "schemaVersion": 1,
              "format": "localization",
              "module": {
                "id": "loc_es_partial",
                "name": "Español Parcial",
                "languageCode": "es",
                "languageName": "Español",
                "shortCode": "ES",
                "badgeText": "ES",
                "badgeColorHex": "#E65100",
                "origin": "localization"
              },
              "uiStrings": {
                "roster_empty_create_cta": "Crear primer héroe"
              },
              "uiPlurals": {},
              "catalog": {
                "swade_core:race_human": {
                  "name": "Humano"
                }
              }
            }
        """.trimIndent()
        val preview = CustomModuleParser.parsePreview(
            rawSource = esJson,
            fileNameHint = "es.json",
            englishReferenceStrings = enRef
        )
        assertTrue(preview.isValid)
        repo.importLocalizationModule(
            parsedLocalization = preview.localizationPreview!!.localizationPackage,
            name = preview.suggestedName,
            badgeText = preview.suggestedBadgeText,
            badgeColorHex = preview.suggestedBadgeColorHex
        ).getOrThrow()

        // Both builtin RU and ES are enabled; activate ES
        assertTrue("ru" in LocalizationCatalog.availableLanguages().map { it.code })
        settingsRepo.setLanguageCode("es")
        assertEquals("Crear primer héroe", LocalizationCatalog.getString(context, R.string.roster_empty_create_cta))
        assertEquals("Humano", SwadeCatalog.ancestryById("swade_core:race_human").name())

        // Missing keys/plurals/model strings/ammo presets/catalog must fall back strictly to English, NOT Russian
        assertEquals("Settings", LocalizationCatalog.getString(context, R.string.settings_title))
        assertEquals("2 entries", LocalizationCatalog.getQuantityString(context, R.plurals.plural_entries, 2))
        assertEquals("Veteran", SwadeRank.VETERAN.title())
        assertEquals(SwadeAmmoPresets.all.first().nameEn, SwadeAmmoPresets.all.first().name())
        assertEquals("Elf", SwadeCatalog.ancestryById("swade_core:race_elf").name())
    }
}
