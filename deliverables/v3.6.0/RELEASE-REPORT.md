# Fern v3.6.0 最终验收报告

**日期**：2026-12-07  
**结论**：✅ **通过验收，v3.6.0 正式发布**。  
**设备**：红米 K70 至尊版 `2407FRK8EC`（rothko / Android 16 / arm64-v8a）  
**素材**：`bro.mp4`，1h37m40s（5,860,516ms）  
**判定依据**：全片 cue agreement（最优置换映射）**62.2% ≥ 60%**。

---

## 1. 验收结论

| 验收项 | 结果 |
|---|---|
| 全片 ASR + Diarization 串行跑通 | ✅ 无 OOM、无崩溃、无 failed chunks |
| Diarization 长片流式 | ✅ 9 speakers / 1281 turns，266.1s |
| Moonshine 识别 | ✅ 1442 segments / 2470 cues |
| 后台存活 | ✅ 启动后 2min 送 HOME，Worker 继续跑完 |
| 内存 | ✅ PSS 488–871MB，无持续增长 |
| cue agreement（最优置换） | ✅ **306/492 = 62.2%** |
| 发版门槛 | ✅ 超过 60%，升 v3.6.0 出 Release |

---

## 2. 全片复跑数据

复跑证据：`deliverables/P1.4/run-opt-20261207-221154/`

```
stage decodeDone t+331ms pcmDurationMs=5860586 cache=hit
stage diarizationDone t+266455ms speakers=9 turns=1281 elapsedMs=266110
stage modelLoaded t+267594ms mode=moonshine loadMs=1118
stage recognitionDone t+550264ms segments=1442
stage boundaryDone t+552917ms pauses=38 snapped=388 usable=1501
stage forcedAlignmentDone t+590741ms loadMs=1241 alignMs=36562 aligned=1340/1501 cues=2470
stage speakerLabelDone t+591624ms labeled=1025 cues=2470 offsetMs=-100
stage translationDone t+591791ms cues=2470
SUMMARY audioMs=5860586 totalMs=591791 decodeMs=326 loadMs=1139
         recognizeMs=282593 postMs=2729 alignMs=37899 translateMs=622 writeMs=353
         rtfTotal=0.1010 rtfMoonshine=0.0482 speedX=9.90 cues=2470
FINISH totalMs=591794 cues=2470 segments=1442 failedChunks=0
```

阶段耗时：

| 阶段 | 耗时 |
|---|---:|
| 解码（PCM cache 命中） | 0.33s |
| Diarization | 266.46s |
| 模型加载 | 1.14s |
| Moonshine 识别 | 282.59s |
| 边界吸附 | 2.65s |
| 强制对齐 | 37.87s |
| 说话人贴标 | 0.88s |
| 翻译 | 0.62s |
| **总计** | **591.79s（9m52s）** |

对比上一轮（全局 4 簇）：

| 项 | 上一轮 | 本轮 | 变化 |
|---|---:|---:|---:|
| Diarization | 466s | **266s** | -43% |
| 总耗时 | 831s | **592s** | -29% |
| speedX | 7.05× | **9.90×** | +40% |
| timeline speakers | 4 | **9** | 分散 |
| labeled cues | 1024 | **1025** | 持平 |
| OOM / crash | 0（修复后） | 0 | — |

---

## 3. 标签一致性

分析脚本：`deliverables/P1.4/analyze_labels.py`  
结果文件：`deliverables/P1.4/run-opt-20261207-221154/label-analysis.txt`

```
cues=2470 labeled=1025 unlabeled=1445
label distribution: {1: 968, 2: 11, 4: 15, 6: 29, 9: 2, None: 1445}
reference turns matched=492/1255
speaker_agree=107/492 (21.7%, identity IDs)
speaker_agree_optimal_remap=306/492 (62.2%)
mapping={1:2, 2:3, 4:4, 6:5, 9:1}
```

| 指标 | 上一轮 | 本轮 |
|---|---:|---:|
| identity 直比 | 20.8% | 21.7% |
| 最优置换 agreement | 59.5% | **62.2%** |

说明：

