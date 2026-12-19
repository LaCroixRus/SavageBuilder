package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

enum class RaceAbilityParamType {
    NONE,
    ATTRIBUTE_INCREASE,
    ATTRIBUTE_PENALTY,
    SKILL_GAIN,
    SKILL_BONUS,
    SKILL_PENALTY,
    REDUCED_CORE_SKILL,
    EDGE,
    HINDRANCE,
    POWER,
    TIERED,
    IMMUNITY,
    SUPER_POWERS,
    FOCUS_TEXT
}

data class RaceAbilityTierOption(
    val key: String,
    val costPoints: Int,
    val labelRu: String,
    val labelEn: String,
    val detailRu: String = "",
    val detailEn: String = ""
) {
    fun label(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_race_tier_${key}_label", labelEn, labelRu, lang)

    fun detail(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_race_tier_${key}_detail", detailEn, detailRu, lang)
}

data class RaceAbilityTemplate(
    val id: String,
    val polarity: String,
    val maxRepeats: Int?,
    val baseCostPoints: Int,
    val costLabelRu: String,
    val costLabelEn: String,
    val nameRu: String,
    val nameEn: String,
    val descriptionRu: String,
    val descriptionEn: String,
    val paramType: RaceAbilityParamType = RaceAbilityParamType.NONE,
    val tiers: List<RaceAbilityTierOption> = emptyList(),
    val perTargetLimit: Int? = null,
    val isBuiltinTemplate: Boolean = true
) {
    val isPositive: Boolean get() = polarity != "negative"

    fun name(lang: AppLanguage = AppLanguageHolder.current): String = if (isBuiltinTemplate) {
        LocalizationCatalog.tr("model_race_tpl_${id.substringAfter(':')}_name", nameEn, nameRu, lang)
    } else {
        SwadeCatalog.abilityById(id)?.name(lang)
            ?: LocalizationCatalog.resolveCatalogField(id, { it.name }, nameEn, nameRu, lang)
    }

    fun description(lang: AppLanguage = AppLanguageHolder.current): String = if (isBuiltinTemplate) {
        LocalizationCatalog.tr("model_race_tpl_${id.substringAfter(':')}_desc", descriptionEn, descriptionRu, lang)
    } else {
        SwadeCatalog.abilityById(id)?.description(lang)
            ?: LocalizationCatalog.resolveCatalogField(id, { it.description }, descriptionEn, descriptionRu, lang)
    }

    fun costLabel(lang: AppLanguage = AppLanguageHolder.current): String = if (isBuiltinTemplate) {
        LocalizationCatalog.tr("model_race_tpl_${id.substringAfter(':')}_cost", costLabelEn, costLabelRu, lang)
    } else {
        SwadeCatalog.abilityById(id)?.costPoints(lang)
            ?: LocalizationCatalog.resolveCatalogField(id, { it.costPointsLabel }, costLabelEn, costLabelRu, lang)
    }
}

object SwadeRaceConstructorCatalog {

    val TEMPLATES: List<RaceAbilityTemplate> = listOf(
        // ==================== POSITIVE (33) ====================
        RaceAbilityTemplate(
            id = "swade_core:ability_adaptable",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 2,
            costLabelRu = "+2",
            costLabelEn = "+2",
            nameRu = "Разностороннее развитие",
            nameEn = "Adaptable",
            descriptionRu = "Персонаж начинает игру с одной бесплатной чертой ранга «Новичок» на выбор игрока (требования соблюдаются).",
            descriptionEn = "Character starts with a free Novice Edge of their choice (must meet all requirements)."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_multi_tasking",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 3,
            costLabelRu = "+3",
            costLabelEn = "+3",
            nameRu = "Многозадачный",
            nameEn = "Additional Action",
            descriptionRu = "Дополнительные конечности или сверхбыстрые рефлексы: игнорирует до 2 пунктов штрафа за несколько действий каждый ход.",
            descriptionEn = "Additional appendages or enhanced reflexes: ignores up to 2 points of Multi-Action penalties each turn."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_aquatic",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 1,
            costLabelRu = "+1 / +2",
            costLabelEn = "+1 / +2",
            nameRu = "Водный / полуводный",
            nameEn = "Aquatic / Semi-Aquatic",
            descriptionRu = "+1 (полуводный): задержка дыхания 15 мин. +2 (водный): не тонет в насыщенной кислородом жидкости и плавает с полным Шагом.",
            descriptionEn = "+1 (Semi-Aquatic): hold breath 15 min. +2 (Aquatic): cannot drown and swims at full Pace.",
            paramType = RaceAbilityParamType.TIERED,
            tiers = listOf(
                RaceAbilityTierOption(
                    key = "aquatic_1",
                    costPoints = 1,
                    labelRu = "Полуводный (+1 п.)",
                    labelEn = "Semi-Aquatic (+1 pt)",
                    detailRu = "Задерживает дыхание на 15 минут.",
                    detailEn = "Holds breath for 15 minutes."
                ),
                RaceAbilityTierOption(
                    key = "aquatic_2",
                    costPoints = 2,
                    labelRu = "Водный (+2 п.)",
                    labelEn = "Aquatic (+2 pts)",
                    detailRu = "Не может утонуть и плавает со скоростью полного Шага.",
                    detailEn = "Cannot drown and moves at full Pace when swimming."
                )
            )
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_armor",
            polarity = "positive",
            maxRepeats = 3,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Броня",
            nameEn = "Armor",
            descriptionRu = "Толстая шкура, чешуя, панцирь или каменная кожа: +2 к природной Броне за каждый выбор (складывается с доспехами).",
            descriptionEn = "Thick hide, scales, or chitin grants +2 natural Armor each time taken (stacks with worn armor)."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_outstanding_attribute",
            polarity = "positive",
            maxRepeats = null,
            baseCostPoints = 2,
            costLabelRu = "+2",
            costLabelEn = "+2",
            nameRu = "Выдающаяся характеристика",
            nameEn = "Attribute Increase",
            descriptionRu = "Выбранная характеристика стартует на 1 ступень выше (d6), и её максимальный предел возрастает на 1 ступень.",
            descriptionEn = "Chosen attribute starts one die type higher and its maximum increases by one step.",
            paramType = RaceAbilityParamType.ATTRIBUTE_INCREASE
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_bite",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Зубы",
            nameEn = "Bite",
            descriptionRu = "Естественное оружие (всегда вооружён). Укус наносит урон Сила+d4.",
            descriptionEn = "Natural Weapon. Fangs or powerful jaws deal Str+d4 damage."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_burrowing",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Перемещение под землёй",
            nameEn = "Burrowing",
            descriptionRu = "Движение сквозь рыхлую землю на половине Шага (без бега). Засада: Скрытность против Внимания для +2 (+4 при подъёме) к атаке и урону.",
            descriptionEn = "Burrows through loose earth at half Pace (cannot run). Surprise ambush adds +2 attack & damage (+4 on raise)."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_claws",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 2,
            costLabelRu = "+2/+3/+4",
            costLabelEn = "+2/+3/+4",
            nameRu = "Когти",
            nameEn = "Claws",
            descriptionRu = "Естественное оружие и +2 к Атлетике (лазание). Урон Сил+d4 (+2), Сил+d6 или Сил+d4 ББ 2 (+3), либо Сил+d6 ББ 2 (+4).",
            descriptionEn = "Natural Weapon (+2 Athletics to climb). Deals Str+d4 (+2), Str+d6 or Str+d4 AP 2 (+3), or Str+d6 AP 2 (+4).",
            paramType = RaceAbilityParamType.TIERED,
            tiers = listOf(
                RaceAbilityTierOption(
                    key = "claws_2",
                    costPoints = 2,
                    labelRu = "Сил+d4 (+2 п.)",
                    labelEn = "Str+d4 (+2 pts)",
                    detailRu = "Урон Сила+d4, +2 к лазанию.",
                    detailEn = "Str+d4 damage, +2 climbing."
                ),
                RaceAbilityTierOption(
                    key = "claws_3_d6",
                    costPoints = 3,
                    labelRu = "Сил+d6 (+3 п.)",
                    labelEn = "Str+d6 (+3 pts)",
                    detailRu = "Урон Сила+d6, +2 к лазанию.",
                    detailEn = "Str+d6 damage, +2 climbing."
                ),
                RaceAbilityTierOption(
                    key = "claws_3_ap2",
                    costPoints = 3,
                    labelRu = "Сил+d4, ББ 2 (+3 п.)",
                    labelEn = "Str+d4, AP 2 (+3 pts)",
                    detailRu = "Урон Сила+d4 с Бронебойностью 2, +2 к лазанию.",
                    detailEn = "Str+d4 damage with AP 2, +2 climbing."
                ),
                RaceAbilityTierOption(
                    key = "claws_4",
                    costPoints = 4,
                    labelRu = "Сил+d6, ББ 2 (+4 п.)",
                    labelEn = "Str+d6, AP 2 (+4 pts)",
                    detailRu = "Урон Сила+d6 и Бронебойность 2, +2 к лазанию.",
                    detailEn = "Str+d6 damage and AP 2, +2 climbing."
                )
            )
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_artificial",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 8,
            costLabelRu = "+8",
            costLabelEn = "+8",
            nameRu = "Искусственный",
            nameEn = "Construct",
            descriptionRu = "+2 к выходу из Шока, −1 к штрафам за ранения, иммунитет к ядам и болезням, не дышит. Не лечится сам — чинится Ремонтом.",
            descriptionEn = "+2 to recover from Shaken, ignore 1 Wound penalty, immune to poison & disease, doesn't breathe. Mended via Repair."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_no_breath",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 2,
            costLabelRu = "+2",
            costLabelEn = "+2",
            nameRu = "Не дышит",
            nameEn = "Doesn't Breathe",
            descriptionRu = "Не нуждается в дыхании: не тонет, не задыхается в вакууме, невосприимчив к вдыхаемым токсинам. Несовместимо с «Искусственный».",
            descriptionEn = "Does not breathe: cannot drown or suffocate in vacuum; immune to inhaled toxins. Incompatible with Construct."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_grant_edge",
            polarity = "positive",
            maxRepeats = null,
            baseCostPoints = 2,
            costLabelRu = "+2..+5",
            costLabelEn = "+2..+5",
            nameRu = "Черта",
            nameEn = "Edge",
            descriptionRu = "Общая черта для всего народа (требования к хар-кам и навыкам игнорируются). Новичок +2, Закалённый +3, Ветеран +4, Герой +5.",
            descriptionEn = "Innate Edge shared by all members (ignores Attribute/Skill reqs). Novice +2, Seasoned +3, Veteran +4, Heroic +5.",
            paramType = RaceAbilityParamType.EDGE
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_resistance",
            polarity = "positive",
            maxRepeats = null,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Устойчивость",
            nameEn = "Environmental Resistance",
            descriptionRu = "+4 к сопротивлению одному воздействию среды (жара, холод, радиация и т. д.) и −4 к урону этого типа.",
            descriptionEn = "+4 to resist a specific environmental effect (heat, cold, radiation, etc.) and −4 damage from that source.",
            paramType = RaceAbilityParamType.FOCUS_TEXT
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_flight",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 4,
            costLabelRu = "+4 / +6",
            costLabelEn = "+4 / +6",
            nameRu = "Полёт",
            nameEn = "Flight",
            descriptionRu = "+4: полёт с Шагом 12 и обычным бегом. +6: полёт с Шагом 24 и бегом 2d6. Схваченный/опутанный летать не может.",
            descriptionEn = "+4: fly at Pace 12. +6: fly at Pace 24 with 2d6\" run. Bound or Entangled characters cannot fly.",
            paramType = RaceAbilityParamType.TIERED,
            tiers = listOf(
                RaceAbilityTierOption(
                    key = "flight_4",
                    costPoints = 4,
                    labelRu = "Шаг 12 (+4 п.)",
                    labelEn = "Pace 12 (+4 pts)",
                    detailRu = "Полёт с Шагом 12 и обычной костью бега.",
                    detailEn = "Fly at Pace 12 with standard running die."
                ),
                RaceAbilityTierOption(
                    key = "flight_6",
                    costPoints = 6,
                    labelRu = "Шаг 24 (+6 п.)",
                    labelEn = "Pace 24 (+6 pts)",
                    detailRu = "Полёт с Шагом 24 и бегом 2d6.",
                    detailEn = "Fly at Pace 24 with 2d6\" running."
                )
            )
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_hardy",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 2,
            costLabelRu = "+2",
            costLabelEn = "+2",
            nameRu = "Крепкий",
            nameEn = "Hardy",
            descriptionRu = "Повторный результат «Шок» в бою не наносит персонажу ранение.",
            descriptionEn = "A second Shaken result in combat does not cause a Wound."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_horns",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 1,
            costLabelRu = "+1 / +2",
            costLabelEn = "+1 / +2",
            nameRu = "Рога",
            nameEn = "Horns",
            descriptionRu = "Естественное оружие: Сил+d4 (+1) или Сил+d6 (+2). С разбега 5\"+ даёт +4 к урону.",
            descriptionEn = "Natural Weapon: Str+d4 (+1) or Str+d6 (+2). Running at least 5\" adds +4 damage.",
            paramType = RaceAbilityParamType.TIERED,
            tiers = listOf(
                RaceAbilityTierOption(
                    key = "horns_1",
                    costPoints = 1,
                    labelRu = "Сил+d4 (+1 п.)",
                    labelEn = "Str+d4 (+1 pt)",
                    detailRu = "Урон Сила+d4, +4 к урону с разбега.",
                    detailEn = "Str+d4 damage, +4 after running 5\"."
                ),
                RaceAbilityTierOption(
                    key = "horns_2",
                    costPoints = 2,
                    labelRu = "Сил+d6 (+2 п.)",
                    labelEn = "Str+d6 (+2 pts)",
                    detailRu = "Урон Сила+d6, +4 к урону с разбега.",
                    detailEn = "Str+d6 damage, +4 after running 5\"."
                )
            )
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_immunity",
            polarity = "positive",
            maxRepeats = 2,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Невосприимчивость к ядам/болезням",
            nameEn = "Immune to Poison or Disease",
            descriptionRu = "Абсолютный иммунитет либо к ядам, либо к болезням (1 пункт за каждый тип; дважды — оба).",
            descriptionEn = "Complete immunity to either poison or disease (choose one; twice grants both).",
            paramType = RaceAbilityParamType.IMMUNITY,
            perTargetLimit = 1
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_thermal_vision",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Тепловидение",
            nameEn = "Infravision",
            descriptionRu = "Штрафы за плохое освещение против теплокровных целей (включая невидимых) уменьшаются вдвое.",
            descriptionEn = "Halves Illumination penalties when attacking heat-radiating targets (including invisible ones)."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_leaper",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 2,
            costLabelRu = "+2",
            costLabelEn = "+2",
            nameRu = "Прыгун",
            nameEn = "Leaper",
            descriptionRu = "Прыгает вдвое дальше с места и с разбега. Яростный удар в прыжке даёт +4 к урону вместо +2.",
            descriptionEn = "Jumps twice as far standing or running. Wild Attack while leaping adds +4 damage instead of +2."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_low_light_vision",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Сумеречное зрение",
            nameEn = "Low Light Vision",
            descriptionRu = "Игнорирует штрафы за тусклое освещение и темноту (но не за кромешную тьму).",
            descriptionEn = "Ignores penalties for Dim and Dark illumination (not Pitch Darkness)."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_no_vitals",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Без уязвимых мест",
            nameEn = "No Vital Organs",
            descriptionRu = "Прицельные атаки по жизненно важным органам не наносят дополнительного урона.",
            descriptionEn = "Called Shots to vitals deal no extra damage."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_speed",
            polarity = "positive",
            maxRepeats = 2,
            baseCostPoints = 2,
            costLabelRu = "+2",
            costLabelEn = "+2",
            nameRu = "Шаг",
            nameEn = "Pace",
            descriptionRu = "Базовый Шаг увеличивается на +2, а кость бега возрастает на 1 ступень.",
            descriptionEn = "Base Pace increases by +2 and running die increases one step."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_parry_bonus",
            polarity = "positive",
            maxRepeats = 3,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Защита",
            nameEn = "Parry",
            descriptionRu = "Природная Защита персонажа возрастает на +1.",
            descriptionEn = "Natural Parry increases by +1."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_poison_touch",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 1,
            costLabelRu = "+1 / +3",
            costLabelEn = "+1 / +3",
            nameRu = "Ядовитое касание",
            nameEn = "Poisonous Touch",
            descriptionRu = "Касание, укус или когти: +1 — слабый яд; +3 — усыпляющий, парализующий или смертельный яд (1 ур. Усталости).",
            descriptionEn = "Touch, Bite, or Claw: +1 Mild Poison; +3 Knockout, Lethal, or Paralyzing (costs 1 Fatigue).",
            paramType = RaceAbilityParamType.TIERED,
            tiers = listOf(
                RaceAbilityTierOption(
                    key = "poison_1",
                    costPoints = 1,
                    labelRu = "Слабый яд (+1 п.)",
                    labelEn = "Mild Poison (+1 pt)",
                    detailRu = "Цель проходит проверку Выносливости или получает слабый яд.",
                    detailEn = "Victim rolls Vigor or suffers Mild Poison."
                ),
                RaceAbilityTierOption(
                    key = "poison_3",
                    costPoints = 3,
                    labelRu = "Сильный яд (+3 п.)",
                    labelEn = "Potent Poison (+3 pts)",
                    detailRu = "Усыпляющий, парализующий или смертельный яд (1 Усталость за попытку).",
                    detailEn = "Knockout, Paralyzing, or Lethal poison (1 Fatigue per attempt)."
                )
            )
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_supernatural_power",
            polarity = "positive",
            maxRepeats = null,
            baseCostPoints = 2,
            costLabelRu = "+2 / +1",
            costLabelEn = "+2 / +1",
            nameRu = "Сверхъестественная сила",
            nameEn = "Power",
            descriptionRu = "1-й выбор (+2 п.): Мистический дар (Феномен) и 1 врождённая сила. Каждый следующий выбор (+1 п.): ещё 1 сила.",
            descriptionEn = "1st pick (+2 pts): Arcane Background (Gifted) and 1 innate power. Each additional pick (+1 pt): +1 power.",
            paramType = RaceAbilityParamType.POWER
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_reach",
            polarity = "positive",
            maxRepeats = 3,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Дальность",
            nameEn = "Reach",
            descriptionRu = "Длинные конечности, щупальца или хвост дают Дальность +1 в ближнем бою за каждый выбор.",
            descriptionEn = "Long limbs, tentacles, or tail grant +1 melee Reach per pick."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_regeneration",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 2,
            costLabelRu = "+2 / +3",
            costLabelEn = "+2 / +3",
            nameRu = "Регенерация",
            nameEn = "Regeneration",
            descriptionRu = "+2: проверка естественного выздоровления раз в день. +3: также восстанавливает постоянные увечья раз в неделю.",
            descriptionEn = "+2: natural healing roll once per day. +3: also heals permanent injuries once per week.",
            paramType = RaceAbilityParamType.TIERED,
            tiers = listOf(
                RaceAbilityTierOption(
                    key = "regen_2",
                    costPoints = 2,
                    labelRu = "Ежедневная (+2 п.)",
                    labelEn = "Daily Healing (+2 pts)",
                    detailRu = "Проверка естественного выздоровления раз в день.",
                    detailEn = "Natural healing roll once per day."
                ),
                RaceAbilityTierOption(
                    key = "regen_3",
                    costPoints = 3,
                    labelRu = "Полная с увечьями (+3 п.)",
                    labelEn = "With Permanent Injuries (+3 pts)",
                    detailRu = "Ежедневное лечение и исцеление увечий раз в неделю.",
                    detailEn = "Daily healing plus permanent injuries once per week."
                )
            )
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_size_increase",
            polarity = "positive",
            maxRepeats = 3,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Размер +1",
            nameEn = "Size +1",
            descriptionRu = "Размер +1, Стойкость +1 и +1 ступень к максимальной Силе за каждый выбор.",
            descriptionEn = "Size +1, Toughness +1, and +1 maximum Strength step per pick."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_skill_bonus",
            polarity = "positive",
            maxRepeats = null,
            baseCostPoints = 1,
            costLabelRu = "+1 / +2",
            costLabelEn = "+1 / +2",
            nameRu = "Навык",
            nameEn = "Skill",
            descriptionRu = "+1: старт с d4 (или d6, если навык базовый, с макс. d12+1). +2: небазовый навык с d6 и макс. d12+1.",
            descriptionEn = "+1: start at d4 (or d6 with max d12+1 if Core Skill). +2: non-core skill starts at d6 with max d12+1.",
            paramType = RaceAbilityParamType.SKILL_GAIN,
            perTargetLimit = 1
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_skill_advantage",
            polarity = "positive",
            maxRepeats = null,
            baseCostPoints = 1,
            costLabelRu = "+1 / +2",
            costLabelEn = "+1 / +2",
            nameRu = "Преимущество в навыке",
            nameEn = "Skill Bonus",
            descriptionRu = "Постоянный бонус +1 (за 1 п.) или +2 (за 2 п.) ко всем проверкам выбранного навыка.",
            descriptionEn = "Permanent +1 (1 pt) or +2 (2 pts) bonus to all rolls with a specific skill.",
            paramType = RaceAbilityParamType.SKILL_BONUS,
            perTargetLimit = 1
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_short_sleep",
            polarity = "positive",
            maxRepeats = 2,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Короткий сон",
            nameEn = "Sleep Reduction",
            descriptionRu = "Спит вдвое меньше людей. Выбрано дважды — не нуждается во сне вовсе.",
            descriptionEn = "Needs half as much sleep as humans. Taken twice, never needs to sleep."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_super_powers",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 3,
            costLabelRu = "+2+X",
            costLabelEn = "+2+X",
            nameRu = "Суперсилы",
            nameEn = "Super Powers",
            descriptionRu = "Только с разрешения ведущего: 2 пункта за черту «Мистический дар (Суперсилы)» + стоимость способности (X).",
            descriptionEn = "Requires GM permission: 2 pts for Arcane Background (Super Powers) + selected power cost (X).",
            paramType = RaceAbilityParamType.SUPER_POWERS
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_tough",
            polarity = "positive",
            maxRepeats = 3,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Стойкий",
            nameEn = "Toughness",
            descriptionRu = "Плотная кожа или чешуя: базовая Стойкость увеличивается на +1.",
            descriptionEn = "Hardened skin or scales increase base Toughness by +1."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_wall_crawling",
            polarity = "positive",
            maxRepeats = 1,
            baseCostPoints = 1,
            costLabelRu = "+1",
            costLabelEn = "+1",
            nameRu = "Хождение по стенам",
            nameEn = "Wall Walker",
            descriptionRu = "Движется по вертикальным стенам с полным Шагом, а по потолку — с половиной Шага.",
            descriptionEn = "Walks on vertical surfaces at full Pace, and ceilings at half Pace."
        ),

        // ==================== NEGATIVE (13) ====================
        RaceAbilityTemplate(
            id = "swade_core:ability_attribute_penalty",
            polarity = "negative",
            maxRepeats = null,
            baseCostPoints = -2,
            costLabelRu = "−2 / −3",
            costLabelEn = "−2 / −3",
            nameRu = "Штраф к характеристике",
            nameEn = "Attribute Penalty",
            descriptionRu = "Штраф −1 (за −2 п.) или −2 (за −3 п.) к проверкам характеристики. Для Силы — также к урону в ближнем бою.",
            descriptionEn = "−1 penalty (−2 pts) or −2 penalty (−3 pts) to attribute rolls. Strength penalty also applies to melee damage.",
            paramType = RaceAbilityParamType.ATTRIBUTE_PENALTY,
            perTargetLimit = 1
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_bulky",
            polarity = "negative",
            maxRepeats = 1,
            baseCostPoints = -2,
            costLabelRu = "−2",
            costLabelEn = "−2",
            nameRu = "Крупный",
            nameEn = "Big",
            descriptionRu = "−2 к проверкам с обычным снаряжением, чужая одежда и броня не подходят; еда, одежда и снаряжение вдвое дороже.",
            descriptionEn = "−2 Trait rolls with standard gear, cannot wear standard armor/clothing; food, clothing, and gear cost double."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_mute",
            polarity = "negative",
            maxRepeats = 1,
            baseCostPoints = -1,
            costLabelRu = "−1",
            costLabelEn = "−1",
            nameRu = "Бессловесный",
            nameEn = "Cannot Speak",
            descriptionRu = "Не может воспроизводить звуки обычной речи. Понимает чужую речь и общается письмом, жестами или переводчиками.",
            descriptionEn = "Cannot speak conventional vocal languages; understands speech and communicates via gestures, writing, or translators."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_dependency",
            polarity = "negative",
            maxRepeats = null,
            baseCostPoints = -2,
            costLabelRu = "−2",
            costLabelEn = "−2",
            nameRu = "Зависимость",
            nameEn = "Dependency",
            descriptionRu = "Нуждается в контакте со средой/веществом 1 час каждые 24 часа, иначе получает +1 Усталость в сутки.",
            descriptionEn = "Must contact a specific substance/environment 1h per 24h or suffer 1 Fatigue per day.",
            paramType = RaceAbilityParamType.FOCUS_TEXT
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_vulnerability",
            polarity = "negative",
            maxRepeats = null,
            baseCostPoints = -1,
            costLabelRu = "−1",
            costLabelEn = "−1",
            nameRu = "Уязвимость",
            nameEn = "Environmental Weakness",
            descriptionRu = "Штраф −4 к сопротивлению одному воздействию среды и +4 к получаемому от него урону.",
            descriptionEn = "−4 penalty to resist a specific environmental effect; attacks of that type deal +4 damage.",
            paramType = RaceAbilityParamType.FOCUS_TEXT
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_frail",
            polarity = "negative",
            maxRepeats = 2,
            baseCostPoints = -1,
            costLabelRu = "−1",
            costLabelEn = "−1",
            nameRu = "Хрупкий",
            nameEn = "Frail",
            descriptionRu = "Базовая Стойкость уменьшается на −1.",
            descriptionEn = "Reduces base Toughness by 1."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_grant_hindrance",
            polarity = "negative",
            maxRepeats = null,
            baseCostPoints = -1,
            costLabelRu = "−1 / −2",
            costLabelEn = "−1 / −2",
            nameRu = "Изъян",
            nameEn = "Hindrance",
            descriptionRu = "Врождённый мелкий (−1) или крупный (−2) изъян для всего народа. Не занимает лимит изъянов персонажа.",
            descriptionEn = "Innate Minor (−1) or Major (−2) Hindrance shared by the species. Does not count against character creation limit.",
            paramType = RaceAbilityParamType.HINDRANCE
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_weak_parry",
            polarity = "negative",
            maxRepeats = 3,
            baseCostPoints = -1,
            costLabelRu = "−1",
            costLabelEn = "−1",
            nameRu = "Слабая защита",
            nameEn = "Poor Parry",
            descriptionRu = "−1 к Защите в ближнем бою.",
            descriptionEn = "−1 Parry in melee combat."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_blood_feud",
            polarity = "negative",
            maxRepeats = 1,
            baseCostPoints = -1,
            costLabelRu = "−1",
            costLabelEn = "−1",
            nameRu = "Межвидовая вражда",
            nameEn = "Racial Enemy",
            descriptionRu = "Глубокая вражда с другим народом: −2 к Убеждению при общении, лёгкий переход к бою.",
            descriptionEn = "Deep animosity toward another common species: −2 Persuasion with each other and quick hostility.",
            paramType = RaceAbilityParamType.FOCUS_TEXT
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_fewer_core_skills",
            polarity = "negative",
            maxRepeats = 5,
            baseCostPoints = -1,
            costLabelRu = "−1",
            costLabelEn = "−1",
            nameRu = "Меньше базовых навыков",
            nameEn = "Reduced Core Skills",
            descriptionRu = "Выбранный базовый навык не стартует со значения d4 (его можно изучить отдельно за пункты навыков).",
            descriptionEn = "Chosen Core Skill does not start at d4 (can still be purchased normally during character creation).",
            paramType = RaceAbilityParamType.REDUCED_CORE_SKILL,
            perTargetLimit = 1
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_short_stride",
            polarity = "negative",
            maxRepeats = 1,
            baseCostPoints = -1,
            costLabelRu = "−1 / −2",
            costLabelEn = "−1 / −2",
            nameRu = "Короткий шаг",
            nameEn = "Reduced Pace",
            descriptionRu = "−1: Шаг −1 и кость бега на ступень ниже. −2: Шаг −3, кость бега ниже и −2 к Атлетике при проверках подвижности.",
            descriptionEn = "−1: Pace −1 and running die down one step. −2: Pace −3, running die down one step, and −2 Athletics for mobility.",
            paramType = RaceAbilityParamType.TIERED,
            tiers = listOf(
                RaceAbilityTierOption(
                    key = "short_pace_1",
                    costPoints = -1,
                    labelRu = "Шаг −1 (−1 п.)",
                    labelEn = "Pace −1 (−1 pt)",
                    detailRu = "Шаг уменьшается на 1, кость бега на 1 ступень ниже.",
                    detailEn = "Pace reduced by 1 and running die down one step."
                ),
                RaceAbilityTierOption(
                    key = "short_pace_2",
                    costPoints = -2,
                    labelRu = "Шаг −3 и −2 Атлетики (−2 п.)",
                    labelEn = "Pace −3 & −2 Athletics (−2 pts)",
                    detailRu = "Шаг уменьшается на 3, кость бега ниже и −2 к Атлетике (подвижность).",
                    detailEn = "Pace reduced by 3, running die down, and −2 Athletics for mobility."
                )
            )
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_size_reduction",
            polarity = "negative",
            maxRepeats = 1,
            baseCostPoints = -1,
            costLabelRu = "−1",
            costLabelEn = "−1",
            nameRu = "Размер −1",
            nameEn = "Size −1",
            descriptionRu = "Существо мельче среднего: Размер −1 и Стойкость −1.",
            descriptionEn = "Smaller than average humanoid: Size −1 and Toughness −1."
        ),
        RaceAbilityTemplate(
            id = "swade_core:ability_skill_penalty",
            polarity = "negative",
            maxRepeats = null,
            baseCostPoints = -1,
            costLabelRu = "−1 / −2",
            costLabelEn = "−1 / −2",
            nameRu = "Штраф к навыку",
            nameEn = "Skill Penalty",
            descriptionRu = "Штраф −1 (за −1 п.) или −2 (за −2 п.) ко всем проверкам выбранного навыка (редкому навыку штраф может быть вдвое больше).",
            descriptionEn = "−1 penalty (−1 pt) or −2 penalty (−2 pts) to all rolls with a specific skill (double for uncommon skills).",
            paramType = RaceAbilityParamType.SKILL_PENALTY,
            perTargetLimit = 1
        )
    )

    private val templateMap: Map<String, RaceAbilityTemplate> = TEMPLATES.associateBy { it.id }

    fun templateById(id: String): RaceAbilityTemplate? = templateMap[id]
}
