package com.ichiyotsu.tokifonts

import android.app.Application
import android.graphics.Typeface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext

const val DEFAULT_PREVIEW = "The quick brown fox jumps over the lazy dog."

sealed interface FaceStatus {
    data object Absent : FaceStatus
    data object Queued : FaceStatus
    data class Downloading(val progress: Float) : FaceStatus
    data class Ready(val uri: Uri) : FaceStatus
    data class Failed(val message: String) : FaceStatus
}


class FontsViewModel(app: Application, private val savedState: SavedStateHandle = SavedStateHandle()) : AndroidViewModel(app) {
    private val store = FontStore(app)
    private val prefs = app.getSharedPreferences(FontStore.PREFS, Application.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private val jobs = java.util.concurrent.ConcurrentHashMap<String, Job>()
    private val slots = Semaphore(2)
    private val typefaces = LruCache<String, Typeface>(8)

    var catalog by mutableStateOf<Catalog?>(null)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set
    var downloads by mutableStateOf<Map<String, FaceStatus>>(emptyMap())
        private set
    var themeMode by mutableIntStateOf(0)
    var dynamicColor by mutableStateOf(false)
    internal var designAccentArgb by mutableStateOf<Int?>(null)
        private set
    internal var hiddenTestMenuUnlocked by mutableStateOf(false)
        private set
    internal var checkUpdatesOnStart by mutableStateOf(true)
        private set
    /** 种子色下标（语义 token 的 seeds 顺序）；点选种子即关动态取色，见 [setSeed]。 */
    var seedIndex by mutableIntStateOf(0)
    var reduceMotion by mutableStateOf(false)
    internal var glassVisualization by mutableStateOf(GlassVisualization.default)
        private set
    var backdropBlur: Boolean
        get() = glassVisualization.samplesBlur
        set(enabled) { glassVisualization = GlassVisualization.migrateLegacy(enabled) }
    var previewText by mutableStateOf(DEFAULT_PREVIEW)
    var previewOverrides by mutableStateOf<Map<String, String>>(emptyMap())
    /**
     * 字体库筛选面板的开关：面板本体由 TokiApp 骨架画在内容根（hazeSource）之外
     *（与搜索面板同落位），开关状态必须放 ViewModel，LibraryScreen 只管点开。
     * 不进 savedState。
     */
    var libraryFiltersOpen by mutableStateOf(false)
    var librarySearchOpen by mutableStateOf(false)
        private set
    var librarySearchQuery by mutableStateOf("")
        private set
    var librarySearchFamilyId by mutableStateOf<String?>(null)
        private set

    fun toggleLibrarySearch() {
        if (librarySearchOpen) closeLibrarySearch() else {
            libraryFiltersOpen = false
            librarySearchOpen = true
        }
    }

    fun closeLibrarySearch() {
        librarySearchOpen = false
        librarySearchHeaderHeight = 56.dp
        updateLibrarySearch("")
    }

    fun updateLibrarySearch(query: String) {
        librarySearchQuery = query
        librarySearchFamilyId = null
    }

    internal fun selectLibraryFilename(suggestion: FontFilenameSuggestion) {
        librarySearchQuery = suggestion.filename
        librarySearchFamilyId = suggestion.familyId
    }

    /**
     * 字体页悬浮工具区（筛选 / 计数 / 视图切换三颗药丸 + 激活 chips 行）的实测高度：
     * 工具区本体由 TokiApp 骨架画在内容根（hazeSource）之外（磨砂采样要求，见
     * TokiApp 的工具区块注释），高度在那边量完写这里，LibraryScreen 的列表按它
     * 算顶部内容边距，第一行不被工具区压住。不进 savedState。
     */
    var libraryToolbarHeight by mutableStateOf(48.dp)
    internal var librarySearchHeaderHeight by mutableStateOf(56.dp)
    /** 安装页主页的机型搜索状态：开关钮在顶栏、搜索框在页里，所以放 ViewModel。不进 savedState。 */
    var installSearchOpen by mutableStateOf(false)
    var installSearchQuery by mutableStateOf("")
    /** 安装页三个板块的收起状态（板块 key 集合）；默认全展开。 */
    var collapsedInstallSections by mutableStateOf<Set<String>>(emptySet())
    fun toggleInstallSection(key: String) {
        collapsedInstallSections = if (key in collapsedInstallSections) collapsedInstallSections - key else collapsedInstallSections + key
    }
    // 滚动位置：一级页的列表状态统一放 ViewModel——页面切换是手动换页（AnimatedContent），
    // 一级页离开组合后局部 remember 的滚动状态就丢了，返回时列表回到顶部（用户反馈）。
    // 放这里与 tab/installPage 等导航状态同寿命，进二级页再回来位置还在。
    val installListState = androidx.compose.foundation.lazy.LazyListState()
    val libraryListState = androidx.compose.foundation.lazy.LazyListState()
    val librarySectionRowState = androidx.compose.foundation.lazy.LazyListState()
    val libraryGridState = androidx.compose.foundation.lazy.grid.LazyGridState()
    /** 字体库视图模式：0 = 列表（Google Fonts 式发丝线行），1 = 网格。 */
    var libraryViewMode by mutableStateOf(0)
    /** 字体库筛选（下载状态）：0 = 全部，1 = 已下载，2 = 未下载。来源/分类筛选仍走 groupId/sectionId。 */
    var libraryDownloadedFilter by mutableStateOf(0)
    /** 字体库语言筛选：书写系统 / 语言 / 分类（数据见 FamilyLanguageData），null = 未启用。 */
    var libraryScriptFilter by mutableStateOf<String?>(null)
    var libraryLanguageFilter by mutableStateOf<String?>(null)
    var libraryCategoryFilter by mutableStateOf<String?>(null)
    /** 筛选面板的预览覆盖文字：非空时列表预览行用它（仍按各族自身字体渲染），空 = 用全局/单族预览。 */
    var libraryPreviewOverride by mutableStateOf("")
    /** 字体库列表预览字号（sp）：筛选面板的滑杆调它，默认 30（网格按比例缩小）。 */
    var libraryPreviewSizeSp by mutableIntStateOf(30)

    /** 清除字体库全部筛选与预览覆盖（筛选面板「重置」与激活 chips 行的「清除」共用）。 */
    fun clearLibraryFilters() {
        libraryDownloadedFilter = 0
        libraryScriptFilter = null
        libraryLanguageFilter = null
        libraryCategoryFilter = null
        libraryPreviewOverride = ""
        sectionId = "all"
        setGroup("all")
    }
    val toolReleasesListState = androidx.compose.foundation.lazy.LazyListState()
    val toolModelsListState = androidx.compose.foundation.lazy.LazyListState()
    val settingsScrollState = androidx.compose.foundation.ScrollState(0)
    val settingsStorageScrollState = androidx.compose.foundation.ScrollState(0)
    var groupId by mutableStateOf(savedState["groupId"] ?: "all")
    var sectionId by mutableStateOf(savedState["sectionId"] ?: "all")
    var tab by mutableIntStateOf(savedState["tab"] ?: 0)
    var openFamilyId by mutableStateOf<String?>(savedState["openFamilyId"])
    var installPage by mutableStateOf(savedState["installPage"] ?: "fonts")
    /** 设置页的二级页面："main" 索引 / "general" 通用 / "storage" 存储 / "files" 字体文件管理 / "about" 关于。 */
    var settingsPage by mutableStateOf(savedState["settingsPage"] ?: "main")
    /** 更新提醒（TokiMusic 机制）：检查只负责填充 offer，下载状态归 UpdatePrompt 自己持有。 */
    var updateOffer by mutableStateOf<LatestRelease?>(null)
    var updateChecking by mutableStateOf(false)
    internal var manualUpdateExpanded by mutableStateOf(false)
        private set
    internal var manualUpdateResult by mutableStateOf<UpdateCheckResult?>(null)
        private set
    private var updateDismissed = false
    var message by mutableStateOf<String?>(null)
    /** 每次 flash 自增：同一条文案连发两次也不会被 LaunchedEffect 当成“没变”丢掉。 */
    var messageSeq by mutableIntStateOf(0)
        private set
    var cacheBytes by mutableLongStateOf(0L)
        private set

    /** 一键下载全部的聚合进度（非 null = 进行中；状态在 ViewModel，切标签页不丢失）。 */
    var bulk by mutableStateOf<BulkProgress?>(null)
        private set

    /** 安装器仓库的 Release 列表（按工具 id 缓存，只取最近 5 个版本）。 */
    var toolReleases by mutableStateOf<Map<String, List<ToolRelease>>>(emptyMap())
        private set
    var toolReleasesLoading by mutableStateOf<Set<String>>(emptySet())
        private set
    var toolReleasesError by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    private var bulkJob: Job? = null
    private var bulkFaces: List<FontFace> = emptyList()
    private var bulkSettled = false

    init {
        themeMode = prefs.getInt(KEY_THEME, 0)
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC, false)
        designAccentArgb = if (prefs.contains(KEY_ACCENT)) prefs.getInt(KEY_ACCENT, 0) else null
        hiddenTestMenuUnlocked = prefs.getBoolean(KEY_HIDDEN_TEST, false)
        checkUpdatesOnStart = prefs.getBoolean(KEY_CHECK_UPDATES, true)
        if (!hiddenTestMenuUnlocked && settingsPage == "testing") settingsPage = "main"
        seedIndex = prefs.getInt(KEY_SEED, 0)
        reduceMotion = prefs.getBoolean(KEY_REDUCE_MOTION, false)
        glassVisualization = GlassVisualization.fromPercentage(prefs.getInt(KEY_GLASS_VISUALIZATION, GlassVisualization.migrateLegacy(prefs.getBoolean(KEY_BACKDROP_BLUR, true)).percentage))
        previewText = prefs.getString(KEY_PREVIEW, DEFAULT_PREVIEW) ?: DEFAULT_PREVIEW
        previewOverrides = decodeOverrides(prefs.getString(KEY_PREVIEW_OVERRIDES, null))
        viewModelScope.launch {
            // 导航状态写进 SavedStateHandle：进程被杀后回来，tab、详情页、搜索、筛选都还在。
            snapshotFlow { listOf(tab, openFamilyId, installPage, settingsPage, groupId, sectionId) }.collect {
                savedState["tab"] = tab
                savedState["openFamilyId"] = openFamilyId
                savedState["installPage"] = installPage
                savedState["settingsPage"] = settingsPage
                savedState["groupId"] = groupId
                savedState["sectionId"] = sectionId
            }
        }
        loadCatalog()
        loadCachedModelDb()
    }

