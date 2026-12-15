package com.ichiyotsu.tokifonts

/**
 * 每个字体族支持的书写系统 / 语言 / 分类（给字体库筛选面板的语言与分类筛选用）。
 * 字段为 null = 未知：筛选未启用时不影响列表；对应筛选启用时，未知的族被排除。
 * 绝不猜测——只收有出处的条目，出处见每条注释与下面的总说明（2026-12-07 核对）：
 * - 苹果系（pingfang / sf-pro / new-york）：苹果官方定位 + 本应用目录说明（简体 SC /
 *   香港字形 / 西文无简体中文）。
 * - google-sans 两套：谷歌西文品牌字体，目录说明明确无简体中文，按拉丁/英语收。
 * - source-han 两套：Adobe 官方的简体中文版本（思源黑体/宋体的 SC/CN 版）。
 * - one-ui-sans：三星开发者官网 One UI Sans 页 Language Coverage——Latin 与 Korean。
 * - samsung-sans / samsung-sharp：三星西文家族，目录说明明确无专门简体中文。
 * - yahei / fangsong：微软雅黑（方正，简体界面黑体）与 Adobe 仿宋 Std，均为简体中文
 *   字体（含基本拉丁）。
 * - misans：小米官方 MiSans 页（hyperos.mi.com）字集表——主字体含简繁字表
 *   （汉仪简繁字表 / Big5）与拉丁分工；本库收的是中文版本。
 * - oppo-sans：汉仪字库官方《定制字体手册》OPPO Sans 条——支持文种列简体中文、
 *   繁体中文、拉丁、西里尔、希腊、阿拉伯、日文、韩文。
 * - harmony-sans：华为汉仪设计的简体可变字体（目录说明）。
 * - douyin-sans：抖音与方正的品牌黑体（简体中文品牌字体，含基本拉丁）。
 * - porsche-next：保时捷西文品牌字体（目录说明）。
 * - shanghai-modeng：汉唐文化城市主题字体（简体中文展示字；拉丁覆盖未核实，只收汉字）。
 * - cotton-pinyin：社区手写体，目录说明「带拼音」→ 书写系统收汉字与拉丁（拼音），
 *   语言未核实（null），分类按目录说明的「手写体」收手写。
 * - kangxi：康熙字典体，繁体字典字形；分类按目录说明的「手写字典体」收手写。
 * - genwanmin：源雲明體，目录说明明确为繁体明体 → 繁体 + 衬线（明体）。
 * - cubic-11：立方 11 号，台湾社区像素字体（繁体中文 + 拉丁）；分类无权威口径（null）。
 * - breeze-sans / canva-sans：两个仓库都只有名单、没有任何字体文件，覆盖无从核实，
 *   整体不收（查不到即未知）。
 */
data class FamilyLanguageInfo(
    val scripts: List<String>?,
    val languages: List<String>?,
    val category: String?,
)

val FamilyLanguageData: Map<String, FamilyLanguageInfo> = mapOf(
    "pingfang-sc" to FamilyLanguageInfo(listOf("汉字", "拉丁字母"), listOf("中文（简体）", "English"), "无衬线"),
    "pingfang-hk" to FamilyLanguageInfo(listOf("汉字", "拉丁字母"), listOf("中文（繁體）", "English"), "无衬线"),
    "sf-pro-display" to FamilyLanguageInfo(listOf("拉丁字母"), listOf("English"), "无衬线"),
    "sf-pro-rounded" to FamilyLanguageInfo(listOf("拉丁字母"), listOf("English"), "无衬线"),
    "new-york" to FamilyLanguageInfo(listOf("拉丁字母"), listOf("English"), "衬线"),
    "google-sans" to FamilyLanguageInfo(listOf("拉丁字母"), listOf("English"), "无衬线"),
    "google-sans-17" to FamilyLanguageInfo(listOf("拉丁字母"), listOf("English"), "无衬线"),
    "source-han-sans" to FamilyLanguageInfo(listOf("汉字", "拉丁字母"), listOf("中文（简体）"), "无衬线"),
    "source-han-serif" to FamilyLanguageInfo(listOf("汉字", "拉丁字母"), listOf("中文（简体）"), "衬线"),
    "one-ui-sans" to FamilyLanguageInfo(listOf("拉丁字母", "谚文"), listOf("English", "한국어"), "无衬线"),
    "samsung-sans" to FamilyLanguageInfo(listOf("拉丁字母"), listOf("English"), "无衬线"),
    "samsung-sharp" to FamilyLanguageInfo(listOf("拉丁字母"), listOf("English"), "无衬线"),
    "yahei" to FamilyLanguageInfo(listOf("汉字", "拉丁字母"), listOf("中文（简体）"), "无衬线"),
    "fangsong" to FamilyLanguageInfo(listOf("汉字", "拉丁字母"), listOf("中文（简体）"), "衬线"),
    "misans" to FamilyLanguageInfo(listOf("汉字", "拉丁字母"), listOf("中文（简体）", "中文（繁體）"), "无衬线"),
    "oppo-sans" to FamilyLanguageInfo(
        listOf("汉字", "拉丁字母", "西里尔字母", "希腊字母", "阿拉伯字母", "假名", "谚文"),
        listOf("中文（简体）", "中文（繁體）", "English", "Русский", "Ελληνικά", "العربية", "日本語", "한국어"),
        "无衬线",
    ),
    "harmony-sans" to FamilyLanguageInfo(listOf("汉字", "拉丁字母"), listOf("中文（简体）"), "无衬线"),
    "douyin-sans" to FamilyLanguageInfo(listOf("汉字", "拉丁字母"), listOf("中文（简体）"), "无衬线"),
    "porsche-next" to FamilyLanguageInfo(listOf("拉丁字母"), listOf("English"), "无衬线"),
    "shanghai-modeng" to FamilyLanguageInfo(listOf("汉字"), listOf("中文（简体）"), "展示"),
    "cotton-pinyin" to FamilyLanguageInfo(listOf("汉字", "拉丁字母"), null, "手写"),
    "kangxi" to FamilyLanguageInfo(listOf("汉字"), listOf("中文（繁體）"), "手写"),
    "genwanmin" to FamilyLanguageInfo(listOf("汉字"), listOf("中文（繁體）"), "衬线"),
    "cubic-11" to FamilyLanguageInfo(listOf("汉字", "拉丁字母"), listOf("中文（繁體）", "English"), null),
)

internal fun FontFamily.effectiveLanguageInfo(): FamilyLanguageInfo? =
    languageInfo ?: FamilyLanguageData[id]

/** 语言筛选的纯函数口径：某个筛选值启用时，未知（null）的族一律不算命中。 */
fun familyMatchesLanguageFilters(
    info: FamilyLanguageInfo?,
    script: String?,
    language: String?,
    category: String?,
): Boolean {
    if (script != null && info?.scripts?.contains(script) != true) return false
    if (language != null && info?.languages?.contains(language) != true) return false
    if (category != null && info?.category != category) return false
    return true
}
