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
        val context = RuntimeEnvironment.getApplication()
        val apk = UpdateInstaller.cachedApkFile(context, "0.1.15")
        val bytes = byteArrayOf(1, 2, 3, 4)
        checkNotNull(apk.parentFile).mkdirs()
        apk.writeBytes(bytes)
        try {
            val intent = UpdateInstaller.installerIntent(context, apk)
            val uri = checkNotNull(intent.data)
            assertEquals("content", uri.scheme)
            assertEquals("${context.packageName}.files", uri.authority)
            assertEquals("/updates/TokiFonts-0.1.15.apk", uri.path)
            assertEquals(Intent.ACTION_VIEW, intent.action)
            assertEquals("application/vnd.android.package-archive", intent.type)
            assertTrue((intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
            assertArrayEquals(bytes, context.contentResolver.openInputStream(uri)!!.use { it.readBytes() })
        } finally {
            apk.delete()
        }
    }

    @Test fun testLaneCachedDownloadUsesIndependentNameAndProvider() {
        val context = RuntimeEnvironment.getApplication()
        val apk = UpdateInstaller.cachedApkFile(context, "Test.1")
        checkNotNull(apk.parentFile).mkdirs()
        apk.writeBytes(byteArrayOf(1, 2, 3, 4))
        try {
            assertEquals("TokiFontsTest.1.apk", apk.name)
            assertEquals("${context.packageName}.files", UpdateInstaller.installerIntent(context, apk).data?.authority)
        } finally { apk.delete() }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsVersionPathTraversal() {
        UpdateInstaller.cachedApkFile(RuntimeEnvironment.getApplication(), "../outside")
    }
}
