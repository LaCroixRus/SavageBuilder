package com.savagebuilder.app.model

import android.content.Context
import java.io.File
import java.io.InputStream

data class SwadeCatalogData(
    val abilities: List<SwadeAbilityDef>,
    val ancestries: List<SwadeAncestry>,
    val skills: List<SwadeSkillDef>,
    val hindrances: List<SwadeHindranceDef>,
    val edges: List<SwadeEdgeDef>,
    val gear: List<SwadeGearDef>,
    val powers: List<SwadePowerDef>
)

object SwadeCatalogLoader {
    private const val ASSETS_SUBDIR = "swade"

    private val GEAR_ASSET_FILES = listOf(
        "gear_melee.json",
        "gear_ranged.json",
        "gear_armor.json",
        "gear_misc.json"
    )

    fun load(context: Context?): SwadeCatalogData {
        val abilities = parseAbilities(readAssetText(context, "abilities.json"))
        val ancestries = parseAncestries(readAssetText(context, "ancestries.json"))
        val skills = parseSkills(readAssetText(context, "skills.json"))
        val hindrances = parseHindrances(readAssetText(context, "hindrances.json"))
        val edges = parseEdges(readAssetText(context, "edges.json"))
        val gear = GEAR_ASSET_FILES.flatMap { file ->
            parseGear(readAssetText(context, file))
        }
        val powers = parsePowers(readAssetText(context, "powers.json"))
        return SwadeCatalogData(
            abilities = abilities,
            ancestries = ancestries,
            skills = skills,
            hindrances = hindrances,
            edges = edges,
            gear = gear,
            powers = powers
        )
    }

    private fun readAssetText(context: Context?, fileName: String): String {
        val assetPath = "$ASSETS_SUBDIR/$fileName"
        if (context != null) {
            runCatching {
                context.assets.open(assetPath).use { stream ->
                    return stream.readBytes().toString(Charsets.UTF_8)
                }
            }
        }
        val classLoader = SwadeCatalogLoader::class.java.classLoader
        val resourcePaths = listOf(assetPath, "assets/$assetPath")
        for (resPath in resourcePaths) {
            val stream: InputStream? = classLoader?.getResourceAsStream(resPath)
            if (stream != null) {
                stream.use { return it.readBytes().toString(Charsets.UTF_8) }
            }
        }
        val fileCandidates = listOf(
            File("src/main/assets/$assetPath"),
            File("app/src/main/assets/$assetPath")
        )
        for (candidate in fileCandidates) {
            if (candidate.isFile) {
                return candidate.readText(Charsets.UTF_8)
            }
        }
        error("SWADE catalog asset not found: $assetPath")
    }

    internal fun parseAbilities(json: String): List<SwadeAbilityDef> =
        SwadeJsonParser.parseArray(json).map(::parseAbilityObject)

    internal fun parseAbilityObject(
        obj: Map<String, Any?>,
        allowSingleLangFallback: Boolean = false
    ): SwadeAbilityDef {
        val (nameRu, nameEn) = obj.localizedPair("nameRu", "nameEn", allowSingleLangFallback)
        val (descRu, descEn) = obj.localizedPair("descriptionRu", "descriptionEn", allowSingleLangFallback)
        val (costRu, costEn) = obj.localizedPairOptional("costPointsLabel", "costPointsLabelEn", "1 п.", "1 pt.")
        return SwadeAbilityDef(
            id = obj.reqString("id"),
            nameRu = nameRu,
            descriptionRu = descRu,
            origin = obj.optString("origin", "racial"),
            polarity = obj.optString("polarity", "positive"),
            maxRepeats = obj.optIntOrNull("maxRepeats"),
            costPointsLabel = costRu,
            effects = parseEffects(obj.optArray("effects")),
            nameEn = nameEn,
            descriptionEn = descEn,
            costPointsLabelEn = costEn
        )
    }

    internal fun parseAncestries(json: String): List<SwadeAncestry> =
        SwadeJsonParser.parseArray(json).map(::parseAncestryObject)

