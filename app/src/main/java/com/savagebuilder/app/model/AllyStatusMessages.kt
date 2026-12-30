package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

object AllyStatusMessages {

    fun nextCycledWounds(current: Long, maxWounds: Int): Long {
        val safeMax = maxWounds.coerceAtLeast(1).toLong()
        val safeCurrent = current.coerceIn(0L, safeMax)
        return if (safeCurrent >= safeMax) 0L else safeCurrent + 1L
    }

    fun woundsChanged(
        allyName: String,
        nextWounds: Long,
        maxWounds: Int,
        isWildCard: Boolean,
        characterAfter: SwadeCharacter,
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        val name = allyName.trim().ifBlank {
            LocalizationCatalog.tr("model_ally_default_name", "Ally", "Союзник", lang)
        }
        val safeMax = maxWounds.coerceAtLeast(1)
        val count = nextWounds.toInt().coerceIn(0, safeMax)
        if (count == 0) {
            return LocalizationCatalog.tr(
                "model_ally_status_wounds_cleared",
                "%s: wounds cleared",
                "%s: раны сняты",
                lang,
                name
            )
        }
        if (count >= safeMax) {
            return LocalizationCatalog.tr(
                "model_ally_status_wounds_incap",
                "%s is out of action (%d/%d)",
                "%s выведен из строя (%d/%d)",
                lang,
                name,
                count,
                safeMax
            )
        }
        val penaltyMag = if (isWildCard) -SwadeCalculator.woundPenalty(characterAfter, isWildCard = true) else 0
        return if (penaltyMag > 0) {
            LocalizationCatalog.tr(
                "model_ally_status_wounds_penalty",
                "%s is wounded (%d/%d, −%d)",
                "%s ранен (%d/%d, штраф −%d)",
                lang,
                name,
                count,
                safeMax,
                penaltyMag
            )
        } else {
            LocalizationCatalog.tr(
                "model_ally_status_wounds_count",
                "%s is wounded (%d/%d)",
                "%s ранен (%d/%d)",
                lang,
                name,
                count,
                safeMax
            )
        }
    }

    fun shakenChanged(
        allyName: String,
        active: Boolean,
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        val name = allyName.trim().ifBlank {
            LocalizationCatalog.tr("model_ally_default_name", "Ally", "Союзник", lang)
        }
        return if (active) {
            LocalizationCatalog.tr(
                "model_ally_status_shaken_on",
                "%s is shaken: free actions only",
                "%s ошеломлён: только свободные действия",
                lang,
                name
            )
        } else {
            LocalizationCatalog.tr(
                "model_ally_status_shaken_off",
                "%s: shaken cleared",
                "%s: ошеломление снято",
                lang,
                name
            )
        }
    }

    fun distractedChanged(
        allyName: String,
        active: Boolean,
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        val name = allyName.trim().ifBlank {
            LocalizationCatalog.tr("model_ally_default_name", "Ally", "Союзник", lang)
        }
        return if (active) {
            LocalizationCatalog.tr(
                "model_ally_status_distracted_on",
                "%s is distracted: −2 to all trait rolls",
                "%s отвлечён: −2 ко всем проверкам",
                lang,
                name
            )
        } else {
            LocalizationCatalog.tr(
                "model_ally_status_distracted_off",
                "%s: distracted cleared",
                "%s: отвлечение снято",
                lang,
                name
            )
        }
    }

    fun vulnerableChanged(
        allyName: String,
        active: Boolean,
        lang: AppLanguage = AppLanguageHolder.current
    ): String {
        val name = allyName.trim().ifBlank {
            LocalizationCatalog.tr("model_ally_default_name", "Ally", "Союзник", lang)
        }
        return if (active) {
            LocalizationCatalog.tr(
                "model_ally_status_vulnerable_on",
                "%s is vulnerable: +2 to attacks against ally",
                "%s уязвим: +2 ко всем атакам по союзнику",
                lang,
                name
            )
        } else {
            LocalizationCatalog.tr(
                "model_ally_status_vulnerable_off",
                "%s: vulnerable cleared",
                "%s: уязвимость снята",
                lang,
                name
            )
        }
    }

    fun trackerChangeMessage(
        prev: SwadeCharacter,
        updated: SwadeCharacter,
        maxWounds: Int,
        isWildCard: Boolean,
        woundsChanged: Boolean,
        shakenChanged: Boolean,
        distractedChanged: Boolean,
        vulnerableChanged: Boolean,
        lang: AppLanguage = AppLanguageHolder.current
    ): String? = when {
        woundsChanged && updated.wounds != prev.wounds ->
            woundsChanged(prev.name, updated.wounds, maxWounds, isWildCard, updated, lang)
        shakenChanged && updated.shaken != prev.shaken ->
            shakenChanged(prev.name, updated.shaken, lang)
        distractedChanged && updated.distracted != prev.distracted ->
            distractedChanged(prev.name, updated.distracted, lang)
        vulnerableChanged && updated.vulnerable != prev.vulnerable ->
            vulnerableChanged(prev.name, updated.vulnerable, lang)
        else -> null
    }
}
