package dev.ahnafnafee.pinnedcalendar.localization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AppLanguageTest {

    @Test fun system_default_is_selected_only_without_a_choice() {
        assertTrue(AppLanguage.isSelected(null, null))
        assertFalse(AppLanguage.isSelected(null, Locale.GERMAN))
    }

    @Test fun a_language_matches_a_regional_choice() {
        assertTrue(AppLanguage.isSelected(Locale.forLanguageTag("en"), Locale.forLanguageTag("en-US")))
        assertFalse(AppLanguage.isSelected(Locale.forLanguageTag("en"), Locale.forLanguageTag("de")))
    }

    @Test fun a_regional_option_needs_its_own_region() {
        assertTrue(AppLanguage.isSelected(Locale.forLanguageTag("zh-CN"), Locale.forLanguageTag("zh-CN")))
        assertFalse(AppLanguage.isSelected(Locale.forLanguageTag("zh-CN"), Locale.forLanguageTag("zh-TW")))
    }

    @Test fun names_are_written_in_their_own_language() {
        assertEquals("Deutsch", AppLanguage.nativeName(Locale.GERMAN))
        assertEquals("Español", AppLanguage.nativeName(Locale.forLanguageTag("es")))
    }
}
