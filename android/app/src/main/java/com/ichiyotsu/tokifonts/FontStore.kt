package com.ichiyotsu.tokifonts

import android.app.DownloadManager
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import kotlin.coroutines.cancellation.CancellationException
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.apache.commons.compress.archivers.sevenz.SevenZFile

/**
 * 字体文件的存储层。成品一律落在公共下载目录的 TokiFonts 子文件夹
 * （MediaStore Downloads，RELATIVE_PATH = "Download/TokiFontsTest"）：
 * 用户能在文件管理器里直接找到，应用卸载也不带走。
 * 下载/解压的中转文件只进 cacheDir 的暂存区，发布成功后即删。
 *
 * 索引：DISPLAY_NAME（"${face.id}.${ext}"）→ (Uri, 字节数)。
 * [scan] 从 MediaStore 重建，发布/删除/清除时增量维护；
 * 状态检测、占用统计、删除都只认这份索引，不再看私有目录。
 */
class FontStore(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.MINUTES)
        .build(),
) {
    private val resolver = context.contentResolver
    private val calls = ConcurrentHashMap<String, Call>()
    private val previewDir = File(context.cacheDir, "preview-fonts").apply { mkdirs() }
    private val previewLock = Any()

    /** 下载残片与解压中转的暂存区（cacheDir，系统可随时回收，不计入“已下载”）。 */
    private val staging: File = File(context.cacheDir, "font-staging").apply { mkdirs() }

    /** 预览建 Typeface 用的本地副本区：MediaStore 条目按需拷进来，见 [localCopy]。 */
    private val typefaceCache: File = File(context.cacheDir, "font-cache").apply { mkdirs() }

    /** 旧版私有目录：只作一次性迁移的来源，迁移后不再写入。 */
    private val legacyDir: File = File(context.filesDir, "fonts")

    data class Entry(val uri: Uri, val size: Long)

    /** 设备字体文件一条：Download 目录（含子文件夹）下扫到的一个字体文件。 */
    data class DeviceFontFile(val name: String, val size: Long, val relativePath: String, val uri: Uri)

    @Volatile
    private var index: Map<String, Entry> = emptyMap()

    @Volatile
    private var indexLoaded = false

    fun displayName(face: FontFace): String = "${face.id}.${face.usableExt()}"

    fun part(face: FontFace): File = File(staging, "${face.id}.part")

    private fun staged(face: FontFace): File = File(staging, "${face.id}.staged")

    private fun ensureIndex() {
        if (!indexLoaded) scan()
    }

    /**
     * 重建索引：查 Download/TokiFontsTest 下本应用的全部条目。
     * RELATIVE_PATH 读回来带尾斜杠（"Download/TokiFontsTest/"），查询时两种写法都认。
     * IS_PENDING 的条目（发布中途进程被杀留下的幽灵）跳过——下次发布同名文件时会先删掉它。
     * 同名多条时取最新的一条（DATE_MODIFIED 降序，先到先得）。
     */
    fun scan() {
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.SIZE,
            MediaStore.Downloads.IS_PENDING,
        )
        val selection = "${MediaStore.Downloads.RELATIVE_PATH} IN (?, ?)"
        val args = arrayOf(RELATIVE_PATH, "$RELATIVE_PATH/")
        val next = LinkedHashMap<String, Entry>()
        runCatching {
            resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                "${MediaStore.Downloads.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
                val pendingCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.IS_PENDING)
                while (cursor.moveToNext()) {
                    if (cursor.getInt(pendingCol) != 0) continue
                    val name = cursor.getString(nameCol) ?: continue
                    if (name in next) continue
                    val uri = Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cursor.getLong(idCol).toString())
                    next[name] = Entry(uri, cursor.getLong(sizeCol))
                }
            }
        }.onFailure { Log.w(TAG, "扫描下载目录失败", it) }
        index = next
        indexLoaded = true
    }

    /**
     * 扫整个公共 Download 目录（含子文件夹，如 Download/TokiFontsTest）下的字体文件
     * （ttf / otf / ttc / woff / woff2），给「设备字体文件」页用。
     * 口径要说清：本应用没有任何存储权限，在分区存储下 MediaStore 只把本应用自己
     * 发布的文件暴露给本应用——所以实际能列出的就是 Download/TokiFontsTest 里本应用
     * 下载的字体（外加系统恰好放行的条目）；别人放进 Download 的字体文件看不到，
     * 这里不假装能扫到。查询本身按整个 Download 写，日后系统放行范围变大时自动跟上。
     */
    fun scanDeviceFontFiles(): List<DeviceFontFile> {
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.SIZE,
            MediaStore.Downloads.IS_PENDING,
            MediaStore.Downloads.RELATIVE_PATH,
        )
        val found = mutableListOf<DeviceFontFile>()
        runCatching {
            resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?",
                arrayOf("Download%"),
                "${MediaStore.Downloads.DISPLAY_NAME} ASC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
                val pendingCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.IS_PENDING)
                val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.RELATIVE_PATH)
                while (cursor.moveToNext()) {
                    if (cursor.getInt(pendingCol) != 0) continue
                    val name = cursor.getString(nameCol) ?: continue
                    if (name.substringAfterLast('.', "").lowercase() !in FONT_FILE_EXTS) continue
                    val uri = Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cursor.getLong(idCol).toString())
                    found += DeviceFontFile(name, cursor.getLong(sizeCol), cursor.getString(pathCol) ?: "Download/", uri)
                }
            }
        }.onFailure { Log.w(TAG, "扫描设备字体文件失败", it) }
        return found
    }

    fun uri(face: FontFace): Uri? {
        ensureIndex()
        return index[displayName(face)]?.uri
    }

    fun entry(face: FontFace): Entry? {
        ensureIndex()
        return index[displayName(face)]
    }

    fun storedBytes(): Long {
        ensureIndex()
        return index.values.sumOf { it.size }
    }

    /** 已发布条目的文件头校验：从 content Uri 读前 12 字节，与落盘后的校验同一口径。 */
    fun headValid(face: FontFace): Boolean {
        val entry = entry(face) ?: return false
        if (entry.size < 12) return false
        val head = ByteArray(12)
        val read = runCatching {
            resolver.openInputStream(entry.uri)?.use { stream -> readFully(stream, head) } ?: 0
        }.getOrDefault(0)
        if (read < 12) return false
        return looksValidHead(head, displayName(face).substringAfterLast('.'))
    }

    private fun readFully(stream: InputStream, buffer: ByteArray): Int {
        var offset = 0
        while (offset < buffer.size) {
            val n = stream.read(buffer, offset, buffer.size - offset)
            if (n < 0) break
            offset += n
        }
        return offset
    }

    private fun previewTarget(face: FontFace) =
        File(previewDir, "${face.id}-${face.sha256.take(12)}.${face.usableExt()}")

    private fun builtInPreview(face: FontFace, target: File): File? {
        val resource = when (face.id) {
            "3001" -> R.font.google_sans_400
            "3003" -> R.font.google_sans_500
            "3007" -> R.font.google_sans_700
            else -> return null
        }
        val temporary = File.createTempFile("built-in-", ".tmp", previewDir)
        try {
            context.resources.openRawResource(resource).use { input ->
                temporary.outputStream().use { input.copyTo(it) }
            }
            check(temporary.renameTo(target)) { "无法写入预览缓存" }
            return target
        } finally {
            temporary.delete()
        }
    }

    /** Only the custom specimen requests bytes. It never calls publish() or changes download status. */
    fun previewFile(face: FontFace, allowNetwork: Boolean): File? = synchronized(previewLock) {
        if (!previewDir.isDirectory) previewDir.mkdirs()
        val target = previewTarget(face)
        if (looksValid(target, face.usableExt())) {
            target.setLastModified(System.currentTimeMillis())
            return@synchronized target
        }
        localCopy(face)?.let { return@synchronized it }
        File(legacyDir, displayName(face)).takeIf { looksValid(it, face.usableExt()) }
            ?.let { return@synchronized it }
        builtInPreview(face, target)?.let { return@synchronized it }
        if (!allowNetwork) return@synchronized null
        val raw = File.createTempFile("raw-", ".tmp", previewDir)
        val unpacked = File.createTempFile("unpacked-", ".tmp", previewDir)
        try {
            obtainFont(face, "preview:${face.id}", raw, unpacked) {}
            check(unpacked.renameTo(target)) { "无法写入预览缓存" }
            trimPreviewCache(target)
            target
        } finally {
            raw.delete()
            unpacked.delete()
        }
    }

    private fun trimPreviewCache(keep: File) {
        val files = previewDir.listFiles().orEmpty().filter { it.isFile }
        var total = files.sumOf { it.length() }
        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= 96L * 1024 * 1024) break
            if (file == keep || file.extension == "tmp") continue
            val size = file.length()
            if (file.delete()) total -= size
        }
    }

    fun cancel(faceId: String) {
        calls.remove(faceId)?.cancel()
    }

    fun download(face: FontFace, onProgress: (Float) -> Unit) {
        val partial = part(face)
        val unpacked = staged(face)
        try {
            // This is the only path that exports a font to shared Downloads.
            obtainFont(face, face.id, partial, unpacked, onProgress)
            publish(displayName(face), mime(face), unpacked)
        } finally {
            partial.delete()
            unpacked.delete()
        }
    }

    private fun obtainFont(
        face: FontFace, requestId: String, partial: File, stagedFile: File, onProgress: (Float) -> Unit,
    ) {
        var lastError: Throwable? = null
        for (url in face.urls()) {
            partial.delete()
            stagedFile.delete()
            try {
                fetch(requestId, url, partial, onProgress)
                if (!looksValid(partial, face.format)) error("下载到的不是字体文件")
                if (face.sha256.isNotBlank()) verifyFontDownload(partial, face.bytes, face.sha256)
                when (face.format) {
                    "zip" -> {
                        onProgress(-1f)
                        extractZip(partial, stagedFile, face.innerName)
                    }
                    "7z" -> {
                        onProgress(-1f)
                        extract7z(partial, stagedFile, face.innerName)
                    }
                    else -> if (!partial.renameTo(stagedFile)) partial.copyTo(stagedFile, overwrite = true)
                }
                if (!looksValid(stagedFile, stagedFile.extensionFor(face))) error("字体文件为空")
                return
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                lastError = error
            }
        }
        throw lastError ?: IllegalStateException("下载失败")
    }

    /**
     * 把暂存文件发布到 Download/TokiFontsTest。同名条目先删再插，
     * 否则 MediaStore 会自动生成“xxx (1).ttf”副本，索引和文件名就对不上了。
     * IS_PENDING 写入：写完才摘掉 pending，写失败删掉这条幽灵记录。
     */
    private fun publish(name: String, mimeType: String, source: File) {
        ensureIndex()
        index[name]?.let { runCatching { resolver.delete(it.uri, null, null) } }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, RELATIVE_PATH)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("无法写入下载目录")
        try {
            resolver.openOutputStream(uri)?.use { out -> source.inputStream().use { it.copyTo(out) } } ?: error("无法写入下载目录")
        } catch (error: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        index = index + (name to Entry(uri, source.length()))
    }

    fun delete(face: FontFace) {
        cancel(face.id)
        ensureIndex()
        val name = displayName(face)
        index[name]?.let { runCatching { resolver.delete(it.uri, null, null) } }
        index = index - name
        part(face).delete()
        staged(face).delete()
    }

    fun clear() {
        calls.keys.filterNot { it.startsWith("preview:") }.forEach(::cancel)
        scan()
        index.values.forEach { runCatching { resolver.delete(it.uri, null, null) } }
        index = emptyMap()
        staging.listFiles()?.forEach { it.delete() }
        typefaceCache.listFiles()?.forEach { it.delete() }
    }

    fun clearPreviewCache() {
        calls.keys.filter { it.startsWith("preview:") }.forEach(::cancel)
        synchronized(previewLock) {
            previewDir.listFiles().orEmpty().forEach { it.delete() }
            typefaceCache.listFiles().orEmpty().forEach { it.delete() }
        }
    }

    /** 删掉没有任何进行中任务的暂存残片：进程被杀时 finally/cancel 都跑不到，残片只能在刷新时顺手清。 */
    fun cleanOrphanParts(activeIds: Set<String>) {
        staging.listFiles().orEmpty()
            .filter { it.isFile }
            .filter { file ->
                val id = file.name.removeSuffix(".part").removeSuffix(".staged").removePrefix("seed-")
                (file.name.endsWith(".part") || file.name.endsWith(".staged")) && id !in activeIds
            }
            .forEach { it.delete() }
    }

    /**
     * 预览建 Typeface 用的本地副本。Typeface.Builder 只吃 File / FileDescriptor，
     * 直接拿 MediaStore 的 FD 建字形有 mmap 生命周期风险，所以按需拷一份到 cacheDir：
     * 副本名 = 发布名，大小和索引对不上（重新下载过）就重拷。
     */
    fun localCopy(face: FontFace): File? {
        val entry = entry(face) ?: return null
        val name = displayName(face)
        val dest = File(typefaceCache, name)
        if (dest.exists() && dest.length() == entry.size) return dest
        val tmp = File(typefaceCache, "${face.id}.copying")
        val copied = runCatching {
            resolver.openInputStream(entry.uri)?.use { input -> tmp.outputStream().use { input.copyTo(it) } } ?: error("读不到字体文件")
            tmp.length() == entry.size
        }.getOrDefault(false)
        if (!copied) {
            tmp.delete()
            return null
        }
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
        return dest
    }

    fun share(face: FontFace) = send(face, Intent.ACTION_SEND, "分享字体文件")

    private fun send(face: FontFace, action: String, title: String) {
        // 成品就在公共下载目录，直接用 MediaStore 的 content Uri 分享/打开，不再经 FileProvider。
        val uri = uri(face) ?: error("还没有下载这个字体")
        val intent = Intent(action).apply {
            if (action == Intent.ACTION_SEND) {
                type = mime(face)
                putExtra(Intent.EXTRA_STREAM, uri)
            } else {
                setDataAndType(uri, mime(face))
            }
            clipData = ClipData.newRawUri(face.exportName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun fetch(faceId: String, url: String, dest: File, onProgress: (Float) -> Unit) {
        val request = Request.Builder().url(url).header("User-Agent", "tokifonts/${BuildConfig.VERSION_NAME}").build()
        val call = client.newCall(request)
        calls[faceId] = call
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body ?: error("空响应")
                val total = body.contentLength()
                body.byteStream().use { input ->
                    dest.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var read = 0L
                        var last = -1f
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            read += n
                            if (total > 0) {
                                val progress = read.toFloat() / total.toFloat()
                                if (progress - last >= 0.02f || progress >= 1f) {
                                    last = progress
                                    onProgress(progress.coerceIn(0f, 1f))
                                }
                            }
                        }
                        // 服务端声明了长度时，读到的字节数必须对得上：弱网/代理截断后只靠
                        // 12 字节文件头校验会把半截文件当成功装上，这里当场判失败好切 mirror。
                        if (total > 0 && read != total) throw IOException("下载不完整（$read/$total）")
                    }
                }
            }
        } catch (error: IOException) {
            if (call.isCanceled()) throw CancellationException("已取消")
            throw error
        } finally {
            calls.remove(faceId, call)
        }
    }

    /**
     * 解包时优先取 innerName 指定的那一个字体；innerName 为空时才取第一个字体文件，
     * 找不到指定文件时报错，而不是悄悄装上压缩包里的“第一个”。
     */
    private fun extractZip(archive: File, dest: File, innerName: String) {
        ZipFile(archive).use { zip ->
            val wanted = innerName.replace('\\', '/').substringAfterLast("/")
            val entry = zip.entries().asSequence().firstOrNull { item ->
                // 条目名统一分隔符再剥路径；扩展名忽略大小写，FONT.TTF 这类包不能误报“没有字体”。
                val name = item.name.replace('\\', '/').substringAfterLast("/")
                !item.isDirectory && (name.endsWith(".ttf", ignoreCase = true) || name.endsWith(".otf", ignoreCase = true)) &&
                    (wanted.isBlank() || name.equals(wanted, ignoreCase = true))
            } ?: if (wanted.isBlank()) {
                error("压缩包里没有字体")
            } else {
                error("压缩包里没有 $wanted")
            }
            zip.getInputStream(entry).use { input -> dest.outputStream().use { input.copyTo(it) } }
        }
    }

    private fun extract7z(archive: File, dest: File, innerName: String) {
        SevenZFile(archive).use { seven ->
            val wanted = innerName.replace('\\', '/').substringAfterLast("/")
            var entry = seven.nextEntry
            while (entry != null) {
                val name = entry.name.replace('\\', '/').substringAfterLast("/")
                if (!entry.isDirectory && (name.endsWith(".ttf", ignoreCase = true) || name.endsWith(".otf", ignoreCase = true))) {
                    if (wanted.isBlank() || name.equals(wanted, ignoreCase = true)) {
                        dest.outputStream().use { output ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val n = seven.read(buffer)
                                if (n < 0) break
                                output.write(buffer, 0, n)
                            }
                        }
                        return
                    }
                }
                entry = seven.nextEntry
            }
            // 7z 是流式读，命中目标前已跳过前面的条目：innerName 为空时上面已在第一个字体处返回；
            // 到这里说明 innerName 指定了但包里没有。
            if (wanted.isBlank()) error("压缩包里没有字体") else error("压缩包里没有 $wanted")
        }
    }

    private fun mime(face: FontFace): String = mimeForExt(face.usableExt())

    private fun mimeForExt(ext: String): String = if (ext.lowercase() == "otf") "font/otf" else "font/ttf"

    /** 暂存文件没有发布名，校验格式时按它最终的扩展名（usableExt）判，与旧 dest.extension 口径一致。 */
    private fun File.extensionFor(face: FontFace): String = face.usableExt()

    companion object {
        const val PREFS = "tokifonts"
        val RELATIVE_PATH: String = "${Environment.DIRECTORY_DOWNLOADS}/TokiFontsTest"
        private const val TAG = "FontStore"
        /** 「设备字体文件」认的字体扩展名。 */
        val FONT_FILE_EXTS: Set<String> = setOf("ttf", "otf", "ttc", "woff", "woff2")

        fun looksValid(file: File, format: String): Boolean {
            if (!file.exists() || file.length() < 12) return false
            val head = ByteArray(12)
            file.inputStream().use { stream ->
                if (stream.read(head) < 12) return false
            }
            return looksValidHead(head, format)
        }

        fun looksValidHead(head: ByteArray, format: String): Boolean {
            val zip = head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
            val seven = head[0] == 0x37.toByte() && head[1] == 0x7A.toByte() && head[2] == 0xBC.toByte()
            val otto = head[0] == 'O'.code.toByte() && head[1] == 'T'.code.toByte() && head[2] == 'T'.code.toByte() && head[3] == 'O'.code.toByte()
            val trueType = head[0] == 0.toByte() && head[1] == 1.toByte() && head[2] == 0.toByte() && head[3] == 0.toByte()
            val trueTag = head[0] == 't'.code.toByte() && head[1] == 'r'.code.toByte() && head[2] == 'u'.code.toByte() && head[3] == 'e'.code.toByte()
            val font = otto || trueType || trueTag
            return when (format.lowercase()) {
                "zip" -> zip
                "7z" -> seven
                else -> font
            }
        }
    }
}

