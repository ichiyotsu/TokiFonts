package com.ichiyotsu.tokifonts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/**
 * 共享机型/固件库（标准版 TokiFonts 与 Pro 共建的一份数据库）：
 * 机型 → 地区代码 → OneUI 版本 → 构建号列表。
 *
 * 内置副本 = [ModelDatabase] + [ModelFirmware]（随包发布，离线永远可用）；
 * 联网副本发布在 TokiFontsResource 仓库 `modeldb/v1.json`，App 进入
 * 机型支持 / 固件选择时静默拉取（见 FontsViewModel.refreshModelDb），
 * 版本号严格更高才替换并缓存到本地；拉取/解析失败一律静默沿用当前副本，
 * 任何页面都不因没网而缺数据。导出的 JSON 由 ModelDbExportTest 从内置
 * 数据生成（`~/workspace/work/modeldb-shared/modeldb-v1.json`），两端共用
 * 同一份 schema：本文件的 [exportJson] 写、[parseJson] 读。
 */
object ModelDb {
    const val SCHEMA = "tokifonts-modeldb"
    const val BUILTIN_VERSION = 1
    const val BUILTIN_UPDATED_AT = "2026-12-08"
    const val REMOTE_URL =
        "https://raw.githubusercontent.com/ichiyotsu/TokiFontsResource/main/modeldb/v1.json"
    const val CACHE_FILE_NAME = "modeldb-v1-cached.json"

    /** 一份完整的库快照：版本号 + 更新日期 + 机型层 + 固件层。 */
    data class Snapshot(
        val version: Int,
        val updatedAt: String,
        val models: List<GalaxyModel>,
        val firmware: Map<String, Map<String, List<String>>>,
    ) {
        /** 代码 → 归属（机型 + 地区变体）；同码只归一台机（与内置口径一致）。 */
        val byCode: Map<String, ModelCodeOwner> = run {
            val map = mutableMapOf<String, ModelCodeOwner>()
            for (model in models) {
                for (variant in model.variants) {
                    for (code in variant.codes) {
                        if (code !in map) map[code] = ModelCodeOwner(model, variant)
                    }
                }
            }
            map
        }
    }

    val builtin = Snapshot(BUILTIN_VERSION, BUILTIN_UPDATED_AT, ModelDatabase, ModelFirmware)

    /** 当前生效的快照（Compose 状态：换库后读它的页面自动重组）。 */
    var snapshot by mutableStateOf(builtin)
        private set

    fun models(): List<GalaxyModel> = snapshot.models

    fun firmware(code: String): Map<String, List<String>> = snapshot.firmware[code].orEmpty()

    fun ownerOf(code: String): ModelCodeOwner? = snapshot.byCode[code.trim().uppercase()]

    /** 候选版本号严格高于当前才替换；替换了返回 true。 */
    fun useIfNewer(candidate: Snapshot): Boolean {
        if (candidate.version <= snapshot.version) return false
        snapshot = candidate
        return true
    }

    /** 单测清理钩子：把生效快照还原为内置副本。 */
    internal fun resetToBuiltin() {
        snapshot = builtin
    }

    // ============================ 导出（写） ============================

    /**
     * 把机型层 + 固件层序列化成共享 JSON（modeldb/v1.json 的格式）。
     * 固件代码按字母序、版本按新到旧排，构建号保留原序（新到旧），
     * 让文件 diff 稳定、人工可读。
     */
    fun exportJson(
        models: List<GalaxyModel>,
        firmware: Map<String, Map<String, List<String>>>,
        version: Int,
        updatedAt: String,
    ): String {
        val root = JSONObject()
        root.put("schema", SCHEMA)
        root.put("version", version)
        root.put("updatedAt", updatedAt)
        val modelsJson = JSONArray()
        for (model in models) {
            val modelJson = JSONObject()
            modelJson.put("series", model.series)
            modelJson.put("name", model.name)
            val variantsJson = JSONArray()
            for (variant in model.variants) {
                val variantJson = JSONObject()
                variantJson.put("region", variant.region.name)
                variantJson.put("codes", JSONArray(variant.codes))
                if (variant.note != null) variantJson.put("note", variant.note)
                variantsJson.put(variantJson)
            }
            modelJson.put("variants", variantsJson)
            if (model.absentRegions.isNotEmpty()) {
                modelJson.put("absentRegions", JSONArray(model.absentRegions.map { it.name }.sorted()))
            }
            modelsJson.put(modelJson)
        }
        root.put("models", modelsJson)
        val firmwareJson = JSONObject()
        for (code in firmware.keys.sorted()) {
            val versions = firmware[code].orEmpty()
            val versionsJson = JSONObject()
            val orderedVersions = versions.keys.sortedWith(
                compareByDescending { versionSortKey(it) },
            )
            for (version in orderedVersions) {
                versionsJson.put(version, JSONArray(versions[version].orEmpty()))
            }
            firmwareJson.put(code, versionsJson)
        }
        root.put("firmware", firmwareJson)
        return root.toString(2)
    }

