package com.ichiyotsu.tokifonts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.ichiyotsu.codesign.blur.CodesignPullToRefresh
import io.github.ichiyotsu.codesign.blur.CodesignRefreshLabels
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray

/** 安装页工具的分组：前置工具是链路的前置（Shizuku 与 KernelSU 管理器），临时Root 是取得权限的链路，安装器是真正把字体写进系统的应用。 */
enum class ToolCategory { Prerequisite, RootTool, Installer }

// 注意：这个类必须是 public（不能是 internal），因为 FontsViewModel.loadToolReleases
// 是 public 函数，参数里用了它；Kotlin 不允许 public 函数暴露 internal 类型。
data class InstallerTool(
    val id: String,
    val name: String,
    val summary: String,
    val downloadLabel: String,
    val downloadUrl: String,
    val officialLabel: String,
    val officialUrl: String,
    /** 读 Release 用的仓库（owner/repo），安装页的“查看版本”按它取最近 5 个版本。 */
    val repo: String,
    /** 安装页分组（前置工具 / 临时Root / 安装器）。 */
    val category: ToolCategory,
    val steps: List<String>,
    val caution: String,
)

internal val InstallerTools = listOf(
    InstallerTool(
        id = "shizuku",
        category = ToolCategory.Prerequisite,
        name = "Shizuku",
        summary = "Shizuku 是一款开源工具，让普通应用无需 root 也能以 ADB（shell）权限调用系统接口，运行速度比反复执行 shell 命令更快。字体安装类应用通过 Shizuku 获得写入系统字体目录所需的权限，从而在不 root 的手机上安装字体。应用每次使用 Shizuku 权限都需要经过用户授权，只能在 Shizuku 里逐个应用开启。",
        downloadLabel = "打开 Releases",
        downloadUrl = "https://github.com/RikkaApps/Shizuku/releases",
        officialLabel = "官方网站",
        officialUrl = "https://shizuku.rikka.app/",
        repo = "RikkaApps/Shizuku",
        steps = listOf(
            "安装 Shizuku：从 Google Play（开发者 Rikka，包名 moe.shizuku.privileged.api）安装，或从 GitHub 仓库 RikkaApps/Shizuku 的 Releases 下载官方 APK。",
            "开启开发者选项：进入「设置 → 关于手机」，连续点按「版本号」7 次；再进入「开发者选项」，开启「USB 调试」。",
            "开启无线调试（Android 11 及以上，无需电脑）：在「开发者选项」里开启「无线调试」；打开 Shizuku，点「通过无线调试启动」→「配对」，再在「无线调试」页点「使用配对码配对设备」，把 6 位配对码填入 Shizuku 弹出的通知中。",
            "启动 Shizuku：回到 Shizuku 主界面点「启动」，看到「Shizuku 正在运行」即表示成功。",
            "授权字体应用：打开字体安装应用（如 SamFonts / zFont），按提示向 Shizuku 请求授权，在 Shizuku 的「已授权应用」中确认该应用已开启，然后即可在字体应用内安装字体。",
            "电脑启动方式（Android 10 及以下）：用 USB 连接电脑，开启 USB 调试后执行 adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh，再在 Shizuku 内确认已启动。",
        ),
        caution = "Shizuku 会把较高权限交给被你授权的应用。只授权你信任的换字体应用。ADB 权限不等于完整 root，有些机型光有 Shizuku 仍然换不了字体。无线调试启动的 Shizuku 在每次重启手机后都要重新启动一次（配对只需做一次），并请允许 Shizuku 在后台运行，否则服务可能被系统停止。",
    ),
    InstallerTool(
        id = "rootmygalaxy",
        category = ToolCategory.RootTool,
        name = "RootMyGalaxy",
        summary = "仓库名是 Root My Galaxy。它是支持列表里的三星机型上的 KernelSU 安装器，同样不是字体应用本身。",
        downloadLabel = "打开 Releases",
        downloadUrl = "https://github.com/BuSung-dev/Root-My-Galaxy/releases",
        officialLabel = "GitHub 仓库",
        officialUrl = "https://github.com/BuSung-dev/Root-My-Galaxy",
        repo = "BuSung-dev/Root-My-Galaxy",
        steps = listOf(
            "打开仓库，看它支持哪些机型和内核版本。应用会按机型和内核去选载荷，不在列表里就不要试。",
            "点上面的「打开 Releases」，从 Releases 安装它发布的包。项目写了可以用 Shizuku 作为其中一种运行方式。",
            "如果它报告 KernelSU 已经可用，再给换字体应用或 Shizuku 授权。",
            "然后用 tokifonts 下载的字体，在 SamFonts 或 zFont 里安装。",
        ),
        caution = "这是改内核权限的工具，有变砖和保修风险。不要按照来源不明的帖子去改命令。以这个仓库的 README 为准。",
    ),
    InstallerTool(
        id = "rootmygalaxy-next",
        category = ToolCategory.RootTool,
        name = "RootMyGalaxyNext",
        summary = "Root My Galaxy 的独立分支（作者 rushiranpise），包名 dev.rushiranpise.rmgnext，可与原版并存。它保留原版的设备 feed 与载荷契约，载荷目录维护在它自己的 Root-My-Galaxy-Payloads 仓库；除 KernelSU 外还多了 KernelSU-Next、ReSukiSU（BakaSU）与 KernelSU-Next+SUSFS 载荷口味，另有 Dirty Frag（CVE-2026-43284）第二条 root 路径、无线 ADB 配对与开机启动 Shizuku。它不是字体应用。",
        downloadLabel = "打开 Releases",
        downloadUrl = "https://github.com/rushiranpise/Root-My-Galaxy-Next/releases",
        officialLabel = "GitHub 仓库",
        officialUrl = "https://github.com/rushiranpise/Root-My-Galaxy-Next",
        repo = "rushiranpise/Root-My-Galaxy-Next",
        steps = listOf(
            "先确认机型和内核在覆盖范围内：在「机型支持」里核对——应用按机型列表加三段式内核版本（如 6.6.98）选载荷，能对上完整内核 release 的是精确匹配，只对上三段版本号的次一等。对不上就不要试。",
            "点上面的「打开 Releases」，安装它发布的 RootMyGalaxyNext APK。它有自己的包名，和原版 Root My Galaxy 并存，设置、历史与授权互不相通。",
            "打开应用，在载荷面板里选口味（KernelSU / KernelSU-Next / ReSukiSU / KernelSU-Next+SUSFS）；不在 feed 列表里的手机还可以走面板下方的 Dirty Frag 链，那条链不需要先装任何东西。",
            "按应用提示准备 shell 通道（机内 Shizuku 或无线 ADB 配对），选一种跑完整个流程。",
            "字体仍然要交给 SamFonts 或 zFont 这类安装器安装，RootMyGalaxyNext 本身不装字体。",
        ),
        caution = "这是改内核权限的工具，有变砖和保修风险。feed 里带 (test) 标记的是测试口味载荷，稳定性以项目自己的说明为准。不要按照来源不明的帖子去改命令。以这个仓库的 README 为准。",
    ),
    InstallerTool(
        id = "rootmygalaxy-ultra",
        category = ToolCategory.RootTool,
        name = "RootMyGalaxyUltra",
        summary = "Root-My-Galaxy-Next 的再分支（作者 xorpix），只面向 Galaxy S26 Ultra（代号 m3q）：临时 root，完整重启后失效。三条路线：SM-S948B 的 AZHL 固件走 M3Q/GhostLock 精确载荷（需要 Shizuku），BZL3 / BZL5 与 ZZLC 走新增 CVE-2026-99491 路线（需 Shizuku，上游 1Root-S26 已测），DirtyFrag 按内核家族自动匹配并降为备选。后端有 KernelSU、KernelSU-Next、BakaSU、KowSU、SukiSU Nova（新增，未真机确认）五种口味，另带 SusFS 2.4.0 模块。它不是字体应用。",
        downloadLabel = "打开 Releases",
        downloadUrl = "https://github.com/xorpix/Root-My-Galaxy-Ultra/releases",
        officialLabel = "GitHub 仓库",
        officialUrl = "https://github.com/xorpix/Root-My-Galaxy-Ultra",
        repo = "xorpix/Root-My-Galaxy-Ultra",
        steps = listOf(
            "先确认设备符合支持要求：Galaxy S26 Ultra（m3q）、arm64、4 KB 页、Android API 36 或更高、内核是 android16 / Linux 6.12 GKI 家族。已记录的固件在「机型支持」里核对。",
            "点上面的「打开 Releases」，安装它发布的 RootMyGalaxyUltra APK 并打开，在 Home 核对显示的机型与内核。",
            "在 Settings → Root Management → KernelSU flavour 里选后端（KernelSU / KernelSU-Next / BakaSU / KowSU）。一次开机只用一个后端，换后端要先完整重启。",
            "按固件走对应路线：SM-S948B 的 AZHL 固件从完整重启开始，用无线调试启动 Shizuku（以 shell 身份运行）并授权，再从 Home 开始运行，开机满 3 分钟后载荷才会启动；其他变种走 DirtyFrag，从完整重启开始、直接从 Home 运行，不需要 Shizuku。",
            "等结果出来，在对应管理器里确认后端在工作，并按提示给 Root My Galaxy Ultra 授超级用户权限。完整重启后 root 失效，要再跑一遍；失败或超时后也要完整重启再试。",
            "字体仍然要交给 SamFonts 或 zFont 这类安装器安装，RootMyGalaxyUltra 本身不装字体。",
        ),
        caution = "root 尝试可能让手机卡死或重启。每次都从完整重启开始，失败或结果不确定后也要完整重启再试，并先备份重要数据。应用能识别某个地区版本不等于在那台机器上实测过，未经实测的组合以项目文档的验证说明为准。",
    ),
    InstallerTool(
        id = "root-my-s24",
        category = ToolCategory.RootTool,
        name = "root-my-s24",
        summary = "面向部分三星 Galaxy S24 固件的工具，项目说明是在不解锁 bootloader 的情况下加载 KernelSU。它本身不是字体应用。",
        downloadLabel = "打开 Releases",
        downloadUrl = "https://github.com/nanoturtle1145/root-my-s24/releases",
        officialLabel = "GitHub 仓库",
        officialUrl = "https://github.com/nanoturtle1145/root-my-s24",
        repo = "nanoturtle1145/root-my-s24",
        steps = listOf(
            "先读仓库 README，确认你的机型和固件在它列出的范围内。不匹配就不要安装。",
            "点上面的「打开 Releases」：Release 里有好几份安装包，按项目说明选对应机型的那一份。",
            "这个工具的目的是取得 KernelSU。取得之后，重启可能会失效，细节以项目自己的说明为准。",
            "字体仍然要交给 SamFonts 或 zFont 这类安装器。tokifonts 只负责把字体文件下载到本机。",
        ),
        caution = "可能变砖、影响 Knox、丢数据，重启后也可能失效。本页不写利用细节。只在你自己的设备上、读完官方说明后再决定。",
    ),
    InstallerTool(
        id = "samtimer",
        category = ToolCategory.RootTool,
        name = "SamTimer",
        summary = "SamTimer 是 CVE-2026-98260（posix-cpu-timers UAF）的参考实现，三星 One UI 9.0 / 内核 6.1.162 上的临时 root 引擎；root-my-s24 的 98260 引擎即参考它实现。它不是字体应用。",
        downloadLabel = "打开 Releases",
        downloadUrl = "https://github.com/RiosWesley/SamTimer/releases",
        officialLabel = "GitHub 仓库",
        officialUrl = "https://github.com/RiosWesley/SamTimer",
        repo = "RiosWesley/SamTimer",
        steps = listOf(
            "先确认机型和固件在覆盖范围内：它面向三星 One UI 9.0 / 内核 6.1.162，载荷按构建号定标，构建号对不上就不要用。",
            "到它的 GitHub 仓库读说明。公共载荷（libtimer）覆盖 EZIF / EZJ1。",
            "它只负责临时 root 这一步：拿到 root 后按链路加载 KernelSU，重启后失效，下次开机要重新跑。",
            "字体仍然要交给 SamFonts 或 zFont 这类安装器安装，SamTimer 本身不装字体。",
        ),
        caution = "这是利用内核漏洞的临时 root 引擎，可能变砖、影响 Knox 或丢失数据，重启后也可能失效。本页不写利用细节。只在你自己的设备上、读完官方说明后再决定。",
    ),
    InstallerTool(
        id = "time-my-galaxy",
        category = ToolCategory.RootTool,
        name = "Time-My-Galaxy",
        summary = "Time-My-Galaxy 是 CVE-2026-98260 timerfd 漏洞的利用工具加 Shizuku 启动器：通过 Shizuku 以 shell 用户身份运行，加载 KernelSU 3.2.5 或 KernelSU-Next 3.4.2。载荷不打包在应用里，按当前固件的 PDA 构建号（ro.build.version.incremental）在线下载签名包；需要 Android 12 或更高版本。它不是字体应用。",
        downloadLabel = "打开 Releases",
        downloadUrl = "https://github.com/MocLG/Time-My-Galaxy/releases",
        officialLabel = "GitHub 仓库",
        officialUrl = "https://github.com/MocLG/Time-My-Galaxy",
        repo = "MocLG/Time-My-Galaxy",
        steps = listOf(
            "先确认固件在覆盖范围内：在「机型支持」里核对你的 PDA 构建号在它的支持列表里，对不上就不要用。首次运行需要联网，应用会下载当前构建的签名载荷包并留作离线使用。",
            "启动 Shizuku，并让它以 shell 用户身份运行。",
            "打开 Time-My-Galaxy，批准自动弹出的 Shizuku 授权提示。",
            "点「Run exploit」：应用把签名载荷放入 /data/local/tmp/wr 并植入，期间让手机静置 10–60 秒。",
            "等到显示 done，应用会给出 Root checks（root、ksud、模块、管理器）的结果。每次开机只能植入一次，要再跑必须真正重启一次，软重启不算。",
            "字体仍然要交给 SamFonts 或 zFont 这类安装器安装，Time-My-Galaxy 本身不装字体。",
        ),
        caution = "这是内核漏洞利用：植入失败可能留下失效的定时器队列状态并触发内核 panic——panic 本身无害，设备会自动重启且不写存储。只在你自己的、能用强制重启（电源键 + 音量下约 10 秒）恢复的设备上用。植入成功后进程会驻留，不要强杀，清理只能靠重启。",
    ),
    InstallerTool(
        id = "ghostsam",
        category = ToolCategory.RootTool,
        name = "GhostSam",
        summary = "GhostSam 是三星 Galaxy S22 / S26 / Z Fold8 的内核提权工具包，临时 root 到重启为止，配套的管理器应用通过 ADB 驱动整个流程。两条安装路径：按 KMI 匹配的 dirtyfrag 链（CVE-2026-43284，项目推荐，无竞态）和按机型系列匹配的 Ghostlock 竞态链（CVE-2026-43499）；需要 Android 12 或更高版本、内核 5.10–6.18。它不是字体应用。",
        downloadLabel = "打开 Releases",
        downloadUrl = "https://github.com/snothin/GhostSam/releases",
        officialLabel = "GitHub 仓库",
        officialUrl = "https://github.com/snothin/GhostSam",
        repo = "snothin/GhostSam",
        steps = listOf(
            "先确认设备在覆盖范围内：在「机型支持」里核对你的机型系列或内核 KMI。固件按内核基线匹配，未知的组合会直接拒绝运行，不会尝试写内核。",
            "在支持的设备上安装它的 APK，开启 USB 调试并通过 ADB 连接——管理器应用通过 ADB 驱动整个流程。",
            "在应用里选安装路径：dirtyfrag（推荐）一次运行即部署 KernelSU 内核模块并直接晚加载，没有竞态要赢；Ghostlock 链是所选系列的竞态利用，运行中设备会重启，重启后由应用完成 KernelSU 的晚加载。",
            "root 只保留到下一次重启，重启后要重新跑一遍链路。",
            "字体仍然要交给 SamFonts 或 zFont 这类安装器安装，GhostSam 本身不装字体。",
        ),
        caution = "项目声明仅供安全研究与教育，只用于你自己拥有并控制的设备。运行 Ghostlock 链会重启设备，会话期间 SELinux 可能被置为 permissive，强行套用错误的内核基线可能永久变砖。操作前请读完项目 README 的免责声明。",
    ),
    InstallerTool(
        id = "dirtyfrag",
        category = ToolCategory.RootTool,
        name = "DirtyFrag",
        summary = "DirtyFrag 是 diabl0w/DFRoot 的分支（作者 mitschud），用 CVE-2026-43284 的页缓存写原语给三星设备临时 root：One UI 风格界面，不需要解锁 bootloader、不需要 Shizuku，root 只保留到重启。1.10 起它不再自带 ksud，而是从所选 SU 管理器的 libksud.so 取，所以管理器必须自带这个库。仓库预置了 8 个按 KMI 区分的内核模块。它不是字体应用。",
        downloadLabel = "打开 Releases",
        downloadUrl = "https://github.com/mitschud/DirtyFrag/releases",
        officialLabel = "GitHub 仓库",
        officialUrl = "https://github.com/mitschud/DirtyFrag",
        repo = "mitschud/DirtyFrag",
        steps = listOf(
            "先装一个自带 libksud.so 的 SU 管理器：三星设备必须用 diabl0w 的 KernelSU；其他设备可用 KernelSU、KernelSU-Next、KowSU 或 BakaSU。管理器不带这个库就拿不到 root。",
            "点上面的「打开 Releases」，安装 DirtyFrag 的 APK。",
            "打开 DirtyFrag，在 SU Manager 卡里选好刚才装的管理器，点 Run exploit，等它跑完（运行窗口约 70 秒，不要因为进度慢就重复点）。",
            "root 是临时的：重启后内核模块和 su 都消失，手机回到未 root 状态，要再 root 重新跑一遍。重装 DirtyFrag 后应用 UID 会变，要在管理器里重新授权。",
            "字体仍然要交给 SamFonts 或 zFont 这类安装器安装，DirtyFrag 本身不装字体。",
        ),
        caution = "能不能用取决于设备的内核与安全补丁：内核太新、厂商回移了官方修复、或撞上已知的意外缓解（常见于 6.1 内核）都会直接失败，没有绕法。操作前请读完项目 README。",
    ),
    InstallerTool(
        id = "galaxycrash",
        category = ToolCategory.RootTool,
        name = "GalaxyCrash",
        summary = "GalaxyCrash 是 DirtyFrag 的稳定性分支（作者 RemiPelloux），同样用 CVE-2026-43284 给三星 Galaxy 临时 root，重启即消失。它在真机上修了上游两个缺陷：全新安装 KernelSU 时把模块设为 Disabled 会让运行中途中止、还留下 SELinux permissive；以及失败的运行会被误判成已 root——现在要 /dev/df 与 /dev/dfm6 两个标记齐全才算成功。作者只在一台 Galaxy S26 Ultra 的一个构建上验证过。它不是字体应用。",
        downloadLabel = "打开 Releases",
        downloadUrl = "https://github.com/RemiPelloux/GalaxyCrash/releases",
        officialLabel = "GitHub 仓库",
        officialUrl = "https://github.com/RemiPelloux/GalaxyCrash",
        repo = "RemiPelloux/GalaxyCrash",
        steps = listOf(
            "先装 SU 管理器，再装 GalaxyCrash：三星设备必须用 diabl0w 的 KernelSU，其他设备可用官方 KernelSU；管理器要自带 libksud.so。设备要求 64 位 ARM（arm64-v8a）、Android 12–17，Shizuku 不需要。",
            "点上面的「打开 Releases」，安装 GalaxyCrash 的 APK。",
            "打开 GalaxyCrash，点 SU Manager 卡，选好刚才装的管理器。",
            "点 Run，它会问两次确认（这是设计，不是 bug）。看日志，成功以「bootstrap: starting SU daemon」结束，状态变 Rooted，管理器里能看到模块上线。",
            "撤销就是重启；要长期不用直接卸载应用。字体仍然要交给 SamFonts 或 zFont 这类安装器安装，GalaxyCrash 本身不装字体。",
        ),
        caution = "这是提权工具：运行失败可能留下 SELinux permissive、可能 bootloop、可能触发 Knox。作者只在 Galaxy S26 Ultra（SM-S948B、构建 S948BXXU4BZI6、2026 年 9 月补丁）上验证过，其他设备和构建都没有实测保证。只在你自己的设备上、读完项目说明后再决定。",
    ),
    InstallerTool(
        id = "kernelsu",
        category = ToolCategory.Prerequisite,
        name = "KernelSU",
        summary = "KernelSU 是内核级 root 管理器：这里只装它的管理器 APK，root 本身由「临时Root」板块的工具取得，之后在管理器里给字体应用授权。",
        downloadLabel = "打开 Releases",
        downloadUrl = "https://github.com/tiann/KernelSU/releases/latest",
        officialLabel = "官方网站",
        officialUrl = "https://kernelsu.org/",
        repo = "tiann/KernelSU",
        steps = listOf(
            "点上面的「打开 Releases」，下载并安装 KernelSU 管理器 APK。",
            "用「临时Root」板块的工具取得 root，回到管理器确认状态正常，再给 SamFonts / zFont 这类字体应用授权。",
        ),
        caution = "只从官方仓库下载管理器，来路不明的 APK 不要装。",
    ),
    InstallerTool(
        id = "samfonts",
        category = ToolCategory.Installer,
        name = "SamFonts",
        summary = "三星 One UI 上用来生成并安装字体包的应用。仓库说明写它可以用 Shizuku，也可以走不需要 root 的方式，具体以你手机上的系统版本为准。",
        downloadLabel = "下载安装包",
        downloadUrl = "https://github.com/fahadalijaved/SamFonts/releases/download/v4.3.3/SamFonts-4.3.3-universal.apk",
        officialLabel = "GitHub 仓库",
        officialUrl = "https://github.com/fahadalijaved/SamFonts",
        repo = "fahadalijaved/SamFonts",
        steps = listOf(
            "点上面的「下载安装包」安装 SamFonts。三星可能会弹出 Knox 提示，按你自己的判断处理。",
            "在 tokifonts 里把要用的字体保存到「下载」，或点「用其他应用打开」。",
            "打开 SamFonts，按应用里的字体方式来。没有 root 时先试它提供的普通方式；已经跑着 Shizuku 时，再在应用里改用 Shizuku 并授权。",
            "选中字体并安装。然后到系统设置的显示、字体大小和样式里切换。",
        ),
        caution = "只在部分三星 One UI 上有效。系统更新可能让这种方法失效。三星已在 2026 年 10 月从服务端关闭 Knox 审批（开发者在 v4.2.1 说明中自述）：此后非 root 方式的新装与重新审批会被拒绝，已审批的安装不受影响，root 与 Shizuku 方式也不受影响。不要给不认识的字体包超出需要的权限。",
    ),
    InstallerTool(
        id = "zfont",
        category = ToolCategory.Installer,
        name = "zFont 3",
        summary = "zFont 的换字体应用。这里给的是官网页面上的 GitHub 直装包，不是应用商店里的那一版。",
        downloadLabel = "下载 GitHub 版",
        downloadUrl = "https://github.com/zFont/Host/releases/download/zFont/zfont_latest.apk",
        officialLabel = "官方页面",
        officialUrl = "https://zfont.github.io/",
        repo = "zFont/Host",
        steps = listOf(
            "点上面的「下载 GitHub 版」安装。官网也写了应用商店地址，那是另一条分发渠道。",
            "在 zFont 里导入 tokifonts 保存的 ttf 或 otf，或从它自己的字库里选。",
            "按手机品牌选对应的应用方式。zFont 的说明把 Shizuku 写成 Android 12 以后比较稳的一种文件处理方式。",
            "先预览，再应用。应用之后到系统的字体设置里确认。",
        ),
        caution = "不同品牌的步骤不一样，系统更新后可能失效。社区实测：旧方式在 One UI 8.5 / 2026 年 3 月补丁后失效；3.9.2.3 起的新方式在 One UI 8–9 上有可用报告。不要从官网和这个 GitHub 仓库以外的镜像站下载 zFont。",
    ),
)