fun openLink(context: Context, url: String): Boolean {
    // 设备上没有能打开链接的应用时，startActivity 会抛 ActivityNotFoundException：
    // 返回 false 让调用方提示，而不是直接崩溃。
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

/**
 * 在系统文件管理器里打开 Download/TokiFontsTest 文件夹——字体成品现在就放在那里，
 * 不再需要旧版“先导出一份到下载目录再打开”的绕行。
 * 路线（依次尝试，第一条成功即止）：
 * 1. DocumentsUI：ACTION_VIEW + primary:Download/TokiFontsTest 的 document URI + 目录 MIME，
 *    在系统文件应用里直接落到 TokiFonts 文件夹；
 * 2. 退一步打开 primary:Download（个别系统不认二级路径时）；
 * 3. 系统下载 UI：DownloadManager.ACTION_VIEW_DOWNLOADS（DocumentsUI 不可用时）；
 * 都失败返回 false，调用方提示用户自己去下载目录里找。
 */
fun openSystemDownloadsFolder(context: Context): Boolean {
    fun docIntent(docId: String) = Intent(Intent.ACTION_VIEW).apply {
        val uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", docId)
        setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(docIntent("primary:Download/TokiFontsTest")) }.isSuccess) return true
    if (runCatching { context.startActivity(docIntent("primary:Download")) }.isSuccess) return true
    val downloadsIntent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching { context.startActivity(downloadsIntent) }.isSuccess
}

/**
 * 在系统文件管理器里打开某个设备字体文件所在的文件夹（「设备字体文件」页的「打开」）。
 * 路线：先按文件的 RELATIVE_PATH 拼 DocumentsUI 目录（primary:Download/…），
 * 失败退回 [openSystemDownloadsFolder] 的整条路线（TokiFonts → Download → 下载 UI）。
 */
fun openDeviceFontFileLocation(context: Context, file: FontStore.DeviceFontFile): Boolean {
    val folder = file.relativePath.trim('/').removePrefix("Download").trim('/')
    val docId = if (folder.isEmpty()) "primary:Download" else "primary:Download/$folder"
    val intent = Intent(Intent.ACTION_VIEW).apply {
        val uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", docId)
        setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(intent) }.isSuccess) return true
    return openSystemDownloadsFolder(context)
}
