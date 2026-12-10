# v3.9 UI 重塑 · Phase 1 验收清单

## 范围

- 仅新增 Soft Tactile token、响应式布局映射、可复用组件与 Preview。
- **不接线** 任何现有页面；不改 versionCode / versionName；不改现有主题。

## 自动化验收

```bash
JAVA_HOME="C:/dev-tools/jdk/jdk17.0.21_0" ./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
```

- [ ] `SoftTactileTokensTest` 全部通过：同色画布/卡片、AA 对比度、圆角层级、浮雕翻转。
- [ ] `SoftLayoutPolicyTest` 全部通过：COMPACT 底栏单列、MEDIUM Rail 单列、EXPANDED Rail 两列。
- [ ] `assembleDebug` BUILD SUCCESSFUL。

## 手动验收（Android Studio Preview）

- [ ] `SoftTactileComponentsPreview` 可渲染：深炭绿底、蕨叶标记、凸起/凹陷卡片、蕨绿胶囊。
- [ ] 凸起卡片有可见投影；凹陷卡片呈下压态；无 1px 描边。
- [ ] 文字在深底上清晰，无截断。

## 下一 Phase 入口

- 用 `SoftLayoutPolicy` + `SoftCard` / `SoftPill` / `SoftLeafMark` 重做首页，先 Preview 再接线。
- 播放器 4 处未闭环项随播放器 UI Phase 一并修。
