package com.savagebuilder.app.model

import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.ui.components.initialCircularVirtualPage
import com.savagebuilder.app.ui.components.realCircularPageIndex
import com.savagebuilder.app.ui.components.shortestCircularPageDelta
import com.savagebuilder.app.viewmodel.CharacterSheetViewModel
import com.savagebuilder.app.viewmodel.UiEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class AllyQuickStatusAndPagerTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var tempRoot: File
    private lateinit var repository: CharacterRepository

    @Before
    fun setUp() {
        LocalizationCatalog.ensureBuiltinRuAvailable()
        Dispatchers.setMain(testDispatcher)
        tempRoot = Files.createTempDirectory("ally_status_pager_test").toFile()
        repository = CharacterRepository(
            storageDir = File(tempRoot, "characters"),
            shareCacheDir = File(tempRoot, "shared"),
            portraitsDir = File(tempRoot, "portraits")
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        tempRoot.deleteRecursively()
    }

    @Test
    fun nextCycledWoundsLoopsFromZeroThroughMaxAndBackToZero() {
        // Extra (max 1)
        assertEquals(1L, AllyStatusMessages.nextCycledWounds(0L, maxWounds = 1))
        assertEquals(0L, AllyStatusMessages.nextCycledWounds(1L, maxWounds = 1))

        // Wild Card (max 3)
        assertEquals(1L, AllyStatusMessages.nextCycledWounds(0L, maxWounds = 3))
        assertEquals(2L, AllyStatusMessages.nextCycledWounds(1L, maxWounds = 3))
        assertEquals(3L, AllyStatusMessages.nextCycledWounds(2L, maxWounds = 3))
        assertEquals(0L, AllyStatusMessages.nextCycledWounds(3L, maxWounds = 3))

        // Tough as Nails (max 4)
        assertEquals(4L, AllyStatusMessages.nextCycledWounds(3L, maxWounds = 4))
        assertEquals(0L, AllyStatusMessages.nextCycledWounds(4L, maxWounds = 4))
    }

    @Test
    fun statusMessagesIncludeAllyNameAndStateEffectInRuAndEn() {
        val baseChar = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.SOLDIER)

        val shakenRu = AllyStatusMessages.shakenChanged("Боблин", active = true, lang = AppLanguage.RU)
        assertTrue(shakenRu.contains("Боблин"))
        assertTrue(shakenRu.contains("ошеломлён"))

        val distractedEn = AllyStatusMessages.distractedChanged("Bob", active = true, lang = AppLanguage.EN)
        assertTrue(distractedEn.contains("Bob"))
        assertTrue(distractedEn.contains("−2"))

        val vulnerableRu = AllyStatusMessages.vulnerableChanged("Люси", active = true, lang = AppLanguage.RU)
        assertTrue(vulnerableRu.contains("Люси"))
        assertTrue(vulnerableRu.contains("+2"))

        val woundedWc = AllyStatusMessages.woundsChanged(
            allyName = "Солдат",
            nextWounds = 2L,
            maxWounds = 3,
            isWildCard = true,
            characterAfter = baseChar.copy(wounds = 2L),
            lang = AppLanguage.RU
        )
        assertTrue(woundedWc.contains("Солдат"))
        assertTrue(woundedWc.contains("2/3"))

        val clearedRu = AllyStatusMessages.woundsChanged(
            allyName = "Солдат",
            nextWounds = 0L,
            maxWounds = 1,
            isWildCard = false,
            characterAfter = baseChar.copy(wounds = 0L),
            lang = AppLanguage.RU
        )
        assertTrue(clearedRu.contains("раны сняты"))
    }

    @Test
    fun updateAllyTrackerWithNotifyEmitsShowMessageOnlyWhenValueChanges() {
        val ally = SwadeAlly(
            id = "a_msg",
            isWildCard = false,
            character = SwadeAllyTemplates.buildBaseCharacter(AllyTemplateType.SOLDIER).copy(name = "Боблин")
        )
        val heroId = runBlocking {
            repository.createCharacter(
                SwadeCharacter(id = "h_msg", name = "Hero", isFinalized = true, allies = listOf(ally))
            ).getOrThrow()
        }
        val vm = CharacterSheetViewModel(repository, heroId)
        val messages = mutableListOf<String>()
        runBlocking {
            withTimeout(5_000L) { vm.uiState.first { !it.isLoading } }
            val job = launch(testDispatcher) {
                vm.uiEvents.collect { event ->
                    if (event is UiEvent.ShowMessage) messages.add(event.message)
                }
            }
            vm.updateAllyTracker("a_msg", shaken = true, notifyStatusChange = true)
            // No-op repeat must not emit another toast
            vm.updateAllyTracker("a_msg", shaken = true, notifyStatusChange = true)
            vm.updateAllyTracker("a_msg", vulnerable = true, notifyStatusChange = true)
            vm.awaitPendingSavesForTest()
            job.cancel()
        }
        assertEquals(2, messages.size)
        assertTrue(messages[0].contains("Боблин"))
        assertTrue(messages[1].contains("Боблин"))
    }

    @Test
    fun circularPagerMathWrapsAcrossThreeAllyTabs() {
        val start = initialCircularVirtualPage(pageCount = 3)
        assertEquals(0, realCircularPageIndex(start, 3))
        assertEquals(2, realCircularPageIndex(start - 1, 3))
        assertEquals(1, realCircularPageIndex(start + 1, 3))
        assertEquals(0, realCircularPageIndex(start + 3, 3))

        assertEquals(1, shortestCircularPageDelta(from = 0, to = 1, pageCount = 3))
        assertEquals(-1, shortestCircularPageDelta(from = 0, to = 2, pageCount = 3))
        assertEquals(1, shortestCircularPageDelta(from = 2, to = 0, pageCount = 3))
        assertEquals(-1, shortestCircularPageDelta(from = 2, to = 1, pageCount = 3))
        assertEquals(0, shortestCircularPageDelta(from = 1, to = 1, pageCount = 3))
    }
}
