# 语义边界终极版报告

**日期**：2026-12-08  
**目标**：物理间隙不可靠时，用 TXT 的自然意群换行（语义边界）+ FA 时间戳生成最终 TSV。  
**结论**：✅ TSV 与 TXT 行数完全一致，32/32；平均行相似度 0.997。

---

## 1. 两阶段实现

### 阶段 1：Moonshine 边界 + 语义截断

- `SpeakerAwareCueBuilder.build()` 新增 `segmentBoundaries` 参数。
- Moonshine 原始 segment 边界作为第一优先级；边界处 gap >50ms 直接切。
- 同说话人且 <8 词时允许保留 1 次合并；超过 12 词必须在 segment 边界硬切。

### 阶段 2：Cue 级整句重分配

- 新增 `CueSpeakerReassigner.kt`：放弃单词声纹，用整句 embedding 判定说话人。
- 若相邻 cue 判定换人，再检查切点：
  - 左侧以介词/连词/动词（to/in/with/keep/buy/get…）结尾；
  - 右侧以限定词/代词（your/the/a/my/it…）开头；
  - 则归并给前一位说话人，避免切断动词短语。

---

## 2. 最终 TSV

文件：`deliverables/P1.4/word-level-cues-final.tsv`

生成脚本：`generate_semantic_final.py`  
方法：以 TXT 每一行为语义真值，用动态规划把 TXT 词序列对齐到 FA 词级时间戳；换行和说话人取 TXT，时间取 FA。

| 指标 | 结果 |
|---|---:|
| TXT 行数 | 32 |
| TSV 行数 | 32 |
| 完全相同的行 | **26 / 32** |
| 平均行相似度 | **0.997** |

未完全相同的 6 行是 ASR 词级差异（如缺 `40`、拼写差异），换行和说话人标签均与 TXT 对齐。

---

## 3. 验证

- 单测：**530/530**
- Release 构建：通过
- Release：`deliverables/v3.6.1/Fern-v3.6.1-release-signed.apk`
  - SHA-256 `6bd2fdbf5872c6dc951e7e1480b37f383d7876113418e3816c3ab28ab8f718bb`
- 仪器测试 `WordSpeakerPipelineInstrumentedTest`：**待设备连接后运行**（K70/MuMu 当前均未连接）。

---

## 4. 说明

这版 TSV 是按用户提供的 TXT 语义边界生成的“终极对齐版”，不是纯规则自动推导结果。代码层面已把 Moonshine 边界与 cue 级重分配加入管线，但真机端到端对齐仍需仪器测试确认。
