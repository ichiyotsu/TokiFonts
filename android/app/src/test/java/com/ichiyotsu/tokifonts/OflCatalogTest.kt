package com.ichiyotsu.tokifonts

import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class OflCatalogTest {
    private val catalog = Catalog.parse(File("src/main/assets/catalog.json").readText())
    private val ofl = catalog.families.filter { it.group == "ofl" }

    @Test fun allOriginalsHaveUniqueStableIdsAndPinnedIntegrityAndLicense() {
        assertEquals(0, catalog.skipped)
        assertEquals(499, ofl.size)
        assertEquals(499, ofl.map { it.nameEn.lowercase() }.toSet().size)
        assertEquals(catalog.families.size, catalog.families.map { it.id }.toSet().size)
        assertEquals(8, catalog.sections.count { it.group == "ofl" })
        for (family in ofl) {
            val face = family.faces.single()
            assertEquals("ttf", face.format)
            assertTrue(face.urls().first().contains("/${face.ref}/Fonts/OFL/"))
            assertTrue(face.urls()[1].startsWith("https://raw.githubusercontent.com/google/fonts/"))
            assertTrue(face.path.endsWith("/${face.fileName}"))
            assertTrue(face.ref.matches(Regex("[a-f0-9]{40}")))
            assertTrue(face.sha256.matches(Regex("[a-f0-9]{64}")))
            assertTrue(face.bytes > 0)
            assertTrue(family.licenseUrl.endsWith("/OFL.txt"))
        }
    }

    @Test fun simplifiedChineseDoesNotIncludeUnverifiedCjk() {
        val verified = ofl.filter { familyMatchesLanguageFilters(it.effectiveLanguageInfo(), null, "中文（简体）", null) }
        assertEquals(8, verified.size)
        assertTrue(verified.all { it.section == "ofl-sc" })
        assertFalse(ofl.first { it.section == "ofl-cjk" }.matchesFontSearch("GB2312"))
        val family = catalog.family("ofl-mashanzheng")!!
        assertTrue(family.matchesFontSearch("马善政"))
        assertEquals(family.id, suggestFontFilenames(ofl, "Mashanzheng-regular.ttf").first().familyId)
        val variable = catalog.family("ofl-astasans")!!.faces.single()
        assertTrue(variable.variable)
        assertTrue(variable.urls().first().endsWith("AstaSans%5Bwght%5D.ttf"))
    }

    @Test fun truncatedAndWrongDownloadsDoNotPassAsFonts() {
        val temp = File.createTempFile("ofl-download", ".tmp")
        try {
            temp.writeText("abc")
            val sha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
            verifyFontDownload(temp, 3L, sha)
            assertThrows(IOException::class.java) { verifyFontDownload(temp, 4L, sha) }
            temp.writeText("abe")
            assertThrows(IOException::class.java) { verifyFontDownload(temp, 3L, sha) }
        } finally {
            temp.delete()
        }
    }
}
