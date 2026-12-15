package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallerGuideTest {
    @Test fun guideBackReturnsToSameToolOnlyWhenAllowlisted() {
        assertEquals("releases:zfont", installerGuideBack("guide:zfont"))
        assertEquals("fonts", installerGuideBack("guide:kernelsu"))
        assertEquals("fonts", installerGuideBack("releases:zfont"))
    }

    @Test fun onlySafeDocumentedEntriesExposeGuides() {
        val guides = InstallerTools.mapNotNull { tool -> installerGuide(tool.id)?.let { tool.id to it } }.toMap()
        assertEquals(setOf("shizuku", "samfonts", "zfont"), guides.keys)
        assertNull(installerGuide("kernelsu"))
        InstallerTools.filter { it.category == ToolCategory.RootTool }.forEach { assertNull(installerGuide(it.id)) }
        assertTrue(guides.values.all { it.steps.size >= 2 && it.sourceUrl.startsWith("https://") })
    }
}
