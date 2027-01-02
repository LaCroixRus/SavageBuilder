package com.savagebuilder.app.model

internal object CustomModuleJsonWriter {

    fun toJson(pkg: CustomModulePackage): String {
        val counts = pkg.recomputeCounts()
        val meta = pkg.metadata.copy(counts = counts)
        val root = JsonObj().apply {
            put("schemaVersion", CustomModuleParser.SCHEMA_VERSION)
            put(
                "module",
                JsonObj().apply {
                    put("id", meta.id)
                    put("name", meta.name)
                    put("badgeText", meta.badgeText)
                    put("badgeColorHex", meta.badgeColorHex)
                    put("enabled", meta.enabled)
                    put("importedAt", meta.importedAt)
                    if (meta.origin != CustomModuleMetadata.MODULE_ORIGIN_IMPORTED) {
                        put("origin", meta.origin)
                    }
                    if (meta.description.isNotBlank()) put("description", meta.description)
                    if (meta.author.isNotBlank()) put("author", meta.author)
                }
            )
            if (pkg.abilities.isNotEmpty()) put("abilities", JsonArr(pkg.abilities.map(::abilityToJson)))
            if (pkg.ancestries.isNotEmpty()) put("ancestries", JsonArr(pkg.ancestries.map(::ancestryToJson)))
            if (pkg.skills.isNotEmpty()) put("skills", JsonArr(pkg.skills.map(::skillToJson)))
            if (pkg.hindrances.isNotEmpty()) put("hindrances", JsonArr(pkg.hindrances.map(::hindranceToJson)))
            if (pkg.edges.isNotEmpty()) put("edges", JsonArr(pkg.edges.map(::edgeToJson)))
            if (pkg.gear.isNotEmpty()) put("gear", JsonArr(pkg.gear.map(::gearToJson)))
            if (pkg.powers.isNotEmpty()) put("powers", JsonArr(pkg.powers.map(::powerToJson)))
        }
        return SwadeJsonWriter.format(root)
    }

    private fun JsonObj(): LinkedHashMap<String, Any?> = linkedMapOf()

    private fun JsonArr(items: List<Any?>): List<Any?> = items

