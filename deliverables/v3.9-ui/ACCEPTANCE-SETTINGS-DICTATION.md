# v3.9 UI 重塑 · 设置页与听写页验收清单

## 范围

- 新增 `SoftMaterialTheme.kt`：Soft 色板 → Material3 ColorScheme/Shapes/Typography 桥接。
- 设置页与播放器内听写弹层套用 SoftTheme + Soft MaterialTheme；所有回调、字段、弹层原样保留。
- 版本不变；冗余文件统一留到最后删除。

## 自动化验收

```bash
JAVA_HOME="C:/dev-tools/jdk/jdk17.0.21_0" ./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
```

- [ ] `SoftMaterialThemeTest` 通过（深浅色映射与 AA 对比度）。
- [ ] 全量单测通过，`assembleDebug` BUILD SUCCESSFUL。

## 手动验收

- [ ] 设置页深浅色下分组、输入、开关、按钮可读；WebDAV/P2P/备份/LLM/主题全部可用。
- [ ] 听写弹层深浅色下卡片、填空、评分按钮可读；播放/重听/提交/错词入库不回归。
- [ ] 字体字号与圆角与其他已迁移页面一致。

## 最后 Phase

- 统一删除冗余文件；修正受影响的测试/debug 引用；全量回归。
