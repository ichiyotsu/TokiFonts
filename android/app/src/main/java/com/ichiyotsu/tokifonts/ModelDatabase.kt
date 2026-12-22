package com.ichiyotsu.tokifonts

/**
 * 自建机型库（构建时写死，不走运行时网络）：系列 / 营销名 / 分地区型号代码。
 * 这是应用内定型号代码的权威来源——机型支持条目自身数据定不到代码时按名+地区
 * 来这里补（见 InstallSolutions.resolveEntryCode）；固件层（代码 → One UI 版本 →
 * 构建号）在 ModelFirmwareData.kt，同样只收录公开发布过的真实构建。
 *
 * 地区口径（用户定的 11 个）：国行 / 港版 / 台版 / 韩版 / 美版 / 欧版 / 亚太版 /
 * 澳洲版 / 全球版 / 其他 / 运营商版。同一物理代码被多个地区共用时，每个地区各记
 * 一条变体、指向同一代码并在 note 里写明共用（如 0 系代码国行/港版/台版共用；
 * B 系代码欧版/全球版/澳洲版共用）——共用是事实，不为凑地区造代码。某地区对某
 * 机型不存在时不记变体（见 GalaxyModel.absentRegions 里明确标「不存在」的地区），
 * 绝不用猜的代码填。
 *
 * 后缀 → 地区的既定判读（与 modelRegionTag 同源，核对自 iFixit 机型表与固件站
 * 的市场标注）：0 = 国行（0 系硬件国行/港版/台版共用，显示主标签取国行）、
 * B = 欧版（国际版代码，澳洲亦用此代码）、E = 亚太版、N = 韩版、U/U1 = 美版
 * （U 为运营商版、U1 为解锁版）、W = 加拿大（用户地区集合里没有加拿大，归
 * 「其他」并注明）、Q/SC-/SCG = 日本（运营商版，SC 为 docomo 系、SCG 为 au 系）、
 * C = 日本 Rakuten Mobile、Z = 日本 SoftBank（同属运营商版；S26 系与
 * Flip 8 的代码页直接标注，其余机型按同一后缀体系归类）。
 */
enum class ModelRegion(val label: String) {
    CN("国行"),
    HK("港版"),
    TW("台版"),
    KR("韩版"),
    US("美版"),
    EU("欧版"),
    APAC("亚太版"),
    AU("澳洲版"),
    GLOBAL("全球版"),
    OTHER("其他"),
    CARRIER("运营商版"),
}

/** 一个地区变体：该地区卖的型号代码（可多个，如美版 U 与 U1 并存一地）。 */
data class ModelVariant(val region: ModelRegion, val codes: List<String>, val note: String? = null)

/**
 * 一台机型：营销名 + 分地区变体 + 明确不存在的地区集合。
 * [absentRegions] 只列已核实「该地区没有这个机型」的地区；既不在 variants 也不在
 * absentRegions 的地区表示尚未核实（非名单机型允许），名单机型（S24/S25/S26 系、
 * Fold 7/8、Flip 7/8）应做到每个地区要么有变体、要么在 absentRegions 里。
 */
data class GalaxyModel(
    val series: String,
    val name: String,
    val variants: List<ModelVariant>,
    val absentRegions: Set<ModelRegion> = emptySet(),
)

/** 一个代码在库里的归属：哪台机、哪个地区变体。 */
data class ModelCodeOwner(val model: GalaxyModel, val variant: ModelVariant)

/** 0 系共用变体组（国行/港版/台版同码）。 */
private fun zeroFamily(code: String): List<ModelVariant> = listOf(
    ModelVariant(ModelRegion.CN, listOf(code)),
    ModelVariant(ModelRegion.HK, listOf(code), "与国行共用同一型号代码（0 系硬件）"),
    ModelVariant(ModelRegion.TW, listOf(code), "与国行共用同一型号代码（0 系硬件）"),
)

/** B 系共用变体组（欧版/全球版/澳洲版同码）。 */
private fun bFamily(code: String): List<ModelVariant> = listOf(
    ModelVariant(ModelRegion.EU, listOf(code)),
    ModelVariant(ModelRegion.GLOBAL, listOf(code), "全球版（国际版）与欧版共用同一型号代码"),
    ModelVariant(ModelRegion.AU, listOf(code), "澳洲版与欧版共用同一型号代码，区别在 CSC"),
)