/** 一个工具的仓库 Release 里的一个文件。 */
data class ToolReleaseAsset(val name: String, val url: String, val size: Long)

/** 一个工具的仓库 Release（最近 5 个之一）。 */
data class ToolRelease(
    val tag: String,
    val name: String,
    val htmlUrl: String,
    val assets: List<ToolReleaseAsset>,
)

private val releasesHttp = OkHttpClient.Builder()
    .callTimeout(30, TimeUnit.SECONDS)
    .readTimeout(30, TimeUnit.SECONDS)
    .build()

/** 读一个公开仓库的最近 5 个 Release（不带 token；草稿跳过）。 */
fun fetchToolReleases(repo: String): List<ToolRelease> {
    val request = Request.Builder()
        .url("https://api.github.com/repos/$repo/releases?per_page=5")
        .header("User-Agent", "tokifonts (https://github.com/ichiyotsu/Tokifonts)")
        .header("Accept", "application/vnd.github+json")
        .build()
    releasesHttp.newCall(request).execute().use { response ->
        if (!response.isSuccessful) error("读取 Release 失败 HTTP ${response.code}")
        val array = JSONArray(response.body?.string().orEmpty())
        return buildList {
            for (index in 0 until array.length()) {
                val json = array.getJSONObject(index)
                if (json.optBoolean("draft")) continue
                val assets = buildList {
                    val list = json.optJSONArray("assets") ?: JSONArray()
                    for (j in 0 until list.length()) {
                        val asset = list.getJSONObject(j)
                        val name = asset.optString("name")
                        val url = asset.optString("browser_download_url")
                        if (name.isNotBlank() && url.startsWith("https://")) {
                            add(ToolReleaseAsset(name, url, asset.optLong("size")))
                        }
                    }
                }
                add(
                    ToolRelease(
                        tag = json.optString("tag_name").ifBlank { "未命名版本" },
                        name = json.optString("name"),
                        htmlUrl = json.optString("html_url"),
                        assets = assets,
                    ),
                )
            }
        }
    }
}

/** zFont 的 Google Play 入口：包名经 Play 商店页核对（列表就是 zFont 3 - Emoji & Font Changer）。 */
const val ZfontPlayUrl = "https://play.google.com/store/apps/details?id=com.htetznaing.zfont2"

/** Play 版版本号：Play 商店页正文读不到版本字段，按用户给的 3.9.2.3 写；zFont 官网徽章写的是 v3.9.2.2，可能已过期。 */
const val ZfontPlayVersion = "3.9.2.3"

/**
 * zFont/Host 里三个伴侣应用的介绍（按 Release 的 tag 键）：写进它们各自 Release 卡的文本栏，
 * APK 下载照常保留。Zalaxy 是作者的三星桥应用；Zyper 是给小米的桥应用；Scamsung 是第三方进阶路线。
 */
val ZfontCompanionIntros: Map<String, String> = mapOf(
    "Zalaxy" to "Zalaxy 是 zFont 作者做的三星专用桥应用：zFont 把字体打包好之后，由它走三星的字体通道装进 One UI。",
    "Zyper" to "Zyper 是 zFont 作者给小米 HyperOS / MIUI 做的桥应用，防止自定义主题和字体被系统自动恢复成默认，与三星无关。",
    "Scamsung" to "Scamsung 是开源第三方工具，借 Shizuku 或 root 把 zFont 打好的 FlipFont 包应用到 One UI，是普通方法失效后的进阶路线。",
)

/**
 * 版本页的 Release 排序（纯函数）：只有 zFont 特殊——它自己的 Release（tag 为 zFont）
 * 置顶，其余工具原样（API 返回的新到旧顺序）。
 */
fun arrangeToolReleases(toolId: String, releases: List<ToolRelease>): List<ToolRelease> =
    if (toolId == "zfont") {
        releases.filter { it.tag == "zFont" } + releases.filter { it.tag != "zFont" }
    } else {
        releases
    }

/** 伴侣应用的介绍：只有 zFont 的 Zalaxy / Zyper / Scamsung 三个 Release 有，其余返回 null。 */
fun zfontCompanionIntro(toolId: String, release: ToolRelease): String? =
    if (toolId == "zfont") ZfontCompanionIntros[release.tag] else null

/**
 * 版本页实际展示的资产（纯函数）：zFont 本体的 zfont_latest.apk 与
 * zfont_v3.9.2.5-sideload-release.apk 是同一个包（大小同为 17,925,296 字节），
 * 只保留带版本号的 3.9.2.5，前者不展示；其余原样。
 */
fun visibleToolReleaseAssets(toolId: String, release: ToolRelease): List<ToolReleaseAsset> =
    if (toolId == "zfont" && release.tag == "zFont") {
        release.assets.filter { it.name != "zfont_latest.apk" }
    } else {
        release.assets
    }