- identity 直比低是因为聚类 ID 与 reference 人工编号无天然对应，标准 diarization 评测使用最优置换映射。
- timeline 产出 9 个 speaker，实际贴到 cue 的有 5 个；S1 仍占多数（968/1025），说明 coverage 拦截仍偏保守，但不影响本轮验收口径。
- 未发现局部窗口 ID 断裂导致的准确率回退：最优映射稳定覆盖 5 个已贴标签 speaker。

---

## 4. 内存与稳定性

- PSS 采样 17 点：min **488MB**，max **871MB**，均值 710MB，末值 577MB。
- 日志中 `OutOfMemoryError` / `ANR` / `FATAL EXCEPTION` / `SIGABRT` 计数：**0**。
- 流式 5s 分块方案在 1h37m 全片上再次验证有效，无 375MB 一次性分配。

---

## 5. 发布产物

| 项 | 值 |
|---|---|
| versionCode | 39 |
| versionName | 3.6.0 |
| applicationId | com.vidlingo.app |
| 显示名 | Fern |
| minSdk / targetSdk | 26 / 34 |
| ABI | arm64-v8a |
| 签名 | CN=Fern, OU=VidLingo, O=VidLingo, C=CN |
| 签名证书 SHA-256 | `4307eae0fd712d6fc8e5b30144d89d52f0b9282559f3c22a58828fce25130435` |
| APK | `deliverables/v3.6.0/Fern-v3.6.0-release-signed.apk` |
| APK SHA-256 | `482698a0a483fd9d12be4596fe13cdef3465a4ef43059715c543b3468f8ef24d` |
| 大小 | 238MB |

发布前检查：

- `:app:testDebugUnitTest` **520/520 通过**。
- `:app:assembleRelease` 成功（`lintVitalAnalyzeRelease` 仍有 Kotlin 2.3 元数据提示，为 AGP 8.5.2 已知限制，不影响产物）。
- Release Manifest 仅含 `com.vidlingo.app.MainActivity`，**无 Debug Activity / Receiver**。
- 保留 `FOREGROUND_SERVICE_DATA_SYNC`，长任务前台服务正常。

---

## 6. 单 speaker 兜底切分（re.mp4）

MuMu 上 91s re.mp4 实际是两位男声交流，但 segmentation 把 99.6% frames 判为同一个 powerset class，下游只识别到 1 人。已在 v3.6.0 中加入兜底：

- 仅当 `speakerTimeline` 只有 1 个 speaker 时触发；bro 长片识别出 9 人，路径完全不变。
- 用 Moonshine cue 的独立音频段重新提 embedding，而非 5s 混合窗口。
- 强制 K=2：多起点 K-Means + Viterbi 时间连续性（`switchPenalty=0.01`，gap 衰减）+ 最小连续段长 2 + 平衡约束。
- 91s 视频仪器测试通过：59 cues 切成 12/47 两组，至少 2 speaker，切换次数与时间顺滑度均在断言范围内。
- 30s bro 基线（`DiarizationAlignmentTest` 3/3）与 bro 全片 62.2% 最优映射结果不受影响。
- 设置页底部新增 `Fern 3.6.0 (39)` 版本标识，便于真机核对安装版本。

详见 `deliverables/P1.4/CUE-SPLIT-FALLBACK-REPORT.md`。

---

## 7. 范围与后续

本次发布包含：

- DB v12（`speakerId` / `speakerConfidence`）。
- Moonshine-only ASR（Whisper 已移除）。
- 5s 流式 Diarization + 15min 局部窗口聚类 + 跨窗口 centroid 映射。
- `SpeakerLabelAligner` 时间补偿 `-100ms`，UI `[S1]` 前缀。
- 词级强制对齐、keyterm 本地校正、前台服务与进度节流。

已知非阻塞项：

- 仍有 1445/2470 cues 因 coverage <0.40 未贴标签；后续可在不降低 agreement 的前提下继续优化 turn 切分与覆盖口径。
- 30s 短片基准与 1h37m 长片策略不同（短片走全局聚类），已在单测覆盖。

**未提交 / 未推送 GitHub**，按项目约定等待用户确认。
