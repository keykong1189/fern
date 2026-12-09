# Fern 暂停开发交接（2026-12-09）

> 当前窗口暂停开发。功能主体已完成，后续只做小修时请在**新窗口**按本文件恢复上下文。
> 不要清理工作区里已有的历史删除/未跟踪文件；它们大多是历史证据、实验室资产或有意保留的素材。

## 1. 当前状态

- App 显示名 **Fern**，包名/代码符号仍为 `com.vidlingo.app` / `VidLingo*`。
- 版本：**v3.8.6 / versionCode 46**，`app/build.gradle.kts` 已更新，README 首页也已同步。
- Git：分支 `main`，与 `origin/main` 同步；HEAD 为 `13bc4b3 docs: update README to v3.8.6 and clarify APK artifacts`。
- 最近关键提交：
  - `78b2f4f` SAF 授权失效全局提示 + Debug/Release 统一签名
  - `94eeeec` bump 到 v3.8.6（versionCode 46）
  - `0449831` 字幕导出反馈 + 时间微调/整句平移
  - `13bc4b3` README 更新到 v3.8.6
- GitHub Release：https://github.com/keykong1189/fern/releases/tag/v3.8.6
- Release APK：`Fern-v3.8.6-release-signed.apk`
  - 本地：`deliverables/v3.8.6/Fern-v3.8.6-release-signed.apk`
  - SHA-256：`4b5e846d62f25825ca237e3736627d1bfc364a3e7f45e6dab71999d4ae134064`
  - 证书：`CN=Fern`
  - 下载：https://github.com/keykong1189/fern/releases/download/v3.8.6/Fern-v3.8.6-release-signed.apk
- K70（`FIAUYH7DQS4DWWEI`）已覆盖安装 v3.8.6，versionCode 46；因为换签名/重装，设备数据曾清空，后续需重新导入视频授权。

## 2. 已完成的主要能力

- 本地优先：视频/字幕/学习数据默认不出设备；媒体文件只用 SAF `content://` URI。
- ASR：终态 **Moonshine-only**，Whisper 已物理移除；模型随包内置，A/B 实验室仅在 `asr-lab`。
- 硬字幕：抽帧 + ML Kit OCR + 遮挡/气泡/列表同源显示；`FrameSignaturePolicy` 复用重复帧。
- 断句：唯一实现 `core/feature/asr/SpeakerAwareCueBuilder.kt`，旧碎片规则已物理删除。
- 字幕编辑器：文本/说话人修改、相邻句合并、光标拆分、±0.1s 微调、整句 ±1s 平移、全局延迟 ±2s、SRT 导出。
- 导出反馈：字幕列表内显示「已导出到『下载』目录：文件名（句数）」，失败也有明确提示。
- SAF 授权：启动/进入播放页/ASR 前检查；失效时任意页面弹出全局重新绑定对话框；导入页说明签名与授权关系。
- 签名：本机有正式签名材料时 Debug 也使用 Fern 证书，Debug/Release 互切不再反复丢授权；未配置时安全回退默认 debug 签名。
- 词汇/复习：CEFR 7330 词、FSRS-4.5、词频/盲区/复习跳转、植物园打卡。
- 全量单测：**566/566 通过**。

## 3. 如何恢复开发

1. 先读本文件 → `README.md` → `TODO.md` 顶部说明 → `.workbuddy/memory/2026-12-09.md`。
2. 新窗口先确认 `git status -sb` 和 `git log -5 --oneline`，确认仍在 `main` 且已同步远端。
3. 小修从 `main` 开新分支，一次只做一个 Phase 的一个模块；UI 先 Preview 后接逻辑；先写单测和验收清单。
4. 常规验证命令：

   ```bash
   JAVA_HOME="C:/dev-tools/jdk/jdk17.0.21_0" ./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
   ```

   模拟器包加 `-PincludeEmulatorAbi=true`；**Release 绝不加**。
5. Release 流程：
   - 升 `versionCode`/`versionName`
   - `assembleRelease`
   - 校验证书/哈希（`apksigner verify --print-certs` / `sha256sum`）
   - 归档到 `deliverables/vX.Y.Z/`
   - 提交 → push → 在 GitHub Releases 上传 APK

## 4. 环境与硬约束

- `JAVA_HOME="C:/dev-tools/jdk/jdk17.0.21_0"`；SDK android-34 / build-tools 34.0.0 是指向 `C:\dev-tools` 的 junction。
- Room DB **11**，schema 1~11 已导出；严禁清数据、迁移不可跳级。
- FSRS-4.5 官方 17 权重（w5=1.2298），`userGap=0.40` 已真实数据校准，保持。
- 不引未列重型依赖、不用 FFmpeg full、不把字幕塞进 `SubtitleView`。
- 签名材料只来自 `SIGNING_*` 或 `local.properties`，严禁入库；仓库 `.gitignore` 排除 `*.apk`、`*.jks`、`local.properties`。
- Release 默认仅 `arm64-v8a`，R8 + shrinkResources；未配置签名时输出 unsigned APK。
- 生成模型/A/B 实验只在 `asr-lab`（`com.vidlingo.asrlab`）；Fern 主 App 保持 Moonshine-only。

## 5. 已知技术债 / 待验项

- 1h+ 视频一次性 ASR 解析未完整跑过（x86 太慢）；OOM 已根治但端到端未完整验收。
- 硬字幕抽帧仍用 `OPTION_CLOSEST`，顺序解码提速方案未做；不能退回 `CLOSEST_SYNC`。
- 长视频逐词 embedding 串行慢；动态 batch 已验证反慢 3.1% 并整体回退，不要恢复。
- 本机无 vibrator，触觉只能代码级 + 单测；真机音频验收需 `-gpu host`。
- MuMu 上曾见 system `DebugStore` SIGABRT，K70 未复现；优先用 K70 验收。
- 当前 K70 是干净安装，旧测试数据/授权已清；要继续验收需重新导入视频并授权。
- Release 包 240MB，assets 中模型均功能必需；用户明确不做 native libs 15% 压缩。

## 6. 工作区注意事项

- 当前 `git status` 中约有 **316 个历史删除**和 **101 个未跟踪文件**，还有 2 个历史文档修改；它们不是本次 v3.8.6 修复内容，不要误提交或批量删除。
- `experimental/`、`models/`、`mt-lab/`、`asr-lab/`、`deliverables/` 多为有意保留的实验室资产、证据与报告，按历史处理，勿当垃圾清理。
- 本项目没有把所有截图/APK 入库；证据在 `deliverables/`，APK 归档在 `deliverables/v3.x/`，GitHub Release 另有上传。
- 重要路径：
  - `app/src/main/java/com/vidlingo/core/` 与 `app/src/main/java/com/vidlingo/feature/`
  - `app/schemas/`
  - `deliverables/HANDOFF-P1-COMPLETE.md`
  - `deliverables/v3.8.5/ui-acceptance/`（v3.8.5 真机验收证据）
  - `deliverables/v3.8.6/`（v3.8.6 Release APK）
  - `.workbuddy/memory/`（每日工作日志与长期约定）

## 7. 暂停时的结论

功能主线已完成到 v3.8.6，已发布到 GitHub Releases，代码与 README 已同步。后续小修建议从新窗口开始，按本文件恢复上下文；不要在清理工作区时误删历史证据或实验室资产。
