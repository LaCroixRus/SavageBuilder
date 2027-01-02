package com.savagebuilder.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

class EncodingAndLocalizationParityTest {

    private fun resolveProjectRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            if (File(dir, "app/src/main/res/values/strings.xml").exists()) return dir
            dir = dir.parentFile
        }
        return File(".").absoluteFile
    }

    @Test
    fun stringsAndSwadeAssets_areValidUtf8WithoutMojibake() {
        val root = resolveProjectRoot()
        val files = mutableListOf<File>()
        files += File(root, "app/src/main/res/values/strings.xml")
        files += File(root, "app/src/main/res/values/plurals.xml")
        File(root, "app/src/main/assets/swade")
            .listFiles { f -> f.isFile && f.extension == "json" }
            ?.let { files += it }

        val classicMojibake = Regex("""(?:Р[µ°ё±»іІ№]|С[Ђѓ‚…„†‡€‰љњћџ‘’“”•–—]|Ð[°±²³´µ¶·¸¹º»¼½¾¿]|Ñ[€‚ƒ„…†‡ˆ‰Š‹ŒŽ])""")
        val decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)

        for (file in files) {
            val bytes = file.readBytes()
            val text = try {
                decoder.decode(ByteBuffer.wrap(bytes)).toString()
            } catch (e: CharacterCodingException) {
                throw AssertionError("Invalid UTF-8 in ${file.name}: ${e.message}")
            }
            assertTrue("Replacement char U+FFFD found in ${file.name}", '\uFFFD' !in text)
            assertTrue(
                "Potential mojibake sequence found in ${file.name}",
                !classicMojibake.containsMatchIn(text)
            )
            assertTrue(
                "C1 control char found in ${file.name}",
                text.none { it.code in 0x80..0x9F }
            )
        }
    }

    @Test
    fun builtinRussianResourcesAreRemovedFromAndroidResAndLocaleConfig() {
        val root = resolveProjectRoot()
        val valuesRuDir = File(root, "app/src/main/res/values-ru")
        assertTrue("res/values-ru must be removed so Russian lives solely in localization_ru.json", !valuesRuDir.exists())

        val localeConfig = File(root, "app/src/main/res/xml/locale_config.xml").readText(Charsets.UTF_8)
        assertTrue("locale_config.xml must declare English", localeConfig.contains("""android:name="en""""))
        assertTrue("locale_config.xml must not declare Russian", !localeConfig.contains("""android:name="ru""""))
    }

    @Test
    fun modelStrings_allKeysExistInBuiltinRussianJson() {
        val root = resolveProjectRoot()
        val modelStringsSrc = File(root, "app/src/main/java/com/savagebuilder/app/data/ModelStrings.kt").readText()
        val ruJsonSrc = File(root, "app/src/main/assets/swade/localization_ru.json").readText()
        val keyRegex = Regex(""""(model_[a-z0-9_]+)"""")
        val modelKeys = keyRegex.findAll(modelStringsSrc).map { it.groupValues[1] }.toSet()
        val ruKeys = keyRegex.findAll(ruJsonSrc).map { it.groupValues[1] }.toSet()
        val missing = (modelKeys - ruKeys).sorted()
        assertEquals("ModelStrings keys missing from localization_ru.json: $missing", emptyList<String>(), missing)
    }

    @Test
    fun androidEnglishStringsAndPlurals_allKeysExistInBuiltinRussianJson() {
        val root = resolveProjectRoot()
        val enStringsXml = File(root, "app/src/main/res/values/strings.xml").readText(Charsets.UTF_8)
        val enPluralsXml = File(root, "app/src/main/res/values/plurals.xml").readText(Charsets.UTF_8)
        val ruJsonSrc = File(root, "app/src/main/assets/swade/localization_ru.json").readText(Charsets.UTF_8)

        val xmlStringRegex = Regex("""<string\s+name="([^"]+)"[^>]*>""")
        val xmlPluralRegex = Regex("""<plurals\s+name="([^"]+)"[^>]*>""")
        val jsonKeyRegex = Regex(""""([a-zA-Z0-9_]+)"\s*:""")

        val ruKeys = jsonKeyRegex.findAll(ruJsonSrc).map { it.groupValues[1] }.toSet()
        val enStringKeys = xmlStringRegex.findAll(enStringsXml)
            .map { it.groupValues[1] }
            .filter { it != "app_name" }
            .toSet()
        val enPluralKeys = xmlPluralRegex.findAll(enPluralsXml).map { it.groupValues[1] }.toSet()

        val missingStrings = (enStringKeys - ruKeys).sorted()
        val missingPlurals = (enPluralKeys - ruKeys).sorted()
        assertEquals("English strings missing in localization_ru.json: $missingStrings", emptyList<String>(), missingStrings)
        assertEquals("English plurals missing in localization_ru.json: $missingPlurals", emptyList<String>(), missingPlurals)
    }
}
