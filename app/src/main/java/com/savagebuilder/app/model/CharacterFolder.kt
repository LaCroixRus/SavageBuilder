package com.savagebuilder.app.model

import androidx.compose.ui.graphics.Color
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppLanguageHolder
import com.savagebuilder.app.data.LocalizationCatalog

const val MAX_FOLDER_DEPTH = 5

enum class FolderAccentColor(
    val key: String,
    val titleRu: String,
    val titleEn: String,
    val darkColor: Color,
    val lightColor: Color
) {
    GOLD("gold", "Золото", "Gold", Color(0xFFD4AF37), Color(0xFF8C6715)),
    RUBY("ruby", "Рубин", "Ruby", Color(0xFFD14B44), Color(0xFF9B2B26)),
    EMERALD("emerald", "Изумруд", "Emerald", Color(0xFF2E8B6E), Color(0xFF1B6B52)),
    SAPPHIRE("sapphire", "Сапфир", "Sapphire", Color(0xFF4A8FE7), Color(0xFF235CA8)),
    AMETHYST("amethyst", "Аметист", "Amethyst", Color(0xFF9B72CF), Color(0xFF673FA1)),
    AMBER("amber", "Янтарь", "Amber", Color(0xFFE09A2B), Color(0xFFA86B0A)),
    COPPER("copper", "Медь", "Copper", Color(0xFFD07A57), Color(0xFF9C4E30)),
    SILVER("silver", "Серебро", "Silver", Color(0xFFB5B2AA), Color(0xFF635F56));

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_folder_color_$key", titleEn, titleRu, lang)

    fun resolve(darkTheme: Boolean): Color = if (darkTheme) darkColor else lightColor

    companion object {
        fun fromKey(key: String?): FolderAccentColor =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: GOLD
    }
}

enum class FolderIconOption(
    val key: String,
    val titleRu: String,
    val titleEn: String
) {
    FOLDER("folder", "Папка", "Folder"),
    SHIELD("shield", "Щит", "Shield"),
    SWORD("sword", "Клинок", "Blade"),
    CASTLE("castle", "Цитадель", "Citadel"),
    CROWN("crown", "Корона", "Crown"),
    BOOK("book", "Хроника", "Chronicle"),
    SKULL("skull", "Опасность", "Danger"),
    STAR("star", "Звезда", "Star"),
    COMPASS("compass", "Странствия", "Voyage"),
    FLAME("flame", "Искра", "Spark");

    fun title(lang: AppLanguage = AppLanguageHolder.current): String =
        LocalizationCatalog.tr("model_folder_icon_$key", titleEn, titleRu, lang)

    companion object {
        fun fromKey(key: String?): FolderIconOption =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: FOLDER
    }
}

data class CharacterFolder(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val colorKey: String = FolderAccentColor.GOLD.key,
    val iconKey: String = FolderIconOption.FOLDER.key,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val accentColor: FolderAccentColor
        get() = FolderAccentColor.fromKey(colorKey)

    val iconOption: FolderIconOption
        get() = FolderIconOption.fromKey(iconKey)
}

data class FolderTreeNode(
    val folder: CharacterFolder,
    val depth: Int
)

object FolderTreeHelper {

    fun depthOf(
        folderId: String?,
        foldersById: Map<String, CharacterFolder>
    ): Int {
        if (folderId == null) return 0
        var depth = 0
        var currentId: String? = folderId
        val visited = HashSet<String>()
        while (currentId != null) {
            if (!visited.add(currentId)) return 0
            val folder = foldersById[currentId] ?: return 0
            depth++
            if (depth > MAX_FOLDER_DEPTH * 2) return depth
            currentId = folder.parentId
        }
        return depth
    }

    fun subtreeHeight(
        folderId: String,
        childrenByParent: Map<String?, List<CharacterFolder>>,
        visited: MutableSet<String> = HashSet()
    ): Int {
        if (!visited.add(folderId)) return 0
        val children = childrenByParent[folderId].orEmpty()
        var maxChildHeight = 0
        for (child in children) {
            val childHeight = subtreeHeight(child.id, childrenByParent, visited)
            if (childHeight > maxChildHeight) maxChildHeight = childHeight
        }
        visited.remove(folderId)
        return 1 + maxChildHeight
    }

    fun breadcrumbs(
        folderId: String?,
        foldersById: Map<String, CharacterFolder>
    ): List<CharacterFolder> {
        if (folderId == null) return emptyList()
        val chain = ArrayList<CharacterFolder>()
        var currentId: String? = folderId
        val visited = HashSet<String>()
        while (currentId != null) {
            if (!visited.add(currentId)) break
            val folder = foldersById[currentId] ?: break
            chain.add(folder)
            currentId = folder.parentId
        }
        chain.reverse()
        return chain
    }

