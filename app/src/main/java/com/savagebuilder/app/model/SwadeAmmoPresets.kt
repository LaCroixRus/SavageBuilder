package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import kotlin.math.ceil

enum class AmmoPresetGroup(
    val id: String,
    val titleEn: String,
    val titleRu: String
) {
    FIREARM(
        id = "firearm",
        titleEn = "For Most Firearms (bullets & slugs)",
        titleRu = "Для огнестрельного оружия (пули и пулевые 12G)"
    ),
    SHOT_SHELL(
        id = "shot_shell",
        titleEn = "For Shot Shells (12G buckshot)",
        titleRu = "Для дробовых патронов (картечь / дробь 12G)"
    );

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_ammo_preset_group_$id", titleEn, titleRu, lang)
}

data class AmmoPresetDef(
    val id: String,
    val group: AmmoPresetGroup,
    val nameEn: String,
    val nameRu: String,
    val shortTagEn: String,
    val shortTagRu: String,
    val costMultiplier: Int,
    val flatDamage: Int = 0,
    val shotgunFlatDamage: Int? = null,
    val apBonus: Int = 0,
    val damageDieStep: Int = 0,
    val attackBonus: Int = 0,
    val damageType: DamageElementType = DamageElementType.NONE,
    val allowSmallBullets: Boolean = true,
    val notesEn: String,
    val notesRu: String,
    val costNoteEn: String? = null,
    val costNoteRu: String? = null
) {
    fun name(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_ammo_preset_${id}_name", nameEn, nameRu, lang)

    fun shortTag(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_ammo_preset_${id}_short", shortTagEn, shortTagRu, lang)

    fun notes(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_ammo_preset_${id}_notes", notesEn, notesRu, lang)

    fun costMultiplierLabel(lang: AppLanguage = AppLanguageHolder.current): String {
        val extra = if (!costNoteEn.isNullOrBlank()) {
            LocalizationCatalog.tr("model_ammo_preset_${id}_cost_note", costNoteEn, costNoteRu, lang)
        } else {
            null
        }
        return if (extra.isNullOrBlank()) "×$costMultiplier" else "×$costMultiplier $extra"
    }

    fun effectiveFlatDamage(isShotgun12G: Boolean): Int =
        if (isShotgun12G && shotgunFlatDamage != null) shotgunFlatDamage else flatDamage

    fun toAmmoModifiers(
        isShotgun12G: Boolean,
        existingShotgunProfileMode: ShotgunProfileMode = ShotgunProfileMode.WEAPON_DEFAULT
    ): AmmoModifiers = AmmoModifiers(
        apBonus = apBonus,
        flatDamage = effectiveFlatDamage(isShotgun12G),
        damageDieStep = damageDieStep,
        attackBonus = attackBonus,
        damageType = damageType,
        customDamageType = "",
        shotgunProfileMode = if (existingShotgunProfileMode != ShotgunProfileMode.WEAPON_DEFAULT) {
            existingShotgunProfileMode
        } else if (group == AmmoPresetGroup.SHOT_SHELL) {
            ShotgunProfileMode.BUCKSHOT
        } else {
            ShotgunProfileMode.WEAPON_DEFAULT
        }
    )

    fun toUpgradeModifiers(
        isShotgun12G: Boolean,
        lang: AppLanguage = AppLanguageHolder.current
    ): List<GearUpgradeModifier> {
        val result = mutableListOf<GearUpgradeModifier>()
        val tag = shortTag(lang)
        val dmgVal = effectiveFlatDamage(isShotgun12G)
        if (dmgVal != 0) {
            result += GearUpgradeModifier(
                id = "${SwadeAmmoPresets.PRESET_UPGRADE_ID_PREFIX}${id}_dmg",
                label = tag,
                kind = GearUpgradeKind.FLAT_DAMAGE,
                value = dmgVal,
                damageType = damageType,
                enabled = true
            )
        } else if (damageType != DamageElementType.NONE) {
            result += GearUpgradeModifier(
                id = "${SwadeAmmoPresets.PRESET_UPGRADE_ID_PREFIX}${id}_elem",
                label = tag,
                kind = GearUpgradeKind.FLAT_DAMAGE,
                value = 0,
                damageType = damageType,
                enabled = true
            )
        }
        if (apBonus != 0) {
            result += GearUpgradeModifier(
                id = "${SwadeAmmoPresets.PRESET_UPGRADE_ID_PREFIX}${id}_ap",
                label = tag,
                kind = GearUpgradeKind.AP_BONUS,
                value = apBonus,
                enabled = true
            )
        }
        if (damageDieStep != 0) {
            result += GearUpgradeModifier(
                id = "${SwadeAmmoPresets.PRESET_UPGRADE_ID_PREFIX}${id}_step",
                label = tag,
                kind = GearUpgradeKind.DAMAGE_DIE_STEP,
                value = damageDieStep,
                enabled = true
            )
        }
        if (attackBonus != 0) {
            result += GearUpgradeModifier(
                id = "${SwadeAmmoPresets.PRESET_UPGRADE_ID_PREFIX}${id}_atk",
                label = tag,
                kind = GearUpgradeKind.ATTACK_BONUS,
                value = attackBonus,
                enabled = true
            )
        }
        return result
    }

    fun summaryText(
        isShotgun12G: Boolean,
        lang: AppLanguage = AppLanguageHolder.current
    ): String = toAmmoModifiers(isShotgun12G).summaryText(lang, includeShotgunMode = false)
}

/**
 * Single registry of all 17 Tactical SWADE - Modern Gun Options ammo presets,
 * shared by Inventory ItemModifierDialog and GearConstructorScreen.
 */
object SwadeAmmoPresets {

    const val PRESET_UPGRADE_ID_PREFIX = "ammo_preset_"
    const val SMALL_BULLETS_GEAR_ID = "swade_core:gear_small_bullets"
    private const val NOTE_MARKER = "[Tactical SWADE]"

    val all: List<AmmoPresetDef> = listOf(
        // === For Most Firearms (bullets & shotgun slugs) ===
        AmmoPresetDef(
            id = "ap",
            group = AmmoPresetGroup.FIREARM,
            nameEn = "Armor-Piercing (AP)",
            nameRu = "Бронебойные (AP)",
            shortTagEn = "AP",
            shortTagRu = "AP",
            costMultiplier = 2,
            flatDamage = -1,
            apBonus = 2,
            notesEn = "AP 2 (or +2 to existing AP), -1 to Damage.",
            notesRu = "AP 2 (или +2 к существующему ББ), −1 к урону."
        ),
        AmmoPresetDef(
            id = "sabot",
            group = AmmoPresetGroup.FIREARM,
            nameEn = "Discarded Sabot",
            nameRu = "Подкалиберные (Sabot)",
            shortTagEn = "Sabot",
            shortTagRu = "Sabot",
            costMultiplier = 100,
            apBonus = 3,
            allowSmallBullets = false,
            notesEn = "AP 3 (or +3 to existing AP) and Heavy Weapon (HW). Cannot apply to small bullets (.22-.32). Military requisition: x25.",
            notesRu = "AP 3 (или +3 к существующему ББ) и Тяжёлое оружие (HW). Нельзя для малых пуль (.22–.32). Для военных: ×25.",
            costNoteEn = "(mil. ×25)",
            costNoteRu = "(арм. ×25)"
        ),
        AmmoPresetDef(
            id = "hand_matched",
            group = AmmoPresetGroup.FIREARM,
            nameEn = "Hand-Matched",
            nameRu = "Подогнанные (Hand-Matched)",
            shortTagEn = "Matched",
            shortTagRu = "Подогн.",
            costMultiplier = 5,
            notesEn = "Crafted for one particular gun. +1 to Shooting when making aimed shots.",
            notesRu = "Изготовлены под один конкретный ствол. +1 к Стрельбе при прицельном выстреле."
        ),
        AmmoPresetDef(
            id = "hollow_point",
            group = AmmoPresetGroup.FIREARM,
            nameEn = "Hollow-Point (HP)",
            nameRu = "Экспансивные (HP)",
            shortTagEn = "HP",
            shortTagRu = "HP",
            costMultiplier = 2,
            flatDamage = 1,
            notesEn = "+1 to Damage, but target's Armor is doubled.",
            notesRu = "+1 к урону, но броня цели удваивается."
        ),
        AmmoPresetDef(
            id = "incendiary",
            group = AmmoPresetGroup.FIREARM,
            nameEn = "Incendiary",
            nameRu = "Зажигательные",
            shortTagEn = "Incend.",
            shortTagRu = "Зажиг.",
            costMultiplier = 3,
            damageType = DamageElementType.FIRE,
            notesEn = "White phosphorus round; uses Fire rules from Savage Worlds.",
            notesRu = "Белый фосфор; используются правила огня и воспламенения из SWADE."
        ),
        AmmoPresetDef(
            id = "liquid",
            group = AmmoPresetGroup.FIREARM,
            nameEn = "Liquid",
            nameRu = "С жидкостью (Liquid)",
            shortTagEn = "Liquid",
            shortTagRu = "Жидк.",
            costMultiplier = 4,
            flatDamage = 1,
            notesEn = "HP effects (+1 Damage, Armor doubled) plus liquid payload: partial poison dose (Vigor +1 per bullet fewer than 4 hitting) or holy water. Plus cost of liquid.",
            notesRu = "Эффекты HP (+1 к урону, броня ×2) + жидкость: частичная доза яда (Выносливость +1 за каждую пулю меньше 4) или святая вода. Плюс цена жидкости.",
            costNoteEn = "(+liquid)",
            costNoteRu = "(+жидк.)"
        ),
        AmmoPresetDef(
            id = "overpressure",
            group = AmmoPresetGroup.FIREARM,
            nameEn = "Overpressure (+P)",
            nameRu = "Усиленные (+P)",
            shortTagEn = "+P",
            shortTagRu = "+P",
            costMultiplier = 3,
            flatDamage = 1,
            notesEn = "+1 to Damage, +2 to Notice for Hearing Gunshots, increases any Recoil penalty by -1.",
            notesRu = "+1 к урону, +2 к Вниманию для обнаружения выстрела, штраф отдачи усиливается на −1."
        ),
        AmmoPresetDef(
            id = "rubber",
            group = AmmoPresetGroup.FIREARM,
            nameEn = "Rubber",
            nameRu = "Резиновые (Rubber)",
            shortTagEn = "Rubber",
            shortTagRu = "Резин.",
            costMultiplier = 2,
            flatDamage = -2,
            shotgunFlatDamage = -3,
            notesEn = "Less-than-lethal (-2 Damage, -3 for shotguns/slugs). Extras knocked out non-lethally; vs Wild Cards first Wound is Fatigue.",
            notesRu = "Нелетальные (−2 к урону, −3 для дробовиков/пуль 12G). Статисты вырубаются без убийства; у Диких карт первая Рана становится Усталостью."
        ),
        AmmoPresetDef(
            id = "silent",
            group = AmmoPresetGroup.FIREARM,
            nameEn = "Silent (Subsonic)",
            nameRu = "Дозвуковые (Silent)",
            shortTagEn = "Silent",
            shortTagRu = "Дозвук.",
            costMultiplier = 10,
            flatDamage = -1,
            notesEn = "Subsonic covert-ops ammunition (-1 Damage). Harder to hear on Hearing Gunshots rolls.",
            notesRu = "Дозвуковые патроны для скрытых операций (−1 к урону). Преимущество при проверках слышимости выстрела."
        ),
        AmmoPresetDef(
            id = "silver",
            group = AmmoPresetGroup.FIREARM,
            nameEn = "Silver",
            nameRu = "Серебряные (Silver)",
            shortTagEn = "Silver",
            shortTagRu = "Серебр.",
            costMultiplier = 50,
            flatDamage = -1,
            notesEn = "Supernatural effect per GM/setting. -1 to Damage against normal targets.",
            notesRu = "Особый эффект против сверхъестественных существ (по решению мастера). −1 к урону по обычным целям."
        ),
        AmmoPresetDef(
            id = "tracer",
            group = AmmoPresetGroup.FIREARM,
            nameEn = "Tracer",
            nameRu = "Трассирующие (Tracer)",
            shortTagEn = "Tracer",
            shortTagRu = "Трасс.",
            costMultiplier = 3,
            notesEn = "+1 to Shooting when firing at RoF 3+, adds RoF to others' Notice rolls to spot shooter.",
            notesRu = "+1 к Стрельбе при СкС 3+; добавляет СкС к проверкам Внимания противников при обнаружении стрелка."
        ),

        // === For Shot Shells (12G buckshot) ===
        AmmoPresetDef(
            id = "dragons_breath",
            group = AmmoPresetGroup.SHOT_SHELL,
            nameEn = "Dragon's Breath",
            nameRu = "Дыхание дракона",
            shortTagEn = "Dragon's Breath",
            shortTagRu = "Дых. дракона",
            costMultiplier = 5,
            damageType = DamageElementType.FIRE,
            notesEn = "1d6 fire damage in a Cone template (2d6 in cinematic games).",
            notesRu = "1d6 огненного урона в шаблоне Конуса (2d6 в кинематографичной игре)."
        ),
        AmmoPresetDef(
            id = "explosive",
            group = AmmoPresetGroup.SHOT_SHELL,
            nameEn = "Explosive†",
            nameRu = "Разрывные†",
            shortTagEn = "Explosive",
            shortTagRu = "Разрывн.",
            costMultiplier = 50,
            notesEn = "Damage becomes 2d8 in an SBT. Loud (+8 Notice for Hearing Gunshots, negates silencer, cannot combine with Silent).",
            notesRu = "Урон становится 2d8 в МШВ (SBT). Громкие (+8 к Вниманию, сводят на нет глушитель, несовместимы с Silent)."
        ),
        AmmoPresetDef(
            id = "gas_smoke",
            group = AmmoPresetGroup.SHOT_SHELL,
            nameEn = "Gas/Smoke*",
            nameRu = "Газовые / дымовые*",
            shortTagEn = "Gas/Smoke",
            shortTagRu = "Газ/дым",
            costMultiplier = 3,
            notesEn = "Fills SBT with gas or smoke (-4 vision). Double barrel: MBT instead of SBT. Plus cost of any gas.",
            notesRu = "Заполняют МШВ газом или дымом (−4 видимость). При дуплете — СШВ вместо МШВ. Плюс цена газа.",
            costNoteEn = "(+gas)",
            costNoteRu = "(+газ)"
        ),
        AmmoPresetDef(
            id = "flechette",
            group = AmmoPresetGroup.SHOT_SHELL,
            nameEn = "Flechette",
            nameRu = "Флешетты",
            shortTagEn = "Flechette",
            shortTagRu = "Флешет.",
            costMultiplier = 2,
            flatDamage = -1,
            notesEn = "-1 to Damage, target is at -1 on Bleeding Out rolls. +1 Intimidation vs witnessing allied Extras after a kill.",
            notesRu = "−1 к урону, цель получает −1 к броскам на истекание кровью. +1 к Запугиванию свидетелей-статистов после убийства."
        ),
        AmmoPresetDef(
            id = "rock_salt",
            group = AmmoPresetGroup.SHOT_SHELL,
            nameEn = "Rock Salt",
            nameRu = "Каменная соль",
            shortTagEn = "Rock Salt",
            shortTagRu = "Соль",
            costMultiplier = 1,
            notesEn = "Non-lethal pain/stun. If Damage > Toughness: Vigor at -2 per Wound would-be or Stunned; success still leaves target Shaken.",
            notesRu = "Нелетальные. Если урон > Стойкости: Выносливость (−2 за каждую «Рану») или Оглушение; при успехе — Шок."
        ),
        AmmoPresetDef(
            id = "stun",
            group = AmmoPresetGroup.SHOT_SHELL,
            nameEn = "Stun*†",
            nameRu = "Оглушающие*†",
            shortTagEn = "Stun",
            shortTagRu = "Оглуш.",
            costMultiplier = 50,
            notesEn = "Mini-flashbang in SBT (double barrel: MBT). Vigor (-2 on raise) or Stunned. Loud (+8 Notice, negates silencer, cannot combine with Silent).",
            notesRu = "Мини-светошумовая в МШВ (при дуплете — СШВ): Выносливость (−2 при подъёме) или Оглушение. Громкие (+8 к Вниманию, без глушителя)."
        )
    )

    val firearmPresets: List<AmmoPresetDef> = all.filter { it.group == AmmoPresetGroup.FIREARM }
    val shotShellPresets: List<AmmoPresetDef> = all.filter { it.group == AmmoPresetGroup.SHOT_SHELL }

    fun byId(id: String?): AmmoPresetDef? =
        if (id.isNullOrBlank()) null else all.firstOrNull { it.id == id }

    fun isSmallBullets(catalogGearId: String?): Boolean =
        catalogGearId == SMALL_BULLETS_GEAR_ID

    fun isShotgun12GAmmo(
        catalogGearId: String?,
        shotgunProfileMode: ShotgunProfileMode? = null
    ): Boolean = catalogGearId == SwadeShotgunRules.BUCKSHOT_GEAR_ID ||
        catalogGearId == SwadeShotgunRules.SLUG_GEAR_ID ||
        (shotgunProfileMode != null && shotgunProfileMode != ShotgunProfileMode.WEAPON_DEFAULT)

    fun isPresetAllowedForAmmo(
        preset: AmmoPresetDef,
        catalogGearId: String?
    ): Boolean = preset.allowSmallBullets || !isSmallBullets(catalogGearId)

    fun isPresetUpgrade(upgrade: GearUpgradeModifier): Boolean =
        upgrade.id.startsWith(PRESET_UPGRADE_ID_PREFIX)

    fun detectPresetId(upgrades: List<GearUpgradeModifier>): String? {
        val presetUpgrade = upgrades.firstOrNull { isPresetUpgrade(it) } ?: return null
        val rest = presetUpgrade.id.removePrefix(PRESET_UPGRADE_ID_PREFIX)
        return all.firstOrNull { rest == it.id || rest.startsWith("${it.id}_") }?.id
    }

    /**
     * Replaces only preset-managed upgrades while keeping all manual user upgrades intact.
     */
    fun replacePresetUpgrades(
        existingUpgrades: List<GearUpgradeModifier>,
        preset: AmmoPresetDef?,
        isShotgun12G: Boolean,
        lang: AppLanguage = AppLanguageHolder.current
    ): List<GearUpgradeModifier> {
        val manual = existingUpgrades.filterNot { isPresetUpgrade(it) }
        return if (preset == null) manual else manual + preset.toUpgradeModifiers(isShotgun12G, lang)
    }

    fun computeMultipliedCost(baseCost: Int, multiplier: Int): Int {
        if (baseCost <= 0) return 0
        val mult = multiplier.coerceAtLeast(1).toLong()
        return (baseCost.toLong() * mult).coerceIn(0L, 9_999_999L).toInt()
    }

    /**
     * Pack-aware rounding for normalized single-round ammo entries in inventory:
     * ceil((packCost * multiplier) / packSize) so AP on a 15-cost/50-round pack doesn't jump to 30/round.
     */
    fun computePackAwareCost(packOrUnitCost: Int, packSize: Int, multiplier: Int): Int {
        if (packOrUnitCost <= 0) return 0
        val safePack = packSize.coerceAtLeast(1)
        val safeMult = multiplier.coerceAtLeast(1)
        val scaled = ceil((packOrUnitCost.toDouble() * safeMult) / safePack.toDouble()).toLong()
        return scaled.coerceIn(0L, 9_999_999L).toInt()
    }

    fun applyNameSuffix(
        currentName: String,
        baseName: String,
        preset: AmmoPresetDef?,
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        val stripped = stripPresetSuffix(currentName.trim()).ifBlank { baseName.trim() }
        if (preset == null) return stripped.take(80)
        if (stripped.isBlank()) return preset.name(lang).take(80)
        return "$stripped • ${preset.shortTag(lang)}".take(80)
    }

    fun stripPresetSuffix(name: String): String {
        val sepIdx = name.lastIndexOf(" • ")
        if (sepIdx <= 0) return name
        val tail = name.substring(sepIdx + 3).trim()
        val matchesKnownTag = all.any {
            tail.equals(it.shortTagEn, ignoreCase = true) ||
                tail.equals(it.shortTagRu, ignoreCase = true)
        }
        return if (matchesKnownTag) name.substring(0, sepIdx).trim() else name
    }

    fun applyNotesPreset(
        currentNotes: String,
        preset: AmmoPresetDef?,
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        val cleaned = currentNotes
            .lines()
            .filterNot { it.trimStart().startsWith(NOTE_MARKER) }
            .joinToString("\n")
            .trim()
        if (preset == null) return cleaned
        val presetLine = "$NOTE_MARKER ${preset.name(lang)}: ${preset.notes(lang)}"
        return if (cleaned.isBlank()) presetLine.take(400)
        else "$cleaned\n$presetLine".take(400)
    }
}
