package com.savagebuilder.app.model

data class ExtractedModuleResult(
    val metadata: CustomModuleMetadata,
    val ancestryIdMap: Map<String, String> = emptyMap(),
    val skillIdMap: Map<String, String> = emptyMap(),
    val hindranceIdMap: Map<String, String> = emptyMap(),
    val edgeIdMap: Map<String, String> = emptyMap(),
    val powerIdMap: Map<String, String> = emptyMap(),
    val gearIdMap: Map<String, String> = emptyMap()
)

object TraitSnapshotModuleBuilder {

    fun buildPackage(
        bundle: MissingEmbeddedBundle,
        moduleName: String,
        badgeText: String,
        badgeColorHex: String,
        desiredModuleId: String? = null,
        forceNewIds: Boolean = false
    ): CustomModulePackage {
        val fallbackName = bundle.ancestry?.ancestry?.nameEn
            ?.ifBlank { bundle.ancestry.ancestry.nameRu }
            ?: bundle.edges.firstOrNull()?.item?.let { it.nameEn.ifBlank { it.nameRu } }
            ?: bundle.hindrances.firstOrNull()?.item?.let { it.nameEn.ifBlank { it.nameRu } }
            ?: bundle.skills.firstOrNull()?.item?.let { it.nameEn.ifBlank { it.nameRu } }
            ?: bundle.powers.firstOrNull()?.item?.let { it.nameEn.ifBlank { it.nameRu } }
            ?: bundle.gear.firstOrNull()?.item?.let { it.nameEn.ifBlank { it.nameRu } }
            ?: "Custom Traits"

        val cleanName = moduleName.trim().ifBlank { fallbackName }.take(60)
        val cleanBadge = CustomBadgeColors.sanitizeBadgeText(badgeText)
            .ifBlank { CustomModuleMetadata.suggestBadgeFromName(cleanName) }
        val cleanColor = CustomBadgeColors.resolveBadgeColorHex(cleanBadge, badgeColorHex)

        val slug = SwadeIdUtils.transliterateCyrillicToAscii(cleanName)
            .lowercase()
            .replace(Regex("[^a-z0-9_]+"), "_")
            .trim('_')
            .take(28)
            .ifBlank { "custom_traits" }

        val rawModId: String = desiredModuleId?.trim()?.takeIf { it.isNotBlank() }
            ?: (if (!forceNewIds) {
                bundle.ancestry?.sourceModuleId?.takeIf { it.isNotBlank() && it != "embedded" }
                    ?: bundle.skills.firstOrNull()?.sourceModuleId?.takeIf { it.isNotBlank() && it != "embedded" }
                    ?: bundle.hindrances.firstOrNull()?.sourceModuleId?.takeIf { it.isNotBlank() && it != "embedded" }
                    ?: bundle.edges.firstOrNull()?.sourceModuleId?.takeIf { it.isNotBlank() && it != "embedded" }
                    ?: bundle.powers.firstOrNull()?.sourceModuleId?.takeIf { it.isNotBlank() && it != "embedded" }
                    ?: bundle.gear.firstOrNull()?.sourceModuleId?.takeIf { it.isNotBlank() && it != "embedded" }
            } else null)
            ?: "custom_traits_$slug"
        val safeModId = if (rawModId.startsWith("custom_")) rawModId else "custom_$rawModId"

        val isSingleRaceCompatible = bundle.ancestry != null &&
            bundle.skills.isEmpty() &&
            bundle.hindrances.isEmpty() &&
            bundle.edges.isEmpty() &&
            bundle.powers.isEmpty() &&
            bundle.gear.isEmpty() &&
            bundle.ancestry.ancestry.abilities.all { ab ->
                ab.isCustomAbility || SwadeRaceConstructorCatalog.templateById(ab.abilityId) != null
            }
        val origin = if (isSingleRaceCompatible) {
            CustomModuleMetadata.MODULE_ORIGIN_RACE_CONSTRUCTOR
        } else {
            CustomModuleMetadata.MODULE_ORIGIN_IMPORTED
        }

        val pkg = CustomModulePackage(
            metadata = CustomModuleMetadata(
                id = safeModId,
                name = cleanName,
                badgeText = cleanBadge,
                badgeColorHex = cleanColor,
                enabled = true,
                importedAt = System.currentTimeMillis(),
                description = buildDescription(bundle),
                origin = origin
            ),
            abilities = bundle.ancestry?.customAbilities.orEmpty(),
            ancestries = listOfNotNull(bundle.ancestry?.ancestry),
            skills = bundle.skills.map { it.item },
            hindrances = bundle.hindrances.map { it.item },
            edges = bundle.edges.map { it.item },
            powers = bundle.powers.map { it.item },
            gear = bundle.gear.map { it.item }
        )
        return pkg.copy(metadata = pkg.metadata.copy(counts = pkg.recomputeCounts()))
    }

