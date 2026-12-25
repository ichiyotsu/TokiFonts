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
        assertEquals(2026122501L, snapshot.revision)
        assertEquals(165, snapshot.entries.size)
        assertEquals(9, snapshot.entries.map { it.tool }.toSet().size)
        assertTrue(snapshot.entries.any { it.status == "not_supported" && it.codes.contains("SM-S916*") })
        assertTrue(snapshot.entries.any { it.status == "unverified" && it.codes.contains("SM-S911B") })
        assertTrue(snapshot.entries.any { it.status == "community" && it.firmware.contains("CE*") })
        assertTrue(snapshot.entries.any { it.matches("sm s9260") })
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
        val stale = JSONObject(original).put("published", "2026-12-24").put("revision", 2026122401L)
        assertNull(CompatibilityCatalogue.validRemote(stale.toString(), bundled))
        assertNotNull(CompatibilityCatalogue.validRemote(original, bundled))
        val equivocation = JSONObject(original)
        equivocation.getJSONArray("entries").getJSONObject(0).put("region", "changed")
        assertNull(CompatibilityCatalogue.validRemote(equivocation.toString(), bundled))
        val newer = JSONObject(original).put("revision", 2026122502L)
        assertEquals(2026122502L, CompatibilityCatalogue.validRemote(newer.toString(), bundled)?.revision)
        val fallback = CompatibilityCatalogue.fallback(state)
        assertEquals(bundled, fallback.snapshot)
        assertEquals("上次校验缓存", fallback.source)
        assertFalse(fallback.refreshing)
    }
}
