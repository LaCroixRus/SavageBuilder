package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

object SwadeCalculator {

    fun minAttributeDie(character: SwadeCharacter, attr: SwadeAttribute): Int {
        val ancestry = SwadeCatalog.resolveAncestry(character)
        val base = ancestry.attributeStarts[attr] ?: 4
        return if (ancestry.hasHeritageChoice && character.halfElfHeritage == "elven" && attr == SwadeAttribute.AGILITY) {
            maxOf(base, 6)
        } else {
            base
        }
    }

    fun minAttributeDie(
        ancestryId: String,
        attr: SwadeAttribute,
        halfElfHeritage: String = "human"
    ): Int {
        val ancestry = SwadeCatalog.ancestryById(ancestryId)
        val base = ancestry.attributeStarts[attr] ?: 4
        return if (ancestry.hasHeritageChoice && halfElfHeritage == "elven" && attr == SwadeAttribute.AGILITY) {
            maxOf(base, 6)
        } else {
            base
        }
    }

    fun maxAttributeDie(character: SwadeCharacter, attr: SwadeAttribute): Int {
        val ancestry = SwadeCatalog.resolveAncestry(character)
        val base = ancestry.attributeMaxOverrides[attr] ?: 12
        return if (ancestry.hasHeritageChoice && character.halfElfHeritage == "elven" && attr == SwadeAttribute.AGILITY) {
            maxOf(base, 13)
        } else {
            base
        }
    }

    fun maxAttributeDie(
        ancestryId: String,
        attr: SwadeAttribute,
        halfElfHeritage: String = "human"
    ): Int {
        val ancestry = SwadeCatalog.ancestryById(ancestryId)
        val base = ancestry.attributeMaxOverrides[attr] ?: 12
        return if (ancestry.hasHeritageChoice && halfElfHeritage == "elven" && attr == SwadeAttribute.AGILITY) {
            maxOf(base, 13)
        } else {
            base
        }
    }

    fun minSkillDie(character: SwadeCharacter, skillId: String, isCore: Boolean? = null): Int {
        val ancestry = SwadeCatalog.resolveAncestry(character)
        val core = isCore ?: (SwadeCatalog.resolveSkill(character, skillId)?.isCore == true)
        val coreStart = if (core && skillId !in ancestry.disabledCoreSkillIds) 4 else 0
        val racialStart = ancestry.skillStarts[skillId] ?: 0
        val base = maxOf(coreStart, racialStart)
        val arcaneUnlocked = SwadeMagicRules.traditionForSkill(character, skillId)?.let { tradition ->
            tradition.edgeId in effectiveEdgeIds(character)
        } == true
        return if (arcaneUnlocked) maxOf(base, 4) else base
    }

    fun minSkillDie(ancestryId: String, skillId: String, isCore: Boolean? = null): Int {
        val ancestry = SwadeCatalog.ancestryById(ancestryId)
        val core = isCore ?: (SwadeCatalog.skillById(skillId)?.isCore == true)
        val coreStart = if (core && skillId !in ancestry.disabledCoreSkillIds) 4 else 0
        val racialStart = ancestry.skillStarts[skillId] ?: 0
        return maxOf(coreStart, racialStart)
    }

    fun maxSkillDie(character: SwadeCharacter, skillId: String): Int {
        val ancestry = SwadeCatalog.resolveAncestry(character)
        return ancestry.skillMaxOverrides[skillId] ?: 12
    }

    fun maxSkillDie(ancestryId: String, skillId: String): Int {
        val ancestry = SwadeCatalog.ancestryById(ancestryId)
        return ancestry.skillMaxOverrides[skillId] ?: 12
    }

    fun effectiveEdgeIds(character: SwadeCharacter): Set<String> {
        val ancestry = SwadeCatalog.resolveAncestry(character)
        val result = linkedSetOf<String>()
        result.addAll(ancestry.racialEdgeIds)
        result.addAll(character.edgeIds)
        if ("swade_core:edge_arcane_background_weird_science" in result) {
            result.add("swade_core:edge_artificer")
        }
        return result
    }

    fun autoGrantedEdgeIds(character: SwadeCharacter): Set<String> {
        val ancestry = SwadeCatalog.resolveAncestry(character)
        val result = linkedSetOf<String>()
        result.addAll(ancestry.racialEdgeIds)
        if ("swade_core:edge_arcane_background_weird_science" in character.edgeIds ||
            "swade_core:edge_arcane_background_weird_science" in ancestry.racialEdgeIds
        ) {
            result.add("swade_core:edge_artificer")
        }
        return result
    }

