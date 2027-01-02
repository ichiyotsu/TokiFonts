package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FontLanguageDataTest {
    @Test
    fun noFilterMatchesEverythingIncludingUnknown() {
        assertTrue(familyMatchesLanguageFilters(null, null, null, null))
        assertTrue(familyMatchesLanguageFilters(FamilyLanguageData["pingfang-sc"], null, null, null))
    }

    @Test
    fun unknownFamiliesExcludedOnlyWhenFilterActive() {
        // breeze-sans / canva-sans 没有任何可核实数据，不在表里。
        assertNull(FamilyLanguageData["breeze-sans"])
        assertNull(FamilyLanguageData["canva-sans"])
        assertFalse(familyMatchesLanguageFilters(null, "汉字", null, null))
        assertFalse(familyMatchesLanguageFilters(null, null, "中文（简体）", null))
        assertFalse(familyMatchesLanguageFilters(null, null, null, "无衬线"))
    }

    @Test
    fun knownValuesMatchAndMismatch() {
        val sc = FamilyLanguageData["pingfang-sc"]
        assertTrue(familyMatchesLanguageFilters(sc, "汉字", "中文（简体）", "无衬线"))
        assertFalse(familyMatchesLanguageFilters(sc, "谚文", null, null))
        assertFalse(familyMatchesLanguageFilters(sc, null, "中文（繁體）", null))
        val unknownLanguage = FamilyLanguageInfo(listOf("汉字", "拉丁字母"), null, "手写")
        assertTrue(familyMatchesLanguageFilters(unknownLanguage, "汉字", null, "手写"))
        assertFalse(familyMatchesLanguageFilters(unknownLanguage, null, "中文（简体）", null))
        assertNull(FamilyLanguageData["cotton-pinyin"])
        assertNull(FamilyLanguageData["kangxi"])
    }

    @Test
    fun metaLineUsesRealFieldsOnly() {
        val face = FontFace("f1", "a.ttf", "a.ttf", 400, "Regular", "常规", false, "", "", false, "ttf", "", 100L, "", "", "", "", "", "")
        val family = FontFamily(
            "x", "测试", "Test", "g", "s", "", "", "", emptyList(), "", "", "某字库",
            emptyList(), listOf(face, face.copy(id = "f2", weight = 700, weightLabel = "粗体")),
        )
        assertEquals("2个字重 · 由 某字库 提供", familyMetaLine(family, "分组"))
        // credit 为空时用分组名兜底。
        assertEquals("2个字重 · 分组", familyMetaLine(family.copy(credit = ""), "分组"))
    }
}
