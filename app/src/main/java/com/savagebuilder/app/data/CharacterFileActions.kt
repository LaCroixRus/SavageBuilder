package com.savagebuilder.app.data

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object CharacterFileActions {
    private const val MAX_JSON_BYTES = 2 * 1024 * 1024

    private fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    suspend fun readJsonFromUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        val lang = AppLanguageHolder.current
        runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error(
                    LocalizationCatalog.tr(
                        key = "model_file_err_cannot_open",
                        defaultEn = "Could not open the selected file",
                        legacyRu = "Не удалось открыть выбранный файл",
                        lang = lang
                    )
                )
            stream.use { input ->
                val buffer = ByteArray(8192)
                val out = java.io.ByteArrayOutputStream()
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_JSON_BYTES) {
                        error(
                            LocalizationCatalog.tr(
                                key = "model_file_err_too_large",
                                defaultEn = "File is too large (max 2 MB)",
                                legacyRu = "Файл слишком большой (максимум 2 МБ)",
                                lang = lang
                            )
                        )
                    }
                    out.write(buffer, 0, read)
                }
                val text = out.toByteArray().toString(Charsets.UTF_8)
                if (text.isBlank()) {
                    error(
                        LocalizationCatalog.tr(
                            key = "model_file_err_empty",
                            defaultEn = "Selected file is empty",
                            legacyRu = "Выбранный файл пуст",
                            lang = lang
                        )
                    )
                }
                text
            }
        }
    }

    suspend fun writeJsonToUri(context: Context, uri: Uri, jsonText: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val lang = AppLanguageHolder.current
            runCatching {
                val stream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: context.contentResolver.openOutputStream(uri)
                    ?: error(
                        LocalizationCatalog.tr(
                            key = "model_file_err_cannot_write",
                            defaultEn = "Could not write file to the selected path",
                            legacyRu = "Не удалось записать файл по выбранному пути",
                            lang = lang
                        )
                    )
                stream.use { output ->
                    output.write(jsonText.toByteArray(Charsets.UTF_8))
                    output.flush()
                }
            }
        }

    fun launchShareJsonIntent(
        context: Context,
        file: File,
        characterName: String
    ): Result<Unit> = launchShareJsonFileIntent(
        context = context,
        file = file,
        displayTitle = characterName.ifBlank {
            LocalizationCatalog.tr(
                key = "model_share_default_char_title",
                defaultEn = "SWADE Character",
                legacyRu = "Персонаж SWADE"
            )
        },
        chooserTitle = LocalizationCatalog.tr(
            key = "model_share_char_chooser",
            defaultEn = "Share character JSON file",
            legacyRu = "Поделиться JSON-файлом персонажа"
        )
    )

    fun launchShareModuleJsonIntent(
        context: Context,
        file: File,
        moduleName: String
    ): Result<Unit> = launchShareJsonFileIntent(
        context = context,
        file = file,
        displayTitle = moduleName.ifBlank {
            LocalizationCatalog.tr(
                key = "model_share_default_mod_title",
                defaultEn = "SWADE Custom Race",
                legacyRu = "Пользовательская раса SWADE"
            )
        },
        chooserTitle = LocalizationCatalog.tr(
            key = "model_share_mod_chooser",
            defaultEn = "Share custom race module JSON",
            legacyRu = "Поделиться JSON-файлом расы"
        )
    )

    private fun launchShareJsonFileIntent(
        context: Context,
        file: File,
        displayTitle: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, "$displayTitle (SWADE JSON)")
            clipData = ClipData.newUri(context.contentResolver, displayTitle, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle)
        val activity = findActivity(context)
        if (activity != null) {
            activity.startActivity(chooser)
        } else {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }

    fun openExternalUrl(
        context: Context,
        url: String
    ): Result<Unit> = runCatching {
        val parsed = Uri.parse(url.trim())
        val scheme = parsed.scheme?.lowercase()
        require(scheme == "https" || scheme == "http") { "Unsupported URL scheme" }
        val intent = Intent(Intent.ACTION_VIEW, parsed)
        val activity = findActivity(context)
        if (activity != null) {
            activity.startActivity(intent)
        } else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}
