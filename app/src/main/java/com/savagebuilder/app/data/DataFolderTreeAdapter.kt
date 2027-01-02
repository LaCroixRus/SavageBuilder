package com.savagebuilder.app.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream

data class DataFolderEntry(
    val name: String,
    val isDirectory: Boolean,
    val lastModifiedMs: Long,
    val sizeBytes: Long
)

interface DataFolderTreeAdapter {
    fun isAccessible(): Boolean
    fun getDisplayName(): String?
    fun listEntries(): List<DataFolderEntry>
    fun ensureSubdir(name: String): DataFolderTreeAdapter?
    fun findSubdir(name: String): DataFolderTreeAdapter?
    fun readBytes(name: String): ByteArray?
    fun writeBytes(name: String, mimeType: String, bytes: ByteArray): Boolean
    fun writeFromFile(name: String, mimeType: String, sourceFile: File): Boolean =
        runCatching {
            sourceFile.inputStream().use { input -> writeBytes(name, mimeType, input.readBytes()) }
        }.getOrDefault(false)
    fun copyToFile(name: String, targetFile: File): Boolean = runCatching {
        val bytes = readBytes(name) ?: return false
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val tmp = File(parent, "${targetFile.name}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(targetFile)) {
            targetFile.writeBytes(bytes)
            tmp.delete()
        }
        true
    }.getOrDefault(false)
    fun deleteEntry(name: String): Boolean
}

class SafDataFolderTreeAdapter(
    private val contentResolver: ContentResolver,
    val treeUri: Uri,
    val documentId: String,
    private val displayNameCache: String? = null
) : DataFolderTreeAdapter {

    private fun selfDocumentUri(): Uri =
        DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)

    private fun childrenUri(): Uri =
        DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)

    override fun isAccessible(): Boolean = runCatching {
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        contentResolver.query(selfDocumentUri(), projection, null, null, null)?.use { cursor ->
            cursor.moveToFirst()
        } == true
    }.getOrDefault(false)

    override fun getDisplayName(): String? = displayNameCache ?: runCatching {
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        contentResolver.query(selfDocumentUri(), projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
        }
    }.getOrNull()

    private data class ChildRow(
        val documentId: String,
        val name: String,
        val mimeType: String,
        val lastModifiedMs: Long,
        val sizeBytes: Long
    )

    private fun queryChildrenOrNull(): List<ChildRow>? = runCatching {
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE
        )
        val rows = mutableListOf<ChildRow>()
        contentResolver.query(childrenUri(), projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0) ?: continue
                val name = cursor.getString(1) ?: continue
                val mime = cursor.getString(2).orEmpty()
                val mod = if (cursor.isNull(3)) 0L else cursor.getLong(3)
                val size = if (cursor.isNull(4)) 0L else cursor.getLong(4)
                rows.add(ChildRow(id, name, mime, mod, size))
            }
        }
        rows
    }.getOrNull()

    private fun queryChildren(): List<ChildRow> = queryChildrenOrNull().orEmpty()

    override fun listEntries(): List<DataFolderEntry> =
        queryChildren().map { row ->
            DataFolderEntry(
                name = row.name,
                isDirectory = row.mimeType == DocumentsContract.Document.MIME_TYPE_DIR,
                lastModifiedMs = row.lastModifiedMs,
                sizeBytes = row.sizeBytes
            )
        }

    override fun findSubdir(name: String): DataFolderTreeAdapter? {
        val existing = queryChildrenOrNull()?.firstOrNull {
            it.mimeType == DocumentsContract.Document.MIME_TYPE_DIR &&
                it.name.equals(name, ignoreCase = false)
        } ?: return null
        return SafDataFolderTreeAdapter(
            contentResolver = contentResolver,
            treeUri = treeUri,
            documentId = existing.documentId,
            displayNameCache = existing.name
        )
    }

    override fun ensureSubdir(name: String): DataFolderTreeAdapter? {
        val children = queryChildrenOrNull() ?: return null
        children.firstOrNull {
            it.mimeType == DocumentsContract.Document.MIME_TYPE_DIR &&
                it.name.equals(name, ignoreCase = false)
        }?.let { existing ->
            return SafDataFolderTreeAdapter(
                contentResolver = contentResolver,
                treeUri = treeUri,
                documentId = existing.documentId,
                displayNameCache = existing.name
            )
        }
        val createdUri = runCatching {
            DocumentsContract.createDocument(
                contentResolver,
                selfDocumentUri(),
                DocumentsContract.Document.MIME_TYPE_DIR,
                name
            )
        }.getOrNull() ?: return null
        val childId = runCatching { DocumentsContract.getDocumentId(createdUri) }.getOrNull() ?: return null
        return SafDataFolderTreeAdapter(
            contentResolver = contentResolver,
            treeUri = treeUri,
            documentId = childId,
            displayNameCache = name
        )
    }

    override fun readBytes(name: String): ByteArray? {
        val target = queryChildrenOrNull()?.firstOrNull {
            it.mimeType != DocumentsContract.Document.MIME_TYPE_DIR && it.name == name
        } ?: return null
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, target.documentId)
        return runCatching {
            contentResolver.openInputStream(docUri)?.use { input ->
                val buffer = ByteArray(16 * 1024)
                val out = ByteArrayOutputStream()
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        }.getOrNull()
    }

    private fun writeDocument(
        name: String,
        mimeType: String,
        writer: (OutputStream) -> Unit
    ): Boolean = runCatching {
        val children = queryChildrenOrNull() ?: return false
        val existing = children.firstOrNull {
            it.mimeType != DocumentsContract.Document.MIME_TYPE_DIR && it.name == name
        }
        val createdNew = existing == null
        val docUri = if (existing != null) {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, existing.documentId)
        } else {
            DocumentsContract.createDocument(
                contentResolver,
                selfDocumentUri(),
                mimeType,
                name
            ) ?: return false
        }
        try {
            val mode = if (existing != null) "wt" else "w"
            val stream = runCatching {
                contentResolver.openOutputStream(docUri, mode)
            }.getOrNull() ?: contentResolver.openOutputStream(docUri, "w")
                ?: error("Failed to open output stream")
            stream.use { out ->
                writer(out)
                out.flush()
            }
            true
        } catch (e: Exception) {
            if (createdNew) {
                runCatching { DocumentsContract.deleteDocument(contentResolver, docUri) }
            }
            throw e
        }
    }.getOrDefault(false)

    override fun writeBytes(name: String, mimeType: String, bytes: ByteArray): Boolean =
        writeDocument(name, mimeType) { out ->
            out.write(bytes)
        }

    override fun writeFromFile(name: String, mimeType: String, sourceFile: File): Boolean {
        if (!sourceFile.isFile) return false
        return writeDocument(name, mimeType) { out ->
            FileInputStream(sourceFile).use { input ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    out.write(buffer, 0, read)
                }
            }
        }
    }

    override fun copyToFile(name: String, targetFile: File): Boolean {
        val target = queryChildrenOrNull()?.firstOrNull {
            it.mimeType != DocumentsContract.Document.MIME_TYPE_DIR && it.name == name
        } ?: return false
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, target.documentId)
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val tmp = File(parent, "${targetFile.name}.tmp")
        return runCatching {
            val stream = contentResolver.openInputStream(docUri) ?: return false
            stream.use { input ->
                FileOutputStream(tmp).use { out ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                    }
                    out.flush()
                }
            }
            if (!tmp.renameTo(targetFile)) {
                FileInputStream(tmp).use { src ->
                    FileOutputStream(targetFile).use { dst ->
                        src.copyTo(dst, 32 * 1024)
                        dst.flush()
                    }
                }
                tmp.delete()
            }
            true
        }.onFailure {
            tmp.delete()
        }.getOrDefault(false)
    }

    override fun deleteEntry(name: String): Boolean {
        val target = queryChildrenOrNull()?.firstOrNull { it.name == name } ?: return false
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, target.documentId)
        return runCatching {
            DocumentsContract.deleteDocument(contentResolver, docUri)
        }.getOrDefault(false)
    }

    fun toDocumentTreeUri(): Uri = selfDocumentUri()
}

