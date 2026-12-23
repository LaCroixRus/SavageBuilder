package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.LocalizationCatalog

internal object SwadeAdvancementFormatter {

    fun describeRecord(
        record: AdvanceRecord,
        lang: AppLanguage
    ): String {
        if (record.status == AdvanceSlotStatus.DEFERRED) {
            return LocalizationCatalog.tr(
                key = "model_adv_desc_deferred",
                defaultEn = "Deferred (reward not selected yet)",
                legacyRu = "Отложено (награда ещё не выбрана)",
                lang = lang
            )
        }
        return when (record.rewardType) {
            AdvanceRewardType.EDGE -> {
                val edgeName = record.edgeId?.let { SwadeCatalog.edgeById(it)?.name(lang) } ?: record.edgeId.orEmpty()
                LocalizationCatalog.tr(
                    key = "model_adv_desc_edge",
                    defaultEn = "Gained Edge: %1\$s",
                    legacyRu = "Получена черта: «%1\$s»",
                    lang = lang,
                    edgeName
                )
            }
            AdvanceRewardType.SKILL_ABOVE_ATTR -> {
                val change = record.skillChanges.firstOrNull()
                if (change == null) {
                    LocalizationCatalog.tr("model_adv_desc_skill_generic", "Raised skill", "Повышен навык", lang)
                } else {
                    val name = SwadeCatalog.skillById(change.skillId)?.name(lang) ?: change.skillId
                    val fromStr = SwadeDie.formatSides(change.prevDie)
                    val toStr = SwadeDie.formatSides(change.newDie)
                    LocalizationCatalog.tr(
                        key = "model_adv_desc_skill",
                        defaultEn = "Raised %1\$s: %2\$s → %3\$s",
                        legacyRu = "Повышен навык «%1\$s»: %2\$s → %3\$s",
                        lang = lang,
                        name,
                        fromStr,
                        toStr
                    )
                }
            }
            AdvanceRewardType.TWO_SKILLS_BELOW_ATTR -> {
                val noneStr = LocalizationCatalog.tr("model_adv_skill_none", "none", "—", lang)
                val parts = record.skillChanges.joinToString(", ") { change ->
                    val name = SwadeCatalog.skillById(change.skillId)?.name(lang) ?: change.skillId
                    val fromStr = if (change.prevDie <= 0) noneStr else SwadeDie.formatSides(change.prevDie)
                    val toStr = SwadeDie.formatSides(change.newDie)
                    "$name $fromStr → $toStr"
                }
                LocalizationCatalog.tr(
                    key = "model_adv_desc_two_skills",
                    defaultEn = "Raised 2 skills: %1\$s",
                    legacyRu = "Повышены 2 навыка: %1\$s",
                    lang = lang,
                    parts
                )
            }
            AdvanceRewardType.ATTRIBUTE -> {
                val attrName = record.attribute?.title(lang).orEmpty()
                val fromStr = SwadeDie.formatSides(record.prevAttributeDie ?: 4)
                val toStr = SwadeDie.formatSides(record.newAttributeDie ?: 6)
                LocalizationCatalog.tr(
                    key = "model_adv_desc_attr",
                    defaultEn = "Raised %1\$s: %2\$s → %3\$s",
                    legacyRu = "Повышена характеристика «%1\$s»: %2\$s → %3\$s",
                    lang = lang,
                    attrName,
                    fromStr,
                    toStr
                )
            }
            AdvanceRewardType.REMOVE_MINOR_HINDRANCE -> {
                val name = record.removedHindranceId?.let { SwadeCatalog.hindranceById(it)?.name(lang) }
                    ?: record.removedHindranceId.orEmpty()
                LocalizationCatalog.tr(
                    key = "model_adv_desc_minor_removed",
                    defaultEn = "Removed Minor Hindrance: %1\$s",
                    legacyRu = "Убран мелкий изъян: «%1\$s»",
                    lang = lang,
                    name
                )
            }
            AdvanceRewardType.REDUCE_MAJOR_HINDRANCE -> {
                val name = record.removedHindranceId?.let { SwadeCatalog.hindranceById(it)?.name(lang) }
                    ?: record.removedHindranceId.orEmpty()
                LocalizationCatalog.tr(
                    key = "model_adv_desc_major_reduced",
                    defaultEn = "Reduced Major Hindrance to Minor: %1\$s",
                    legacyRu = "Крупный изъян «%1\$s» понижен до мелкого",
                    lang = lang,
                    name
                )
            }
            AdvanceRewardType.REMOVE_MAJOR_HINDRANCE_PAIR -> {
                val name = record.removedHindranceId?.let { SwadeCatalog.hindranceById(it)?.name(lang) }
                    ?: record.removedHindranceId.orEmpty()
                val s1 = minOf(record.stepIndex, record.pairedStepIndex ?: record.stepIndex)
                val s2 = maxOf(record.stepIndex, record.pairedStepIndex ?: record.stepIndex)
                LocalizationCatalog.tr(
                    key = "model_adv_desc_major_removed",
                    defaultEn = "Removed Major Hindrance \"%1\$s\" (steps #%2\$d & #%3\$d)",
                    legacyRu = "Убран крупный изъян «%1\$s» за шаги #%2\$d и #%3\$d",
                    lang = lang,
                    name,
                    s1,
                    s2
                )
            }
            null -> LocalizationCatalog.tr("model_adv_desc_completed", "Completed", "Выполнено", lang)
        }
    }
}
