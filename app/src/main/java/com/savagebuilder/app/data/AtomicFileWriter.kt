package com.savagebuilder.app.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/**
 * Atomic file writer using a unique sibling temporary file, fsync before rename,
 * and strict cleanup on failure (never falls back to truncating the live target file).
 */
internal object AtomicFileWriter {
    fun writeText(target: File, content: String) {
        val parent = target.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmp = File(parent, ".${target.name}.${UUID.randomUUID().toString().take(8)}.tmp")
        var succeeded = false
        try {
            FileOutputStream(tmp).use { fos ->
                fos.write(content.toByteArray(Charsets.UTF_8))
                fos.flush()
                runCatching { fos.fd.sync() }
            }
            if (tmp.renameTo(target)) {
                succeeded = true
                return
            }
            // Retry once on filesystems where rename fails if destination already exists.
            val backup = File(parent, ".${target.name}.bak")
            val hadBackup = target.exists() && target.renameTo(backup)
            if (tmp.renameTo(target)) {
                succeeded = true
                if (hadBackup) backup.delete()
                return
            }
            if (hadBackup) {
                backup.renameTo(target)
            }
            throw IOException("Failed to atomically replace ${target.name}")
        } finally {
            if (!succeeded && tmp.exists()) {
                tmp.delete()
            }
        }
    }
}
