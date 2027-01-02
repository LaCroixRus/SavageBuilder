package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

private val rollIdCounter = AtomicLong(0L)

enum class RollKind {
    TRAIT,
    ATTACK,
    DAMAGE,
    RUNNING,
    POWER_CAST
}

data class RolledDieVisual(
    val sides: Int,
    val faceValue: Int,
    val isWildDie: Boolean = false,
    val isExplodedExtra: Boolean = false,
    val explosionDepth: Int = if (isExplodedExtra) 1 else 0,
    val isRaiseDie: Boolean = false,
    val isBonusDamageDie: Boolean = false,
    val customTag: String? = null
)

data class DualHandRollSummary(
    val handLabel: String,
    val weaponName: String,
    val dieSides: Int,
    val traitRolls: List<Int>,
    val wildRolls: List<Int>,
    val modifier: Int,
    val traitTotal: Int,
    val wildTotal: Int,
    val finalResult: Int,
    val isCriticalFailure: Boolean,
    val raises: Int,
    val modifierBreakdown: String? = null,
    val detailText: String? = null,
    val magazineWarning: String? = null,
    val isMagazineEmptyWarning: Boolean = false
)

data class DiceRollResult(
    val label: String,
    val traitDieSides: Int,
    val traitRolls: List<Int>,
    val wildRolls: List<Int>,
    val modifier: Int,
    val traitTotal: Int,
    val wildTotal: Int,
    val finalResult: Int,
    val isCriticalFailure: Boolean,
    val raises: Int,
    val isDamageRoll: Boolean = false,
    val isRunningRoll: Boolean = false,
    val rollKind: RollKind = RollKind.TRAIT,
    val detailText: String? = null,
    val modifierBreakdown: String? = null,
    val magazineWarning: String? = null,
    val isMagazineEmptyWarning: Boolean = false,
    val visualDice: List<RolledDieVisual> = emptyList(),
    val dualHandRolls: List<DualHandRollSummary>? = null,
    val canCheckExtraCritFail: Boolean = false,
    val rollId: Long = rollIdCounter.incrementAndGet()
)

data class RollHistoryEntry(
    val id: String,
    val timestampMs: Long,
    val kind: RollKind,
    val label: String,
    val traitDieSides: Int,
    val traitRolls: List<Int>,
    val wildRolls: List<Int>,
    val modifier: Int,
    val traitTotal: Int,
    val wildTotal: Int,
    val finalResult: Int,
    val isCriticalFailure: Boolean,
    val raises: Int,
    val detailText: String? = null,
    val modifierBreakdown: String? = null,
    val magazineWarning: String? = null,
    val isMagazineEmptyWarning: Boolean = false,
    val dualHandRolls: List<DualHandRollSummary>? = null
) {
    val isDamageRoll: Boolean get() = kind == RollKind.DAMAGE
    val isRunningRoll: Boolean get() = kind == RollKind.RUNNING

    companion object {
        const val MAX_HISTORY_SIZE = 10

        fun fromResult(
            result: DiceRollResult,
            id: String = UUID.randomUUID().toString(),
            timestampMs: Long = System.currentTimeMillis()
        ): RollHistoryEntry {
            val resolvedKind = when {
                result.isDamageRoll -> RollKind.DAMAGE
                result.isRunningRoll -> RollKind.RUNNING
                else -> result.rollKind
            }
            return RollHistoryEntry(
                id = id,
                timestampMs = timestampMs,
                kind = resolvedKind,
                label = result.label.trim().take(120),
                traitDieSides = result.traitDieSides,
                traitRolls = result.traitRolls,
                wildRolls = result.wildRolls,
                modifier = result.modifier,
                traitTotal = result.traitTotal,
                wildTotal = result.wildTotal,
                finalResult = result.finalResult,
                isCriticalFailure = result.isCriticalFailure,
                raises = result.raises,
                detailText = result.detailText?.trim()?.take(280)?.ifBlank { null },
                modifierBreakdown = result.modifierBreakdown?.trim()?.take(200)?.ifBlank { null },
                magazineWarning = result.magazineWarning?.trim()?.take(160)?.ifBlank { null },
                isMagazineEmptyWarning = result.isMagazineEmptyWarning,
                dualHandRolls = result.dualHandRolls?.takeIf { it.isNotEmpty() }
            )
        }

        fun prependAndCap(
            existing: List<RollHistoryEntry>,
            newEntry: RollHistoryEntry
        ): List<RollHistoryEntry> = (listOf(newEntry) + existing).take(MAX_HISTORY_SIZE)
    }
}