/**
 * 安装器工具的二级页面：读它仓库最近 5 个 Release。
 * 有 apk 文件的直接给下载按钮（点一下走系统下载）；
 * 没有 apk 的给打开版本页的入口，不猜文件名。
 * zFont 例外：本体 Release 置顶并带 Google Play 入口、去掉与 3.9.2.5 重复的
 * latest 包；Zalaxy / Zyper / Scamsung 三个伴侣 Release 的文本栏换成介绍，下载照常。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InstallToolReleases(vm: FontsViewModel, id: String, padding: PaddingValues) {
    val context = LocalContext.current
    val tool = InstallerTools.firstOrNull { it.id == id }
    LaunchedEffect(id) { tool?.let { vm.loadToolReleases(it) } }
    if (tool == null) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding.asPagePadding()),
            verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
        ) {
            Text("没有这个工具", style = MaterialTheme.typography.titleLarge)
        }
        return
    }
    val loading = id in vm.toolReleasesLoading
    val error = vm.toolReleasesError[id]
    val releases = vm.toolReleases[id].orEmpty()
    LazyColumn(
        Modifier.fillMaxSize().contentEdgeFade(),
        state = vm.toolReleasesListState,
        contentPadding = padding.asPagePadding(),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        item {
            Text(tool.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.loadToolReleases(tool, force = true) }) { Text("刷新") }
                OutlinedButton(onClick = { if (!openLink(context, tool.officialUrl)) vm.flash("没有可以打开链接的应用") }) { Text(tool.officialLabel) }
                // 只有备了机型数据的工具才给这个入口（数据见 ToolModelSupport）。
                if (tool.id in ToolModelSupport) {
                    OutlinedButton(onClick = { vm.installPage = "models:${tool.id}" }) { Text("机型支持") }
                }
            }
        }
        if (installerGuide(tool.id) != null) {
            item(key = "illustrated-guide-entry") {
                OutlinedButton(onClick = { vm.installPage = "guide:${tool.id}" }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("图文教程")
                        InstallerGuideBetaBadge()
                    }
                }
            }
        }
        if (loading) {
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { LoadingIndicator() }
            }
        } else if (error != null) {
            item {
                Text("读取失败：$error", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            item {
                Button(onClick = { vm.loadToolReleases(tool, force = true) }) { Text("重试") }
            }
        } else if (releases.isEmpty()) {
            item {
                Text("这个仓库最近没有发布版本。", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            items(arrangeToolReleases(id, releases), key = { it.tag }) { release ->
                Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
                        Text(release.tag, style = MaterialTheme.typography.titleLarge)
                        if (release.name.isNotBlank() && release.name != release.tag) {
                            Text(release.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        // 伴侣应用（Zalaxy / Zyper / Scamsung）的文本栏放介绍，下载按钮照常保留。
                        zfontCompanionIntro(id, release)?.let { intro ->
                            Text(intro, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val shownAssets = visibleToolReleaseAssets(id, release)
                        val apks = shownAssets.filter { it.name.endsWith(".apk", ignoreCase = true) }
                        val others = shownAssets.filter { !it.name.endsWith(".apk", ignoreCase = true) }
                        apks.forEach { asset ->
                            Button(onClick = { if (!openLink(context, asset.url)) vm.flash("没有可以打开链接的应用") }) { Text(asset.name) }
                        }
                        others.forEach { asset ->
                            OutlinedButton(onClick = { if (!openLink(context, asset.url)) vm.flash("没有可以打开链接的应用") }) { Text(asset.name) }
                        }
                        // zFont 本体卡（已置顶）旁边给 Google Play 版入口。
                        if (id == "zfont" && release.tag == "zFont") {
                            OutlinedButton(onClick = { if (!openLink(context, ZfontPlayUrl)) vm.flash("没有可以打开链接的应用") }) { Text("Google Play 版（v$ZfontPlayVersion）") }
                        }
                        if (shownAssets.isEmpty()) {
                            OutlinedButton(onClick = { if (!openLink(context, release.htmlUrl)) vm.flash("没有可以打开链接的应用") }) { Text("打开此版本") }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 机型支持页的一组：一个版本标签行（如「OneUI9」）加一行空格分隔的构建号；标签为空表示不显示版本行。
 * [community] 为 true 表示这组是社区已验证支持（非该工具的官方清单）：它生成的固件
 * token 一律带「-CE*」后缀（用户 2026-12-07 定），含这类组的机型支持页会出一行脚注说明。
 */
data class ToolModelGroup(val label: String, val builds: String, val community: Boolean = false)

/** 机型支持页的一行：一个机型一条，标题是机型名，标题下按版本从新到旧重复「版本行 + 构建行」。 */
data class ToolModelEntry(
    val heading: String,
    val groups: List<ToolModelGroup>,
    /** Exact model identities from the support table (not inferred from firmware suffixes). */
    val modelCodes: List<String> = emptyList(),
)

/**
 * 各 Root 工具的机型/固件支持表，数据只来自项目设备列表文件，不外扩。
 * 统一格式：一个机型一条，标题是机型名（地区/版本限定词留在标题里）；标题下按 OneUI 版本
 * 从新到旧（9、8.5、8、7……）重复「版本行 + 构建行」：版本行写「OneUI<版本>」（无空格，
 * 版本号照抄来源、去掉末尾的 .0），构建行是该版本下的构建号，空格分隔。来源没给 One UI
 * 版本的构建排在最后：版本行写来源给的其他事实限定（如内核版本）；标识本身自带机型信息
 * （如完整 PDA 构建号）时省略版本行，构建行直接列完整字符串。不编造 One UI 版本。
 * - rootmygalaxy：rmg-targets-v3.json 的 20 个 payload，一条一个 payload，标题取 displayName 在
 *   " | " 之前的部分（同名时用 payloadId 里的构建号区分）；来源只有内核版本与型号代码，
 *   所以每条只有一组：版本行是「内核 <版本>」，构建行是型号代码（空格分隔）。
 * - root-my-s24：rms24-readme.md「三、支持设备」的两张表（已实测 + 已定标待验证，不含移植载荷表），
 *   按机型标题合并成一条，组按 One UI 版本从新到旧排。98260 引擎行或 readme 明确标注 One UI
 *   版本的行，构建行用来源的构建号后 4 位短号；没标注的行排在最后、省略版本行，构建行写完整
 *   固件构建号（Fold6 国行一行写的是共用 DZF2，照抄）。一行覆盖两个构建号（如 EZJB / EZJD）
 *   时拆开并列；S25 的 CZG1 一行三机型拆成三条。
 * - samtimer：2026-12-07 按用户裁定改用 SamTimer 自家数据（此前三条借自 root-my-s24 的
 *   记载，已删）。官方口径：上游实测 S921N（One UI 9、内核 6.1.162、无构建号，构建行
 *   只放型号代码、token 是裸 OneUI9）与 fork 实测 S928B 的 EZIF（fork README 标
 *   OneUI8、社区索引标 OneUI9，两处不一致，按 README 取 OneUI8）。社区已验证（组带
 *   community 标记、token 加 -CE*）：S928B 的 EZJ1（XDA 用户确认、fork 维护者 README
 *   转述）与 EZK1（社区修改版 SamTimer-v1.6.3-ezk1，XDA 帖 4807764 多条成功报告、
 *   亦有失败报告）；A556E 的 EZJ1 是社区 port「SamTimer-a55x」的逐构建载荷（原版
 *   SamTimer 在 A556E 上有实测失败记录，故该条带「社区 port 版」限定行）。
 * - time-my-galaxy：MocLG/Time-My-Galaxy 仓库 README「Supported builds」的 20 个构建与 payloads/
 *   目录逐一核对无出入，按 profile.json 的 model 字段分组成一条一个型号；仓库不给 One UI
 *   版本，按内核 release 分组（新到旧），版本行写「内核 <release>」（取 profile 的
 *   kernel.version 开头版本号），构建行列完整 PDA 构建号；profile 的 verified 为 false 的
 *   构建在构建号后标注「（未经实测验证）」。仓库只给型号代码、没有营销名，不写。
 * - ghostsam：上游是 snothin/GhostSam（2026-12-08 用户指出并已改正：此前误写成
 *   MocLG 的 fork——fork 无任何 Release，版本页因此读不到 v0.2.4 等发布；fork 的
 *   SeriesTable 与上游仅差一个构建 S942BXXS4BZIG，已按上游删去）。数据取上游源码
 *   SeriesTable.kt 的系列数据（s22 / s26 / zf8 三个系列，各带 KMI、型号代码全集、
 *   构建号全集；上游注明 builds 仅作展示、匹配为粗粒度，且不按 One UI 版本细分）：
 *   每系列一条，版本行写 KMI，第一组构建行列型号代码、第二组列构建号，全量照录
 *   （旧版的「N 条基线 · M 个构建」汇总行已按用户要求删除）；dirtyfrag 按 KMI 匹配
 *   单独一条，版本行是 KMI、构建行是状态（Tested=已实测、Untested=未实测、Partial
 *   按注脚写明仅 ≤6.1.71，状态表与上游 README 一致）。
 * - rootmygalaxy-next：rushiranpise/Root-My-Galaxy-Payloads 的 support/targets-v3.json
 *   （58 个载荷）。该 fork 的 README 明说保留原版的 device feed、载荷维护在这个 fork
 *   仓库里，所以数据取自 fork 自己的 targets 文件而不是原版。同一设备目标的口味变体
 *   （-ksun341 是 KernelSU-Next 3.4.1 (test)、-rsksu420 是 BakaSU 4.2.0-rc3 (test)、
 *   -ksu330 等）合并成一条，其余规则与 rootmygalaxy 相同（标题取 displayName 在 " | "
 *   之前的部分、同名用 payloadId 里的构建号区分、版本行「内核 <版本>」、构建行型号
 *   代码）。S938U1 的两个专属目标按 feed 原样单列：6.6.98 的口味测试载荷一条；
 *   S938U1UEUDDZJB 的 CVE-2026-98260 载荷一条，其内核是完整 release 串，版本行取
 *   开头版本号 6.6.127（与 time-my-galaxy 同口径）。
 * - rootmygalaxy-ultra：xorpix/Root-My-Galaxy-Ultra 的 README「Device and kernel
 *   support」表与 docs/S26-ULTRA-SUPPORT.md。它按家族规则识别（SM-S948 地区后缀与
 *   SC-53G/SCG37、m3q、API 36+、android16/6.12 内核），没有逐固件白名单：文档里
 *   仅有的标了 One UI 版本的构建是 One UI 9.5 beta 的 ZZKN（issue #68 报告）与
 *   ZZKU（XDA 社区报告），合成一组；AZHL 是 GhostLock 精确匹配的记录身份，单列
 *   一组；BZIG、BZJA 是文档记录/维护者确认的构建，没给 One UI 版本，排最后省略
 *   版本行；韩版 BZK1 的内核身份记录在支持文档里，版本行写其内核开头版本；其余
 *   地区/运营商版本按家族规则单列一条，构建行写型号代码。
 * - dirtyfrag：mitschud/DirtyFrag 仓库 app/src/main/jni/ko/ 里提交的 8 个预置模块
 *   文件名，一条一组：版本行是 KMI，构建行是模块文件名。仓库没给逐 KMI 的实测
 *   状态，不写。
 * - galaxycrash：RemiPelloux/GalaxyCrash 的 README「Verified on」表（只有一台
 *   Galaxy S26 Ultra 的一个构建：SM-S948B / S948BXXU4BZI6 / 内核
 *   6.12.69-android16-6 / Android 17 / 2026-09-05 补丁，作者实测）加同仓库
 *   app/src/main/jni/ko/ 的 8 个预置模块（与 DirtyFrag 同名同组）。不把家族规则
 *   扩写成机型清单。
 * - 社区已验证增量（2026-12-07 用户裁定补入；组带 community 标记、token 加 -CE*，
 *   逐条出处见 ~/workspace/work/community-verified-sweep/REPORT.md）：rootmygalaxy 的
 *   F966B BZG3、X710 EZF1、S9360 CZG1（并入原条目）与 F9360、F946B、G990B、
 *   S9310 CZF1（带「多次重启后失效」限定）、X916B（带「仅 shell 链路」限定）；
 *   root-my-s24 的 S9280 EZIF/EZJ1、S921E DZIF 与 F9580 型号坐实（S921W 因上游
 *   README 构建串 S921USQU6EZIF 与 W 后缀矛盾、2026-12-07 复核原文未解，不入）；
 *   rootmygalaxy-ultra 的 S948N BZIG（二手转述）；dirtyfrag 的社区机型报告一组
 *   （A576B / F966U / S931B / A346M / S176V，证据分级见 dirtyfrag 条目内注）。
 *   rootmygalaxy-next、time-my-galaxy、galaxycrash、ghostsam 经清扫无可落增量。
 */
private fun regionEntry(name: String, region: String, codes: String, vararg groups: ToolModelGroup) =
    ToolModelEntry("$name（$region）", groups.toList(), codes.split(" "))