    private fun effectToJson(e: StatEffect): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("key", e.key)
        put("operator", e.operator)
        put("value", e.value)
    }

    private fun requirementToJson(req: EdgeRequirement): LinkedHashMap<String, Any?> = when (req) {
        is EdgeRequirement.RankReq -> JsonObj().apply {
            put("type", "rank")
            put("minRank", req.minRank.id)
        }
        EdgeRequirement.WildCardReq -> JsonObj().apply {
            put("type", "wild_card")
        }
        is EdgeRequirement.AttrReq -> JsonObj().apply {
            put("type", "attr")
            put("attr", req.attr.id)
            put("minDie", req.minDie)
        }
        is EdgeRequirement.SkillReq -> JsonObj().apply {
            put("type", "skill")
            put("skillId", req.skillId)
            put("minDie", req.minDie)
        }
        is EdgeRequirement.EdgeReq -> JsonObj().apply {
            put("type", "edge")
            put("edgeId", req.edgeId)
        }
        is EdgeRequirement.HindranceReq -> JsonObj().apply {
            put("type", "hindrance")
            put("hindranceId", req.hindranceId)
        }
        is EdgeRequirement.OrReq -> JsonObj().apply {
            put("type", "or")
            put("children", JsonArr(req.children.map(::requirementToJson)))
        }
    }

    fun abilityToJson(a: SwadeAbilityDef): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", a.id)
        put("nameRu", a.nameRu)
        put("descriptionRu", a.descriptionRu)
        put("origin", a.origin)
        put("polarity", a.polarity)
        a.maxRepeats?.let { put("maxRepeats", it) }
        put("costPointsLabel", a.costPointsLabel)
        put("effects", JsonArr(a.effects.map(::effectToJson)))
        if (a.nameEn.isNotBlank()) put("nameEn", a.nameEn)
        if (a.descriptionEn.isNotBlank()) put("descriptionEn", a.descriptionEn)
        if (a.costPointsLabelEn.isNotBlank()) put("costPointsLabelEn", a.costPointsLabelEn)
    }

    fun ancestryToJson(a: SwadeAncestry): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", a.id)
        put("nameRu", a.nameRu)
        put("summaryRu", a.summaryRu)
        put("attributeStarts", JsonObj().apply {
            a.attributeStarts.forEach { (k, v) -> put(k.id, v) }
        })
        put("attributeMaxOverrides", JsonObj().apply {
            a.attributeMaxOverrides.forEach { (k, v) -> put(k.id, v) }
        })
        put("skillStarts", JsonObj().apply {
            a.skillStarts.forEach { (k, v) -> put(k, v) }
        })
        put("skillMaxOverrides", JsonObj().apply {
            a.skillMaxOverrides.forEach { (k, v) -> put(k, v) }
        })
        put("bonusEdges", a.bonusEdges)
        put("racialEdgeIds", JsonArr(a.racialEdgeIds))
        put("racialHindranceIds", JsonArr(a.racialHindranceIds))
        put("paceModifier", a.paceModifier)
        put("toughnessModifier", a.toughnessModifier)
        put("naturalArmor", a.naturalArmor)
        put("persuasionModifier", a.persuasionModifier)
        put("hasHeritageChoice", a.hasHeritageChoice)
        if (a.parryModifier != 0) put("parryModifier", a.parryModifier)
        if (a.sizeModifier != 0) put("sizeModifier", a.sizeModifier)
        if (a.runningDieModifier != 0) put("runningDieModifier", a.runningDieModifier)
        if (a.skillModifiers.isNotEmpty()) {
            put("skillModifiers", JsonObj().apply {
                a.skillModifiers.forEach { (k, v) -> put(k, v) }
            })
        }
        if (a.attributePenalties.isNotEmpty()) {
            put("attributePenalties", JsonObj().apply {
                a.attributePenalties.forEach { (k, v) -> put(k.id, v) }
            })
        }
        if (a.disabledCoreSkillIds.isNotEmpty()) {
            put("disabledCoreSkillIds", JsonArr(a.disabledCoreSkillIds))
        }
        if (a.racialPowerIds.isNotEmpty()) {
            put("racialPowerIds", JsonArr(a.racialPowerIds))
        }
        put("abilities", JsonArr(a.abilities.map { ab ->
            JsonObj().apply {
                put("abilityId", ab.abilityId)
                put("nameRu", ab.nameRu)
                put("descriptionRu", ab.descriptionRu)
                put("polarity", ab.polarity)
                ab.targetId?.let { put("targetId", it) }
                if (ab.nameEn.isNotBlank()) put("nameEn", ab.nameEn)
                if (ab.descriptionEn.isNotBlank()) put("descriptionEn", ab.descriptionEn)
                ab.naturalWeaponDamageRu?.let { put("naturalWeaponDamageRu", it) }
                ab.naturalWeaponDamageEn?.let { put("naturalWeaponDamageEn", it) }
                if (ab.costPoints != 0) put("costPoints", ab.costPoints)
                ab.maxRepeats?.let { put("maxRepeats", it) }
                ab.tierKey?.let { put("tierKey", it) }
                if (ab.customEffects.isNotEmpty()) {
                    put("customEffects", JsonArr(ab.customEffects.map(::effectToJson)))
                }
                if (ab.isCustomAbility) put("isCustomAbility", true)
            }
        }))
        if (a.nameEn.isNotBlank()) put("nameEn", a.nameEn)
        if (a.summaryEn.isNotBlank()) put("summaryEn", a.summaryEn)
    }

    fun skillToJson(s: SwadeSkillDef): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", s.id)
        put("nameRu", s.nameRu)
        put("linkedAttribute", s.linkedAttribute.id)
        put("isCore", s.isCore)
        put("descriptionRu", s.descriptionRu)
        if (s.nameEn.isNotBlank()) put("nameEn", s.nameEn)
        if (s.descriptionEn.isNotBlank()) put("descriptionEn", s.descriptionEn)
    }

    fun hindranceToJson(h: SwadeHindranceDef): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", h.id)
        put("groupId", h.groupId)
        put("nameRu", h.nameRu)
        put("level", h.level.id)
        put("descriptionRu", h.descriptionRu)
        h.creationBudget?.let { b ->
            put("creationBudget", JsonObj().apply {
                b.attributePoints?.let { put("attributePoints", it) }
                b.skillPoints?.let { put("skillPoints", it) }
                put("skillPointBonus", b.skillPointBonus)
                b.skillPointBonusAttribute?.let { put("skillPointBonusAttribute", it.id) }
            })
        }
        put("effects", JsonArr(h.effects.map(::effectToJson)))
        if (h.nameEn.isNotBlank()) put("nameEn", h.nameEn)
        if (h.descriptionEn.isNotBlank()) put("descriptionEn", h.descriptionEn)
        if (h.conflictsWithIds.isNotEmpty()) put("conflictsWithIds", JsonArr(h.conflictsWithIds))
    }

    fun edgeToJson(e: SwadeEdgeDef): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", e.id)
        put("nameRu", e.nameRu)
        put("category", e.category.id)
        put("requirements", JsonArr(e.requirements.map(::requirementToJson)))
        put("effects", JsonArr(e.effects.map(::effectToJson)))
        put("reqSummaryRu", e.reqSummaryRu)
        put("descriptionRu", e.descriptionRu)
        if (e.nameEn.isNotBlank()) put("nameEn", e.nameEn)
        if (e.reqSummaryEn.isNotBlank()) put("reqSummaryEn", e.reqSummaryEn)
        if (e.descriptionEn.isNotBlank()) put("descriptionEn", e.descriptionEn)
        e.arcaneTradition?.let { t ->
            put("arcaneTradition", JsonObj().apply {
                put("skillId", t.skillId)
                put("startingPowers", t.startingPowers)
                put("startingPp", t.startingPp)
                if (t.nameRu.isNotBlank()) put("nameRu", t.nameRu)
                if (t.nameEn.isNotBlank()) put("nameEn", t.nameEn)
            })
        }
        if (e.conflictsWithIds.isNotEmpty()) put("conflictsWithIds", JsonArr(e.conflictsWithIds))
    }

    fun gearToJson(g: SwadeGearDef): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", g.id)
        put("nameRu", g.nameRu)
        put("category", g.category.id)
        put("cost", g.cost)
        put("weightKg", g.weightKg)
        put("effects", JsonArr(g.effects.map(::effectToJson)))
        put("descriptionRu", g.descriptionRu)
        put("groupRu", g.groupRu)
        g.damageRu?.let { put("damageRu", it) }
        g.rangeRu?.let { put("rangeRu", it) }
        g.ap?.let { put("ap", it) }
        g.rof?.let { put("rof", it) }
        g.shots?.let { put("shots", it) }
        g.minStr?.let { put("minStr", it) }
        g.coverageRu?.let { put("coverageRu", it) }
        if (g.nameEn.isNotBlank()) put("nameEn", g.nameEn)
        if (g.descriptionEn.isNotBlank()) put("descriptionEn", g.descriptionEn)
        if (g.groupEn.isNotBlank()) put("groupEn", g.groupEn)
        g.damageEn?.let { put("damageEn", it) }
        g.rangeEn?.let { put("rangeEn", it) }
        g.coverageEn?.let { put("coverageEn", it) }
        g.ammoPackSize?.let { put("ammoPackSize", it) }
        if (g.ammoGearIds.isNotEmpty()) put("ammoGearIds", JsonArr(g.ammoGearIds))
        g.handedness?.let { put("handedness", it.id) }
        g.ammoModifiers?.takeIf { !it.isEmpty }?.let { m ->
            put("ammoModifiers", JsonObj().apply {
                if (m.apBonus != 0) put("apBonus", m.apBonus)
                if (m.flatDamage != 0) put("flatDamage", m.flatDamage)
                if (m.damageDieStep != 0) put("damageDieStep", m.damageDieStep)
                if (m.attackBonus != 0) put("attackBonus", m.attackBonus)
                if (m.damageType != DamageElementType.NONE) put("damageType", m.damageType.id)
                if (m.customDamageType.isNotBlank()) put("customDamageType", m.customDamageType.take(32))
                if (m.shotgunProfileMode != ShotgunProfileMode.WEAPON_DEFAULT) {
                    put("shotgunProfileMode", m.shotgunProfileMode.id)
                }
            })
        }
    }

    fun powerToJson(p: SwadePowerDef): LinkedHashMap<String, Any?> = JsonObj().apply {
        put("id", p.id)
        put("nameRu", p.nameRu)
        put("nameEn", p.nameEn)
        put("rank", p.rank.id)
        put("ppCost", p.ppCost)
        put("ppCostLabel", p.ppCostLabel)
        put("rangeRu", p.rangeRu)
        put("durationRu", p.durationRu)
        put("requirementsRu", p.requirementsRu)
        put("isCombat", p.isCombat)
        p.damageRu?.let { put("damageRu", it) }
        put("summaryRu", p.summaryRu)
        put("descriptionRu", p.descriptionRu)
        put("modifiersRu", JsonArr(p.modifiersRu))
        put("castOptions", JsonArr(p.castOptions.map { opt ->
            JsonObj().apply {
                put("labelRu", opt.labelRu)
                put("ppCost", opt.ppCost)
                opt.damageOverride?.let { put("damageOverride", it) }
                opt.noteRu?.let { put("noteRu", it) }
                if (opt.labelEn.isNotBlank()) put("labelEn", opt.labelEn)
                opt.noteEn?.let { put("noteEn", it) }
            }
        }))
        p.ppCostLabelEn?.let { put("ppCostLabelEn", it) }
        if (p.rangeEn.isNotBlank()) put("rangeEn", p.rangeEn)
        if (p.durationEn.isNotBlank()) put("durationEn", p.durationEn)
        if (p.requirementsEn.isNotBlank()) put("requirementsEn", p.requirementsEn)
        p.damageEn?.let { put("damageEn", it) }
        if (p.summaryEn.isNotBlank()) put("summaryEn", p.summaryEn)
        if (p.descriptionEn.isNotBlank()) put("descriptionEn", p.descriptionEn)
        if (p.modifiersEn.isNotEmpty()) put("modifiersEn", JsonArr(p.modifiersEn))
    }
}
