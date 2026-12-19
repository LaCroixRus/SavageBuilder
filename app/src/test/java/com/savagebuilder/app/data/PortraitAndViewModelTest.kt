package com.savagebuilder.app.data

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import com.savagebuilder.app.model.SwadeCharacter
import com.savagebuilder.app.ui.components.PortraitImageProcessor
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import com.savagebuilder.app.viewmodel.UiEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class PortraitAndViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempRoot: File
    private lateinit var charsDir: File
    private lateinit var shareDir: File
    private lateinit var portraitsDir: File
    private lateinit var repository: CharacterRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        tempRoot = Files.createTempDirectory("portrait_vm_test").toFile()
        charsDir = File(tempRoot, "characters")
        shareDir = File(tempRoot, "shared")
        portraitsDir = File(tempRoot, "portraits")
        repository = CharacterRepository(charsDir, shareDir, portraitsDir)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        tempRoot.deleteRecursively()
    }

    private fun sampleJpegBytes(color: Int = Color.rgb(160, 70, 40)): ByteArray {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(color)
        return ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.toByteArray()
        }
    }

    @Test
    fun `PortraitStorage writes, resolves, copies, encodes base64, and deletes files`() {
        val storage = PortraitStorage(portraitsDir)
        val cropped = sampleJpegBytes(Color.RED)
        val full = sampleJpegBytes(Color.BLUE)

        val (croppedPath, fullPath) = storage.savePortraits("hero-1", cropped, full)
        assertTrue(File(croppedPath).exists())
        assertTrue(File(fullPath).exists())
        assertEquals(croppedPath, storage.resolveExistingFile(croppedPath)?.absolutePath)

        val b64 = storage.readPortraitAsBase64(croppedPath)
        assertNotNull(b64)
        assertNotNull(PortraitImageProcessor.decodeBase64Bitmap(b64))

        val (copyCropped, copyFull) = storage.copyPortraits(croppedPath, fullPath, "hero-2")
        assertNotNull(copyCropped)
        assertNotNull(copyFull)
        assertNotEquals(croppedPath, copyCropped)
        assertTrue(File(copyCropped!!).exists())

        storage.deletePortraits("hero-1")
        assertFalse(File(croppedPath).exists())
        assertFalse(File(fullPath).exists())
        assertTrue(File(copyCropped).exists())
    }

    @Test
    fun `legacy JSON with embedded base64 portraits migrates to JPEG files on load and re-embeds on export`() {
        runBlocking {
            charsDir.mkdirs()
            val croppedBytes = sampleJpegBytes(Color.GREEN)
            val fullBytes = sampleJpegBytes(Color.YELLOW)
            val croppedB64 = Base64.encodeToString(croppedBytes, Base64.NO_WRAP)
            val fullB64 = Base64.encodeToString(fullBytes, Base64.NO_WRAP)

            val legacyId = "legacy-hero-1"
            val legacyChar = SwadeCharacter(
                id = legacyId,
                name = "Ветеран",
                isFinalized = true,
                portraitCroppedBase64 = croppedB64,
                portraitFullBase64 = fullB64
            )
            File(charsDir, "$legacyId.json").writeText(
                CharacterJsonSerializer.toJson(legacyChar, includePortraitBase64 = true),
                Charsets.UTF_8
            )

            // Auto-migration happens when repository loads character from disk
            val migrated = repository.getCharacter(legacyId).getOrThrow()
            assertNotNull(migrated)
            assertNotNull(migrated!!.portraitCroppedPath)
            assertNotNull(migrated.portraitFullPath)
            assertNull(migrated.portraitCroppedBase64)
            assertNull(migrated.portraitFullBase64)
            assertTrue(File(migrated.portraitCroppedPath!!).exists())
            assertTrue(File(migrated.portraitFullPath!!).exists())

            // Rewritten disk JSON must no longer contain heavy Base64 blobs
            val diskJson = File(charsDir, "$legacyId.json").readText(Charsets.UTF_8)
            assertFalse(diskJson.contains("portraitCroppedBase64"))
            assertFalse(diskJson.contains("portraitFullBase64"))

            // Export embeds Base64 back for portability without altering local storage
            val exportedJson = repository.exportToJson(migrated)
            assertTrue(exportedJson.contains("portraitCroppedBase64"))
            assertTrue(exportedJson.contains("portraitFullBase64"))

            // Share file also contains portable Base64 portraits
            val shareFile = repository.prepareShareFile(migrated).getOrThrow()
            val sharedChar = CharacterJsonSerializer.fromJson(shareFile.readText(Charsets.UTF_8)).getOrThrow()
            assertNotNull(sharedChar.portraitCroppedBase64)
            assertNotNull(sharedChar.portraitFullBase64)

            // Importing portable JSON creates new character with its own portrait files
            val imported = repository.importFromJson(exportedJson).getOrThrow()
            assertNotEquals(legacyId, imported.id)
            assertNotNull(imported.portraitCroppedPath)
            assertNotEquals(migrated.portraitCroppedPath, imported.portraitCroppedPath)
            assertTrue(File(imported.portraitCroppedPath!!).exists())

            // Deleting original removes only original's portrait files, keeping imported copy intact
            repository.deleteCharacter(legacyId).getOrThrow()
            assertFalse(File(migrated.portraitCroppedPath!!).exists())
            assertTrue(File(imported.portraitCroppedPath!!).exists())
        }
    }

    @Test
    fun `CharacterSheetViewModel debounces notes updates and flushes pending notes on tracker update`() = runTest {
        val charId = repository.createCharacter(
            SwadeCharacter(name = "Летописец", isFinalized = true, notes = "Начало")
        ).getOrThrow()

        val vm = CharacterSheetViewModel(repository, charId)
        vm.uiState.first { !it.isLoading }

        // Rapid notes edits update state immediately
        vm.updateNotes("Заметка 1")
        vm.updateNotes("Заметка 2")
        vm.updateNotes("Финальная заметка")
        assertEquals("Финальная заметка", vm.uiState.value.character.notes)

        // Advance past 450ms debounce window and wait for Dispatchers.IO flush
        testScheduler.advanceTimeBy(600)
        testScheduler.runCurrent()
        withContext(Dispatchers.Default) {
            withTimeout(3_000) {
                repository.observeCharacters().first { list ->
                    list.firstOrNull { it.id == charId }?.notes == "Финальная заметка"
                }
            }
        }
        val afterDebounce = repository.getCharacter(charId).getOrThrow()!!
        assertEquals("Финальная заметка", afterDebounce.notes)

        // Updating tracker while a new notes debounce is pending flushes latest notes immediately
        vm.updateNotes("Заметка перед уроном")
        vm.updateTracker(wounds = 1L)
        testScheduler.runCurrent()
        withContext(Dispatchers.Default) {
            withTimeout(3_000) {
                repository.observeCharacters().first { list ->
                    val saved = list.firstOrNull { it.id == charId }
                    saved?.notes == "Заметка перед уроном" && saved.wounds == 1L
                }
            }
        }
        val afterImmediateFlush = repository.getCharacter(charId).getOrThrow()!!
        assertEquals("Заметка перед уроном", afterImmediateFlush.notes)
        assertEquals(1L, afterImmediateFlush.wounds)
    }

    @Test
    fun `CharacterSheetViewModel updatePortrait, removePortrait, and one-shot uiEvents behave cleanly`() = runTest {
        val charId = repository.createCharacter(
            SwadeCharacter(name = "Портретист", isFinalized = true)
        ).getOrThrow()

        val vm = CharacterSheetViewModel(repository, charId)
        vm.uiState.first { !it.isLoading }

        val collected = mutableListOf<UiEvent>()
        val collectorJob = launch {
            vm.uiEvents.collect { collected.add(it) }
        }

        // Trigger one-shot error event (empty container name)
        vm.addCustomContainer("   ")
        testScheduler.runCurrent()
        assertEquals(1, collected.size)
        assertTrue((collected.first() as UiEvent.ShowMessage).isError)

        // Upload and remove portrait bytes
        vm.updatePortrait(sampleJpegBytes(Color.CYAN), sampleJpegBytes(Color.MAGENTA))
        withContext(Dispatchers.Default) {
            withTimeout(3_000) {
                while (vm.uiState.value.character.portraitCroppedPath == null) {
                    delay(20)
                }
            }
        }
        val withPortrait = vm.uiState.value.character
        assertNotNull(withPortrait.portraitCroppedPath)
        assertNotNull(withPortrait.portraitFullPath)
        assertTrue(File(withPortrait.portraitCroppedPath!!).exists())

        vm.removePortrait()
        withContext(Dispatchers.Default) {
            withTimeout(3_000) {
                while (vm.uiState.value.character.portraitCroppedPath != null) {
                    delay(20)
                }
            }
        }
        val withoutPortrait = vm.uiState.value.character
        assertNull(withoutPortrait.portraitCroppedPath)
        assertNull(withoutPortrait.portraitFullPath)
        assertFalse(File(withPortrait.portraitCroppedPath!!).exists())

        collectorJob.cancel()

        // A subsequent collector does NOT replay already-consumed one-shot events
        val replayCheck = mutableListOf<UiEvent>()
        val secondJob = launch {
            vm.uiEvents.collect { replayCheck.add(it) }
        }
        testScheduler.runCurrent()
        assertTrue(replayCheck.isEmpty())
        secondJob.cancel()
    }

    private fun createStoredSheetVm(
        store: androidx.lifecycle.ViewModelStore,
        charId: String
    ): CharacterSheetViewModel = androidx.lifecycle.ViewModelProvider(
        store,
        object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
                CharacterSheetViewModel(repository, charId) as T
        }
    )[CharacterSheetViewModel::class.java]

    @Test
    fun `CharacterSheetViewModel onCleared flushes pending notes and queued non-notes saves`() = runTest {
        val charId = repository.createCharacter(
            SwadeCharacter(name = "Хранитель", isFinalized = true, notes = "Исходная", purseMoney = 100L)
        ).getOrThrow()

        // 1. Pending debounced notes job is flushed on onCleared()
        val notesStore = androidx.lifecycle.ViewModelStore()
        val vmNotes = createStoredSheetVm(notesStore, charId)
        vmNotes.uiState.first { !it.isLoading }
        vmNotes.updateNotes("Срочная заметка перед выходом")
        notesStore.clear()

        withContext(Dispatchers.Default) {
            withTimeout(3_000) {
                repository.observeCharacters().first { list ->
                    list.firstOrNull { it.id == charId }?.notes == "Срочная заметка перед выходом"
                }
            }
        }
        assertEquals("Срочная заметка перед выходом", repository.getCharacter(charId).getOrThrow()?.notes)

        // 2. Queued non-notes mutation (lastPersistJob active) is also flushed on onCleared()
        val queuedStore = androidx.lifecycle.ViewModelStore()
        val vmQueued = createStoredSheetVm(queuedStore, charId)
        vmQueued.uiState.first { !it.isLoading }

        val stdDispatcher = kotlinx.coroutines.test.StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(stdDispatcher)
        try {
            // Queue a non-notes mutation on Main dispatcher without advancing scheduler yet
            vmQueued.addPurseMoney(250L)
            assertEquals(350L, vmQueued.uiState.value.character.purseMoney)

            // ViewModelStore.clear() triggers onCleared(), cancels queued lastPersistJob, and flushes via flushCharacterAsync
            queuedStore.clear()

            withContext(Dispatchers.Default) {
                withTimeout(3_000) {
                    repository.observeCharacters().first { list ->
                        list.firstOrNull { it.id == charId }?.purseMoney == 350L
                    }
                }
            }
            val flushed = repository.getCharacter(charId).getOrThrow()!!
            assertEquals(350L, flushed.purseMoney)
            assertEquals("Срочная заметка перед выходом", flushed.notes)
        } finally {
            Dispatchers.setMain(testDispatcher)
        }
    }
}