    internal fun parseAncestryObject(
        obj: Map<String, Any?>,
        allowSingleLangFallback: Boolean = false
    ): SwadeAncestry {
        val (nameRu, nameEn) = obj.localizedPair("nameRu", "nameEn", allowSingleLangFallback)
        val (summaryRu, summaryEn) = obj.localizedPair("summaryRu", "summaryEn", allowSingleLangFallback, defaultText = "")
        return SwadeAncestry(
            id = obj.reqString("id"),
            nameRu = nameRu,
            summaryRu = summaryRu,
            attributeStarts = parseAttrIntMap(obj.optObject("attributeStarts")),
            attributeMaxOverrides = parseAttrIntMap(obj.optObject("attributeMaxOverrides")),
            skillStarts = parseStringIntMap(obj.optObject("skillStarts")),
            skillMaxOverrides = parseStringIntMap(obj.optObject("skillMaxOverrides")),
            bonusEdges = obj.optInt("bonusEdges", 0),
            racialEdgeIds = obj.optStringList("racialEdgeIds"),
            racialHindranceIds = obj.optStringList("racialHindranceIds"),
            paceModifier = obj.optInt("paceModifier", 0),
            toughnessModifier = obj.optInt("toughnessModifier", 0),
            naturalArmor = obj.optInt("naturalArmor", 0),
            persuasionModifier = obj.optInt("persuasionModifier", 0),
            hasHeritageChoice = obj.optBoolean("hasHeritageChoice", false),
            abilities = obj.optArray("abilities").map { ab ->
                val (abNameRu, abNameEn) = ab.localizedPair("nameRu", "nameEn", allowSingleLangFallback)
                val (abDescRu, abDescEn) = ab.localizedPair("descriptionRu", "descriptionEn", allowSingleLangFallback, defaultText = "")
                RacialAbilityEntry(
                    abilityId = ab.optString("abilityId", "swade_core:ability_custom"),
                    nameRu = abNameRu,
                    descriptionRu = abDescRu,
                    polarity = ab.optString("polarity", "positive"),
                    targetId = ab.optStringOrNull("targetId"),
                    nameEn = abNameEn,
                    descriptionEn = abDescEn,
                    naturalWeaponDamageRu = ab.optStringOrNull("naturalWeaponDamageRu"),
                    naturalWeaponDamageEn = ab.optStringOrNull("naturalWeaponDamageEn"),
                    costPoints = ab.optInt("costPoints", 0),
                    maxRepeats = ab.optIntOrNull("maxRepeats"),
                    tierKey = ab.optStringOrNull("tierKey"),
                    customEffects = parseEffects(ab.optArray("customEffects")),
                    isCustomAbility = ab.optBoolean("isCustomAbility", false)
                )
            },
            nameEn = nameEn,
            summaryEn = summaryEn,
            parryModifier = obj.optInt("parryModifier", 0),
            sizeModifier = obj.optInt("sizeModifier", 0),
            runningDieModifier = obj.optInt("runningDieModifier", 0),
            skillModifiers = parseStringIntMap(obj.optObject("skillModifiers")),
            attributePenalties = parseAttrIntMap(obj.optObject("attributePenalties")),
            disabledCoreSkillIds = obj.optStringList("disabledCoreSkillIds"),
            racialPowerIds = obj.optStringList("racialPowerIds")
        )
    }

    internal fun parseSkills(json: String): List<SwadeSkillDef> =
        SwadeJsonParser.parseArray(json).map(::parseSkillObject)

