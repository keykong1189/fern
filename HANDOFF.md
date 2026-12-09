# 项目交接说明（2026-12-07 12:31）

> **⚠️ 已过时**：本文版本停在 v3.5.9-hotfix6。**新任务窗口请先读 `deliverables/HANDOFF-P1-COMPLETE.md`**
> （2026-12-08，v3.7.2 已发版推送）。本文仅保留作 12-07 当时的历史快照。

> 用途：新对话窗口接续用。本文自包含，无需翻历史记录。
> 指令原则：**等用户明确下令再动手**，不要自作主张开始 P0 或改代码。

---

## 1. 项目基本盘

| 项 | 值 |
|---|---|
| 工程根目录 | `T:/workbuddy/2026-11-26-20-01-39/` |
| App 模块 | `app/`（Compose 原生，Kotlin，Hilt + Room + WorkManager） |
| 当前版本 | `versionCode=38` / `versionName=3.5.9-hotfix6` |
| 最新交付 APK | `deliverables/v3.5.9-hotfix6/Fern-v3.5.9-hotfix6-release.apk`（211M，签名 CN=Fern 已验证） |
| ASR 引擎 | Moonshine base-en（AAR `moonshine-voice`），词级 FA 用 sherpa-onnx static AAR |

### 构建环境（必读，否则一律失败）

```bash
cd "T:/workbuddy/2026-11-26-20-01-39"
JAVA_HOME="/c/dev-tools/jdk/jdk17.0.21_0" ./gradlew :app:assembleRelease --no-daemon
JAVA_HOME="/c/dev-tools/jdk/jdk17.0.21_0" ./gradlew :app:testDebugUnitTest --tests "..." --no-daemon
```

- `JAVA_HOME` 必须显式给（来自 `local.properties` 的 `org.gradle.java.home`）。
- **禁止用全局 `testDebugUnitTest`**：asr-lab / mt-lab 引用的 `sherpa-onnx-v1.13.4.aar` 已被清理，会拖垮整个构建。只跑 `:app:` 前缀任务。

---

## 2. 已完成的事（不要重做）

- ASR 通用化参数扫描、MuMu / 真机验证、PCM 缓存、词级时间戳（sherpa FA）。
- 两个视频的 WER / 边界 F1 benchmark，第二视频 OCR 近似真值。
- 后台通知、进度节流、R8 混淆 JNI `NoSuchFieldError` 修复、HE-AAC 采样率变化修复。
- keyterm 校正（`hid` 不再被识别成 `hit`）、+100ms 时间轴平移、长视频进度卡 10% 修复。
- 词形归一化修复（hotfix6）：缩写展开 / 双写辅音 / 不规则词 / 多候选查表，完全查不到 9.6%→0%，中文释义 49.7%→57.3%。
- 断句攻坚结论：Moonshine base-en 无标点 segment，56.2% 是固有上限；规则切句、标点模型均实测否决。

---

## 3. ⚠️ 方向变更：旧 Diarization 方案已作废

**用户明确指示："不参考之前的 Diarization 设计。"**

- 作废文档：`deliverables/independent-diarization-module-proposal.md`（含 sherpa-onnx 栈、`num_clusters=6`、探测 60s、包体 +41.8MB 等内容）。**不要基于它继续。**
- 作废记忆：记忆文件里"独立 Diarization 模块方案（12:22 起）"那一节的结论全部不再适用。
- 用户的新架构：**Diarization 在 Moonshine 之前跑**，先切出"谁在什么时候说话"，再把带标签的音频段**分别**送 Moonshine 转写，最后合并。

---

## 4. 当前唯一有效的新方案

**文档**：`deliverables/pre-asr-diarization-proposal.md`（2026-12-07 生成，全新设计）

### 4.1 调研结论（已验证事实）

1. **GitHub 仓库 `litert-community/Speaker-Diarization-LiteRT` 是 404**，真身在 Hugging Face，且是**模型仓库不是代码仓库**。没有现成 Android demo 可拷，`Fbank.kt` + 滑窗 + 聚类 + 拼接全要自己写。
2. **依赖冲突真实存在**：Moonshine AAR 内含 `libonnxruntime.so`（26MB），而 HF 原版方案要求 `onnxruntime-android:1.24.3`，同名 `.so` 会冲突。当年就是为躲这个才换静态链接 AAR。
   - 建议解法：segmentation 也用 TFLite（`soniqo/Pyannote-Segmentation-LiteRT` 的 6.93MB streaming 版），统一 LiteRT，冲突从根上消失。代价是 500ms 重叠拼接。
