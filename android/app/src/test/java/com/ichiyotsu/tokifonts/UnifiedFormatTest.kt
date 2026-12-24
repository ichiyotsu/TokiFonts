package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 统一格式（用户定稿）的锁定测试：卡片第一行只有营销名、第二行是地区标签 +
 * 型号代码（代码位永远是代码）、固件按 One UI 版本分组一版本一行且「OneUI 9」
 * 带空格、限定语原样成行、「其他地区/运营商版本」收成 [其他] 标签。
 */
class UnifiedFormatTest {

    @Test fun spacedVersionNames() {
        assertEquals("OneUI 9", spacedOneUiVersion("OneUI9"))
        assertEquals("OneUI 8.5", spacedOneUiVersion("OneUI8.5"))
        assertEquals("OneUI 6.1", spacedOneUiVersion("OneUI6.1"))
        assertEquals("OneUI 9.5", spacedOneUiVersion("OneUI9.5"))
    }

    @Test fun samtimerCardsFollowUnifiedFormat() {
        val samtimer = ToolModelSupport.getValue("samtimer")
        // 第一行只有营销名、第二行 [地区] + 代码：代码位不再是营销名（用户圈出的旧形态）
        assertEquals(ModelEntryDisplay("Galaxy S24 Ultra", listOf("欧版"), "SM-S928B"), supportEntryDisplay(samtimer[0]))
        assertEquals(ModelEntryDisplay("Galaxy S24", listOf("韩版"), "SM-S921N"), supportEntryDisplay(samtimer[1]))
        assertEquals(ModelEntryDisplay("Galaxy A55 5G", listOf("亚太版"), "SM-A556E"), supportEntryDisplay(samtimer[2]))
        // 固件按版本分组：一版本一行，同版本官方组与社区组并行
        assertEquals(
            listOf(
                ModelFirmwareLine("OneUI 9", listOf("EZJ1-CE*", "EZK1-CE*")),
                ModelFirmwareLine("OneUI 8", listOf("EZIF")),
            ),
            modelFirmwareLines(samtimer[0]),
        )
        assertEquals(listOf(ModelFirmwareLine("OneUI 9", emptyList())), modelFirmwareLines(samtimer[1]))
        assertEquals(listOf(ModelFirmwareLine("OneUI 9", listOf("EZJ1-CE*"))), modelFirmwareLines(samtimer[2]))
        // 限定行原样保留在固件行之下
        assertEquals(listOf("社区 port 版"), modelQualifierLines(samtimer[2]))
    }

    @Test fun bareBuildsFormTrailingBareLine() {
        val entry = ToolModelSupport.getValue("root-my-s24").first { it.heading == "Galaxy S24 Ultra（国行）" }
        assertEquals(
            listOf(
                ModelFirmwareLine("OneUI 9", listOf("DZJ3", "DZK2（nightly，未单独实测）", "EZIF-CE*", "EZJ1-CE*")),
                ModelFirmwareLine(null, listOf("DZF2", "DZH3", "DZG1", "CZA1", "CZB2")),
            ),
            modelFirmwareLines(entry),
        )
        assertEquals(ModelEntryDisplay("Galaxy S24 Ultra", listOf("国行"), "SM-S9280"), supportEntryDisplay(entry))
    }

    @Test fun otherRegionHeadingBecomesOtherTag() {
        val ultra = ToolModelSupport.getValue("rootmygalaxy-ultra")
        val other = ultra.first { it.heading.contains("其他地区") }
        val display = supportEntryDisplay(other)
        assertEquals("Galaxy S26 Ultra", display.name) // 标题不再留长后缀
        assertEquals(listOf("其他"), display.regions) // 统一 [其他] 标签
        assertNull(display.code) // 该条是多代码家族规则条目，没有唯一代码
        // GhostLock 限定行原样保留
        assertTrue(modelQualifierLines(ultra[0]).contains("GhostLock 精确匹配"))
        // 韩版条：代码位是 SM-S948N，不再是营销名（用户圈出的旧形态）
        val kr = supportEntryDisplay(ultra.first { it.heading.contains("韩版") })
        assertEquals("SM-S948N", kr.code)
        assertEquals(listOf("韩版"), kr.regions)
    }

    @Test fun databaseCompletesCodesMissingFromEntryData() {
        val rms = ToolModelSupport.getValue("root-my-s24")
        // 新支持表显式代码；另用旧结构回归数据库按名+地区补全
        assertEquals("SM-S921B", resolveEntryCode(rms.first { it.heading == "Galaxy S24（国际版）" }))
        assertEquals("SM-S9280", resolveEntryCode(rms.first { it.heading == "Galaxy S24 Ultra（港版/台版）" }))
        assertEquals("SM-S921B", resolveEntryCode(ToolModelEntry("Galaxy S24（国际版）", listOf(ToolModelGroup("OneUI9", "DZIF")))))
        assertEquals("SM-S9280", resolveEntryCode(ToolModelEntry("Galaxy S24 Ultra（港版/国行）", listOf(ToolModelGroup("", "DZF2")))))
        // 系列条目（多代码）不硬定唯一代码
        assertNull(resolveEntryCode(ToolModelSupport.getValue("rootmygalaxy").first { it.heading == "Galaxy S25 series" }))
    }

    @Test fun explicitRegionRowsPreserveIdentityAndDoNotMixFirmware() {
        // A shared device family may have multiple distinct regional records.
        val rows = ToolModelSupport.getValue("root-my-s24")
        val international = rows.single { it.heading == "Galaxy S24（国际版）" }
        val apac = rows.single { it.heading == "Galaxy S24（亚太版）" }
        assertEquals(listOf("SM-S921B"), entryModelCodes(international))
        assertEquals(listOf("SM-S921E"), entryModelCodes(apac))
        assertTrue(!entryHasCommunity(international))
        assertTrue(entryHasCommunity(apac))
        val hits = searchModelSupport(ToolModelSupport, InstallerTools, "SM-S921B")
            .filter { it.toolId == "root-my-s24" }
        assertEquals(listOf(international), hits.map { it.entry })
        val shared = rows.single { it.heading == "Galaxy S24 Ultra（美版/加版）" }
        assertEquals(3, entryModelCodes(shared).size)
        assertNull(resolveEntryCode(shared))
        assertTrue(modelFirmwareLines(shared).single().builds.single().contains("未实测"))
    }

    @Test fun everyRenderedLineUsesSpacedOneUi() {
        // 全量数据扫一遍：任何固件行文本不许再出现无空格的「OneUI9」式写法
        for ((_, entries) in ToolModelSupport) {
            for (entry in entries) {
                for (line in modelFirmwareLines(entry)) {
                    assertTrue("行文本不应含无空格版本：${line.text()}", !line.text().contains(Regex("OneUI\\d")))
                }
            }
        }
    }
}