    /** OneUI 版本排序键（零填充后字符串可比大小），与固件选择页同口径。 */
    private fun versionSortKey(version: String): String =
        version.split('.').joinToString(".") { it.padStart(4, '0') }

    // ============================ 解析（读） ============================

    /**
     * 解析共享 JSON；结构或字段任何一处不合 schema 就返回 null（整份拒绝，
     * 调用方沿用当前副本）。校验口径：schema 标记对、version 为正整数、
     * models 非空且每台有名字与至少一个变体、变体的地区必须是已知枚举、
     * 代码非空；firmware 必须是「代码 → 版本 → 字符串数组」的三层结构。
     */
    fun parseJson(text: String): Snapshot? {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            return null
        }
        if (root.optString("schema") != SCHEMA) return null
        val version = root.optInt("version", -1)
        if (version <= 0) return null
        val updatedAt = root.optString("updatedAt")
        val modelsJson = root.optJSONArray("models") ?: return null
        if (modelsJson.length() == 0) return null
        val models = mutableListOf<GalaxyModel>()
        for (i in 0 until modelsJson.length()) {
            val modelJson = modelsJson.optJSONObject(i) ?: return null
            val name = modelJson.optString("name").ifBlank { return null }
            val series = modelJson.optString("series")
            val variantsJson = modelJson.optJSONArray("variants") ?: return null
            if (variantsJson.length() == 0) return null
            val variants = mutableListOf<ModelVariant>()
            for (j in 0 until variantsJson.length()) {
                val variantJson = variantsJson.optJSONObject(j) ?: return null
                val region = runCatching {
                    ModelRegion.valueOf(variantJson.optString("region"))
                }.getOrNull() ?: return null
                val codesJson = variantJson.optJSONArray("codes") ?: return null
                val codes = (0 until codesJson.length()).map { codesJson.optString(it) }
                if (codes.isEmpty() || codes.any { it.isBlank() }) return null
                variants += ModelVariant(
                    region = region,
                    codes = codes,
                    note = variantJson.optString("note").ifBlank { null },
                )
            }
            val absent = mutableSetOf<ModelRegion>()
            val absentJson = modelJson.optJSONArray("absentRegions")
            if (absentJson != null) {
                for (j in 0 until absentJson.length()) {
                    absent += runCatching {
                        ModelRegion.valueOf(absentJson.optString(j))
                    }.getOrNull() ?: return null
                }
            }
            models += GalaxyModel(series, name, variants, absent)
        }
        val firmwareJson = root.optJSONObject("firmware") ?: return null
        val firmware = mutableMapOf<String, Map<String, List<String>>>()
        val codeKeys = firmwareJson.keys()
        while (codeKeys.hasNext()) {
            val code = codeKeys.next()
            val versionsJson = firmwareJson.optJSONObject(code) ?: return null
            val versions = mutableMapOf<String, List<String>>()
            val versionKeys = versionsJson.keys()
            while (versionKeys.hasNext()) {
                val version = versionKeys.next()
                val buildsJson = versionsJson.optJSONArray(version) ?: return null
                val builds = (0 until buildsJson.length()).map { buildsJson.optString(it) }
                if (builds.any { it.isBlank() }) return null
                versions[version] = builds
            }
            firmware[code] = versions
        }
        return Snapshot(version, updatedAt, models, firmware)
    }
}

/** Render the exact device generation/variant when its hardware model is known locally. */
internal fun deviceModelDisplayName(modelCode: String, marketingName: String?): String {
    val model = modelCode.trim()
    val normalized = model.uppercase()
    return ModelDb.ownerOf(model)?.model?.name
        ?: ModelDb.builtin.byCode[normalized]?.model?.name
        ?: marketingName?.trim()?.takeIf { it.isNotEmpty() && !it.equals(model, ignoreCase = true) }
        ?: ModelCodeNames[normalized]
        ?: model
}
