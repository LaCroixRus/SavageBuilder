package com.savagebuilder.app.model

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwadeCatalogRecoveryTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        SwadeCatalog.coreLoaderOverrideForTest = null
    }

    @After
    fun tearDown() {
        SwadeCatalog.coreLoaderOverrideForTest = null
        SwadeCatalog.resetForTest(clearCoreCache = false)
        SwadeCatalog.init(context)
        SwadeCatalog.reloadWithCustomPackages(emptyList(), emptySet())
    }

    @Test
    fun `coreCatalogData reuses cached instance across calls`() {
        SwadeCatalog.resetForTest(clearCoreCache = true)
        val first = SwadeCatalog.coreCatalogData(context)
        val second = SwadeCatalog.coreCatalogData(context)
        assertSame(first, second)
        assertEquals(10, first.ancestries.size)
    }

    @Test
    fun `initAsync resets asyncInitPrepared on failure and recovers cleanly on retry or fallback`() = runBlocking {
        SwadeCatalog.resetForTest(clearCoreCache = true)
        SwadeCatalog.coreLoaderOverrideForTest = {
            throw IllegalStateException("Simulated catalog read failure")
        }

        val failure = runCatching { SwadeCatalog.initAsync(context) }
        assertTrue(failure.isFailure)
        assertFalse(SwadeCatalog.isLoaded.value)

        // Clear fault and verify retrying initAsync succeeds cleanly
        SwadeCatalog.coreLoaderOverrideForTest = null
        SwadeCatalog.initAsync(context)
        assertTrue(SwadeCatalog.isLoaded.value)
        assertEquals(10, SwadeCatalog.ancestries.size)

        // Verify fallback after failure also works synchronously via lazy load if coreLoader recovers
        SwadeCatalog.resetForTest(clearCoreCache = true)
        SwadeCatalog.coreLoaderOverrideForTest = {
            throw IllegalStateException("Transient failure")
        }
        assertTrue(runCatching { SwadeCatalog.initAsync(context) }.isFailure)
        SwadeCatalog.coreLoaderOverrideForTest = null

        // Because asyncInitPrepared was reset in catch, lazy catalog access loads instead of returning empty
        assertEquals(10, SwadeCatalog.ancestries.size)
        assertTrue(SwadeCatalog.isLoaded.value)
    }
}
