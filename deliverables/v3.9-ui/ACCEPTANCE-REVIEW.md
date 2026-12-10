# v3.9 UI 重塑 · 复习页验收清单

## 范围

- 新增 `SoftReviewPolicy` 与 `SoftReviewContent`（手机深/浅、完成态、平板 Preview）。
- `ReviewScreen` 接入 Soft 版本；原 `ClipPlayer` / `AudioClipBox` 通过 slot 复用，Media3/TTS 逻辑不变。
- 版本不变；冗余文件统一留到最后删除。

## 自动化验收

```bash
JAVA_HOME="C:/dev-tools/jdk/jdk17.0.21_0" ./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
```

- [ ] `SoftReviewPolicyTest` 全部通过。
- [ ] 全量单测通过，`assembleDebug` BUILD SUCCESSFUL。

## 手动验收

- [ ] 深浅色主题下卡片、环形进度、四档评分按钮可读，无 1px 描边。
- [ ] 点击卡片显示答案；四档评分可点并推进下一张。
- [ ] 音频兜底（TTS）与视频片段播放均正常，共享转场/播放不回归。
- [ ] 无待复习卡时显示完成页与 XP / 连胜。
- [ ] 平板宽度下内容居中且最大宽度 560dp，不拉伸。

## 下一 Phase 入口

- 生词本页 → 设置页 → 听写页；全部迁移完成后统一删除冗余文件。
