package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 社区已验证（-CE*）机制与 2026-12-07 落地数据的锁定测试：
 * CE* 后缀只由 ToolModelGroup.community 数据标记驱动；SamTimer 只剩自家数据；
 * 各工具的社区增量 token 形态与报告口径一致；被排除项（S921W、GhostSam A356U、
 * DirtyFrag 的 A26/S22+）不在数据里。
 */
class CommunitySupportTest {

    // ---------- CE* 渲染机制（合成数据） ----------

    @Test fun communityGroupTokensCarryCeSuffix() {
        val entry = ToolModelEntry(
            "X",
            listOf(
                ToolModelGroup("OneUI9", "EZK1", community = true),
                ToolModelGroup("OneUI8", "CZA1"),
            ),
        )
        assertEquals(listOf("OneUI9-EZK1-CE*", "OneUI8-CZA1"), modelFitTokens(entry))
        assertTrue(entryHasCommunity(entry))
    }

    @Test fun communityPrefixOnlyGroupCarriesCeSuffix() {
        val entry = ToolModelEntry("X", listOf(ToolModelGroup("内核 6.6.92", "SM-A346M", community = true)))
        assertEquals(listOf("OneUI7-CE*"), modelFitTokens(entry))
    }

    @Test fun officialOnlyEntryHasNoCommunity() {
        val entry = ToolModelEntry("X", listOf(ToolModelGroup("OneUI9", "EZIF")))
        assertFalse(entryHasCommunity(entry))
        assertEquals(listOf("OneUI9-EZIF"), modelFitTokens(entry))
    }

    // ---------- SamTimer 自家数据 ----------

    private val samtimer = ToolModelSupport.getValue("samtimer")

    @Test fun samtimerUsesOwnDataOnly() {
        assertEquals(
            listOf("Galaxy S24 Ultra（欧版）", "Galaxy S24（韩版）", "Galaxy A55 5G（亚太版）"),
            samtimer.map { it.heading },
        )
        // 借自 Root-My-S24 的旧三条（DZJ3、S24 FE）必须消失
        val allText = samtimer.flatMap { e -> e.groups.map { it.label + " " + it.builds } }.joinToString(" ")
        assertFalse(allText.contains("DZJ3"))
        assertFalse(samtimer.any { it.heading.contains("S24 FE") })
    }

    @Test fun samtimerRenderedTokens() {
        assertEquals(listOf("OneUI9-EZJ1-CE*", "OneUI9-EZK1-CE*", "OneUI8-EZIF"), modelFitTokens(samtimer[0]))
        assertEquals(listOf("OneUI9"), modelFitTokens(samtimer[1]))
        assertEquals(listOf("OneUI9-EZJ1-CE*"), modelFitTokens(samtimer[2]))
        // A55 条带「社区 port 版」限定行（原版在该机有实测失败记录）
        assertTrue(samtimer[2].groups.any { it.label == "社区 port 版" })
    }

    @Test fun samtimerHeadingsResolveRegionsAndCodes() {
        val (name0, regions0) = modelHeadingDisplay(samtimer[0].heading, showNames = true)
        assertEquals("Galaxy S24 Ultra", name0)
        assertEquals(listOf("欧版"), regions0)
        assertEquals(listOf("韩版"), modelHeadingDisplay(samtimer[1].heading, showNames = true).second)
        assertEquals(listOf("亚太版"), modelHeadingDisplay(samtimer[2].heading, showNames = true).second)
        assertEquals("SM-S928B", entryModelCodes(samtimer[0]).single())
        assertEquals("SM-S921N", entryModelCodes(samtimer[1]).single())
        assertEquals("SM-A556E", entryModelCodes(samtimer[2]).single())
    }

    @Test fun samtimerSearchShowsCeTokens() {
        val hits = searchModelSupport(ToolModelSupport, InstallerTools, "EZK1")
        assertTrue(hits.any { it.toolId == "samtimer" })
        // 完整条目走搜索归组管线：按 SM-S928B 归组，固件串带 -CE*
        val group = groupModelHits(listOf(ModelSearchHit("samtimer", "SamTimer", samtimer[0]))).single()
        assertEquals("SM-S928B", group.code)
        assertEquals("Galaxy S24 Ultra", group.name)
        assertEquals("欧版", group.region)
        // 统一格式：同版本并一行，「OneUI 9 EZJ1-CE* EZK1-CE*」
        assertEquals(listOf("OneUI 9 EZJ1-CE* EZK1-CE*", "OneUI 8 EZIF"), group.tools.single().firmwareLines)
    }

    // ---------- 各工具社区增量 ----------