    fun descendantIds(
        rootId: String,
        childrenByParent: Map<String?, List<CharacterFolder>>
    ): Set<String> {
        val result = LinkedHashSet<String>()
        val queue = ArrayDeque<String>()
        queue.add(rootId)
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (!result.add(id)) continue
            childrenByParent[id].orEmpty().forEach { child ->
                if (child.id !in result) queue.add(child.id)
            }
        }
        return result
    }

    fun canSetParent(
        folderId: String?,
        newParentId: String?,
        folders: List<CharacterFolder>
    ): Boolean {
        if (newParentId == null) return true
        if (folderId != null && newParentId == folderId) return false
        val byId = folders.associateBy { it.id }
        if (newParentId !in byId) return false
        val childrenByParent = folders.groupBy { it.parentId }
        if (folderId != null && newParentId in descendantIds(folderId, childrenByParent)) {
            return false
        }
        val parentDepth = depthOf(newParentId, byId)
        if (parentDepth <= 0) return false
        val height = if (folderId == null) 1 else subtreeHeight(folderId, childrenByParent)
        return parentDepth + height <= MAX_FOLDER_DEPTH
    }

    fun flattenTree(folders: List<CharacterFolder>): List<FolderTreeNode> {
        val childrenByParent = folders.groupBy { it.parentId }
        val result = ArrayList<FolderTreeNode>(folders.size)
        val visited = HashSet<String>()

        fun visit(parentId: String?, depth: Int) {
            if (depth > MAX_FOLDER_DEPTH) return
            val children = childrenByParent[parentId].orEmpty()
                .sortedWith(compareBy<CharacterFolder> { it.name.lowercase() }.thenBy { it.createdAt })
            for (child in children) {
                if (!visited.add(child.id)) continue
                result.add(FolderTreeNode(child, depth))
                visit(child.id, depth + 1)
            }
        }

        visit(null, 1)
        return result
    }

    fun sanitizeTree(rawFolders: List<CharacterFolder>): List<CharacterFolder> {
        val deduped = LinkedHashMap<String, CharacterFolder>()
        for (folder in rawFolders) {
            val cleanId = folder.id.trim()
            val cleanName = folder.name.trim().take(40)
            if (cleanId.isNotEmpty() && cleanName.isNotEmpty()) {
                deduped[cleanId] = folder.copy(
                    id = cleanId,
                    name = cleanName,
                    colorKey = FolderAccentColor.fromKey(folder.colorKey).key,
                    iconKey = FolderIconOption.fromKey(folder.iconKey).key
                )
            }
        }

        val initialParentCleaned = deduped.values.map { folder ->
            val validParent = folder.parentId?.takeIf { it != folder.id && it in deduped }
            folder.copy(parentId = validParent)
        }.associateBy { it.id }.toMutableMap()

        // Break any cycles and enforce MAX_FOLDER_DEPTH
        val result = LinkedHashMap<String, CharacterFolder>()
        val childrenMap = initialParentCleaned.values.groupBy { it.parentId }
        val queue = ArrayDeque<Pair<CharacterFolder, Int>>()
        childrenMap[null].orEmpty().forEach { queue.add(it to 1) }

        while (queue.isNotEmpty()) {
            val (folder, depth) = queue.removeFirst()
            if (folder.id in result) continue
            val normalized = if (depth <= MAX_FOLDER_DEPTH) {
                folder
            } else {
                // Promote orphaned/too-deep folder to root if depth exceeded externally
                folder.copy(parentId = null)
            }
            result[normalized.id] = normalized
            val nextDepth = if (normalized.parentId == null) 2 else depth + 1
            childrenMap[folder.id].orEmpty().forEach { child ->
                if (child.id !in result) {
                    queue.add(child to nextDepth)
                }
            }
        }

        // Any remaining folders disconnected via a cycle get promoted to root
        for (folder in initialParentCleaned.values) {
            if (folder.id !in result) {
                result[folder.id] = folder.copy(parentId = null)
            }
        }

        return result.values.toList()
    }

    fun subtreeCharacterCounts(
        folders: List<CharacterFolder>,
        characters: List<SwadeCharacter>
    ): Map<String, Int> {
        val direct = characters.groupingBy { it.folderId }.eachCount()
        val childrenByParent = folders.groupBy { it.parentId }
        val memo = HashMap<String, Int>()
        val visiting = HashSet<String>()

        fun count(folderId: String): Int {
            memo[folderId]?.let { return it }
            if (!visiting.add(folderId)) return 0
            var total = direct[folderId] ?: 0
            for (child in childrenByParent[folderId].orEmpty()) {
                total += count(child.id)
            }
            visiting.remove(folderId)
            memo[folderId] = total
            return total
        }

        folders.forEach { count(it.id) }
        return memo
    }
}
