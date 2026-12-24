package com.savagebuilder.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExternalDataFolderSyncEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun pushAllAndPullAll_restoreCharactersPortraitsFoldersAndModulesAfterReinstall() {
        val localOld = tempFolder.newFolder("local_old")
        val localNew = tempFolder.newFolder("local_new")
        val external = InMemoryTreeAdapter("SavageBuilder")

        File(localOld, "characters").mkdirs()
        File(localOld, "characters/hero_1.json").writeText("""{"id":"hero_1","name":"Ragnar","updatedAt":1000}""")
        File(localOld, "portraits").mkdirs()
        File(localOld, "portraits/hero_1_cropped.jpg").writeBytes(byteArrayOf(1, 2, 3))
        File(localOld, "custom_modules").mkdirs()
        File(localOld, "custom_modules/mod_a.json").writeText("""{"metadata":{"id":"mod_a","importedAt":2000}}""")
        File(localOld, "folders.json").writeText("""[{"id":"f1","name":"Campaign","createdAt":500,"updatedAt":500}]""")

        val pushReport = ExternalDataFolderSyncEngine.pushAll(localOld, external)
        assertEquals(0, pushReport.errors)
        assertEquals(4, pushReport.uploaded)

        val inspection = ExternalDataFolderSyncEngine.inspect(localNew, external)
        assertEquals(0, inspection.localCharCount)
        assertEquals(1, inspection.externalCharCount)
        assertEquals(0, inspection.localModuleCount)
        assertEquals(1, inspection.externalModuleCount)
        assertFalse(inspection.hasConflict)

        val pullReport = ExternalDataFolderSyncEngine.pullAll(localNew, external)
        assertEquals(0, pullReport.errors)
        assertEquals(4, pullReport.downloaded)
        assertTrue(pullReport.charactersChanged)
        assertTrue(pullReport.modulesChanged)
        assertTrue(File(localNew, "characters/hero_1.json").readText().contains("Ragnar"))
        assertTrue(File(localNew, "portraits/hero_1_cropped.jpg").readBytes().contentEquals(byteArrayOf(1, 2, 3)))
        assertTrue(File(localNew, "custom_modules/mod_a.json").isFile)
        assertTrue(File(localNew, "folders.json").isFile)
    }

    @Test
    fun mergeNewest_keepsNewerCharacterVersionsAndUnionsFolders() {
        val local = tempFolder.newFolder("local_merge")
        val external = InMemoryTreeAdapter("SavageBuilder")

        File(local, "characters").mkdirs()
        File(local, "characters/shared.json").writeText("""{"id":"shared","name":"LocalNewer","updatedAt":5000}""")
        File(local, "characters/other.json").writeText("""{"id":"other","name":"LocalOlder","updatedAt":1000}""")
        File(local, "characters/only_local.json").writeText("""{"id":"only_local","name":"LocalOnly","updatedAt":1500}""")
        val localFolderJson = FolderJsonSerializer.toJson(
            listOf(
                com.savagebuilder.app.model.CharacterFolder(
                    id = "f_local",
                    name = "Local",
                    createdAt = 100L,
                    updatedAt = 100L
                )
            )
        )
        File(local, "folders.json").writeText(localFolderJson)

        val extChars = external.ensureSubdir(ExternalDataFolderSyncEngine.EXT_CHARACTERS_DIR)!!
        extChars.writeBytes(
            "shared.json",
            "application/json",
            """{"id":"shared","name":"ExtOlder","updatedAt":2000}""".toByteArray()
        )
        extChars.writeBytes(
            "other.json",
            "application/json",
            """{"id":"other","name":"ExtNewer","updatedAt":9000}""".toByteArray()
        )
        extChars.writeBytes(
            "only_ext.json",
            "application/json",
            """{"id":"only_ext","name":"ExtOnly","updatedAt":3000}""".toByteArray()
        )
        val extFolderJson = FolderJsonSerializer.toJson(
            listOf(
                com.savagebuilder.app.model.CharacterFolder(
                    id = "f_ext",
                    name = "External",
                    createdAt = 200L,
                    updatedAt = 200L
                )
            )
        )
        external.writeBytes(
            "folders.json",
            "application/json",
            extFolderJson.toByteArray(Charsets.UTF_8)
        )

        val inspection = ExternalDataFolderSyncEngine.inspect(local, external)
        assertTrue(inspection.hasConflict)

        val report = ExternalDataFolderSyncEngine.mergeNewest(local, external)
        assertEquals(0, report.errors)
        assertTrue(report.charactersChanged)

        // Newer local wins and gets uploaded under human-readable name
        assertTrue(extChars.readBytes("LocalNewer.json")!!.toString(Charsets.UTF_8).contains("LocalNewer"))
        assertNull(extChars.readBytes("shared.json"))
        // Newer external wins, gets downloaded to local, and migrates external name
        assertTrue(File(local, "characters/other.json").readText().contains("ExtNewer"))
        assertNotNull(extChars.readBytes("ExtNewer.json"))
        assertNull(extChars.readBytes("other.json"))
        // Unique files exist on both sides
        assertNotNull(extChars.readBytes("LocalOnly.json"))
        assertTrue(File(local, "characters/only_ext.json").isFile)
        assertNotNull(extChars.readBytes("ExtOnly.json"))
        // Folders unioned
        val mergedFolders = File(local, "folders.json").readText()
        assertTrue(mergedFolders.contains("f_local") && mergedFolders.contains("f_ext"))
    }

    @Test
    fun pushAndDeleteRelativeFile_mapsCustomModulesDirToExternalModulesDir() {
        val local = tempFolder.newFolder("local_rel")
        val external = InMemoryTreeAdapter("SavageBuilder")

        val modFile = File(local, "custom_modules/race_1.json").apply {
            parentFile?.mkdirs()
            writeText("""{"metadata":{"id":"race_1"}}""")
        }
        assertTrue(ExternalDataFolderSyncEngine.pushRelativeFile(local, external, "custom_modules/race_1.json"))
        val extModules = external.findSubdir("modules")
        assertNotNull(extModules)
        assertNotNull(extModules?.readBytes("race_1.json"))

        modFile.delete()
        assertTrue(ExternalDataFolderSyncEngine.deleteRelativeFile(external, "custom_modules/race_1.json"))
        assertNull(extModules?.readBytes("race_1.json"))
    }

    @Test
    fun saveVerifiedUpdateApkToAdapter_writesNewApkAndReplacesOldApksOnly() {
        val external = InMemoryTreeAdapter("SavageBuilder")
        val updatesDir = external.ensureSubdir(ExternalDataFolderManager.UPDATES_SUBDIR)
        updatesDir.writeBytes("SavageBuilderDebug.v.1.0.7.apk", "application/vnd.android.package-archive", byteArrayOf(1, 2))
        updatesDir.writeBytes("notes.txt", "text/plain", "keep me".toByteArray(Charsets.UTF_8))

        val sourceApk = tempFolder.newFile("SavageBuilder.v.1.0.8.apk").apply {
            writeBytes(byteArrayOf(9, 8, 7, 6))
        }

        val result = ExternalDataFolderManager.saveVerifiedUpdateApkToAdapter(
            sourceApk = sourceApk,
            assetName = "SavageBuilder.v.1.0.8.apk",
            rootAdapter = external
        )

        assertTrue(result.isSuccess)
        assertEquals("SavageBuilder.v.1.0.8.apk", result.getOrNull())
        assertTrue(updatesDir.readBytes("SavageBuilder.v.1.0.8.apk")?.contentEquals(byteArrayOf(9, 8, 7, 6)) == true)
        assertNull(updatesDir.readBytes("SavageBuilderDebug.v.1.0.7.apk"))
        assertNotNull(updatesDir.readBytes("notes.txt"))
    }

    @Test
    fun saveVerifiedUpdateApkToAdapter_keepsOldApkWhenWriteFails() {
        val external = InMemoryTreeAdapter("SavageBuilder")
        val updatesDir = external.ensureSubdir(ExternalDataFolderManager.UPDATES_SUBDIR)
        updatesDir.writeBytes("SavageBuilderDebug.v.1.0.7.apk", "application/vnd.android.package-archive", byteArrayOf(1, 2, 3))
        updatesDir.failWrites = true

        val sourceApk = tempFolder.newFile("SavageBuilder.v.1.0.8.apk").apply {
            writeBytes(byteArrayOf(4, 5, 6))
        }

        val result = ExternalDataFolderManager.saveVerifiedUpdateApkToAdapter(
            sourceApk = sourceApk,
            assetName = "SavageBuilder.v.1.0.8.apk",
            rootAdapter = external
        )

        assertTrue(result.isFailure)
        assertTrue(updatesDir.readBytes("SavageBuilderDebug.v.1.0.7.apk")?.contentEquals(byteArrayOf(1, 2, 3)) == true)
        assertNull(updatesDir.readBytes("SavageBuilder.v.1.0.8.apk"))
    }

    @Test
    fun mergeNewest_countsReadErrorsWhenExistingExternalFileCannotBeRead() {
        val local = tempFolder.newFolder("local_read_err")
        val external = InMemoryTreeAdapter("SavageBuilder")
        File(local, "characters").mkdirs()
        File(local, "characters/hero.json").writeText("""{"id":"hero","name":"Local","updatedAt":1000}""")
        val extChars = external.ensureSubdir(ExternalDataFolderSyncEngine.EXT_CHARACTERS_DIR)
        extChars.writeBytes("hero.json", "application/json", """{"id":"hero","name":"Ext","updatedAt":2000}""".toByteArray())
        extChars.failReadNames.add("hero.json")

        val report = ExternalDataFolderSyncEngine.mergeNewest(local, external)
        assertEquals(1, report.errors)
        assertFalse(report.charactersChanged)
    }

    @Test
    fun pushAllAndPullAll_preservesCyrillicAndOriginalCaseNamesInExternalFolder() {
        val localOld = tempFolder.newFolder("local_ru_old")
        val localNew = tempFolder.newFolder("local_ru_new")
        val external = InMemoryTreeAdapter("SavageBuilder")

        File(localOld, "characters").mkdirs()
        File(localOld, "characters/9a1eb83d-8e98-44b7-ad55-0e01e6526540.json").writeText(
            """{"id":"9a1eb83d-8e98-44b7-ad55-0e01e6526540","name":"Артём Волков","updatedAt":1000}"""
        )
        File(localOld, "custom_modules").mkdirs()
        File(localOld, "custom_modules/mod_ru.json").writeText(
            """{"module":{"id":"mod_ru","name":"Русский модуль","importedAt":2000}}"""
        )
        File(localOld, "custom_modules/mod_en.json").writeText(
            """{"module":{"id":"mod_en","name":"Deadlands: Weird West","importedAt":2100}}"""
        )
        File(localOld, "custom_modules/manifest.json").writeText("""[{"id":"mod_ru"}]""")

        val pushReport = ExternalDataFolderSyncEngine.pushAll(localOld, external)
        assertEquals(0, pushReport.errors)

        val extChars = external.findSubdir(ExternalDataFolderSyncEngine.EXT_CHARACTERS_DIR)!!
        assertNotNull(extChars.readBytes("Артём Волков.json"))
        assertNull(extChars.readBytes("9a1eb83d-8e98-44b7-ad55-0e01e6526540.json"))

        val extMods = external.findSubdir(ExternalDataFolderSyncEngine.EXT_MODULES_DIR)!!
        assertNotNull(extMods.readBytes("Русский модуль.json"))
        assertNotNull(extMods.readBytes("Deadlands Weird West.json"))
        assertNotNull(extMods.readBytes("manifest.json"))

        val pullReport = ExternalDataFolderSyncEngine.pullAll(localNew, external)
        assertEquals(0, pullReport.errors)
        assertTrue(File(localNew, "characters/9a1eb83d-8e98-44b7-ad55-0e01e6526540.json").readText().contains("Артём Волков"))
        assertTrue(File(localNew, "custom_modules/mod_ru.json").readText().contains("Русский модуль"))
        assertTrue(File(localNew, "custom_modules/mod_en.json").readText().contains("Deadlands: Weird West"))
        assertTrue(File(localNew, "custom_modules/manifest.json").isFile)
    }

    @Test
    fun pushAll_disambiguatesDuplicateNamesCaseInsensitively() {
        val localOld = tempFolder.newFolder("local_dup_old")
        val localNew = tempFolder.newFolder("local_dup_new")
        val external = InMemoryTreeAdapter("SavageBuilder")

        File(localOld, "characters").mkdirs()
        File(localOld, "characters/9a1eb83d-aaaa.json").writeText(
            """{"id":"9a1eb83d-aaaa","name":"Новый герой","updatedAt":1000}"""
        )
        File(localOld, "characters/4f2c11ab-bbbb.json").writeText(
            """{"id":"4f2c11ab-bbbb","name":"новый герой","updatedAt":2000}"""
        )

        val pushReport = ExternalDataFolderSyncEngine.pushAll(localOld, external)
        assertEquals(0, pushReport.errors)

        val extChars = external.findSubdir(ExternalDataFolderSyncEngine.EXT_CHARACTERS_DIR)!!
        val names = extChars.listEntries().map { it.name }.sorted()
        assertEquals(listOf("Новый герой (9a1eb8).json", "новый герой (4f2c11).json").sorted(), names)

        val pullReport = ExternalDataFolderSyncEngine.pullAll(localNew, external)
        assertEquals(0, pullReport.errors)
        assertTrue(File(localNew, "characters/9a1eb83d-aaaa.json").isFile)
        assertTrue(File(localNew, "characters/4f2c11ab-bbbb.json").isFile)
    }

    @Test
    fun pushAndDeleteRelativeFile_handlesRenameAndDeletesObsoleteExternalCopy() {
        val local = tempFolder.newFolder("local_rename")
        val external = InMemoryTreeAdapter("SavageBuilder")
        val charFile = File(local, "characters/9a1eb83d-8e98-44b7-ad55-0e01e6526540.json").apply {
            parentFile?.mkdirs()
            writeText("""{"id":"9a1eb83d-8e98-44b7-ad55-0e01e6526540","name":"Артём","updatedAt":1000}""")
        }

        assertTrue(ExternalDataFolderSyncEngine.pushRelativeFile(local, external, "characters/9a1eb83d-8e98-44b7-ad55-0e01e6526540.json"))
        val extChars = external.findSubdir(ExternalDataFolderSyncEngine.EXT_CHARACTERS_DIR)!!
        assertNotNull(extChars.readBytes("Артём.json"))

        charFile.writeText("""{"id":"9a1eb83d-8e98-44b7-ad55-0e01e6526540","name":"Артём Старший","updatedAt":2000}""")
        assertTrue(ExternalDataFolderSyncEngine.pushRelativeFile(local, external, "characters/9a1eb83d-8e98-44b7-ad55-0e01e6526540.json"))
        assertNull(extChars.readBytes("Артём.json"))
        assertNotNull(extChars.readBytes("Артём Старший.json"))

        charFile.delete()
        assertTrue(ExternalDataFolderSyncEngine.deleteRelativeFile(external, "characters/9a1eb83d-8e98-44b7-ad55-0e01e6526540.json"))
        assertNull(extChars.readBytes("Артём Старший.json"))
    }

    @Test
    fun mergeNewest_migratesLegacyUuidFileAndUsesModuleHeaderTimestamp() {
        val local = tempFolder.newFolder("local_migrate")
        val external = InMemoryTreeAdapter("SavageBuilder")

        File(local, "custom_modules").mkdirs()
        File(local, "custom_modules/m1.json").writeText(
            """{"module":{"id":"m1","name":"Земли","importedAt":2000}}"""
        )

        val extChars = external.ensureSubdir(ExternalDataFolderSyncEngine.EXT_CHARACTERS_DIR)!!
        extChars.writeBytes(
            "9a1eb83d-8e98-44b7-ad55-0e01e6526540.json",
            "application/json",
            """{"id":"9a1eb83d-8e98-44b7-ad55-0e01e6526540","name":"Артём","updatedAt":5000}""".toByteArray()
        )
        val extMods = external.ensureSubdir(ExternalDataFolderSyncEngine.EXT_MODULES_DIR)!!
        extMods.writeBytes(
            "m1.json",
            "application/json",
            """{"module":{"id":"m1","name":"Земли Мёртвых","importedAt":9000}}""".toByteArray()
        )

        val report = ExternalDataFolderSyncEngine.mergeNewest(local, external)
        assertEquals(0, report.errors)
        assertTrue(report.charactersChanged)
        assertTrue(report.modulesChanged)
        assertNull(extChars.readBytes("9a1eb83d-8e98-44b7-ad55-0e01e6526540.json"))
        assertNotNull(extChars.readBytes("Артём.json"))
        assertTrue(File(local, "custom_modules/m1.json").readText().contains("Земли Мёртвых"))
        assertNotNull(extMods.readBytes("Земли Мёртвых.json"))
        assertNull(extMods.readBytes("m1.json"))
    }

    @Test
    fun pullAll_replaceLocalExtras_doesNotDeleteLocalFilesWhenExternalReadFails() {
        val local = tempFolder.newFolder("local_pull_safe")
        val external = InMemoryTreeAdapter("SavageBuilder")

        File(local, "characters").mkdirs()
        val keepLocal = File(local, "characters/local_keep.json").apply {
            writeText("""{"id":"local_keep","name":"Keep","updatedAt":1000}""")
        }
        val extChars = external.ensureSubdir(ExternalDataFolderSyncEngine.EXT_CHARACTERS_DIR)!!
        extChars.writeBytes("broken.json", "application/json", """{"id":"broken","name":"Broken","updatedAt":2000}""".toByteArray())
        extChars.failReadNames.add("broken.json")

        val report = ExternalDataFolderSyncEngine.pullAll(local, external, replaceLocalExtras = true)
        assertEquals(1, report.errors)
        assertEquals(0, report.deleted)
        assertTrue(keepLocal.isFile)
    }

    private class InMemoryTreeAdapter(private val displayName: String) : DataFolderTreeAdapter {
        private val subdirs = linkedMapOf<String, InMemoryTreeAdapter>()
        private val files = linkedMapOf<String, Pair<ByteArray, Long>>()
        private var clock = 1L
        var failWrites = false
        val failReadNames = mutableSetOf<String>()

        override fun isAccessible(): Boolean = true
        override fun getDisplayName(): String = displayName

        override fun listEntries(): List<DataFolderEntry> {
            val dirEntries = subdirs.keys.map { DataFolderEntry(it, true, 0L, 0L) }
            val fileEntries = files.map { (name, pair) ->
                DataFolderEntry(name, false, pair.second, pair.first.size.toLong())
            }
            return dirEntries + fileEntries
        }

        override fun ensureSubdir(name: String): InMemoryTreeAdapter =
            subdirs.getOrPut(name) { InMemoryTreeAdapter(name) }

        override fun findSubdir(name: String): DataFolderTreeAdapter? = subdirs[name]

        override fun readBytes(name: String): ByteArray? =
            if (name in failReadNames) null else files[name]?.first?.copyOf()

        override fun writeBytes(name: String, mimeType: String, bytes: ByteArray): Boolean {
            if (failWrites) return false
            files[name] = bytes.copyOf() to (++clock * 1000L)
            return true
        }

        override fun writeFromFile(name: String, mimeType: String, sourceFile: File): Boolean {
            if (failWrites) return false
            return writeBytes(name, mimeType, sourceFile.readBytes())
        }

        override fun deleteEntry(name: String): Boolean {
            return files.remove(name) != null || subdirs.remove(name) != null
        }
    }
}
