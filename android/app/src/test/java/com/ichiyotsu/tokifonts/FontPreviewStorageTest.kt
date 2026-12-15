package com.ichiyotsu.tokifonts

import java.io.File
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FontPreviewStorageTest {
    @Test fun previewCacheIsPrivateAndExportRequiresExplicitDownload() {
        val context = RuntimeEnvironment.getApplication()
        val bytes = context.resources.openRawResource(R.font.google_sans_400).use { it.readBytes() }
        var requests = 0
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            requests++
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(bytes.toResponseBody("font/ttf".toMediaType())).build()
        }.build()
        val store = FontStore(context, http)
        val catalog = Catalog.parse(context.assets.open("catalog.json").bufferedReader().use { it.readText() })
        val face = catalog.face("3001")!!.copy(id = "unit-preview-separate", mirrorPath = "")
        assertNull(store.previewFile(face, false))
        assertEquals(0, requests)
        val file = requireNotNull(store.previewFile(face, true))
        assertEquals(File(context.cacheDir, "preview-fonts"), file.parentFile)
        assertEquals(bytes.size.toLong(), file.length())
        assertNull(store.entry(face))
        assertEquals(file, store.previewFile(face, true))
        assertEquals(1, requests)
        store.download(face) {}
        assertNotNull(store.entry(face))
        store.clearPreviewCache()
        assertFalse(file.exists())
        assertNotNull(store.entry(face))
    }

    @Test fun bundledGooglePreviewNeverAppearsInDownloads() {
        val context = RuntimeEnvironment.getApplication()
        val catalog = Catalog.parse(context.assets.open("catalog.json").bufferedReader().use { it.readText() })
        val face = requireNotNull(catalog.face("3001"))
        val store = FontStore(context)
        val file = requireNotNull(store.previewFile(face, false))
        assertEquals(File(context.cacheDir, "preview-fonts"), file.parentFile)
        assertNull(store.entry(face))
    }
}