val ToolModelSupport: Map<String, List<ToolModelEntry>> = mapOf(
    "rootmygalaxy" to listOf(
        ToolModelEntry("Galaxy S25 series", listOf(ToolModelGroup("内核 6.6.98", "SM-S9310 SM-S931B SM-S931N SM-S931Q SM-S931U SM-S931U1 SM-S931W SM-S931Z SC-51F SCG31 SM-S936B SM-S936N SM-S936U SM-S936U1 SM-S936W SM-S937B SM-S937N SM-S937U SM-S937U1 SM-S937W SM-S9380 SM-S938B SM-S938N SM-S938Q SM-S938U SM-S938U1 SM-S938W SM-S938Z SC-52F SCG32"))),
        ToolModelEntry("Galaxy S25+", listOf(ToolModelGroup("内核 6.6.98", "SM-S9360"), ToolModelGroup("内核 6.6.98", "S9360ZCSCCZG1", community = true))),
        ToolModelEntry("Galaxy S25 Edge", listOf(ToolModelGroup("内核 6.6.98", "SM-S9370"))),
        ToolModelEntry("Galaxy Z Fold 7", listOf(ToolModelGroup("内核 6.6.98", "SM-F966U SM-F966U1"))),
        ToolModelEntry("Galaxy Z Fold 7 (SM-F966U BZG3)", listOf(ToolModelGroup("内核 6.6.98", "SM-F966U"))),
        ToolModelEntry("Galaxy Z Fold 7 (SM-F966B)", listOf(ToolModelGroup("内核 6.6.98", "SM-F966B"), ToolModelGroup("内核 6.6.98", "F966BXXSBBZG3", community = true))),
        ToolModelEntry("Galaxy S24 Ultra", listOf(ToolModelGroup("内核 6.1.145", "SM-S928U1 SM-S928W"))),
        ToolModelEntry("Galaxy S24 Ultra (International)", listOf(ToolModelGroup("内核 6.1.145", "SM-S928B"))),
        ToolModelEntry("Galaxy S24+", listOf(ToolModelGroup("内核 6.1.157", "SM-S926B"))),
        ToolModelEntry("Galaxy S24 (S921BXXSFDZE1)", listOf(ToolModelGroup("内核 6.1.157", "SM-S921B"))),
        ToolModelEntry("Galaxy A56 5G", listOf(ToolModelGroup("内核 6.6.102", "SM-A5660 SM-A566B SM-A566E SM-A566S SM-A566U1 SM-A566W"))),
        ToolModelEntry("Galaxy A36 5G", listOf(ToolModelGroup("内核 6.6.46", "SM-A366W"))),
        ToolModelEntry("Galaxy S23 Ultra SM-S918B", listOf(ToolModelGroup("内核 5.15.189", "SM-S918B"))),
        ToolModelEntry("Galaxy A53 5G", listOf(ToolModelGroup("内核 5.10.237", "SM-A536E"))),
        ToolModelEntry("Galaxy S23 Ultra", listOf(ToolModelGroup("内核 5.15.189", "SM-S9180 SM-S918N SM-S918Q SM-S918U SM-S918W SM-S918U1"))),
        ToolModelEntry("Galaxy S24 (S921NKSSFDZF3)", listOf(ToolModelGroup("内核 6.1.157", "SM-S921N"))),
        ToolModelEntry("Galaxy S23 (base)", listOf(ToolModelGroup("内核 5.15.153", "SM-S911U1"))),
        ToolModelEntry("Galaxy S24 FE", listOf(ToolModelGroup("内核 6.1.157", "SM-S721B"))),
        ToolModelEntry("Galaxy Tab S9 SM-X710", listOf(ToolModelGroup("内核 5.15.189", "SM-X710"), ToolModelGroup("内核 5.15.189", "X710XXS6EZF1", community = true))),
        ToolModelEntry("Galaxy S24 Ultra China", listOf(ToolModelGroup("内核 6.1.145", "SM-S9280"))),
        ToolModelEntry("Galaxy Z Fold4", listOf(ToolModelGroup("内核 5.10.236", "F9360ZCSAIZF1", community = true), ToolModelGroup("仅命令行链路验证，App 内路径未确认", ""))),
        ToolModelEntry("Galaxy Z Fold5", listOf(ToolModelGroup("内核 5.15.189", "F946BXXS7GZE5", community = true))),
        ToolModelEntry("Galaxy S21 FE 5G", listOf(ToolModelGroup("内核 5.4.289", "G990BXXSLIZH2", community = true))),
        ToolModelEntry("Galaxy S25", listOf(ToolModelGroup("内核 6.6.98", "S9310ZHUBCZF1", community = true), ToolModelGroup("成功报告同时称多次重启后失效", ""))),
        ToolModelEntry("Galaxy Tab S9 Ultra", listOf(ToolModelGroup("内核 5.15.189", "X916BXXS6EZG3", community = true), ToolModelGroup("仅 shell 链路，KernelSU .ko 加载不了", ""))),
    ),
    "root-my-s24" to listOf(
        regionEntry("Galaxy S24 Ultra", "国行", "SM-S9280",
            ToolModelGroup("OneUI9", "DZJ3 DZK2（nightly，未单独实测）"),
            ToolModelGroup("OneUI9", "EZIF EZJ1", community = true),
            ToolModelGroup("", "DZF2 DZH3 DZG1 CZA1 CZB2")),
        regionEntry("Galaxy S24 Ultra", "港版", "SM-S9280", ToolModelGroup("OneUI9", "EZIF EZJ1")),
        regionEntry("Galaxy S24 Ultra", "港版/台版", "SM-S9280", ToolModelGroup("", "DZE2 DZH3 CZA1")),
        regionEntry("Galaxy S24 Ultra", "欧版/全球版", "SM-S928B",
            ToolModelGroup("OneUI9", "EZIF EZJ1 EZJB EZJD EZK1（未实测）"),
            ToolModelGroup("OneUI8", "CZA1"), ToolModelGroup("OneUI7", "BYD9"), ToolModelGroup("OneUI6.1", "AXK5")),
        regionEntry("Galaxy S24 Ultra", "美版/加版", "SM-S928U1 SM-S928U SM-S928W",
            ToolModelGroup("OneUI9", "EZK1（未实测）")),
        regionEntry("Galaxy S24", "国行", "SM-S9210",
            ToolModelGroup("OneUI7", "BYH7"), ToolModelGroup("", "DZI1"),
            ToolModelGroup("", "DZK2（nightly，社区实测）", community = true)),
        regionEntry("Galaxy S24", "国际版", "SM-S921B", ToolModelGroup("OneUI9", "DZIF")),
        regionEntry("Galaxy S24", "亚太版", "SM-S921E",
            ToolModelGroup("OneUI9", "DZIF", community = true),
            ToolModelGroup("OneUI9", "DZK1（GhostLock，nightly，未实测）")),
        regionEntry("Galaxy S24+", "国行", "SM-S9260", ToolModelGroup("GhostLock", "DZI1（nightly，未实测）")),
        regionEntry("Galaxy S24+", "台版", "SM-S9260", ToolModelGroup("", "DZG1")),
        ToolModelEntry("Galaxy Z Flip6（韩版）", listOf(ToolModelGroup("", "F741NKSS4DZE1"))),
        ToolModelEntry("Galaxy Z Fold6（国行）", listOf(ToolModelGroup("", "共用 DZF2"), ToolModelGroup("", "SM-F9580", community = true))),
        ToolModelEntry("Galaxy Z Fold6（港版）", listOf(ToolModelGroup("", "F9560ZCS4DZH5"))),
        regionEntry("Galaxy Z Fold6", "韩版", "SM-F956N", ToolModelGroup("", "EZIH EZK1（GhostLock，nightly，未实测）")),
        ToolModelEntry("Galaxy W25（国行）", listOf(ToolModelGroup("", "W9025ZCS4DZH5 W9025ZCS4DZG3"))),
        ToolModelEntry("Galaxy S25（国行）", listOf(ToolModelGroup("OneUI8.5", "CZG1"))),
        ToolModelEntry("Galaxy S25+（国行）", listOf(ToolModelGroup("OneUI8.5", "CZG1"))),
        ToolModelEntry("Galaxy S25 Ultra（国行）", listOf(ToolModelGroup("OneUI8.5", "CZG1"))),
        ToolModelEntry("心系天下 W23（国行）", listOf(ToolModelGroup("", "W9023ZCSAIZF1"))),
    ),
    "samtimer" to listOf(
        ToolModelEntry("Galaxy S24 Ultra（欧版）", listOf(ToolModelGroup("OneUI9", "EZJ1 EZK1", community = true), ToolModelGroup("OneUI8", "SM-S928B EZIF"))),
        ToolModelEntry("Galaxy S24（韩版）", listOf(ToolModelGroup("OneUI9", "SM-S921N"))),
        ToolModelEntry("Galaxy A55 5G（亚太版）", listOf(ToolModelGroup("OneUI9", "SM-A556E EZJ1", community = true), ToolModelGroup("社区 port 版", ""))),
    ),
    "time-my-galaxy" to listOf(
        ToolModelEntry("SM-S731B", listOf(ToolModelGroup("内核 6.1.162-android14-11", "S731BXXU9CZIF S731BXXS9CZJ2 S731BXXUACZJC S731BXXSBCZK3"), ToolModelGroup("内核 6.1.157-android14-11", "S731BXXS8BZG1"))),
        ToolModelEntry("SM-S731N", listOf(ToolModelGroup("内核 6.1.162-android14-11", "S731NKSU9CZIF"), ToolModelGroup("内核 6.1.157-android14-11", "S731NKSS9BZH2"))),
        ToolModelEntry("SM-S731U1", listOf(ToolModelGroup("内核 6.1.157-android14-11", "S731U1UES7BZF3"))),
        ToolModelEntry("SM-A376B", listOf(ToolModelGroup("内核 6.1.162-android14-11", "A376BXXS6BZJ1 A376BXXS7BZK1（未经实测验证）"), ToolModelGroup("内核 6.1.138-android14-11", "A376BXXU1AZB7（未经实测验证）"))),
        ToolModelEntry("SM-A556E", listOf(ToolModelGroup("内核 6.1.162-android14-11", "A556EXXUIEZJ1 A556EXXSJEZK2"))),
        ToolModelEntry("SM-A556B", listOf(ToolModelGroup("内核 6.1.162-android14-11", "A556BXXSJEZK2"))),
        regionEntry("Galaxy S24 FE", "欧版/全球版", "SM-S721B", ToolModelGroup("内核 6.1.162-android14-11", "EZIF EZJ6 EZK1")),
        regionEntry("Galaxy S24 FE", "加版", "SM-S721W", ToolModelGroup("内核 6.1.162-android14-11", "EZIF")),
        regionEntry("Galaxy A56 5G", "欧版/全球版", "SM-A566B", ToolModelGroup("内核 6.6.127", "DZK1（未经实测验证）")),
        regionEntry("Galaxy S23", "欧版", "SM-S911B", ToolModelGroup("内核 5.15.197", "GZIF（未经实测验证）")),
        ToolModelEntry("SM-X236B", listOf(ToolModelGroup("内核 6.1.162-android14-11-abX236BXXU7CZK7", "X236BXXU7CZK7"), ToolModelGroup("内核 6.1.145-android14-11-abX236BXXS7BZI3", "X236BXXS7BZI3"))),
    ),
    // ghostsam：数据直接取自上游 snothin/GhostSam 的 SeriesTable.kt（2026-12-08 按
    // 用户指出改正出处：此前误记为 MocLG 的 fork；两边数据仅差 fork 独有的构建
    // S942BXXS4BZIG 一条，已删，现与上游逐字一致）——上游按系列（s22 / s26 / zf8）
    // 给出具体的型号代码全集与固件构建号全集（上游注明 builds 仅作展示、匹配是粗
    // 粒度），没有按 One UI 版本细分，所以这里版本行用该系列的 KMI，第一组构建行列
    // 型号代码、第二组列构建号，全量照录，不再写「N 条基线 / M 个构建」式汇总
    // （用户明确反对）。
    "ghostsam" to listOf(
        ToolModelEntry("Galaxy S22", listOf(ToolModelGroup("android12-5.10", "SM-S9010 SM-S901B SM-S901E SM-S901N SM-S901U SM-S901U1 SM-S901W SM-S9060 SM-S906B SM-S906E SM-S906N SM-S906U SM-S906U1 SM-S906W SM-S9080 SM-S908B SM-S908E SM-S908N SM-S908U SM-S908U1 SM-S908W"), ToolModelGroup("", "S9010ZCSAGZB4 S9010ZCSBGZH3 S9010ZHSAGZB4 S9010ZHSBGZH3 S901BXXSNGZD7 S901BXXSOGZH3 S901EXXSDGZB6 S901EXXSEGZE3 S901EXXSEGZF1 S901EXXSEGZH4 S901NKSS8GZB2 S901NKSS9GZE5 S901NKSS9GZH3 S901U1UES9GZB4 S901U1UESAGZF3 S901U1UESAGZH3 S901USQS9GZB4 S901USQSAGZF3 S901USQSAGZH3 S901WVLS9GZB6 S901WVLSAGZE3 S901WVLSAGZH3 S9060ZCSAGZB4 S9060ZCSBGZH3 S9060ZHSAGZB4 S9060ZHSBGZH3 S906BXXSNGZD7 S906BXXSOGZH3 S906EXXSDGZB6 S906EXXSEGZF1 S906EXXSEGZH4 S906NKSS8GZB2 S906NKSS9GZE5 S906NKSS9GZH3 S906U1UES9GZB4 S906U1UESAGZF3 S906U1UESAGZH3 S906USQS9GZB4 S906USQSAGZF3 S906USQSAGZH3 S906WVLS9GZB6 S906WVLSAGZE3 S906WVLSAGZH3 S9080ZCSAGZB4 S9080ZCSBGZE3 S9080ZCSBGZH3 S9080ZHSAGZB4 S9080ZHSBGZH3 S908BXXSNGZD7 S908BXXSOGZH3 S908EXXSDGZB6 S908EXXSEGZE3 S908EXXSEGZF1 S908EXXSEGZH4 S908NKSS8GZB2 S908NKSS9GZE5 S908NKSS9GZH3 S908U1UES9GZB4 S908U1UESAGZF3 S908U1UESAGZH3 S908USQS9GZB4 S908USQSAGZF3 S908USQSAGZH3 S908WVLS9GZB6 S908WVLSAGZE3 S908WVLSAGZH3"))),
        ToolModelEntry("Galaxy S26", listOf(ToolModelGroup("android16-6.12", "SM-S9420 SM-S942B SM-S942C SM-S942N SM-S942Q SM-S942U SM-S942U1 SM-S942W SM-S942Z SM-S9470 SM-S947B SM-S947C SM-S947N SM-S947Q SM-S947U SM-S947U1 SM-S947W SM-S947Z SM-S9480 SM-S948B SM-S948C SM-S948N SM-S948Q SM-S948U SM-S948U1 SM-S948W SM-S948Z"), ToolModelGroup("", "S9420ZCS2AZE1 S9420ZCS3AZF1 S9420ZCS4AZH3 S9420ZCS4AZI1 S9420ZCU1AZCG S9420ZHS2AZE1 S9420ZHS3AZF1 S9420ZHS4AZH3 S9420ZHU1AZCF S942BXXS1AZC7 S942BXXS2AZE2 S942BXXS3AZF1 S942BXXS3AZF4 S942BXXS4AZG5 S942BXXS4AZHA S942BXXU1AZCF S942BXXU2AZDE S942NKSS1AZC7 S942NKSS2AZE1 S942NKSS3AZF1 S942NKSS4AZG5 S942NKSS4AZHA S942NKSU1AZCF S942NKSU2AZDE S942NKSU4BZI6 S942QOPS1AZF2 S942QOPS1AZH9 S942QOPU1AZDE S942U1UES1AZC7 S942U1UES2AZE1 S942U1UES3AZF1 S942U1UES4AZG3 S942U1UES4AZH5 S942U1UEU1AZCF S942U1UEU2AZDE S942USQS1AZC8 S942USQS2AZE1 S942USQS3AZF1 S942USQS4AZG3 S942USQS4AZH5 S942USQU1AZCF S942USQU2AZDI S942USQU4BZID S942WVLS1AZC7 S942WVLS2AZE1 S942WVLS3AZF1 S942WVLS4AZG3 S942WVLS4AZH5 S942WVLU1AZCF S942WVLU2AZDE S942ZSCS1AZF2 S942ZSCS1AZH9 S9470ZCS2AZE1 S9470ZCS3AZF1 S9470ZCS4AZH3 S9470ZCS4AZI1 S9470ZCU1AZCG S9470ZHS2AZE1 S9470ZHS3AZF1 S9470ZHS4AZH3 S9470ZHU1AZCF S947BXXS1AZC7 S947BXXS2AZE2 S947BXXS3AZF1 S947BXXS3AZF4 S947BXXS4AZG5 S947BXXS4AZHA S947BXXU1AZCF S947BXXU2AZDE S947NKSS1AZC7 S947NKSS2AZE1 S947NKSS3AZF1 S947NKSS4AZG5 S947NKSS4AZHA S947NKSU1AZCF S947NKSU2AZDE S947NKSU4BZI6 S947QOPS1AZF2 S947QOPS1AZH9 S947QOPU1AZDE S947U1UES1AZC7 S947U1UES2AZE1 S947U1UES3AZF1 S947U1UES4AZG3 S947U1UES4AZH5 S947U1UEU1AZCF S947U1UEU2AZDE S947USQS1AZC7 S947USQS2AZE1 S947USQS3AZF1 S947USQS4AZG3 S947USQS4AZH5 S947USQU1AZCF S947USQU2AZDI S947USQU4BZID S947WVLS1AZC7 S947WVLS2AZE1 S947WVLS3AZF1 S947WVLS4AZG3 S947WVLS4AZH5 S947WVLU1AZCF S947WVLU2AZDE S947ZSCS1AZF2 S947ZSCS1AZH9 S9480ZCS2AZE1 S9480ZCS3AZF1 S9480ZCS4AZG1 S9480ZCS4AZHL S9480ZCS4AZI1 S9480ZCU1AZCG S9480ZHS2AZE1 S9480ZHS3AZF1 S9480ZHS4AZHL S9480ZHU1AZCF S948BXXS1AZC7 S948BXXS2AZE2 S948BXXS2AZE3 S948BXXS3AZF1 S948BXXS3AZF4 S948BXXS4AZG6 S948BXXS4AZHL S948BXXS4AZHM S948BXXU1AZCF S948CONS1AZF2 S948CONS1AZHL S948NKSS1AZC7 S948NKSS2AZE1 S948NKSS3AZF1 S948NKSS4AZG3 S948NKSU1AZCF S948NKSU2AZDE S948NKSU4AZHJ S948NKSU4BZI6 S948QOPS1AZF2 S948QOPS1AZHL S948QOPU1AZDE S948U1UES1AZC7 S948U1UES2AZE1 S948U1UES3AZF1 S948U1UES4AZG3 S948U1UES4AZHL S948U1UEU1AZCF S948U1UEU2AZDE S948USQS2AZE1 S948USQS3AZF1 S948USQS4AZG3 S948USQS4AZHL S948USQU1AZCF S948USQU2AZDI S948USQU4BZID S948WVLS1AZC7 S948WVLS2AZE1 S948WVLS3AZF1 S948WVLS4AZG3 S948WVLS4AZHL S948WVLU1AZCF S948WVLU2AZDE S948ZSCS1AZF2 S948ZSCS1AZHL"))),
        ToolModelEntry("Galaxy Z Fold8", listOf(ToolModelGroup("android16-6.12", "SM-F9710 SM-F971B SM-F971C SM-F971N SM-F971Q SM-F971U SM-F971U1 SM-F971W SM-F971Z SM-F9760 SM-F976B SM-F976C SM-F976N SM-F976Q SM-F976U SM-F976U1 SM-F976W SM-F976Z"), ToolModelGroup("", "F9710ZCS2AZH8 F9710ZCU1AZFW F9710ZCU1AZGI F9710ZCU3AZI9 F9710ZSS2AZH7 F9710ZSU1AZFX F9710ZSU1AZGI F9710ZSU3AZI5 F971BXXS2AZH7 F971BXXU1AZFW F971BXXU1AZGI F971BXXU3AZI5 F971NKSS2AZH7 F971NKSU1AZFW F971NKSU1AZGI F971NKSU3AZI5 F971QOPS1AZH7 F971QOPU1AZFW F971QOPU1AZGI F971U1UES2AZH7 F971U1UEU1AZFW F971U1UEU1AZGI F971U1UEU3AZI5 F971U1UEU3AZI8 F971USQS2AZH7 F971USQS2AZH8 F971USQU1AZFW F971USQU1AZGI F971USQU3AZI5 F971USQU3AZI8 F971WVLS2AZH7 F971WVLU1AZFW F971WVLU1AZGJ F971WVLU3AZI5 F971ZSCS1AZH7 F971ZSCU1AZFW F971ZSCU1AZGI F9760ZCS2AZH8 F9760ZCU1AZFW F9760ZCU1AZGI F9760ZCU3AZI9 F9760ZSS2AZH7 F9760ZSU1AZFX F9760ZSU1AZGI F9760ZSU3AZI5 F976BXXS2AZH7 F976BXXU1AZFW F976BXXU1AZGI F976BXXU3AZI5 F976NKSS2AZH7 F976NKSU1AZFW F976NKSU1AZGI F976NKSU3AZI5 F976QOPS1AZH7 F976QOPU1AZFW F976QOPU1AZGI F976U1UES2AZH7 F976U1UEU1AZFW F976U1UEU1AZGI F976U1UEU3AZI5 F976U1UEU3AZI8 F976USQS2AZH7 F976USQU1AZFW F976USQU1AZGI F976USQU3AZI5 F976USQU3AZI8 F976WVLS2AZH7 F976WVLU1AZFW F976WVLU1AZGI F976WVLU3AZI5 F976ZSCS1AZH7 F976ZSCU1AZFW F976ZSCU1AZGI"))),
        ToolModelEntry("dirtyfrag（按 KMI 匹配）", listOf(ToolModelGroup("android12-5.10", "已实测"), ToolModelGroup("android13-5.10", "未实测"), ToolModelGroup("android13-5.15", "已实测"), ToolModelGroup("android14-5.15", "未实测"), ToolModelGroup("android14-6.1", "部分支持：仅内核 ≤ 6.1.71，6.1.72 及以上不支持"), ToolModelGroup("android15-6.6", "已实测"), ToolModelGroup("android16-6.12", "已实测"), ToolModelGroup("android17-6.18", "未实测"))),
    ),
    "rootmygalaxy-next" to listOf(
        ToolModelEntry("Galaxy S25 series", listOf(ToolModelGroup("内核 6.6.98", "SM-S9310 SM-S931B SM-S931N SM-S931Q SM-S931U SM-S931U1 SM-S931W SM-S931Z SC-51F SCG31 SM-S936B SM-S936N SM-S936U SM-S936U1 SM-S936W SM-S937B SM-S937N SM-S937U SM-S937U1 SM-S937W SM-S9380 SM-S938B SM-S938N SM-S938Q SM-S938U SM-S938U1 SM-S938W SM-S938Z SC-52F SCG32"))),
        ToolModelEntry("Galaxy S25+", listOf(ToolModelGroup("内核 6.6.98", "SM-S9360"))),
        ToolModelEntry("Galaxy S25 Edge", listOf(ToolModelGroup("内核 6.6.98", "SM-S9370"))),
        ToolModelEntry("Galaxy Z Fold 7", listOf(ToolModelGroup("内核 6.6.98", "SM-F966U SM-F966U1"))),
        ToolModelEntry("Galaxy Z Fold 7 (SM-F966U BZG3)", listOf(ToolModelGroup("内核 6.6.98", "SM-F966U"))),
        ToolModelEntry("Galaxy Z Fold 7 (SM-F966B)", listOf(ToolModelGroup("内核 6.6.98", "SM-F966B"))),
        ToolModelEntry("Galaxy S24 Ultra", listOf(ToolModelGroup("内核 6.1.145", "SM-S928U1 SM-S928W"))),
        ToolModelEntry("Galaxy S24 Ultra (International)", listOf(ToolModelGroup("内核 6.1.145", "SM-S928B"))),
        ToolModelEntry("Galaxy S24+", listOf(ToolModelGroup("内核 6.1.157", "SM-S926B"))),
        ToolModelEntry("Galaxy S24 (S921BXXSFDZE1)", listOf(ToolModelGroup("内核 6.1.157", "SM-S921B"))),
        ToolModelEntry("Galaxy A56 5G", listOf(ToolModelGroup("内核 6.6.102", "SM-A5660 SM-A566B SM-A566E SM-A566S SM-A566U1 SM-A566W"))),
        ToolModelEntry("Galaxy A36 5G", listOf(ToolModelGroup("内核 6.6.46", "SM-A366W"))),
        ToolModelEntry("Galaxy S23 Ultra SM-S918B", listOf(ToolModelGroup("内核 5.15.189", "SM-S918B"))),
        ToolModelEntry("Galaxy A53 5G", listOf(ToolModelGroup("内核 5.10.237", "SM-A536E"))),
        ToolModelEntry("Galaxy S23 Ultra", listOf(ToolModelGroup("内核 5.15.189", "SM-S9180 SM-S918N SM-S918Q SM-S918U SM-S918W SM-S918U1"))),
        ToolModelEntry("Galaxy S24 (S921NKSSFDZF3)", listOf(ToolModelGroup("内核 6.1.157", "SM-S921N"))),
        ToolModelEntry("Galaxy S23 (base)", listOf(ToolModelGroup("内核 5.15.153", "SM-S911U1"))),
        ToolModelEntry("Galaxy S24 FE", listOf(ToolModelGroup("内核 6.1.157", "SM-S721B"))),
        ToolModelEntry("Galaxy Tab S9 SM-X710", listOf(ToolModelGroup("内核 5.15.189", "SM-X710"))),
        ToolModelEntry("Galaxy S24 Ultra China", listOf(ToolModelGroup("内核 6.1.145", "SM-S9280"))),
        regionEntry("Galaxy S25 Ultra", "美版", "SM-S938U1",
            ToolModelGroup("内核 6.6.98", ""), ToolModelGroup("内核 6.6.127", "DDZJB DZK6 DZL3（未真机确认）"),
            ToolModelGroup("2026-12-09/10 CVE-2026-98260，未真机确认", "")),
        regionEntry("Galaxy S25 Ultra", "欧版/全球版", "SM-S938B",
            ToolModelGroup("内核 6.6.127", "DZL1（未真机确认）"), ToolModelGroup("2026-12-09/10 CVE-2026-98260，未真机确认", "")),
        regionEntry("Galaxy S25 Ultra", "港版", "SM-S9380",
            ToolModelGroup("内核 6.6.127", "DZL1（未真机确认）"), ToolModelGroup("2026-12-09/10 CVE-2026-98260，未真机确认", "")),
        regionEntry("Galaxy S25+", "欧版/全球版", "SM-S936B",
            ToolModelGroup("内核 6.6.127", "DZL1（未真机确认）"), ToolModelGroup("2026-12-09/10 CVE-2026-98260，未真机确认", "")),
    ),
    "rootmygalaxy-ultra" to listOf(
        regionEntry("Galaxy S26 Ultra", "欧版/全球版", "SM-S948B",
            ToolModelGroup("OneUI9.5", "ZZKN ZZKU ZZLC"), ToolModelGroup("OneUI9", "BZL3"),
            ToolModelGroup("GhostLock 精确匹配", "AZHL"), ToolModelGroup("", "BZIG BZJA")),
        regionEntry("Galaxy S26 Ultra", "美版", "SM-S948U",
            ToolModelGroup("OneUI9.5", "ZZLC"), ToolModelGroup("OneUI9", "BZL5")),
        regionEntry("Galaxy S26 Ultra", "韩版", "SM-S948N",
            ToolModelGroup("内核 6.12.69", "BZK1"), ToolModelGroup("内核 6.12.69", "BZIG", community = true)),
        ToolModelEntry("Galaxy S26 Ultra（其他地区/运营商版本）", listOf(ToolModelGroup("内核 6.12（android16 GKI）", "SM-S948B SM-S948U SM-S948U1 SM-S948W SM-S948N SM-S9480 SC-53G SCG37"))),
    ),
    "dirtyfrag" to listOf(
        ToolModelEntry("按 KMI 匹配（预置模块）", listOf(ToolModelGroup("android12-5.10", "dfroot-android12-5.10.ko"), ToolModelGroup("android13-5.10", "dfroot-android13-5.10.ko"), ToolModelGroup("android13-5.15", "dfroot-android13-5.15.ko"), ToolModelGroup("android14-5.15", "dfroot-android14-5.15.ko"), ToolModelGroup("android14-6.1", "dfroot-android14-6.1.ko"), ToolModelGroup("android15-6.6", "dfroot-android15-6.6.ko"), ToolModelGroup("android16-6.12", "dfroot-android16-6.12.ko"), ToolModelGroup("android17-6.18", "dfroot-android17-6.18.ko"))),
        // 社区机型报告（2026-12-07 补入）：上游没有机型表，以下是社区实测报告，组带
        // community 标记（token 加 -CE*）；没有构建/版本可落的只带限定行，不编版本。
        // A576B 是 XDA 日用机教程（uid=0 验证）；F966U 是设备提交站报告、聚合站未
        // 复现；S931B 是维护者在 v1.17 发布说明中确认（无构建号）；A346M 是 v1.16
        // 发布说明提及（修复后成功未明示）；S176V 是 XDA 单条成功报告（无构建信息）。
        ToolModelEntry("Galaxy A57 5G", listOf(ToolModelGroup("OneUI8.5", "A576BXXS6AZI2", community = true))),
        ToolModelEntry("Galaxy Z Fold 7", listOf(ToolModelGroup("OneUI9", "SM-F966U", community = true), ToolModelGroup("社区提交报告（聚合站未复现）", ""))),
        ToolModelEntry("Galaxy S25", listOf(ToolModelGroup("", "SM-S931B", community = true), ToolModelGroup("维护者在 v1.17 发布说明中确认（无构建号）", ""))),
        ToolModelEntry("Galaxy A34", listOf(ToolModelGroup("内核 6.6.92", "SM-A346M", community = true), ToolModelGroup("v1.16 发布说明提及，修复后成功未明示", ""))),
        ToolModelEntry("Galaxy A17 5G", listOf(ToolModelGroup("", "SM-S176V", community = true), ToolModelGroup("XDA 单条成功报告（无构建/内核信息）", ""))),
        regionEntry("Galaxy Tab S11", "国际版", "SM-X730",
            ToolModelGroup("Android 17 / 内核 6.6.127", "CZK3（维护者实测，上游 README 已删除该节）", community = true)),
    ),
    "galaxycrash" to listOf(
        ToolModelEntry("Galaxy S26 Ultra", listOf(ToolModelGroup("内核 6.12.69-android16-6（作者实测）", "S948BXXU4BZI6"))),
        ToolModelEntry("按 KMI 匹配（预置模块）", listOf(ToolModelGroup("android12-5.10", "dfroot-android12-5.10.ko"), ToolModelGroup("android13-5.10", "dfroot-android13-5.10.ko"), ToolModelGroup("android13-5.15", "dfroot-android13-5.15.ko"), ToolModelGroup("android14-5.15", "dfroot-android14-5.15.ko"), ToolModelGroup("android14-6.1", "dfroot-android14-6.1.ko"), ToolModelGroup("android15-6.6", "dfroot-android15-6.6.ko"), ToolModelGroup("android16-6.12", "dfroot-android16-6.12.ko"), ToolModelGroup("android17-6.18", "dfroot-android17-6.18.ko"))),
    ),
)