    fun remapPackageIds(
        pkg: CustomModulePackage,
        targetModuleId: String,
        forceNewIds: Boolean,
        existingAncestryIds: Set<String>,
        existingAbilityIds: Set<String>,
        existingSkillIds: Set<String>,
        existingHindranceIds: Set<String>,
        existingEdgeIds: Set<String>,
        existingGroupIds: Set<String> = emptySet(),
        existingPowerIds: Set<String> = emptySet(),
        existingGearIds: Set<String> = emptySet()
    ): Pair<CustomModulePackage, ExtractedModuleResult> {
        fun uniqueCandidate(originalId: String, defaultSuffix: String, taken: MutableSet<String>): String {
            val suffix = originalId.substringAfter(':').ifBlank { defaultSuffix }
            var candidate = if (forceNewIds || originalId in taken) {
                "$targetModuleId:$suffix"
            } else {
                originalId
            }
            if (candidate in taken) {
                var idx = 2
                while ("${candidate}_$idx" in taken) idx++
                candidate = "${candidate}_$idx"
            }
            taken += candidate
            return candidate
        }

        val takenAbilities = existingAbilityIds.toMutableSet()
        val abilityMap = pkg.abilities.associate { it.id to uniqueCandidate(it.id, "ability", takenAbilities) }
        val remappedAbilities = pkg.abilities.map { it.copy(id = abilityMap[it.id] ?: it.id) }

        val takenSkills = existingSkillIds.toMutableSet()
        val skillMap = pkg.skills.associate { it.id to uniqueCandidate(it.id, "skill", takenSkills) }
        val remappedSkills = pkg.skills.map { it.copy(id = skillMap[it.id] ?: it.id) }

        val takenHindrances = existingHindranceIds.toMutableSet()
        val hindranceMap = pkg.hindrances.associate { it.id to uniqueCandidate(it.id, "hindrance", takenHindrances) }

        val takenEdges = existingEdgeIds.toMutableSet()
        val edgeMap = pkg.edges.associate { it.id to uniqueCandidate(it.id, "edge", takenEdges) }

        val takenGroupIds = existingGroupIds.toMutableSet()
        val groupIdMap = linkedMapOf<String, String>()
        val remappedHindrances = pkg.hindrances.map { h ->
            val newId = hindranceMap[h.id] ?: h.id
            val newGroupId = if (forceNewIds && h.groupId.isNotBlank()) {
                groupIdMap.getOrPut(h.groupId) {
                    val base = h.groupId.substringAfter(':').ifBlank { h.groupId }
                    var candidate = "$targetModuleId:$base"
                    if (candidate in takenGroupIds) {
                        var idx = 2
                        while ("${candidate}_$idx" in takenGroupIds) idx++
                        candidate = "${candidate}_$idx"
                    }
                    takenGroupIds += candidate
                    candidate
                }
            } else {
                h.groupId
            }
            h.copy(
                id = newId,
                groupId = newGroupId,
                conflictsWithIds = h.conflictsWithIds.map { cid -> hindranceMap[cid] ?: edgeMap[cid] ?: cid }
            )
        }

        val remappedEdges = pkg.edges.map { e ->
            e.copy(
                id = edgeMap[e.id] ?: e.id,
                requirements = e.requirements.map { remapRequirement(it, skillMap, edgeMap, hindranceMap) },
                arcaneTradition = e.arcaneTradition?.let { trad ->
                    trad.copy(skillId = skillMap[trad.skillId] ?: trad.skillId)
                },
                conflictsWithIds = e.conflictsWithIds.map { cid -> edgeMap[cid] ?: hindranceMap[cid] ?: cid }
            )
        }

        val takenPowers = existingPowerIds.toMutableSet()
        val powerMap = pkg.powers.associate { it.id to uniqueCandidate(it.id, "power", takenPowers) }
        val remappedPowers = pkg.powers.map { it.copy(id = powerMap[it.id] ?: it.id) }

        val takenGear = existingGearIds.toMutableSet()
        val gearMap = pkg.gear.associate { it.id to uniqueCandidate(it.id, "gear", takenGear) }
        val remappedGear = pkg.gear.map { g ->
            g.copy(
                id = gearMap[g.id] ?: g.id,
                ammoGearIds = g.ammoGearIds.map { aid -> gearMap[aid] ?: aid }
            )
        }

        val takenAncestries = existingAncestryIds.toMutableSet()
        val ancestryMap = pkg.ancestries.associate { it.id to uniqueCandidate(it.id, "race", takenAncestries) }
        val remappedAncestries = pkg.ancestries.map { anc ->
            anc.copy(
                id = ancestryMap[anc.id] ?: anc.id,
                skillStarts = anc.skillStarts.mapKeys { (k, _) -> skillMap[k] ?: k },
                skillMaxOverrides = anc.skillMaxOverrides.mapKeys { (k, _) -> skillMap[k] ?: k },
                skillModifiers = anc.skillModifiers.mapKeys { (k, _) -> skillMap[k] ?: k },
                racialHindranceIds = anc.racialHindranceIds.map { hindranceMap[it] ?: it },
                racialEdgeIds = anc.racialEdgeIds.map { edgeMap[it] ?: it },
                racialPowerIds = anc.racialPowerIds.map { powerMap[it] ?: it },
                abilities = anc.abilities.map { entry ->
                    val newTargetId = entry.targetId?.let { tid ->
                        skillMap[tid] ?: edgeMap[tid] ?: hindranceMap[tid] ?: powerMap[tid] ?: tid
                    }
                    entry.copy(
                        abilityId = abilityMap[entry.abilityId] ?: entry.abilityId,
                        targetId = newTargetId
                    )
                }
            )
        }

        val finalPkg = pkg.copy(
            abilities = remappedAbilities,
            ancestries = remappedAncestries,
            skills = remappedSkills,
            hindrances = remappedHindrances,
            edges = remappedEdges,
            powers = remappedPowers,
            gear = remappedGear
        )
        val countedPkg = finalPkg.copy(metadata = finalPkg.metadata.copy(counts = finalPkg.recomputeCounts()))
        return countedPkg to ExtractedModuleResult(
            metadata = countedPkg.metadata,
            ancestryIdMap = ancestryMap,
            skillIdMap = skillMap,
            hindranceIdMap = hindranceMap,
            edgeIdMap = edgeMap,
            powerIdMap = powerMap,
            gearIdMap = gearMap
        )
    }

