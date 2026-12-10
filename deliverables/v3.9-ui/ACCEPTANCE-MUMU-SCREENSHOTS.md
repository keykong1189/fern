# v3.9 UI 重塑 · MuMu 模拟器截图验收

## 环境

- 设备：MuMu 安卓设备（MuMuPlayer-15.0-0），Android 15
- adb：`127.0.0.1:16384`
- 分辨率：`1080x2340`
- 包：`com.vidlingo.app`，versionName `3.8.6` / versionCode `46`（debug）
- 原始截图目录：`deliverables/v3.9-ui/screenshots/`

## 截图清单

| # | 文件 | 验收点 | 结果 |
|---|---|---|---|
| 1 | `01-home-light.png` | 浅色首页：目标卡、胶囊、欢迎卡、分类、底栏 | 通过 |
| 2 | `02-home-dark.png` | 深色首页：同色浮雕、蕨绿强调、无白底 | 通过 |
| 3 | `03-review-light.png` | 浅色复习完成态与 XP 文案 | 通过 |
| 4 | `04-vocabulary-light.png` | 生词本 Tab、排序、空态、底栏 | 通过 |
| 5 | `05-settings-light.png` | 浅色设置页：外观/学习/LLM 分组 | 通过 |
| 6 | `06-settings-dark.png` | 深色设置页：无白底、文字可读 | 通过 |
| 7 | `07-player-gallery-dark.png` | 播放器深色控制台、字幕列表、顶栏 | 通过 |
| 8 | `08-player-onboarding.png` | 真实播放器空字幕态：Soft 按钮、无 1px 描边 | 通过 |

## 截图发现并已修复

1. 首页「今日目标」标题与副文案重复显示 XP 数字 → 改为「还差 N XP 达标 / 今日目标已完成」。
2. 底栏选中项在 MuMu 鼠标 hover 下出现灰色底色块 → 底栏 item 关闭 indication，只保留图标弹跳 + 触觉。
3. 播放器字幕引导的 3 个次要按钮仍为 `OutlinedButton`（1px 描边）→ 改为同色 Soft 按钮。
4. SAF 失效弹窗仍是旧粉色材质 → 改为 SoftPalette 容器与按钮色。

## 已知限制

- MuMu 内未放置可播放的本地视频文件；网络样本 URL 触发 SAF 重新绑定提示。播放器 UI 用真实播放器空字幕态 + debug gallery 验证，**视频解码/字幕识别端到端未在本轮截图验收内**。
- 截图为视觉验收；按压 0.96 缩放、90ms 触觉去抖、手势反馈需真机手动体感确认。

## 回归

- 截图驱动修复后：`./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon`
- 全量单测 **587/587**，0 失败；版本仍 46 / 3.8.6，未提交、未出 Release。
