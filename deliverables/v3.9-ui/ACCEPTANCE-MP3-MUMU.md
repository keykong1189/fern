# MuMu 音频导入 / 播放 / ASR 验收

## 文件

- 源文件：`E:/Download/生日4&9.mp3`
- 大小：3,679,128 bytes
- 时长：91.951s（约 1:31）
- MuMu 路径：`/sdcard/Music/birthday_test.mp3`
- SAF 文档 URI：`content://com.android.providers.media.documents/document/audio%3A1000000135`

## 结果

| 阶段 | 结果 |
|---|---|
| 导入首页 | 通过：显示 `生日4&9.mp3`，无重新绑定弹窗，音频占位为音乐符号 |
| 播放器 | 通过：标题正确，时长 01:31，可播放/暂停 |
| 本机 ASR | 通过：**生成 29 条英文字幕**；进度从 10% 到完成，无错误 |
| 深浅色/图标 | 通过：暖白浅色、无文字悬浮 Dock、时段问候「午安，给知识晒晒太阳」正确 |

## 关键发现

- 调试播种必须使用 **SAF document URI**；直接用 `content://media/external/audio/media/<id>` 会因缺少音频权限被判为失效。
- 默认 Debug APK 仅含 arm64 原生库，MuMu 走 houdini 转译，Moonshine ASR 在识别中触发 native SIGABRT（Scudo 堆损坏）。
- 使用 `-PincludeEmulatorAbi=true` 打入 x86_64 原生库后，同一音频 ASR 正常完成并生成 29 条字幕。

## 截图

- `mp3-acceptance/01-mp3-home.png`
- `mp3-acceptance/02-mp3-player.png`
- `mp3-acceptance/03-asr-progress.png`
- `mp3-acceptance/04-asr-done-29-cues.png`

## 回归

- 全量单测 **588/588**，0 失败。
- 常规 Debug 构建与 emulator-ABI Debug 构建均成功。
- 版本仍 46 / 3.8.6，未提交、未出 Release。