    fun effectiveHindranceIds(character: SwadeCharacter): Set<String> {
        val ancestry = SwadeCatalog.resolveAncestry(character)
        val result = linkedSetOf<String>()
        result.addAll(ancestry.racialHindranceIds)
        result.addAll(character.hindrances)
        return result
    }

    fun woundPenalty(character: SwadeCharacter): Int {
        val rawWounds = character.wounds.toInt().coerceAtLeast(0)
        if (rawWounds == 0) return 0
        val effectiveEdges = effectiveEdgeIds(character)
        val ancestry = SwadeCatalog.resolveAncestry(character)
        val edgeReduction = when {
            "swade_core:edge_improved_nerves_of_steel" in effectiveEdges -> 2
            "swade_core:edge_nerves_of_steel" in effectiveEdges -> 1
            else -> 0
        }
        val racialReduction = if (ancestry.abilities.any { it.abilityId == "swade_core:ability_artificial" }) 1 else 0
        val effective = (rawWounds - edgeReduction - racialReduction).coerceIn(0, 3)
        return -effective
    }

    private fun dieStepIndex(sides: Int): Int = when (sides) {
        4 -> 0
        6 -> 1
        8 -> 2
        10 -> 3
        12 -> 4
        13 -> 5
        14 -> 6
        else -> 0
    }

    fun nextDieSides(currentSides: Int, maxSides: Int): Int? {
        val ordered = listOf(0, 4, 6, 8, 10, 12, 13, 14)
        val idx = ordered.indexOf(currentSides)
        if (idx < 0 || idx + 1 >= ordered.size) return null
        val candidate = ordered[idx + 1]
        return if (candidate <= maxSides) candidate else null
    }

    fun prevDieSides(currentSides: Int, minSides: Int): Int? {
        val ordered = listOf(0, 4, 6, 8, 10, 12, 13, 14)
        val idx = ordered.indexOf(currentSides)
        if (idx <= 0) return null
        val candidate = ordered[idx - 1]
        return if (candidate >= minSides) candidate else null
    }

    fun calculateAttributeSpent(character: SwadeCharacter): Int {
        return SwadeAttribute.entries.sumOf { attr ->
            val base = minAttributeDie(character, attr)
            val current = character.attributeDie(attr).coerceAtLeast(base)
            (dieStepIndex(current) - dieStepIndex(base)).coerceAtLeast(0)
        }
    }

    fun calculateSkillCost(character: SwadeCharacter, skillDef: SwadeSkillDef, targetDie: Int): Int {
        val startDie = minSkillDie(character, skillDef.id, skillDef.isCore)
        if (targetDie <= startDie) return 0
        val attrDie = character.attributeDie(skillDef.linkedAttribute)
        var cost = 0
        val steps = listOf(4, 6, 8, 10, 12, 13, 14).filter { it in (startDie + 1)..targetDie }
        for (step in steps) {
            cost += if (step <= attrDie) 1 else 2
        }
        return cost
    }

    fun calculateSkillSpentRaw(character: SwadeCharacter): Pair<Int, Int> {
        var totalCost = 0
        var smartsCost = 0
        val catalogSkills = SwadeCatalog.skills
        val seenIds = HashSet<String>(catalogSkills.size)
        for (def in catalogSkills) {
            seenIds += def.id
            val resolved = SwadeCatalog.resolveSkill(character, def.id) ?: def
            val cost = calculateSkillCost(character, resolved, character.skillDie(resolved.id))
            totalCost += cost
            if (resolved.linkedAttribute == SwadeAttribute.SMARTS) {
                smartsCost += cost
            }
        }
        character.traitSnapshots?.skills.orEmpty().forEach { entry ->
            val def = entry.item
            if (def.id in seenIds) return@forEach
            if (!SwadeCatalog.isUsingEmbeddedSkill(character, def.id)) return@forEach
            val cost = calculateSkillCost(character, def, character.skillDie(def.id))
            totalCost += cost
            if (def.linkedAttribute == SwadeAttribute.SMARTS) {
                smartsCost += cost
            }
        }
        return totalCost to smartsCost
    }

    private fun smartsSkillBonusBudget(
        parsedHindrances: List<Pair<SwadeHindranceDef, HindranceSeverity>>
    ): Int {
        return parsedHindrances.sumOf { (def, _) ->
            val budget = def.creationBudget
            if (budget != null && budget.skillPointBonusAttribute == SwadeAttribute.SMARTS) {
                budget.skillPointBonus
            } else {
                0
            }
        }
    }

