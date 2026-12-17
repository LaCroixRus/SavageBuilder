package com.example.data

import com.example.model.CharacterFolder
import com.example.model.FolderAccentColor
import com.example.model.FolderIconOption
import com.example.model.FolderTreeHelper
import org.json.JSONArray
import org.json.JSONObject

object FolderJsonSerializer {
    private const val SCHEMA_VERSION = 1

    fun toJson(folders: List<CharacterFolder>): String {
        val array = JSONArray()
        folders.forEach { folder ->
            array.put(
                JSONObject().apply {
                    put("id", folder.id)
                    put("name", folder.name.trim().take(40))
                    folder.parentId?.let { put("parentId", it) }
                    put("colorKey", FolderAccentColor.fromKey(folder.colorKey).key)
                    put("iconKey", FolderIconOption.fromKey(folder.iconKey).key)
                    put("createdAt", folder.createdAt)
                    put("updatedAt", folder.updatedAt)
                }
            )
        }
        return JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("folders", array)
        }.toString(2)
    }

    fun fromJson(rawJson: String): Result<List<CharacterFolder>> {
        return runCatching {
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty()) return@runCatching emptyList()
            val root = JSONObject(trimmed)
            val arr = root.optJSONArray("folders") ?: return@runCatching emptyList()
            val rawList = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val name = obj.optString("name", "").trim().take(40)
                    if (id.isBlank() || name.isBlank()) continue
                    val parentId = if (obj.has("parentId") && !obj.isNull("parentId")) {
                        obj.optString("parentId", "").trim().takeIf { it.isNotBlank() }
                    } else null
                    add(
                        CharacterFolder(
                            id = id,
                            name = name,
                            parentId = parentId,
                            colorKey = FolderAccentColor.fromKey(obj.optString("colorKey", "")).key,
                            iconKey = FolderIconOption.fromKey(obj.optString("iconKey", "")).key,
                            createdAt = obj.optLong("createdAt", 0L).coerceAtLeast(0L),
                            updatedAt = obj.optLong("updatedAt", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }
            FolderTreeHelper.sanitizeTree(rawList)
        }
    }
}
