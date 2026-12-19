package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

data class NaturalWeaponDef(
    val id: String,
    val abilityId: String,
    val nameRu: String,
    val damageRu: String,
    val descriptionRu: String,
    val nameEn: String = "",
    val damageEn: String = "Str+d4",
    val descriptionEn: String = "",
    val ancestryId: String = "",
    val abilityIndex: Int = -1
) {
    fun name(lang: AppLanguage = AppLanguageHolder.current): String {
        if (ancestryId.isNotBlank() && abilityIndex >= 0) {
            return LocalizationCatalog.resolveAncestryAbilityField(
                ancestryId = ancestryId,
                abilityIndex = abilityIndex,
                abilityId = abilityId,
                selector = { it.name },
                defaultEn = nameEn.ifBlank { nameRu },
                legacyRu = nameRu,
                lang = lang
            )
        }
        return LocalizationCatalog.tr(
            key = naturalDefaultNameKey(abilityId),
            defaultEn = nameEn.ifBlank { nameRu },
            legacyRu = nameRu,
            lang = lang
        )
    }

    fun damage(lang: AppLanguage = AppLanguageHolder.current): String {
        if (ancestryId.isNotBlank() && abilityIndex >= 0) {
            val fromPack = LocalizationCatalog.resolveAncestryAbilityFieldOrNull(
                ancestryId = ancestryId,
                abilityIndex = abilityIndex,
                abilityId = abilityId,
                selector = { it.naturalWeaponDamage },
                defaultEn = damageEn,
                legacyRu = damageRu,
                lang = lang
            )
            if (!fromPack.isNullOrBlank()) return fromPack
        }
        return LocalizationCatalog.tr(
            key = "model_natural_default_dmg",
            defaultEn = damageEn.ifBlank { damageRu },
            legacyRu = damageRu,
            lang = lang
        )
    }

    fun description(lang: AppLanguage = AppLanguageHolder.current): String {
        if (ancestryId.isNotBlank() && abilityIndex >= 0) {
            return LocalizationCatalog.resolveAncestryAbilityField(
                ancestryId = ancestryId,
                abilityIndex = abilityIndex,
                abilityId = abilityId,
                selector = { it.description },
                defaultEn = descriptionEn.ifBlank { descriptionRu },
                legacyRu = descriptionRu,
                lang = lang
            )
        }
        return if (lang == AppLanguage.EN && descriptionEn.isNotBlank()) descriptionEn else descriptionRu
    }

    companion object {
        internal fun naturalDefaultNameKey(abilityId: String): String = when (abilityId) {
            "swade_core:ability_bite" -> "model_natural_bite"
            "swade_core:ability_claws" -> "model_natural_claws"
            "swade_core:ability_horns" -> "model_natural_horns"
            else -> "model_natural_weapon"
        }
    }
}

object SwadeNaturalWeapons {
    private val NATURAL_WEAPON_ABILITY_IDS = setOf(
        "swade_core:ability_bite",
        "swade_core:ability_claws",
        "swade_core:ability_horns"
    )

    fun forCharacter(character: SwadeCharacter): List<NaturalWeaponDef> {
        val ancestry = SwadeCatalog.ancestryById(character.ancestryId)
        val filtered = ancestry.abilities
            .withIndex()
            .filter { (_, ab) ->
                ab.abilityId in NATURAL_WEAPON_ABILITY_IDS ||
                    ab.abilityId == "swade_core:ability_natural_weapon" ||
                    !ab.naturalWeaponDamageRu.isNullOrBlank() ||
                    !ab.naturalWeaponDamageEn.isNullOrBlank()
            }
        return filtered.mapIndexed { filteredIdx, (origIdx, ability) ->
            val suffix = ability.abilityId.substringAfterLast(':')
            val defaultNameRu = when (ability.abilityId) {
                "swade_core:ability_bite" -> "Зубы"
                "swade_core:ability_claws" -> "Когти"
                "swade_core:ability_horns" -> "Рога"
                else -> "Естественное оружие"
            }
            val defaultNameEn = when (ability.abilityId) {
                "swade_core:ability_bite" -> "Bite"
                "swade_core:ability_claws" -> "Claws"
                "swade_core:ability_horns" -> "Horns"
                else -> "Natural Weapon"
            }
            val cleanNameRu = ability.nameRu.trim().ifBlank { defaultNameRu }
            val cleanNameEn = ability.nameEn.trim().ifBlank { defaultNameEn }
            val damageRu = ability.naturalWeaponDamageRu?.trim()?.takeIf { it.isNotBlank() } ?: "Сил+d4"
            val damageEn = ability.naturalWeaponDamageEn?.trim()?.takeIf { it.isNotBlank() }
                ?: ability.naturalWeaponDamageRu?.trim()?.takeIf { it.isNotBlank() }
                ?: "Str+d4"
            val uniqueId = if (filteredIdx == 0) "natural_$suffix" else "natural_${suffix}_$filteredIdx"
            NaturalWeaponDef(
                id = uniqueId,
                abilityId = ability.abilityId,
                nameRu = cleanNameRu,
                damageRu = damageRu,
                descriptionRu = ability.descriptionRu,
                nameEn = cleanNameEn,
                damageEn = damageEn,
                descriptionEn = ability.descriptionEn,
                ancestryId = ancestry.id,
                abilityIndex = origIdx
            )
        }
    }
}