    fun calculateSkillSpent(character: SwadeCharacter): Int {
        val (totalCost, smartsCost) = calculateSkillSpentRaw(character)
        val smartsBonusBudget = smartsSkillBonusBudget(character.parsedHindrances())
        val smartsBonusUsed = minOf(smartsCost, smartsBonusBudget)
        return (totalCost - smartsBonusUsed).coerceAtLeast(0)
    }

    fun calculateHindranceEarned(character: SwadeCharacter): Int {
        val raw = character.parsedHindrances().sumOf { it.second.points }
        return raw.coerceAtMost(4)
    }

    fun calculateBudget(character: SwadeCharacter): CharacterBudgetSummary {
        val ancestry = SwadeCatalog.resolveAncestry(character)
        val effectiveEdges = effectiveEdgeIds(character)
        val effectiveHindrances = effectiveHindranceIds(character)
        val parsedHindrances = character.parsedHindrances()
        val hindranceRawEarned = parsedHindrances.sumOf { it.second.points }
        val hindranceEarned = hindranceRawEarned.coerceAtMost(4)
        val nonEdgeAllocated = (
            character.hindrancePtsAttr +
                character.hindrancePtsSkill +
                character.hindrancePtsWealth
            ).toInt()
        val freeForEdges = (hindranceEarned - nonEdgeAllocated).coerceAtLeast(0)

        val attrFromHindrance = (character.hindrancePtsAttr / 2).toInt()
        val edgeFromHindrance = freeForEdges / 2
        val skillFromHindrance = character.hindrancePtsSkill.toInt()
        val wealthFromHindrance = character.hindrancePtsWealth.toInt() * 500
        val rankAdvances = character.advances.toInt()

        val baseAttributeBudget = parsedHindrances
            .mapNotNull { it.first.creationBudget?.attributePoints }
            .minOrNull() ?: 5
        val baseSkillBudget = parsedHindrances
            .mapNotNull { it.first.creationBudget?.skillPoints }
            .minOrNull() ?: 12

        val smartsBonusBudget = smartsSkillBonusBudget(parsedHindrances)
        val (rawSkillSpent, smartsSkillSpent) = calculateSkillSpentRaw(character)
        val smartsBonusUsed = minOf(smartsSkillSpent, smartsBonusBudget)

        val heritageBonusEdges = if (ancestry.hasHeritageChoice && character.halfElfHeritage == "human") 1 else 0
        val blindBonusEdges = if (SwadeConflictRules.BLIND_ID in effectiveHindrances) 1 else 0
        val baseEdgeBudget = ancestry.bonusEdges + heritageBonusEdges + blindBonusEdges + rankAdvances
        val attributeBudget = baseAttributeBudget + attrFromHindrance
        val skillBudget = baseSkillBudget + skillFromHindrance
        val edgeBudget = baseEdgeBudget + edgeFromHindrance

        val edgesNeedingHindrance = (character.edgeIds.size - baseEdgeBudget).coerceAtLeast(0)
        val hindranceSpentOnEdges = minOf(edgesNeedingHindrance * 2, edgeFromHindrance * 2)
        val hindranceAllocated = nonEdgeAllocated + hindranceSpentOnEdges

        val hasPoverty = "swade_core:hindrance_poverty_minor" in effectiveHindrances
        val baseWealth = if (hasPoverty) 250 else 500
        val wealthMultiplier = when {
            "swade_core:edge_filthy_rich" in effectiveEdges -> 5
            "swade_core:edge_rich" in effectiveEdges -> 3
            else -> 1
        }
        val startingWealth = (baseWealth + wealthFromHindrance) * wealthMultiplier

        val purchasedGear = character.gearIds.mapNotNull { SwadeCatalog.gearById(it) }
        val wealthSpent = purchasedGear.sumOf { it.cost }
        val (totalWeight, loadLimit, isOverloaded) = calculateWeightAndLoad(
            character = character,
            effectiveEdges = effectiveEdges,
            effectiveHindrances = effectiveHindrances
        )

        return CharacterBudgetSummary(
            attributeBudget = attributeBudget,
            attributeSpent = calculateAttributeSpent(character),
            skillBudget = skillBudget,
            skillSpent = (rawSkillSpent - smartsBonusUsed).coerceAtLeast(0),
            smartsSkillBonusBudget = smartsBonusBudget,
            smartsSkillBonusUsed = smartsBonusUsed,
            edgeBudget = edgeBudget,
            edgeSpent = character.edgeIds.size,
            hindranceEarned = hindranceEarned,
            hindranceRawEarned = hindranceRawEarned,
            hindranceCount = character.hindrances.size,
            hindranceAllocated = hindranceAllocated,
            startingWealth = startingWealth,
            wealthSpent = wealthSpent,
            totalWeight = totalWeight,
            loadLimit = loadLimit,
            isOverloaded = isOverloaded
        )
    }