/**
 * 纯型号代码 → 营销名映射（构建时写死，不走运行时网络/AI）：只有标题本身就是裸型号代码
 * 的条目才替换（time-my-galaxy 的 10 个代码是标题即代码的条目；另含 ghostsam 三个
 * 系列的 66 个型号代码——S901/S906/S908 = S22/S22+/S22 Ultra、S942/S947/S948 =
 * S26/S26+/S26 Ultra、F971/F976 = Z Fold8 系列，供自动配置读到本机型号代码时兜底
 * 显示营销名；其余工具的标题都自带机型名）。2026-12-07 再补 SamTimer 自家条目与
 * 社区增量条目涉及的代码（S921N/E、S928B、S9310/B、S9360、F9360、F946B、F9580、
 * F966B/U/U1、G990B、X710、X916B、A576B、A346M、S176V），供这些条目在搜索归组
 * 与第二行显示时定名。
 * 出处（2026-12-07 核对）：SM-S731B/N/U1、SM-S721B/W 的机型族分别见 firmwareindex 的
 * Galaxy S25 FE / Galaxy S24 FE 机型页（S25 FE 五个型号代码含 S731B、S731N、S731U1；
 * S24 FE 变体含 S721B、S721W）；SM-A556B/E = Galaxy A55 5G（三星官方 5G 机型表
 * images.samsung.com 与 GSMArena 机型列表）；SM-A376B = Galaxy A37 5G（firmwareindex /
 * GSMchoice）；SM-X210 = Galaxy Tab A9+（三星官网产品页）；SM-X236B = Galaxy Tab A11+ 5G
 * （三星官方用户指南 SM-X230/SM-X236B 与 EPEAT 注册表）。
 */