/** 美版变体（U 运营商 + U1 解锁，同属美版地区）。 */
private fun usFamily(codes: List<String>): ModelVariant =
    ModelVariant(ModelRegion.US, codes, "U 为美国运营商版、U1 为美国解锁版")

/** 加拿大变体：用户地区集合里没有加拿大，归「其他」并注明。 */
private fun canadaVariant(code: String): ModelVariant =
    ModelVariant(ModelRegion.OTHER, listOf(code), "加拿大版")

/** 日本运营商变体（Q / SC- / SCG 代码）。 */
private fun japanCarrierVariant(codes: List<String>): ModelVariant =
    ModelVariant(ModelRegion.CARRIER, codes, "日本运营商版（SC 为 docomo 系、SCG 为 au 系）")

val ModelDatabase: List<GalaxyModel> = listOf(
    // ---------- Galaxy S24 系（出厂 One UI 6.1） ----------
    GalaxyModel(
        "Galaxy S24 系", "Galaxy S24",
        zeroFamily("SM-S9210") + bFamily("SM-S921B") + listOf(
            ModelVariant(ModelRegion.APAC, listOf("SM-S921E")),
            ModelVariant(ModelRegion.KR, listOf("SM-S921N")),
            usFamily(listOf("SM-S921U", "SM-S921U1")),
            canadaVariant("SM-S921W"),
        ),
        absentRegions = setOf(ModelRegion.CARRIER),
    ),
    GalaxyModel(
        "Galaxy S24 系", "Galaxy S24+",
        zeroFamily("SM-S9260") + bFamily("SM-S926B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-S926N")),
            usFamily(listOf("SM-S926U", "SM-S926U1")),
            canadaVariant("SM-S926W"),
        ),
        absentRegions = setOf(ModelRegion.APAC, ModelRegion.CARRIER),
    ),
    GalaxyModel(
        "Galaxy S24 系", "Galaxy S24 Ultra",
        zeroFamily("SM-S9280") + bFamily("SM-S928B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-S928N")),
            usFamily(listOf("SM-S928U", "SM-S928U1")),
            canadaVariant("SM-S928W"),
        ),
        absentRegions = setOf(ModelRegion.APAC, ModelRegion.CARRIER),
    ),
    GalaxyModel(
        "Galaxy S24 系", "Galaxy S24 FE",
        zeroFamily("SM-S7210") + bFamily("SM-S721B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-S721N")),
            usFamily(listOf("SM-S721U", "SM-S721U1")),
            canadaVariant("SM-S721W"),
        ),
        absentRegions = setOf(ModelRegion.APAC, ModelRegion.CARRIER),
    ),
    // ---------- Galaxy S25 系（出厂 One UI 7） ----------
    GalaxyModel(
        "Galaxy S25 系", "Galaxy S25",
        zeroFamily("SM-S9310") + bFamily("SM-S931B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-S931N")),
            usFamily(listOf("SM-S931U", "SM-S931U1")),
            canadaVariant("SM-S931W"),
            japanCarrierVariant(listOf("SM-S931Q", "SC-51F", "SCG31")),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-S931Z"), "日本（SoftBank）运营商版"),
        ),
        absentRegions = setOf(ModelRegion.APAC),
    ),
    GalaxyModel(
        "Galaxy S25 系", "Galaxy S25+",
        zeroFamily("SM-S9360") + bFamily("SM-S936B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-S936N")),
            usFamily(listOf("SM-S936U", "SM-S936U1")),
            canadaVariant("SM-S936W"),
        ),
        absentRegions = setOf(ModelRegion.APAC, ModelRegion.CARRIER),
    ),
    GalaxyModel(
        "Galaxy S25 系", "Galaxy S25 Ultra",
        zeroFamily("SM-S9380") + bFamily("SM-S938B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-S938N")),
            usFamily(listOf("SM-S938U", "SM-S938U1")),
            canadaVariant("SM-S938W"),
            japanCarrierVariant(listOf("SM-S938Q", "SC-52F", "SCG32")),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-S938Z"), "日本（SoftBank）运营商版"),
        ),
        absentRegions = setOf(ModelRegion.APAC),
    ),
    GalaxyModel(
        "Galaxy S25 系", "Galaxy S25 Edge",
        zeroFamily("SM-S9370") + bFamily("SM-S937B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-S937N")),
            usFamily(listOf("SM-S937U", "SM-S937U1")),
            canadaVariant("SM-S937W"),
        ),
        absentRegions = setOf(ModelRegion.APAC, ModelRegion.CARRIER),
    ),
    GalaxyModel(
        "Galaxy S25 系", "Galaxy S25 FE",
        bFamily("SM-S731B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-S731N")),
            usFamily(listOf("SM-S731U", "SM-S731U1")),
            canadaVariant("SM-S731W"),
        ),
        absentRegions = setOf(ModelRegion.CN, ModelRegion.HK, ModelRegion.TW, ModelRegion.APAC, ModelRegion.CARRIER),
    ),
    // ---------- Galaxy S26 系（出厂 One UI 8.5） ----------
    GalaxyModel(
        "Galaxy S26 系", "Galaxy S26",
        zeroFamily("SM-S9420") + bFamily("SM-S942B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-S942N")),
            usFamily(listOf("SM-S942U", "SM-S942U1")),
            canadaVariant("SM-S942W"),
            japanCarrierVariant(listOf("SM-S942Q", "SC-51G")),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-S942C"), "日本（Rakuten Mobile）运营商版"),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-S942Z"), "日本（SoftBank）运营商版"),
        ),
        absentRegions = setOf(ModelRegion.APAC),
    ),
    GalaxyModel(
        "Galaxy S26 系", "Galaxy S26+",
        zeroFamily("SM-S9470") + bFamily("SM-S947B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-S947N")),
            usFamily(listOf("SM-S947U", "SM-S947U1")),
            canadaVariant("SM-S947W"),
            japanCarrierVariant(listOf("SM-S947Q", "SC-52G")),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-S947C"), "日本（Rakuten Mobile）运营商版"),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-S947Z"), "日本（SoftBank）运营商版"),
        ),
        absentRegions = setOf(ModelRegion.APAC),
    ),
    GalaxyModel(
        "Galaxy S26 系", "Galaxy S26 Ultra",
        zeroFamily("SM-S9480") + bFamily("SM-S948B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-S948N")),
            usFamily(listOf("SM-S948U", "SM-S948U1")),
            canadaVariant("SM-S948W"),
            japanCarrierVariant(listOf("SM-S948Q", "SC-53G", "SCG37")),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-S948C"), "日本（Rakuten Mobile）运营商版"),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-S948Z"), "日本（SoftBank）运营商版"),
        ),
        absentRegions = setOf(ModelRegion.APAC),
    ),
    GalaxyModel(
        "Galaxy S26 系", "Galaxy S26 FE",
        bFamily("SM-S741B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-S741N")),
            usFamily(listOf("SM-S741U", "SM-S741U1")),
            canadaVariant("SM-S741W"),
        ),
        absentRegions = setOf(ModelRegion.CN, ModelRegion.HK, ModelRegion.TW, ModelRegion.APAC, ModelRegion.CARRIER),
    ),
    // ---------- Galaxy Z Fold / Flip ----------
    GalaxyModel(
        "Galaxy Z 系", "Galaxy Z Fold 7",
        zeroFamily("SM-F9660") + bFamily("SM-F966B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-F966N")),
            usFamily(listOf("SM-F966U", "SM-F966U1")),
            canadaVariant("SM-F966W"),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-F966Z"), "日本（SoftBank）运营商版"),
            japanCarrierVariant(listOf("SM-F966Q", "SC-56F", "SCG34")),
        ),
        absentRegions = setOf(ModelRegion.APAC),
    ),
    GalaxyModel(
        "Galaxy Z 系", "Galaxy Z Fold 8",
        zeroFamily("SM-F9710") + bFamily("SM-F971B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-F971N")),
            usFamily(listOf("SM-F971U", "SM-F971U1")),
            canadaVariant("SM-F971W"),
            japanCarrierVariant(listOf("SM-F971Q")),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-F971C"), "日本（Rakuten Mobile）运营商版"),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-F971Z"), "日本（SoftBank）运营商版"),
        ),
        absentRegions = setOf(ModelRegion.APAC, ModelRegion.CARRIER),
    ),
    GalaxyModel(
        "Galaxy Z 系", "Galaxy Z Fold 8 Ultra",
        zeroFamily("SM-F9760") + bFamily("SM-F976B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-F976N")),
            usFamily(listOf("SM-F976U", "SM-F976U1")),
            canadaVariant("SM-F976W"),
            japanCarrierVariant(listOf("SM-F976Q")),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-F976C"), "日本（Rakuten Mobile）运营商版"),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-F976Z"), "日本（SoftBank）运营商版"),
        ),
        absentRegions = setOf(ModelRegion.APAC, ModelRegion.CARRIER),
    ),
    GalaxyModel(
        "Galaxy Z 系", "Galaxy Z Flip 7",
        zeroFamily("SM-F7660") + bFamily("SM-F766B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-F766N")),
            usFamily(listOf("SM-F766U", "SM-F766U1")),
            canadaVariant("SM-F766W"),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-F766Z"), "日本（SoftBank）运营商版"),
            japanCarrierVariant(listOf("SM-F766Q", "SC-55F", "SCG35")),
        ),
        absentRegions = setOf(ModelRegion.APAC),
    ),
    GalaxyModel(
        "Galaxy Z 系", "Galaxy Z Flip 8",
        zeroFamily("SM-F7760") + bFamily("SM-F776B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-F776N")),
            usFamily(listOf("SM-F776U", "SM-F776U1")),
            canadaVariant("SM-F776W"),
            ModelVariant(ModelRegion.CARRIER, listOf("SM-F776Z"), "日本（SoftBank）运营商版"),
        ),
        absentRegions = setOf(ModelRegion.APAC),
    ),
    // ---------- 名单外但在机型支持数据里出现的机型（身份层，变体只记数据里有据的代码） ----------
    GalaxyModel(
        "Galaxy S22 系", "Galaxy S22",
        zeroFamily("SM-S9010") + bFamily("SM-S901B") + listOf(
            ModelVariant(ModelRegion.APAC, listOf("SM-S901E")),
            ModelVariant(ModelRegion.KR, listOf("SM-S901N")),
            usFamily(listOf("SM-S901U", "SM-S901U1")),
            canadaVariant("SM-S901W"),
        ),
    ),
    GalaxyModel(
        "Galaxy S22 系", "Galaxy S22+",
        zeroFamily("SM-S9060") + bFamily("SM-S906B") + listOf(
            ModelVariant(ModelRegion.APAC, listOf("SM-S906E")),
            ModelVariant(ModelRegion.KR, listOf("SM-S906N")),
            usFamily(listOf("SM-S906U", "SM-S906U1")),
            canadaVariant("SM-S906W"),
        ),
    ),
    GalaxyModel(
        "Galaxy S22 系", "Galaxy S22 Ultra",
        zeroFamily("SM-S9080") + bFamily("SM-S908B") + listOf(
            ModelVariant(ModelRegion.APAC, listOf("SM-S908E")),
            ModelVariant(ModelRegion.KR, listOf("SM-S908N")),
            usFamily(listOf("SM-S908U", "SM-S908U1")),
            canadaVariant("SM-S908W"),
        ),
    ),
    GalaxyModel(
        "Galaxy S23 系", "Galaxy S23",
        listOf(ModelVariant(ModelRegion.US, listOf("SM-S911U1"), "仅美国解锁版（无运营商 U 版）")),
    ),
    GalaxyModel(
        "Galaxy S23 系", "Galaxy S23 Ultra",
        zeroFamily("SM-S9180") + bFamily("SM-S918B") + listOf(
            ModelVariant(ModelRegion.KR, listOf("SM-S918N")),
            usFamily(listOf("SM-S918U", "SM-S918U1")),
            canadaVariant("SM-S918W"),
            japanCarrierVariant(listOf("SM-S918Q")),
        ),
    ),
    GalaxyModel(
        "Galaxy S21 系", "Galaxy S21 FE 5G",
        bFamily("SM-G990B"),
    ),
    GalaxyModel(
        "Galaxy Z 系", "Galaxy Z Fold4",
        listOf(ModelVariant(ModelRegion.CN, listOf("SM-F9360"))),
    ),
    GalaxyModel(
        "Galaxy Z 系", "Galaxy Z Fold5",
        bFamily("SM-F946B"),
    ),
    GalaxyModel(
        "Galaxy Z 系", "Galaxy Z Fold6",
        zeroFamily("SM-F9560") + listOf(
            ModelVariant(ModelRegion.CN, listOf("SM-F9580")),
            ModelVariant(ModelRegion.KR, listOf("SM-F956N")),
        ),
    ),
    GalaxyModel(
        "Galaxy Z 系", "Galaxy Z Flip6",
        listOf(ModelVariant(ModelRegion.KR, listOf("SM-F741N"))),
    ),
    GalaxyModel(
        "心系天下 W 系", "Galaxy W25",
        listOf(ModelVariant(ModelRegion.CN, listOf("SM-W9025"))),
    ),
    GalaxyModel(
        "心系天下 W 系", "Galaxy W26",
        listOf(ModelVariant(ModelRegion.CN, listOf("SM-W9026"))),
    ),
    GalaxyModel(
        "心系天下 W 系", "心系天下 W23",
        listOf(ModelVariant(ModelRegion.CN, listOf("SM-W9023"))),
    ),
    GalaxyModel(
        "Galaxy A 系", "Galaxy A53 5G",
        listOf(ModelVariant(ModelRegion.APAC, listOf("SM-A536E"))),
    ),
    GalaxyModel(
        "Galaxy A 系", "Galaxy A56 5G",
        zeroFamily("SM-A5660") + bFamily("SM-A566B") + listOf(
            ModelVariant(ModelRegion.APAC, listOf("SM-A566E")),
            ModelVariant(ModelRegion.KR, listOf("SM-A566S")),
            ModelVariant(ModelRegion.US, listOf("SM-A566U1")),
            canadaVariant("SM-A566W"),
        ),
    ),
    GalaxyModel(
        "Galaxy A 系", "Galaxy A36 5G",
        listOf(canadaVariant("SM-A366W")),
    ),
    GalaxyModel(
        "Galaxy A 系", "Galaxy A37 5G",
        bFamily("SM-A376B"),
    ),
    GalaxyModel(
        "Galaxy A 系", "Galaxy A55 5G",
        bFamily("SM-A556B") + listOf(ModelVariant(ModelRegion.APAC, listOf("SM-A556E"))),
    ),
    GalaxyModel(
        "Galaxy A 系", "Galaxy A57 5G",
        bFamily("SM-A576B"),
    ),
    GalaxyModel(
        "Galaxy A 系", "Galaxy A34",
        listOf(ModelVariant(ModelRegion.OTHER, listOf("SM-A346M"), "M 后缀地区未在公开资料中确认")),
    ),
    GalaxyModel(
        "Galaxy A 系", "Galaxy A17 5G",
        listOf(ModelVariant(ModelRegion.OTHER, listOf("SM-S176V"), "V 后缀为美国运营商定制代码")),
    ),
    GalaxyModel(
        "Galaxy Tab 系", "Galaxy Tab S9",
        listOf(ModelVariant(ModelRegion.OTHER, listOf("SM-X710"), "Wi-Fi 版无地区后缀")),
    ),
    GalaxyModel(
        "Galaxy Tab 系", "Galaxy Tab S9 Ultra",
        bFamily("SM-X916B"),
    ),
    GalaxyModel(
        "Galaxy Tab 系", "Galaxy Tab A9+",
        listOf(ModelVariant(ModelRegion.OTHER, listOf("SM-X210"), "Wi-Fi 版无地区后缀")),
    ),
    GalaxyModel(
        "Galaxy Tab 系", "Galaxy Tab A11+ 5G",
        bFamily("SM-X236B"),
    ),
    GalaxyModel(
        "Galaxy Tab 系", "Galaxy Tab S11",
        listOf(ModelVariant(ModelRegion.OTHER, listOf("SM-X730"), "Wi-Fi 版无地区后缀")),
    ),
)

/** 代码 → 归属（机型 + 地区变体）：同一代码只应归属一台机型；地区共用是同机多变体指向同码，不算冲突。 */
val ModelDatabaseByCode: Map<String, ModelCodeOwner> = run {
    val map = mutableMapOf<String, ModelCodeOwner>()
    for (model in ModelDatabase) {
        for (variant in model.variants) {
            for (code in variant.codes) {
                val prev = map[code]
                if (prev == null || prev.model === model) {
                    if (prev == null) map[code] = ModelCodeOwner(model, variant)
                }
            }
        }
    }
    map
}

/** 某型号代码的固件表（One UI 版本 → 构建号列表，新到旧）：走 [ModelDb] 当前快照（内置数据在 ModelFirmwareData.kt，只收录公开发布过的真实构建；联网更新后以远端新版为准）。 */
fun modelFirmware(code: String): Map<String, List<String>> = ModelDb.firmware(code)
