package dev.pbaetz.hotspotautomation.language

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun `no app language means the app follows the system`() {
        assertEquals(AppLanguage.System, AppLanguage.fromLanguageTags(""))
    }

    @Test
    fun `German and English are recognised in any region`() {
        assertEquals(AppLanguage.German, AppLanguage.fromLanguageTags("de"))
        assertEquals(AppLanguage.German, AppLanguage.fromLanguageTags("de-AT"))
        assertEquals(AppLanguage.English, AppLanguage.fromLanguageTags("en-US"))
    }

    @Test
    fun `only the first language counts`() {
        assertEquals(AppLanguage.English, AppLanguage.fromLanguageTags("en,de"))
    }

    @Test
    fun `a language the app does not offer counts as the system language`() {
        assertEquals(AppLanguage.System, AppLanguage.fromLanguageTags("fr-FR"))
    }

    @Test
    fun `each language maps back to itself`() {
        assertEquals("de", AppLanguage.German.languageTags)
        assertEquals("en", AppLanguage.English.languageTags)
        assertEquals("", AppLanguage.System.languageTags)
    }
}