    private fun calculateWeightAndLoad(
        character: SwadeCharacter,
        effectiveEdges: Set<String> = effectiveEdgeIds(character),
        effectiveHindrances: Set<String> = effectiveHindranceIds(character)
    ): Triple<Double, Double, Boolean> {
        val totalWeight = if (character.isFinalized || character.inventoryItems.isNotEmpty()) {
            character.inventoryItems.sumOf { it.resolvedUnitWeightKg() * it.quantity.coerceAtLeast(0) }
        } else {
            character.gearIds.mapNotNull { SwadeCatalog.gearById(it) }.sumOf { it.weightKg }
        }
        val baseStrengthSteps = dieStepIndex(character.strengthDie.toInt())
        val bonusStep = (if ("swade_core:edge_brawny" in effectiveEdges || "swade_core:edge_soldier" in effectiveEdges) 1 else 0) -
            (if ("swade_core:hindrance_obese_minor" in effectiveHindrances) 1 else 0)
        val effectiveStrengthSteps = (baseStrengthSteps + bonusStep).coerceAtLeast(0)
        val loadLimit = 10.0 + effectiveStrengthSteps * 10.0
        return Triple(totalWeight, loadLimit, totalWeight > loadLimit)
    }

    const val TRADEMARK_WEAPON_EDGE_ID = "swade_core:edge_trademark_weapon"
    const val IMPROVED_TRADEMARK_WEAPON_EDGE_ID = "swade_core:edge_improved_trademark_weapon"

    fun trademarkWeaponBonus(character: SwadeCharacter): Int {
        val effectiveEdges = effectiveEdgeIds(character)
        if (TRADEMARK_WEAPON_EDGE_ID !in effectiveEdges) return 0
        return if (IMPROVED_TRADEMARK_WEAPON_EDGE_ID in effectiveEdges) 2 else 1
    }

    fun trademarkBonusForEntry(character: SwadeCharacter, entry: InventoryEntry): Int {
        if (!entry.isWeapon() || entry.overrides?.isTrademarkWeapon != true) return 0
        return trademarkWeaponBonus(character)
    }