    // ---- Read-only repository compatibility catalogue; never used by automatic matching. ----
    internal var compatibilityCatalogue by mutableStateOf(CatalogueView())
        private set
    private var compatibilityRefreshJob: Job? = null
    private var lastCompatibilityAttempt = -1L

    fun refreshCompatibilityCatalogue(force: Boolean = false) {
        if (compatibilityRefreshJob?.isActive == true) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (!force && lastCompatibilityAttempt >= 0 &&
            now - lastCompatibilityAttempt < CompatibilityCatalogue.TTL_MS) return
        lastCompatibilityAttempt = now
        val app = getApplication<Application>()
        compatibilityRefreshJob = viewModelScope.launch {
            val loaded = compatibilityCatalogue
            compatibilityCatalogue = loaded.copy(refreshing = true)
            val local = if (loaded.snapshot == null) {
                withContext(Dispatchers.IO) { CompatibilityCatalogue.load(app) }
            } else loaded
            compatibilityCatalogue = local.copy(refreshing = true)
            compatibilityCatalogue = withContext(Dispatchers.IO) {
                CompatibilityCatalogue.refresh(app, local)
            }
        }
    }

    // ---- 共享机型库联网更新（与 Pro 共建的一份库，见 ModelDb）----

    private fun modelDbCacheFile(): File =
        File(getApplication<Application>().filesDir, ModelDb.CACHE_FILE_NAME)

