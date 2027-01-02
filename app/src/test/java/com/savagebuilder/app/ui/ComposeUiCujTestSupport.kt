package com.savagebuilder.app.ui

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.savagebuilder.app.data.AppLanguage
import com.savagebuilder.app.data.AppSettingsRepository
import com.savagebuilder.app.data.CharacterRepository
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.model.SwadeCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import java.io.File
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
abstract class ComposeUiCujTestSupport {

    @get:Rule
    val composeRule = createComposeRule()

    protected val testDispatcher = UnconfinedTestDispatcher()
    protected lateinit var tempRoot: File
    protected lateinit var repository: CharacterRepository
    protected lateinit var context: Context

    protected val verticalLazyList = hasScrollToNodeAction() and
        SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
    protected val horizontalLazyList = hasScrollToNodeAction() and
        SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)

    protected fun ruStr(resId: Int): String = LocalizationCatalog.getString(context, resId)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        LocalizationCatalog.ensureBuiltinRuAvailable(context)
        SwadeCatalog.init(context)
        AppSettingsRepository.getInstance(context).apply {
            resetToDefaults()
            setLanguage(AppLanguage.RU)
        }
        tempRoot = Files.createTempDirectory("compose_cuj_test").toFile()
        repository = CharacterRepository(
            storageDir = File(tempRoot, "characters"),
            shareCacheDir = File(tempRoot, "shared"),
            portraitsDir = File(tempRoot, "portraits")
        )
    }

    @After
    fun tearDown() {
        AppSettingsRepository.getInstance(context).resetToDefaults()
        Dispatchers.resetMain()
        tempRoot.deleteRecursively()
    }
}
