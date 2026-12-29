<div align="center">

<img src="docs/readme/tokifonts-cover.gif" alt="TokiFonts" width="100%">

<p>
  <a href="https://github.com/ichiyotsu/TokiFonts/releases/latest"><img src="https://img.shields.io/github/v/release/ichiyotsu/TokiFonts?label=APK&amp;display_name=release&amp;labelColor=555555&amp;color=7661dc" alt="APK"></a>
  <a href="https://github.com/ichiyotsu/TokiFonts/releases/latest"><img src="https://img.shields.io/badge/Last%20update-2026--12--15-2ea44f?labelColor=555555" alt="Last update: 2026-12-15"></a>
  <a href="https://ichiyotsu.github.io/tokipage/software/tokifonts/"><img src="https://img.shields.io/badge/Website-TokiPage-3b82f6?labelColor=555555&amp;style=flat" alt="Website: TokiPage"></a>
</p>

</div>

## 特性

- 多来源字体库，支持字体名、文件名搜索。
- 按语言、分类、来源和下载状态筛选，支持列表与网格视图。
- 默认示例离线可看；字体详情可输入自定义文字，调整字号、字重和可变字体轴。
- 字体文件按需下载并校验完整性，支持管理已下载资源。
- 支持系统字体、浅色和深色主题。

## 截图

Android 正式版 0.1.14 的实际运行界面（Android 17 / API 37 模拟器，按 Pixel 10 屏幕规格 1080×2424、420 dpi 配置）。

<p align="center"><img src="screenshots/0.1.14/library.png" width="31%" alt="字体库"> <img src="screenshots/0.1.14/search.png" width="31%" alt="字体搜索"> <img src="screenshots/0.1.14/detail.png" width="31%" alt="字体预览"></p>

## 兼容性与使用

- Android 16 及以上。从 [Releases](https://github.com/ichiyotsu/TokiFonts/releases/latest) 下载 APK，通过系统安装器安装。
- 选中字体查看预览与详细信息，下载的字体保存到 `Download/TokiFonts`。

## 临时 Root 机型支持资料

- [2026-12-25 全量设备支持列表](临时root设备支持列表-20261225.md)：按工具、机型、地区、系统/内核及固件整理，保留社区报告、未实测和不支持记录。资料仅为兼容性参考，不等同于真机验证或自动匹配成功；实际操作以对应官方工具明确支持为准。
- [2026-12-18 历史核查版](临时Root设备支持列表-20261218.md)（保留历史记录）。

## 开发与许可

Android 工程位于 `android/`，采用 Kotlin、Jetpack Compose 和 Material 3，使用 JDK 17 与 Android SDK 37。

项目未声明统一的根目录许可证；字体资源以各自许可为准，随软件附带的许可见 [第三方许可](android/app/src/main/assets/licenses/NOTICE.txt)。

次版本更新（如 0.1.x → 0.2.0）时复核本页和正式版截图；补丁、Beta 与 Test 的变更见 Releases。

### Test.2 设计预览

测试版的 [Codesign Gaussian Dock 接入说明](docs/codesign-gaussian-dock.md) 与 [机型目录更新](docs/root-device-catalogue.md)。本分支不影响正式版。
