package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 机型数据库完整性：代码唯一归属、名单机型地区齐全（有变体或明确标注不存在）、
 * 固件层只挂在数据库已有的代码上且构建号确实属于该代码；
 * 全部机型支持条目要么能解析出代码，要么在显式标记清单里（系列/KMI 级条目）。
 */
class ModelDatabaseTest {

    @Test
    fun `every code belongs to exactly one model`() {
        for (model in ModelDatabase) {
            for (variant in model.variants) {
                for (code in variant.codes) {
                    val owner = ModelDatabaseByCode[code]
                    assertNotNull("数据库按代码索引缺失：$code", owner)
                    assertEquals(
                        "代码 $code 被 ${owner!!.model.name} 与 ${model.name} 重复占用",
                        model.name, owner.model.name,
                    )
                }
            }
        }
    }

    @Test
    fun `roster models account for every region`() {
        val roster = listOf(
            "Galaxy S24", "Galaxy S24+", "Galaxy S24 Ultra", "Galaxy S24 FE",
            "Galaxy S25", "Galaxy S25+", "Galaxy S25 Ultra", "Galaxy S25 FE", "Galaxy S25 Edge",
            "Galaxy S26", "Galaxy S26+", "Galaxy S26 Ultra", "Galaxy S26 FE",
            "Galaxy Z Fold 7", "Galaxy Z Fold 8", "Galaxy Z Fold 8 Ultra",
            "Galaxy Z Flip 7", "Galaxy Z Flip 8",
        )
        for (name in roster) {
            val model = ModelDatabase.firstOrNull { it.name == name }
            assertNotNull("名单机型缺失：$name", model)
            val covered = model!!.variants.map { it.region }.toSet() + model.absentRegions
            assertEquals(
                "$name 未交代的地区：${ModelRegion.entries.toSet() - covered}",
                ModelRegion.entries.toSet(), covered,
            )
        }
    }

    @Test
    fun `shared zero codes carry the sharing note`() {
        // 0 后缀代码由国行/港版/台版共享：三个地区行都指向同一代码。
        val s24 = ModelDatabase.first { it.name == "Galaxy S24" }
        val byRegion = s24.variants.associateBy { it.region }
        assertEquals(listOf("SM-S9210"), byRegion.getValue(ModelRegion.CN).codes)
        assertEquals(listOf("SM-S9210"), byRegion.getValue(ModelRegion.HK).codes)
        assertEquals(listOf("SM-S9210"), byRegion.getValue(ModelRegion.TW).codes)
    }

    @Test
    fun `firmware layer keys and builds are consistent`() {
        assertTrue("固件层不应为空", ModelFirmware.isNotEmpty())
        for ((code, groups) in ModelFirmware) {
            assertNotNull("固件代码不在身份数据库中：$code", ModelDatabaseByCode[code])
            val prefix = code.filter { it.isLetterOrDigit() }.removePrefix("SM")
            for ((version, builds) in groups) {
                assertTrue("空版本组：$code / $version", builds.isNotEmpty())
                for (build in builds) {
                    assertTrue(
                        "构建 $build 不属于代码 $code",
                        build.startsWith(prefix),
                    )
                }
            }
        }
    }

    @Test
    fun `every support entry resolves a code or is explicitly flagged`() {
        val unresolved = mutableListOf<String>()
        for ((toolId, entries) in ToolModelSupport) {
            for (entry in entries) {
                if (supportEntryDisplay(entry).code == null) {
                    unresolved += "$toolId :: ${entry.heading}"
                }
            }
        }
        assertEquals(
            "未解析代码的条目（新增条目缺代码时在此登记并说明）：\n" + unresolved.joinToString("\n"),
            FLAGGED_UNRESOLVED, unresolved.toSet(),
        )
        assertEquals(FLAGGED_UNRESOLVED.size, unresolved.size)
    }

    companion object {
        /**
         * 按设计无法解析单一代码的条目：系列级条目（一行覆盖整个系列的多个代码）、
         * 无地区限定的多代码机型条目（同一机型在各地区是不同代码，标题没写地区）、
         * 「其他」聚合条目（横跨多个其他地区代码）与 KMI 级条目（按内核版本匹配、
         * 与具体机型代码无关）。新增同类条目时登记于此。
         */
        val FLAGGED_UNRESOLVED: Set<String> = setOf(
            "rootmygalaxy :: Galaxy S25 series",
            "rootmygalaxy :: Galaxy A56 5G",
            "rootmygalaxy :: Galaxy S23 Ultra",
            "rootmygalaxy :: Galaxy Z Fold 7",
            "rootmygalaxy :: Galaxy S24 Ultra",
            "ghostsam :: Galaxy S22",
            "ghostsam :: Galaxy S26",
            "ghostsam :: Galaxy Z Fold8",
            "ghostsam :: dirtyfrag（按 KMI 匹配）",
            "rootmygalaxy-next :: Galaxy S25 series",
            "rootmygalaxy-next :: Galaxy A56 5G",
            "rootmygalaxy-next :: Galaxy S23 Ultra",
            "rootmygalaxy-next :: Galaxy Z Fold 7",
            "rootmygalaxy-next :: Galaxy S24 Ultra",
            "root-my-s24 :: Galaxy S24 Ultra（美版/加版）",
            "rootmygalaxy-ultra :: Galaxy S26 Ultra（其他地区/运营商版本）",
            "dirtyfrag :: 按 KMI 匹配（预置模块）",
            "galaxycrash :: 按 KMI 匹配（预置模块）",
        )
    }
}
