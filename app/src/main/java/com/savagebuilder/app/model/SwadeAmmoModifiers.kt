package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

/**
 * Base firing profile when a custom ammo type is loaded into a shotgun (12G).
 * Built-in buckshot/slugs map automatically to BUCKSHOT / SLUGS for backwards compatibility.
 */
enum class ShotgunProfileMode(
    val id: String,
    val titleRu: String,
    val titleEn: String
) {
    WEAPON_DEFAULT("weapon_default", "База оружия", "Weapon default"),
    BUCKSHOT("buckshot", "Как картечь (3d6/2d6/1d6, +2)", "Like Buckshot (3d6/2d6/1d6, +2)"),
    SLUGS("slugs", "Как пуля (2d10, все дист.)", "Like Slugs (2d10, all ranges)");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_shotgun_profile_$id", titleEn, titleRu, lang)

    companion object {
        fun fromId(raw: String?): ShotgunProfileMode =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: WEAPON_DEFAULT
    }
}

/**
 * Combat modifiers carried by an ammo type (defined in a catalog/module or edited in inventory).
 */
data class AmmoModifiers(
    val apBonus: Int = 0,
    val flatDamage: Int = 0,
    val damageDieStep: Int = 0,
    val attackBonus: Int = 0,
    val damageType: DamageElementType = DamageElementType.NONE,
    val customDamageType: String = "",
    val shotgunProfileMode: ShotgunProfileMode = ShotgunProfileMode.WEAPON_DEFAULT
) {
    val isEmpty: Boolean
        get() = apBonus == 0 &&
            flatDamage == 0 &&
            damageDieStep == 0 &&
            attackBonus == 0 &&
            damageType == DamageElementType.NONE &&
            customDamageType.isBlank() &&
            shotgunProfileMode == ShotgunProfileMode.WEAPON_DEFAULT

    val hasCombatBonuses: Boolean
        get() = apBonus != 0 ||
            flatDamage != 0 ||
            damageDieStep != 0 ||
            attackBonus != 0 ||
            damageType != DamageElementType.NONE

    fun elementLabel(lang: AppLanguage = AppLanguageHolder.current): String? =
        damageType.resolveLabel(customDamageType, lang)

    fun summaryText(
        lang: AppLanguage = AppLanguageHolder.current,
        includeShotgunMode: Boolean = false
    ): String {
        val parts = mutableListOf<String>()
        if (includeShotgunMode && shotgunProfileMode != ShotgunProfileMode.WEAPON_DEFAULT) {
            parts += shotgunProfileMode.title(lang)
        }
        if (damageDieStep != 0) {
            val word = LocalizationCatalog.tr("model_ammo_mod_step", "die step", "ступ.", lang)
            parts += "${formatSigned(damageDieStep)} $word"
        }
        if (flatDamage != 0) {
            val word = LocalizationCatalog.tr("model_ammo_mod_dmg", "dmg", "урон", lang)
            parts += "${formatSigned(flatDamage)} $word"
        }
        if (apBonus != 0) {
            val word = LocalizationCatalog.tr("model_upgrade_lbl_ap", "AP", "ББ", lang)
            parts += "${formatSigned(apBonus)} $word"
        }
        if (attackBonus != 0) {
            val word = LocalizationCatalog.tr("model_ammo_mod_hit", "hit", "попад.", lang)
            parts += "${formatSigned(attackBonus)} $word"
        }
        elementLabel(lang)?.let { parts += it }
        return parts.joinToString(", ")
    }

    fun fingerprint(): String {
        val cleanCustom = customDamageType.trim().lowercase()
        return "ap=$apBonus|dmg=$flatDamage|step=$damageDieStep|atk=$attackBonus|el=${damageType.id}:$cleanCustom|sg=${shotgunProfileMode.id}"
    }

    fun combineWith(other: AmmoModifiers): AmmoModifiers {
        val resolvedElem = if (other.damageType != DamageElementType.NONE) other.damageType else damageType
        val resolvedCustom = if (other.damageType != DamageElementType.NONE) other.customDamageType else customDamageType
        val resolvedSg = if (other.shotgunProfileMode != ShotgunProfileMode.WEAPON_DEFAULT) {
            other.shotgunProfileMode
        } else {
            shotgunProfileMode
        }
        return AmmoModifiers(
            apBonus = (apBonus + other.apBonus).coerceIn(-20, 20),
            flatDamage = (flatDamage + other.flatDamage).coerceIn(-20, 20),
            damageDieStep = (damageDieStep + other.damageDieStep).coerceIn(-6, 6),
            attackBonus = (attackBonus + other.attackBonus).coerceIn(-12, 12),
            damageType = resolvedElem,
            customDamageType = resolvedCustom.trim().take(32),
            shotgunProfileMode = resolvedSg
        )
    }

    private fun formatSigned(n: Int): String = if (n >= 0) "+$n" else "−${-n}"
}

