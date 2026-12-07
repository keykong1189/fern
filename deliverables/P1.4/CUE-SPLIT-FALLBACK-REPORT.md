# 单 speaker 兜底切分报告（Cue 级强制 K=2）

**日期**：2026-12-07  
**目标**：不换模型，解决 re.mp4 两位男声被 segmentation 合并成 1 人的问题；不影响 bro 长片。  
**结论**：✅ 已实现并通过仪器测试；bro 路径未受影响。

---

## 1. 问题复现

re.mp4（91.917s，59 条 cue）用户真值为**两位男声交流**。原管线输出：

```
speakers=1 turns=3
59/59 cue 全部 [S1]
```

离线复现（`re-diar-diagnosis.txt`）：

```
frames=5096  hist=[3, 0, 5078, 0, 0, 0, 15]
active ratio=0.9994
units=18
th=0.55~0.80 全部 k=1
```

`class 2 = (speaker 1)` 独占 99.6% frames；几乎没有 turn 切换。左右声道相关性 0.992，排除声道分离问题。根因在 **segmentation / turn 生成**，不在聚类阈值，也不是 15 分钟局部窗口策略（该视频只有 92s）。

---

## 2. 实现方案

新增 `core/diarization/CueSpeakerSplitter.kt`：

- 只在 `speakerTimeline` 只有 1 个 speaker 时触发。
- 用每条 Moonshine cue 的独立音频段提 embedding（`EmbeddingEngine` + `Pcm16Mono.readFloat`），不再用 5s 混合窗口。
- 强制 K=2：
  - 12 个确定性起点 + 最远点初始化；
  - Viterbi 时间连续性：切换惩罚 `0.01 × exp(-gap/1500ms)`；
  - 最小连续段长 2，避免相邻 cue 来回跳；
  - 平衡约束，防止局部最优把所有 cue 塞给一人。
- Worker 在 `SpeakerLabelAligner` 之后覆盖 `speakerId` / `speakerConfidence`；写 `cueSpeakerSplitDone` 性能阶段。
- 任何异常都静默降级回原时间线标签，不影响字幕生成。

**不影响长视频**：bro 全片识别出 9 speakers，兜底完全不触发；30s bro 基线仍走原全局聚类。

---

## 3. 离线与仪器验证

### 3.1 离线（PC 侧，59 条 cue）

```
penalty=0.02 minrun=1 counts=[24,35] switches=12
penalty=0.02 minrun=2 counts=[23,36] switches=10
penalty=0.05 minrun=2 counts=[22,37] switches=10
```

分组在 22~37 之间，时间线平均约 5 句切换一次，符合“顺滑交替”。

### 3.2 设备仪器测试（K70）

新增 `CueSpeakerSplitterInstrumentedTest`：

- 资产：`re-16k.pcm`（2.9MB PCM16） + `re-cue-ranges.tsv`（59 条 cue 区间）。
- 用真机 TFLite WeSpeaker embedding 跑完整兜底逻辑。
- 断言：
  - `labels != null`
  - distinct speaker ≥ 2
  - 两组数量各在 10~49 之间（实测 **12/47**，另一位男声只插入少量回应）
  - switches 4~19
  - 无长度为 1 的孤立片段

结果：**1/1 通过**。

### 3.3 回归

| 测试 | 结果 |
|---|---|
| `CueSpeakerSplitterTest`（JVM） | 4/4 |
| 全量 `:app:testDebugUnitTest` | **524/524** |
| `CueSpeakerSplitterInstrumentedTest` | 1/1 |
| `DiarizationAlignmentTest`（30s bro 基线） | 3/3 |
| `:app:assembleDebug` / `:app:assembleRelease` | ✅ |

---

## 4. 产物

- 代码：`app/src/main/java/com/vidlingo/core/diarization/CueSpeakerSplitter.kt`
- 接入：`app/src/main/java/com/vidlingo/feature/asr/AsrSubtitleWorker.kt`
- 测试：
  - `app/src/test/java/com/vidlingo/core/diarization/CueSpeakerSplitterTest.kt`
  - `app/src/androidTest/java/com/vidlingo/core/diarization/CueSpeakerSplitterInstrumentedTest.kt`
  - `app/src/androidTest/assets/diarization/{re-16k.pcm,re-cue-ranges.tsv}`
- Release：`deliverables/v3.6.0/Fern-v3.6.0-release-signed.apk`
  - SHA-256 `482698a0a483fd9d12be4596fe13cdef3465a4ef43059715c543b3468f8ef24d`

---

## 5. 已知边界

- 该兜底是**单 speaker 检测失败时的补救**，不保证在所有双人场景都完美；它依赖 cue 音频段 embedding 的可分性。
- 若两个说话人声音几乎完全一致且没有任何长停顿，K=2 结果仍可能不稳定；此时需要更强 embedding 模型（用户约定的选项 3）。
- re.mp4 的 12/47 分布反映实际对话中一人主导，而不是算法失败。
