package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

data class GearRequirementWarning(
    val minStrMissing: Boolean,
    val requiredMinStr: String?,
    val currentStrLabel: String,
    val untrainedSkillId: String?,
    val untrainedSkillName: String?
) {
    val hasAnyWarning: Boolean
        get() = minStrMissing || untrainedSkillId != null
}

object SwadeGearRequirements {

    fun parseMinStrSides(minStr: String?): Int? {
        if (minStr.isNullOrBlank()) return null
        val trimmed = minStr.trim().lowercase()
        if (!trimmed.startsWith("d")) return null
        val rest = trimmed.removePrefix("d")
        val plusIdx = rest.indexOf('+')
        return if (plusIdx > 0) {
            val base = rest.substring(0, plusIdx).toIntOrNull() ?: return null
            val bonus = rest.substring(plusIdx + 1).toIntOrNull() ?: 0
            base + bonus
        } else {
            rest.toIntOrNull()
        }
    }

    fun evaluate(
        gear: SwadeGearDef,
        character: SwadeCharacter,
        lang: AppLanguage = AppLanguageHolder.current
    ): GearRequirementWarning {
        val currentStr = character.strengthDie.toInt()
        val requiredMinSides = parseMinStrSides(gear.minStr)
        val minStrMissing = requiredMinSides != null && currentStr < requiredMinSides

        val requiresWeaponSkill = gear.category == GearCategory.MELEE ||
            gear.category == GearCategory.RANGED ||
            gear.category == GearCategory.SHIELD

        val untrainedSkillId = if (requiresWeaponSkill) {
            val skillId = SwadeDiceRoller.attackSkillForWeapon(gear, gear.category)
            if (character.skillDie(skillId) < 4) skillId else null
        } else {
            null
        }

        val untrainedSkillName = untrainedSkillId?.let { id ->
            SwadeCatalog.skillById(id)?.name(lang) ?: fallbackSkillName(id, lang)
        }

        return GearRequirementWarning(
            minStrMissing = minStrMissing,
            requiredMinStr = gear.minStr?.takeIf { minStrMissing },
            currentStrLabel = SwadeDie.formatSides(currentStr),
            untrainedSkillId = untrainedSkillId,
            untrainedSkillName = untrainedSkillName
        )
    }

    fun evaluate(
        entry: InventoryEntry,
        character: SwadeCharacter,
        lang: AppLanguage = AppLanguageHolder.current
    ): GearRequirementWarning {
        val profile = entry.resolvedProfile(lang)
        val currentStr = character.strengthDie.toInt()
        val requiredMinSides = parseMinStrSides(profile.minStr)
        val minStrMissing = requiredMinSides != null && currentStr < requiredMinSides

        val requiresWeaponSkill = profile.category == GearCategory.MELEE ||
            profile.category == GearCategory.RANGED ||
            profile.category == GearCategory.SHIELD

        val untrainedSkillId = if (requiresWeaponSkill) {
            val skillId = profile.attackSkillId
            if (character.skillDie(skillId) < 4) skillId else null
        } else {
            null
        }

        val untrainedSkillName = untrainedSkillId?.let { id ->
            SwadeCatalog.skillById(id)?.name(lang) ?: fallbackSkillName(id, lang)
        }

        return GearRequirementWarning(
            minStrMissing = minStrMissing,
            requiredMinStr = profile.minStr?.takeIf { minStrMissing },
            currentStrLabel = SwadeDie.formatSides(currentStr),
            untrainedSkillId = untrainedSkillId,
            untrainedSkillName = untrainedSkillName
        )
    }

    private fun fallbackSkillName(skillId: String, lang: AppLanguage): String {
        return when (skillId) {
            "swade_core:skill_fighting" -> LocalizationCatalog.tr("model_skill_fallback_fighting", "Fighting", "Драка", lang)
            "swade_core:skill_shooting" -> LocalizationCatalog.tr("model_skill_fallback_shooting", "Shooting", "Стрельба", lang)
            "swade_core:skill_athletics" -> LocalizationCatalog.tr("model_skill_fallback_athletics", "Athletics", "Атлетика", lang)
            else -> skillId
        }
    }
}
