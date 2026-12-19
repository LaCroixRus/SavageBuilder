package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

data class WeaponAmmoRequirement(
    val ammoGearIds: List<String>,
    val caliberLabel: String
)

object SwadeAmmoRules {

    private val PACK_SIZES: Map<String, Int> = mapOf(
        "swade_core:gear_arrows_bolts" to 5,
        "swade_core:gear_sling_stones" to 20,
        "swade_core:gear_shot_powder" to 10,
        "swade_core:gear_small_bullets" to 50,
        "swade_core:gear_medium_bullets" to 50,
        "swade_core:gear_heavy_bullets" to 50,
        "swade_core:gear_shotgun_buckshot" to 25,
        "swade_core:gear_shotgun_slugs" to 25,
        "swade_core:gear_laser_battery_pistol" to 24,
        "swade_core:gear_laser_battery_rifle" to 48,
        "swade_core:gear_laser_battery_gatling" to 200
    )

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

    private val PACK_SUFFIX_REGEX = Regex("""\s*\([^)]*(?:шт\.|выстр\.|pcs|shots?|rnds?|pack)\)\s*$""", RegexOption.IGNORE_CASE)

    fun ammoPackSize(catalogGearId: String?): Int {
        if (catalogGearId == null) return 1
        SwadeCatalog.gearById(catalogGearId)?.ammoPackSize?.takeIf { it > 0 }?.let { return it }
        return PACK_SIZES[catalogGearId] ?: 1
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
        lang: AppLanguage = AppLanguageHolder.current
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
        return SwadeCatalog.gearById(catalogGearId)?.let { ammoCleanName(it, lang) }
            ?: catalogGearId
    }

    fun requirementForWeapon(
        catalogGearId: String?,
        lang: AppLanguage = AppLanguageHolder.current
    ): WeaponAmmoRequirement? {
        if (catalogGearId == null) return null
        val customAmmoIds = SwadeCatalog.gearById(catalogGearId)?.ammoGearIds.orEmpty()
            .filter { it.isNotBlank() }
        if (customAmmoIds.isNotEmpty()) {
            return WeaponAmmoRequirement(
                ammoGearIds = customAmmoIds,
                caliberLabel = ammoShortLabel(customAmmoIds.first(), lang)
            )
        }
        return when (catalogGearId) {
            "swade_core:gear_bow",
            "swade_core:gear_crossbow",
            "swade_core:gear_english_longbow" -> WeaponAmmoRequirement(
                ammoGearIds = listOf("swade_core:gear_arrows_bolts"),
                caliberLabel = ammoShortLabel("swade_core:gear_arrows_bolts", lang)
            )

            "swade_core:gear_sling" -> WeaponAmmoRequirement(
                ammoGearIds = listOf("swade_core:gear_sling_stones"),
                caliberLabel = ammoShortLabel("swade_core:gear_sling_stones", lang)
            )

            "swade_core:gear_brown_bess",
            "swade_core:gear_blunderbuss",
            "swade_core:gear_flintlock_pistol",
            "swade_core:gear_kentucky_rifle",
            "swade_core:gear_springfield_52",
            "swade_core:gear_cannon" -> WeaponAmmoRequirement(
                ammoGearIds = listOf("swade_core:gear_shot_powder"),
                caliberLabel = ammoShortLabel("swade_core:gear_shot_powder", lang)
            )

            "swade_core:gear_ruger_22" -> WeaponAmmoRequirement(
                ammoGearIds = listOf("swade_core:gear_small_bullets"),
                caliberLabel = ammoShortLabel("swade_core:gear_small_bullets", lang)
            )

            "swade_core:gear_derringer",
            "swade_core:gear_colt_dragoon",
            "swade_core:gear_colt_peacemaker",
            "swade_core:gear_colt_1911",
            "swade_core:gear_glock_9mm",
            "swade_core:gear_sw_357",
            "swade_core:gear_sw_44",
            "swade_core:gear_mp5",
            "swade_core:gear_mp40",
            "swade_core:gear_tommy_gun",
            "swade_core:gear_uzi" -> WeaponAmmoRequirement(
                ammoGearIds = listOf("swade_core:gear_medium_bullets"),
                caliberLabel = ammoShortLabel("swade_core:gear_medium_bullets", lang)
            )

            "swade_core:gear_double_barrel_shotgun",
            "swade_core:gear_pump_shotgun",
            "swade_core:gear_sawed_off_shotgun",
            "swade_core:gear_streetsweeper" -> WeaponAmmoRequirement(
                ammoGearIds = listOf(
                    "swade_core:gear_shotgun_buckshot",
                    "swade_core:gear_shotgun_slugs"
                ),
                caliberLabel = LocalizationCatalog.tr(
                    key = "model_ammo_label_12g",
                    defaultEn = "12G Shotgun Ammo",
                    legacyRu = "Боеприпасы 12G",
                    lang = lang
                )
            )

            "swade_core:gear_desert_eagle",
            "swade_core:gear_barrett_50",
            "swade_core:gear_m1_garand",
            "swade_core:gear_hunting_rifle",
            "swade_core:gear_sharps_big_50",
            "swade_core:gear_spencer_carbine",
            "swade_core:gear_winchester_73",
            "swade_core:gear_ak47",
            "swade_core:gear_m16",
            "swade_core:gear_hk_g3",
            "swade_core:gear_steyr_aug",
            "swade_core:gear_gatling_gun",
            "swade_core:gear_fn_minimi",
            "swade_core:gear_m60",
            "swade_core:gear_browning_m2",
            "swade_core:gear_minigun" -> WeaponAmmoRequirement(
                ammoGearIds = listOf("swade_core:gear_heavy_bullets"),
                caliberLabel = ammoShortLabel("swade_core:gear_heavy_bullets", lang)
            )

            "swade_core:gear_laser_pistol" -> WeaponAmmoRequirement(
                ammoGearIds = listOf("swade_core:gear_laser_battery_pistol"),
                caliberLabel = ammoShortLabel("swade_core:gear_laser_battery_pistol", lang)
            )

            "swade_core:gear_laser_smg",
            "swade_core:gear_laser_rifle" -> WeaponAmmoRequirement(
                ammoGearIds = listOf("swade_core:gear_laser_battery_rifle"),
                caliberLabel = ammoShortLabel("swade_core:gear_laser_battery_rifle", lang)
            )

            "swade_core:gear_gatling_laser" -> WeaponAmmoRequirement(
                ammoGearIds = listOf("swade_core:gear_laser_battery_gatling"),
                caliberLabel = ammoShortLabel("swade_core:gear_laser_battery_gatling", lang)
            )

            else -> null
        }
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
