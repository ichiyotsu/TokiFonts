package com.ichiyotsu.tokifonts

import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Verify the exact original OFL bytes before making the file available in Downloads. */
internal fun verifyFontDownload(file: File, expectedBytes: Long, expectedSha256: String) {
    if (file.length() != expectedBytes) throw IOException("字体下载不完整")
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered().use { stream ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val size = stream.read(buffer)
            if (size < 0) break
            digest.update(buffer, 0, size)
        }
    }
    val actual = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    if (!expectedSha256.equals(actual, ignoreCase = true)) throw IOException("字体下载校验失败")
}