/**
 * Lightweight snapshot stored on a weapon so already-loaded rounds retain their exact
 * name and bonuses even if the inventory stack drops to 0.
 */
data class LoadedAmmoSnapshot(
    val catalogGearId: String,
    val variantKey: String,
    val displayName: String,
    val modifiers: AmmoModifiers = AmmoModifiers()
)

/**
 * SWADE damage die-step math:
 * - Scale: d4 <-> d6 <-> d8 <-> d10 <-> d12
 * - Stepping below d4 clamps to d4.
 * - Stepping above d12 adds +1 per die per extra step (e.g. 2d12 + 1 step -> 2d12+2, Str+d12 + 1 step -> Str+d12+1).
 */
object SwadeAmmoStepMath {
    private val DIE_SIDES_SCALE = listOf(4, 6, 8, 10, 12)
    private val DICE_TERM_REGEX = Regex("""(\d*)[dDкК](\d+)""")

    fun shiftDamageFormula(formula: String?, steps: Int): String? {
        if (formula.isNullOrBlank() || steps == 0) return formula
        var extraFlatBonus = 0
        val replaced = DICE_TERM_REGEX.replace(formula) { match ->
            val countStr = match.groupValues[1]
            val count = countStr.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val sides = match.groupValues[2].toIntOrNull() ?: return@replace match.value
            val (nextSides, overflowPerDie) = shiftSingleDie(sides, steps)
            extraFlatBonus += overflowPerDie * count
            val prefix = if (countStr.isEmpty()) "" else countStr
            "${prefix}d$nextSides"
        }
        return if (extraFlatBonus != 0) {
            appendFlatBonus(replaced, extraFlatBonus)
        } else {
            replaced
        }
    }

    fun shiftSingleDie(sides: Int, steps: Int): Pair<Int, Int> {
        if (steps == 0) return sides to 0
        val currentIdx = DIE_SIDES_SCALE.indexOfFirst { it >= sides }.let { idx ->
            when {
                idx >= 0 -> idx
                sides > 12 -> DIE_SIDES_SCALE.lastIndex
                else -> 0
            }
        }
        val target = currentIdx + steps
        return when {
            target < 0 -> DIE_SIDES_SCALE.first() to 0
            target > DIE_SIDES_SCALE.lastIndex -> DIE_SIDES_SCALE.last() to (target - DIE_SIDES_SCALE.lastIndex)
            else -> DIE_SIDES_SCALE[target] to 0
        }
    }

    private fun appendFlatBonus(expr: String, bonus: Int): String {
        val trailingFlatRegex = Regex("""([+\-−]\s*\d+)\s*$""")
        val match = trailingFlatRegex.find(expr)
        return if (match != null) {
            val rawNum = match.groupValues[1].replace("−", "-").replace(" ", "").toIntOrNull() ?: 0
            val combined = rawNum + bonus
            val head = expr.substring(0, match.range.first).trimEnd()
            when {
                combined > 0 -> "$head+$combined"
                combined < 0 -> "$head−${-combined}"
                else -> head
            }
        } else {
            if (bonus > 0) "$expr+$bonus" else "$expr−${-bonus}"
        }
    }
}
