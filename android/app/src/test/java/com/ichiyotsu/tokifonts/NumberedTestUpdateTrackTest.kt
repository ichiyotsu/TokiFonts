package com.ichiyotsu.tokifonts

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NumberedTestUpdateTrackTest {
    private val hash = "a".repeat(64)
    private fun release(tag: String, name: String, pre: Boolean, draft: Boolean = false, digest: String = "sha256:$hash") =
        JSONObject().put("tag_name", tag).put("draft", draft).put("prerelease", pre)
            .put("body", "notes").put("assets", JSONArray().put(JSONObject()
                .put("name", name).put("digest", digest).put("size", 123L)
                .put("browser_download_url", "https://github.com/ichiyotsu/TokiFonts/releases/download/$tag/$name")))

    @Test fun testAndStableTracksAreIndependent() {
        val releases = JSONArray()
            .put(release("v0.1.16", "TokiFonts-0.1.16.apk", false))
            .put(release("pro-v0.2.0", "TokiFontsPro-0.2.0.apk", false))
            .put(release("preview-Test.2", "TokiFontsTest.2.apk", true))
            .put(release("preview-Test.10", "TokiFontsTest.10.apk", true))
            .put(release("preview-Test.11", "TokiFonts-0.1.16.apk", true))
            .put(release("preview-Test.12", "TokiFontsTest.12.apk", false))
            .put(release("preview-Test.13", "TokiFontsTest.13.apk", true, draft = true))
            .put(release("preview-Test.14", "TokiFontsTest.14.apk", true, digest = ""))
        val selected = selectReleaseForVersion("Test.1", releases)!!
        assertEquals("Test.10", selected.version)
        assertEquals(hash, selected.sha256)
        assertEquals("0.1.16", selectReleaseForVersion("0.1.15", releases)!!.version)
        assertTrue(isVersionUpdate("Test.2", "Test.10"))
        assertFalse(isVersionUpdate("Test.10", "Test.2"))
        assertFalse(isVersionUpdate("Test.1", "0.1.16"))
        assertFalse(isVersionUpdate("0.1.16", "Test.2"))
        assertTrue(isTestVersion("Test.1"))
        assertNull(testVersionNumber("Test.1/../../"))
    }
}