val ModelCodeNames: Map<String, String> = mapOf(
    "SM-S731B" to "Galaxy S25 FE",
    "SM-S731N" to "Galaxy S25 FE",
    "SM-S731U1" to "Galaxy S25 FE",
    "SM-A376B" to "Galaxy A37 5G",
    "SM-A556E" to "Galaxy A55 5G",
    "SM-A556B" to "Galaxy A55 5G",
    "SM-S721B" to "Galaxy S24 FE",
    "SM-S721W" to "Galaxy S24 FE",
    "SM-S921N" to "Galaxy S24",
    "SM-S921E" to "Galaxy S24",
    "SM-S928B" to "Galaxy S24 Ultra",
    "SM-S9310" to "Galaxy S25",
    "SM-S931B" to "Galaxy S25",
    "SM-S9360" to "Galaxy S25+",
    "SM-F9360" to "Galaxy Z Fold4",
    "SM-F946B" to "Galaxy Z Fold5",
    "SM-F9580" to "Galaxy Z Fold6",
    "SM-F966B" to "Galaxy Z Fold 7",
    "SM-F966U" to "Galaxy Z Fold 7",
    "SM-F966U1" to "Galaxy Z Fold 7",
    "SM-G990B" to "Galaxy S21 FE 5G",
    "SM-X710" to "Galaxy Tab S9",
    "SM-X916B" to "Galaxy Tab S9 Ultra",
    "SM-A576B" to "Galaxy A57 5G",
    "SM-A346M" to "Galaxy A34",
    "SM-S176V" to "Galaxy A17 5G",
    "SM-X210" to "Galaxy Tab A9+",
    "SM-X236B" to "Galaxy Tab A11+ 5G",
    "SM-X730" to "Galaxy Tab S11",
    "SM-S9010" to "Galaxy S22",
    "SM-S901B" to "Galaxy S22",
    "SM-S901E" to "Galaxy S22",
    "SM-S901N" to "Galaxy S22",
    "SM-S901U" to "Galaxy S22",
    "SM-S901U1" to "Galaxy S22",
    "SM-S901W" to "Galaxy S22",
    "SM-S9060" to "Galaxy S22+",
    "SM-S906B" to "Galaxy S22+",
    "SM-S906E" to "Galaxy S22+",
    "SM-S906N" to "Galaxy S22+",
    "SM-S906U" to "Galaxy S22+",
    "SM-S906U1" to "Galaxy S22+",
    "SM-S906W" to "Galaxy S22+",
    "SM-S9080" to "Galaxy S22 Ultra",
    "SM-S908B" to "Galaxy S22 Ultra",
    "SM-S908E" to "Galaxy S22 Ultra",
    "SM-S908N" to "Galaxy S22 Ultra",
    "SM-S908U" to "Galaxy S22 Ultra",
    "SM-S908U1" to "Galaxy S22 Ultra",
    "SM-S908W" to "Galaxy S22 Ultra",
    "SM-S9420" to "Galaxy S26",
    "SM-S942B" to "Galaxy S26",
    "SM-S942C" to "Galaxy S26",
    "SM-S942N" to "Galaxy S26",
    "SM-S942Q" to "Galaxy S26",
    "SM-S942U" to "Galaxy S26",
    "SM-S942U1" to "Galaxy S26",
    "SM-S942W" to "Galaxy S26",
    "SM-S942Z" to "Galaxy S26",
    "SM-S9470" to "Galaxy S26+",
    "SM-S947B" to "Galaxy S26+",
    "SM-S947C" to "Galaxy S26+",
    "SM-S947N" to "Galaxy S26+",
    "SM-S947Q" to "Galaxy S26+",
    "SM-S947U" to "Galaxy S26+",
    "SM-S947U1" to "Galaxy S26+",
    "SM-S947W" to "Galaxy S26+",
    "SM-S947Z" to "Galaxy S26+",
    "SM-S9480" to "Galaxy S26 Ultra",
    "SM-S948B" to "Galaxy S26 Ultra",
    "SM-S948C" to "Galaxy S26 Ultra",
    "SM-S948N" to "Galaxy S26 Ultra",
    "SM-S948Q" to "Galaxy S26 Ultra",
    "SM-S948U" to "Galaxy S26 Ultra",
    "SM-S948U1" to "Galaxy S26 Ultra",
    "SM-S948W" to "Galaxy S26 Ultra",
    "SM-S948Z" to "Galaxy S26 Ultra",
    "SM-F9710" to "Galaxy Z Fold8",
    "SM-F971B" to "Galaxy Z Fold8",
    "SM-F971C" to "Galaxy Z Fold8",
    "SM-F971N" to "Galaxy Z Fold8",
    "SM-F971Q" to "Galaxy Z Fold8",
    "SM-F971U" to "Galaxy Z Fold8",
    "SM-F971U1" to "Galaxy Z Fold8",
    "SM-F971W" to "Galaxy Z Fold8",
    "SM-F971Z" to "Galaxy Z Fold8",
    "SM-F9760" to "Galaxy Z Fold8",
    "SM-F976B" to "Galaxy Z Fold8",
    "SM-F976C" to "Galaxy Z Fold8",
    "SM-F976N" to "Galaxy Z Fold8",
    "SM-F976Q" to "Galaxy Z Fold8",
    "SM-F976U" to "Galaxy Z Fold8",
    "SM-F976U1" to "Galaxy Z Fold8",
    "SM-F976W" to "Galaxy Z Fold8",
    "SM-F976Z" to "Galaxy Z Fold8",
)

/** 机型标题的显示形态（纯函数）：开关开时，标题恰好是映射表里的裸型号代码才换成营销名，其余原样。 */
fun displayModelHeading(heading: String, showNames: Boolean): String =
    if (showNames) ModelCodeNames[heading] ?: heading else heading

/**
 * 型号代码归一化（纯函数）：大写后只留字母数字——连字符、空格等分隔符全去掉，
 * 让 `SM-S9260`、`SM-9260`、`sm s9260` 归到同一个串。
 */
fun normalizeModelCode(text: String): String = text.uppercase().filter { it.isLetterOrDigit() }

/** 归一化代码的匹配变体：三星代码 SM-<单字母><数字…> 常被用户漏掉中间的字母段（SM9260 实指 SM-S9260），生成去掉该字母的变体。 */
private fun modelCodeVariants(normalized: String): Set<String> {
    val m = Regex("^SM([A-Z])(\\d.*)$").matchEntire(normalized) ?: return setOf(normalized)
    return setOf(normalized, "SM" + m.groupValues[2])
}

/**
 * 型号代码容错匹配（纯函数）：存量代码与查询都归一化后，任一变体互为子串即命中。
 * 归一化后的查询短于 4 个字符不走这条路（太短容易误伤营销名标题，原文包含匹配已覆盖）。
 * 只用于机型代码路径（建议的机型路、结果的标题路）；版本标签与构建号仍走原文包含。
 */
fun modelCodeMatches(stored: String, query: String): Boolean {
    val q = normalizeModelCode(query)
    if (q.length < 4) return false
    val storedVariants = modelCodeVariants(normalizeModelCode(stored))
    val queryVariants = modelCodeVariants(q)
    return storedVariants.any { sv -> queryVariants.any { qv -> sv.contains(qv) } }
}

/** 安装页主页机型搜索的一条命中：哪个工具、命中的机型条（标题命中时整条，组命中时只带命中的组）。 */
data class ModelSearchHit(val toolId: String, val toolName: String, val entry: ToolModelEntry)

/** 安装页主页机型搜索建议的三路结果：命中的机型名、版本标签、构建号，分开成组展示。 */
data class ModelSearchSuggestions(val models: List<String>, val versions: List<String>, val builds: List<String>)

/**
 * 安装页主页机型搜索的建议计算（纯函数，方便单测）：跨全部工具的机型数据，只查三处——
 * 机型名、版本标签、构建行里的构建号 token——包含匹配、不分大小写；机型名一路另走
 * [modelCodeMatches] 的代码容错（漏字母段、连字符位置不同都能命中）。构建行以空格分隔，
 * 拆 token 时滤掉纯标点和单个字（如「/」「·」「等」），构建号上限 12 条（与字体搜索同口径）。
 */
fun modelSearchSuggestions(support: Map<String, List<ToolModelEntry>>, query: String): ModelSearchSuggestions {
    val q = query.trim()
    if (q.isEmpty()) return ModelSearchSuggestions(emptyList(), emptyList(), emptyList())
    val entries = support.values.flatten()
    val models = entries.filter { entry ->
        entry.heading.contains(q, ignoreCase = true) || modelCodeMatches(entry.heading, q) ||
            entry.modelCodes.any { modelCodeMatches(it, q) }
    }.map { it.heading }
        .distinct()
    val versions = entries.flatMap { it.groups }.map { it.label }
        .filter { it.isNotBlank() && it.contains(q, ignoreCase = true) }
        .distinct()
    val builds = entries.flatMap { it.groups }.flatMap { it.builds.split(' ') }
        .filter { it.length >= 2 && it.any { c -> c.isLetterOrDigit() } && it.contains(q, ignoreCase = true) }
        .distinct()
        .take(12)
    return ModelSearchSuggestions(models, versions, builds)
}

/**
 * 安装页主页机型搜索的结果（纯函数）：跨全部有 机型支持 数据的工具，按工具在 [tools]
 * 里的顺序出结果，每条命中都带工具名。命中口径与建议一致：机型名命中时整条保留
 * （全部版本组都在，上下文完整）；只有版本组命中（标签或构建行）时只保留命中的组。
 * 空 query 返回空列表。
 */
fun searchModelSupport(
    support: Map<String, List<ToolModelEntry>>,
    tools: List<InstallerTool>,
    query: String,
): List<ModelSearchHit> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    return tools.flatMap { tool ->
        support[tool.id].orEmpty().mapNotNull { entry ->
            when {
                entry.heading.contains(q, ignoreCase = true) || modelCodeMatches(entry.heading, q) ||
                    entry.modelCodes.any { modelCodeMatches(it, q) } ->
                    ModelSearchHit(tool.id, tool.name, entry)
                else -> {
                    val groups = entry.groups.filter {
                        it.label.contains(q, ignoreCase = true) || it.builds.contains(q, ignoreCase = true)
                    }
                    if (groups.isEmpty()) null else ModelSearchHit(tool.id, tool.name, entry.copy(groups = groups))
                }
            }
        }
    }
}

/** 裸型号代码的形状：SM- 代码，或日版运营商代码（SC-xx / SCGxx，只用于定身份，不给地区标签）。 */
private val BareModelCodeRegex = Regex("^(SM-[A-Z]\\d{3}(?:U1|[A-Z0-9])?|SC-\\d{2}[A-Z]|SCG\\d{2})$")

/** PDA 构建号第 5 位可能出现的地区字符（数字 0 与已确认的地区字母）；X 等 CSC 字母不在内。 */
private const val RegionSuffixChars = "UNBEWQCSZ"

/**
 * 从一个 token 里提取型号代码（纯函数，只服务于展示归组，不参与匹配）：token 本身就是
 * 裸代码时原样返回；是完整 PDA 构建号时按「家族字母 + 3 位数字 + 地区字符（可缺）」
 * 切出短代码再拼回 SM- 前缀——第 5 位是数字（0 系）或 [RegionSuffixChars] 里的字母、
 * 且第 6 位是字母（CSC 段）才认；无后缀的平板代码（X210XX…）走 4 位短代码。
 * 认不出返回 null（如短构建号 DZJ3、.ko 文件名、状态文字）。
 */
fun extractModelCode(token: String): String? {
    val t = token.trim()
    if (BareModelCodeRegex.matches(t)) return t
    val alnum = t.takeWhile { it.isLetterOrDigit() }
    if (alnum.length < 11) return null
    // U1 is a two-character region suffix, not a U model with a digit in its CSC.
    if (alnum.length >= 12 && Regex("^[A-Z]\\d{3}U1[A-Z]").containsMatchIn(alnum)) {
        return "SM-" + alnum.take(6)
    }
    val m = Regex("^([A-Z])(\\d{3})([A-Z0-9])?").find(alnum) ?: return null
    val fifth = m.groupValues[3]
    return when {
        fifth.isNotEmpty() && (fifth[0].isDigit() || fifth[0] in RegionSuffixChars) &&
            alnum.length > 5 && alnum[5].isLetter() ->
            "SM-" + m.groupValues[1] + m.groupValues[2] + fifth
        fifth.isEmpty() || (alnum.length > 4 && alnum[4].isLetter()) ->
            "SM-" + m.groupValues[1] + m.groupValues[2]
        else -> null
    }
}

/**
 * 一个条目能定到的型号代码（纯函数）：标题本身是代码 → 标题里的代码 token → 构建行里
 * 的裸代码 → 构建行 PDA 提取（全部提取结果一致才用）。按出现顺序去重返回；系列条目
 * （构建行列几十个代码）会返回多个，归组时按「多代码不定唯一身份」处理。
 */
fun entryModelCodes(entry: ToolModelEntry): List<String> {
    if (entry.modelCodes.isNotEmpty()) return entry.modelCodes.distinct()
    if (BareModelCodeRegex.matches(entry.heading)) return listOf(entry.heading)
    val headingCodes = entry.heading.split(Regex("[^A-Za-z0-9]+")).mapNotNull(::extractModelCode)
    if (headingCodes.isNotEmpty()) return headingCodes.distinct()
    val tokens = entry.groups.flatMap { it.builds.split(' ') }.filter { it.isNotBlank() }
    val bare = tokens.filter { BareModelCodeRegex.matches(it) }
    if (bare.isNotEmpty()) return bare.distinct()
    val extracted = tokens.mapNotNull(::extractModelCode).distinct()
    return if (extracted.size == 1) extracted else emptyList()
}

/** 归组键（纯函数）：条目恰好定到一个型号代码时按代码归组，否则按标题原文归组。 */
fun modelGroupKey(entry: ToolModelEntry): String {
    val codes = entryModelCodes(entry)
    return if (codes.size == 1) "code:${codes[0]}" else "heading:${entry.heading}"
}