3. **本地已有模型**：`models/diarization/sherpa-onnx-pyannote-segmentation-3-0/model.onnx`（5,992,913 字节，疑似同源但输入名/shape 需验证）；**HF 官方 `wespeaker_emb_fp16.tflite`（13.4MB）本地没有**，需要下载。
4. **Bash 里 curl 不通外网**（代理配置异常，所有 https 返回 000）。抓取资料用 WebFetch / WebSearch；下载模型可能需要用户协助或换渠道。
5. **Moonshine 接口 Already supports 段级识别**：`MoonshineTranscriber.transcribePcmFile(startMs, durationMs, ...)`，默认窗口 60s / overlap 1s。所以"按段送"无需改底层。

### 4.2 核心技术参数（实现时按此对齐）

- Segmentation：`pyannote_seg30.onnx`，输入 `[1,1,160000]` float32（10s@16k，[-1,1]），输出 `[1,589,7]` powerset log-probs，类 `{∅, s1, s2, s3, s1s2, s1s3, s2s3}`，约 17ms/帧。
- Embedding：`wespeaker_emb_fp16.tflite`，输入 `[1,500,80]` kaldi fbank（25ms/10ms hamming/80 bins/dither=0，**波形×2¹⁵**，CMN），短语音 tile-pad 到 80240 samples；输出 `[1,256]`，L2 归一化；cosine 距离 centroid linkage，阈值 **0.7046**。
- 性能参照（README 实测，非本地）：Pixel 8a GPU 1.2ms/窗；Galaxy S26 骁龙 8 Elite NPU 1.99ms / GPU 6.05ms。**均只含 embedding 单窗，不含全链路**。

### 4.3 三种串联策略（POC 后二选一）

| 策略 | 做法 | 风险 |
|---|---|---|
| A 严格按 turn 送 | 每个 diarization turn 单独调用 Moonshine | 短段（1–2s）质量可能崩、调用次数暴增 |
| B 合并同一说话人后送 | 拼接相邻 turn，补静音 | 时间轴映射、标签纯度 |
| C 只贴标签不切句 | 音频整段送 Moonshine，事后对齐说话人 | **解决不了断句问题** |

### 4.4 用户已知未拍板的三件事

1. POC 用严格 HF 原版（onnxruntime + LiteRT 混用）还是 soniqo streaming TFLite（统一 LiteRT）？— 我倾向后者。
2. 短段质量若明显下降，接受损失换断句，还是退回策略 C？
3. 是否立即开始 P0？

---

## 5. 下一步（等指令再执行）

**P0 最小闭环**：独立 Android 测试工程（绕开依赖冲突，不碰主 App），一个 Activity，内置 bro 30 秒密集对白 PCM，输出 `[startMs, endMs, speakerId]` 时间线 + 加载/推理耗时。

- 素材：`deliverables/v3.5.7-hotfix/moonshine-verify/bro-16k.pcm`（179MB，5860 秒，需截取 30s）
- 成功判据：speaker 数合理、帧非空占比合理、存在切换点、全链路耗时可接受
- 工作量：P0 约 2–3 天，P1–P3 合计约 8–13 天

---

## 6. 素材与文件索引

| 内容 | 路径 |
|---|---|
| 新方案（有效） | `deliverables/pre-asr-diarization-proposal.md` |
| 旧方案（作废） | `deliverables/independent-diarization-module-proposal.md` |
| bro 全片 PCM | `deliverables/v3.5.7-hotfix/moonshine-verify/bro-16k.pcm` |
| 本地 pyannote ONNX | `models/diarization/sherpa-onnx-pyannote-segmentation-3-0/model.onnx` |
| Moonshine 转写器 | `app/src/main/java/com/vidlingo/core/asr/MoonshineTranscriber.kt` |
| 工作区临时文件 | `T:/workbuddy/spaces/2026_12_06_14-02-49/.tmp/` |
| 项目记忆 | `T:/workbuddy/spaces/2026_12_06_14-02-49/.workbuddy/memory/2026-12-07.md` |
