# v3.9 真机平板验收

## 环境

- 设备：`2410CRP4CC`（vivo uke），Android 17，arm64-v8a
- 分辨率：`3200x2136` 横屏
- 包：`com.vidlingo.app`，versionName `3.8.6` / versionCode `46`，arm64-only Debug
- 截图目录：`deliverables/v3.9-ui/tablet-acceptance/`

## 结果

| 项目 | 结果 |
|---|---|
| 安装与启动 | 通过（Android 17 弹出 16 KB 兼容警告，点“不再显示”后正常启动） |
| 浅色主题 | 通过：改为近白暖薄荷 `#F8FBF6`，用户反馈“太暗”后已提亮；AA 对比度保留 |
| Rail 导航 | 通过：图标-only，无中文标签，语义描述保留 |
| 多视频布局 | 通过：4 个媒体项在横屏平板为 3 列，不再一行一个视频 |
| 字幕引导布局 | 修复并验证：宽屏 2×2，四个按钮完整可见 |
| MP3 导入播放 | 通过：`生日4&9.mp3`，时长 01:31 |
| 本机 ASR | 通过：arm64 原生 Moonshine **生成 30 条字幕**，未崩溃 |
| 问候语 | 通过：12 点显示「午安，给知识晒晒太阳」 |

## 测试过程中修复

1. 浅色主题由 `#F3F7F0` 提亮到 `#F8FBF6`，封面/阴影同步变亮；AA 对比度 4.91/4.95 仍达标。
2. 宽屏字幕引导由四行改 2×2 网格，修复第 3/4 个按钮被播放器控制区裁切的问题；新增 `SubtitleOnboardingPolicy` 列数/行数单测。
3. Debug Manifest 增加 `READ_MEDIA_AUDIO`，使 MediaStore 音频 URI 可用于真机 MP3 验收（仅 debug，不影响 release）。
4. Android 17 上报 SAF document URI 不可持久化，调试播种改用 MediaStore audio URI + debug 权限。

## 已知问题

- Android 17 兼容性警告：多个预编译 native 库未做 16 KB ELF 段对齐（ML Kit、LiteRT、sherpa-onnx 等）。当前设备 `getconf PAGE_SIZE=4096`，警告可关闭且应用功能正常；正式发布前需评估 16 KB 设备支持，非本轮 UI 重塑可单独解决。

## 回归

- 全量单测 **590/590**，0 失败。
- 常规 arm64 Debug 构建成功。
- 版本仍 46 / 3.8.6，未提交、未出 Release。