object SafDataFolderHelper {
    const val DEFAULT_FOLDER_NAME = "SavageBuilder"

    fun takePersistablePermission(context: Context, treeUri: Uri): Boolean = runCatching {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(treeUri, flags)
        true
    }.getOrDefault(false)

    fun hasPersistedReadWritePermission(context: Context, targetUri: Uri): Boolean = runCatching {
        val targetAuthority = targetUri.authority ?: return false
        val targetTreeId = runCatching { DocumentsContract.getTreeDocumentId(targetUri) }.getOrNull()
            ?: return false
        context.contentResolver.persistedUriPermissions.any { perm ->
            perm.isReadPermission &&
                perm.isWritePermission &&
                perm.uri.authority == targetAuthority &&
                runCatching { DocumentsContract.getTreeDocumentId(perm.uri) }.getOrNull() == targetTreeId
        }
    }.getOrDefault(false)

    fun resolveAdapter(context: Context, storedUriString: String?): SafDataFolderTreeAdapter? {
        if (storedUriString.isNullOrBlank()) return null
        val uri = runCatching { Uri.parse(storedUriString) }.getOrNull() ?: return null
        if (!hasPersistedReadWritePermission(context, uri)) return null
        val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return null
        val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: treeDocId
        val treeUri = DocumentsContract.buildTreeDocumentUri(uri.authority, treeDocId)
        val adapter = SafDataFolderTreeAdapter(context.contentResolver, treeUri, docId)
        return adapter.takeIf { it.isAccessible() }
    }

    fun resolveTargetForSelection(
        context: Context,
        selectedTreeUri: Uri,
        createDefaultSubdir: Boolean
    ): Pair<Uri, String>? {
        takePersistablePermission(context, selectedTreeUri)
        val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(selectedTreeUri) }.getOrNull()
            ?: return null
        val rootAdapter = SafDataFolderTreeAdapter(context.contentResolver, selectedTreeUri, treeDocId)
        if (!rootAdapter.isAccessible()) return null
        val rootName = rootAdapter.getDisplayName()
        return if (createDefaultSubdir && !rootName.equals(DEFAULT_FOLDER_NAME, ignoreCase = true)) {
            val subAdapter = rootAdapter.ensureSubdir(DEFAULT_FOLDER_NAME) as? SafDataFolderTreeAdapter
                ?: return null
            val subDocUri = subAdapter.toDocumentTreeUri()
            subDocUri to DEFAULT_FOLDER_NAME
        } else {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(selectedTreeUri, treeDocId)
            val label = rootName?.takeIf { it.isNotBlank() } ?: DEFAULT_FOLDER_NAME
            docUri to label
        }
    }
}