    internal fun parseSkillObject(
        obj: Map<String, Any?>,
        allowSingleLangFallback: Boolean = false
    ): SwadeSkillDef {
        val attrId = obj.reqString("linkedAttribute")
        val attr = SwadeAttribute.fromId(attrId)
            ?: error("Unknown attribute id '$attrId' in skill ${obj.optStringOrNull("id")}")
        val (nameRu, nameEn) = obj.localizedPair("nameRu", "nameEn", allowSingleLangFallback)
        val (descRu, descEn) = obj.localizedPair("descriptionRu", "descriptionEn", allowSingleLangFallback, defaultText = "")
        return SwadeSkillDef(
            id = obj.reqString("id"),
            nameRu = nameRu,
            linkedAttribute = attr,
            isCore = obj.optBoolean("isCore", false),
            descriptionRu = descRu,
            nameEn = nameEn,
            descriptionEn = descEn
        )
    }

    internal fun parseHindrances(json: String): List<SwadeHindranceDef> =
        SwadeJsonParser.parseArray(json).map(::parseHindranceObject)

    internal fun parseHindranceObject(
        obj: Map<String, Any?>,
        allowSingleLangFallback: Boolean = false
    ): SwadeHindranceDef {
        val id = obj.reqString("id")
        val levelId = obj.reqString("level")
        val severity = HindranceSeverity.entries.firstOrNull { it.id == levelId }
            ?: error("Unknown hindrance severity '$levelId'")
        val budgetObj = obj.optObject("creationBudget")
        val creationBudget = budgetObj?.let { b ->
            val attrId = b.optStringOrNull("skillPointBonusAttribute")
            HindranceCreationBudget(
                attributePoints = b.optIntOrNull("attributePoints"),
                skillPoints = b.optIntOrNull("skillPoints"),
                skillPointBonus = b.optInt("skillPointBonus", 0),
                skillPointBonusAttribute = attrId?.let { aid ->
                    SwadeAttribute.fromId(aid) ?: error("Unknown attribute id '$aid'")
                }
            )
        }
        val (nameRu, nameEn) = obj.localizedPair("nameRu", "nameEn", allowSingleLangFallback)
        val (descRu, descEn) = obj.localizedPair("descriptionRu", "descriptionEn", allowSingleLangFallback, defaultText = "")
        return SwadeHindranceDef(
            id = id,
            groupId = obj.optString("groupId", id),
            nameRu = nameRu,
            level = severity,
            descriptionRu = descRu,
            creationBudget = creationBudget,
            effects = parseEffects(obj.optArray("effects")),
            nameEn = nameEn,
            descriptionEn = descEn,
            conflictsWithIds = obj.optStringList("conflictsWithIds")
        )
    }

    internal fun parseEdges(json: String): List<SwadeEdgeDef> =
        SwadeJsonParser.parseArray(json).map(::parseEdgeObject)

    internal fun parseEdgeObject(
        obj: Map<String, Any?>,
        allowSingleLangFallback: Boolean = false
    ): SwadeEdgeDef {
        val (nameRu, nameEn) = obj.localizedPair("nameRu", "nameEn", allowSingleLangFallback)
        val (reqRu, reqEn) = obj.localizedPair(
            "reqSummaryRu",
            "reqSummaryEn",
            allowSingleLangFallback,
            defaultText = "Новичок",
            defaultEn = "Novice"
        )
        val (descRu, descEn) = obj.localizedPair("descriptionRu", "descriptionEn", allowSingleLangFallback, defaultText = "")
        val traditionObj = obj.optObject("arcaneTradition")
        val arcaneTradition = traditionObj?.let { t ->
            CustomArcaneTraditionDef(
                skillId = t.reqString("skillId"),
                startingPowers = t.optInt("startingPowers", 2).coerceAtLeast(0),
                startingPp = t.optInt("startingPp", 10).coerceAtLeast(0),
                nameRu = t.optString("nameRu", nameRu),
                nameEn = t.optString("nameEn", nameEn)
            )
        }
        return SwadeEdgeDef(
            id = obj.reqString("id"),
            nameRu = nameRu,
            category = EdgeCategory.fromId(obj.optString("category", "background")),
            requirements = obj.optArray("requirements").map(::parseEdgeRequirement),
            effects = parseEffects(obj.optArray("effects")),
            reqSummaryRu = reqRu,
            descriptionRu = descRu,
            nameEn = nameEn,
            reqSummaryEn = reqEn,
            descriptionEn = descEn,
            arcaneTradition = arcaneTradition,
            conflictsWithIds = obj.optStringList("conflictsWithIds")
        )
    }

