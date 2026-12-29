package com.ichiyotsu.tokifonts

import java.io.ByteArrayInputStream
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CompatibilityCatalogueTest {
    private val original: String
        get() = requireNotNull(javaClass.classLoader?.getResourceAsStream(CompatibilityCatalogue.ASSET))
            .use { CompatibilityCatalogue.boundedText(it) }

    @Test fun bundledContainsAllNineToolsAndPreservesEvidence() {
        val snapshot = requireNotNull(CompatibilityCatalogue.parse(original))
        // Routine data edits bump revision and add/remove records without changing Kotlin/tests.
        assertEquals(snapshot.published.replace("-", "").toLong(), snapshot.revision / 100)
        assertTrue(snapshot.entries.isNotEmpty())
        assertEquals(9, snapshot.entries.map { it.tool }.toSet().size)
        assertTrue(snapshot.entries.any { it.status == "not_supported" })
        assertTrue(snapshot.entries.any { it.status == "unverified" })
        assertTrue(snapshot.entries.any { it.status == "community" })
        val probe = snapshot.entries[0].copy(codes = "SM-S9260")
        assertTrue(probe.matches("sm s9260"))
        assertFalse(snapshot.entries.any { it.matches("") })
    }

    @Test fun rejectsMalformedSchemaTruncationInjectionAndOversize() {
        assertNull(CompatibilityCatalogue.parse("{"))
        assertNull(CompatibilityCatalogue.parse(original + "{}"))
        assertNull(CompatibilityCatalogue.parse("x".repeat(CompatibilityCatalogue.MAX_BYTES + 1)))
        fun mutated(change: (JSONObject) -> Unit): String = JSONObject(original).also(change).toString()
        assertNull(CompatibilityCatalogue.parse(mutated { it.put("schema", 2) }))
        assertNull(CompatibilityCatalogue.parse(mutated { it.put("revision", 2026122501.5) }))
        assertNull(CompatibilityCatalogue.parse(mutated { it.put("published", "2026-02-31") }))
        assertNull(CompatibilityCatalogue.parse(mutated { it.getJSONArray("entries").getJSONObject(0).put("command", "unexpected") }))
        assertNull(CompatibilityCatalogue.parse(mutated { it.getJSONArray("entries").getJSONObject(0).put("tool", "unknown") }))
        assertNull(CompatibilityCatalogue.parse(mutated { it.getJSONArray("entries").getJSONObject(0).put("status", "verified") }))
        assertNull(CompatibilityCatalogue.parse(mutated {
            val entries = it.getJSONArray("entries")
            entries.put(entries.getJSONObject(0))
        }))
        assertNull(CompatibilityCatalogue.parse(mutated { it.put("entries", org.json.JSONArray()) }))
        assertTrue(runCatching {
            CompatibilityCatalogue.boundedText(ByteArrayInputStream(ByteArray(9)), 8)
        }.isFailure)
        assertTrue(runCatching {
            CompatibilityCatalogue.boundedText(ByteArrayInputStream(byteArrayOf(0xC3.toByte(), 0x28)))
        }.isFailure)
    }

    @Test fun explicitUnverifiedEvidenceCannotBePromoted() {
        val obj = JSONObject(original)
        val row = obj.getJSONArray("entries").getJSONObject(0)
        row.put("status", "official")
        row.put("model", "示例机型")
        row.put("codes", "SM-S0000")
        row.put("region", "—")
        row.put("system", "—")
        row.put("source", "示例来源")
        row.put("firmware", "ABCD（未经实测验证）")
        val parsed = requireNotNull(CompatibilityCatalogue.parse(obj.toString()))
        assertEquals("unverified", parsed.entries[0].status)
        row.put("firmware", "ABCD-CE*")
        assertEquals("community", requireNotNull(CompatibilityCatalogue.parse(obj.toString())).entries[0].status)
    }

    @Test fun malformedOrStaleRemoteKeepsLastValidatedCopy() {
        val bundled = requireNotNull(CompatibilityCatalogue.parse(original))
        val state = CatalogueView(bundled, "仓库最新", refreshing = true)
        assertNull(CompatibilityCatalogue.validRemote("{", bundled))
        val previousDate = java.time.LocalDate.parse(bundled.published).minusDays(1).toString()
        val stale = JSONObject(original).put("published", previousDate)
            .put("revision", previousDate.replace("-", "").toLong() * 100 + 1)
        assertNull(CompatibilityCatalogue.validRemote(stale.toString(), bundled))
        assertNotNull(CompatibilityCatalogue.validRemote(original, bundled))
        val equivocation = JSONObject(original)
        equivocation.getJSONArray("entries").getJSONObject(0).put("region", "changed")
        assertNull(CompatibilityCatalogue.validRemote(equivocation.toString(), bundled))
        val nextDate = java.time.LocalDate.parse(bundled.published).plusDays(1).toString()
        val nextRevision = nextDate.replace("-", "").toLong() * 100 + 1
        val newer = JSONObject(original).put("published", nextDate).put("revision", nextRevision)
        assertEquals(nextRevision, CompatibilityCatalogue.validRemote(newer.toString(), bundled)?.revision)
        val fallback = CompatibilityCatalogue.fallback(state)
        assertEquals(bundled, fallback.snapshot)
        assertEquals("上次校验缓存", fallback.source)
        assertFalse(fallback.refreshing)
    }
    @Test fun visibleCatalogueUsesOnlyOneSourceAndIncludesCEEvidence() {
        val bundled = requireNotNull(CompatibilityCatalogue.parse(original))
        val view = CatalogueView(bundled)
        assertFalse(view.useLegacyFallback)
        assertTrue(CatalogueView().useLegacyFallback)
        val ce = view.searchRows("CE*")
        assertTrue(ce.isNotEmpty())
        assertTrue(ce.all { it.status == "community" || it.status == "unverified" || it.status == "not_supported" })
        assertEquals(ce.distinct(), ce)
        assertEquals(bundled.entries.filter { it.tool == "rootmygalaxy" }, view.rowsForTool("rootmygalaxy"))
        assertTrue(view.rowsForTool("not-a-tool").isEmpty())
        assertEquals(view.rowsForTool("rootmygalaxy"), CompatibilityCatalogue.fallback(view).rowsForTool("rootmygalaxy"))
        assertEquals(60_000L, CompatibilityCatalogue.VISIBLE_REFRESH_MS)
    }

}
