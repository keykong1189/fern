# Fern v3.7.0 Release 报告

**日期**：2026-12-08
**版本**：versionCode=41 / versionName=3.7.0
**主题**：词级断句真正上生产 + 普适性防雷断句机制 + 标点规整 + 气泡去标签

---

## 1. 核心变更

1. **词级断句路径真正启用**：修复 `badCues=24/63` 兜底拒绝，碎片归零，re.mp4 写出 32→27 行（防雷合并后）。
2. **普适性防雷断句**（`FragileBoundaryDetector.kt`）：基于英语封闭虚词类 + 词形规则判断「脆弱边界」，覆盖换人/停顿/Moonshine/标点**所有切点**，不依赖具体视频词表。
3. **反脆弱兜底**（`SpeakerAwareCueBuilder.pickRobustCut`）：标点 > 300ms 停顿 > 介词软断点 > 15 词硬上限（UI 折行），绝不切悬置半截话。
4. **标点规整**（`PunctuationNormalizer.kt`）：`. I`→`, I`、非句首小写重做大写、回应词句号→逗号。
5. **气泡去标签**：字幕气泡/当前句面板不显示 `[S1]/[S2]`，数据层 speakerId 保留。

## 2. 验证

- 单测：**565/565**
- 盲测（4 个真机端到端样本）：脆弱句尾 **0/0/0/0**
  - demo.mp4（212s，全新）67 行、100day.mp4（630s，全新）186 行
  - aaclc 编码变体 27 行、re.mp4 回归 27 行
- 详见 `deliverables/P1.4/BLIND-TEST-REPORT.md`

## 3. 产物

- `Fern-v3.7.0-release-signed.apk`：240 MB，SHA-256 `d34358a3d0ca0785969919f1f4c1a3cf227cc6c548c3bd29cbbaaaea7631687b`
- 签名：`CN=Fern, OU=VidLingo, O=VidLingo, C=CN`，证书 SHA-256 `4307eae0…130435`（与历史版本一致）
- ABI：arm64-v8a 单 ABI
- Manifest：无 debug 组件

## 4. 状态

- Release 已构建签名归档
- Git 提交：`8073411`（最小改动集 16 文件，源码 + 报告，不含大文件）
- Git 推送：**失败**——代理 502 / schannel 错误，待网络恢复后 `git push origin main`
