# v3.9 UI 重塑 · 播放器 Phase 验收清单

## 范围

- 新增 `SoftPlayerPolicy`（A-B 两段选点、菜单去重、离线分析策略）与主题感知 `SoftPlayerScreen` Preview。
- 修复原 4 处未闭环：重复 dropdown、重复脚本入口、离线分析空态、A-B 文案/行为不符。
- 不新增依赖；不改版本。

## 自动化验收

```bash
JAVA_HOME="C:/dev-tools/jdk/jdk17.0.21_0" ./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
```

- [ ] `SoftPlayerPolicyTest` 全部通过。
- [ ] 全量单测通过，`assembleDebug` BUILD SUCCESSFUL。

## 手动验收

- [ ] 手机竖屏/横屏、平板、深色/浅色 Preview 可渲染，字幕气泡贴画面底部。
- [ ] 播放器只有一个「更多」入口，进入二级菜单；无旧 16 项 dropdown。
- [ ] 高级设置里脚本入口唯一；「自动分段」「编辑字幕」不再重复指向同一动作。
- [ ] 离线点「句子分析」显示 OfflineBasic 本地 CEFR 标注，不再空 Sheet。
- [ ] A-B：首次点设 A，再次点设 B 并循环；有区间时点击清除；文案与行为一致。
- [ ] 播放、拖动进度、倍速、遮挡、字幕模式、听写、分析、SRT 导出等原有能力保留。

## 下一 Phase 入口

- 其余页面按 Soft Tactile token 逐步迁移；清理已确认无生产调用者的冗余文件。
