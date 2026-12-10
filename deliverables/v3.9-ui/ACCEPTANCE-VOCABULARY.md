# v3.9 UI 重塑 · 生词本页验收清单

## 范围

- 新增 `SoftVocabularyPolicy` 与 `SoftVocabularyScreen`（深色/浅色 Preview）。
- `VidLingoApp` 的 VOCABULARY 路由改用 Soft 版本；盲区 Tab 通过 slot 复用原 `BlindSpotScreen`。
- 排序菜单、词详情、跳转播放器回调全部保留；版本不变。

## 自动化验收

```bash
JAVA_HOME="C:/dev-tools/jdk/jdk17.0.21_0" ./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
```

- [ ] `SoftVocabularyPolicyTest` 全部通过。
- [ ] 全量单测通过，`assembleDebug` BUILD SUCCESSFUL。

## 手动验收

- [ ] 深浅色下词卡、排序胶囊、Tab 可读，无描边。
- [ ] 排序菜单打开/切换正常；词卡点击打开详情；「跳转」回到播放器对应时间点。
- [ ] 盲区 Tab 原筛选/重播能力不回归。
- [ ] 空列表为空态提示，不崩溃。

## 下一 Phase 入口

- 设置页 → 听写页 → 统一删除冗余文件。
