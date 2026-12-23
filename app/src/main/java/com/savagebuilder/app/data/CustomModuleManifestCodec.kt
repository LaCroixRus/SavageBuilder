package com.savagebuilder.app.data

import com.savagebuilder.app.model.CustomBadgeColors
import com.savagebuilder.app.model.CustomModuleItemCounts
import com.savagebuilder.app.model.CustomModuleMetadata
import org.json.JSONArray
import org.json.JSONObject

internal object CustomModuleManifestCodec {
    fun sortManifest(list: List<CustomModuleMetadata>): List<CustomModuleMetadata> =
        list.sortedWith(
            compareByDescending<CustomModuleMetadata> { it.isBuiltinLocalization }
                .thenByDescending { it.importedAt }
        )

    fun parseManifest(raw: String): List<CustomModuleMetadata> {
        val arr = JSONArray(raw)
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val name = obj.optString("name", "").trim()
                if (id.isBlank() || name.isBlank()) continue
                val badge = CustomBadgeColors.sanitizeBadgeText(obj.optString("badgeText", ""))
                    .ifBlank { CustomModuleMetadata.suggestBadgeFromName(name) }
                val color = CustomBadgeColors.normalizeHexColor(obj.optString("badgeColorHex", ""))
                    ?: CustomBadgeColors.DEFAULT_BADGE_COLOR_HEX
                val countsObj = obj.optJSONObject("counts")
                val counts = if (countsObj != null) {
                    CustomModuleItemCounts(
                        ancestries = countsObj.optInt("ancestries", 0),
                        abilities = countsObj.optInt("abilities", 0),
                        skills = countsObj.optInt("skills", 0),
                        hindrances = countsObj.optInt("hindrances", 0),
                        edges = countsObj.optInt("edges", 0),
                        gear = countsObj.optInt("gear", 0),
                        powers = countsObj.optInt("powers", 0)
                    )
                } else {
                    CustomModuleItemCounts()
                }
                val origin = CustomModuleMetadata.normalizeOrigin(
                    obj.optString("origin", CustomModuleMetadata.MODULE_ORIGIN_IMPORTED)
                )
                add(
                    CustomModuleMetadata(
                        id = id,
                        name = name,
                        badgeText = badge,
                        badgeColorHex = color,
                        enabled = obj.optBoolean("enabled", true),
                        importedAt = obj.optLong("importedAt", 0L),
                        description = obj.optString("description", ""),
                        author = obj.optString("author", ""),
                        counts = counts,
                        origin = origin,
                        languageCode = obj.optString("languageCode", ""),
                        languageName = obj.optString("languageName", ""),
                        shortCode = obj.optString("shortCode", ""),
                        locUiCount = obj.optInt("locUiCount", 0),
                        locCatalogCount = obj.optInt("locCatalogCount", 0)
                    )
                )
            }
        }.let(::sortManifest)
    }

    fun toManifestJson(list: List<CustomModuleMetadata>): String {
        val arr = JSONArray().apply {
            list.forEach { meta ->
                put(
                    JSONObject().apply {
                        put("id", meta.id)
                        put("name", meta.name)
                        put("badgeText", meta.badgeText)
                        put("badgeColorHex", meta.badgeColorHex)
                        put("enabled", meta.enabled)
                        put("importedAt", meta.importedAt)
                        if (meta.origin != CustomModuleMetadata.MODULE_ORIGIN_IMPORTED) {
                            put("origin", meta.origin)
                        }
                        if (meta.languageCode.isNotBlank()) put("languageCode", meta.languageCode)
                        if (meta.languageName.isNotBlank()) put("languageName", meta.languageName)
                        if (meta.shortCode.isNotBlank()) put("shortCode", meta.shortCode)
                        if (meta.locUiCount > 0) put("locUiCount", meta.locUiCount)
                        if (meta.locCatalogCount > 0) put("locCatalogCount", meta.locCatalogCount)
                        if (meta.description.isNotBlank()) put("description", meta.description)
                        if (meta.author.isNotBlank()) put("author", meta.author)
                        put(
                            "counts",
                            JSONObject().apply {
                                put("ancestries", meta.counts.ancestries)
                                put("abilities", meta.counts.abilities)
                                put("skills", meta.counts.skills)
                                put("hindrances", meta.counts.hindrances)
                                put("edges", meta.counts.edges)
                                put("gear", meta.counts.gear)
                                put("powers", meta.counts.powers)
                            }
                        )
                    }
                )
            }
        }
        return arr.toString(2)
    }

    fun updatePackageHeaderJson(raw: String, meta: CustomModuleMetadata): String {
        val root = JSONObject(raw)
        val moduleObj = root.optJSONObject("module") ?: JSONObject()
        moduleObj.put("id", meta.id)
        moduleObj.put("name", meta.name)
        moduleObj.put("badgeText", meta.badgeText)
        moduleObj.put("badgeColorHex", meta.badgeColorHex)
        moduleObj.put("enabled", meta.enabled)
        moduleObj.put("importedAt", meta.importedAt)
        if (meta.origin != CustomModuleMetadata.MODULE_ORIGIN_IMPORTED) {
            moduleObj.put("origin", meta.origin)
        }
        root.put("module", moduleObj)
        return root.toString(2)
    }

    fun sanitizeShareFileName(moduleName: String): String =
        moduleName
            .trim()
            .lowercase()
            .replace(Regex("[^a-zа-яё0-9_-]+"), "_")
            .trim('_')
            .ifBlank { "custom_module" }
            .take(40)
}