    fun calculateDerivedStats(character: SwadeCharacter): DerivedStats {
        val ancestry = SwadeCatalog.resolveAncestry(character)
        val purchasedGear = character.gearIds.mapNotNull { SwadeCatalog.gearById(it) }
        val effectiveEdges = effectiveEdgeIds(character)
        val effectiveHindrances = effectiveHindranceIds(character)
        val edgeDefs = effectiveEdges.mapNotNull { SwadeCatalog.resolveEdge(character, it) }
        val hindranceDefs = effectiveHindrances.mapNotNull { SwadeCatalog.resolveHindrance(character, it) }
        val (_, _, isOverloaded) = calculateWeightAndLoad(
            character = character,
            effectiveEdges = effectiveEdges,
            effectiveHindrances = effectiveHindrances
        )
        val encumbrancePenalty = if (isOverloaded) -2 else 0

        val skillMods = mutableMapOf<String, Int>()
        fun addSkillMod(skillId: String, delta: Int) {
            if (delta != 0) skillMods[skillId] = (skillMods[skillId] ?: 0) + delta
        }
        var edgePaceBonus = 0
        var edgeParryBonus = 0
        var edgeToughnessBonus = 0
        var edgeArmorBonus = 0
        var edgePersuasionBonus = 0
        fun applyStatEffects(effects: List<StatEffect>) {
            for (effect in effects) {
                if (effect.operator != "add") continue
                val valueInt = effect.value.toInt()
                when {
                    effect.key == "derived:pace" -> edgePaceBonus += valueInt
                    effect.key == "derived:parry" -> edgeParryBonus += valueInt
                    effect.key == "derived:toughness" -> edgeToughnessBonus += valueInt
                    effect.key == "derived:armor" -> edgeArmorBonus += valueInt
                    effect.key == "derived:persuasion" -> edgePersuasionBonus += valueInt
                    effect.key.startsWith("skill:") -> addSkillMod(effect.key.removePrefix("skill:"), valueInt)
                }
            }
        }
        for (edge in edgeDefs) {
            applyStatEffects(edge.effects)
        }
        for (hindrance in hindranceDefs) {
            applyStatEffects(hindrance.effects)
        }

        val slowPenalty = when {
            "swade_core:hindrance_slow_major" in effectiveHindrances -> -2
            "swade_core:hindrance_slow_minor" in effectiveHindrances -> -1
            else -> 0
        }
        val elderlyPacePenalty = if ("swade_core:hindrance_elderly_major" in effectiveHindrances) -1 else 0
        val obesePacePenalty = if ("swade_core:hindrance_obese_minor" in effectiveHindrances) -1 else 0
        val pace = (6 + ancestry.paceModifier + slowPenalty + elderlyPacePenalty + obesePacePenalty + edgePaceBonus + encumbrancePenalty)
            .coerceAtLeast(1)

        val runningSteps = listOf(4, 6, 8, 10, 12)
        var runningStepIdx = 1 // d6 base
        if ("swade_core:edge_fleet_footed" in effectiveEdges) runningStepIdx += 1
        if (ancestry.runningDieModifier != 0) {
            runningStepIdx += ancestry.runningDieModifier
        } else {
            if (ancestry.abilities.any { it.abilityId == "swade_core:ability_speed" }) runningStepIdx += 1
            if (ancestry.abilities.any { it.abilityId == "swade_core:ability_short_stride" }) runningStepIdx -= 1
        }
        if ("swade_core:hindrance_elderly_major" in effectiveHindrances) runningStepIdx -= 1
        if ("swade_core:hindrance_slow_minor" in effectiveHindrances ||
            "swade_core:hindrance_slow_major" in effectiveHindrances
        ) {
            runningStepIdx -= 1
        }
        val runningDieSides = if ("swade_core:hindrance_obese_minor" in effectiveHindrances) {
            4
        } else {
            runningSteps[runningStepIdx.coerceIn(0, runningSteps.lastIndex)]
        }

        val fightingDie = character.skillDie("swade_core:skill_fighting")
        val useStructuredWorn = character.isFinalized || character.inventoryItems.isNotEmpty()
        val wornItems = if (useStructuredWorn) {
            character.inventoryItems.filter { it.containerId == InventoryContainers.WORN_ID && it.quantity > 0 }
        } else {
            emptyList()
        }
        val shieldParry = if (useStructuredWorn) {
            wornItems.filter { it.resolvedCategory() == GearCategory.SHIELD && it.isHeldInHand() }
                .maxOfOrNull { it.resolvedParryBonus() } ?: 0
        } else {
            purchasedGear.filter { it.category == GearCategory.SHIELD }
                .maxOfOrNull { it.parryBonus } ?: 0
        }
        val trademarkBonus = trademarkWeaponBonus(character)
        val weaponParry = if (useStructuredWorn) {
            wornItems.filter { it.isWeapon() && it.isHeldInHand() }
                .maxOfOrNull { entry ->
                    entry.resolvedParryBonus() +
                        if (entry.overrides?.isTrademarkWeapon == true) trademarkBonus else 0
                } ?: 0
        } else {
            purchasedGear.filter { it.category == GearCategory.MELEE }
                .maxOfOrNull { it.parryBonus } ?: 0
        }
        val armorParry = if (useStructuredWorn) {
            wornItems.filter { it.resolvedCategory() == GearCategory.ARMOR }
                .maxOfOrNull { it.resolvedParryBonus() } ?: 0
        } else {
            purchasedGear.filter { it.category == GearCategory.ARMOR }
                .maxOfOrNull { it.parryBonus } ?: 0
        }
        val parry = (2 + (fightingDie / 2) + ancestry.parryModifier + edgeParryBonus + shieldParry + weaponParry + armorParry)
            .coerceAtLeast(1)

        val vigorHalf = character.vigorDie.toInt() / 2
        val obeseToughnessBonus = if ("swade_core:hindrance_obese_minor" in effectiveHindrances) 1 else 0
        val smallToughnessPenalty = if ("swade_core:hindrance_small_minor" in effectiveHindrances) -1 else 0
        val bodyArmor = if (useStructuredWorn) {
            wornItems
                .filter { entry ->
                    if (entry.resolvedCategory() != GearCategory.ARMOR) return@filter false
                    val profile = entry.resolvedProfile()
                    val cov = profile.coverageRu ?: profile.coverageEn
                    cov.isNullOrBlank() || ArmorBodyZone.TORSO in SwadeArmorZones.parseCoverageZones(cov)
                }
                .maxOfOrNull { it.resolvedArmorBonus() } ?: 0
        } else {
            purchasedGear
                .filter { def ->
                    def.category == GearCategory.ARMOR &&
                        ArmorBodyZone.TORSO in SwadeArmorZones.parseCoverageZones(def.coverageRu ?: def.coverageEn)
                }
                .maxOfOrNull { it.armorBonus } ?: 0
        }
        val shieldArmor = if (useStructuredWorn) {
            wornItems.filter { it.resolvedCategory() == GearCategory.SHIELD && it.isHeldInHand() }
                .maxOfOrNull { it.resolvedArmorBonus() } ?: 0
        } else {
            purchasedGear.filter { it.category == GearCategory.SHIELD }
                .maxOfOrNull { it.armorBonus } ?: 0
        }
        val totalArmor = (bodyArmor + shieldArmor + ancestry.naturalArmor + edgeArmorBonus).coerceAtLeast(0)
        val toughness = (
            2 + vigorHalf + ancestry.toughnessModifier +
                edgeToughnessBonus + obeseToughnessBonus + smallToughnessPenalty + totalArmor
            ).coerceAtLeast(1)

        val basePowerPoints = SwadeMagicRules.arcaneTraditions(character)
            .maxOfOrNull { it.startingPp } ?: 0
        val powerPointsEdgeCount = character.edgeIds.count { it == "swade_core:edge_power_points" } +
            ancestry.racialEdgeIds.count { it == "swade_core:edge_power_points" }
        val extraPowerPoints = if (basePowerPoints > 0) powerPointsEdgeCount * 5 else 0
        val maxPp = basePowerPoints + extraPowerPoints

        val youngBennies = when {
            "swade_core:hindrance_young_major" in effectiveHindrances -> 2
            "swade_core:hindrance_young_minor" in effectiveHindrances -> 1
            else -> 0
        }
        val badLuckPenalty = if ("swade_core:hindrance_bad_luck_major" in effectiveHindrances) -1 else 0
        val maxBennies = (
            3 +
                (if ("swade_core:edge_luck" in effectiveEdges) 1 else 0) +
                (if ("swade_core:edge_great_luck" in effectiveEdges) 1 else 0) +
                youngBennies +
                badLuckPenalty
            ).coerceAtLeast(0)

        val maxWounds = when {
            "swade_core:edge_tougher_than_nails" in effectiveEdges -> 5
            "swade_core:edge_tough_as_nails" in effectiveEdges -> 4
            else -> 3
        }

        addSkillMod("swade_core:skill_persuasion", ancestry.persuasionModifier + edgePersuasionBonus)
        ancestry.skillModifiers.forEach { (skillId, delta) ->
            addSkillMod(skillId, delta)
        }

        if ("swade_core:hindrance_outsider_minor" in character.hindrances ||
            "swade_core:hindrance_outsider_major" in character.hindrances
        ) {
            if (ancestry.persuasionModifier == 0) {
                addSkillMod("swade_core:skill_persuasion", -2)
            }
        }
        if ("swade_core:hindrance_mean_minor" in effectiveHindrances) {
            addSkillMod("swade_core:skill_persuasion", -1)
        }
        if ("swade_core:hindrance_ugly_major" in effectiveHindrances) {
            addSkillMod("swade_core:skill_persuasion", -2)
        } else if ("swade_core:hindrance_ugly_minor" in effectiveHindrances) {
            addSkillMod("swade_core:skill_persuasion", -1)
        }
        if ("swade_core:hindrance_mild_mannered_minor" in effectiveHindrances) {
            addSkillMod("swade_core:skill_intimidation", -2)
        }
        if ("swade_core:hindrance_tongue_tied_major" in effectiveHindrances) {
            addSkillMod("swade_core:skill_intimidation", -1)
            addSkillMod("swade_core:skill_persuasion", -1)
            addSkillMod("swade_core:skill_taunt", -1)
        }
        if ("swade_core:hindrance_clueless_major" in effectiveHindrances) {
            addSkillMod("swade_core:skill_common_knowledge", -2)
            addSkillMod("swade_core:skill_notice", -2)
        }
        if ("swade_core:hindrance_clumsy_major" in effectiveHindrances) {
            addSkillMod("swade_core:skill_athletics", -2)
            addSkillMod("swade_core:skill_stealth", -2)
        }
        if ("swade_core:hindrance_slow_major" in effectiveHindrances) {
            addSkillMod("swade_core:skill_athletics", -2)
        }
        if (isOverloaded) {
            SwadeCatalog.skills
                .filter { it.linkedAttribute == SwadeAttribute.AGILITY }
                .forEach { addSkillMod(it.id, -2) }
        }

        val attrMods = LinkedHashMap<SwadeAttribute, Int>()
        ancestry.attributePenalties.forEach { (attr, penalty) ->
            if (penalty != 0) attrMods[attr] = (attrMods[attr] ?: 0) + penalty
        }
        if (encumbrancePenalty != 0) {
            attrMods[SwadeAttribute.AGILITY] = (attrMods[SwadeAttribute.AGILITY] ?: 0) + encumbrancePenalty
        }
        val agilityRollMod = attrMods[SwadeAttribute.AGILITY] ?: 0

        return DerivedStats(
            pace = pace,
            runningDieSides = runningDieSides,
            parry = parry,
            toughness = toughness,
            armor = totalArmor,
            maxPowerPoints = maxPp,
            maxBennies = maxBennies,
            maxWounds = maxWounds,
            skillModifiers = skillMods,
            isOverloaded = isOverloaded,
            runningModifier = encumbrancePenalty,
            agilityRollModifier = agilityRollMod,
            attributeModifiers = attrMods
        )
    }

