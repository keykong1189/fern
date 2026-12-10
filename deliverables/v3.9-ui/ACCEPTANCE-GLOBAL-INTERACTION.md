# v3.9 UI 重塑 · 全局交互与细节验收清单

## 范围

- Ardot 稿新增「交互态与全局细节」画板：深浅色组件状态（默认/按压/选中/禁用/加载/错误/空态）、反馈文案、底栏选中态、BottomSheet 示意。
- 新增 `SoftInteraction.kt`：统一按压 0.96、90ms 触觉去抖、48dp 热区、动效时长/曲线、加载/空态/错误块、BottomSheet 容器。
- `VidLingoTheme` 全局接入 Soft 色板 / 圆角 / 字阶 / 涟漪；`PressScale` / `HapticPulse` 改为读取全局 token。
- 回扫旧主题判定：设置页、播放器引导层、播放器 Sheet 不再比较旧 `VidLingoColors.BackgroundDark`，改用 `LocalIsDarkTheme`；移除 SheetOption 的 1px 描边。

## 自动化验收

```bash
JAVA_HOME="C:/dev-tools/jdk/jdk17.0.21_0" ./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
```

- [ ] `SoftInteractionTest` 通过：按压 0.96、去抖 90ms、热区 48dp、状态文案。
- [ ] 全量单测通过，`assembleDebug` BUILD SUCCESSFUL。

## 手动验收

- [ ] 所有页面深浅色一致：背景/卡片同色，蕨绿强调，陶土错误，无 1px 描边。
- [ ] 点击有 0.96 缩放 + 轻涟漪 + 单次触觉；设置关闭触觉后完全静默。
- [ ] 底栏 / Rail 选中态为下压，无额外底色块。
- [ ] BottomSheet / Dialog / 菜单圆角 30，退场一致；加载/空态/错误使用统一组件。
- [ ] 播放器亮度/音量手势、进度拖动、长按仍有反馈且无双震。

## 状态

全局重塑主线完成；未出 Release、未提交。
