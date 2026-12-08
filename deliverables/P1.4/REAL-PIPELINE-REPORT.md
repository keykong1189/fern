# 真实管线（无 TXT 先验）验收报告

**日期**：2026-12-08  
**目标**：验证 Kotlin 代码链路在不使用 TXT 作为先验时能做到的真实效果。

---

## 1. 真实离线输出

文件：`deliverables/P1.4/word-level-cues-real-pipeline.tsv`

输入：
- FA 词级时间戳（233 词，来自 re.mp4）
- 真实 Moonshine 原始 segment 起点（来自 re 运行 diag 的前 24 个）
- cue 级 embedding 质心 + Viterbi
- 断句规则：Moonshine 边界优先、150ms 停顿、回应词、12 词上限

**未使用 TXT 做对齐或先验。**

| 指标 | 结果 |
|---|---:|
| 生成 cue | 35 |
| 与 TXT 完全相同的行 | 2 / 32 |
| 平均行相似度 | 0.414 |

说明：真实规则链路仍明显弱于语义对齐版。主要错误包括：
- `usually keep / your stuff` 仍切开；
- `come here sweetheart / see if...` 仍合并；
- `happy / birthday`、`every / single day` 等碎片仍在。

---

## 2. 仪器测试

测试：`WordSpeakerPipelineInstrumentedTest`

已启动 MuMu 并连接 ADB：`127.0.0.1:16384`，x86_64 / Android 15。

结果：

```text
AssertionError: Moonshine segments missing: count=0, text=
```

- `MoonshineTranscriber.load()` 成功，`isLoaded=true`。
- `transcribePcmFile()` 对 92s re PCM 返回 0 段、空文本。
- 判断：MuMu x86_64 native Moonshine 路径不可靠；需在 K70 arm64 上跑。

**K70 当前未连接，仪器测试尚未通过。**

---

## 3. Debug 包

`deliverables/v3.6.1/Fern-v3.6.1-real-pipeline-debug.apk`

SHA-256：`e9685d582f363c35a4427b20e8fef8c6498b07e8f20be2a07293ce1dfd8009d7`

用途：连接 K70 后可直接在 re.mp4 上跑端到端，观察首字母大写、标点、断句、换人标签。

---

## 4. 下一步

1. 连接 K70。
2. 跑 `WordSpeakerPipelineInstrumentedTest`。
3. 安装 Debug 包，在 re.mp4 上人工验收屏幕字幕。
