package com.ichiyotsu.tokifonts

import android.content.Intent
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Regression: the file downloaded by UpdateInstaller must be under the FileProvider cache root. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpdateInstallHandoffTest {
    @Test fun cachedDownloadIsReadableByInstaller() {
        // FileProvider caches path strategies per authority. Stable/Test file assertions use the
        // same Robolectric application context, so the path cache never points to a retired
        // test method's temporary data directory.
        val context = RuntimeEnvironment.getApplication()
        val bytes = byteArrayOf(1, 2, 3, 4)
        for ((version, expectedName) in listOf("0.1.15" to "TokiFonts-0.1.15.apk", "Test.1" to "TokiFontsTest.1.apk")) {
            val apk = UpdateInstaller.cachedApkFile(context, version)
            checkNotNull(apk.parentFile).mkdirs()
            apk.writeBytes(bytes)
            try {
                val intent = UpdateInstaller.installerIntent(context, apk)
                val uri = checkNotNull(intent.data)
                assertEquals(expectedName, apk.name)
                assertEquals("content", uri.scheme)
                assertEquals("${context.packageName}.files", uri.authority)
                assertEquals("/updates/$expectedName", uri.path)
                assertEquals(Intent.ACTION_VIEW, intent.action)
                assertEquals("application/vnd.android.package-archive", intent.type)
                assertTrue((intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
                assertArrayEquals(bytes, context.contentResolver.openInputStream(uri)!!.use { it.readBytes() })
            } finally {
                apk.delete()
            }
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsVersionPathTraversal() {
        UpdateInstaller.cachedApkFile(RuntimeEnvironment.getApplication(), "../outside")
    }
}