/**
 * 型号代码 → 销售地区标签（纯函数）：按代码后缀判读，后缀规则核对自 iFixit 机型表
 * （S24+ 一行：S9260=China、S926B=Europe/International、S926E=Asia/Africa/South America、
 * S926N=South Korea、S926U/U1=USA）与 imeilens/SamMobile 解码表（B=国际 5G、E=以亚洲
 * 为主的选定市场、0=中国/香港/台湾、W=加拿大、Q=日本）：
 * U1/U = 美版，N = 韩版，B = 欧版（欧洲为首要市场），E = 亚太版（亚洲为首要市场），
 * 0 = 国行（0 系硬件国行/港版/台版共用，中国为首要市场，取国行）。
 * W（加拿大）与 Q（日本）不在用户的标签集合里，不给标签；其余无法确认的后缀
 * （C / Z / S / F 等）与非 SM- 形状一律返回 null，不猜。
 */
fun modelRegionTag(code: String): String? {
    val m = Regex("^SM-([A-Z])(\\d{3})([A-Z0-9]*)$").matchEntire(code.trim().uppercase()) ?: return null
    return when (m.groupValues[3]) {
        "U1", "U" -> "美版"
        "N" -> "韩版"
        "B" -> "欧版"
        "E" -> "亚太版"
        "0" -> "国行"
        else -> null
    }
}

/** 地区标签词表：与 [modelRegionTag] 的返回值同一套（用户定的八个地区）。 */
private val RegionTagNames = setOf("国行", "港版", "台版", "美版", "韩版", "欧版", "亚太版", "国际版", "全球版", "加版")

/**
 * 标题尾部括号注里的地区（纯函数）：「Galaxy S25+（国行）」→ [国行]；
 * 「Galaxy S24 Ultra（港版/台版）」→ [港版, 台版]。括号里只要有一段不是地区词
 * （型号代码、说明文字等）就整体不认、返回空表——那不是地区注，不动它。
 * 例外（用户裁定）：括号注是「其他地区/运营商版本」一类说法的，统一成 [其他]
 * 一个标签——不在标题里留长后缀，标签盒里就写「其他」。
 */
fun headingRegionNames(heading: String): List<String> {
    val m = Regex("[（(]([^（）()]*)[）)]\\s*$").find(heading.trim()) ?: return emptyList()
    if (m.groupValues[1].contains("其他")) return listOf("其他")
    val parts = m.groupValues[1].split('/', '／').map { it.trim() }.filter { it.isNotEmpty() }
    return if (parts.isNotEmpty() && parts.all { it in RegionTagNames }) parts else emptyList()
}

/** 单地区版（纯函数）：标题地区注恰好只有一个地区时返回它，复合地区注返回 null。 */
fun headingRegionName(heading: String): String? = headingRegionNames(heading).singleOrNull()

/** 去掉标题尾部的地区括号注（纯函数）：只有括号注确实是地区时才去，其余注脚原样保留。 */
fun stripHeadingRegion(heading: String): String {
    if (headingRegionNames(heading).isEmpty()) return heading.trim()
    return heading.trim().replace(Regex("\\s*[（(][^（）()]*[）)]\\s*$"), "").trim()
}

/**
 * 机型展示形态（纯函数）：名字 + 地区标签列表。名字按 [displayModelHeading]
 * （恒出营销名——「显示机型」开关已下线）再去掉地区括号注；地区先由型号代码
 * 后缀判读（标题本身是代码、或标题里嵌着代码时），判不到再用标题自己的地区
 * 括号注。机型支持页与自动配置的机型行共用，保证全 App 一个形态：名字 +
 * 标签盒，不再有括号地区字样。
 */
fun modelHeadingDisplay(heading: String, showNames: Boolean): Pair<String, List<String>> {
    val trimmed = heading.trim()
    val code = if (BareModelCodeRegex.matches(trimmed)) trimmed
        else trimmed.split(Regex("[^A-Za-z0-9]+")).firstNotNullOfOrNull(::extractModelCode)
    val regions = code?.let(::modelRegionTag)?.let { listOf(it) } ?: headingRegionNames(trimmed)
    return stripHeadingRegion(displayModelHeading(trimmed, showNames)) to regions
}

/** 构建号的短形（纯函数）：完整 PDA 只留末 4 位（EZK1 式短号），短号/代码/文件名原样；PDA 后缀的注脚（如「（未经实测验证）」）保留。 */
fun shortBuildToken(token: String): String {
    val code = extractModelCode(token) ?: return token
    if (BareModelCodeRegex.matches(token)) return token
    val alnum = token.takeWhile { it.isLetterOrDigit() }
    val short = code.removePrefix("SM-")
    if (!alnum.startsWith(short) || alnum.length <= short.length) return token
    return alnum.takeLast(4) + token.drop(alnum.length)
}

/**
 * 内核信息 → Android 世代（纯函数）：标签里带 androidNN（如 KMI 串
 * 「android14-6.1」、内核串「6.1.162-android14-11」）直接用它——同一内核版本
 * 跨世代复用时（如 5.15 有 android13 与 android14 两代）以显式标注为准；
 * 只有裸内核版本号时按 GKI 发布对应：5.10→12、5.15→13、6.1→14、6.6→15、
 * 6.12→16、6.18→17。认不出返回 null。
 */
fun kernelToAndroid(label: String): Int? {
    Regex("android\\s*(\\d+)", RegexOption.IGNORE_CASE).find(label)?.let { return it.groupValues[1].toIntOrNull() }
    val kv = Regex("(\\d+)\\.(\\d+)").find(label) ?: return null
    return when (kv.groupValues[1] + "." + kv.groupValues[2]) {
        "5.10" -> 12
        "5.15" -> 13
        "6.1" -> 14
        "6.6" -> 15
        "6.12" -> 16
        "6.18" -> 17
        else -> null
    }
}

/**
 * 一个版本组在搜索结果里的固件 token 前缀（纯函数）：OneUI 标签原样用；
 * 只有内核信息时按 Android 世代换算成 OneUI 大版本（Android 12→OneUI4 …
 * 17→OneUI9——用户定的展示口径，只用于搜索页呈现，机型支持页数据不动）；
 * 两者都认不出（空标签、状态注等）返回 null，该组的构建号裸作 token。
 */
fun fitGroupPrefix(label: String): String? {
    val l = label.trim()
    if (l.startsWith("OneUI")) return l
    val android = kernelToAndroid(l) ?: return null
    return "OneUI${android - 8}"
}

/**
 * 一个条目的全部固件 token（纯函数）：每组按 [fitGroupPrefix] 给每个构建号
 * 一个 token（「OneUI9-EZK1」式，短号 = PDA 末 4 位）；构建行里混着的裸型号
 * 代码不是构建号，不进 token；一组只有前缀没有构建号时（如 Root 工具的
 * 「内核 x · SM-xxxx」组）只出前缀本身（「OneUI6」）。社区已验证组
 * （[ToolModelGroup.community]）生成的每个 token 都加「-CE*」后缀。
 */
fun modelFitTokens(entry: ToolModelEntry): List<String> {
    val tokens = mutableListOf<String>()
    for (group in entry.groups) {
        val prefix = fitGroupPrefix(group.label)
        val builds = group.builds.split(' ')
            .filter { it.isNotBlank() && !BareModelCodeRegex.matches(it) }
            .map(::shortBuildToken)
        val suffix = if (group.community) "-CE*" else ""
        if (builds.isEmpty()) {
            if (prefix != null) tokens += "$prefix$suffix"
        } else {
            builds.forEach { tokens += if (prefix != null) "$prefix-$it$suffix" else "$it$suffix" }
        }
    }
    return tokens
}

/** 条目是否含社区已验证组（纯函数）：机型支持页据此决定要不要出「-CE*」脚注。 */
fun entryHasCommunity(entry: ToolModelEntry): Boolean = entry.groups.any { it.community }

/** 固件 token 串（纯函数）：空格拼成一行，超过 6 个截断并注「…等N个」（全量在该工具的机型支持页）。 */
fun modelFitLine(tokens: List<String>): String {
    val shown = tokens.take(6).joinToString(" ")
    return if (tokens.size > 6) "$shown …等${tokens.size}个" else shown
}

/** OneUI 版本的展示形（纯函数）：「OneUI9」→「OneUI 9」、「OneUI8.5」→「OneUI 8.5」——OneUI 与版本之间留一个空格（用户定稿统一格式）。 */
fun spacedOneUiVersion(prefix: String): String =
    if (prefix.startsWith("OneUI") && prefix.length > 5 && prefix[5].isDigit()) "OneUI " + prefix.substring(5) else prefix

/**
 * 统一格式里的一行固件（纯函数）：一个 One UI 版本一行，构建短号空格分隔；
 * [version] 为 null 是归不到任何版本的裸构建行。社区已验证构建的「-CE*」
 * 后缀已经在构建短号里（由分组的 community 标记带入），不在这里再加。
 */
data class ModelFirmwareLine(val version: String?, val builds: List<String>) {
    fun text(): String =
        if (version != null) (listOf(version) + builds).joinToString(" ") else builds.joinToString(" ")
}

/**
 * 把一组版本组折成统一格式的固件行（纯函数）：同版本的多个组（官方组 + 社区组等）
 * 并到同一行，-CE* 只跟社区组的构建；归不到版本的构建合成一条裸行，排在它出现
 * 的位置之后（实现上统一排在版本行之后，与旧 token 串的顺序观感一致）。
 * 条目内不去重（同一短号可能来自不同 CSC 的不同构建）；跨条目合并去重在
 * [mergedFirmwareLines] 里按条目粒度做。maxBuilds 给定时跨行截断（搜索块用，
 * 口径同旧的 6 个上限），截断后在最后一行尾注「…等N个」，N 是构建总数。
 */
private fun firmwareLinesFromGroups(groups: List<ToolModelGroup>, dedupeAgainst: MutableSet<String>?): List<ModelFirmwareLine> {
    val order = mutableListOf<String?>()
    val byVersion = mutableMapOf<String?, MutableList<String>>()
    fun bucket(version: String?): MutableList<String> {
        if (version !in byVersion) {
            byVersion[version] = mutableListOf()
            order += version
        }
        return byVersion.getValue(version)
    }
    for (group in groups) {
        val prefix = fitGroupPrefix(group.label)
        val version = prefix?.let(::spacedOneUiVersion)
        val suffix = if (group.community) "-CE*" else ""
        val builds = group.builds.split(' ')
            .filter { it.isNotBlank() && !BareModelCodeRegex.matches(it) }
            .map { shortBuildToken(it) + suffix }
        if (version != null) {
            val list = bucket(version)
            if (builds.isEmpty()) continue // 版本行已由 bucket 建好（可能只有版本没有构建）
            for (b in builds) {
                val key = "$version|$b"
                if (dedupeAgainst != null && !dedupeAgainst.add(key)) continue
                list += b
            }
        } else if (builds.isNotEmpty()) {
            val list = bucket(null)
            for (b in builds) {
                val key = "|$b"
                if (dedupeAgainst != null && !dedupeAgainst.add(key)) continue
                list += b
            }
        }
    }
    // 裸行排到版本行之后；版本行之间、裸行内部都保持出现顺序。
    val versions = order.filter { it != null }
    val lines = versions.map { ModelFirmwareLine(it, byVersion.getValue(it)) }
    val bare = byVersion[null]?.takeIf { it.isNotEmpty() }?.let { ModelFirmwareLine(null, it) }
    return if (bare != null) lines + bare else lines
}

/** 一个条目的固件展示行（纯函数，用户定稿统一格式）：机型支持页用，全量不截断。 */
fun modelFirmwareLines(entry: ToolModelEntry): List<ModelFirmwareLine> =
    firmwareLinesFromGroups(entry.groups, dedupeAgainst = null)

/**
 * 多个条目合并后的固件展示行（纯函数）：搜索结果里同一机型同一工具的多个条目
 * 合成一块时用——跨条目按「版本+构建」去重（同一构建在地区分条里重复出现只留
 * 一份），条目内不去重；maxBuilds 截断口径同 [firmwareLinesFromGroups]。
 */
fun mergedFirmwareLines(entries: List<ToolModelEntry>, maxBuilds: Int): List<ModelFirmwareLine> {
    val seen = mutableSetOf<String>()
    val all = mutableListOf<ModelFirmwareLine>()
    val order = mutableListOf<String?>()
    val byVersion = mutableMapOf<String?, MutableList<String>>()
    for (entry in entries) {
        for (line in firmwareLinesFromGroups(entry.groups, dedupeAgainst = seen)) {
            if (line.version !in byVersion) {
                byVersion[line.version] = mutableListOf()
                order += line.version
            }
            byVersion.getValue(line.version) += line.builds
        }
    }
    for (v in order) all += ModelFirmwareLine(v, byVersion.getValue(v))
    val total = all.sumOf { it.builds.size }
    if (total <= maxBuilds) return all
    var budget = maxBuilds
    val kept = mutableListOf<ModelFirmwareLine>()
    for (line in all) {
        if (budget <= 0) break
        val take = line.builds.take(budget)
        budget -= take.size
        kept += ModelFirmwareLine(line.version, take)
        if (budget == 0) break
    }
    val last = kept.last()
    kept[kept.lastIndex] = last.copy(builds = last.builds + "…等${total}个")
    return kept
}

/**
 * 限定行（纯函数）：版本换算不出的非空标签是事实性限定语（「GhostLock 精确匹配」
 * 「社区 port 版」「仅 shell 链路…」等），原样成行排在固件行之下，不替它编版本。
 */
fun modelQualifierLines(entry: ToolModelEntry): List<String> =
    entry.groups.filter { it.label.isNotBlank() && fitGroupPrefix(it.label) == null }.map { it.label }

/**
 * 一个条目最终定到的型号代码（纯函数）：先走条目自身数据（标题/构建行提取），
 * 定不到唯一代码时查共享机型库（[ModelDb] 当前快照，内置 [ModelDatabase] 起步、
 * 联网更新）——按标题基名找机型、按标题
 * 地区注找该地区的变体代码（「国际版」按库里的全球版计）。库里也没有、或该
 * 地区有多个代码定不下来时返回 null，不猜。系列条目（多代码）天然返回 null。
 */
fun resolveEntryCode(entry: ToolModelEntry): String? {
    val explicitCodes = entryModelCodes(entry)
    explicitCodes.singleOrNull()?.let { return it }
    if (explicitCodes.size > 1) return null
    val name = baseModelName(entry.heading)
    val model = ModelDb.models().firstOrNull { it.name == name } ?: return null
    val regions = headingRegionNames(entry.heading)
    // 「其他」是兜底聚合桶（一条横跨多个其他地区代码），不能凭数据库反推单一代码。
    if ("其他" in regions) return null
    for (region in regions) {
        val label = if (region == "国际版") ModelRegion.GLOBAL.label else region
        val variant = model.variants.firstOrNull { it.region.label == label } ?: continue
        variant.codes.singleOrNull()?.let { return it }
    }
    return null
}