    fun toggleEdgeSelection(
        character: SwadeCharacter,
        edge: SwadeEdgeDef,
        lang: AppLanguage = AppLanguageHolder.current
    ): Pair<SwadeCharacter, String?> {
        val list = character.edgeIds.toMutableList()
        if (edge.id in list) {
            list.remove(edge.id)
            var updated = character.copy(edgeIds = list)
            val tradition = SwadeMagicRules.traditionForEdge(edge.id)
            if (tradition != null && tradition.edgeId !in effectiveEdgeIds(updated)) {
                val curDie = updated.skills[tradition.skillId]?.toInt() ?: 0
                if (curDie <= 4) {
                    val nextSkills = updated.skills.toMutableMap()
                    val floor = minSkillDie(updated, tradition.skillId)
                    if (floor == 0) nextSkills.remove(tradition.skillId) else nextSkills[tradition.skillId] = floor.toLong()
                    updated = updated.copy(skills = nextSkills)
                }
            }
            val syncedBennies = if (!updated.isFinalized) {
                calculateDerivedStats(updated).maxBennies.toLong().coerceAtLeast(1L)
            } else {
                updated.bennies
            }
            return updated.copy(bennies = syncedBennies) to null
        }

        if (edge.id in autoGrantedEdgeIds(character)) {
            val msg = LocalizationCatalog.tr(
                key = "model_calc_edge_already_free",
                defaultEn = "Edge \"%1\$s\" is already granted for free",
                legacyRu = "Черта «%1\$s» уже получена бесплатно",
                lang = lang,
                edge.name(lang)
            )
            return character to msg
        }

        val (ok, reason) = checkEdgePrerequisites(edge, character, lang)
        if (!ok) {
            val fallback = LocalizationCatalog.tr(
                key = "model_calc_edge_prereq_fallback",
                defaultEn = "Edge prerequisites not met",
                legacyRu = "Требования черты не выполнены",
                lang = lang
            )
            return character to (reason ?: fallback)
        }
        if (list.size >= 140) {
            val msg = LocalizationCatalog.tr(
                key = "model_calc_edge_limit",
                defaultEn = "Maximum Edge limit reached",
                legacyRu = "Достигнут лимит черт",
                lang = lang
            )
            return character to msg
        }

        list.add(edge.id)
        val updatedSkills = character.skills.toMutableMap()
        val tradition = SwadeMagicRules.traditionForEdge(character, edge.id)
        if (tradition != null && (updatedSkills[tradition.skillId]?.toInt() ?: 0) < 4) {
            updatedSkills[tradition.skillId] = 4L
        }
        val updated = character.copy(
            edgeIds = list,
            skills = updatedSkills
        )
        val syncedBennies = if (!updated.isFinalized) {
            calculateDerivedStats(updated).maxBennies.toLong().coerceAtLeast(1L)
        } else {
            updated.bennies
        }
        val finalUpdated = updated.copy(bennies = syncedBennies)
        val newBudget = calculateBudget(finalUpdated)
        val msg = if (newBudget.edgeSpent > newBudget.edgeBudget) {
            LocalizationCatalog.tr(
                key = "model_calc_edge_over_budget",
                defaultEn = "Edge added beyond budget (%1\$d/%2\$d). Take Hindrances or Advances.",
                legacyRu = "Черта добавлена сверх лимита (%1\$d/%2\$d). Возьмите изъяны или продвижения.",
                lang = lang,
                newBudget.edgeSpent,
                newBudget.edgeBudget
            )
        } else {
            null
        }
        return finalUpdated to msg
    }

