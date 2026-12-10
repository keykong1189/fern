# v3.9 UI 重塑 · Phase 2 验收清单（首页 Preview）

## 范围

- 新增 `SoftHomeScreen` 与 `SoftHomePolicy`，用 Phase 1 token/组件渲染首页。
- **不接线** `MediaLibraryScreen`；不改 versionCode / versionName。

## 自动化验收

```bash
JAVA_HOME="C:/dev-tools/jdk/jdk17.0.21_0" ./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
```

- [ ] `SoftHomePolicyTest` 全部通过：两列分块与补位、单列、非法列数、空列表、目标余数、横竖屏标签。
- [ ] 全量单测通过，`assembleDebug` BUILD SUCCESSFUL。

## 手动验收（Android Studio Preview）

- [ ] `Soft Home Phone`（393×852）：问候 + 蕨叶、今日目标凸起卡、连胜/水滴胶囊、两列视频卡；奇数行补位。
- [ ] `Soft Home Tablet`（1180×820）：EXPANDED 两列，卡片更宽。
- [ ] `Soft Home Phone Landscape`（852×393）：仍按 EXPANDED 两列，内容可滚动不裁切。
- [ ] 横屏源与竖屏源在卡片上有明确比例标记；竖屏源用陶土色，横屏源用蕨绿。
- [ ] 无 1px 描边；深底文字清晰。

## 下一 Phase 入口

- 将 `SoftHomeScreen` 接入 `MediaLibraryScreen`，保留全部现有 sheet/dialog 与 ViewModel 回调。
- 深色主题一致性需确认：Soft Tactile 目前是 dark-only；浅色模式下是否强制深色首页或补浅色 token，待用户裁决。
