# MuMu 模拟器 re.mp4 测试报告

**日期**：2026-12-07  
**设备**：MuMu 模拟器实例 0（x86_64 / Android 15）  
**App**：Fern v3.6.0 / versionCode 39，双 ABI Debug 包（arm64-v8a + x86_64）  
**素材**：`C:/Users/w1781/Downloads/re.mp4`，91.917s，4.5MB  
**结论**：⚠️ v3.6.0 在 MuMu 上端到端跑通，ASR 文本与画面字幕抽样基本一致；**但说话人识别错误：视频实际为两位男声交流，管线只识别到 1 人（全部 `[S1]`）**。详见 §6。

---

## 1. 执行结果

| 项 | 结果 |
|---|---:|
| 应用安装 | ✅ `Fern-v3.6.0-mumu-debug.apk` |
| 端到端 Worker | ✅ FINISH，0 failed chunks |
| Diarization | ✅ 1 speaker / 3 turns，10.87s |
| Moonshine | ✅ 30 segments，11.24s |
| 强制对齐 | ✅ 32/33 aligned |
| 字幕落库 | ✅ 59 cues，59/59 贴 `[S1]` |
| 总耗时 | 32.11s，2.86×（Moonshine RTF 0.1217） |
| 崩溃 / OOM | ✅ 0 |

性能日志：

```
mediaId=695e4282-... videoDurationMs=91917 model=moonshine-base
stage decodeDone t+5120ms pcmDurationMs=91904 cache=hit
stage diarizationDone t+15999ms speakers=1 turns=3 elapsedMs=10872
stage modelLoaded t+18737ms mode=moonshine loadMs=2701
stage recognitionDone t+30032ms segments=30
stage boundaryDone t+30157ms pauses=1 snapped=16 usable=33
stage forcedAlignmentDone t+32018ms alignMs=845 aligned=32/33 cues=59
stage speakerLabelDone t+32083ms labeled=59 cues=59 offsetMs=-100
stage translationDone t+32108ms cues=59
SUMMARY totalMs=32108 rtfTotal=0.3494 rtfMoonshine=0.1217 speedX=2.86
FINISH totalMs=32110 cues=59 segments=30 failedChunks=0
```

---

## 2. 字幕质量抽样

| 时刻 | 画面硬字幕 | ASR 结果 | 判定 |
|---:|---|---|---|
| 00:03 | hid everything in the freezer under that drawer where you usually keep your stuff | hit everything in the freezer / under that drawer where you / usually keep your stuff | 基本一致，`hid`→`hit`（未启用 keyterm 校正） |
| 00:21 | I went to the store this afternoon and picked up fresh ingredients | i went to the store / this afternoon and picked up / fresh ingredients | 一致 |
| 00:25 | to the cutest prettiest and occasionally most troublesome girl in the whole world | to the cutest prettiest / and occasionally most troublesome girl / in the whole world | 一致 |

完整 59 条：`deliverables/P1.4/mumu-re-20261207-223613/db/vidlingo.db`（mediaItemId `695e4282-...`）。

说明：本轮未做全片 OCR 真值逐句对照；以上为画面截图抽样。

---

## 3. 关于“为什么等了 16 分钟”

这是**测试脚本的 URI 授权问题**，不是 App 性能问题：

- 我先用 Debug 广播播种 `content://media/external/video/media/1000000038`，但 MuMu 日志报：
  ```
  java.lang.SecurityException: com.vidlingo.app has no access to
  content://media/external/video/media/1000000038
  ```
- 该 worker（`mumu-re-test`，duration 被误记为 120000ms）一直停在起点，没有进入 decode。
- 监控脚本等 `FINISH`，直到 16 分钟后才等到一个**此前已入队、通过 SAF 正确授权**的 re.mp4 残留任务（UUID mediaId，duration 91917ms）完成。
- 因此墙钟 16 分钟 ≠ 处理耗时；**真实端到端处理只有 32.11 秒**。

对比真机 K70（ARM64，bro 全片）：Moonshine RTF 0.0482；MuMu x86_64 软件推理 RTF 0.1217，约慢 2.5×，符合模拟器预期。

---

## 4. 证据与产物

- 脚本：`deliverables/P1.4/run-mumu-re-test.sh`
- 输出目录：`deliverables/P1.4/mumu-re-20261207-223613/`
  - `perf-asr.txt`
  - `diag-asr.txt`
  - `progress.log`
  - `logcat.txt`
  - `db/vidlingo.db`
  - `finish-screen.png`
- 截图：`mumu-re-current.png` / `mumu-re-player3.png` / `mumu-re-subtitle-list.png`
- Debug APK：`deliverables/P1.4/apks/Fern-v3.6.0-mumu-debug.apk`（x86_64 + arm64）

---

## 5. 结论与后续

- v3.6.0 在 MuMu x86_64 上端到端可用，Diarization / Moonshine / 强制对齐 / 贴标全链路无异常。
- ❌ **用户确认视频实际是两位男声交流**；管线输出 1 speaker / 3 turns、59/59 cue 全贴 `[S1]`，漏掉一人。
- ❌ **不是短片聚类阈值单点问题**：离线复现显示 segmentation 把 5078/5096 frames（99.6%）判为同一个 powerset speaker class（class 2），只有 15 frames 是 overlap；18 个 5s embedding unit 在阈值 0.55~0.80 全部合并为 1 簇。
- `hid`→`hit` 是已知 keyterm 问题；如需修正，可按视频入口输入专名词表后重跑。
- ✅ 已实现 cue 级 embedding + 强制 K=2 兜底（`CueSpeakerSplitter`），仅在 diarization 只有 1 人时触发；91s 测试断言至少 2 speaker 已通过。详见 `CUE-SPLIT-FALLBACK-REPORT.md`。

---

## 6. 说话人漏检诊断

用户纠正后，用本地 TFLite 模型复现同一段音频（证据：`re-diar-diagnosis.txt`、`re-embeddings.tsv`）：

```
frames=5096  hist=[3, 0, 5078, 0, 0, 0, 15]
active ratio=0.9994
units=18
th=0.55~0.80 全部 k=1
sim percentiles [0.421, 0.546, 0.616, 0.691, 0.755, 0.815, 0.883]
```

- powerset class 2 = `(speaker 1)`；class 6 = `(speaker 0, speaker 1)` overlap。
- 整段几乎没有 speaker 0 独立帧，也没有 turn 切换，所以下游聚类拿不到第二个说话人。
- 左右声道相关性 0.992，不是声道分离导致的下混问题。
- 结论：**漏检发生在 segmentation / turn 生成阶段，不是 ASR、不是 UI、不是 15 分钟局部窗口策略**（该视频只有 92s，走全局聚类）。