    @Test fun rootMyGalaxyCommunityTokens() {
        val rmg = ToolModelSupport.getValue("rootmygalaxy")
        assertTrue(modelFitTokens(rmg.first { it.heading.contains("SM-F966B") }).contains("OneUI7-BZG3-CE*"))
        assertTrue(modelFitTokens(rmg.first { it.heading.contains("X710") }).contains("OneUI5-EZF1-CE*"))
        assertTrue(modelFitTokens(rmg.first { it.heading == "Galaxy S25+" }).contains("OneUI7-CZG1-CE*"))
        val fold4 = rmg.first { it.heading == "Galaxy Z Fold4" }
        assertEquals(listOf("OneUI4-IZF1-CE*"), modelFitTokens(fold4))
        assertTrue(fold4.groups.any { it.label.contains("命令行链路") })
        assertEquals(listOf("OneUI5-GZE5-CE*"), modelFitTokens(rmg.first { it.heading == "Galaxy Z Fold5" }))
        assertEquals(listOf("IZH2-CE*"), modelFitTokens(rmg.first { it.heading == "Galaxy S21 FE 5G" }))
        val s25cn = rmg.first { it.heading == "Galaxy S25" }
        assertEquals(listOf("OneUI7-CZF1-CE*"), modelFitTokens(s25cn))
        assertTrue(s25cn.groups.any { it.label.contains("多次重启后失效") })
        val tabUltra = rmg.first { it.heading == "Galaxy Tab S9 Ultra" }
        assertEquals(listOf("OneUI5-EZG3-CE*"), modelFitTokens(tabUltra))
        assertTrue(tabUltra.groups.any { it.label.contains("仅 shell 链路") })
    }

    @Test fun rootMyS24CommunityTokensAndS921wExcluded() {
        val rms = ToolModelSupport.getValue("root-my-s24")
        val tokens = modelFitTokens(rms.first { it.heading == "Galaxy S24 Ultra（国行）" })
        assertTrue(tokens.contains("OneUI9-EZIF-CE*"))
        assertTrue(tokens.contains("OneUI9-EZJ1-CE*"))
        assertEquals(
            listOf("OneUI9-DZIF-CE*", "OneUI9-DZK1（GhostLock，nightly，未实测）"),
            modelFitTokens(rms.first { it.heading == "Galaxy S24（亚太版）" }),
        )
        val fold6 = rms.first { it.heading == "Galaxy Z Fold6（国行）" }
        assertTrue(entryHasCommunity(fold6))
        assertEquals("SM-F9580", entryModelCodes(fold6).single())
        // S921W 排除：上游 README 构建串 S921USQU6EZIF 与 W 后缀矛盾，复核未解
        val allBuilds = rms.flatMap { e -> e.groups.map { it.builds } }.joinToString(" ")
        assertFalse(allBuilds.contains("S921W"))
        assertFalse(allBuilds.contains("S921USQU6EZIF"))
    }

    @Test fun ultraCommunityToken() {
        val kr = ToolModelSupport.getValue("rootmygalaxy-ultra").first { it.heading.contains("韩版") }
        assertTrue(modelFitTokens(kr).contains("OneUI8-BZIG-CE*"))
    }

    @Test fun dirtyfragCommunitySection() {
        val df = ToolModelSupport.getValue("dirtyfrag")
        assertEquals(listOf("OneUI8.5-AZI2-CE*"), modelFitTokens(df.first { it.heading == "Galaxy A57 5G" }))
        assertEquals(listOf("OneUI9-CE*"), modelFitTokens(df.first { it.heading == "Galaxy Z Fold 7" }))
        val s25 = df.first { it.heading == "Galaxy S25" }
        assertEquals(emptyList<String>(), modelFitTokens(s25)) // 无构建号：只有限定行，不编 token
        assertTrue(entryHasCommunity(s25))
        assertTrue(s25.groups.any { it.label.contains("v1.17") })
        assertEquals(listOf("OneUI7-CE*"), modelFitTokens(df.first { it.heading == "Galaxy A34" }))
        assertTrue(entryHasCommunity(df.first { it.heading == "Galaxy A17 5G" }))
        // 跳过项：有争议的 A26 报告、无型号代码的 S22+ 视频，都不在数据里
        assertFalse(df.any { it.heading.contains("A26") })
        assertFalse(df.any { it.heading.contains("S22+") })
    }

    @Test fun ghostsamHasNoCommunityAdditions() {
        val gs = ToolModelSupport.getValue("ghostsam")
        assertFalse(gs.any(::entryHasCommunity)) // A356U 构建被涂抹，无法落确切构建
        assertFalse(gs.any { it.heading.contains("A35") || it.heading.contains("A356") })
    }

    @Test fun footnotePresencePerTool() {
        for (id in listOf("samtimer", "rootmygalaxy", "root-my-s24", "rootmygalaxy-ultra", "dirtyfrag")) {
            assertTrue("$id 应有社区组（出脚注）", ToolModelSupport.getValue(id).any(::entryHasCommunity))
        }
        for (id in listOf("rootmygalaxy-next", "time-my-galaxy", "galaxycrash", "ghostsam")) {
            assertFalse("$id 不应有社区组", ToolModelSupport.getValue(id).any(::entryHasCommunity))
        }
    }

    // ---------- 安装器 caveat ----------

    @Test fun installerCautionsCarryKnoxAndZfontFindings() {
        val samfonts = InstallerTools.first { it.id == "samfonts" }
        assertTrue(samfonts.caution.contains("Knox 审批"))
        assertTrue(samfonts.caution.contains("2026 年 10 月"))
        val zfont = InstallerTools.first { it.id == "zfont" }
        assertTrue(zfont.caution.contains("3.9.2.3"))
        assertTrue(zfont.caution.contains("One UI 8.5"))
    }
}
