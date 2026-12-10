# v3.9 UI 重塑 · Phase 3 验收清单（浅色主题 + 首页接线）

## 范围

- 新增 `SoftPalette` / `SoftTheme` / `LocalSoftPalette`：dark（炭绿）/ light（#E0E5EC）双色板。
- `SoftCard` / `SoftPill` / `SoftLeafMark` / `SoftHomeScreen` 改为读取当前色板。
- `MediaLibraryScreen` 首页可视区替换为 `SoftHomeScreen`，主题跟随 `LocalIsDarkTheme`。
- 未改版本；其他页面仍用原 V14 主题，后续 Phase 再迁移。

## 自动化验收

```bash
JAVA_HOME="C:/dev-tools/jdk/jdk17.0.21_0" ./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
```

- [ ] `SoftTactileTokensTest` 覆盖浅色：画布/卡片同色、文字与 accent AA 对比度、`forTheme` 映射正确。
- [ ] 全量单测 **582/582** 通过，`assembleDebug` BUILD SUCCESSFUL。

## 手动验收（真机或 Preview）

- [ ] 系统浅色：首页为 #E0E5EC 同色浮雕，文字深色，蕨绿 `#3E5A1E`、陶土 `#9C452F` 可读。
- [ ] 系统深色：首页仍为炭绿 #1B211B。
- [ ] 视频缩略图与共享转场保留；网络视频占位、音频占位正常。
- [ ] 顶部导入 → 导入弹层；欢迎卡 → 直接 SAF 导入；花园图标 → 植物弹窗；目标卡 → 目标弹层。
- [ ] 分类胶囊：全部 / 未分类 / 自定义分类，长按删除；+ 新建分类。
- [ ] 视频点击打开播放器；长按弹出动作面板；移动/删除/删除分类弹层全部保留。
- [ ] 平板竖屏 Rail 单列、横屏 Rail 两列；手机横屏 EXPANDED 两列；奇数行补位。

## 下一 Phase 入口

- 播放器 UI + 4 处未闭环项（单一菜单入口、离线分析空态、A‑B 两段选点、移除旧 dropdown）。
- 其余页面按同一 token 体系逐步迁移。
