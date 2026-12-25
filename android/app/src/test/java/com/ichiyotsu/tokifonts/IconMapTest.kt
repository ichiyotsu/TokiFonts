package com.ichiyotsu.tokifonts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class IconMapTest {
    /**
     * 全 App 能到达 Symbol 的图标名（顶栏、底栏、按钮、列表、设置的字面量）
     * 必须个个都有 Icons.Rounded 矢量对应——漏一个就会悄悄回退到粗笔画的
     * Symbols 字体字形。新增 Symbol 调用时把新名字加进这份清单。
     */
    @Test
    fun everyUiIconNameHasRoundedVector() {
        val names = listOf(
            "arrow_back", "arrow_drop_down", "arrow_drop_up", "chevron_right",
            "close", "download", "downloading", "expand_less", "expand_more",
            "folder_open", "grid_view", "language", "menu", "menu_book",
            "more_vert", "palette", "restart_alt", "search", "settings",
            "smartphone", "text_fields", "tune", "view_list",
            "science", "storage", "info", "description",
        )
        names.forEach { name ->
            assertNotNull("缺少 Rounded 矢量映射: $name", RoundedIconByName[name])
        }
        assertEquals(names.size, RoundedIconByName.size)
    }
}
