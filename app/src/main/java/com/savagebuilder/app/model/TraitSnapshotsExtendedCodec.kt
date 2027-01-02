package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage

internal object TraitSnapshotsExtendedCodec {
    const val MAX_POWERS = 120
    const val MAX_GEAR = 160

    fun buildPowerEntryFromCatalog(
        id: String,
        includeCore: Boolean,
        lookup: (String) -> SwadePowerDef? = { SwadeCatalog.powerById(it) },
        badgeLookup: (String) -> ModuleBadgeInfo? = { SwadeCatalog.badgeForItem(it) }
    ): TraitSnapshotEntry<SwadePowerDef>? {
        if (id.isBlank() || (!includeCore && TraitSnapshotsHelper.isCoreId(id))) return null
        val def = lookup(id) ?: return null
        val badge = badgeLookup(id)
        val cleanBadge = badge?.badgeText?.takeIf { it.isNotBlank() }?.let { CustomBadgeColors.sanitizeBadgeText(it) }
        return TraitSnapshotEntry(
            item = def,
            sourceModuleId = badge?.moduleId,
            sourceModuleName = badge?.moduleName,
            sourceBadgeText = cleanBadge,
            sourceBadgeColorHex = cleanBadge?.let { CustomBadgeColors.resolveBadgeColorHex(it, badge.badgeColorHex) },
            contentHash = computePowerHash(def)
        )
    }

    fun buildGearEntryFromCatalog(
        id: String,
        includeCore: Boolean,
        lookup: (String) -> SwadeGearDef? = { SwadeCatalog.gearById(it) },
        badgeLookup: (String) -> ModuleBadgeInfo? = { SwadeCatalog.badgeForItem(it) }
    ): TraitSnapshotEntry<SwadeGearDef>? {
        if (id.isBlank() || (!includeCore && TraitSnapshotsHelper.isCoreId(id))) return null
        val def = lookup(id) ?: return null
        val badge = badgeLookup(id)
        val cleanBadge = badge?.badgeText?.takeIf { it.isNotBlank() }?.let { CustomBadgeColors.sanitizeBadgeText(it) }
        return TraitSnapshotEntry(
            item = def,
            sourceModuleId = badge?.moduleId,
            sourceModuleName = badge?.moduleName,
            sourceBadgeText = cleanBadge,
            sourceBadgeColorHex = cleanBadge?.let { CustomBadgeColors.resolveBadgeColorHex(it, badge.badgeColorHex) },
            contentHash = computeGearHash(def)
        )
    }

    fun computePowerHash(p: SwadePowerDef): String =
        SnapshotJsonCodec.hashCanonicalMap(CustomModuleParser.powerToJson(p))

    fun computeGearHash(g: SwadeGearDef): String =
        SnapshotJsonCodec.hashCanonicalMap(CustomModuleParser.gearToJson(g))

    fun sanitizePower(parsed: SwadePowerDef): SwadePowerDef {
        if (parsed.id.isBlank()) error("Invalid power id")
        val maxStr = TraitSnapshotsHelper.MAX_STRING_LENGTH
        val maxList = TraitSnapshotsHelper.MAX_LIST_ENTRIES
        return parsed.copy(
            id = parsed.id.take(120),
            nameRu = parsed.nameRu.take(120),
            nameEn = parsed.nameEn.take(120),
            ppCostLabel = parsed.ppCostLabel.take(40),
            ppCostLabelEn = parsed.ppCostLabelEn?.take(40),
            rangeRu = parsed.rangeRu.take(120),
            rangeEn = parsed.rangeEn.take(120),
            durationRu = parsed.durationRu.take(120),
            durationEn = parsed.durationEn.take(120),
            requirementsRu = parsed.requirementsRu.take(160),
            requirementsEn = parsed.requirementsEn.take(160),
            damageRu = parsed.damageRu?.take(80),
            damageEn = parsed.damageEn?.take(80),
            summaryRu = parsed.summaryRu.take(maxStr),
            summaryEn = parsed.summaryEn.take(maxStr),
            descriptionRu = parsed.descriptionRu.take(maxStr),
            descriptionEn = parsed.descriptionEn.take(maxStr),
            modifiersRu = parsed.modifiersRu.take(maxList).map { it.take(300) },
            modifiersEn = parsed.modifiersEn.take(maxList).map { it.take(300) },
            castOptions = parsed.castOptions.take(24).map { opt ->
                opt.copy(
                    labelRu = opt.labelRu.take(120),
                    labelEn = opt.labelEn.take(120),
                    damageOverride = opt.damageOverride?.take(80),
                    noteRu = opt.noteRu?.take(300),
                    noteEn = opt.noteEn?.take(300)
                )
            }
        )
    }