object SwadeDiceRoller {
    private val diceTokenRegex = Regex("""(\d*)d(\d+)""", RegexOption.IGNORE_CASE)
    private val damageTokenRegex = Regex("""[+-]?[^+-]+""")

    private fun rollExploding(sides: Int, random: Random): List<Int> {
        val rolls = mutableListOf<Int>()
        var current: Int
        do {
            current = random.nextInt(1, sides + 1)
            rolls.add(current)
        } while (current == sides && rolls.size < 10)
        return rolls
    }

    fun rollTrait(
        label: String,
        dieSides: Int,
        modifier: Int = 0,
        random: Random = Random.Default,
        includeWildDie: Boolean = true
    ): DiceRollResult {
        val die = SwadeDie.fromSides(dieSides)
        val effectiveModifier = modifier + die.rollModifier
        val traitRolls = rollExploding(die.rollDieSides, random)
        val wildRolls = if (includeWildDie) rollExploding(6, random) else emptyList()
        val isCritFail = includeWildDie && traitRolls.firstOrNull() == 1 && wildRolls.firstOrNull() == 1
        val canCheckExtraCritFail = !includeWildDie && traitRolls.firstOrNull() == 1
        val traitTotal = traitRolls.sum() + effectiveModifier
        val wildTotal = if (includeWildDie) wildRolls.sum() + effectiveModifier else 0
        val finalResult = if (includeWildDie) maxOf(traitTotal, wildTotal) else traitTotal
        val raises = if (!isCritFail && finalResult >= 4) (finalResult - 4) / 4 else 0

        val visuals = buildList {
            traitRolls.forEachIndexed { idx, value ->
                add(
                    RolledDieVisual(
                        sides = die.rollDieSides,
                        faceValue = value,
                        isWildDie = false,
                        isExplodedExtra = idx > 0,
                        explosionDepth = idx
                    )
                )
            }
            wildRolls.forEachIndexed { idx, value ->
                add(
                    RolledDieVisual(
                        sides = 6,
                        faceValue = value,
                        isWildDie = true,
                        isExplodedExtra = idx > 0,
                        explosionDepth = idx
                    )
                )
            }
        }

        return DiceRollResult(
            label = label,
            traitDieSides = dieSides,
            traitRolls = traitRolls,
            wildRolls = wildRolls,
            modifier = effectiveModifier,
            traitTotal = traitTotal,
            wildTotal = wildTotal,
            finalResult = finalResult,
            isCriticalFailure = isCritFail,
            raises = raises,
            visualDice = visuals,
            canCheckExtraCritFail = canCheckExtraCritFail
        )
    }

    /**
     * Secondary d6 check for Extras who rolled a natural 1 on a trait die (SWADE rule:
     * 1 on the check die confirms Critical Failure; 2–6 is an ordinary failure).
     */
    fun rollExtraCritFailCheck(
        label: String,
        random: Random = Random.Default,
        lang: AppLanguage = AppLanguageHolder.current
    ): DiceRollResult {
        val rolled = random.nextInt(1, 7)
        val isCritFail = rolled == 1
        val detail = if (isCritFail) {
            LocalizationCatalog.tr(
                key = "model_roll_extra_crit_confirmed",
                defaultEn = "Confirmation d6: %1\$d — Critical Failure!",
                legacyRu = "Проверка крит. провала d6: %1\$d — Критический провал!",
                lang = lang,
                rolled
            )
        } else {
            LocalizationCatalog.tr(
                key = "model_roll_extra_crit_safe",
                defaultEn = "Confirmation d6: %1\$d — Ordinary failure",
                legacyRu = "Проверка крит. провала d6: %1\$d — Обычный провал",
                lang = lang,
                rolled
            )
        }
        return DiceRollResult(
            label = label,
            traitDieSides = 6,
            traitRolls = listOf(rolled),
            wildRolls = emptyList(),
            modifier = 0,
            traitTotal = rolled,
            wildTotal = 0,
            finalResult = rolled,
            isCriticalFailure = isCritFail,
            raises = 0,
            detailText = detail,
            visualDice = listOf(RolledDieVisual(sides = 6, faceValue = rolled, isWildDie = false)),
            canCheckExtraCritFail = false
        )
    }

