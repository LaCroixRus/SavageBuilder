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
    fun `builtin Russian uses standard Android string resources without duplication and covers ModelStrings and SWADE core catalog`() {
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
            .map { it.name to it.getInt(null) }

        val duplicatedRStrings = rStringNames.map { it.first }.filter { it in ruPack.uiStrings }
        assertTrue(
            "Expected zero duplicated R.string keys in localization_ru.json, found: ${duplicatedRStrings.take(10)}",
            duplicatedRStrings.isEmpty()
        )

        val ruRes = LocalizationCatalog.ensureLocalizedResources(context, "ru")
        val blankRuResources = rStringNames.filter { (_, id) ->
            runCatching { ruRes.getString(id) }.getOrNull().isNullOrBlank()
        }.map { it.first }
        assertTrue("Blank or missing strings in res/values-ru/strings.xml: $blankRuResources", blankRuResources.isEmpty())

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

        // Verify live switching EN -> RU -> EN across R.string, R.plurals, ModelStrings, and SwadeCatalog
        val settingsRepo = AppSettingsRepository.getInstance(context)
        assertEquals("Create First Hero", LocalizationCatalog.getString(context, R.string.roster_empty_create_cta))
        assertEquals("1 level", LocalizationCatalog.getQuantityString(context, R.plurals.plural_levels, 1))
        assertEquals("5 levels", LocalizationCatalog.getQuantityString(context, R.plurals.plural_levels, 5))
        assertEquals("Veteran", SwadeRank.VETERAN.title())
        assertEquals("Human", SwadeCatalog.ancestryById("swade_core:race_human").name())
        assertEquals("Bolt", SwadeCatalog.powerById("swade_core:power_bolt")!!.name())

        settingsRepo.setLanguageCode("ru")
        assertEquals("ru", LocalizationCatalog.activeLanguageCode)
        assertEquals("Создать первого героя", LocalizationCatalog.getString(context, R.string.roster_empty_create_cta))
        assertEquals("1 уровень", LocalizationCatalog.getQuantityString(context, R.plurals.plural_levels, 1))
        assertEquals("2 уровня", LocalizationCatalog.getQuantityString(context, R.plurals.plural_levels, 2))
        assertEquals("5 уровней", LocalizationCatalog.getQuantityString(context, R.plurals.plural_levels, 5))
        assertEquals("Ветеран", SwadeRank.VETERAN.title())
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

        // Disabling active 'de' module removes 'de' from switcher and auto-falls back to 'en'
        repo.setModuleEnabled(imported.id, enabled = false).getOrThrow()
        assertFalse("de" in LocalizationCatalog.availableLanguages().map { it.code })
        assertEquals("en", LocalizationCatalog.activeLanguageCode)
        assertEquals("en", settingsRepo.settings.value.languageCode)
        assertEquals("Create First Hero", LocalizationCatalog.getString(context, R.string.roster_empty_create_cta))

        // Re-enable 'de', activate, then delete -> auto-falls back to 'en'
        repo.setModuleEnabled(imported.id, enabled = true).getOrThrow()
        settingsRepo.setLanguageCode("de")
        assertEquals("de", LocalizationCatalog.activeLanguageCode)
        repo.deleteModule(imported.id).getOrThrow()
        assertFalse("de" in LocalizationCatalog.availableLanguages().map { it.code })
        assertEquals("en", LocalizationCatalog.activeLanguageCode)
        assertEquals("en", settingsRepo.settings.value.languageCode)

        // Disabling builtin Russian module removes 'ru' from switcher and falls back to 'en' if active
        settingsRepo.setLanguageCode("ru")
        assertEquals("ru", LocalizationCatalog.activeLanguageCode)
        repo.setModuleEnabled(LocalizationCatalogState.BUILTIN_RU_MODULE_ID, enabled = false).getOrThrow()
        assertEquals(listOf("en"), LocalizationCatalog.availableLanguages().map { it.code })
        assertEquals("en", LocalizationCatalog.activeLanguageCode)
        assertEquals("en", settingsRepo.settings.value.languageCode)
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
    fun `manual language choice always takes priority over Android 13 per-app system locale`() {
        val settingsRepo = AppSettingsRepository.getInstance(context)
        val localeManager = context.getSystemService(android.app.LocaleManager::class.java)
        assertNotNull(localeManager)

        // Simulate OS setting app language to Russian
        localeManager!!.applicationLocales = android.os.LocaleList.forLanguageTags("ru")

        // Manual choice of EN must override OS RU and sync LocaleManager to EN
        settingsRepo.setLanguageCode("en")
        assertTrue(settingsRepo.hasManualLanguageOverride())
        assertEquals("en", settingsRepo.manualLanguageOverride())
        assertEquals("en", settingsRepo.settings.value.languageCode)
        assertEquals("en", localeManager.applicationLocales[0]?.language)

        // Manual choice of custom imported JSON language must stay persisted and not be wiped by OS RU
        localeManager.applicationLocales = android.os.LocaleList.forLanguageTags("ru")
        settingsRepo.setLanguageCode("de")
        assertTrue(settingsRepo.hasManualLanguageOverride())
        assertEquals("de", settingsRepo.manualLanguageOverride())
        assertEquals("de", settingsRepo.settings.value.languageCode)

        // Clearing manual override reverts to following system locale
        settingsRepo.followSystemLanguage()
        assertFalse(settingsRepo.hasManualLanguageOverride())
        assertEquals(null, settingsRepo.manualLanguageOverride())
        assertTrue(localeManager.applicationLocales.isEmpty)
    }
}