    fun sanitizeGear(parsed: SwadeGearDef): SwadeGearDef {
        if (parsed.id.isBlank()) error("Invalid gear id")
        val maxStr = TraitSnapshotsHelper.MAX_STRING_LENGTH
        val maxList = TraitSnapshotsHelper.MAX_LIST_ENTRIES
        return parsed.copy(
            id = parsed.id.take(120),
            nameRu = parsed.nameRu.take(120),
            nameEn = parsed.nameEn.take(120),
            descriptionRu = parsed.descriptionRu.take(maxStr),
            descriptionEn = parsed.descriptionEn.take(maxStr),
            groupRu = parsed.groupRu.take(120),
            groupEn = parsed.groupEn.take(120),
            damageRu = parsed.damageRu?.take(60),
            damageEn = parsed.damageEn?.take(60),
            rangeRu = parsed.rangeRu?.take(60),
            rangeEn = parsed.rangeEn?.take(60),
            minStr = parsed.minStr?.take(20),
            coverageRu = parsed.coverageRu?.take(120),
            coverageEn = parsed.coverageEn?.take(120),
            effects = parsed.effects.take(maxList),
            ammoGearIds = parsed.ammoGearIds.take(16).map { it.take(120) },
            ammoModifiers = parsed.ammoModifiers?.let { m ->
                AmmoModifiers(
                    apBonus = m.apBonus.coerceIn(-20, 20),
                    flatDamage = m.flatDamage.coerceIn(-20, 20),
                    damageDieStep = m.damageDieStep.coerceIn(-6, 6),
                    attackBonus = m.attackBonus.coerceIn(-12, 12),
                    damageType = m.damageType,
                    customDamageType = m.customDamageType.trim().take(32),
                    shotgunProfileMode = m.shotgunProfileMode
                ).takeIf { !it.isEmpty }
            }
        )
    }

    fun computePowerDiff(local: SwadePowerDef, imp: SwadePowerDef, lang: AppLanguage): AncestryDiffSummary {
        val items = mutableListOf<AncestryDiffItem>()
        fun add(en: String, ru: String, l: String, r: String) {
            if (l != r) items += AncestryDiffItem(en, ru, l, r)
        }
        add("Name (RU)", "Название (RU)", local.nameRu, imp.nameRu)
        add("Name (EN)", "Название (EN)", local.nameEn, imp.nameEn)
        add("Rank", "Ранг", local.rank.title(lang), imp.rank.title(lang))
        add("Power Points", "Пункты силы", "${local.ppCost} (${local.ppCostLabel})", "${imp.ppCost} (${imp.ppCostLabel})")
        add("Range", "Дистанция", local.range(lang), imp.range(lang))
        add("Duration", "Длительность", local.duration(lang), imp.duration(lang))
        add("Requirements", "Требования", local.requirements(lang), imp.requirements(lang))
        add("Combat", "Боевая", local.isCombat.toString(), imp.isCombat.toString())
        add("Damage", "Урон", local.damage(lang).orEmpty().ifBlank { "—" }, imp.damage(lang).orEmpty().ifBlank { "—" })
        add("Summary (RU)", "Кратко (RU)", local.summaryRu.trim(), imp.summaryRu.trim())
        add("Summary (EN)", "Кратко (EN)", local.summaryEn.trim(), imp.summaryEn.trim())
        add("Description (RU)", "Описание (RU)", local.descriptionRu.trim(), imp.descriptionRu.trim())
        add("Description (EN)", "Описание (EN)", local.descriptionEn.trim(), imp.descriptionEn.trim())
        add("Modifiers", "Модификаторы", local.modifiers(lang).joinToString("; ").ifBlank { "—" }, imp.modifiers(lang).joinToString("; ").ifBlank { "—" })
        return AncestryDiffSummary(items)
    }

