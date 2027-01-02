package com.savagebuilder.app.data

import com.savagebuilder.app.model.CustomModuleParser
import com.savagebuilder.app.model.LocalizationParser
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SchemaVersionTest {

    @Before
    fun setUp() {
        LocalizationCatalog.ensureBuiltinRuAvailable()
    }

    @Test
    fun `missing schemaVersion defaults to v1 without warnings across all four formats`() {
        val charRes = CharacterJsonSerializer.fromJsonWithWarnings(
            rawJson = """{"system":"SWADE","name":"Legacy"}""",
            lang = AppLanguage.EN
        ).getOrThrow()
        assertEquals(1, charRes.schemaVersion)
        assertTrue(charRes.warnings.isEmpty())

        val folderRes = FolderJsonSerializer.fromJsonWithWarnings(
            rawJson = """{"folders":[{"id":"f1","name":"One"}]}""",
            lang = AppLanguage.EN
        ).getOrThrow()
        assertEquals(1, folderRes.schemaVersion)
        assertTrue(folderRes.warnings.isEmpty())

        val modPreview = CustomModuleParser.parsePreview(
            rawSource = """
                {
                  "module": { "id": "m1", "name": "Mod One" },
                  "edges": [{ "id": "e1", "nameEn": "Dash", "descriptionEn": "Fast" }]
                }
            """.trimIndent(),
            lang = AppLanguage.EN
        )
        assertTrue(modPreview.isValid)
        assertTrue(modPreview.warnings.isEmpty())

        val locPreview = CustomModuleParser.parsePreview(
            rawSource = """
                {
                  "format": "localization",
                  "module": { "id": "loc_es", "languageCode": "es", "languageName": "Espanol", "shortCode": "ES" },
                  "uiStrings": { "settings_title": "Ajustes" }
                }
            """.trimIndent(),
            lang = AppLanguage.EN
        )
        assertTrue(locPreview.isValid)
        assertTrue(locPreview.warnings.isEmpty())
    }

    @Test
    fun `newer schemaVersion imports successfully with localized warning in EN and RU`() {
        val charEn = CharacterJsonSerializer.fromJsonWithWarnings(
            rawJson = """{"schemaVersion":3,"system":"SWADE","name":"Future Hero","futureField":true}""",
            lang = AppLanguage.EN
        ).getOrThrow()
        assertEquals("Future Hero", charEn.character.name)
        assertEquals(3, charEn.schemaVersion)
        assertEquals(1, charEn.warnings.size)
        assertTrue(charEn.warnings.first().contains("v3"))
        assertTrue(charEn.warnings.first().contains("v1"))

        val charRu = CharacterJsonSerializer.fromJsonWithWarnings(
            rawJson = """{"schemaVersion":2,"system":"SWADE","name":"Будущий"}""",
            lang = AppLanguage.RU
        ).getOrThrow()
        assertEquals("Будущий", charRu.character.name)
        assertEquals(1, charRu.warnings.size)
        assertTrue(charRu.warnings.first().contains("v2"))
        assertTrue(charRu.warnings.first().contains("персонажа"))

        val folderRes = FolderJsonSerializer.fromJsonWithWarnings(
            rawJson = """{"schemaVersion":4,"folders":[{"id":"f1","name":"Future"}]}""",
            lang = AppLanguage.EN
        ).getOrThrow()
        assertEquals(1, folderRes.folders.size)
        assertEquals(1, folderRes.warnings.size)
        assertTrue(folderRes.warnings.first().contains("v4"))

        val modPreview = CustomModuleParser.parsePreview(
            rawSource = """
                {
                  "schemaVersion": 2,
                  "module": { "id": "m2", "name": "Future Mod" },
                  "edges": [{ "id": "e1", "nameEn": "Edge", "descriptionEn": "Desc" }]
                }
            """.trimIndent(),
            lang = AppLanguage.EN
        )
        assertTrue(modPreview.isValid)
        assertTrue(modPreview.warnings.any { it.contains("v2") && it.contains("rule module") })

        val locPreview = CustomModuleParser.parsePreview(
            rawSource = """
                {
                  "schemaVersion": 5,
                  "format": "localization",
                  "module": { "id": "loc_fr", "languageCode": "fr", "languageName": "Francais", "shortCode": "FR" },
                  "uiStrings": { "settings_title": "Parametres" }
                }
            """.trimIndent(),
            lang = AppLanguage.RU
        )
        assertTrue(locPreview.isValid)
        assertTrue(locPreview.warnings.any { it.contains("v5") && it.contains("пакета локализации") })
    }

    @Test
    fun `invalid schemaVersion warns and falls back to v1, and migrations run sequentially`() {
        val invalid = CharacterJsonSerializer.fromJsonWithWarnings(
            rawJson = """{"schemaVersion":"oops","system":"SWADE","name":"BadVer"}""",
            lang = AppLanguage.EN
        ).getOrThrow()
        assertEquals(1, invalid.schemaVersion)
        assertEquals("BadVer", invalid.character.name)
        assertTrue(invalid.warnings.any { it.contains("schemaVersion") })

        val steps = mutableListOf<String>()
        val obj = JSONObject("""{"schemaVersion":1,"name":"Hero"}""")
        val res = SchemaVersionHelper.checkAndMigrate(
            root = obj,
            kind = JsonSchemaKind.CHARACTER,
            currentVersion = 3,
            lang = AppLanguage.EN,
            migrations = mapOf(
                1 to { json ->
                    steps += "1->2"
                    json.put("migratedV2", true)
                },
                2 to { json ->
                    steps += "2->3"
                    json.put("migratedV3", true)
                }
            )
        )
        assertEquals(listOf("1->2", "2->3"), steps)
        assertEquals(1, res.originalVersion)
        assertEquals(3, res.effectiveVersion)
        assertTrue(obj.getBoolean("migratedV2"))
        assertTrue(obj.getBoolean("migratedV3"))
        assertTrue(res.warnings.isEmpty())
    }
}