    internal fun parseGear(json: String): List<SwadeGearDef> =
        SwadeJsonParser.parseArray(json).map(::parseGearObject)

    internal fun parseGearObject(
        obj: Map<String, Any?>,
        allowSingleLangFallback: Boolean = false
    ): SwadeGearDef {
        val catId = obj.reqString("category")
        val category = GearCategory.entries.firstOrNull { it.id == catId }
            ?: error("Unknown gear category '$catId'")
        val (nameRu, nameEn) = obj.localizedPair("nameRu", "nameEn", allowSingleLangFallback)
        val (descRu, descEn) = obj.localizedPair("descriptionRu", "descriptionEn", allowSingleLangFallback, defaultText = "")
        return SwadeGearDef(
            id = obj.reqString("id"),
            nameRu = nameRu,
            category = category,
            cost = obj.optInt("cost", 0).coerceAtLeast(0),
            weightKg = obj.optDouble("weightKg", 0.0).coerceAtLeast(0.0),
            effects = parseEffects(obj.optArray("effects")),
            descriptionRu = descRu,
            groupRu = obj.optString("groupRu", obj.optString("groupEn", "")),
            damageRu = obj.optStringOrNull("damageRu") ?: obj.optStringOrNull("damageEn"),
            rangeRu = obj.optStringOrNull("rangeRu") ?: obj.optStringOrNull("rangeEn"),
            ap = obj.optIntOrNull("ap"),
            rof = obj.optIntOrNull("rof"),
            shots = obj.optIntOrNull("shots"),
            minStr = obj.optStringOrNull("minStr"),
            coverageRu = obj.optStringOrNull("coverageRu") ?: obj.optStringOrNull("coverageEn"),
            nameEn = nameEn,
            descriptionEn = descEn,
            groupEn = obj.optString("groupEn", ""),
            damageEn = obj.optStringOrNull("damageEn"),
            rangeEn = obj.optStringOrNull("rangeEn"),
            coverageEn = obj.optStringOrNull("coverageEn"),
            ammoPackSize = obj.optIntOrNull("ammoPackSize"),
            ammoGearIds = obj.optStringList("ammoGearIds"),
            handedness = GearHandedness.fromId(obj.optStringOrNull("handedness")),
            ammoModifiers = obj.optObject("ammoModifiers")?.let(::parseAmmoModifiers)
        )
    }

    private fun parseAmmoModifiers(obj: Map<String, Any?>): AmmoModifiers? {
        val mods = AmmoModifiers(
            apBonus = obj.optInt("apBonus", 0).coerceIn(-20, 20),
            flatDamage = obj.optInt("flatDamage", 0).coerceIn(-20, 20),
            damageDieStep = obj.optInt("damageDieStep", 0).coerceIn(-6, 6),
            attackBonus = obj.optInt("attackBonus", 0).coerceIn(-12, 12),
            damageType = DamageElementType.fromId(obj.optStringOrNull("damageType")),
            customDamageType = obj.optString("customDamageType", "").trim().take(32),
            shotgunProfileMode = ShotgunProfileMode.fromId(obj.optStringOrNull("shotgunProfileMode"))
        )
        return mods.takeIf { !it.isEmpty }
    }

    internal fun parsePowers(json: String): List<SwadePowerDef> =
        SwadeJsonParser.parseArray(json).map(::parsePowerObject)