    fun computeGearDiff(local: SwadeGearDef, imp: SwadeGearDef, lang: AppLanguage): AncestryDiffSummary {
        val items = mutableListOf<AncestryDiffItem>()
        fun add(en: String, ru: String, l: String, r: String) {
            if (l != r) items += AncestryDiffItem(en, ru, l, r)
        }
        add("Name (RU)", "Название (RU)", local.nameRu, imp.nameRu)
        add("Name (EN)", "Название (EN)", local.nameEn, imp.nameEn)
        add("Category", "Категория", local.category.title(lang), imp.category.title(lang))
        add("Cost", "Цена", local.cost.toString(), imp.cost.toString())
        add("Weight (kg)", "Вес (кг)", local.weightKg.toString(), imp.weightKg.toString())
        add("Damage", "Урон", local.damage(lang).orEmpty().ifBlank { "—" }, imp.damage(lang).orEmpty().ifBlank { "—" })
        add("Range", "Дистанция", local.range(lang).orEmpty().ifBlank { "—" }, imp.range(lang).orEmpty().ifBlank { "—" })
        add("AP", "ББ", local.ap?.toString() ?: "—", imp.ap?.toString() ?: "—")
        add("RoF", "Скр", local.rof?.toString() ?: "—", imp.rof?.toString() ?: "—")
        add("Shots", "Боезапас", local.shots?.toString() ?: "—", imp.shots?.toString() ?: "—")
        add("Min Str", "Мин. Сила", local.minStr ?: "—", imp.minStr ?: "—")
        add("Coverage", "Покрытие", local.coverage(lang).orEmpty().ifBlank { "—" }, imp.coverage(lang).orEmpty().ifBlank { "—" })
        add("Ammo pack", "Пачка патронов", local.ammoPackSize?.toString() ?: "—", imp.ammoPackSize?.toString() ?: "—")
        add("Ammo IDs", "Типы патронов", local.ammoGearIds.sorted().joinToString(", ").ifBlank { "—" }, imp.ammoGearIds.sorted().joinToString(", ").ifBlank { "—" })
        add(
            "Ammo mods",
            "Модификаторы патронов",
            local.ammoModifiers?.summaryText(lang, includeShotgunMode = true)?.ifBlank { "—" } ?: "—",
            imp.ammoModifiers?.summaryText(lang, includeShotgunMode = true)?.ifBlank { "—" } ?: "—"
        )
        add("Handedness", "Хват", local.handedness?.id ?: "—", imp.handedness?.id ?: "—")
        add("Effects", "Эффекты", local.effects.joinToString(", ") { "${it.key}:${it.operator}:${it.value}" }.ifBlank { "—" }, imp.effects.joinToString(", ") { "${it.key}:${it.operator}:${it.value}" }.ifBlank { "—" })
        add("Description (RU)", "Описание (RU)", local.descriptionRu.trim(), imp.descriptionRu.trim())
        add("Description (EN)", "Описание (EN)", local.descriptionEn.trim(), imp.descriptionEn.trim())
        return AncestryDiffSummary(items)
    }

    fun analyzePowerConflicts(
        entries: List<TraitSnapshotEntry<SwadePowerDef>>,
        powerLookup: (String) -> SwadePowerDef?,
        lang: AppLanguage,
        ownerLabel: String? = null
    ): Pair<List<TraitConflictItem>, Int> {
        val conflicts = mutableListOf<TraitConflictItem>()
        var missing = 0
        entries.forEach { entry ->
            val local = powerLookup(entry.item.id)
            if (local == null) {
                missing++
            } else if (computePowerHash(local) != entry.contentHash.ifBlank { computePowerHash(entry.item) }) {
                val diff = computePowerDiff(local, entry.item, lang)
                if (diff.hasDifferences) {
                    conflicts += TraitConflictItem(
                        category = TraitSnapshotCategory.POWER,
                        itemId = entry.item.id,
                        displayNameEn = entry.item.nameEn.ifBlank { entry.item.nameRu },
                        displayNameRu = entry.item.nameRu.ifBlank { entry.item.nameEn },
                        sourceBadge = entry.toModuleBadgeInfo(),
                        diff = diff,
                        powerSnapshot = entry,
                        ownerLabels = listOfNotNull(ownerLabel?.takeIf { it.isNotBlank() })
                    )
                }
            }
        }
        return conflicts to missing
    }

    fun analyzeGearConflicts(
        entries: List<TraitSnapshotEntry<SwadeGearDef>>,
        gearLookup: (String) -> SwadeGearDef?,
        lang: AppLanguage,
        ownerLabel: String? = null
    ): Pair<List<TraitConflictItem>, Int> {
        val conflicts = mutableListOf<TraitConflictItem>()
        var missing = 0
        entries.forEach { entry ->
            val local = gearLookup(entry.item.id)
            if (local == null) {
                missing++
            } else if (computeGearHash(local) != entry.contentHash.ifBlank { computeGearHash(entry.item) }) {
                val diff = computeGearDiff(local, entry.item, lang)
                if (diff.hasDifferences) {
                    conflicts += TraitConflictItem(
                        category = TraitSnapshotCategory.GEAR,
                        itemId = entry.item.id,
                        displayNameEn = entry.item.nameEn.ifBlank { entry.item.nameRu },
                        displayNameRu = entry.item.nameRu.ifBlank { entry.item.nameEn },
                        sourceBadge = entry.toModuleBadgeInfo(),
                        diff = diff,
                        gearSnapshot = entry,
                        ownerLabels = listOfNotNull(ownerLabel?.takeIf { it.isNotBlank() })
                    )
                }
            }
        }
        return conflicts to missing
    }
}
