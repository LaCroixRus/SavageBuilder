package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

enum class ArmorBodyZone(
    val id: String,
    val titleRu: String,
    val titleEn: String = ""
) {
    HEAD("head", "Голова", "Head"),
    TORSO("torso", "Торс", "Torso"),
    ARMS("arms", "Руки", "Arms"),
    LEGS("legs", "Ноги", "Legs");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_armor_zone_$id", titleEn.ifBlank { titleRu }, titleRu, lang)
}

data class ArmorZoneBreakdown(
    val zoneArmor: Map<ArmorBodyZone, Int>,
    val naturalArmor: Int,
    val zoneSources: Map<ArmorBodyZone, List<String>>
) {
    val head: Int get() = zoneArmor[ArmorBodyZone.HEAD] ?: naturalArmor
    val torso: Int get() = zoneArmor[ArmorBodyZone.TORSO] ?: naturalArmor
    val arms: Int get() = zoneArmor[ArmorBodyZone.ARMS] ?: naturalArmor
    val legs: Int get() = zoneArmor[ArmorBodyZone.LEGS] ?: naturalArmor

    fun armorFor(zone: ArmorBodyZone): Int = zoneArmor[zone] ?: naturalArmor
    fun sourcesFor(zone: ArmorBodyZone): List<String> = zoneSources[zone].orEmpty()
}

object SwadeArmorZones {

    private val HORSE_REGEX = Regex("""конь|\b(?:horse|barding)\b""")
    private val FULL_BODY_REGEX = Regex("""вс[её]\s+тело|\bfull\s+body\b|\ball\b""")
    private val HEAD_REGEX = Regex("""голов|\bhead\b""")
    private val TORSO_REGEX = Regex("""торс|\btorso\b""")
    private val ARMS_REGEX = Regex("""рук|\barms?\b""")
    private val LEGS_REGEX = Regex("""ног|\blegs?\b""")

    fun parseCoverageZones(coverageRu: String?): Set<ArmorBodyZone> {
        if (coverageRu.isNullOrBlank()) return emptySet()
        val lower = coverageRu.trim().lowercase()
        if (HORSE_REGEX.containsMatchIn(lower)) return emptySet()
        if (FULL_BODY_REGEX.containsMatchIn(lower)) {
            return ArmorBodyZone.entries.toSet()
        }
        val zones = linkedSetOf<ArmorBodyZone>()
        if (HEAD_REGEX.containsMatchIn(lower)) zones.add(ArmorBodyZone.HEAD)
        if (TORSO_REGEX.containsMatchIn(lower)) zones.add(ArmorBodyZone.TORSO)
        if (ARMS_REGEX.containsMatchIn(lower)) zones.add(ArmorBodyZone.ARMS)
        if (LEGS_REGEX.containsMatchIn(lower)) zones.add(ArmorBodyZone.LEGS)
        return zones
    }

    fun calculate(
        character: SwadeCharacter,
        lang: AppLanguage = AppLanguageHolder.current
    ): ArmorZoneBreakdown {
        val ancestry = SwadeCatalog.resolveAncestry(character)
        val natural = ancestry.naturalArmor.coerceAtLeast(0)

        val useStructuredWorn = character.isFinalized || character.inventoryItems.isNotEmpty()
        val wornArmorItems = if (useStructuredWorn) {
            character.inventoryItems
                .filter {
                    it.containerId == InventoryContainers.WORN_ID &&
                        it.quantity > 0 &&
                        it.resolvedCategory(character) == GearCategory.ARMOR
                }
        } else {
            emptyList()
        }

        val draftArmorDefs = if (!useStructuredWorn) {
            character.gearIds.mapNotNull { SwadeCatalog.resolveGear(character, it) }
                .filter { it.category == GearCategory.ARMOR }
        } else {
            emptyList()
        }

        val zoneArmor = linkedMapOf<ArmorBodyZone, Int>()
        val zoneSources = linkedMapOf<ArmorBodyZone, List<String>>()

        ArmorBodyZone.entries.forEach { zone ->
            if (useStructuredWorn) {
                val covering = wornArmorItems.filter { entry ->
                    val profile = entry.resolvedProfile(lang, character)
                    val zones = parseCoverageZones(profile.coverageRu ?: profile.coverageEn)
                    zone in zones
                }
                val bestWorn = covering.maxOfOrNull { it.resolvedArmorBonus(character) } ?: 0
                zoneArmor[zone] = bestWorn + natural
                zoneSources[zone] = covering.map { entry ->
                    val bonus = entry.resolvedArmorBonus(character)
                    val name = entry.displayName(lang, character)
                    if (bonus > 0) "$name (+$bonus)" else name
                }
            } else {
                val covering = draftArmorDefs.filter { def ->
                    zone in parseCoverageZones(def.coverageRu ?: def.coverageEn)
                }
                val bestWorn = covering.maxOfOrNull { it.armorBonus } ?: 0
                zoneArmor[zone] = bestWorn + natural
                zoneSources[zone] = covering.map { def ->
                    val name = def.name(lang)
                    if (def.armorBonus > 0) "$name (+${def.armorBonus})" else name
                }
            }
        }

        return ArmorZoneBreakdown(
            zoneArmor = zoneArmor,
            naturalArmor = natural,
            zoneSources = zoneSources
        )
    }
}