    fun rollRunning(
        pace: Int,
        runningDieSides: Int,
        runningModifier: Int = 0,
        random: Random = Random.Default,
        lang: AppLanguage = AppLanguageHolder.current
    ): DiceRollResult {
        val safeDie = runningDieSides.coerceAtLeast(4)
        val rolled = random.nextInt(1, safeDie + 1)
        val runningContribution = (rolled + runningModifier).coerceAtLeast(1)
        val total = (pace + runningContribution).coerceAtLeast(1)
        val detail = if (runningModifier != 0) {
            val modStr = if (runningModifier < 0) "− ${-runningModifier}" else "+ $runningModifier"
            LocalizationCatalog.tr(
                key = "model_roll_run_detail_encumb",
                defaultEn = "Pace %1\$d + (d%2\$d [%3\$d] %4\$s → %5\$d) = %6\$d (encumb.)",
                legacyRu = "Шаг %1\$d + (d%2\$d [%3\$d] %4\$s → %5\$d) = %6\$d (перегруз)",
                lang = lang,
                pace, safeDie, rolled, modStr, runningContribution, total
            )
        } else {
            LocalizationCatalog.tr(
                key = "model_roll_run_detail",
                defaultEn = "Pace %1\$d + d%2\$d [%3\$d] = %4\$d",
                legacyRu = "Шаг %1\$d + d%2\$d [%3\$d] = %4\$d",
                lang = lang,
                pace, safeDie, rolled, total
            )
        }
        return DiceRollResult(
            label = LocalizationCatalog.tr("model_roll_run", "Run", "Бег", lang),
            traitDieSides = safeDie,
            traitRolls = listOf(rolled),
            wildRolls = emptyList(),
            modifier = runningModifier,
            traitTotal = total,
            wildTotal = 0,
            finalResult = total,
            isCriticalFailure = false,
            raises = 0,
            isRunningRoll = true,
            rollKind = RollKind.RUNNING,
            detailText = detail,
            visualDice = listOf(RolledDieVisual(sides = safeDie, faceValue = rolled))
        )
    }

    fun attackSkillForWeapon(gear: SwadeGearDef?, category: GearCategory): String {
        return when (category) {
            GearCategory.RANGED -> {
                if (gear != null && (
                        gear.descriptionRu.contains("Атлетика", ignoreCase = true) ||
                            gear.descriptionEn.contains("Athletics", ignoreCase = true) ||
                            gear.groupRu.contains("метатель", ignoreCase = true) ||
                            gear.groupEn.contains("thrown", ignoreCase = true)
                        )
                ) {
                    "swade_core:skill_athletics"
                } else {
                    "swade_core:skill_shooting"
                }
            }
            else -> "swade_core:skill_fighting"
        }
    }

    private fun parseAttributeToken(term: String): SwadeAttribute? = when {
        term.equals("сил", ignoreCase = true) ||
            term.equals("сила", ignoreCase = true) ||
            term.equals("str", ignoreCase = true) ||
            term.equals("strength", ignoreCase = true) -> SwadeAttribute.STRENGTH
        term.equals("лов", ignoreCase = true) ||
            term.equals("ловк", ignoreCase = true) ||
            term.equals("ловкость", ignoreCase = true) ||
            term.equals("agi", ignoreCase = true) ||
            term.equals("agility", ignoreCase = true) -> SwadeAttribute.AGILITY
        term.equals("смек", ignoreCase = true) ||
            term.equals("смекалка", ignoreCase = true) ||
            term.equals("sma", ignoreCase = true) ||
            term.equals("smarts", ignoreCase = true) -> SwadeAttribute.SMARTS
        term.equals("хар", ignoreCase = true) ||
            term.equals("характер", ignoreCase = true) ||
            term.equals("spi", ignoreCase = true) ||
            term.equals("spirit", ignoreCase = true) -> SwadeAttribute.SPIRIT
        term.equals("вын", ignoreCase = true) ||
            term.equals("выносливость", ignoreCase = true) ||
            term.equals("vig", ignoreCase = true) ||
            term.equals("vigor", ignoreCase = true) -> SwadeAttribute.VIGOR
        else -> null
    }

