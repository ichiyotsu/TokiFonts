package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelSearchTest {
    private val support: Map<String, List<ToolModelEntry>> = mapOf(
        "tool-a" to listOf(
            ToolModelEntry(
                "Galaxy S24 Ultra（欧版）",
                listOf(
                    ToolModelGroup("OneUI9", "EZIF EZJ1 EZJB EZJD"),
                    ToolModelGroup("OneUI8", "CZA1"),
                    ToolModelGroup("", "S111BXXU1AXXX"),
                ),
            ),
            ToolModelEntry("Galaxy S24 FE（欧版）", listOf(ToolModelGroup("OneUI9", "EZIF"))),
        ),
        "tool-b" to listOf(
            ToolModelEntry(
                "SM-S731B",
                listOf(ToolModelGroup("内核 6.1.162-android14-11", "S731BXXU9CZIF S731BXXS9CZJ2")),
            ),
        ),
    )
    private val tools = listOf(
        fakeTool("tool-a", "工具甲"),
        fakeTool("tool-b", "工具乙"),
        fakeTool("tool-c", "工具丙"), // 没有机型数据，不应出现在结果里
    )

    private fun fakeTool(id: String, name: String) = InstallerTool(
        id = id,
        name = name,
        summary = "",
        downloadLabel = "打开 Releases",
        downloadUrl = "https://example.com/$id/releases",
        officialLabel = "GitHub 仓库",
        officialUrl = "https://example.com/$id",
        repo = "example/$id",
        category = ToolCategory.RootTool,
        steps = listOf("步骤"),
        caution = "",
    )

    @Test fun suggestionsCoverModelVersionAndBuildAcrossTools() {
        // 三路建议跨全部工具：机型名、版本标签、构建号各归一组。
        assertEquals(listOf("Galaxy S24 FE（欧版）"), modelSearchSuggestions(support, "FE").models)
        assertEquals(listOf("OneUI9"), modelSearchSuggestions(support, "oneui9").versions)
        assertEquals(listOf("EZJ1", "EZJB", "EZJD"), modelSearchSuggestions(support, "EZJ").builds)
        assertEquals(listOf("SM-S731B"), modelSearchSuggestions(support, "S731B").models)
    }

    @Test fun suggestionsEmptyQueryAndNoMatch() {
        assertTrue(modelSearchSuggestions(support, "").models.isEmpty())
        assertTrue(modelSearchSuggestions(support, "   ").builds.isEmpty())
        val none = modelSearchSuggestions(support, "不存在的型号")
        assertTrue(none.models.isEmpty() && none.versions.isEmpty() && none.builds.isEmpty())
    }

    @Test fun hitsCarryToolAttributionAndToolOrder() {
        // 命中带工具名与工具 id；结果按工具在列表里的顺序出。
        val hits = searchModelSupport(support, tools, "OneUI9")
        assertEquals(listOf("tool-a", "tool-a"), hits.map { it.toolId })
        assertTrue(hits.all { it.toolName == "工具甲" })
        val cross = searchModelSupport(support, tools, "EZIF")
        assertEquals(listOf("tool-a", "tool-a"), cross.map { it.toolId })
    }

    @Test fun headingMatchKeepsWholeEntryGroupMatchTrims() {
        // 机型名命中时整条保留，全部版本组都在。
        val byHeading = searchModelSupport(support, tools, "S24 Ultra")
        assertEquals(1, byHeading.size)
        assertEquals(3, byHeading[0].entry.groups.size)
        // 只有版本组命中时只保留命中的组。
        val byGroup = searchModelSupport(support, tools, "cza1")
        assertEquals(1, byGroup.size)
        assertEquals(listOf("OneUI8"), byGroup[0].entry.groups.map { it.label })
    }

    @Test fun buildCodeFindsCodeOnlyHeadingTool() {
        // 标题只有型号代码的工具（tool-b）也能按构建号搜到，并标明是哪个工具。
        val hits = searchModelSupport(support, tools, "s731bxxu9czif")
        assertEquals(1, hits.size)
        assertEquals("tool-b", hits[0].toolId)
        assertEquals("工具乙", hits[0].toolName)
    }

    @Test fun emptyQueryAndNoMatchReturnEmpty() {
        assertTrue(searchModelSupport(support, tools, "").isEmpty())
        assertTrue(searchModelSupport(support, tools, "不存在的型号").isEmpty())
    }

    @Test fun modelCodeTypingVariantsAllHit() {
        // 存量代码 SM-S9260：用户实际会打出的各种写法都要命中（建议与结果两条路）。
        val codeSupport: Map<String, List<ToolModelEntry>> = mapOf(
            "tool-b" to listOf(
                ToolModelEntry("SM-S9260", listOf(ToolModelGroup("OneUI9", "S9260ZHS6EZK1"))),
                ToolModelEntry("SM-S9860", listOf(ToolModelGroup("OneUI9", "S9860ZHS6EZK1"))),
            ),
        )
        for (q in listOf("SM9260", "SM-9260", "SMS9260", "sm-s9260", "SM-S9260")) {
            assertEquals("建议未命中: $q", listOf("SM-S9260"), modelSearchSuggestions(codeSupport, q).models)
            val hits = searchModelSupport(codeSupport, tools, q)
            assertEquals("结果未命中: $q", 1, hits.size)
            assertEquals("SM-S9260", hits[0].entry.heading)
        }
        // 用户举的原例：SM9860 / SM-9860 找存量 SM-S9860。
        for (q in listOf("SM9860", "SM-9860")) {
            assertEquals("建议未命中: $q", listOf("SM-S9860"), modelSearchSuggestions(codeSupport, q).models)
            assertEquals("结果未命中: $q", 1, searchModelSupport(codeSupport, tools, q).size)
        }
        // 真的不同代码不命中：SM-S9280 的写法对 SM-S9260 / SM-S9860 都不该出结果。
        assertTrue(modelSearchSuggestions(codeSupport, "SM9280").models.isEmpty())
        assertTrue(searchModelSupport(codeSupport, tools, "SM-9280").isEmpty())
        assertTrue(searchModelSupport(codeSupport, tools, "SM-S9380").isEmpty())
    }

    @Test fun displayHeadingMapsOnlyBareCodesWhenOn() {
        assertEquals("Galaxy S25 FE", displayModelHeading("SM-S731B", showNames = true))
        assertEquals("Galaxy Tab A11+ 5G", displayModelHeading("SM-X236B", showNames = true))
        assertEquals("SM-S731B", displayModelHeading("SM-S731B", showNames = false))
        // 自带机型名的标题与不在表里的代码都不动。
        assertEquals("Galaxy S24 Ultra（欧版）", displayModelHeading("Galaxy S24 Ultra（欧版）", showNames = true))
        assertEquals("SM-UNKNOWN", displayModelHeading("SM-UNKNOWN", showNames = true))
    }

    @Test fun regionTagSuffixRules() {
        // 后缀判读：U1/U 美版、N 韩版、B 欧版、E 亚太版、0 国行（主关联）。
        assertEquals("国行", modelRegionTag("SM-S9260"))
        assertEquals("美版", modelRegionTag("SM-S926U"))
        assertEquals("美版", modelRegionTag("SM-S926U1"))
        assertEquals("韩版", modelRegionTag("SM-S926N"))
        assertEquals("欧版", modelRegionTag("SM-S926B"))
        assertEquals("亚太版", modelRegionTag("SM-S926E"))
        // Tab 代码同样按后缀判读。
        assertEquals("欧版", modelRegionTag("SM-X236B"))
        assertEquals("亚太版", modelRegionTag("SM-A556E"))
        // 不在标签集合（W 加拿大 / Q 日本）、无法确认的后缀（Z）、无后缀、非代码形状 → 无标签，不猜。
        assertEquals(null, modelRegionTag("SM-S926W"))
        assertEquals(null, modelRegionTag("SM-S926Q"))
        assertEquals(null, modelRegionTag("SM-S942Z"))
        assertEquals(null, modelRegionTag("SM-X210"))
        assertEquals(null, modelRegionTag("Galaxy S24+"))
        assertEquals(null, modelRegionTag("SC-51F"))
        assertEquals(null, modelRegionTag("S9260ZHS6EZK1")) // PDA 构建号不是型号代码
        assertEquals(null, modelRegionTag(""))
    }

    @Test fun extractModelCodeAndShortenBuilds() {
        // 完整 PDA 能切出型号代码；短号、文件名、裸代码各归其位。
        assertEquals("SM-S9260", extractModelCode("S9260ZHS6EZK1"))
        assertEquals("SM-S731B", extractModelCode("S731BXXU9CZIF"))
        assertEquals("SM-X210", extractModelCode("X210XXSCEZEB")) // 无地区后缀的平板代码
        assertEquals("SM-S926B", extractModelCode("SM-S926B"))
        assertEquals(null, extractModelCode("DZJ3"))
        assertEquals(null, extractModelCode("dfroot-android12-5.10.ko"))
        // 短形：完整 PDA 只留末 4 位，注脚保留；短号与代码原样。
        assertEquals("EZK1", shortBuildToken("S9260ZHS6EZK1"))
        assertEquals("CZIF", shortBuildToken("S731BXXU9CZIF"))
        assertEquals("EZEB（未经实测验证）", shortBuildToken("X210XXSCEZEB（未经实测验证）"))
        assertEquals("SM-S926B", shortBuildToken("SM-S926B"))
        assertEquals("DZJ3", shortBuildToken("DZJ3"))
    }

    @Test fun twoCharacterRegionSuffixStaysDistinctFromOtherVariants() {
        assertEquals("SM-S123U1", extractModelCode("SM-S123U1"))
        assertEquals("SM-S123U1", extractModelCode("S123U1UES1ABCD"))
        assertEquals("ABCD", shortBuildToken("S123U1UES1ABCD"))
        val shared = ToolModelEntry("Example device", listOf(ToolModelGroup("OneUI9", "SM-S123U SM-S123U1 SM-S123W")))
        assertEquals(listOf("SM-S123U", "SM-S123U1", "SM-S123W"), entryModelCodes(shared))
        assertEquals(null, resolveEntryCode(shared))
        assertEquals(listOf("OneUI9"), modelFitTokens(shared))
        val regional = ToolModelEntry("Example device（美版）", listOf(ToolModelGroup("OneUI9", "ABCD")), listOf("SM-S123U1"))
        assertEquals(listOf(regional.heading), modelSearchSuggestions(mapOf("tool-a" to listOf(regional)), "SM-S123U1").models)
    }

    @Test fun groupingRegroupsHitsByModelWithToolFits() {
        val hits = listOf(
            ModelSearchHit("tool-a", "工具甲", ToolModelEntry("Galaxy S24 Ultra China",
                listOf(ToolModelGroup("内核 6.1.145", "SM-S9280")))),
            ModelSearchHit("tool-a", "工具甲", ToolModelEntry("Galaxy S24+",
                listOf(ToolModelGroup("内核 6.1.157", "SM-S926B")))),
            ModelSearchHit("tool-b", "工具乙", ToolModelEntry("Galaxy S24 Ultra（国行）",
                listOf(ToolModelGroup("OneUI9", "DZJ3"), ToolModelGroup("", "S9280ZCS6DZF2 S9280ZCS6DZH3")))),
            ModelSearchHit("tool-b", "工具乙", ToolModelEntry("Galaxy S24+（台版）",
                listOf(ToolModelGroup("", "S9260ZHS6DZG1")))),
            ModelSearchHit("tool-c", "工具丙", ToolModelEntry("SM-S731B",
                listOf(
                    ToolModelGroup("内核 6.1.162-android14-11", "S731BXXU9CZIF S731BXXS9CZJ2 S731BXXUACZJC S731BXXSBCZK3"),
                    ToolModelGroup("内核 6.1.157-android14-11", "S731BXXS8BZG1"),
                ))),
        )
        val groups = groupModelHits(hits)
        // 归组顺序按命中先后；S9280 在两个工具里的条目（代码条目 + PDA 条目）合并成一块。
        assertEquals(listOf("SM-S9280", "SM-S926B", "SM-S9260", "SM-S731B"), groups.map { it.code })
        val ultra = groups[0]
        assertEquals("Galaxy S24 Ultra", ultra.name) // 各标题基名里最短的一个
        assertEquals("国行", ultra.region) // 0 后缀主标签
        assertEquals(listOf("tool-a", "tool-b"), ultra.tools.map { it.toolId })
        // 统一格式：固件按 One UI 版本分组、一版本一行，「OneUI 6」带空格。
        assertEquals(listOf("OneUI 6"), ultra.tools[0].firmwareLines) // 内核 6.1.145 → Android 14 → OneUI 6；构建位是裸代码不算构建
        // 工具乙：OneUI 组一行、无标签 PDA 组合成裸行。
        assertEquals(listOf("OneUI 9 DZJ3", "DZF2 DZH3"), ultra.tools[1].firmwareLines)
        val plusB = groups[1]
        assertEquals("Galaxy S24+", plusB.name)
        assertEquals("欧版", plusB.region)
        assertEquals(listOf("OneUI 6"), plusB.tools[0].firmwareLines)
        val plus0 = groups[2]
        assertEquals("Galaxy S24+", plus0.name) // 标题基名去掉地区括号注
        assertEquals("国行", plus0.region)
        assertEquals(listOf("DZG1"), plus0.tools[0].firmwareLines) // 完整 PDA 压成末 4 位短号
        val fe = groups[3]
        assertEquals("Galaxy S25 FE", fe.name) // ModelCodeNames 的营销名
        assertEquals("欧版", fe.region)
        assertEquals(
            listOf("OneUI 6 CZIF CZJ2 CZJC CZK3 BZG1"), // 两个 6.1 内核组同属 OneUI 6，并到同一行
            fe.tools[0].firmwareLines,
        )
    }

    @Test fun groupingMergesSameToolEntriesAndTruncatesLongBuildLists() {
        // 同一机型下同一工具的两个条目合并成一个工具块，组行拼接去重。
        val hits = listOf(
            ModelSearchHit("tool-a", "工具甲", ToolModelEntry("Galaxy S24 Ultra（国行）",
                listOf(ToolModelGroup("OneUI9", "DZJ3"), ToolModelGroup("", "S9280ZCS6DZF2 S9280ZCS6DZH3")))),
            ModelSearchHit("tool-a", "工具甲", ToolModelEntry("Galaxy S24 Ultra（港版/台版）",
                listOf(ToolModelGroup("", "S9280ZHS6DZE2 S9280ZHS6DZH3 S9280ZHS4CZA1")))),
            ModelSearchHit("tool-b", "工具乙", ToolModelEntry("Galaxy S22",
                listOf(ToolModelGroup("android12-5.10",
                    "S9010ZCSAGZB4 S9010ZCSBGZH3 S9010ZHSAGZB4 S9010ZHSBGZH3 S901BXXSNGZD7 S901BXXSOGZH3 S901EXXSDGZB6 S901EXXSEGZE3")))),
        )
        val groups = groupModelHits(hits)
        assertEquals(2, groups.size)
        val ultra = groups[0]
        assertEquals("SM-S9280", ultra.code)
        assertEquals(1, ultra.tools.size)
        assertEquals(listOf("OneUI 9 DZJ3", "DZF2 DZH3 DZE2 CZA1"), ultra.tools[0].firmwareLines)
        // 系列条目（构建行是多台机的 PDA）按标题成块、无单一代码；跨条目合并时
        // 同版本同构建去重（本例两条 S22 条目的构建去重后 5 个，不触发截断）。
        val s22 = groups[1]
        assertEquals("Galaxy S22", s22.name)
        assertEquals(null, s22.code)
        assertEquals(null, s22.region)
        assertEquals(listOf("OneUI 4 GZB4 GZH3 GZD7 GZB6 GZE3"), s22.tools[0].firmwareLines)
    }

    @Test fun headingRegionParsing() {
        assertEquals(listOf("国行"), headingRegionNames("Galaxy S25+（国行）"))
        assertEquals(listOf("港版", "台版"), headingRegionNames("Galaxy S24 Ultra（港版/台版）"))
        assertEquals(emptyList<String>(), headingRegionNames("按 KMI 匹配（预置模块）"))
        assertEquals("国行", headingRegionName("Galaxy S25+（国行）"))
        assertEquals(null, headingRegionName("Galaxy S24 Ultra（港版/台版）")) // 复合地区不冒充单一标签
        assertEquals("Galaxy S25+", stripHeadingRegion("Galaxy S25+（国行）"))
        assertEquals("按 KMI 匹配（预置模块）", stripHeadingRegion("按 KMI 匹配（预置模块）")) // 非地区括号注不动
    }

    @Test fun headingKeyedGroupResolvesRegionFromHeading() {
        val hits = listOf(
            ModelSearchHit("tool-a", "工具甲", ToolModelEntry("Galaxy S25+（国行）",
                listOf(ToolModelGroup("OneUI8.5", "CZG1")))),
        )
        val groups = groupModelHits(hits)
        assertEquals(1, groups.size)
        assertEquals("Galaxy S25+", groups[0].name) // 名字里不再留地区括号注
        assertEquals("SM-S9360", groups[0].code) // 条目自身只有短号 CZG1，代码由自建机型库按名+地区补全
        assertEquals("国行", groups[0].region) // 地区改走标签盒
        assertEquals(listOf("OneUI 8.5 CZG1"), groups[0].tools[0].firmwareLines)
    }

    @Test fun modelHeadingDisplayCases() {
        assertEquals("SM-S731B" to listOf("欧版"), modelHeadingDisplay("SM-S731B", showNames = false))
        assertEquals("Galaxy S25 FE" to listOf("欧版"), modelHeadingDisplay("SM-S731B", showNames = true))
        assertEquals("Galaxy S25+" to listOf("国行"), modelHeadingDisplay("Galaxy S25+（国行）", showNames = false))
        assertEquals("Galaxy S25+" to listOf("国行"), modelHeadingDisplay("Galaxy S25+（国行）", showNames = true))
        assertEquals("Galaxy S24 Ultra" to listOf("港版", "台版"), modelHeadingDisplay("Galaxy S24 Ultra（港版/台版）", showNames = true))
        assertEquals("Galaxy S22" to emptyList<String>(), modelHeadingDisplay("Galaxy S22", showNames = true))
    }
}
