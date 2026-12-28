package dev.pbaetz.hotspotautomation.ui.settings

import dev.pbaetz.hotspotautomation.data.FakeDeviceRepository
import dev.pbaetz.hotspotautomation.language.AppLanguage
import dev.pbaetz.hotspotautomation.language.AppLanguageSetting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val languageSetting = FakeAppLanguageSetting()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the app language is shown`() = runTest {
        languageSetting.language = AppLanguage.German

        assertEquals(AppLanguage.German, shownLanguage(viewModel()))
    }

    @Test
    fun `choosing a language makes it the app language`() = runTest {
        val viewModel = viewModel()

        viewModel.chooseLanguage(AppLanguage.English)

        assertEquals(AppLanguage.English, languageSetting.language)
        assertEquals(AppLanguage.English, shownLanguage(viewModel))
    }

    @Test
    fun `a language changed in Android's settings is shown after a refresh`() = runTest {
        val viewModel = viewModel()
        shownLanguage(viewModel)

        languageSetting.language = AppLanguage.German
        viewModel.refresh()

        assertEquals(AppLanguage.German, shownLanguage(viewModel))
    }

    private fun viewModel() = SettingsViewModel(FakeDeviceRepository(), languageSetting)

    private suspend fun shownLanguage(viewModel: SettingsViewModel): AppLanguage =
        viewModel.uiState.filterNotNull().first().language
}

private class FakeAppLanguageSetting : AppLanguageSetting {
    override var language = AppLanguage.System
}
