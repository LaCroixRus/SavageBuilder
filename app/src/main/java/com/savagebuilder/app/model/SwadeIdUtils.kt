package com.savagebuilder.app.model

object SwadeIdUtils {
    private val SAFE_SLUG_REGEX = Regex("[^a-z0-9_]+")

    fun transliterateCyrillicToAscii(raw: String): String = buildString(raw.length) {
        raw.forEach { ch ->
            append(
                when (ch.lowercaseChar()) {
                    'а' -> "a"
                    'б' -> "b"
                    'в' -> "v"
                    'г' -> "g"
                    'д' -> "d"
                    'е', 'ё' -> "e"
                    'ж' -> "zh"
                    'з' -> "z"
                    'и', 'й' -> "i"
                    'к' -> "k"
                    'л' -> "l"
                    'м' -> "m"
                    'н' -> "n"
                    'о' -> "o"
                    'п' -> "p"
                    'р' -> "r"
                    'с' -> "s"
                    'т' -> "t"
                    'у' -> "u"
                    'ф' -> "f"
                    'х' -> "h"
                    'ц' -> "ts"
                    'ч' -> "ch"
                    'ш' -> "sh"
                    'щ' -> "sch"
                    'ъ', 'ь' -> ""
                    'ы' -> "y"
                    'э' -> "e"
                    'ю' -> "yu"
                    'я' -> "ya"
                    else -> {
                        append(ch)
                        ""
                    }
                }
            )
        }
    }

    fun buildSafeAsciiSlug(
        raw: String,
        maxLength: Int = 28,
        fallbackPrefix: String = "item"
    ): String {
        return transliterateCyrillicToAscii(raw)
            .trim()
            .lowercase()
            .replace(SAFE_SLUG_REGEX, "_")
            .trim('_')
            .take(maxLength)
            .ifBlank { "${fallbackPrefix}_${System.currentTimeMillis() % 100_000}" }
    }
}