    internal fun parsePowerObject(
        obj: Map<String, Any?>,
        allowSingleLangFallback: Boolean = false
    ): SwadePowerDef {
        val (nameRu, nameEn) = obj.localizedPair("nameRu", "nameEn", allowSingleLangFallback)
        val (rangeRu, rangeEn) = obj.localizedPair(
            "rangeRu",
            "rangeEn",
            allowSingleLangFallback,
            defaultText = "Смк",
            defaultEn = "Smarts"
        )
        val (durRu, durEn) = obj.localizedPair("durationRu", "durationEn", allowSingleLangFallback, defaultText = "5", defaultEn = "5")
        val (reqsRu, reqsEn) = obj.localizedPair(
            "requirementsRu",
            "requirementsEn",
            allowSingleLangFallback,
            defaultText = "Новичок",
            defaultEn = "Novice"
        )
        val (sumRu, sumEn) = obj.localizedPair("summaryRu", "summaryEn", allowSingleLangFallback, defaultText = "")
        val (descRu, descEn) = obj.localizedPair("descriptionRu", "descriptionEn", allowSingleLangFallback, defaultText = sumRu)
        return SwadePowerDef(
            id = obj.reqString("id"),
            nameRu = nameRu,
            nameEn = nameEn,
            rank = SwadeRank.fromId(obj.optString("rank", "novice")),
            ppCost = obj.optInt("ppCost", 1).coerceAtLeast(0),
            ppCostLabel = obj.optString("ppCostLabel", obj.optInt("ppCost", 1).toString()),
            rangeRu = rangeRu,
            durationRu = durRu,
            requirementsRu = reqsRu,
            isCombat = obj.optBoolean("isCombat", false),
            damageRu = obj.optStringOrNull("damageRu") ?: obj.optStringOrNull("damageEn"),
            summaryRu = sumRu.ifBlank { descRu },
            descriptionRu = descRu,
            modifiersRu = obj.optStringList("modifiersRu"),
            castOptions = obj.optArray("castOptions").map { opt ->
                val (lblRu, lblEn) = opt.localizedPair("labelRu", "labelEn", allowSingleLangFallback)
                PowerCastOption(
                    labelRu = lblRu,
                    ppCost = opt.optInt("ppCost", 1).coerceAtLeast(0),
                    damageOverride = opt.optStringOrNull("damageOverride"),
                    noteRu = opt.optStringOrNull("noteRu") ?: opt.optStringOrNull("noteEn"),
                    labelEn = lblEn,
                    noteEn = opt.optStringOrNull("noteEn")
                )
            },
            ppCostLabelEn = obj.optStringOrNull("ppCostLabelEn"),
            rangeEn = rangeEn,
            durationEn = durEn,
            requirementsEn = reqsEn,
            damageEn = obj.optStringOrNull("damageEn"),
            summaryEn = sumEn,
            descriptionEn = descEn,
            modifiersEn = obj.optStringList("modifiersEn")
        )
    }

    private fun parseEffects(items: List<Map<String, Any?>>): List<StatEffect> =
        items.map { obj ->
            StatEffect(
                key = obj.reqString("key"),
                operator = obj.optString("operator", "add"),
                value = obj.optDouble("value", 0.0)
            )
        }

    private fun parseEdgeRequirement(obj: Map<String, Any?>): EdgeRequirement =
        when (val type = obj.reqString("type")) {
            "rank" -> EdgeRequirement.RankReq(SwadeRank.fromId(obj.reqString("minRank")))
            "wild_card", "wildcard" -> EdgeRequirement.WildCardReq
            "attr" -> {
                val attrId = obj.reqString("attr")
                val attr = SwadeAttribute.fromId(attrId) ?: error("Unknown attribute id '$attrId'")
                EdgeRequirement.AttrReq(attr, obj.optInt("minDie", 4))
            }
            "skill" -> EdgeRequirement.SkillReq(obj.reqString("skillId"), obj.optInt("minDie", 4))
            "edge" -> EdgeRequirement.EdgeReq(obj.reqString("edgeId"))
            "hindrance" -> EdgeRequirement.HindranceReq(obj.reqString("hindranceId"))
            "or" -> EdgeRequirement.OrReq(obj.optArray("children").map(::parseEdgeRequirement))
            else -> error("Unknown edge requirement type '$type'")
        }