/** 机型条目在统一格式下的展示形态（纯函数）：营销名（第一行）+ 地区标签 + 型号代码（第二行）。 */
data class ModelEntryDisplay(val name: String, val regions: List<String>, val code: String?)

/**
 * 统一格式的条目展示（纯函数）：名字与地区沿用 [modelHeadingDisplay] 的口径
 * （营销名优先、地区进标签盒、「其他地区/运营商版本」收成 [其他]），代码永远是
 * 型号代码本身（[resolveEntryCode]）——不再出现「代码位放营销名」的旧形态，
 * 也不再有查看时开关：名字与代码恒同时出现。
 */
fun supportEntryDisplay(entry: ToolModelEntry): ModelEntryDisplay {
    val (name, regions) = modelHeadingDisplay(entry.heading, showNames = true)
    val code = resolveEntryCode(entry)
    val resolvedName = if (code != null && ModelCodeNames[code] == null) {
        ModelDb.ownerOf(code)?.model?.name ?: name
    } else {
        name
    }
    return ModelEntryDisplay(resolvedName, regions, code)
}

/** 标题的基名（纯函数）：去掉尾部的括号注与裸代码 token，「Galaxy Z Fold 7 (SM-F966U BZG3)」→「Galaxy Z Fold 7」。 */
private fun baseModelName(heading: String): String {
    var name = heading.trim()
    while (true) {
        val stripped = name.replace(Regex("\\s*[（(][^（）()]*[）)]\\s*$"), "").trim()
        if (stripped == name || stripped.isEmpty()) break
        name = stripped
    }
    val lastToken = name.substringAfterLast(' ')
    if (BareModelCodeRegex.matches(lastToken)) name = name.dropLast(lastToken.length).trim()
    return name
}

/** 标题里能提取到的第一个型号代码（纯函数）：给按标题归组的结果补代码与地区标签用。 */
private fun headingModelCode(entry: ToolModelEntry): String? =
    entry.heading.split(Regex("[^A-Za-z0-9]+")).firstNotNullOfOrNull(::extractModelCode)

/** 搜索结果里一个工具对该机型的适配明细：工具身份 + 统一格式的固件展示行（见 [mergedFirmwareLines]）。 */
data class ModelToolFit(val toolId: String, val toolName: String, val firmwareLines: List<String>)

/** 搜索结果按机型归组后的一块：机型名（营销名优先）、型号代码、地区标签、适配的工具列表。 */
data class ModelResultGroup(
    val key: String,
    val name: String,
    val code: String?,
    val region: String?,
    val tools: List<ModelToolFit>,
)

/**
 * 把 [searchModelSupport] 的命中按机型重组（纯函数）：归组键见 [modelGroupKey]——能定到
 * 唯一型号代码的条目按代码合并（同一台机在不同工具里的条目进同一块），定不到的按标题
 * 各自成块；块的顺序与块内工具顺序都按命中先后。同一机型下同一工具的多个条目合并成
 * 一个工具块，组行拼接去重。机型名：代码在 [ModelCodeNames] 里有营销名用营销名，
 * 否则取各条目标题基名里最短的一个；地区标签由代码后缀判读（[modelRegionTag]）。
 */
fun groupModelHits(hits: List<ModelSearchHit>): List<ModelResultGroup> {
    val order = mutableListOf<String>()
    val byKey = mutableMapOf<String, MutableList<ModelSearchHit>>()
    for (hit in hits) {
        val key = modelGroupKey(hit.entry)
        if (key !in byKey) {
            byKey[key] = mutableListOf()
            order += key
        }
        byKey.getValue(key) += hit
    }
    return order.map { key ->
        val groupHits = byKey.getValue(key)
        // 代码：归组键自带的代码优先；标题归组的条目走统一解析（条目自身数据
        // 提取不到时查自建机型库补全，见 resolveEntryCode）。
        val code = if (key.startsWith("code:")) key.removePrefix("code:")
            else headingModelCode(groupHits.first().entry)
                ?: groupHits.firstNotNullOfOrNull { resolveEntryCode(it.entry) }
        val name = when {
            // 营销名优先（代码名表 → 机型库 → 各条目标题基名里最短的一个，如 S9280
            // 的四个标题里「Galaxy S24 Ultra（国行）」的基名就是干净的机型名）。
            code != null -> ModelCodeNames[code]
                ?: ModelDb.ownerOf(code)?.model?.name
                ?: groupHits.map { baseModelName(it.entry.heading) }.filter { it.isNotBlank() }.minByOrNull { it.length }
                ?: code
            else -> stripHeadingRegion(groupHits.first().entry.heading)
        }
        val toolOrder = mutableListOf<String>()
        val fitEntries = mutableMapOf<String, MutableList<ToolModelEntry>>()
        val fitNames = mutableMapOf<String, String>()
        for (hit in groupHits) {
            val existing = fitEntries[hit.toolId]
            if (existing == null) {
                fitEntries[hit.toolId] = mutableListOf(hit.entry)
                fitNames[hit.toolId] = hit.toolName
                toolOrder += hit.toolId
            } else {
                existing += hit.entry
            }
        }
        // 地区标签：代码后缀判读优先；定不到代码（或后缀判不出）时用标题自己的
        // 地区括号注（恰好单地区时）——名字里的地区注在下面与这里都不会再以
        // 括号字样出现，统一进标签盒。
        val region = code?.let(::modelRegionTag)
            ?: groupHits.firstNotNullOfOrNull { headingRegionName(it.entry.heading) }
        val fits = toolOrder.map { id ->
            ModelToolFit(id, fitNames.getValue(id), mergedFirmwareLines(fitEntries.getValue(id), maxBuilds = 6).map { it.text() })
        }
        ModelResultGroup(key, name, code, region, fits)
    }
}

/** 自动配置检测到的本机信息（读取端在 InstallScreen 的 readDeviceInfo，只读 Build 与系统属性，不需要任何权限）。 */
data class DeviceInfo(
    val modelCode: String,
    val marketingName: String?,
    val pdaBuild: String?,
    val androidVersion: String,
    val oneUiVersion: String?,
)

/**
 * 从固件字符串里解析 PDA 构建号（纯函数）：三星 PDA 构建号以型号代码去掉「SM-」后的
 * 短代码开头（如 SM-S938B → S938BXXU4AZL6）。依次在给定的来源串（指纹 / 显示名 / Build.ID）
 * 里按非字母数字切 token，返回第一个以短代码开头、且比短代码长的 token；找不到返回 null。
 */
fun parsePdaBuild(modelCode: String, vararg sources: String?): String? {
    val short = modelCode.removePrefix("SM-")
    if (short.isBlank()) return null
    for (source in sources) {
        if (source.isNullOrBlank()) continue
        val token = source.split(Regex("[^A-Za-z0-9]"))
            .firstOrNull { it.length > short.length && it.startsWith(short) && it.drop(short.length).any { c -> c.isLetterOrDigit() } }
        if (token != null) return token
    }
    return null
}

/**
 * One UI 版本显示（纯函数）：三星 ro.build.version.oneui 是编码整数
 * （90000 = One UI 9、80500 = 8.5、60101 = 6.1.1），直接显示原值就是用户看到的
 * 「90000」。解码：major = v/10000，minor = (v%10000)/100，patch = v%100；
 * minor 与 patch 都为 0 只显示 major，只有 minor 非 0 显示 major.minor，
 * patch 非 0 显示完整三段。已经是点分格式的字符串原样返回；读不到/无法
 * 解析返回 null（界面走「未读到」的兜底文案）。
 */
fun formatOneUiVersion(raw: String?): String? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    if (value.contains('.')) {
        // 已经是点分版本号（如 6.1.1）：校验形状后原样用。
        return if (value.split('.').all { it.isNotEmpty() && it.all { c -> c.isDigit() } }) value else null
    }
    val encoded = value.toIntOrNull() ?: return null
    if (encoded < 10_000) {
        // 个位数/小整数按主版本原样（如某些机型直接给 "9"）。
        return if (encoded > 0) encoded.toString() else null
    }
    val major = encoded / 10_000
    val minor = (encoded % 10_000) / 100
    val patch = encoded % 100
    return when {
        patch != 0 -> "$major.$minor.$patch"
        minor != 0 -> "$major.$minor"
        else -> "$major"
    }
}

/** 自动配置的一条匹配：哪个工具、命中在哪条机型条目、构建号是否被明确列出（强匹配）。 */
data class ToolMatch(val toolId: String, val toolName: String, val heading: String, val exactBuild: Boolean)

/**
 * 自动配置的匹配（纯函数）：只看「临时Root」分组里有机型数据的工具。
 * 机型命中 = 条目标题含型号代码，或构建行里有恰好等于型号代码的 token，或有以短代码
 * 开头的 PDA token。构建号强匹配 = 构建行里有与本机 PDA 完全相同的 token，或 4 位短号
 * 恰好是本机 PDA 的结尾（root-my-s24 的短号口径）。机型命中但构建没列出时 exactBuild
 * 为 false——界面必须如实说「构建未列出」，不能声称支持。强匹配排前面。
 */
fun matchDeviceToTools(
    support: Map<String, List<ToolModelEntry>>,
    tools: List<InstallerTool>,
    modelCode: String,
    pdaBuild: String?,
): List<ToolMatch> {
    if (modelCode.isBlank()) return emptyList()
    val short = modelCode.removePrefix("SM-")
    val matches = mutableListOf<ToolMatch>()
    for (tool in tools) {
        if (tool.category != ToolCategory.RootTool) continue
        for (entry in support[tool.id].orEmpty()) {
            val tokens = entry.groups.flatMap { it.builds.split(' ') }.filter { it.isNotBlank() }
            val modelHit = entry.heading.contains(modelCode, ignoreCase = true) ||
                tokens.any { it.equals(modelCode, ignoreCase = true) } ||
                tokens.any { it.length > short.length && it.startsWith(short) }
            if (!modelHit) continue
            val exact = pdaBuild != null && tokens.any { token ->
                token == pdaBuild || (token.length == 4 && pdaBuild.endsWith(token) && token.all { it.isLetterOrDigit() })
            }
            matches += ToolMatch(tool.id, tool.name, entry.heading, exact)
        }
    }
    return matches.sortedByDescending { it.exactBuild }
}

/** 自动配置页的一条前置工具结论：需不需要 + 一句理由。 */
data class PrerequisiteNeed(val toolName: String, val needed: Boolean, val reason: String)

/**
 * 推荐路线所需的前置工具（纯函数，依据只来自应用内已有数据，不编造）：
 * KernelSU 的条目自述「root 由临时Root工具取得，之后在管理器里给字体应用授权」，
 * 所以只要有临时Root工具命中就需要它；Shizuku 只在被命中的工具自己的步骤/注意
 * 文本里提到它时才算需要，没提到就写不需要。没有命中时返回空表，页面另行说明。
 */
fun autoConfigPrerequisites(matchedTools: List<InstallerTool>): List<PrerequisiteNeed> {
    if (matchedTools.isEmpty()) return emptyList()
    val mentionsShizuku = matchedTools.any { tool ->
        (tool.steps + tool.caution + tool.summary).any { it.contains("Shizuku") }
    }
    return listOf(
        PrerequisiteNeed(
            "KernelSU",
            needed = true,
            reason = "临时Root 工具取得 root 后，在 KernelSU 管理器里给字体安装应用授权；先装好它的管理器 APK（见前置工具）。",
        ),
        PrerequisiteNeed(
            "Shizuku",
            needed = mentionsShizuku,
            reason = if (mentionsShizuku) {
                "上面命中的工具在自己的说明里用到了 Shizuku，先在前置工具里装好并启动。"
            } else {
                "命中的工具在自己的说明里没有用到 Shizuku，这条路线靠 root 完成，不需要它。"
            },
        ),
    )
}

/**
 * 机型支持二级页：列出某个 Root 工具支持的机型与固件（数据见 ToolModelSupport）。
 * 搜索已移到安装页主页（跨工具搜，点结果跳到这里）。卡片一律用统一格式直接
 * 渲染（营销名 + 地区标签 + 型号代码 + 按版本分组的固件行，见 supportEntryDisplay
 * 与 modelFirmwareLines），没有查看时开关或临时查表。
 */
@Composable
fun InstallToolModels(vm: FontsViewModel, id: String, padding: PaddingValues) {
    LaunchedEffect(id) {
        vm.refreshModelDb()
    }
    val catalogue = vm.compatibilityCatalogue
    val catalogueRows = catalogue.rowsForTool(id)
    val tool = InstallerTools.firstOrNull { it.id == id }
    val entries = ToolModelSupport[id].orEmpty()
    CodesignPullToRefresh(
        isRefreshing = catalogue.refreshing,
        onRefresh = vm::refreshCompatibilityCatalogue,
        labels = CodesignRefreshLabels("下拉刷新", "松开刷新", "正在校验", "刷新结束"),
        bodyContentTop = padding.asPagePadding().calculateTopPadding(),
        chromeBottom = padding.calculateTopPadding(),
        modifier = Modifier.fillMaxSize(),
        reduceMotion = vm.reduceMotion,
    ) {
        LazyColumn(
            Modifier.fillMaxSize().contentEdgeFade(),
            state = vm.toolModelsListState,
            contentPadding = padding.asPagePadding(),
            verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
        ) {
            if (tool != null) {
                item { CatalogueVersionCard(vm) }
            }
            if (tool != null && !catalogue.useLegacyFallback) {
                // The validated repository (including the APK's bundled copy) is the single list.
                items(catalogueRows) { row -> CatalogueRowCard(row) }
                if (catalogueRows.isEmpty()) item { Text("没有机型数据") }
            } else if (tool == null || entries.isEmpty()) {
                item {
                    Text("没有机型数据")
                }
            } else {
                item {
                    Text(
                        "支持的机型与固件（数据来自项目设备列表）。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (entries.any(::entryHasCommunity)) {
                    item {
                        Text(
                            "-CE* 为社区版：由社区实测支持，非官方清单。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(entries) { entry ->
                    Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
                            // 统一格式（用户定稿）：第一行只有营销名；第二行 = 地区标签盒 +
                            // 型号代码（代码位永远是代码，定不到唯一代码的系列条目只出标签）；
                            // 固件按 One UI 版本分组、一版本一行（「OneUI 9 EZJ1-CE* …」，
                            // 版本与 OneUI 之间留空格）；事实性限定语（换不出版本的组，如
                            // 「GhostLock 精确匹配」）原样保留成行排在固件行之下。本页是
                            // 完整清单，不做搜索块的 6 个截断。
                            val display = supportEntryDisplay(entry)
                            Text(display.name, style = MaterialTheme.typography.titleMedium)
                            if (display.regions.isNotEmpty() || display.code != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
                                ) {
                                    display.regions.forEach { RegionTagChip(it) }
                                    if (display.code != null) {
                                        Text(display.code, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            modelFirmwareLines(entry).forEach { line ->
                                Text(line.text(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            modelQualifierLines(entry).forEach { qualifier ->
                                Text(qualifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
