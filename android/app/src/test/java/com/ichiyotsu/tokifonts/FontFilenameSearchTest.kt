package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FontFilenameSearchTest {
    private fun face(name: String, export: String = name, inner: String = "") = FontFace(
        id = name, fileName = name, exportName = export, weight = 400, weightName = "Regular",
        weightLabel = "常规", italic = false, optical = "", opticalLabel = "", variable = false,
        format = "ttf", innerName = inner, bytes = 0, repo = "test", ref = "Main",
        path = "Fonts/$name", mirrorRepo = "", mirrorRef = "", mirrorPath = "",
    )
    private fun family(id: String, vararg faces: FontFace) = FontFamily(
        id = id, name = "字体 $id", nameEn = "Family $id", group = "g", section = "s",
        summary = "", license = "", alias = "阅读", tags = listOf("Display"),
        status = "", statusDetail = "", credit = "Designer", sources = emptyList(), faces = faces.toList(),
    )

    @Test fun filenameAutocompleteMatchesCaseSpaceSeparatorsAndFullWidth() {
        val font = family("one", face("NotoSansSC-Bold.ttf"))
        assertTrue(font.matchesFontSearch("ＮＯＴＯ Sans SC bold"))
        assertTrue(font.matchesFontSearch("SansSC-Bold"))
        assertEquals("NotoSansSC-Bold.ttf", suggestFontFilenames(listOf(font), "Ｎｏｔｏ ｓａｎｓ").single().filename)
    }

    @Test fun archiveEntriesAndExportsAreSearchableAndExactBeatsPrefix() {
        val first = family("one", face("Package.zip", "Export_Regular.ttf", "folder/Original-Variable.ttf"))
        val second = family("two", face("Export_Regular.ttf2"))
        assertEquals("Original-Variable.ttf", suggestFontFilenames(listOf(first), "original-variable").single().filename)
        assertEquals(first.id, suggestFontFilenames(listOf(second, first), "C:\\Downloads\\Export_Regular.ttf").first().familyId)
    }

    @Test fun retainsMetadataAndBoundsDeduplicatesSuggestions() {
        val first = family("one", face("Display-A.ttf"), face("Display-A.ttf"), face("Display-B.ttf"))
        assertTrue(first.matchesFontSearch("阅读"))
        assertTrue(first.matchesFontSearch("designer"))
        assertTrue(first.matchesFontSearch("Regular"))
        assertFalse(first.matchesFontSearch("not a font"))
        assertTrue(suggestFontFilenames(listOf(first), " ").isEmpty())
        assertEquals(listOf("Display-A.ttf", "Display-B.ttf"), suggestFontFilenames(listOf(first), "display").map { it.filename })
        assertEquals(1, suggestFontFilenames(listOf(first), "display", limit = 1).size)
    }
}
