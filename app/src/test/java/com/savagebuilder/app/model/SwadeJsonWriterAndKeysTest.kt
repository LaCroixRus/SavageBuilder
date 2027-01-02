package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.LocalizationCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SwadeJsonWriterAndKeysTest {

    @Before
    fun setUp() {
        LocalizationCatalog.ensureBuiltinRuAvailable()
    }

    @Test
    fun `SwadeJsonWriter escapes strings, formats numbers and empties, and round-trips nested JSON`() {
        val payload = linkedMapOf<String, Any?>(
            "escaped" to "line1\nline2\r\t\"quoted\"\\slash\b\u000C\u0001\u001F",
            "wholeDouble" to 12.0,
            "fractionDouble" to 3.25,
            "nanDouble" to Double.NaN,
            "infDouble" to Double.POSITIVE_INFINITY,
            "wholeFloat" to 5.0f,
            "flagTrue" to true,
            "flagFalse" to false,
            "nothing" to null,
            "emptyList" to emptyList<Any>(),
            "emptyMap" to emptyMap<String, Any>(),
            "nested" to linkedMapOf(
                "items" to listOf(1L, "two", mapOf("inner" to true))
            )
        )

        val json = SwadeJsonWriter.format(payload)
        assertTrue(json.contains("\"emptyList\": []"))
        assertTrue(json.contains("\"emptyMap\": {}"))
        assertTrue(json.contains("\"wholeDouble\": 12"))
        assertTrue(json.contains("\"nanDouble\": 0"))
        assertTrue(json.contains("\"infDouble\": 0"))
        assertTrue(json.contains("\"wholeFloat\": 5"))
        assertTrue(json.contains("\\u0001"))
        assertTrue(json.contains("\\u001f"))

        val reparsed = SwadeJsonParser.parseObject(json)
        assertEquals(payload["escaped"], reparsed["escaped"])
        assertEquals(12L, reparsed["wholeDouble"])
        assertEquals(3.25, reparsed["fractionDouble"])
        assertEquals(0L, reparsed["nanDouble"])
        assertEquals(0L, reparsed["infDouble"])
        assertEquals(5L, reparsed["wholeFloat"])
        assertEquals(true, reparsed["flagTrue"])
        assertEquals(false, reparsed["flagFalse"])
        assertEquals(null, reparsed["nothing"])
        assertEquals(emptyList<Any>(), reparsed["emptyList"])
        assertEquals(emptyMap<String, Any>(), reparsed["emptyMap"])

        @Suppress("UNCHECKED_CAST")
        val nested = reparsed["nested"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val items = nested["items"] as List<Any?>
        assertEquals(1L, items[0])
        assertEquals("two", items[1])
        assertEquals(mapOf("inner" to true), items[2])
    }

    @Test
    fun `SwadeCatalogLoader provides neutral English defaults when localized fields are omitted`() {
        val ability = SwadeCatalogLoader.parseAbilityObject(
            obj = mapOf(
                "id" to "test:ability",
                "nameEn" to "Quick Step",
                "descriptionEn" to "Moves faster."
            ),
            allowSingleLangFallback = true
        )
        assertEquals("1 п.", ability.costPointsLabel)
        assertEquals("1 pt.", ability.costPointsLabelEn)
        assertEquals("1 pt.", ability.costPoints(AppLanguage.EN))
        assertEquals("1 п.", ability.costPoints(AppLanguage.RU))

        val edgeStrict = SwadeCatalogLoader.parseEdgeObject(
            obj = mapOf(
                "id" to "test:edge_strict",
                "nameRu" to "Рывок",
                "nameEn" to "Dash",
                "descriptionRu" to "Быстрый.",
                "descriptionEn" to "Fast."
            ),
            allowSingleLangFallback = false
        )
        assertEquals("Новичок", edgeStrict.reqSummaryRu)
        assertEquals("Novice", edgeStrict.reqSummaryEn)
        assertEquals("Novice", edgeStrict.reqSummary(AppLanguage.EN))
        assertEquals("Новичок", edgeStrict.reqSummary(AppLanguage.RU))

        val edgeFallback = SwadeCatalogLoader.parseEdgeObject(
            obj = mapOf(
                "id" to "test:edge_custom",
                "nameEn" to "Skyward",
                "descriptionEn" to "Can glide."
            ),
            allowSingleLangFallback = true
        )
        assertEquals("Новичок", edgeFallback.reqSummaryRu)
        assertEquals("Novice", edgeFallback.reqSummaryEn)
        assertEquals("Novice", edgeFallback.reqSummary(AppLanguage.EN))

        val power = SwadeCatalogLoader.parsePowerObject(
            obj = mapOf(
                "id" to "test:power",
                "nameEn" to "Spark",
                "summaryEn" to "A tiny spark.",
                "descriptionEn" to "Creates a tiny spark."
            ),
            allowSingleLangFallback = true
        )
        assertEquals("Smarts", power.range(AppLanguage.EN))
        assertEquals("Смк", power.range(AppLanguage.RU))
        assertEquals("Novice", power.requirements(AppLanguage.EN))
        assertEquals("Новичок", power.requirements(AppLanguage.RU))
        assertEquals("5", power.duration(AppLanguage.EN))

        val preview = CustomModuleParser.parsePreview(
            rawSource = """
                {
                  "module": { "id": "en_defaults", "name": "EN Defaults" },
                  "edges": [
                    { "id": "edge_a", "nameEn": "Edge A", "descriptionEn": "Desc A" }
                  ],
                  "powers": [
                    { "id": "power_a", "nameEn": "Power A", "descriptionEn": "Desc P" }
                  ],
                  "abilities": [
                    { "id": "ab_a", "nameEn": "Ability A", "descriptionEn": "Desc Ab" }
                  ]
                }
            """.trimIndent(),
            lang = AppLanguage.EN
        )
        assertTrue("Expected valid EN-only module: ${preview.errorMessage}", preview.isValid)
        val pkg = preview.pkg!!
        assertEquals("Novice", pkg.edges.single().reqSummary(AppLanguage.EN))
        assertEquals("Smarts", pkg.powers.single().range(AppLanguage.EN))
        assertEquals("Novice", pkg.powers.single().requirements(AppLanguage.EN))
        assertEquals("1 pt.", pkg.abilities.single().costPoints(AppLanguage.EN))
    }

    @Test
    fun `SwadeCalculator cache keys ignore volatile tracker fields and invalidate on rule fields`() {
        val base = SwadeCharacter(
            id = "hero-cache",
            name = "Base",
            ancestryId = "swade_core:race_human",
            agilityDie = 6L,
            smartsDie = 6L,
            spiritDie = 6L,
            strengthDie = 6L,
            vigorDie = 6L,
            skills = mapOf("swade_core:skill_fighting" to 6L),
            edgeIds = listOf("swade_core:edge_alertness"),
            hindrances = listOf("swade_core:hindrance_loyal_minor"),
            isFinalized = true
        )

        val nonRuleVariant = base.copy(
            name = "Renamed",
            concept = "Updated concept",
            background = "New story",
            notes = "Remember to buy rations",
            wounds = 2L,
            fatigue = 1L,
            bennies = 0L,
            shaken = true,
            distracted = true,
            vulnerable = true,
            powerPointsUsed = 5L,
            purseMoney = 999L,
            rollHistory = listOf(
                RollHistoryEntry(
                    id = "r1",
                    timestampMs = 1L,
                    kind = RollKind.TRAIT,
                    label = "Fighting",
                    traitDieSides = 6,
                    traitRolls = listOf(6, 1),
                    wildRolls = listOf(4),
                    modifier = 0,
                    traitTotal = 7,
                    wildTotal = 4,
                    finalResult = 7,
                    isCriticalFailure = false,
                    raises = 0
                )
            )
        )

        assertEquals(
            SwadeCalculator.derivedStatsCacheKey(base),
            SwadeCalculator.derivedStatsCacheKey(nonRuleVariant)
        )
        assertEquals(
            SwadeCalculator.budgetCacheKey(base),
            SwadeCalculator.budgetCacheKey(nonRuleVariant)
        )

        // Derived stats key invalidates on rule fields affecting derived stats
        assertNotEquals(
            SwadeCalculator.derivedStatsCacheKey(base),
            SwadeCalculator.derivedStatsCacheKey(base.copy(edgeIds = base.edgeIds + "swade_core:edge_block"))
        )
        assertNotEquals(
            SwadeCalculator.derivedStatsCacheKey(base),
            SwadeCalculator.derivedStatsCacheKey(base.copy(skills = base.skills + ("swade_core:skill_fighting" to 8L)))
        )
        assertNotEquals(
            SwadeCalculator.derivedStatsCacheKey(base),
            SwadeCalculator.derivedStatsCacheKey(
                base.copy(
                    inventoryItems = listOf(
                        InventoryEntry(
                            uid = "armor-1",
                            customName = "Leather",
                            category = GearCategory.ARMOR,
                            armorBonus = 2,
                            containerId = InventoryContainers.WORN_ID
                        )
                    )
                )
            )
        )

        // Derived stats key ignores non-derived attributes like smartsDie/advances, while budget key invalidates
        val smartsChanged = base.copy(smartsDie = 8L)
        assertEquals(
            SwadeCalculator.derivedStatsCacheKey(base),
            SwadeCalculator.derivedStatsCacheKey(smartsChanged)
        )
        assertNotEquals(
            SwadeCalculator.budgetCacheKey(base),
            SwadeCalculator.budgetCacheKey(smartsChanged)
        )
        assertNotEquals(
            SwadeCalculator.budgetCacheKey(base),
            SwadeCalculator.budgetCacheKey(base.copy(advances = 2L))
        )
        assertNotEquals(
            SwadeCalculator.budgetCacheKey(base),
            SwadeCalculator.budgetCacheKey(base.copy(hindrancePtsSkill = 1L))
        )
    }

    @Test
    fun `SwadeJsonParser preserves comment-like sequences inside strings and handles JSONC syntax`() {
        val jsonc = "\uFEFF" + """
            // Leading single-line comment
            {
              /* Leading block comment */
              "url": "https://example.com/a//b", // inline comment
              "blockInString": "value /* not a comment */ end",
              "escapedQuote": "say \"hello // world\" /* ok */",
              "items": [
                "first", // after array element
                /* between elements */
                "second", // trailing comma in array
              ],
              "trailing": 42, // trailing comma in object
            }
            /* Trailing block comment */
        """.trimIndent()

        val parsed = SwadeJsonParser.parseObject(jsonc)
        assertEquals("https://example.com/a//b", parsed["url"])
        assertEquals("value /* not a comment */ end", parsed["blockInString"])
        assertEquals("say \"hello // world\" /* ok */", parsed["escapedQuote"])
        assertEquals(listOf("first", "second"), parsed["items"])
        assertEquals(42L, parsed["trailing"])

        val unterminated = runCatching {
            SwadeJsonParser.parseObject("""{ "a": 1 /* never closed }""")
        }
        assertTrue("Expected failure on unterminated block comment", unterminated.isFailure)
    }
}