    private fun parseAttrIntMap(obj: Map<String, Any?>?): Map<SwadeAttribute, Int> {
        if (obj == null || obj.isEmpty()) return emptyMap()
        val out = linkedMapOf<SwadeAttribute, Int>()
        for ((key, value) in obj) {
            val attr = SwadeAttribute.fromId(key) ?: error("Unknown attribute id '$key'")
            val num = (value as? Number)?.toInt() ?: error("Expected int for $key")
            out[attr] = num
        }
        return out
    }

    private fun parseStringIntMap(obj: Map<String, Any?>?): Map<String, Int> {
        if (obj == null || obj.isEmpty()) return emptyMap()
        val out = linkedMapOf<String, Int>()
        for ((key, value) in obj) {
            val num = (value as? Number)?.toInt() ?: error("Expected int for $key")
            out[key] = num
        }
        return out
    }
}

private fun Map<String, Any?>.reqString(key: String): String =
    this[key] as? String ?: error("Missing required string '$key'")

private fun Map<String, Any?>.optString(key: String, fallback: String): String =
    this[key] as? String ?: fallback

private fun Map<String, Any?>.optStringOrNull(key: String): String? =
    this[key] as? String

private fun Map<String, Any?>.optInt(key: String, fallback: Int): Int =
    (this[key] as? Number)?.toInt() ?: fallback

private fun Map<String, Any?>.optIntOrNull(key: String): Int? =
    (this[key] as? Number)?.toInt()

private fun Map<String, Any?>.optDouble(key: String, fallback: Double): Double =
    (this[key] as? Number)?.toDouble() ?: fallback