    private fun remapRequirement(
        req: EdgeRequirement,
        skillMap: Map<String, String>,
        edgeMap: Map<String, String>,
        hindranceMap: Map<String, String>
    ): EdgeRequirement = when (req) {
        is EdgeRequirement.SkillReq -> req.copy(skillId = skillMap[req.skillId] ?: req.skillId)
        is EdgeRequirement.EdgeReq -> req.copy(edgeId = edgeMap[req.edgeId] ?: req.edgeId)
        is EdgeRequirement.HindranceReq -> req.copy(hindranceId = hindranceMap[req.hindranceId] ?: req.hindranceId)
        is EdgeRequirement.OrReq -> req.copy(children = req.children.map { remapRequirement(it, skillMap, edgeMap, hindranceMap) })
        else -> req
    }

    private fun buildDescription(bundle: MissingEmbeddedBundle): String {
        val parts = buildList {
            bundle.ancestry?.let { add(it.ancestry.summaryRu.ifBlank { it.ancestry.summaryEn }.ifBlank { it.ancestry.name() }) }
            if (bundle.skills.isNotEmpty()) add("Skills: ${bundle.skills.size}")
            if (bundle.hindrances.isNotEmpty()) add("Hindrances: ${bundle.hindrances.size}")
            if (bundle.edges.isNotEmpty()) add("Edges: ${bundle.edges.size}")
            if (bundle.powers.isNotEmpty()) add("Powers: ${bundle.powers.size}")
            if (bundle.gear.isNotEmpty()) add("Gear: ${bundle.gear.size}")
        }
        return parts.joinToString(" • ").take(600)
    }
}
