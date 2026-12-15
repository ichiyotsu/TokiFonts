package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoConfigTest {
    @Test fun deviceNameUsesKnownConsumerVariantInsteadOfGenericSystemName() {
        assertEquals("Galaxy S24+", deviceModelDisplayName(" sm-s9260 ", "Galaxy S24"))
        assertEquals("Galaxy S24 Ultra", deviceModelDisplayName("SM-S928B", "SM-S928B"))
    }

    @Test fun deviceNameFallsBackWithoutGuessingUnknownGalaxyVariant() {
        assertEquals("Pixel 9", deviceModelDisplayName("Pixel 9", null))
        assertEquals("SM-X999", deviceModelDisplayName("SM-X999", " sm-x999 "))
        assertEquals("Example Phone", deviceModelDisplayName("X-99", " Example Phone "))
        assertEquals("", deviceModelDisplayName(" ", null))
    }

    private fun tool(id: String, name: String, category: ToolCategory, steps: List<String> = listOf("步骤")) =
        InstallerTool(id, name, "摘要", "下载", "https://example.com/dl", "官网", "https://example.com", "o/r", category, steps, "")

    private val tools = listOf(
        tool("pda-tool", "PDA工具", ToolCategory.RootTool),
        tool("code-tool", "代码工具", ToolCategory.RootTool, steps = listOf("先启动 Shizuku 再运行")),
        tool("installer-x", "安装器X", ToolCategory.Installer),
    )
    private val support: Map<String, List<ToolModelEntry>> = mapOf(
        "pda-tool" to listOf(
            ToolModelEntry("SM-S731B", listOf(ToolModelGroup("内核 6.1", "S731BXXU9CZIF S731BXXS9CZJ2"))),
        ),
        "code-tool" to listOf(
            ToolModelEntry("Galaxy S25 series", listOf(ToolModelGroup("内核 6.6", "SM-S931B SM-S938B"))),
        ),
        "installer-x" to listOf(
            ToolModelEntry("SM-S731B", listOf(ToolModelGroup("", "S731BXXU9CZIF"))),
        ),
    )

    @Test
    fun oneUiEncodedIntegerDecodes() {
        // ro.build.version.oneui 是编码整数：90000 = One UI 9，不能原样显示。
        assertEquals("9", formatOneUiVersion("90000"))
        assertEquals("8.5", formatOneUiVersion("80500"))
        assertEquals("6.1.1", formatOneUiVersion("60101"))
        assertEquals("8", formatOneUiVersion("80000"))
    }

    @Test
    fun oneUiUnreadableFallsBackToNull() {
        assertNull(formatOneUiVersion(null))
        assertNull(formatOneUiVersion(""))
        assertNull(formatOneUiVersion("   "))
        assertNull(formatOneUiVersion("unknown"))
        assertNull(formatOneUiVersion("0"))
    }

    @Test
    fun oneUiPlainVersionPassesThrough() {
        assertEquals("6.1.1", formatOneUiVersion("6.1.1"))
        assertEquals("9", formatOneUiVersion("9"))
    }

    @Test
    fun parsePdaFromFingerprint() {
        val fp = "samsung/e3qxxx/e3q:16/BP2A.250605.031.A3/S938BXXU4AZL6:user/release-keys"
        assertEquals("S938BXXU4AZL6", parsePdaBuild("SM-S938B", fp, null, "BP2A.250605.031.A3"))
    }

    @Test
    fun parsePdaFallsBackToDisplayAndMissesCleanly() {
        assertEquals("S731BXXS9CZJ2", parsePdaBuild("SM-S731B", "no build here", "S731BXXS9CZJ2"))
        assertNull(parsePdaBuild("SM-S731B", "samsung/other:16/ABC123", null))
        assertNull(parsePdaBuild("", "S731BXXS9CZJ2"))
    }

    @Test
    fun exactBuildMatchIsStrongAndSortedFirst() {
        val matches = matchDeviceToTools(support, tools, "SM-S731B", "S731BXXU9CZIF")
        assertEquals(1, matches.size)
        assertEquals("pda-tool", matches[0].toolId)
        assertTrue(matches[0].exactBuild)
    }

    @Test
    fun modelOnlyMatchIsNotClaimedExact() {
        // code-tool 的构建行只有型号代码：机型命中，但本机这个构建没有被列出。
        val matches = matchDeviceToTools(support, tools, "SM-S938B", "S938BXXU4AZL6")
        assertEquals(1, matches.size)
        assertEquals("code-tool", matches[0].toolId)
        assertTrue(!matches[0].exactBuild)
    }

    @Test
    fun shortBuildSuffixCountsAsExact() {
        val shortSupport = mapOf(
            "pda-tool" to listOf(
                ToolModelEntry(
                    "Galaxy S24 Ultra（国行）",
                    listOf(
                        ToolModelGroup("OneUI9", "DZJ3"),
                        ToolModelGroup("", "S9280ZCS6DZJ3"),
                    ),
                ),
            ),
        )
        val matches = matchDeviceToTools(shortSupport, tools, "SM-S9280", "S9280ZCS6DZJ3")
        // 机型靠完整 PDA token 的短代码开头命中；同一条目里 4 位短号 DZJ3 是 PDA 结尾，也算强匹配。
        assertEquals(1, matches.size)
        assertTrue(matches[0].exactBuild)
    }

    @Test
    fun noMatchAndInstallersExcluded() {
        assertTrue(matchDeviceToTools(support, tools, "SM-A9999", "A9999XXU1AAAA").isEmpty())
        // installer-x 不是临时Root 分组，即使数据命中也不进建议。
        val matches = matchDeviceToTools(support, tools, "SM-S731B", null)
        assertTrue(matches.none { it.toolId == "installer-x" })
    }

    @Test
    fun prerequisitesFollowMatchedToolTexts() {
        val withShizuku = autoConfigPrerequisites(listOf(tools[1]))
        assertEquals(2, withShizuku.size)
        assertTrue(withShizuku.first { it.toolName == "KernelSU" }.needed)
        assertTrue(withShizuku.first { it.toolName == "Shizuku" }.needed)
        val without = autoConfigPrerequisites(listOf(tools[0]))
        assertTrue(!without.first { it.toolName == "Shizuku" }.needed)
        assertTrue(autoConfigPrerequisites(emptyList()).isEmpty())
    }
}
