package com.ichiyotsu.tokifonts

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * UI 图标映射：Symbol 的名字 → material-icons-extended 的 `Icons.Rounded.*`
 * 矢量图标，与 TokiMusic 同一套图标源（细描边矢量）。
 *
 * 为什么不用原来的 Material Symbols Rounded 字体：字体文件本身没配错
 *（FILL 默认 0 是描边态、这份字体根本没有 GRAD 轴、wght 上轮已降到
 * 300），但 Symbols 的字形轮廓天生比 Icons 矢量集画得粗——同一名义字重
 * 下笔画明显更厚，用户真机上仍觉「粗」。换成矢量源才与 TokiMusic 的
 * 观感一致。名字清单是全 App 所有能到达 [Symbol] 的字面量（顶栏、底栏、
 * 按钮、列表、设置），逐个都有 Rounded 对应；表里没有的名字由 [Symbol]
 * 回退到字体字形（最细可用字重），新增图标时先往这张表里补。
 */
val RoundedIconByName: Map<String, ImageVector> = mapOf(
    "arrow_back" to Icons.AutoMirrored.Rounded.ArrowBack,
    "arrow_drop_down" to Icons.Rounded.ArrowDropDown,
    "arrow_drop_up" to Icons.Rounded.ArrowDropUp,
    "chevron_right" to Icons.Rounded.ChevronRight,
    "close" to Icons.Rounded.Close,
    "download" to Icons.Rounded.Download,
    "downloading" to Icons.Rounded.Downloading,
    "expand_less" to Icons.Rounded.ExpandLess,
    "expand_more" to Icons.Rounded.ExpandMore,
    "folder_open" to Icons.Rounded.FolderOpen,
    "grid_view" to Icons.Rounded.GridView,
    "language" to Icons.Rounded.Language,
    "menu" to Icons.Rounded.Menu,
    "menu_book" to Icons.Rounded.MenuBook,
    "more_vert" to Icons.Rounded.MoreVert,
    "palette" to Icons.Rounded.Palette,
    "restart_alt" to Icons.Rounded.RestartAlt,
    "search" to Icons.Rounded.Search,
    "settings" to Icons.Rounded.Settings,
    "science" to Icons.Rounded.Science,
    "storage" to Icons.Rounded.Storage,
    "info" to Icons.Rounded.Info,
    "description" to Icons.Rounded.Description,
    "smartphone" to Icons.Rounded.Smartphone,
    "text_fields" to Icons.Rounded.TextFields,
    "tune" to Icons.Rounded.Tune,
    "view_list" to Icons.Rounded.ViewList,
)
