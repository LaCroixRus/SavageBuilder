package com.savagebuilder.app.model

data class SwadeCharacter(
    val id: String = "",
    val name: String = "",
    val concept: String = "",
    val background: String = "",
    val ancestryId: String = "swade_core:race_human",
    val halfElfHeritage: String = "human",
    val ancestrySnapshot: AncestrySnapshot? = null,
    val useEmbeddedAncestrySnapshot: Boolean = false,
    val traitSnapshots: TraitSnapshots? = null,
    val rank: String = "novice",
    val advances: Long = 0L,
    val agilityDie: Long = 4L,
    val smartsDie: Long = 4L,
    val spiritDie: Long = 4L,
    val strengthDie: Long = 4L,
    val vigorDie: Long = 4L,
    val skills: Map<String, Long> = defaultCoreSkillsMap(),
    val hindrances: List<String> = emptyList(),
    val edgeIds: List<String> = emptyList(),
    val gearIds: List<String> = emptyList(),
    val powerIds: List<String> = emptyList(),
    val hindrancePtsAttr: Long = 0L,
    val hindrancePtsSkill: Long = 0L,
    val hindrancePtsWealth: Long = 0L,
    val wounds: Long = 0L,
    val fatigue: Long = 0L,
    val bennies: Long = 3L,
    val shaken: Boolean = false,
    val distracted: Boolean = false,
    val vulnerable: Boolean = false,
    val powerPointsUsed: Long = 0L,
    val notes: String = "",
    val isFinalized: Boolean = false,
    val purseMoney: Long? = null,
    val inventoryContainers: List<InventoryContainer> = emptyList(),
    val inventoryItems: List<InventoryEntry> = emptyList(),
    val handsInitialized: Boolean = false,
    val portraitCroppedPath: String? = null,
    val portraitFullPath: String? = null,
    val portraitCroppedBase64: String? = null,
    val portraitFullBase64: String? = null,
    val advanceHistory: List<AdvanceRecord> = emptyList(),
    val rollHistory: List<RollHistoryEntry> = emptyList(),
    val allies: List<SwadeAlly> = emptyList(),
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    val folderId: String? = null
) {
    fun attributeDie(attr: SwadeAttribute): Int = when (attr) {
        SwadeAttribute.AGILITY -> agilityDie.toInt()
        SwadeAttribute.SMARTS -> smartsDie.toInt()
        SwadeAttribute.SPIRIT -> spiritDie.toInt()
        SwadeAttribute.STRENGTH -> strengthDie.toInt()
        SwadeAttribute.VIGOR -> vigorDie.toInt()
    }

    fun skillDie(skillId: String): Int {
        val def = SwadeCatalog.resolveSkill(this, skillId)
        val raw = skills[skillId]?.toInt() ?: 0
        val minStart = SwadeCalculator.minSkillDie(this, skillId, def?.isCore == true)
        return maxOf(raw, minStart)
    }

    fun parsedHindrances(): List<Pair<SwadeHindranceDef, HindranceSeverity>> {
        return hindrances.mapNotNull { entry ->
            SwadeCatalog.resolveHindrance(this, entry)?.let { return@mapNotNull it to it.level }
            if (":" in entry) {
                val parts = entry.split(":")
                val legacyId = parts.getOrNull(0) ?: return@mapNotNull null
                val sevStr = parts.getOrNull(1) ?: "minor"
                val canonicalId = "swade_core:hindrance_${legacyId}_$sevStr"
                SwadeCatalog.resolveHindrance(this, canonicalId)?.let { return@mapNotNull it to it.level }
            }
            null
        }
    }

    companion object {
        fun defaultCoreSkillsMap(): Map<String, Long> = mapOf(
            "swade_core:skill_athletics" to 4L,
            "swade_core:skill_common_knowledge" to 4L,
            "swade_core:skill_notice" to 4L,
            "swade_core:skill_persuasion" to 4L,
            "swade_core:skill_stealth" to 4L
        )
    }
}

data class CharacterBudgetSummary(
    val attributeBudget: Int,
    val attributeSpent: Int,
    val skillBudget: Int,
    val skillSpent: Int,
    val smartsSkillBonusBudget: Int,
    val smartsSkillBonusUsed: Int,
    val edgeBudget: Int,
    val edgeSpent: Int,
    val hindranceEarned: Int,
    val hindranceRawEarned: Int,
    val hindranceCount: Int,
    val hindranceAllocated: Int,
    val startingWealth: Int,
    val wealthSpent: Int,
    val totalWeight: Double,
    val loadLimit: Double,
    val isOverloaded: Boolean
)

data class DerivedStats(
    val pace: Int,
    val runningDieSides: Int = 6,
    val parry: Int,
    val toughness: Int,
    val armor: Int,
    val maxPowerPoints: Int,
    val maxBennies: Int,
    val maxWounds: Int,
    val skillModifiers: Map<String, Int>,
    val isOverloaded: Boolean = false,
    val runningModifier: Int = 0,
    val agilityRollModifier: Int = 0,
    val attributeModifiers: Map<SwadeAttribute, Int> = emptyMap()
) {
    val persuasionMod: Int get() = skillModifiers["swade_core:skill_persuasion"] ?: 0
}

enum class CombatRangeBand(
    val id: String,
    val titleRu: String,
    val penalty: Int,
    val titleEn: String = ""
) {
    SHORT("short", "Ближняя", 0, "Short"),
    MEDIUM("medium", "Средняя", -2, "Medium"),
    LONG("long", "Дальняя", -4, "Long"),
    EXTREME("extreme", "Предельная", -8, "Extreme");

    fun title(lang: com.savagebuilder.app.data.AppLanguage = com.savagebuilder.app.data.AppLanguageHolder.current): String =
        com.savagebuilder.app.data.LocalizationCatalog.tr(
            key = "model_range_band_$id",
            defaultEn = titleEn.ifBlank { titleRu },
            legacyRu = titleRu,
            lang = lang
        )
}

private val RANGE_TRIPLE_REGEX = Regex("""^(\d+)\s*/\s*(\d+)\s*/\s*(\d+)$""")

fun parseRangeTriple(rawRange: String?): Triple<Int, Int, Int>? {
    val raw = rawRange?.trim() ?: return null
    val match = RANGE_TRIPLE_REGEX.matchEntire(raw) ?: return null
    val s = match.groupValues[1].toIntOrNull() ?: return null
    val m = match.groupValues[2].toIntOrNull() ?: return null
    val l = match.groupValues[3].toIntOrNull() ?: return null
    return Triple(s, m, l)
}

fun SwadeGearDef?.parsedRangeDistances(): Triple<Int, Int, Int>? =
    parseRangeTriple(this?.rangeRu)
