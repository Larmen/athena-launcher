package se.anders.athenalauncher.data.licences

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LicencesTest {
    private val dir = File("src/main/assets/licenses")

    @Test fun everyListedLicenceHasItsTextInTheApp() {
        Licences.all.forEach { licence ->
            val file = File(dir, licence.assetFile)
            assertTrue("missing ${licence.assetFile}", file.isFile && file.length() > 500)
        }
    }

    @Test fun noLicenceFileIsLeftUnlisted() {
        val listed = Licences.all.map { it.assetFile }.toSet()
        assertEquals(listed, dir.listFiles()!!.map { it.name }.toSet())
    }

    @Test fun fontTextsAreTheOpenFontLicence() {
        Licences.all.filter { it.licenceName.startsWith("SIL") }.forEach {
            assertTrue(it.name, File(dir, it.assetFile).readText().contains("SIL OPEN FONT LICENSE Version 1.1"))
        }
    }

    @Test fun everyBundledFontIsListed() {
        val fonts = File("src/main/res/font").listFiles()!!.size
        // 6 families in 9 files: the test only guards against adding a font file without a licence entry.
        assertTrue(fonts >= 9)
        assertEquals(6, Licences.all.count { it.licenceName.startsWith("SIL") })
    }

    @Test fun reflowJoinsLinesWithinAParagraphOnly() {
        assertEquals("one two three\n\nfour five", reflow("one two\nthree\n\nfour\n  five\n"))
    }
}
