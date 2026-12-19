package com.savagebuilder.app.model

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwadeCatalogIntegrityTest {

    @Test
    fun `catalog JSON assets load with expected item counts and valid fields`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SwadeCatalog.init(context)
        val data = SwadeCatalogLoader.load(context)

        assertEquals(48, data.abilities.size)
        assertEquals(10, data.ancestries.size)
        assertEquals(32, data.skills.size)
        assertEquals(80, data.hindrances.size)
        assertEquals(138, data.edges.size)
        assertEquals(189, data.gear.size)
        assertEquals(54, data.powers.size)

        assertEquals(48, SwadeCatalog.abilities.size)
        assertEquals(10, SwadeCatalog.ancestries.size)
        assertEquals(32, SwadeCatalog.skills.size)
        assertEquals(80, SwadeCatalog.hindrances.size)
        assertEquals(57, SwadeCatalog.hindranceGroups.size)
        assertEquals(138, SwadeCatalog.edges.size)
        assertEquals(189, SwadeCatalog.gear.size)
        assertEquals(54, SwadeCatalog.powers.size)

        // Unique IDs in every catalog collection
        assertEquals(data.abilities.size, data.abilities.map { it.id }.toSet().size)
        assertEquals(data.ancestries.size, data.ancestries.map { it.id }.toSet().size)
        assertEquals(data.skills.size, data.skills.map { it.id }.toSet().size)
        assertEquals(data.hindrances.size, data.hindrances.map { it.id }.toSet().size)
        assertEquals(data.edges.size, data.edges.map { it.id }.toSet().size)
        assertEquals(data.gear.size, data.gear.map { it.id }.toSet().size)
        assertEquals(data.powers.size, data.powers.map { it.id }.toSet().size)

        // Non-blank localized texts and valid numeric bounds
        data.abilities.forEach {
            assertTrue("Blank ability id=${it.id}", it.nameRu.isNotBlank() && it.descriptionRu.isNotBlank())
        }
        data.ancestries.forEach {
            assertTrue("Blank ancestry id=${it.id}", it.nameRu.isNotBlank() && it.summaryRu.isNotBlank())
            assertTrue("Ancestry ${it.id} has no abilities", it.abilities.isNotEmpty())
        }
        data.skills.forEach {
            assertTrue("Blank skill id=${it.id}", it.nameRu.isNotBlank() && it.descriptionRu.isNotBlank())
        }
        data.hindrances.forEach {
            assertTrue("Blank hindrance id=${it.id}", it.nameRu.isNotBlank() && it.descriptionRu.isNotBlank())
            assertTrue("Blank groupId on ${it.id}", it.groupId.isNotBlank())
        }
        data.edges.forEach {
            assertTrue("Blank edge id=${it.id}", it.nameRu.isNotBlank() && it.descriptionRu.isNotBlank())
            assertTrue("Blank reqSummary on ${it.id}", it.reqSummaryRu.isNotBlank())
        }
        data.gear.forEach {
            assertTrue("Blank gear id=${it.id}", it.nameRu.isNotBlank())
            assertTrue("Negative cost on ${it.id}", it.cost >= 0)
            assertTrue("Negative weight on ${it.id}", it.weightKg >= 0.0 && it.weightKg.isFinite())
        }
        data.powers.forEach { power ->
            assertTrue("Blank localized fields on power=${power.id}", power.nameRu.isNotBlank() && power.nameEn.isNotBlank())
            assertTrue("Blank metadata on power=${power.id}", power.ppCostLabel.isNotBlank() && power.rangeRu.isNotBlank() && power.durationRu.isNotBlank())
            assertTrue("Blank reqs/desc on power=${power.id}", power.requirementsRu.isNotBlank() && power.summaryRu.isNotBlank() && power.descriptionRu.isNotBlank())
            assertTrue("Negative ppCost on power=${power.id}", power.ppCost >= 0)
            if (power.damageRu != null) {
                assertTrue(
                    "Invalid damage formula '${power.damageRu}' on power=${power.id}",
                    SwadeDiceRoller.canRollDamage(power.damageRu)
                )
            }
            power.castOptions.forEach { opt ->
                assertTrue("Blank castOption label on power=${power.id}", opt.labelRu.isNotBlank())
                assertTrue("Negative castOption ppCost on power=${power.id}", opt.ppCost >= 0)
                if (opt.damageOverride != null) {
                    assertTrue(
                        "Invalid damageOverride '${opt.damageOverride}' on power=${power.id}",
                        SwadeDiceRoller.canRollDamage(opt.damageOverride)
                    )
                }
            }
        }
    }

    @Test
    fun `all cross-catalog references in ancestries, edges, and ammo rules resolve cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SwadeCatalog.init(context)

        val abilityIds = SwadeCatalog.abilities.map { it.id }.toSet()
        val skillIds = SwadeCatalog.skills.map { it.id }.toSet()
        val hindranceIds = SwadeCatalog.hindrances.map { it.id }.toSet()
        val edgeIds = SwadeCatalog.edges.map { it.id }.toSet()
        val gearIds = SwadeCatalog.gear.map { it.id }.toSet()

        fun validateRequirement(edgeId: String, req: EdgeRequirement) {
            when (req) {
                is EdgeRequirement.SkillReq -> assertTrue(
                    "Edge $edgeId references missing skill ${req.skillId}",
                    req.skillId in skillIds
                )
                is EdgeRequirement.EdgeReq -> assertTrue(
                    "Edge $edgeId references missing edge ${req.edgeId}",
                    req.edgeId in edgeIds
                )
                is EdgeRequirement.HindranceReq -> assertTrue(
                    "Edge $edgeId references missing hindrance ${req.hindranceId}",
                    req.hindranceId in hindranceIds
                )
                is EdgeRequirement.OrReq -> {
                    assertFalse("Empty OrReq on edge $edgeId", req.children.isEmpty())
                    req.children.forEach { child -> validateRequirement(edgeId, child) }
                }
                is EdgeRequirement.AttrReq,
                is EdgeRequirement.RankReq,
                EdgeRequirement.WildCardReq -> Unit
            }
        }

        SwadeCatalog.edges.forEach { edge ->
            edge.requirements.forEach { req -> validateRequirement(edge.id, req) }
        }

        SwadeCatalog.ancestries.forEach { ancestry ->
            ancestry.racialEdgeIds.forEach { eid ->
                assertTrue("Ancestry ${ancestry.id} references missing edge $eid", eid in edgeIds)
            }
            ancestry.racialHindranceIds.forEach { hid ->
                assertTrue("Ancestry ${ancestry.id} references missing hindrance $hid", hid in hindranceIds)
            }
            ancestry.skillStarts.keys.forEach { sid ->
                assertTrue("Ancestry ${ancestry.id} skillStart missing skill $sid", sid in skillIds)
            }
            ancestry.skillMaxOverrides.keys.forEach { sid ->
                assertTrue("Ancestry ${ancestry.id} skillMax missing skill $sid", sid in skillIds)
            }
            ancestry.abilities.forEach { entry ->
                assertTrue(
                    "Ancestry ${ancestry.id} ability entry references unknown ability ${entry.abilityId}",
                    entry.abilityId in abilityIds
                )
            }
        }

        assertNotNull(SwadeCatalog.gearById(InventoryContainers.BACKPACK_GEAR_ID))
        SwadeCatalog.gear
            .filter { it.category == GearCategory.RANGED }
            .forEach { weapon ->
                val req = SwadeAmmoRules.requirementForWeapon(weapon.id)
                if (req != null) {
                    req.ammoGearIds.forEach { ammoId ->
                        assertTrue(
                            "Weapon ${weapon.id} references missing ammo $ammoId",
                            ammoId in gearIds
                        )
                    }
                }
            }
    }

    @Test
    fun `all catalog entities and nested items have valid English translations with zero Cyrillic`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SwadeCatalog.init(context)
        val data = SwadeCatalogLoader.load(context)
        val cyrillicRegex = Regex("""[\u0400-\u04FF]""")

        fun assertRequiredEn(label: String, en: String?) {
            assertTrue("Blank EN on $label", !en.isNullOrBlank())
            assertFalse("Cyrillic found in EN on $label: $en", cyrillicRegex.containsMatchIn(en!!))
        }

        fun assertOptionalEn(label: String, en: String?, ru: String?) {
            val resolved = if (!en.isNullOrBlank()) en else ru
            if (!ru.isNullOrBlank() && cyrillicRegex.containsMatchIn(ru)) {
                assertTrue("Missing EN translation on $label (RU='$ru')", !en.isNullOrBlank())
            }
            if (!resolved.isNullOrBlank()) {
                assertFalse("Cyrillic found in resolved EN on $label: $resolved", cyrillicRegex.containsMatchIn(resolved))
            }
        }

        data.abilities.forEach {
            assertRequiredEn("ability:${it.id}.nameEn", it.nameEn)
            assertRequiredEn("ability:${it.id}.descriptionEn", it.descriptionEn)
            assertOptionalEn("ability:${it.id}.costPointsLabelEn", it.costPointsLabelEn, it.costPointsLabel)
        }

        data.ancestries.forEach { anc ->
            assertRequiredEn("ancestry:${anc.id}.nameEn", anc.nameEn)
            assertRequiredEn("ancestry:${anc.id}.summaryEn", anc.summaryEn)
            anc.abilities.forEachIndexed { idx, ab ->
                assertRequiredEn("ancestry:${anc.id}.abilities[$idx].nameEn", ab.nameEn)
                assertRequiredEn("ancestry:${anc.id}.abilities[$idx].descriptionEn", ab.descriptionEn)
            }
        }

        data.skills.forEach {
            assertRequiredEn("skill:${it.id}.nameEn", it.nameEn)
            assertRequiredEn("skill:${it.id}.descriptionEn", it.descriptionEn)
        }

        SwadeCatalog.hindranceGroups.forEach {
            assertRequiredEn("hindranceGroup:${it.groupId}.nameEn", it.nameEn)
        }

        data.hindrances.forEach {
            assertRequiredEn("hindrance:${it.id}.nameEn", it.nameEn)
            assertRequiredEn("hindrance:${it.id}.descriptionEn", it.descriptionEn)
        }

        data.edges.forEach {
            assertRequiredEn("edge:${it.id}.nameEn", it.nameEn)
            assertRequiredEn("edge:${it.id}.reqSummaryEn", it.reqSummaryEn)
            assertRequiredEn("edge:${it.id}.descriptionEn", it.descriptionEn)
        }

        data.gear.forEach { gear ->
            assertRequiredEn("gear:${gear.id}.nameEn", gear.nameEn)
            assertRequiredEn("gear:${gear.id}.groupEn", gear.groupEn)
            assertOptionalEn("gear:${gear.id}.descriptionEn", gear.descriptionEn, gear.descriptionRu)
            assertOptionalEn("gear:${gear.id}.damageEn", gear.damageEn, gear.damageRu)
            assertOptionalEn("gear:${gear.id}.rangeEn", gear.rangeEn, gear.rangeRu)
            assertOptionalEn("gear:${gear.id}.coverageEn", gear.coverageEn, gear.coverageRu)
            if (SwadeDiceRoller.canRollDamage(gear.damageRu)) {
                val enDamage = gear.damage(com.savagebuilder.app.data.AppLanguage.EN)
                assertTrue(
                    "Invalid EN damage formula '$enDamage' on gear=${gear.id}",
                    SwadeDiceRoller.canRollDamage(enDamage)
                )
            }
        }

        data.powers.forEach { power ->
            assertRequiredEn("power:${power.id}.nameEn", power.nameEn)
            assertOptionalEn("power:${power.id}.ppCostLabelEn", power.ppCostLabelEn, power.ppCostLabel)
            assertRequiredEn("power:${power.id}.rangeEn", power.rangeEn)
            assertRequiredEn("power:${power.id}.durationEn", power.durationEn)
            assertRequiredEn("power:${power.id}.requirementsEn", power.requirementsEn)
            assertOptionalEn("power:${power.id}.damageEn", power.damageEn, power.damageRu)
            assertRequiredEn("power:${power.id}.summaryEn", power.summaryEn)
            assertRequiredEn("power:${power.id}.descriptionEn", power.descriptionEn)
            assertEquals(
                "modifiersEn size mismatch on power=${power.id}",
                power.modifiersRu.size,
                power.modifiersEn.size
            )
            power.modifiersEn.forEachIndexed { idx, line ->
                assertRequiredEn("power:${power.id}.modifiersEn[$idx]", line)
            }
            if (power.damageRu != null && SwadeDiceRoller.canRollDamage(power.damageRu)) {
                val enDamage = power.damage(com.savagebuilder.app.data.AppLanguage.EN)
                assertTrue(
                    "Invalid EN damage formula '$enDamage' on power=${power.id}",
                    SwadeDiceRoller.canRollDamage(enDamage)
                )
            }
            power.castOptions.forEachIndexed { idx, opt ->
                assertRequiredEn("power:${power.id}.castOptions[$idx].labelEn", opt.labelEn)
                assertOptionalEn("power:${power.id}.castOptions[$idx].noteEn", opt.noteEn, opt.noteRu)
            }
        }
    }

    @Test
    fun `ancestry labels, EN container helpers, and serializer localization match fixes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SwadeCatalog.init(context)

        val halfling = SwadeCatalog.ancestryById("swade_core:race_halfling")
        val luckyAbility = halfling.abilities.first { it.abilityId == "swade_core:ability_grant_edge" }
        assertEquals("Удачливый", luckyAbility.nameRu)
        assertEquals("Lucky", luckyAbility.nameEn)

        val construct = SwadeCatalog.abilities.first { it.id == "swade_core:ability_artificial" }
        assertEquals("8 п.", construct.costPointsLabel)
        assertEquals("8 pts.", construct.costPointsLabelEn)

        val halfElfHeritage = SwadeCatalog.abilities.first { it.id == "swade_core:ability_heritage_half_elf" }
        assertFalse(halfElfHeritage.descriptionRu.contains("Agility"))

        assertEquals(
            ContainerPlacement.WORN,
            InventoryContainer.inferDefaultPlacement("custom_1", "Belt Pouch")
        )
        assertEquals(
            ContainerPlacement.WORN,
            InventoryContainer.inferDefaultPlacement("custom_2", "Quiver")
        )
        assertEquals(
            ContainerPlacement.BACKPACK,
            InventoryContainer.inferDefaultPlacement("custom_3", "Saddlebags")
        )
        assertTrue(
            InventoryContainers.hasBackpack(
                listOf(InventoryEntry(customName = "Backpack", quantity = 1))
            )
        )

        val enJson = com.savagebuilder.app.data.CharacterJsonSerializer.toJson(
            SwadeCharacter(name = ""),
            lang = com.savagebuilder.app.data.AppLanguage.EN
        )
        assertTrue(enJson.contains("New Hero"))
        val badImportEn = com.savagebuilder.app.data.CharacterJsonSerializer.fromJson(
            "{}",
            lang = com.savagebuilder.app.data.AppLanguage.EN
        )
        assertTrue(badImportEn.isFailure)
        assertEquals(
            "JSON file is not a SWADE character sheet",
            badImportEn.exceptionOrNull()?.message
        )
    }
}