    fun checkEdgePrerequisites(
        edge: SwadeEdgeDef,
        character: SwadeCharacter,
        lang: AppLanguage = AppLanguageHolder.current
    ): Pair<Boolean, String?> =
        SwadeEdgePrerequisites.checkEdgePrerequisites(edge, character, lang)

    fun derivedStatsCacheKey(character: SwadeCharacter): Any = DerivedStatsCacheKey(
        ancestryId = character.ancestryId,
        halfElfHeritage = character.halfElfHeritage,
        ancestrySnapshotHash = character.ancestrySnapshot?.contentHash.orEmpty(),
        useEmbeddedAncestrySnapshot = character.useEmbeddedAncestrySnapshot,
        traitSnapshotsHash = character.traitSnapshots?.contentHash.orEmpty(),
        useEmbeddedTraitIds = character.traitSnapshots?.useEmbeddedIds.orEmpty(),
        strengthDie = character.strengthDie,
        vigorDie = character.vigorDie,
        skills = character.skills,
        hindrances = character.hindrances,
        edgeIds = character.edgeIds,
        gearIds = character.gearIds,
        inventoryItems = character.inventoryItems,
        isFinalized = character.isFinalized
    )

    fun budgetCacheKey(character: SwadeCharacter): Any = BudgetCacheKey(
        ancestryId = character.ancestryId,
        halfElfHeritage = character.halfElfHeritage,
        ancestrySnapshotHash = character.ancestrySnapshot?.contentHash.orEmpty(),
        useEmbeddedAncestrySnapshot = character.useEmbeddedAncestrySnapshot,
        traitSnapshotsHash = character.traitSnapshots?.contentHash.orEmpty(),
        useEmbeddedTraitIds = character.traitSnapshots?.useEmbeddedIds.orEmpty(),
        agilityDie = character.agilityDie,
        smartsDie = character.smartsDie,
        spiritDie = character.spiritDie,
        strengthDie = character.strengthDie,
        vigorDie = character.vigorDie,
        skills = character.skills,
        hindrances = character.hindrances,
        hindrancePtsAttr = character.hindrancePtsAttr,
        hindrancePtsSkill = character.hindrancePtsSkill,
        hindrancePtsWealth = character.hindrancePtsWealth,
        edgeIds = character.edgeIds,
        advances = character.advances,
        gearIds = character.gearIds,
        inventoryItems = character.inventoryItems,
        isFinalized = character.isFinalized
    )