    private fun attributeShortLabel(attr: SwadeAttribute, lang: AppLanguage): String = when (attr) {
        SwadeAttribute.STRENGTH -> LocalizationCatalog.tr("model_roll_str_short", "Str", "Сил", lang)
        SwadeAttribute.AGILITY -> LocalizationCatalog.tr("model_attr_short_agi", "Agi", "Лов", lang)
        SwadeAttribute.SMARTS -> LocalizationCatalog.tr("model_attr_short_sma", "Sma", "Смек", lang)
        SwadeAttribute.SPIRIT -> LocalizationCatalog.tr("model_attr_short_spi", "Spi", "Хар", lang)
        SwadeAttribute.VIGOR -> LocalizationCatalog.tr("model_attr_short_vig", "Vig", "Вын", lang)
    }

    fun canRollDamage(damageSpec: String?): Boolean {
        if (damageSpec.isNullOrBlank()) return false
        val normalized = damageSpec.trim()
        return diceTokenRegex.containsMatchIn(normalized) ||
            damageTokenRegex.findAll(normalized.replace(" ", ""))
                .any { parseAttributeToken(it.value.trimStart('+', '-', '−', '–')) != null }
    }

    fun rollWeaponDamage(
        weaponName: String,
        damageSpec: String,
        strengthDieSides: Int,
        random: Random = Random.Default,
        withRaise: Boolean = false,
        lang: AppLanguage = AppLanguageHolder.current,
        meleeStrengthPenalty: Int = 0,
        extraDamageDice: List<ExtraDamageDieSpec> = emptyList(),
        flatDamageBonuses: List<FlatDamageBonusSpec> = emptyList(),
        attributeDice: Map<SwadeAttribute, Int> = emptyMap(),
        attributePenalties: Map<SwadeAttribute, Int> = emptyMap()
    ): DiceRollResult {
        val normalized = damageSpec
            .replace('−', '-')
            .replace('–', '-')
            .replace(" ", "")
        val resultLabel = if (withRaise) {
            val suffix = LocalizationCatalog.tr(
                key = "model_roll_raise_title_suffix",
                defaultEn = " (Raise +1d6)",
                legacyRu = " (Подъём +1d6)",
                lang = lang
            )
            "$weaponName$suffix"
        } else {
            weaponName
        }

        if (normalized.equals("1-3d6", ignoreCase = true)) {
            val allRolls = mutableListOf<Int>()
            val visuals = mutableListOf<RolledDieVisual>()
            val dieSums = (1..3).map {
                val r = rollExploding(6, random)
                allRolls.addAll(r)
                r.forEachIndexed { idx, value ->
                    visuals.add(
                        RolledDieVisual(
                            sides = 6,
                            faceValue = value,
                            isExplodedExtra = idx > 0,
                            explosionDepth = idx
                        )
                    )
                }
                r.joinToString("+")
            }
            val extraParts = mutableListOf<String>()
            extraDamageDice.forEach { spec ->
                val count = spec.count.coerceIn(1, 6)
                val sides = spec.sides.coerceIn(4, 20)
                val tag = if (!spec.typeLabel.isNullOrBlank()) {
                    "+d$sides ${spec.typeLabel}"
                } else {
                    "+d$sides"
                }
                val groups = (1..count).map {
                    val r = rollExploding(sides, random)
                    allRolls.addAll(r)
                    r.forEachIndexed { idx, value ->
                        visuals.add(
                            RolledDieVisual(
                                sides = sides,
                                faceValue = value,
                                isExplodedExtra = idx > 0,
                                explosionDepth = idx,
                                isBonusDamageDie = true,
                                customTag = tag
                            )
                        )
                    }
                    r.joinToString("+")
                }
                val prefix = if (count > 1) "${count}d$sides" else "d$sides"
                val typeSuffix = spec.typeLabel?.let { " ($it)" }.orEmpty()
                extraParts.add(" + $prefix$typeSuffix [${groups.joinToString(", ")}]")
            }
            val raiseSuffix = if (withRaise) {
                val raiseRolls = rollExploding(6, random)
                allRolls.addAll(raiseRolls)
                raiseRolls.forEachIndexed { idx, value ->
                    visuals.add(
                        RolledDieVisual(
                            sides = 6,
                            faceValue = value,
                            isWildDie = false,
                            isExplodedExtra = idx > 0,
                            explosionDepth = idx,
                            isRaiseDie = true
                        )
                    )
                }
                LocalizationCatalog.tr(
                    key = "model_roll_raise_d6_part",
                    defaultEn = " + Raise d6 [%1\$s]",
                    legacyRu = " + Подъём d6 [%1\$s]",
                    lang = lang,
                    raiseRolls.joinToString("+")
                )
            } else {
                ""
            }
            val flatBonusSum = flatDamageBonuses.sumOf { it.value }
            val flatNoteSuffix = formatFlatDamageNotes(flatDamageBonuses)
            val total = (allRolls.sum() + flatBonusSum).coerceAtLeast(0)
            val shotgunDetail = LocalizationCatalog.tr(
                key = "model_roll_shotgun_detail",
                defaultEn = "3d6 (short): [%1\$s]%2\$s%3\$s%4\$s = %5\$d • med. 2d6, long 1d6",
                legacyRu = "3d6 (ближняя): [%1\$s]%2\$s%3\$s%4\$s = %5\$d • ср. 2d6, дальн. 1d6",
                lang = lang,
                dieSums.joinToString(", "),
                extraParts.joinToString(""),
                raiseSuffix,
                flatNoteSuffix,
                total
            )
            return DiceRollResult(
                label = resultLabel,
                traitDieSides = 6,
                traitRolls = allRolls,
                wildRolls = emptyList(),
                modifier = flatBonusSum,
                traitTotal = total,
                wildTotal = 0,
                finalResult = total,
                isCriticalFailure = false,
                raises = 0,
                isDamageRoll = true,
                rollKind = RollKind.DAMAGE,
                detailText = shotgunDetail,
                visualDice = visuals
            )
        }

        val allRolls = mutableListOf<Int>()
        var signedRollSum = 0
        var primaryDieSides: Int? = null
        val visuals = mutableListOf<RolledDieVisual>()
        val parts = mutableListOf<Pair<Int, String>>()
        var flatMod = 0

        for (match in damageTokenRegex.findAll(normalized)) {
            val rawToken = match.value
            val sign = if (rawToken.startsWith("-")) -1 else 1
            val term = rawToken.trimStart('+', '-')
            if (term.isEmpty()) continue

            val attrToken = parseAttributeToken(term)
            val diceMatch = diceTokenRegex.matchEntire(term)
            when {
                attrToken != null -> {
                    val rawDieSides = when (attrToken) {
                        SwadeAttribute.STRENGTH -> attributeDice[SwadeAttribute.STRENGTH] ?: strengthDieSides
                        else -> attributeDice[attrToken] ?: 4
                    }
                    val attrDie = SwadeDie.fromSides(rawDieSides.coerceAtLeast(4))
                    if (primaryDieSides == null) primaryDieSides = attrDie.rollDieSides
                    val attrRolls = rollExploding(attrDie.rollDieSides, random)
                    allRolls.addAll(attrRolls)
                    signedRollSum += attrRolls.sum() * sign
                    attrRolls.forEachIndexed { idx, value ->
                        visuals.add(
                            RolledDieVisual(
                                sides = attrDie.rollDieSides,
                                faceValue = value,
                                isExplodedExtra = idx > 0,
                                explosionDepth = idx
                            )
                        )
                    }
                    flatMod += attrDie.rollModifier * sign
                    val penalty = when (attrToken) {
                        SwadeAttribute.STRENGTH -> attributePenalties[SwadeAttribute.STRENGTH] ?: meleeStrengthPenalty
                        else -> attributePenalties[attrToken] ?: 0
                    }
                    if (penalty != 0) {
                        flatMod += penalty * sign
                    }
                    val shortLbl = attributeShortLabel(attrToken, lang)
                    parts.add(sign to "$shortLbl ${SwadeDie.formatSides(rawDieSides)} [${attrRolls.joinToString("+")}]")
                }
                diceMatch != null -> {
                    val m = diceMatch
                    val count = (m.groupValues[1].toIntOrNull() ?: 1).coerceIn(1, 12)
                    val sides = (m.groupValues[2].toIntOrNull() ?: 6).coerceIn(4, 20)
                    if (primaryDieSides == null) primaryDieSides = sides
                    val rolledGroups = (1..count).map {
                        val r = rollExploding(sides, random)
                        allRolls.addAll(r)
                        signedRollSum += r.sum() * sign
                        r.forEachIndexed { idx, value ->
                            visuals.add(
                                RolledDieVisual(
                                    sides = sides,
                                    faceValue = value,
                                    isExplodedExtra = idx > 0,
                                    explosionDepth = idx
                                )
                            )
                        }
                        r.joinToString("+")
                    }
                    val prefix = if (count > 1) "${count}d$sides" else "d$sides"
                    parts.add(sign to "$prefix [${rolledGroups.joinToString(", ")}]")
                }
                term.toIntOrNull() != null -> {
                    flatMod += term.toInt() * sign
                }
            }
        }

        extraDamageDice.forEach { spec ->
            val count = spec.count.coerceIn(1, 6)
            val sides = spec.sides.coerceIn(4, 20)
            val tag = if (!spec.typeLabel.isNullOrBlank()) {
                "+d$sides ${spec.typeLabel}"
            } else {
                "+d$sides"
            }
            val rolledGroups = (1..count).map {
                val r = rollExploding(sides, random)
                allRolls.addAll(r)
                signedRollSum += r.sum()
                r.forEachIndexed { idx, value ->
                    visuals.add(
                        RolledDieVisual(
                            sides = sides,
                            faceValue = value,
                            isExplodedExtra = idx > 0,
                            explosionDepth = idx,
                            isBonusDamageDie = true,
                            customTag = tag
                        )
                    )
                }
                r.joinToString("+")
            }
            val prefix = if (count > 1) "${count}d$sides" else "d$sides"
            val typeSuffix = spec.typeLabel?.let { " ($it)" }.orEmpty()
            parts.add(1 to "$prefix$typeSuffix [${rolledGroups.joinToString(", ")}]")
        }

        if (withRaise) {
            val raiseRolls = rollExploding(6, random)
            allRolls.addAll(raiseRolls)
            signedRollSum += raiseRolls.sum()
            raiseRolls.forEachIndexed { idx, value ->
                visuals.add(
                    RolledDieVisual(
                        sides = 6,
                        faceValue = value,
                        isExplodedExtra = idx > 0,
                        explosionDepth = idx,
                        isRaiseDie = true
                    )
                )
            }
            val raisePrefix = LocalizationCatalog.tr("model_roll_raise_d6_label", "Raise d6", "Подъём d6", lang)
            parts.add(1 to "$raisePrefix [${raiseRolls.joinToString("+")}]")
        }

        val baseFlatMod = flatMod
        val bonusFlatTotal = flatDamageBonuses.sumOf { it.value }
        val totalFlatMod = baseFlatMod + bonusFlatTotal
        val total = (signedRollSum + totalFlatMod).coerceAtLeast(0)
        val baseModSuffix = when {
            baseFlatMod > 0 -> " + $baseFlatMod"
            baseFlatMod < 0 -> " - ${-baseFlatMod}"
            else -> ""
        }
        val typedBonusSuffix = formatFlatDamageNotes(flatDamageBonuses)
        val detail = if (parts.isEmpty()) {
            "$damageSpec$typedBonusSuffix = $total"
        } else {
            val joined = buildString {
                parts.forEachIndexed { index, (sign, text) ->
                    if (index == 0) {
                        if (sign < 0) append('-')
                        append(text)
                    } else {
                        append(if (sign < 0) " - " else " + ")
                        append(text)
                    }
                }
            }
            "$joined$baseModSuffix$typedBonusSuffix = $total"
        }

        return DiceRollResult(
            label = resultLabel,
            traitDieSides = primaryDieSides ?: strengthDieSides,
            traitRolls = allRolls,
            wildRolls = emptyList(),
            modifier = totalFlatMod,
            traitTotal = total,
            wildTotal = 0,
            finalResult = total,
            isCriticalFailure = false,
            raises = 0,
            isDamageRoll = true,
            rollKind = RollKind.DAMAGE,
            detailText = detail,
            visualDice = visuals
        )
    }

    private fun formatFlatDamageNotes(bonuses: List<FlatDamageBonusSpec>): String {
        if (bonuses.isEmpty()) return ""
        return bonuses.joinToString("") { b ->
            val signPart = if (b.value >= 0) " + ${b.value}" else " - ${-b.value}"
            val typePart = b.typeLabel?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            "$signPart$typePart"
        }
    }
}
