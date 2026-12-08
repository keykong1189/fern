# Fern v3.7.2 Release 报告

**日期**：2026-12-08
**版本**：versionCode=43 / versionName=3.7.2
**主题**：标点语法级清洗 + 短语防雷 + 严格去重（最后 1% 体验补丁）

---

## 1. 三项代码级优化（无文件内硬编码规则）

1. **标点语法级清洗**（`PunctuationNormalizer` + 复用 `FragileBoundaryDetector` 封闭虚词库）：
   - 标点切在虚词（介词/冠词/助动词/代词）前 → 删标点：`use? I`→`use I`
   - 虚词后逗号/句号/问号 → 删：`your? Question`→`your question`（句末合法问号保留）
   - 助动词缩写后逗号 → 删：`I don't, know`→`I don't know`
   - 句尾逗号/介词 → 删；合法疑问句 `you like?` 保留
2. **短语防雷**（`FragileBoundaryDetector`）：`part/let/kind/sort/half/couple/lot/plenty/back/front/instead` 加入封闭虚词库，这些词永不作句尾 → `Part of the whole`、`Don't let the bed` 完整。
3. **严格去重**（`CueDeduplicator`）：相邻 cue 词级前缀/后缀包含检测（`I didn't start | I didn`）；单条 cue 内自重复尾部折叠；末词允许 ASR 截断（`didn't`→`didn`）。

## 2. 验证

- 单测：**584/584**
- 真机 K70 双视频端到端（v3.7.2 Debug）：
  - demo.mp4（212s）61 行：`I don't, know when to use? I`→`I don't know when to use I`、`let's, look`→`let's look`、残留怪异标点 **0**
  - 100day.mp4（630s）152 行：`Part. Of`→`Part of`、`Don't let. The bed`→`Don't let the bed`、`Trying? To`→`Trying to`、残留怪异标点 **0**、去重 155→152
- 字幕 JSON：`deliverables/P1.4/v372-{demo,100day}-subtitles.json`

## 3. 产物

- `Fern-v3.7.2-release-signed.apk`：240 MB，SHA-256 `dd5930fa701c9681a30c336f26fbeebe0bc2018a45b7024a1ab970510dbfee19`
- 签名 `CN=Fern`（证书 SHA-256 `4307eae0…130435`，与历史一致）；arm64-v8a 单 ABI

## 4. 状态

- Release 已构建签名归档；待提交推送
