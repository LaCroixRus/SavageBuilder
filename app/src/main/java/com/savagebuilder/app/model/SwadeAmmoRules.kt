package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

data class WeaponAmmoRequirement(
    val ammoGearIds: List<String>,
    val caliberLabel: String
)

object SwadeAmmoRules {

    private val SHORT_LABELS: Map<String, Pair<String, String>> = mapOf(
        "swade_core:gear_arrows_bolts" to ("Arrows / Bolts" to "Стрелы / Болты"),
        "swade_core:gear_sling_stones" to ("Sling Stones" to "Камни для пращи"),
        "swade_core:gear_shot_powder" to ("Shot & Powder" to "Пули и порох"),
        "swade_core:gear_small_bullets" to ("Small Bullets (.22–.32)" to "Патроны .22–.32"),
        "swade_core:gear_medium_bullets" to ("Medium Bullets (9mm–.45)" to "Патроны 9 мм–.45"),
        "swade_core:gear_heavy_bullets" to ("Heavy / Rifle Bullets" to "Винтовочные / крупн."),
        "swade_core:gear_shotgun_buckshot" to ("Shotgun Buckshot 12G" to "Картечь 12G"),
        "swade_core:gear_shotgun_slugs" to ("Shotgun Slugs 12G" to "Пули 12G"),
        "swade_core:gear_laser_battery_pistol" to ("Laser Battery (Pistol)" to "Батарея лаз. (пист.)"),
        "swade_core:gear_laser_battery_rifle" to ("Laser Battery (Rifle)" to "Батарея лаз. (винт.)"),
        "swade_core:gear_laser_battery_gatling" to ("Gatling Power Pack" to "Энергоблок гатлинга")
    )

    private val SHOTGUN_12G_IDS: Set<String> = setOf(
        "swade_core:gear_shotgun_buckshot",
        "swade_core:gear_shotgun_slugs"
    )

    private val PACK_SUFFIX_REGEX = Regex("""\s*\([^)]*(?:шт\.|выстр\.|pcs|shots?|rnds?|pack)\)\s*$""", RegexOption.IGNORE_CASE)

    fun ammoPackSize(catalogGearId: String?, character: SwadeCharacter? = null): Int {
        if (catalogGearId == null) return 1
        val def = if (character != null) SwadeCatalog.resolveGear(character, catalogGearId)
        else SwadeCatalog.gearById(catalogGearId)
        return def?.ammoPackSize?.takeIf { it > 0 } ?: 1
    }

    fun ammoCleanName(
        gear: SwadeGearDef,
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        val raw = gear.name(lang)
        if (gear.category != GearCategory.AMMO) return raw
        return raw.replace(PACK_SUFFIX_REGEX, "").trim()
    }

    fun ammoShortLabel(
        catalogGearId: String,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): String {
        val pair = SHORT_LABELS[catalogGearId]
        if (pair != null) {
            return LocalizationCatalog.tr(
                key = "model_ammo_label_${catalogGearId.substringAfterLast(':')}",
                defaultEn = pair.first,
                legacyRu = pair.second,
                lang = lang
            )
        }
        val def = if (character != null) SwadeCatalog.resolveGear(character, catalogGearId)
        else SwadeCatalog.gearById(catalogGearId)
        return def?.let { ammoCleanName(it, lang) } ?: catalogGearId
    }

    fun requirementForWeapon(
        catalogGearId: String?,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): WeaponAmmoRequirement? {
        if (catalogGearId == null) return null
        val def = if (character != null) SwadeCatalog.resolveGear(character, catalogGearId)
        else SwadeCatalog.gearById(catalogGearId)
        val ammoIds = def?.ammoGearIds.orEmpty()
            .filter { it.isNotBlank() }
        return buildRequirement(ammoIds, lang, character)
    }

    fun requirementForWeaponEntry(
        weapon: InventoryEntry,
        lang: AppLanguage = AppLanguageHolder.current,
        character: SwadeCharacter? = null
    ): WeaponAmmoRequirement? {
        val ammoIds = SwadeAmmoVariantEngine.compatibleAmmoIds(weapon, character)
        return buildRequirement(ammoIds, lang, character)
    }

    private fun buildRequirement(
        ammoIds: List<String>,
        lang: AppLanguage,
        character: SwadeCharacter?
    ): WeaponAmmoRequirement? {
        if (ammoIds.isEmpty()) return null
        val label = if (ammoIds.size > 1 && ammoIds.all { it in SHOTGUN_12G_IDS }) {
            LocalizationCatalog.tr(
                key = "model_ammo_label_12g",
                defaultEn = "12G Shotgun Ammo",
                legacyRu = "Боеприпасы 12G",
                lang = lang
            )
        } else {
            ammoShortLabel(ammoIds.first(), lang, character)
        }
        return WeaponAmmoRequirement(
            ammoGearIds = ammoIds,
            caliberLabel = label
        )
    }

    fun availableCountForWeapon(
        inventoryItems: List<InventoryEntry>,
        weaponCatalogGearId: String?
    ): Int {
        val req = requirementForWeapon(weaponCatalogGearId) ?: return 0
        return inventoryItems
            .filter { it.quantity > 0 && it.catalogGearId in req.ammoGearIds }
            .sumOf { entry ->
                if (entry.isAmmoNormalized) entry.quantity
                else entry.quantity * ammoPackSize(entry.catalogGearId)
            }
    }
}
