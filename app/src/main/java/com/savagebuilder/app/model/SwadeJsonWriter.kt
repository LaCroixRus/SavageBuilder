package com.savagebuilder.app.model

internal object SwadeJsonWriter {
    fun format(value: Any?, indent: Int = 0): String = when (value) {
        null -> "null"
        is Boolean -> if (value) "true" else "false"
        is Int, is Long -> value.toString()
        is Double -> {
            if (!value.isFinite()) "0"
            else if (value == value.toLong().toDouble()) value.toLong().toString()
            else value.toString()
        }
        is Float -> format(value.toDouble(), indent)
        is String -> quoteString(value)
        is Map<*, *> -> {
            if (value.isEmpty()) "{}"
            else buildString {
                append("{\n")
                val childIndent = "  ".repeat(indent + 1)
                val closeIndent = "  ".repeat(indent)
                val iter = value.entries.iterator()
                while (iter.hasNext()) {
                    val (k, v) = iter.next()
                    append(childIndent)
                        .append(quoteString(k.toString()))
                        .append(": ")
                        .append(format(v, indent + 1))
                    if (iter.hasNext()) append(",")
                    append("\n")
                }
                append(closeIndent).append("}")
            }
        }
        is List<*> -> {
            if (value.isEmpty()) "[]"
            else buildString {
                append("[\n")
                val childIndent = "  ".repeat(indent + 1)
                val closeIndent = "  ".repeat(indent)
                value.forEachIndexed { idx, item ->
                    append(childIndent).append(format(item, indent + 1))
                    if (idx < value.lastIndex) append(",")
                    append("\n")
                }
                append(closeIndent).append("]")
            }
        }
        else -> quoteString(value.toString())
    }

    fun quoteString(s: String): String = buildString(s.length + 2) {
        append('"')
        for (ch in s) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) {
                    append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }
}
