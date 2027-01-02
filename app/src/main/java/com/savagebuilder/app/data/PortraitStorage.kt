package com.savagebuilder.app.data

import android.util.Base64
import android.util.Base64OutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class PortraitStorage(
    private val portraitsDir: File
) {
    private fun safeId(characterId: String): String =
        characterId.replace(SAFE_ID_REGEX, "_").ifBlank { "character" }

    companion object {
        private val SAFE_ID_REGEX = Regex("[^a-zA-Z0-9_-]")
    }

    fun croppedFileForId(characterId: String): File =
        File(portraitsDir, "${safeId(characterId)}_cropped.jpg")

    fun fullFileForId(characterId: String): File =
        File(portraitsDir, "${safeId(characterId)}_full.jpg")

    fun resolveExistingFile(fileRef: String?): File? {
        if (fileRef.isNullOrBlank()) return null
        val nameOnly = File(fileRef).name
        if (nameOnly.isBlank()) return null
        val candidate = File(portraitsDir, nameOnly)
        return candidate.takeIf { it.exists() && it.isFile }
    }

    fun savePortraits(
        characterId: String,
        croppedJpeg: ByteArray,
        fullJpeg: ByteArray
    ): Pair<String, String> {
        ensureDir()
        val croppedTarget = croppedFileForId(characterId)
        val fullTarget = fullFileForId(characterId)
        writeAtomicBytes(croppedTarget, croppedJpeg)
        writeAtomicBytes(fullTarget, fullJpeg)
        PortraitBitmapCache.evictByPathPrefix(croppedTarget.absolutePath)
        PortraitBitmapCache.evictByPathPrefix(fullTarget.absolutePath)
        return croppedTarget.absolutePath to fullTarget.absolutePath
    }

    fun savePortraitsFromBase64(
        characterId: String,
        croppedBase64: String?,
        fullBase64: String?
    ): Pair<String?, String?> {
        val croppedBytes = decodeBase64Safely(croppedBase64)
        val fullBytes = decodeBase64Safely(fullBase64)
        if (croppedBytes == null && fullBytes == null) return null to null

        ensureDir()
        val croppedPath = croppedBytes?.let { bytes ->
            val target = croppedFileForId(characterId)
            writeAtomicBytes(target, bytes)
            PortraitBitmapCache.evictByPathPrefix(target.absolutePath)
            target.absolutePath
        }
        val fullPath = fullBytes?.let { bytes ->
            val target = fullFileForId(characterId)
            writeAtomicBytes(target, bytes)
            PortraitBitmapCache.evictByPathPrefix(target.absolutePath)
            target.absolutePath
        }
        return croppedPath to fullPath
    }

    fun copyPortraits(
        sourceCroppedPath: String?,
        sourceFullPath: String?,
        targetCharacterId: String
    ): Pair<String?, String?> {
        val srcCropped = resolveExistingFile(sourceCroppedPath)
        val srcFull = resolveExistingFile(sourceFullPath)
        if (srcCropped == null && srcFull == null) return null to null

        ensureDir()
        val dstCropped = srcCropped?.let { src ->
            val target = croppedFileForId(targetCharacterId)
            copyAtomicFile(src, target)
            PortraitBitmapCache.evictByPathPrefix(target.absolutePath)
            target.absolutePath
        }
        val dstFull = srcFull?.let { src ->
            val target = fullFileForId(targetCharacterId)
            copyAtomicFile(src, target)
            PortraitBitmapCache.evictByPathPrefix(target.absolutePath)
            target.absolutePath
        }
        return dstCropped to dstFull
    }

    fun readPortraitAsBase64(fileRef: String?): String? {
        val file = resolveExistingFile(fileRef) ?: return null
        return runCatching {
            val out = ByteArrayOutputStream()
            Base64OutputStream(out, Base64.NO_WRAP).use { b64 ->
                FileInputStream(file).use { input ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        b64.write(buffer, 0, read)
                    }
                }
            }
            out.toString(Charsets.US_ASCII.name())
        }.getOrNull()
    }

    fun deletePortraits(characterId: String) {
        if (characterId.isBlank()) return
        val cropped = croppedFileForId(characterId)
        val full = fullFileForId(characterId)
        PortraitBitmapCache.evictByPathPrefix(cropped.absolutePath)
        PortraitBitmapCache.evictByPathPrefix(full.absolutePath)
        cropped.takeIf { it.exists() }?.delete()
        full.takeIf { it.exists() }?.delete()
    }

    private fun decodeBase64Safely(raw: String?): ByteArray? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            Base64.decode(raw, Base64.DEFAULT).takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun ensureDir() {
        if (!portraitsDir.exists()) {
            portraitsDir.mkdirs()
        }
    }

    private fun writeAtomicBytes(target: File, bytes: ByteArray) {
        val parent = target.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmp = File(parent, "${target.name}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.writeBytes(bytes)
            tmp.delete()
        }
    }

    private fun copyAtomicFile(source: File, target: File) {
        val parent = target.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmp = File(parent, "${target.name}.tmp")
        try {
            FileInputStream(source).use { input ->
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
            if (!tmp.renameTo(target)) {
                FileInputStream(tmp).use { input ->
                    FileOutputStream(target).use { out ->
                        input.copyTo(out, 32 * 1024)
                        out.flush()
                    }
                }
                tmp.delete()
            }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
    }
}
