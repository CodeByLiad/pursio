package com.aevonex.pursio.ui

import com.aevonex.pursio.ui.theme.Themes
import com.aevonex.pursio.ui.theme.contrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemesTest {
    @Test fun everyThemeCanBeReadLightAndDark() {
        assertEquals(15, Themes.families.size)
        for (f in Themes.families) for (dark in listOf(false, true)) {
            val t = Themes.tokens(f, dark)
            val name = "$f ${if (dark) "dark" else "light"}"
            assertTrue("$name writing", contrast(t.tx, t.bg) >= 7f)
            assertTrue("$name coloured text", contrast(t.priText, t.bg) >= 4.5f && contrast(t.priText, t.surf) >= 4.5f)
            assertTrue("$name on the button", contrast(t.onPri, t.pri) >= 3f)
            assertTrue("$name on the small buttons", contrast(t.onSmall, t.small) >= 3f)
            if (f != "graphite") assertTrue("$name button against the ground", contrast(t.pri, t.bg) >= 1.8f)
        }
    }

    @Test fun oldThemeNamesStillOpen() {
        listOf("porcelain", "red", "matcha", "lagoon", "honey", "purple", "pink", "cocoa", "cyan", "orange", "graphite", "gone")
            .forEach { assertTrue(it, Themes.known(it) in Themes.families) }
    }
}
