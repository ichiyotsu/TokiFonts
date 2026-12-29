package com.ichiyotsu.tokifonts

import android.content.Context
import android.util.AtomicFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.json.JSONTokener

/** Read-only catalogue, isolated from ToolModelSupport and automatic device matching. */
internal data class CatalogueRow(
    val tool: String,
    val model: String,
    val codes: String,
    val region: String,
    val system: String,
    val firmware: String,
    val status: String,
    val source: String,
    val origin: String,
) {
    val statusLabel: String get() = when (status) {
        "official" -> "上游清单（不等于实测）"
        "community" -> "社区报告（非官方）"
        "not_supported" -> "清单无记录 / 暂停"
        else -> "未验证 / 有限证据"
    }
    fun matches(query: String): Boolean {
        val q = query.trim()
        return q.isNotEmpty() && (listOf(model, codes, region, system, firmware, statusLabel)
            .any { it.contains(q, ignoreCase = true) } ||
            q.length >= 4 && codes.split(Regex("\\s+")).any { modelCodeMatches(it, q) })
    }
}

internal data class CatalogueSnapshot(
    val revision: Long,
    val published: String,
    val entries: List<CatalogueRow>,
)

internal data class CatalogueView(
    val snapshot: CatalogueSnapshot? = null,
    val source: String = "内置参考",
    val refreshing: Boolean = false,
    val message: String = "",
) {
    // One display source. Never append the legacy list to a valid repository snapshot.
    val useLegacyFallback: Boolean get() = snapshot == null
    fun rowsForTool(id: String): List<CatalogueRow> = snapshot?.entries.orEmpty().filter { it.tool == id }
    fun searchRows(query: String): List<CatalogueRow> = snapshot?.entries.orEmpty().filter { it.matches(query) }
}

internal object CompatibilityCatalogue {
    const val ASSET = "root-device-catalogue.json"
    const val REMOTE_URL = "https://raw.githubusercontent.com/ichiyotsu/TokiFonts/Main/android/app/src/main/assets/root-device-catalogue.json"
    const val MAX_BYTES = 256 * 1024
    const val VISIBLE_REFRESH_MS = 60_000L
    private const val CACHE = "root-device-catalogue-cache.json"
    private val tools = setOf("rootmygalaxy", "rootmygalaxy-next", "rootmygalaxy-ultra", "root-my-s24",
        "samtimer", "time-my-galaxy", "ghostsam", "dirtyfrag", "galaxycrash")
    private val statuses = setOf("official", "community", "unverified", "not_supported")
    private val unverified = Regex("未实测|未验证|未真机|未经实测|未确认|未明示|失败|失效|未复现|仅 shell|仅命令行|暂无|未记载|不支持|不在")
    private val community = Regex("-CE\\*|社区", RegexOption.IGNORE_CASE)

    private fun JSONObject.requireKeys(vararg fields: String) {
        require(keys().asSequence().toSet() == fields.toSet())
    }

    private fun JSONObject.field(name: String, max: Int): String {
        val value = get(name)
        require(value is String && value.isNotBlank() && value.length <= max &&
            value.none { it.isISOControl() })
        return value
    }

    /** Strict, bounded and fail-closed. All strings are plain text, never commands or URLs. */
    fun parse(text: String): CatalogueSnapshot? = runCatching {
        require(text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES)
        val tokener = JSONTokener(text)
        val obj = tokener.nextValue() as? JSONObject ?: error("catalogue object required")
        require(tokener.nextClean() == 0.toChar())
        obj.requireKeys("schema", "revision", "published", "entries")
        val schema = obj.get("schema")
        require(schema is Number && schema.toDouble() == 1.0)
        val revValue = obj.get("revision")
        require(revValue is Number)
        val revision = revValue.toLong()
        require(revision in 2020010100L..2099123199L && revValue.toDouble() == revision.toDouble())
        val published = obj.field("published", 10)
        val date = LocalDate.parse(published)
        require(published == date.toString() &&
            revision / 100 == published.replace("-", "").toLong())
        val entries = obj.getJSONArray("entries")
        require(entries.length() in 1..1000)
        val parsed = (0 until entries.length()).map { i ->
            val row = entries.getJSONObject(i)
            row.requireKeys("tool", "model", "codes", "region", "system", "firmware", "status", "source", "origin")
            val tool = row.field("tool", 40)
            require(tool in tools)
            val model = row.field("model", 120)
            val codes = row.field("codes", 768)
            val region = row.field("region", 120)
            val system = row.field("system", 256)
            val firmware = row.field("firmware", 1024)
            val source = row.field("source", 160)
            val origin = row.field("origin", 120)
            val claim = row.field("status", 20)
            require(claim in statuses)
            val evidence = listOf(model, codes, region, system, firmware, source).joinToString(" ")
            // Even a future edit with an incorrect status must not promote explicit caveats.
            val status = when {
                claim == "not_supported" -> claim
                claim == "unverified" || unverified.containsMatchIn(evidence) -> "unverified"
                claim == "community" || community.containsMatchIn(evidence) -> "community"
                else -> "official"
            }
            CatalogueRow(tool, model, codes, region, system, firmware, status, source, origin)
        }
        require(parsed.distinct().size == parsed.size)
        require(parsed.map { it.tool }.toSet() == tools)
        CatalogueSnapshot(revision, published, parsed)
    }.getOrNull()