    private data class DerivedStatsCacheKey(
        val ancestryId: String,
        val halfElfHeritage: String,
        val ancestrySnapshotHash: String,
        val useEmbeddedAncestrySnapshot: Boolean,
        val traitSnapshotsHash: String,
        val useEmbeddedTraitIds: Set<String>,
        val strengthDie: Long,
        val vigorDie: Long,
        val skills: Map<String, Long>,
        val hindrances: List<String>,
        val edgeIds: List<String>,
        val gearIds: List<String>,
        val inventoryItems: List<InventoryEntry>,
        val isFinalized: Boolean
    )

    private data class BudgetCacheKey(
        val ancestryId: String,
        val halfElfHeritage: String,
        val ancestrySnapshotHash: String,
        val useEmbeddedAncestrySnapshot: Boolean,
        val traitSnapshotsHash: String,
        val useEmbeddedTraitIds: Set<String>,
        val agilityDie: Long,
        val smartsDie: Long,
        val spiritDie: Long,
        val strengthDie: Long,
        val vigorDie: Long,
        val skills: Map<String, Long>,
        val hindrances: List<String>,
        val hindrancePtsAttr: Long,
        val hindrancePtsSkill: Long,
        val hindrancePtsWealth: Long,
        val edgeIds: List<String>,
        val advances: Long,
        val gearIds: List<String>,
        val inventoryItems: List<InventoryEntry>,
        val isFinalized: Boolean
    )
}