private fun Map<String, Any?>.optBoolean(key: String, fallback: Boolean): Boolean =
    this[key] as? Boolean ?: fallback

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.optObject(key: String): Map<String, Any?>? =
    this[key] as? Map<String, Any?>

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.optArray(key: String): List<Map<String, Any?>> =
    (this[key] as? List<Any?>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()

private fun Map<String, Any?>.optStringList(key: String): List<String> =
    (this[key] as? List<Any?>)?.mapNotNull { it as? String }.orEmpty()

private fun Map<String, Any?>.localizedPair(
    ruKey: String,
    enKey: String,
    allowFallback: Boolean,
    defaultText: String? = null,
    defaultEn: String? = null
): Pair<String, String> {
    val ru = this[ruKey] as? String
    val en = this[enKey] as? String
    if (!allowFallback) {
        val resolvedRu = ru ?: defaultText ?: error("Missing required string '$ruKey'")
        val resolvedEn = en ?: if (ru == null) (defaultEn ?: "") else ""
        return resolvedRu to resolvedEn
    }
    val resolvedRu = when {
        !ru.isNullOrBlank() -> ru
        !en.isNullOrBlank() -> en
        defaultText != null -> defaultText
        else -> error("Missing required string '$ruKey' or '$enKey'")
    }
    val resolvedEn = when {
        !en.isNullOrBlank() -> en
        ru.isNullOrBlank() && defaultEn != null -> defaultEn
        else -> ""
    }
    return resolvedRu to resolvedEn
}

private fun Map<String, Any?>.localizedPairOptional(
    ruKey: String,
    enKey: String,
    fallbackRu: String,
    fallbackEn: String = ""
): Pair<String, String> {
    val ru = (this[ruKey] as? String).orEmpty()
    val en = (this[enKey] as? String).orEmpty()
    val resolvedRu = ru.ifBlank { en.ifBlank { fallbackRu } }
    val resolvedEn = en.ifBlank { if (ru.isBlank()) fallbackEn else "" }
    return resolvedRu to resolvedEn
}

/**
 * Lightweight pure-Kotlin JSON / JSONC parser so SWADE catalog loading works identically across
 * Android runtime, Robolectric tests, and plain JVM unit tests without Android org.json stubs.
 * Supports single-line (`//`), block (`/* ... */`) comments, and trailing commas.
 */
internal object SwadeJsonParser {
    fun parseAny(source: String): Any? {
        val reader = Reader(source)
        val value = reader.parseValue()
        reader.expectEof()
        return value
    }

    @Suppress("UNCHECKED_CAST")
    fun parseObject(source: String): Map<String, Any?> {
        val parsed = parseAny(source) as? Map<String, Any?>
            ?: error("Expected JSON root object")
        return parsed
    }

    @Suppress("UNCHECKED_CAST")
    fun parseArray(source: String): List<Map<String, Any?>> {
        val parsed = parseAny(source) as? List<Any?>
            ?: error("Expected JSON root array")
        return parsed.map { it as? Map<String, Any?> ?: error("Expected JSON object element") }
    }

    private class Reader(private val src: String) {
        private var pos = if (src.startsWith("\uFEFF")) 1 else 0

        fun expectEof() {
            skipWhitespaceAndComments()
            if (pos < src.length) {
                error("Unexpected trailing character '${src[pos]}' at $pos")
            }
        }

        fun parseValue(): Any? {
            skipWhitespaceAndComments()
            if (pos >= src.length) error("Unexpected end of JSON")
            return when (val ch = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> error("Unexpected character '$ch' at $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            skipWhitespaceAndComments()
            if (peek('}')) {
                pos++
                return emptyMap()
            }
            val map = linkedMapOf<String, Any?>()
            while (true) {
                skipWhitespaceAndComments()
                if (peek('}')) {
                    pos++
                    return map
                }
                val key = parseString()
                skipWhitespaceAndComments()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespaceAndComments()
                when {
                    peek(',') -> {
                        pos++
                        skipWhitespaceAndComments()
                        if (peek('}')) {
                            pos++
                            return map
                        }
                    }
                    peek('}') -> {
                        pos++
                        return map
                    }
                    else -> error("Expected ',' or '}' in object at $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            skipWhitespaceAndComments()
            if (peek(']')) {
                pos++
                return emptyList()
            }
            val list = ArrayList<Any?>()
            while (true) {
                skipWhitespaceAndComments()
                if (peek(']')) {
                    pos++
                    return list
                }
                list.add(parseValue())
                skipWhitespaceAndComments()
                when {
                    peek(',') -> {
                        pos++
                        skipWhitespaceAndComments()
                        if (peek(']')) {
                            pos++
                            return list
                        }
                    }
                    peek(']') -> {
                        pos++
                        return list
                    }
                    else -> error("Expected ',' or ']' in array at $pos")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) error("Unterminated escape sequence")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) error("Invalid unicode escape")
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> error("Invalid escape '\\$esc'")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            error("Unterminated JSON string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            var isFloat = false
            while (pos < src.length && src[pos].isDigit()) pos++
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val raw = src.substring(start, pos)
            return if (isFloat) raw.toDouble() else raw.toLong()
        }

        private fun parseBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else if (src.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                error("Invalid boolean at $pos")
            }
        }

        private fun parseNull(): Any? {
            if (src.startsWith("null", pos)) {
                pos += 4
                return null
            }
            error("Invalid null literal at $pos")
        }

        private fun skipWhitespaceAndComments() {
            while (pos < src.length) {
                val ch = src[pos]
                when {
                    ch.isWhitespace() -> pos++
                    ch == '/' && pos + 1 < src.length && src[pos + 1] == '/' -> {
                        pos += 2
                        while (pos < src.length && src[pos] != '\n' && src[pos] != '\r') {
                            pos++
                        }
                    }
                    ch == '/' && pos + 1 < src.length && src[pos + 1] == '*' -> {
                        pos += 2
                        val closeIdx = src.indexOf("*/", startIndex = pos)
                        if (closeIdx < 0) error("Unterminated /* */ comment at $pos")
                        pos = closeIdx + 2
                    }
                    else -> return
                }
            }
        }

        private fun peek(expected: Char): Boolean = pos < src.length && src[pos] == expected

        private fun expect(expected: Char) {
            if (pos >= src.length || src[pos] != expected) {
                error("Expected '$expected' at $pos")
            }
            pos++
        }
    }
}
