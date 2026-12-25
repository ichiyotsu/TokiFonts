# TokiFonts · Codesign Android 对齐

以 [TokiMusic 0.2.2](https://github.com/ichiyotsu/TokiMusic/releases/tag/0.2.2) 的正式版 Android 实现为参考，不复刻播放器业务。保留现有字体检索、字重/预览、下载、安装工具、机型数据库及更新机制。

- 主玻璃层：25% = 8dp / .2125；50% = 16dp / .425（默认）；75% = 24dp / .6375；100% = 不透明、不采样。旧版“玻璃模糊”打开迁移到 50%，关闭迁移到 100%。使用内容源玻璃避免动态胶囊黑边。
- 标题/导航/筛选共享同一套材质，导航 8dp 内距与 56dp 项高不随强度改变。不透明档不加粗强调色描边，保留 3dp（深色 2.25dp）微阴影。选中图标使用语义 onPrimaryContainer，与选中背景配对。
- 设置菜单使用系统原生 DropdownMenu，34dp 圆角、6dp 锚点间隙、8dp 左右内距、3dp 项距，移除多余描边及选中标记。菜单为独立 popup，使用不透明的语义色以保证可读性。
- 主题与玻璃档位共用右侧下拉胶囊，宽窗口依然使用 NavigationRail。筛选面板限制 300dp 最大宽度并保留屏幕边距。
- 轻量页面过渡 300ms、近线性 cubic(.2,0,.8,1)；减少动效或系统动画关闭时跳过页面和浮层动画，按压/选择动作不依赖动画。保留预测性返回的功能。
- Android launcher 品牌大小写统一：TokiFonts；应用包名不变。

未发布候选版。正式签名、版本号、Release / 更新通道均未调整。非发布 CI 只运行回归与 debug 构建并验证 launcher label，不上传 APK 至 Release。
