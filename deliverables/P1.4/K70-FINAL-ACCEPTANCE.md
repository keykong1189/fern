# K70 真机最终验收报告

**日期**：2026-12-08  
**设备**：K70 `FIAUYH7DQS4DWWEI`，Android 16，arm64  
**视频**：re.mp4 / `k70-re-final`

---

## 1. 仪器测试

`WordSpeakerPipelineInstrumentedTest` 在 K70 上**失败**：

```text
AssertionError: Moonshine segments missing: count=0, text=
```

- `MoonshineTranscriber.load()` 成功，`isLoaded=true`。
- 直接调用 `transcribePcmFile()` 对测试 PCM 返回 0 段/空文本。
- 与 MuMu 现象一致：直接仪器测试里的 Moonshine 调用路径不可靠。
- 但 App Worker 端到端路径正常，Moonshine 能识别 30 段。

结论：仪器测试脚本本身需要改走 Worker 路径，不能用直接 `transcribePcmFile` 作为验收入口。

---

## 2. 端到端真机运行

### 2.1 权限问题

首次运行失败：

```text
MediaExtractor: Failed to instantiate extractor
```

根因：MIUI 卸载重装后 `READ_MEDIA_VIDEO` / `READ_MEDIA_VISUAL_USER_SELECTED` 被撤销，且 adb 无法直接 `pm grant`。用户手动在应用设置里授权后恢复。

### 2.2 成功运行

```text
SUMMARY audioMs=91904 totalMs=236563
decodeMs=194 loadMs=1780 recognizeMs=13520
alignMs=157891 rtfTotal=2.574 rtfMoonshine=0.147
cues=59 segments=30 failedChunks=0
```

证据目录：`deliverables/P1.4/k70-final-run/`

---

## 3. 词级路径真实表现

第一次开启词级路径后：

```text
wordSpeakerSplitDone words=233 cues=63
```

实际 DB 中出现 **24/63 个单词 cue**，例如：

```text
stuff
i
but
dinner
first
come
```

且说话人标签逐词跳变，屏幕体验会非常差。

已加兜底：

```kotlin
if (oneWordCues * 5 <= rebuilt.size) use word path else fallback
```

重跑结果：

```text
word speaker split rejected: oneWordCues=24/63
forced cue split applied counts={1=34, 0=25}
asr cues written=59
```

结论：**词级路径被安全拒绝，生产回退到 cue 级兜底**。这比输出 63 条碎片更合理。

---

## 4. UI

 MIUI 禁止 adb 注入点击，无法自动进入播放器截图。已捕获首页截图：

`deliverables/P1.4/k70-final-home.png`

需用户手动点击 re.mp4 卡片，确认屏幕字幕呈现：

- 首字母大写
- 标点
- 断句
- S1/S2 标签
- 极短 cue 1.5s 停留

---

## 5. 结论

- K70 端到端跑通：59 cues，Moonshine 30 segments，0 failed chunks。
- 直接仪器测试路径不可用（Moonshine 0 段），需改成 Worker 入口。
- 词级路径真实产生 24/63 单词碎片，已被兜底拒绝。
- 当前真机最终输出仍是 cue 级兜底：59 cues，speaker 34/25。
- UI 体感仍需用户手动点开 re.mp4 确认。
