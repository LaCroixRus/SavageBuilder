package com.savagebuilder.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class Phase1SecurityAndReliabilityTest {

    @Test
    fun openExternalUrl_rejectsNonHttpSchemes() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val badUrls = listOf(
            "javascript:alert(1)",
            "file:///etc/passwd",
            "content://com.savagebuilder.app.fileprovider/apk_updates/x.apk",
            "intent://example.com#Intent;end",
            ""
        )
        for (url in badUrls) {
            val result = CharacterFileActions.openExternalUrl(context, url)
            assertTrue("Expected failure for URL: $url", result.isFailure)
        }
    }

    @Test
    fun maxApkSizeCap_isReasonablePositiveBound() {
        assertTrue(AppUpdateRepository.MAX_APK_SIZE_BYTES in (50L * 1024L * 1024L)..(250L * 1024L * 1024L))
    }
}
