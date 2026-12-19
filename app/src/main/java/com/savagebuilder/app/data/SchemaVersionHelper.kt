package com.savagebuilder.app.data

import org.json.JSONObject

enum class JsonSchemaKind(
    val key: String,
    val labelEn: String,
    val labelRu: String
) {
    CHARACTER("character", "character", "персонажа"),
    RULE_MODULE("rule_module", "rule module", "модуля правил"),
    LOCALIZATION("localization", "localization package", "пакета локализации"),
    FOLDERS("folders", "folders", "папок");

    fun label(lang: AppLanguage): String =
        LocalizationCatalog.tr("model_schema_kind_$key", labelEn, labelRu, lang)
}

data class SchemaCheckResult(
    val originalVersion: Int,
    val effectiveVersion: Int,
    val warnings: List<String> = emptyList()
)

object SchemaVersionHelper {
    const val LEGACY_DEFAULT_VERSION = 1

    fun checkAndMigrate(
        root: JSONObject,
        kind: JsonSchemaKind,
        currentVersion: Int,
        lang: AppLanguage = AppLanguageHolder.current,
        migrations: Map<Int, (JSONObject) -> Unit> = emptyMap()
    ): SchemaCheckResult {
        val warnings = mutableListOf<String>()
        val originalVersion = readVersionFromJsonObject(root, warnings, lang)
        var version = originalVersion

        if (version < currentVersion) {
            while (version < currentVersion) {
                migrations[version]?.invoke(root)
                version++
            }
        } else if (originalVersion > currentVersion) {
            warnings += buildNewerVersionWarning(kind, originalVersion, currentVersion, lang)
        }

        return SchemaCheckResult(
            originalVersion = originalVersion,
            effectiveVersion = version,
            warnings = warnings
        )
    }

    fun checkAndMigrateMap(
        root: Map<String, Any?>,
        kind: JsonSchemaKind,
        currentVersion: Int,
        lang: AppLanguage = AppLanguageHolder.current,
        migrations: Map<Int, (MutableMap<String, Any?>) -> Unit> = emptyMap()
    ): Pair<Map<String, Any?>, SchemaCheckResult> {
        val warnings = mutableListOf<String>()
        val originalVersion = readVersionFromMap(root, warnings, lang)
        var workingRoot = root
        var version = originalVersion

        if (version < currentVersion) {
            val mutable = root.toMutableMap()
            var mutated = false
            while (version < currentVersion) {
                val step = migrations[version]
                if (step != null) {
                    step(mutable)
                    mutated = true
                }
                version++
            }
            if (mutated) {
                workingRoot = mutable
            }
        } else if (originalVersion > currentVersion) {
            warnings += buildNewerVersionWarning(kind, originalVersion, currentVersion, lang)
        }

        return workingRoot to SchemaCheckResult(
            originalVersion = originalVersion,
            effectiveVersion = version,
            warnings = warnings
        )
    }

    private fun readVersionFromJsonObject(
        root: JSONObject,
        warnings: MutableList<String>,
        lang: AppLanguage
    ): Int {
        if (!root.has("schemaVersion") || root.isNull("schemaVersion")) {
            return LEGACY_DEFAULT_VERSION
        }
        val raw = root.opt("schemaVersion")
        val parsed = when (raw) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull()
            else -> null
        }
        return if (parsed == null || parsed < LEGACY_DEFAULT_VERSION) {
            warnings += buildInvalidVersionWarning(lang)
            LEGACY_DEFAULT_VERSION
        } else {
            parsed
        }
    }

    private fun readVersionFromMap(
        root: Map<String, Any?>,
        warnings: MutableList<String>,
        lang: AppLanguage
    ): Int {
        if (!root.containsKey("schemaVersion") || root["schemaVersion"] == null) {
            return LEGACY_DEFAULT_VERSION
        }
        val raw = root["schemaVersion"]
        val parsed = when (raw) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull()
            else -> null
        }
        return if (parsed == null || parsed < LEGACY_DEFAULT_VERSION) {
            warnings += buildInvalidVersionWarning(lang)
            LEGACY_DEFAULT_VERSION
        } else {
            parsed
        }
    }

    private fun buildNewerVersionWarning(
        kind: JsonSchemaKind,
        fileVersion: Int,
        supportedVersion: Int,
        lang: AppLanguage
    ): String = LocalizationCatalog.tr(
        key = "model_schema_newer_warning",
        defaultEn = "This %1\$s file uses a newer format (v%2\$d, app supports v%3\$d). It was imported, but some new fields may be ignored.",
        legacyRu = "Файл %1\$s использует более новую версию формата (v%2\$d, приложение поддерживает v%3\$d). Импорт выполнен, но часть новых полей могла быть проигнорирована.",
        lang = lang,
        kind.label(lang),
        fileVersion,
        supportedVersion
    )

    private fun buildInvalidVersionWarning(lang: AppLanguage): String = LocalizationCatalog.tr(
        key = "model_schema_invalid_warning",
        defaultEn = "Invalid schemaVersion field detected; treated as format v1.",
        legacyRu = "Обнаружено некорректное поле schemaVersion; файл прочитан как формат v1.",
        lang = lang
    )
}