    /** 启动时读本地缓存的机型库：解析通过且版本更高才换上，全程静默。 */
    fun loadCachedModelDb() {
        val cache = modelDbCacheFile()
        if (!cache.exists()) return
        val text = runCatching { cache.readText() }.getOrNull() ?: return
        val parsed = ModelDb.parseJson(text) ?: return
        ModelDb.useIfNewer(parsed)
    }

    private var modelDbRefreshAttempted = false

    /**
     * 进入机型支持 / 安装页时静默拉取共享机型库（每进程最多试一次）：
     * 版本严格更高才替换并落缓存；无网、HTTP 错误、解析失败全部静默，
     * 页面永远用当前生效副本（内置或上次缓存）完整渲染。
     */
    fun refreshModelDb() {
        if (modelDbRefreshAttempted) return
        modelDbRefreshAttempted = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val client = okhttp3.OkHttpClient.Builder()
                    .callTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
                    .build()
                val request = okhttp3.Request.Builder()
                    .url(ModelDb.REMOTE_URL)
                    .header("User-Agent", "tokifonts/${BuildConfig.VERSION_NAME}")
                    .build()
                val text = client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@launch
                    response.body?.string() ?: return@launch
                }
                val parsed = ModelDb.parseJson(text) ?: return@launch
                if (ModelDb.useIfNewer(parsed)) {
                    runCatching { modelDbCacheFile().writeText(text) }
                }
            } catch (_: Throwable) {
                // 静默：机型库更新失败不打扰用户，内置/缓存副本继续生效。
            }
        }
    }

    /** 目录加载失败后，错误页的“重试”按钮走这里。 */
    fun retryLoad() {
        if (catalog != null) return
        loadError = null
        loadCatalog()
    }

    private fun loadCatalog() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = getApplication<Application>().assets.open("catalog.json").bufferedReader().use { it.readText() }
                val parsed = Catalog.parse(json)
                onMain {
                    catalog = parsed
                    refreshLocal()
                    if (parsed.skipped > 0) flash("目录里有 ${parsed.skipped} 条损坏记录，已跳过")
                }
            } catch (error: Throwable) {
                onMain { loadError = error.message ?: "字库索引读取失败" }
            }
        }
    }

    fun prepareForTest() {
        val json = getApplication<Application>().assets.open("catalog.json").bufferedReader().use { it.readText() }
        catalog = Catalog.parse(json)
        refreshLocal()
        catalog?.face("3001")?.let { face ->
            store.previewFile(face, allowNetwork = false)?.let { file -> typefaces.put(typeKey(face, null), Typeface.createFromFile(file)) }
        }
    }

    fun status(id: String): FaceStatus = downloads[id] ?: FaceStatus.Absent

    /**
     * 预览渲染实际用的 face：已下载的优先（规则见 [FontFamily.previewFace]）。
     * 读 [downloads] 状态，下载完成/删除时调用方组合会重算，预览随即换成（或撤下）真实字形。
     */
    fun previewFace(family: FontFamily): FontFace? =
        family.previewFace(downloads.filterValues { it is FaceStatus.Ready }.keys)

    fun setGroup(id: String) {
        groupId = id
        val section = catalog?.sections?.firstOrNull { it.id == sectionId }
        if (id != "all" && section != null && section.group != id) sectionId = "all"
    }

    fun persistTheme(mode: Int) {
        themeMode = mode
        prefs.edit().putInt(KEY_THEME, mode).apply()
    }

    fun toggleDynamic() {
        dynamicColor = !dynamicColor
        prefs.edit().putBoolean(KEY_DYNAMIC, dynamicColor).apply()
        flash(if (dynamicColor) "已开启动态取色" else "已关闭动态取色")
    }

    fun setDynamic(enabled: Boolean) {
        dynamicColor = enabled
        prefs.edit().putBoolean(KEY_DYNAMIC, enabled).apply()
    }

    /** 点选种子色即切到种子方案并关动态取色（TokiStudio 外观页同款行为）。 */
    fun setSeed(index: Int) {
        seedIndex = index
        dynamicColor = false
        designAccentArgb = null
        prefs.edit().putInt(KEY_SEED, index).putBoolean(KEY_DYNAMIC, false).remove(KEY_ACCENT).apply()
    }

    internal fun persistDesignAccent(value: Int?) {
        designAccentArgb = value?.or(0xFF000000.toInt())
        dynamicColor = false
        if (value == null) seedIndex = 0
        prefs.edit().apply {
            if (designAccentArgb == null) remove(KEY_ACCENT) else putInt(KEY_ACCENT, designAccentArgb!!)
            putBoolean(KEY_DYNAMIC, false)
            putInt(KEY_SEED, seedIndex)
        }.apply()
    }

    internal fun unlockTesting() {
        if (hiddenTestMenuUnlocked) return
        hiddenTestMenuUnlocked = true
        prefs.edit().putBoolean(KEY_HIDDEN_TEST, true).apply()
        flash("测试入口已开启")
    }

    internal fun persistCheckUpdatesOnStart(enabled: Boolean) {
        checkUpdatesOnStart = enabled
        prefs.edit().putBoolean(KEY_CHECK_UPDATES, enabled).apply()
    }

    fun persistReduceMotion(enabled: Boolean) {
        reduceMotion = enabled
        prefs.edit().putBoolean(KEY_REDUCE_MOTION, enabled).apply()
    }

    fun persistBackdropBlur(enabled: Boolean) {
        persistGlassVisualization(GlassVisualization.migrateLegacy(enabled))
    }

    internal fun persistGlassVisualization(value: GlassVisualization) {
        glassVisualization = value
        prefs.edit().putInt(KEY_GLASS_VISUALIZATION, value.percentage).putBoolean(KEY_BACKDROP_BLUR, value.samplesBlur).apply()
    }

    fun updatePreview(text: String) {
        previewText = text
        savePreviewSoon()
    }

    fun previewFor(familyId: String): String = previewOverrides[familyId] ?: previewText

    fun hasFamilyPreview(familyId: String) = familyId in previewOverrides

    fun setFamilyPreview(familyId: String, text: String) {
        previewOverrides = if (text == previewText) previewOverrides - familyId else previewOverrides + (familyId to text)
        savePreviewSoon()
    }

    fun clearFamilyPreview(familyId: String) {
        previewOverrides = previewOverrides - familyId
        savePreviewSoon()
    }

    /** 预览文字每敲一键只改内存，停 300ms 后再写盘，避免输入时反复写 SharedPreferences。 */
    private var previewSaveJob: Job? = null

    private fun savePreviewSoon() {
        previewSaveJob?.cancel()
        previewSaveJob = viewModelScope.launch {
            delay(300)
            prefs.edit().putString(KEY_PREVIEW, previewText).apply()
            saveOverrides()
        }
    }

    private fun saveOverrides() {
        val json = org.json.JSONObject()
        previewOverrides.forEach { (id, text) -> json.put(id, text) }
        prefs.edit().putString(KEY_PREVIEW_OVERRIDES, json.toString()).apply()
    }

    fun resetPreview() {
        updatePreview(DEFAULT_PREVIEW)
    }

    fun checkUpdate(manual: Boolean) {
        if (updateChecking) return
        if (!manual && (updateDismissed || !checkUpdatesOnStart)) return
        if (manual) {
            updateDismissed = false
            manualUpdateExpanded = true
            manualUpdateResult = null
        }
        updateChecking = true
        viewModelScope.launch {
            try {
                val result = AppUpdate.check(BuildConfig.VERSION_NAME)
                if (manual) {
                    manualUpdateResult = result
                } else if (result is UpdateCheckResult.UpdateAvailable) {
                    updateOffer = result.release
                }
            } finally {
                updateChecking = false
            }
        }
    }

    internal fun dismissManualUpdate() {
        manualUpdateExpanded = false
        manualUpdateResult = null
    }

    /** 关掉更新提醒：本次启动内不再自动弹（手动检查会重置这个标记）。下载由 UpdatePrompt 自己持有，这里没有要取消的下载。 */
    fun dismissUpdate() {
        updateDismissed = true
        updateOffer = null
    }

    /**
     * 安装器仓库的最近 5 个 Release：读 GitHub API，不带 token（公开仓库）。
     * 取过的用缓存；[force] 时重新取。
     */
    fun loadToolReleases(tool: InstallerTool, force: Boolean = false) {
        if (tool.id in toolReleasesLoading) return
        if (!force && tool.id in toolReleases) return
        toolReleasesLoading = toolReleasesLoading + tool.id
        toolReleasesError = toolReleasesError - tool.id
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val list = fetchToolReleases(tool.repo)
                onMain {
                    toolReleasesLoading = toolReleasesLoading - tool.id
                    toolReleases = toolReleases + (tool.id to list)
                }
            } catch (error: Throwable) {
                onMain {
                    toolReleasesLoading = toolReleasesLoading - tool.id
                    toolReleasesError = toolReleasesError + (tool.id to (error.message ?: "读取失败"))
                }
            }
        }
    }

    fun refreshLocal() {
        val parsed = catalog ?: return
        // 进程被杀遗留的暂存残片没有任何代码路径会删（storedBytes 也不统计它）：刷新时顺手清掉。
        store.cleanOrphanParts(jobs.keys.toSet())
        // 成品在公共下载目录：先重建 MediaStore 索引，下面的存在性/占用都认这份索引。
        store.scan()
        val next = mutableMapOf<String, FaceStatus>()
        for ((id, state) in downloads) {
            if (state is FaceStatus.Downloading || state is FaceStatus.Queued || state is FaceStatus.Failed) next[id] = state
        }
        for (face in parsed.families.flatMap { it.faces }) {
            val uri = store.uri(face)
            // 只在索引里有还不够：文件被截断/损坏时至少要过一次文件头校验才标 Ready，
            // 与 download() 发布前的最终校验同一口径（按发布名扩展名判格式）。
            if (uri != null && store.headValid(face)) {
                next[face.id] = FaceStatus.Ready(uri)
            }
        }
        downloads = next
        cacheBytes = store.storedBytes()
    }

    fun download(face: FontFace) {
        val state = status(face.id)
        if (state is FaceStatus.Ready || state is FaceStatus.Downloading || state is FaceStatus.Queued) return
        if (jobs.containsKey(face.id)) return
        setStatus(face.id, FaceStatus.Queued)
        // LAZY 启动 + jobRef 回填：先把 job 登记进 jobs 再 start，保证 finally 按值删除时
        // 引用必然已赋值、且协程不可能在登记前就跑完（原先是先 launch 后赋值，有极小竞态窗口）。
        var jobRef: Job? = null
        val job = viewModelScope.launch(Dispatchers.IO, start = kotlinx.coroutines.CoroutineStart.LAZY) {
            var acquired = false
            try {
                slots.acquire()
                acquired = true
                if (!isActive) return@launch
                setStatus(face.id, FaceStatus.Downloading(0f))
                store.download(face) { progress -> setStatus(face.id, FaceStatus.Downloading(progress)) }
                onMain {
                    // 解压是阻塞调用，取消打不断：取消/清除全部之后任务仍会走到这里。
                    // 已取消的 job 不许把状态写回 Ready，否则界面上“复活”为已下载。
                    if (jobRef?.isCancelled == false) {
                        val uri = store.uri(face)
                        if (uri != null) {
                            downloads = downloads + (face.id to FaceStatus.Ready(uri))
                            cacheBytes = store.storedBytes()
                        } else {
                            refreshLocal()
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                store.part(face).delete()
                setStatus(face.id, FaceStatus.Absent)
                throw cancelled
            } catch (error: Throwable) {
                store.part(face).delete()
                setStatus(face.id, FaceStatus.Failed(error.message ?: "下载失败"))
            } finally {
                if (acquired) slots.release()
                // 按值删除：取消后立刻重下同一字体时，旧任务的 finally 不能抹掉新任务的登记。
                jobRef?.let { jobs.remove(face.id, it) }
            }
        }
        jobRef = job
        jobs[face.id] = job
        job.start()
    }

    fun downloadAll(family: FontFamily) {
        family.faces.forEach { download(it) }
    }

    /**
     * 一键下载全部：把全部未 Ready 的 face 入队，复用 [download] 的守卫
     * （已下载/下载中/排队中跳过）与 slots 并发信号量。聚合进度写进 [bulk]，
     * 由收集 downloads 状态的协程推进；全部 face 到达终态（Ready/Failed，
     * 或被手动取消）时弹汇总。预览联动不需要额外处理：列表与详情的预览读
     * readyIds，face 变 Ready 后 LaunchedEffect 会重新取 Typeface；
     * typefaces 缓存只存成功建出的 Typeface，从不缓存“文件不存在”的结果。
     */
    fun startBulkDownload() {
        if (bulkJob?.isActive == true) return
        val parsed = catalog ?: return
        val readyIds = downloads.filterValues { it is FaceStatus.Ready }.keys
        val pending = pendingDownloadFaces(parsed.families, readyIds)
        if (pending.isEmpty()) {
            flash("全部字体已下载")
            return
        }
        bulkFaces = pending
        bulkSettled = false
        bulk = BulkProgress(
            totalFaces = pending.size,
            doneFaces = 0,
            failedFaces = 0,
            totalBytes = pending.sumOf { it.bytes },
            doneBytes = 0L,
            currentLabel = pending.first().fileName,
        )
        pending.forEach { download(it) }
        bulkJob = viewModelScope.launch {
            snapshotFlow { downloads }.collect { map ->
                updateBulkProgress(map)
                if (bulkFaces.none { val s = map[it.id]; s is FaceStatus.Downloading || s is FaceStatus.Queued }) {
                    finishBulk()
                }
            }
        }
    }

    /**
     * 取消批量下载：只取消未完成的任务，已落盘的文件保留、不删除；
     * 失败的 face 保持 Failed 状态（可逐个重试）。结束时弹汇总。
     */
    fun cancelBulkDownload() {
        if (bulkJob == null) return
        // 先停收集器，避免它在取消过程中误判“全部结束”再弹一次汇总。
        val job = bulkJob
        bulkJob = null
        job?.cancel()
        bulkFaces.forEach { face ->
            val s = downloads[face.id]
            if (s is FaceStatus.Downloading || s is FaceStatus.Queued) cancel(face)
        }
        finishBulk()
    }

    private fun updateBulkProgress(map: Map<String, FaceStatus>) {
        val faces = bulkFaces
        if (faces.isEmpty()) return
        val done = faces.count { map[it.id] is FaceStatus.Ready }
        val failed = faces.count { map[it.id] is FaceStatus.Failed }
        var doneBytes = 0L
        for (face in faces) {
            when (val s = map[face.id]) {
                is FaceStatus.Ready -> doneBytes += face.bytes
                // 解压中（progress < 0）时文件已下完，按整文件计；下载中按进度折算。
                is FaceStatus.Downloading -> doneBytes += if (s.progress < 0f) face.bytes else (face.bytes * s.progress).toLong()
                else -> Unit
            }
        }
        val current = faces.firstOrNull { val s = map[it.id]; s is FaceStatus.Downloading || s is FaceStatus.Queued }
        bulk = BulkProgress(
            totalFaces = faces.size,
            doneFaces = done,
            failedFaces = failed,
            totalBytes = faces.sumOf { it.bytes },
            doneBytes = doneBytes,
            currentLabel = current?.fileName.orEmpty(),
        )
    }

    private fun finishBulk() {
        if (bulkSettled) return
        bulkSettled = true
        bulkJob?.cancel()
        bulkJob = null
        val map = downloads
        val done = bulkFaces.count { map[it.id] is FaceStatus.Ready }
        val failed = bulkFaces.count { map[it.id] is FaceStatus.Failed }
        bulkFaces = emptyList()
        bulk = null
        flash("已下载 $done 个，失败 $failed 个")
    }

    fun cancel(face: FontFace) {
        store.cancel(face.id)
        jobs.remove(face.id)?.cancel()
        store.part(face).delete()
        setStatus(face.id, FaceStatus.Absent)
    }

    fun delete(face: FontFace) {
        cancel(face)
        store.delete(face)
        typefaces.evictAll()
        refreshLocal()
    }

    fun clearPreviewCache() {
        viewModelScope.launch(Dispatchers.IO) {
            store.clearPreviewCache()
            typefaces.evictAll()
            onMain { flash("已清除预览缓存，正式下载未受影响") }
        }
    }

    fun clearAll() {
        jobs.values.toList().forEach { it.cancel() }
        jobs.clear()
        store.clear()
        downloads = emptyMap()
        cacheBytes = 0L
        typefaces.evictAll()
        flash("已清除本机字体")
    }

    /**
     * 详情页下载面板里已完成字重的「打开位置」：字体成品就在公共下载目录的
     * TokiFontsTest 文件夹里，直接打开那个文件夹（[openSystemDownloadsFolder]），
     * 不再需要旧版“先导出一份再打开”的绕行。
     */
    fun openInFileManager(face: FontFace) {
        if (!openSystemDownloadsFolder(getApplication())) {
            flash("无法打开文件管理器，字体在下载目录的 TokiFontsTest 文件夹：${store.displayName(face)}")
        }
    }

    fun share(face: FontFace) = runCatching { store.share(face) }.onFailure { flash(it.message ?: "无法分享") }

    fun cachedTypeface(face: FontFace, wght: Int?): Typeface? = typefaces.get(typeKey(face, wght))

    suspend fun typefaceFor(face: FontFace, wght: Int?, allowPreviewDownload: Boolean = false): Typeface? =
        withContext(Dispatchers.IO) {
            val key = typeKey(face, wght)
            typefaces.get(key)?.let { return@withContext it }
            val result = try {
                val file = store.previewFile(face, allowPreviewDownload) ?: return@withContext null
                if (face.variable && wght != null) {
                    Typeface.Builder(file).setFontVariationSettings("'wght' ${wght.coerceIn(1, 1000)}").build()
                } else {
                    Typeface.createFromFile(file)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return@withContext null
            }
            typefaces.put(key, result)
            result
        }

    // ---- 设备字体文件（设置 → 存储 → 设备字体文件）----
    /** 最近一次扫描到的设备字体文件（Download 目录下、MediaStore 对本应用可见的字体文件）。 */
    var deviceFontFiles by mutableStateOf<List<FontStore.DeviceFontFile>>(emptyList())
        private set

    /** 进入设备字体文件页时重新扫描，保证列表反映当下状态。 */
    fun refreshDeviceFontFiles() {
        viewModelScope.launch {
            deviceFontFiles = withContext(Dispatchers.IO) { store.scanDeviceFontFiles() }
        }
    }

    fun flash(text: String) {
        message = text
        messageSeq++
    }

    fun consumeMessage() {
        message = null
    }

    private fun typeKey(face: FontFace, wght: Int?) = face.id + ":" + if (face.variable) (wght ?: face.weight) else 0

    private fun setStatus(id: String, status: FaceStatus) = onMain { downloads = downloads + (id to status) }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    companion object {
        private const val KEY_THEME = "theme"
        private const val KEY_DYNAMIC = "dynamic"
        private const val KEY_ACCENT = "design_accent_argb"
        private const val KEY_HIDDEN_TEST = "hidden_test_menu_unlocked"
        private const val KEY_CHECK_UPDATES = "check_update_on_start"
        private const val KEY_SEED = "seed"
        private const val KEY_REDUCE_MOTION = "reduce_motion"
        private const val KEY_BACKDROP_BLUR = "backdrop_blur"
        private const val KEY_GLASS_VISUALIZATION = "glass_visualization"
        private const val KEY_PREVIEW = "preview"
        private const val KEY_PREVIEW_OVERRIDES = "preview_overrides"
        private fun decodeOverrides(raw: String?): Map<String, String> {
            if (raw.isNullOrBlank()) return emptyMap()
            val json = org.json.JSONObject(raw)
            return buildMap {
                json.keys().forEach { key -> put(key, json.optString(key)) }
            }
        }
    }
}