    /** Limit actual streamed bytes even if Content-Length is absent, compressed or false. */
    fun boundedText(input: InputStream, maxBytes: Int = MAX_BYTES): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            if (n == 0) continue
            require(n <= maxBytes - out.size()) { "catalogue too large" }
            out.write(buffer, 0, n)
        }
        return Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(out.toByteArray())).toString()
    }

    /** Equal revision is accepted only when parsed data matches; stale revisions never replace. */
    fun usable(candidate: CatalogueSnapshot?, current: CatalogueSnapshot?): Boolean =
        candidate != null && (current == null || candidate.revision > current.revision || candidate == current)

    fun validRemote(text: String, current: CatalogueSnapshot?): CatalogueSnapshot? =
        parse(text)?.takeIf { usable(it, current) }

    fun fallback(current: CatalogueView): CatalogueView = current.copy(
        refreshing = false,
        source = if (current.source == "仓库最新") "上次校验缓存" else current.source,
        message = "联网更新未通过，继续显示本地参考",
    )

    private fun cache(context: Context) = AtomicFile(File(context.filesDir, CACHE))
    private fun preferences(context: Context) =
        context.getSharedPreferences("compatibility_catalogue", Context.MODE_PRIVATE)

    fun load(context: Context): CatalogueView {
        val bundled = runCatching {
            context.assets.open(ASSET).use { parse(boundedText(it)) }
        }.getOrNull()
        val cached = runCatching {
            cache(context).openRead().use { parse(boundedText(it)) }
        }.getOrNull()
        return if (usable(cached, bundled)) CatalogueView(cached, "上次校验缓存")
        else CatalogueView(bundled, "内置参考")
    }

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    private fun validEtag(value: String?) =
        value?.takeIf { it.length in 1..200 && it.none { c -> c.code !in 32..126 } }

    /** Only GET the fixed HTTPS metadata file. No credentials, device data or executable content. */
    fun refresh(context: Context, current: CatalogueView): CatalogueView {
        val old = current.copy(refreshing = false)
        return runCatching {
            val prefs = preferences(context)
            val etag = if (old.source == "上次校验缓存" || old.source == "仓库最新") {
                val cachedRevision = prefs.getLong("etagRevision", 0)
                if (cachedRevision == old.snapshot?.revision) validEtag(prefs.getString("etag", null)) else null
            } else null
            val builder = Request.Builder().url(REMOTE_URL)
                .header("User-Agent", "TokiFonts-catalogue")
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
            if (etag != null) builder.header("If-None-Match", etag)
            client.newCall(builder.build()).execute().use { response ->
                if (response.code == 304 && etag != null && old.snapshot != null) {
                    return@use old.copy(source = "仓库最新", message = "版本未变化")
                }
                require(response.code == 200)
                val body = requireNotNull(response.body)
                require(body.contentLength() <= MAX_BYTES)
                val text = body.byteStream().use { boundedText(it) }
                val next = requireNotNull(validRemote(text, old.snapshot))
                val file = cache(context)
                val stream = file.startWrite()
                try {
                    stream.write(text.toByteArray(Charsets.UTF_8))
                    file.finishWrite(stream)
                } catch (e: Exception) {
                    file.failWrite(stream)
                    throw e
                }
                val nextEtag = validEtag(response.header("ETag"))
                val edit = prefs.edit().putLong("etagRevision", next.revision)
                if (nextEtag != null) edit.putString("etag", nextEtag) else edit.remove("etag")
                edit.apply()
                CatalogueView(next, "仓库最新", message = "已校验")
            }
        }.getOrElse { fallback(old) }
    }
}
