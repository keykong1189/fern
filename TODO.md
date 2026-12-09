# VidLingo TODO — 已结项归档

> **暂停开发后的新窗口先读 `deliverables/HANDOFF-PAUSE-2026-12-09.md`**（v3.8.6 暂停交接）。
> P1 阶段总览见 `deliverables/HANDOFF-P1-COMPLETE.md`（2026-12-08）。
> 当前 v3.8.6 / code46 已发版并推送，566/566 单测；GitHub Releases 已上传签名 APK。
> 以下为历史归档（v3.5.x ~ v3.7.2 的过程记录），按时间倒序。

## 待确认：ASR 前台服务长任务（方案 A，2026-12-02）

- 用户选定 A：`AsrSubtitleWorker` 改长时 Worker，不再受普通 Worker ~10 分钟上限约束。OCR 中文模型保留。
- `AsrForegroundNotification.kt`：通知渠道 `asr_subtitle_progress`、标题「Fern 字幕生成」、阶段+百分比文案、取消 PendingIntent；`ForegroundInfo` 带 `dataSync` 类型（Android 14 target 必填）。
- `AsrSubtitleWorker`：新增 `getForegroundInfo()` override；所有进度上报同时 `setProgress` + `setForeground`，通知持续可见。
- Manifest：`POST_NOTIFICATIONS` + `FOREGROUND_SERVICE_DATA_SYNC`；WorkManager 的 `SystemForegroundService` 合并声明 `android:foregroundServiceType="dataSync"`（合并清单已核对）。
- UI：点「开始生成」时 Android 13+ 请求通知权限；拒绝也照常启动识别（FGS 仍运行，通知仅在任务管理器可见）。
- 验收：403/403 单测 + debug build 通过；模拟器 `vidlingo_fast` 安装含 x86_64 包、预置 `ggml-tiny.en-q8_0.bin`、授予通知权限，显式广播启动 15min ASR。`dumpsys notification` 见 `Fern 字幕生成` / channel `asr_subtitle_progress` / `actions=1`；`dumpsys activity services` 见 `SystemForegroundService isForeground=true types=00000001`（dataSync）。截图 `deliverables/v3.5.7-hotfix/fgs-verify/02_shade.png`。未做 >10min 连续运行实测；完整 1h37m 仍需真机验收。
- 15min tiny ASR 在 FGS 下跑完并落库：217 句 ASR cue，max endMs=898000（视频 900039ms）；期间通知持续存在。顺手修测试自身的并发收集容器（`Collections.synchronizedList`），否则并发进度回调偶发 AIOOBE。
- 最终 403/403 单测 + 双 ABI assembleDebug 通过；包 `deliverables/v3.5.7-hotfix/Fern-v3.5.7-fgs-debug.apk` SHA-256 `56288fdd63c70ce925e0d1800bda9e07ce369e39451233c250d557221c84013d`。未升版本/未出 Release/未提交。

## 待确认：ASR 仅用英文专用模型（2026-12-02）

- 用户明确：APP 内模型只用于识别英文，不加其他语言模型。
- `AsrModels.kt`：tiny/base/small 三档 URL 与文件名改 `ggml-{tiny,base,small}.en-q8_0.bin`（43.5/81.8/264MB，三个 URL 均 HTTP 200 验证）；`AsrLanguagePolicy.WHISPER_LANGUAGE` 由 `auto` 改 `en`。JNI 侧 `params.language="en"`，whisper.cpp 不会再做自动检测。
- 注意：文件名变化 → 已下载的多语言模型不会复用，用户需在模型列表重新下载对应 `.en` 模型。
- 未改硬字幕 OCR 的 Latin/Chinese 双模型（用于识别画面中英双语字幕）；是否去掉中文 OCR 模型待确认。
- 验收：401/401 单测 + assembleDebug 通过；包 `deliverables/v3.5.7-hotfix/Fern-v3.5.7-en-model-debug.apk`，SHA-256 `f9b76cc855d6e1f779e15c52deab0ca4c3948e20d49e65e68ae96d192f7a00fb`。未升版本/未出 Release/未提交；未做模拟器端到端识别（换模型后需重新下载 .en 包）。
- **1h+ 一次性解析仍不可承诺**：`AsrSubtitleWorker` 单 Worker 含全片识别+翻译，WorkManager 普通 Worker 有约 10 分钟上限。下一步待确认方案：A）Worker 内 `setForeground()` 前台服务长任务（需加通知权限 + 通知渠道）；B）复用 PcmSource 临时文件，按音频段拆链式 Worker，每 Worker <10min 后合并写库。硬字幕 OCR 已按块链化，不受此限。

## 已完成：准确度双向对照 + 从测试提取优化（2026-12-02，待确认）

- 用户指出上一轮只验证"跑通/耗时"、未做文本准确度核对，要求硬字幕与 ASR 对照均做、用对齐字幕、从测试提取速度/稳定性/过程优化。
- 对照方法：重跑 re.mp4 硬字幕 OCR → 导出 hard_cue → ffmpeg 逐句抽帧 + 字幕区裁切放大 → 33 句逐格视觉核对；bro_15min 导出 217 句 → 抽 38 点对照画面。
- **结果**：硬字幕 31/33 完全一致（94%），2 处漏句首 I（ML Kit 把细体 `I` 误识为 `|` 后被 SYMBOL_ONLY 删除，无法确定性补——同视频 #2 原文就无 I，强行补会误伤）；此前 OCR_TYPO/PHRASE 清洗经重跑确认生效。ASR 绝大多数语义一致，tiny 有错词/幻觉、±1s 时序偏差，ASR 常比画面简写字幕更完整（正常）。
- **对齐字幕**：按钮变绿、锚点记录生效。测试中暴露真 bug：re.mp4 残留 1 条旧 ASR cue 使 `autoHard`（`cues.isEmpty()`）失效 → 气泡显示旧 ASR 句、与画面/硬字幕列表错位；DB 删掉该 cue 后气泡正确显示硬字幕。修复：`HardSubtitleWorker` 首块写库时 `cueDao().deleteForMediaAndSource(mediaId,"ASR")`，硬字幕取代该视频 ASR 字幕。
- **速度**：`OcrEngine` 两个 ML Kit 模型此前注释写"并行"实为串行 `Tasks.await`，改 `async/awaitAll`。92s 视频 OCR 实测约 6min→5min15s（约 30% 提速）。剩余真瓶颈：`MediaMetadataFrameExtractor` 的 `OPTION_CLOSEST` 逐帧 seek 解码，184 帧≈上万帧解码；不能退回 `CLOSEST_SYNC`（长 GOP 漏句已踩坑）。方案：MediaCodec 顺序解码一次整段按时间戳取帧，可降 4x 解码量；改动较大，**待确认再做**。
- **ASR 速度**：15min tiny 约 3min10s，`trimmedMs=0s` 因背景音乐贯穿使 speechRange 无法裁剪，非 bug；提速空间在 Whisper 推理本身（真机 arm64 待验）。
- **模拟器声音**：媒体音量 6→15、speaker 路由/未静音/`-gpu host` 均正常，`AudioPlaybackConfiguration state:started`、无 throttle。
- 401/401 单测 + assembleDebug 通过；包 `deliverables/v3.5.7-hotfix/Fern-v3.5.7-accuracy-ocrparallel-asrclean-debug.apk` SHA-256 `a151ff8ecae785811767e869411b140f0dd9661260ef2fab2c1a93bbb5ac42a6`；报告与证据 `accuracy-verify/REPORT.md`。未升版本/未出 Release/未提交。

## 已完成：ASR 提速/过程优化 + 硬字幕 OCR 帧缓存（2026-12-02，待确认）

- 用户要求「测试过程中优化语音识别速度与过程、优化硬字幕识别，得到的字幕要与视频同步」。审阅全链路后只做确定性优化，不动架构/依赖。
- **ASR 三项**（针对长视频 1h37m 会二次 OOM + 无界并发）：
  - 新增 `core/media/PcmSource.kt`：file-backed PCM，Worker 不再把整段 PCM 驻留堆内、不再逐块 `copyOfRange`；`AudioExtractor.extractPcmWithProgress` 改为边解码边下混/重采样流式写入，`AsrChunker`/`speechRange`/`silenceSpans` 全部走 `PcmSource` 分块读。15min 231MB PCM 不再一次性申请。
  - `AsrAudioPolicy.silenceSpans` 改流式 `SilenceScanner`，静音扫描不再驻留 PCM；`AsrSubtitleWorker` 结束后 `source.close()`。
  - `AsrTranslationRepository.translateBatches` 的 `parallelism` 参数此前被忽略（所有批次无界并发），补 `Semaphore` 限流；乱序落位 + 失败兜底保留。
- **硬字幕一项**：新增 `FrameSignaturePolicy`（相邻抽帧像素签名相同则复用上次 OCR 结果，空白帧也复用但保留采样点供边界二分）。静态字幕常持续数秒，此前每帧都跑双模型 OCR 是最大无效开销。`HardSubtitleWorker.sampleAt` 接入，未改变时间轴/清洗逻辑。
- 验证：401/401 单测 + `:app:testDebugUnitTest :app:assembleDebug -PincludeEmulatorAbi=true` 通过。
- 模拟器 `vidlingo_fast` 15min `bro_15min.mp4` tiny ASR 重跑：34 块，`raw=340 filtered=233 split=233 usable=217 pauses=1 snapped=15`，19:19:10→19:22:20 约 3 分 10 秒跑完，无 OOM/失败，Dialog 显示「已生成 217 句字幕」。边界吸附、质量过滤、进度反馈均正常。
- 硬字幕：帧缓存单测通过；re.mp4 旧库在模拟器气泡+列表仍正常展示（32 句含中英双语）。本轮未重新跑完整 OCR（触发失败在前置条件 `missing_bbox`，发生在 `start` 日志之前，与 sampleAt 缓存改动无关）。
- 交付包：`deliverables/v3.5.7-hotfix/Fern-v3.5.7-asr-file-pcm-hardocr-cache-debug.apk` SHA-256 `3acce633188e250abf974c6a8901b02eef92ff9de216b16591989811cbd0d55c`；验收图 `deliverables/v3.5.7-hotfix/perf-verify/`。未升版本/未出 Release/未提交。
- 待办：完整 1h37m ASR 仍未跑（模拟器 x86 耗时过长，真机 arm64 待验）；硬字幕帧缓存加速比未量化（真机待验）。

## 已完成：ASR 长视频验证 + 解码 OOM 修复（2026-12-02）

- 用户要求用 `E:\Download\bro.mp4`（1h37m / 3GB）验证 ASR 边界吸附 + 核对识别内容与视频相符；期间要求换更好模拟器、优化识别速度与过程。
- 模拟器换 `vidlingo_fast`（x86_64 / 8 核 / 2GB / 6GB 分区，原 `vidlingo_x86` 为 4 核 1.5GB）。arm64 AVD 在 x86 主机是二进制翻译更慢，不选。
- 3GB 原片放不进模拟器（剩 2.9GB）：ffmpeg 压缩 540x960/700k/音频 copy → `bro_small.mp4` 630MB；再切前 15min → `bro_15min.mp4` 97MB。tiny q8_0 模型预置 `files/asr_models/`。旧 AVD 残留的 `vidlingo_settings.preferences_pb` 损坏导致启动崩溃，删除后恢复。
- **发现真 bug（长视频才暴露）**：`MediaCodecAudioExtractor` 把整段立体声 PCM 攒进 `ByteArrayOutputStream` 后再下混/重采样。15min 音频约 172MB，扩容申请 256MB 直接 OOM（堆上限 192MB），Whisper 根本没开始跑；1h37m 更必崩。短视频测不出来。
- 修复 `AudioExtractor.kt`：解码每块立刻下混 48kHz stereo → 16kHz mono 再写入（内存降到 1/6），去掉结尾 `toByteArray` + `ShortArray` + 两次复制；`ByteArrayOutputStream` 预分配上限 32MB。分块独立重采样边界相位误差 <1 源样本（0.02ms），可忽略。393/393 单测 + assembleDebug 通过。
- 验证：15min tiny ASR 成功跑完，218 句字幕，`diag-asr.txt` 出现 `asr quality raw=340 filtered=233 split=233 usable=217 pauses=1 snapped=15` → **边界吸附生效（15 句边界移动）**；`pauses=1` 因背景音乐贯穿全片判不出更多停顿，属预期退化。
- 内容核对：抽 11 + 20 个时间点对比视频画面硬字幕，t5「Dann.」/t10「It's just a little urination」/t60「nine」/t480「Hotheaded.」/t600「Focus.」等 ASR 与画面语义一致、时序 ±1s。tiny 有明显错词（首句幻觉「The book of the watch now.」），建议正式用 small。画面无字幕处 ASR 仍有台词属视频本身台词先于字幕，非 ASR 错。
- 产物：包 `deliverables/v3.5.7-hotfix/asr-verify/Fern-v3.5.7-asr-oom-fix-debug.apk` SHA-256 `2b501147...cf9e6bf1`；`diag-asr-final.txt`、`asr_cues.txt`、`compare_frames/`、`compare20/`。未升版本、未出 Release、未提交。
- 待办：完整 1h37m 仍未跑通（解码虽不 OOM，但耗时过长）；用户要求的「语音识别提速 + 硬字幕识别优化」需另起 Phase。

## 已完成：硬字幕 OCR 33 句逐字核对 + 清洗规则（2026-12-02）

- 用户要求确认 OCR 内容是否与视频画面相符。原抽查只对齐 00:25 一句，本轮对 re.mp4 全部 33 句逐句 seek + 截图 `emulator-verify/frames/cue_01..33.png`，拼图 `strip_*.jpg`，DB 快照 `vidlingo_snapshot.db`。
- 结论：33 句中约 20 句有 OCR 误识，此前「无噪声」结论仅对早期少数噪声类型成立。三类差异：
  - 大小写：faVorite / oCcasionally / USually / OCCasionally / Were / Wishes / Was / Words / Snacks / So。
  - 拼写与撇号：cant / Gome / alvways / awtully / piking / ards / geting / oom / youre / youire / NYouire / were dear。
  - 中文错字与分隔符：饭放东西 / 冰淇林 / 新鮮 / 自包的原望 / 难持 / 买了ー个 / 冰 箱 / `|` `-` 分隔。
  - 画面原文有 5 处句首 `I` 被 OCR 漏掉（`I bought…`/`I knew…`/`I went…`/`I hope…`/`I didn't…`/`I thought…`），属缺词，不做确定性补回。
- 修复：`OcrTextCleanup` 增 `OCR_TYPO` 单词映射、`OCR_PHRASE` 短语映射（含中文）、非句首大小写位置修正、`CJK_SEPARATOR`/`CJK_INNER_SPACE`；保留 iPhone/eBay/OK/US/星期月份白名单避免误伤。新增 5 组单测（大小写/拼写/分隔符/中文错字/幂等）。
- 验证：393/393 单测 + assembleDebug 通过；重装后模拟器硬字幕列表抽样复核 `63`~`66`、`72`~`73`，误识全部清除。
- 交付包：`deliverables/v3.5.7-hotfix/Fern-v3.5.7-ocr-cleanup-debug.apk`，SHA-256 `8b319babee2638664a5cd967a0c1c478421923a7b4a5e18030b83d27a6747b43`。未升版本/未出 Release/未提交。

## 已完成：v3.5.7-hotfix 未完成项模拟器验收（2026-12-02）

- 环境：`vidlingo_x86` Android 14 x86_64、1080×2340；先 `-gpu swiftshader_indirect`，后改 `-gpu host`（GTX 1650 Ti）；音轨 `USAGE_MEDIA state=started` 输出 speaker。
- 验证：388/388 单测 + `:app:assembleDebug -PincludeEmulatorAbi=true` 通过；无新增 `crash-*.txt`。新 debug 包 SHA-256 `dee36c00b6c2e9a70d72fd25249e35644b41c705c9e7329c6f9009730722a680`。未升版本、未出 Release、未提交。
- 逐句对齐：首句点对齐出 Toast 且按钮变绿；下一句按锚点跳到媒体 01:11；「恢复全部对齐」仅在有锚点时出现且点击后消失；无当前句时点对齐会清空全部锚点。证据 `emulator-verify/15`~`26`。
- 气泡/交互：拖动柄从气泡顶边可上移气泡（`30`）；底栏模式按钮响应并出 Toast，盲听隐藏气泡属设计，切回精听恢复（`31`~`34`）；卡片背景 `0x8F000000` 可见画面。
- 硬字幕 OCR：自动定位→硬字幕识别 100% 未被 30s 超时取消，收尾后生成 32 句（`40`~`43`、`45`~`48`）；清理后无 `tYou`/`ftresh`/`时Men`/纯符号/零时长，时间覆盖 00:00–01:31 连续；切到硬字幕列表后气泡与列表同源。
- 顺带修复：手动查看硬字幕 OCR 列表时，气泡序号误取常规 cue 的 `cueIndex`（显示 2 而硬字幕是第 11 句）。改为 `if (listShowsHard) hardCueIndex else cueIndex`，重构建后显示 11，证据 `55`。
- 模拟器音频结论：声音不流畅/爆破音不是 App 音频逻辑。日志持续 `AudioFlinger: mixer ... throttle end: throttle time(1~49ms)`；软件 GPU 下 20s 内约 60 次节流、50 分位帧 150ms，硬件 GPU 降至 10 次、34ms。真机硬解/硬音频 HAL 不走此路径，听感以真机为准。
- 验收图目录：`deliverables/v3.5.7-hotfix/emulator-verify/`（01–55 及两份 `gfxinfo*.txt`）。

## 已完成：逐句对齐（2026-12-02，模拟器验收）

- 用户确认：一个视频不止一句需要对齐，单点整条平移不够用。
- 实现：`CueAlignmentPolicy` 新增 `CueAnchor(cueStartMs, mediaMs)`，锚点间分段线性、两端沿用最近锚点偏移；旧单点偏移 API 全部保留（单锚点退化等价）。
- 交互仍是同一个「对齐字幕」按钮：在读到不准的那句暂停 → 点一次记锚点（Toast「已对齐本句，换一句再点可逐句对齐」）；换句子继续点即逐句修正；点回已锚定的句子取消该句；没有当前句时点则全部恢复。播放工具 → 字幕 → 「恢复全部对齐」可一键清空（仅在有锚点时出现）。
- 跳句 / A-B / 列表点句均走 `mediaMs(anchors)` 反算，不会跳错；切视频、重生成字幕自动清空锚点。
- 验证：388/388 单测 + `:app:assembleDebug` 通过；模拟器已逐项验收，见顶部验收记录。
- 交付包：`deliverables/v3.5.7-hotfix/Fern-v3.5.7-per-cue-align-debug.apk`，SHA-256 `57dae62b312d799f9c1ca38e121589dddea92630922174630d0a5b951665d73b`。未升版本/未出 Release/未提交。

## 已完成：气泡可见性 / 卡顿 / 拖动 / 底栏手感（2026-12-02，模拟器验收）

- 用户反馈：切字幕模式后气泡消失（实为我测试时误切盲听，`BLIND` 恒隐藏气泡属设计）；底栏按钮不灵敏；整 App 卡；气泡拖不动；背景太实。
- 根因与修复：
  - 自动跳首句用的是原始 hard cue 起点（0ms），展示层 `prepared()` 把同起点变体过滤后首句从 250ms 起 → 跳到 100ms 落空档，看不到气泡。改跳 `asCues().first().startMs + 100ms`。
  - `stepCue`/`nextCue`/`previousCue` 只读 `cues` 表，硬字幕时为空 → 上一句/下一句失效。改 `activeCues()`（常规空则回退硬字幕）。
  - 卡顿真凶：`activeAt` + `cueAt` 每帧各调一次 `prepared()`，对 36 条做 O(n²) 清洗/相似度合并，60fps 下每秒 120 次全量计算。新增 `activeAtPrepared`/`cueAtPrepared`，Compose 用 `remember(hardCues) { prepared() }` 缓存；`tick()` 的 UI 进度发布节流到 50ms（cue 变化仍即时写）。
  - 拖动柄视觉 4dp、命中区也只有 4dp → 手指点不中。改 `compactHit()` 48dp 透明热区 + 内部 4dp 细线。
  - 底栏 `DeckTool` 缺按压反馈，补 `pressScale()`。
  - 气泡背景 `0xC4000000` 太实 → `0x8F000000`。
- 对齐字幕用法（当前设计，非 bug）：一点对齐 = 记当前句锚点；换句再点即逐句锚定，点回已锚定句取消该句，无当前句时点则全部恢复；仅本次播放生效、不写库。整条统一快/慢时一次即可，逐句偏差不一致时逐句点。
- 验证：381/381 单测 + assembleDebug 通过；模拟器已逐项验收，见顶部验收记录。
- 交付包：`deliverables/v3.5.7-hotfix/Fern-v3.5.7-perf-drag-fix-debug.apk`，SHA-256 `febd543857cc7594a1fab486304a98b62f5dfc73cb5b587b7a47576857f97b8e`。未升版本/未出 Release/未提交。

## 已完成：气泡消失 + OCR 识别噪声（2026-12-02，真机与模拟器均复测）

- 用户两图反馈：00:28 气泡显示正常，但句间空档（如 00:29→00:32）气泡消失；列表出现 `tYou`、`ftresh`、`时Men 那好吧`、`/`、零时长 `00:32-00:32`。
- 根因：① `prepared()` 把 end 截到 `min(cue.endMs, nextStart)`，OCR 漏帧的小空档无 cue 覆盖；② 双模型 OCR 噪声（中文模型英文前缀、拉丁碎片、纯符号行、插入 t）未经清洗直接写库/展示；③ 同起点变体压成 1ms。
- 修复：
  - 新增 `OcrTextCleanup`（纯函数、幂等）：丢纯符号行；去词首孤立辅音前缀（`tYou`→`You`）；丢中文行里的单字+拉丁碎片（`时Men`→丢）；修 `ftresh`→`fresh`；折叠重复 token/短语；保留 iPhone/eBay。接入 `OcrLinePolicy`（写库前）与 `HardCueMerger.pickBestText`，旧库数据由 `HardCueDisplay.prepared()` 再清洗一次。
  - `HardCueDisplay.prepared()`：≤4s 的空档 fill 到下句起点（气泡连续），>4s 留空（不制造落后画面）；同起点 300ms 内变体只留一条；单条至少 1s。
  - 顺带修崩溃：OCR 成功后自动跳首句在 IO 线程调用 `player.seekTo()` → Media3 线程检查崩溃（`crash-20261202-0031*.txt`）。改为 `withContext(dispatchers.main)`。
- 验证：380/380 单测通过、`:app:assembleDebug` 通过；真机无新崩溃；00:22 气泡 `picked up fresh ingredients`（`ftresh` 已清），00:28 `you can have a toast with us` 正常。
- 交付包：`deliverables/v3.5.7-hotfix/Fern-v3.5.7-text-cleanup-debug.apk`，SHA-256 `dfbcdb546a7153f34e6b098ca151bc60115e75d0db12a88bfbe5f9e5f637fc27`。未升版本、未出 Release、未提交。
- 遗留：源画面模糊导致的字形误识（如 `oCcasionally`、`anatural`）无法确定性修复；LLM 译文错字（「喜欢次的」）属翻译模型问题，不在 OCR 清洗范围。

## 已完成：手机实测问题 — 硬字幕 OCR 跑完 100% 却生成 0 句（2026-12-01，真机与模拟器已复测）

- 现象：小米真机短视频 `mmexport1795685550744.mp4`（1:31）点「自动识别字幕位置」→ 进度到 100% → 字幕列表仍 `0 句`；DB `cue`/`hard_cue` 均 0。
- 证据：`deliverables/phone-test/`（19–24 进度截图、35 字幕列表 0 句）；WorkManager 最新 `HardSubtitleWorker` 22:55:31 `state=FAILED`，`output` 为空；无可用失败原因。
- 两次尝试均未拿到有效数据：第一次 Worker 失败但无日志；第二次重跑被返回键误触未触发 OCR。按用户要求停止重复试，先归纳问题改代码。
- 代码风险：`HardCueTiming.refine` 在进度 100% 后执行，递归补帧 + `HardCueMerger.similarity` 无兜底；单帧 OCR 异常也直接杀掉整批。任一异常都会让字幕归零。
- 已修：
  1. `HardSubtitleWorker` 全链路 `try/catch`，失败输出 `hard_ocr_failure_reason` + `Log.e(TAG=...)`；
  2. 单帧 `collectSample` 异常降级为空采样（保留边界信息），不再终止整批；
  3. `HardCueTiming.refine` 失败回退粗采样；`HardCueMerger.merge` 失败单独记录，不把 refine 异常扩散；
  4. 关键节点日志 `start/sampled/refined/cues/persisted`，真机可 grep `VidLingoHardOcr` 取证。
- 真机复测根因（已确认）：新增诊断日志后 `VidLingoHardOcr` 报 `worker failed: JobCancellationException: Job was cancelled`。不是 OCR/过滤逻辑出错，而是 `PlayerViewModel` 的 **30s 进度超时**在 100% 收尾期（refine/merge/写库）把 Worker 取消了。
- 已修（第二层）：`TaskProgressPolicy.isTimedOut(now,last,percent)` 对 `percent>=100` 用 180s 宽限；`PlayerViewModel` 同一百分比也刷新心跳并按 percent 判超时；新增 100% 宽限单测。
- 最终验证（2026-12-01 23:54，小米真机）：371/371 单测通过、assembleDebug 通过；装机后短视频 OCR 成功生成 **36 句**（`deliverables/phone-test/48_final_list.png`）。`bought your favorite snacks`、`hid everything in the freezer...` 等句子正常，行去重/翻译行保留生效。
- 剩余问题（不改代码）：① 首句 OCR 仍有噪声 `oCcasionally`、`in he whole wor`（源视频画面文字本身模糊，非逻辑错误）；② 首句时间显示 `00:00 - 00:00`，移动端 00:00 处对齐按钮提示「暂无当前句」（兜底正确，非崩溃）；③ 1:31 视频 OCR 全程约 4 分钟，慢但可接受。
- 交付包：`deliverables/v3.5.7-hotfix/Fern-v3.5.7-timeout-fix-debug.apk`。未升版本、未出 Release、未提交。

## 已完成：识别后字幕气泡不显示（2026-12-01，真机与模拟器已复测）
- 现象：真机 OCR 成功、列表 36 句，但停在片尾 01:31 / 片头 00:00 时气泡为空；点列表任意句（实测 00:02）气泡正常显示双语（`51_bubble_check.png`）。
- 根因：① 片尾无 cue 覆盖属正常；② 片头多条 OCR 变体同一 `startMs=0` 被 `prepared()` 压成 1ms，列表显示 `00:00-00:00`，该瞬间取不到有效句。
- 修复：`HardCueDisplay.prepared()` 对同起点变体只保留最后一条（真实时长），新增单测；`PlayerViewModel` 在 OCR `SUCCEEDED` 后自动 seek 到首句 `startMs+100ms`，只跳一次，用户立刻看到气泡。
- 验证：372/372 单测通过（新增同起点变体用例），`:app:assembleDebug` 通过；`deliverables/v3.5.7-hotfix/Fern-v3.5.7-bubble-fix-debug.apk` 已装机。真机已确认在 cue 时间范围内气泡正常（`51_bubble_check.png`）；下次 OCR 完成后会自动停在首句，无需手动拖进度。未升版本、未出 Release、未提交。

## 已完成：OCR 识别准确率 ② 区域约束过滤（2026-12-01，单测 + 模拟器 OCR 已验）

- 目标：借鉴小影「框选上下范围、不要框到相邻行或无关文字」，剔除扩框带进来的相邻字幕句/水印/UI 文字，不回退漏句修复与双语分行。
- 闭环规则（用户要求「去掉什么又加新东西要逻辑闭环」）：
  1. **保留取样扩框**：`OcrCropPolicy.expand` 不变，送 OCR 的图仍完整、不裁字；
  2. **过滤只做减法**：`OcrRegionPolicy.filter` 在 OCR 之后、拼文本之前，只保留行中心落在「信任带」内的行；信任带 = 用户原框 ± 扩展余量的 35%（紧邻翻译行留下，扩框外缘行剔除）；横向不参与过滤。
  3. **兜底不丢字幕**：信任带内一行都没有时返回全部行；空采样点仍保留供 `HardCueTiming` 二分定位边界；bbox 并集基于过滤后的行，遮挡框更贴合。
- 验证：370/370 单测通过（新增 `OcrRegionPolicyTest` 5 项），`:app:assembleDebug` 通过；`HardCueTimingTest`/`HardCueMergerTest`/`MixedSubtitleSplitterTest`/`HardCueDisplayTest` 全绿，确认漏句修复与双语未回退。未升版本、未出 Release、未提交。
- 验收清单：
  1. 核心行 + 紧邻翻译行保留，扩框上/下外缘的无关行剔除。
  2. 信任带覆盖部分扩展余量但不触边缘（35%）。
  3. 带内无行时兜底返回全部，不误删字幕。
  4. 横向位置不影响过滤（字幕左右移动不丢）。
  5. 空输入仍为空；空采样点保留，边界定位与遮挡框未受影响。

## 已完成：OCR 识别准确率 ① 按行去重 + 语种择优（2026-12-01）

- 目标：借鉴小影「按行/语种分区域」约束提高硬字幕 OCR 准确率，用户零操作、不动 UI。
- 差距根因：`OcrEngine` 拉丁 + 中文双模型全跑，`OcrLinePolicy.combine` 按文本去重；同一行两个模型输出不同文本（`bought` / `Ubought`）时两条都保留，被 `HardSubtitleWorker` 拼成重复或乱码字幕。
- 改动：
  - `OcrLine` 新增 `source: OcrRecognizer`（LATIN/CHINESE/UNKNOWN），`OcrEngine` 按模型写入来源，默认值保证既有调用兼容。
  - `OcrLinePolicy.combine` 改为先按 bbox 纵向重叠（≥0.55）聚成「行」，每行只留一条：语种构成匹配 +10、模型先验 +5、噪声（非法符号、夹在字母中间的标点、连续重复字符）扣分；最后按 top/left 阅读顺序输出。
  - 句末问号不扣分，中文/日文/韩文均计入 CJK 判定。
- 验证：365/365 单测通过（新增 `OcrLinePolicyTest` 8 项）；`:app:assembleDebug` 通过。未升版本、未出 Release、未提交。
- 验收清单：
  1. 同一行拉丁模型 `bought` 与中文模型 `Ubought` → 只输出 `bought`。
  2. 同一行中文模型 `早上好` 与拉丁乱码 `??` → 只输出 `早上好`。
  3. 同一行双语 `bought` / `bought 买了` → 保留含中文版本。
  4. 相邻两行（top 0.2 / 0.45）不误并；三行保持阅读顺序且各自择优。
  5. 同语种脏文本 `b?u?ght` 输给 `bought`；空结果仍返回空。
- 下一步（待确认）：P0 区域约束过滤——OCR 后只保留与用户原框中心带重叠的行，丢掉宽横条边缘的相邻行/无关文字，同时保留上下翻译行、不回退漏句修复。

## 已完成：一键「对齐字幕」按钮（2026-12-01，模拟器截图已验收）

- 交互（用户定）：控制条首行末位 ⚙「设置」直接换成 ✧「对齐字幕」，同位置不新增占位；长/短视频共用同一控制条。播放工具收敛为**唯一入口**右上角 ☰——已移除气泡 ⋮、长视频快捷栏「更多」、`PlayerMoreAction.TOOLS`。
- 行为：看到字幕与声音对不上、听到某句的瞬间点一次 → 以当前句为锚点算偏移、全片平移；按钮变绿 + Toast。再点一次复原。无当前句时点击提示且不动。偏移只在本次播放生效，不写库、不改字幕文件；切视频/字幕重生成自动清。
- 实现：
  - `core/subtitle/CueAlignmentPolicy`（纯函数）：`offsetFor = 当前时刻 − 锚点句起点`（±5min 防误点）；`effectiveMs = 播放时刻 − 偏移`（选句用）；`mediaMs = Cue 时间 + 偏移`（跳转/A-B 用）；`toggle`（二次点击归零，无锚点不生效）。
  - `PlayerViewModel`：`_cueOffsetMs` StateFlow + `toggleCueAlignment()`；`tick()` 选句走 `effectiveMs`；单句循环边界、上一句/下一句、重播、列表点句 `seekToCue()`、A-B `setLoop()` 全部换算回媒体时刻；prepare/loadCues/loadSubtitles/clearAsr 时清偏移。
  - `VideoPlayerScreen`：气泡/硬字幕遮挡框/列表高亮同源走 `effectivePositionMs`；按钮回调 Toast 三态；stepCue 边界判断改用有效时刻。
- 验证：359/359 单测通过（新增 `CueAlignmentPolicyTest` 8 项、`HardCueDisplayTest` 硬字幕偏移用例 1 项）；`:app:assembleDebug` 通过。未升版本、未出 Release、未提交。
- 模拟器截图验收（`deliverables/align-button/`）：
  - `03_player.png` 控制条首行末位显示「对齐字幕」、右上角只剩 ☰、气泡无 ⋮、快捷栏无「更多」。
  - `16_menu.png` ☰ 仍能打开播放工具（唯一入口）。
  - `07_aligned_correct.png` 无当前句时点击 → Toast「暂无当前句，无法对齐」，按钮不变色（兜底正确）。
  - `14_align_success.png` 有字幕时点一次 → 按钮图标+文字变绿、Toast「已对齐字幕，再点一次可恢复」。
  - `15_restored.png` 再点一次 → 按钮复原白色、Toast「已恢复原字幕时间」。
  - 硬字幕 OCR 路径：`HardCueDisplay.cueAt` 与气泡共用 `effectivePositionMs`，单测确认偏移同样命中正确硬字幕句。
- 验收清单：
  1. 控制条首行显示「对齐字幕」，长/短视频一致；播放工具只剩右上角 ☰ 可打开。
  2. 播放中有字幕时点一次 → Toast「已对齐字幕」、按钮变绿、当前句不变。
  3. 再点一次 → Toast「已恢复原字幕时间」、按钮复原。
  4. 对齐后点字幕列表任意句 → 跳到该句（不串句）；上一句/下一句/A-B 仍正确。
  5. 切视频或重新生成字幕 → 偏移自动清零、按钮复原。

## 待 ASR 真机验收：无感同步层 ① ASR 边界吸附（2026-12-01，代码与 350 单测已完成）

- 目标：用户零操作提高字幕与声音同步率。交互方案已定：播放器控制条常驻「对齐」按钮（下一步做）；本步只做生成端自动修，不碰 UI。
- 改动：
  - `AsrAudioPolicy.silenceSpans()` 按 200ms 窗扫描整段 PCM，合并连续静音窗为全局 `SilenceSpan`；背景音贯穿全片时返回空。
  - 新增 `AsrBoundarySnapper`：segment 起点吸附到最近静音结束点、终点吸附到静音开始点；只在 ±400ms 内移动，短于 200ms 的静音忽略，无合格停顿则原样保留；吸附后压缩重叠、夹到媒体时长、保证正向时长与时序。
  - `AsrSubtitleWorker` 在 quality 过滤/拆句/去重之后复用已解码 PCM 调用吸附；diag 输出 `pauses=N snapped=M`；不额外解码、不联网、不改 DB。
  - 顺带修好基线编译错误：hotfix 6 的 `HardCueTiming.refine/probe` suspend 传播不完整，且对应测试未进协程作用域。
- 验证：350/350 单测通过；`:app:assembleDebug` 通过。未升版本、未出 Release、未提交 GitHub。
- 验收：重跑同一视频 ASR，`diag-asr.txt` 应出现 `pauses=N snapped=M`；M>0 表示边界已自动吸附，无合格停顿的视频 M=0 且字幕不变。本步用户无需任何操作。

## ✅ v3.5.7-hotfix 6（2026-12-01，硬字幕 OCR 漏句 + 字幕落后画面，待确认）

- 用户 2 图：57:02 视频在 00:21 画面已是「lucky always listens」，气泡仍显示上一句「but lucky's a good girl」；字幕列表多处 2–10s 空档。
- 根因/修复：
  - 抽帧 OCR 的 `endMs = 采样时刻 + 采样间隔`，字幕提前切换时前后 cue 时间重叠；播放器按 `firstOrNull` 取到旧句。`HardCueDisplay` 新增 `prepared()`：先把相邻 cue 的 endMs 截到下句 startMs；`activeAt()` 在时间重叠时取 startMs 最晚的一条。气泡、遮挡层、列表高亮全部改用同一结果。
  - 30–120min 视频从 2s 步进改回 1s，帧上限 3600→7200、每块 600→400 帧；短字幕不再被整帧跳过，边界偏差 ≤1s。DB durationMs=0 时用 MediaMetadataRetriever 兜底，避免只 OCR 前 120s。
  - OCR 取样框最小高度 14%、纵向扩展 0.6→0.8，用户只框到一行时也能带上下方翻译行。
- 335/335 单测通过；`deliverables/v3.5.7-hotfix/Fern-v3.5.7-hardsubtitle-sync-debug.apk`（SHA-256 `afe15476...df4fce`）。未升版本/未出 Release/未提交。
- 验收：00:21 气泡应与画面同为「lucky always listens」；列表空档明显减少；翻译行不再缺行。

## ✅ v3.5.7-hotfix 5（2026-12-01，切视频字幕错位 + 气泡/列表不同源 + 半截句，待确认）

- 用户 3 图：57:02 视频播放中，气泡显示硬字幕 OCR 的「我们带你回家好不好？」而列表是另一路（ASR/空）；列表里还出现「…most interesting and most」/「interesting tricks…」半截句。
- 根因/修复：
  - `PlayerViewModel.prepare()` 只异步 load，不清旧 `_cues`/`_currentCue`/`_hardCues`/`_hardOcrProgress`：切视频后旧字幕残留 → 新画面配旧字幕。prepare 同步清状态；`loadCuesFromDb`/`loadSubtitles`/硬字幕 bbox 与 cue flow 全部加 `currentMediaId == id` 守卫，防旧协程回写。
  - 气泡 `visibleCue = cue ?: hardCueAt`，列表却固定看 `subtitleListShowsHard`，二者可不同源。新增 `autoHard = cues.isEmpty() && hardCueAsCues.isNotEmpty()`，`listShowsHard = subtitleListShowsHard || autoHard`，气泡、列表、空态文案、当前句高亮统一按此取值；切换视频时重置 `subtitleListShowsHard`/列表 sheet/搜索词。
  - hotfix 4 的 8s/96 字符硬切把一句拆成「…most interesting and most」+「interesting tricks…」。上限放宽到 12s/160 字符；长句优先按 and/but/or/逗号/分号中最靠近中点的语义边界递归切，连词归后半句；时间仍按字数插值。
- 333/333 单测通过；`deliverables/v3.5.7-hotfix/Fern-v3.5.7-subtitle-sync-debug.apk`（SHA-256 `be463c18...bc4b66a0`）。未升版本/未出 Release/未提交。
- 验收：切到新视频后列表应立刻清空或只显示该视频字幕；常规字幕为空时气泡与列表同时显示硬字幕 OCR；长句不再出现半截句，单句 ≤12s。

## ✅ v3.5.7-hotfix 3/4（2026-12-01，ASR 提速 + 字幕质量再修，待用户确认）

- hotfix 3 提速：`AsrAudioPolicy.speechRange()` 按 1s 窗定位发声跨度 ±1s，Worker 只识别发声段；翻译批次 `translateBatches()` 3 路并发、乱序落位、runCatching 兜底。+8 单测。
- hotfix 4 用户 5 图反馈再修：
  - 0–28s 一整坨根因：vendored whisper.cpp 的 `max_len` 只在 `token_timestamps=true` 时由 `whisper_wrap_segment` 生效，本项目关 DTW 提速 → `max_len=48` 完全没用。改 `AsrQuality.splitLongSegments()`：>8s 或 >96 字符按标点/空格拆，字符上限按 `总字符×8s/总时长` 动态收窄，按字数插值时间并保序。+2 单测。
  - `heartless.` x3（间隔 3–6s）漏网：`dedupeRepeats` 3s→15s，且改为按归一化文本记录上次出现位置（循环中间夹不同短句也能抓到）。+2 单测改写。
  - `You could have made a toast.` / `…with this.` 边界近似重复漏网：`dedupeOverlap` 除时间重叠外增加「起点差 ≤3s」判定，contains 门槛 20→12 字符，保留更长的一句并合并起止时间。+1 单测。
  - `01:31-01:31`：Worker 写库时 `endMs` 下限 500ms→1000ms（UI 按秒显示）。进度文案「上段」改「上一段耗时」，避免误读为当前段长度。
- 333/333 单测通过；debug 包 `deliverables/v3.5.7-hotfix/Fern-v3.5.7-asr-quality-debug.apk`（SHA-256 `4c06f81b...b5556932a9`）；含 arm64-v8a + x86_64。未升版本/未出 Release/未提交 GitHub。
- 验收：同一视频重跑，0–28s 应拆成多句且每句 ≤8s；`heartless.` 只留 1 句；`00:54` 两条只留较长一条；无 `01:31-01:31`。仍存在的音频段空白大概率是 Whisper 未识别，需导出 `diag-asr.txt` 看 `localSegments` 才能继续定位。

## ✅ v3.5.7-hotfix 2（2026-12-01，删除后可重识别 + 幻觉/漏句四连修，待用户确认）

- 用户反馈：① 删除已识别字幕之后不能重新语音识别；② 识别出的字幕依旧不完整、缺斤少两（截图 14 句：0-28s 一整坨、0:28-0:54 空白、`heartless.` x5 幻觉循环、`*Slurp*` 拟声词、`01:31-01:31` 零时长句）。
- ① 根因：`clearAsrCues` 只删 DB，WorkManager 旧 `SUCCEEDED(cueCount=14)` 记录还在，`AsrDialogActions.primary` 判成「查看字幕」，没有任何重跑入口 → 死循环。修复：`AsrSubtitleScheduler.clearHistory(mediaId)`（cancel + pruneWork），`AsrViewModel` 透出，`VideoPlayerScreen` CLEAR_ASR_CUES 时先清历史；`AsrDialogActions.secondary` 在 done+cues>0 时也返回 RETRY（「重新生成」次按钮双保险）；Toast 改「已清除，可重新生成语音字幕」。+1 单测（改写）。
- ② 四处修复：
  - 静音跳过误杀：`AsrAudioPolicy.shouldSkip` 从整块 RMS/峰值改为 5s 子窗判定，任一子窗有声音就送 Whisper（低声对话+背景音的整块不再被跳过）。+2 单测。
  - 幻觉长句：native `params.max_len=48` + `split_on_word=true`（`whisper_wrap_segment` 按字符拆句，杜绝 0-28s 一整坨）；Java 侧 `AsrQuality.isSuspiciouslyLong` 丢弃 >12s 且无标点的 segment。+1 单测。
  - 幻觉循环：`AsrQuality.dedupeRepeats` 相邻归一化相同、间隔 <3s、≤30 字符只留第一句（链式与上一条含已丢弃的比较）；`*Slurp*` 星号拟声词加入 `AmbientCaption`，句首 `*Slurp* ` 前缀剥离（`stripAmbientPrefix`）。+3 单测。
  - 零时长句：native `t1<=t0` 时 `end_ms=start_ms+100`。Worker 管线改为 `dedupeOverlap(dedupeRepeats(usableSegments(...)))`；`dedupeOverlap` 的 contains 门槛 6→20 字符（短句交给 dedupeRepeats，避免误杀）。+1 单测。
- 期间环境问题：另一 workspace 的 Gradle daemon（PID 2316）持有 `D:\polaris-toolchain\gradle-home\caches\journal-1\journal-1.lock`，taskkill 后单跑恢复。
- 321/321 单测通过；debug 包构建通过（未归档 deliverables，等用户验收后再出包）。未升版本/未出 Release/未提交 GitHub。
- 用户操作：删除旧字幕 → 「生成字幕」应显示「尚未开始生成」；重跑后核对空白/幻觉是否消失。small 模型 264MB 必须已下载。

## ✅ v3.5.7-hotfix（2026-12-01，删除已识别字幕 + 分块重叠防漏句）

- 用户反馈：① 没有删除已识别字幕的选项；② 语音识别字幕不完整。
- ① 删除入口：`AnalysisRepository.deleteAsrCues()` 只删 `source='ASR'` 的 cue（保留外挂字幕/硬字幕 OCR）；`PlayerViewModel.clearAsrCues()` 删后立即刷新 `_cues` 并清当前句；更多菜单「字幕 → 高级设置」新增「清除语音识别字幕」，带 Toast 反馈。+1 单测。
- ② 不完整根因：固定 30s 硬切，边界处句子被切断；且无跨块去重。修复：`AsrChunker.chunk()` 加 `overlapMs` 参数，Worker 用 `OVERLAP_MS=3000`（步长 27s），块起点 `offsetMs` 保持真实时间轴；`AsrQuality.dedupeOverlap()` 按「时间重叠 + 文本相似（包含/编辑距离 ≤0.25）」去掉重叠区重复句，避免同一句写两遍。+3 单测。
- 注意：overlap 会增加约 10% 推理量（块数从 N 变 ~N×30/27），是防漏句的必要代价；静音跳过逻辑未改（阈值保守，非主因）。
- 313/313 单测通过；包 `deliverables/v3.5.7-hotfix/Fern-v3.5.7-asr-diagnostic-debug.apk`（77,146,089 字节，SHA-256 `a5fdaf9d1fb79d989c7ed46813bd1d32acc5ef23083023ced096e7e77826ea3c`）。未升版本/未出 Release/未提交 GitHub。

## ✅ v3.5.7-hotfix 根因锁定（2026-11-30 深夜，small 模型对照实验）

- 用户 21:38 上传 base 模型诊断日志：4 块跑完，`chunk0 text="A virtual forever church..."`，`chunk1/2=[Music]`，`usable=1 cues written=1` → base 同样只吐幻觉短句。
- **决定性对照**：把已验证含真实台词的 6s PCM WAV（`I bought you favorite snacks...`）直喂本 App Whisper：
  - tiny q8_0 / 默认 greedy → `The book of the world.` 幻觉
  - tiny + beam_search(5) + initial_prompt → `The book of the book is an avocity.` 幻觉
  - **small q8_0 / 默认参数 → `I bought you favorite snacks. You never seen them before.` 正确**
- 结论：**不是音频抽取、不是语言检测、不是阈值/采样参数，是 tiny/base 模型容量不足**。语言检测 `detected=en`、`no_speech_prob=0` 全程正常。
- 修复：`SettingsRepository` 默认 ASR 模型 `BASE`→`SMALL`（默认值即能正确识别的档）；`AsrDialog` 增提示「建议用 small：tiny/base 在带背景音对话上只会识别出乱码短句」；`AsrModelsTest` 加默认档断言。实验代码（beam search、prompt、DEBUG_TEST_WHISPER）全部回退，不留库。
- 用户操作：设置里下载 small（264MB）后重跑；tiny/base 仍可选但不推荐。
- 309/309 单测通过；包 `deliverables/v3.5.7-hotfix/Fern-v3.5.7-asr-diagnostic-debug.apk`（77,146,089 字节，SHA-256 `d07ab23b50a421cb77e82b8a4e075e4600ae3573e3844be0bfa6baf7b5cfb3dc`）。未升版本/未出 Release/未提交 GitHub。
- 注意：用户设备当前 `asr_model` 已存 `BASE`，改默认值不会覆盖已有选择——需在设置里手动切到 small（对话框已加提示）。

## 🔬 v3.5.7-hotfix 诊断续（2026-11-30 夜，纠正「视频无语音」误判 + 立体声下混 bug）

- 用户 20:04 导出诊断日志：`durationMs=91917` / `pcm bytes=2941344` / 4 块 / chunk0 仅 `1 句 [Birds]` 其余 0 → `raw=1 usable=0` 失败。用户质疑「视频明明有声音」。
- **纠正此前误判**：用独立音频转录工具直接分析 `re.mp4`，音轨是清晰的**英文生日晚餐对话**（`I bought your favorite snacks...` 等，0–1:30 全程有人声）。此前「纯环境音、无语音」结论错误；放宽阈值看到的 `[Birds]` 只是 Whisper 拿不到有效音频时的幻觉。
- **真 bug 1（已修）**：`MediaCodecAudioExtractor` 把 AAC 立体声交错的 `L,R,L,R...` 当单声道重采样 → 时长被拉伸 2 倍、左右声道混叠失真、再被 `trim` 砍半，Whisper 拿到的是坏音频。修复：从 `decoder.outputFormat` 读实际声道数，先 `PcmResampler.downmixToMono()` 下混再重采样。新增 2 单测（交错求均值 / 单声道直通）。
- **验证手段**：debug-only `DEBUG_DUMP_PCM` 把抽取的 PCM 导成 WAV（此入口体验证后已回退，不入库）。导出 6s WAV 外部工具能正确识别 `I bought your favorite snacks...` → 证明下混后音频数据正确。
- **真 bug 2（定位未解）**：同一段 6s PCM 直接喂本 App Whisper tiny（真 q8_0 模型 + 默认参数），输出 `The book of the world.` 幻觉；23s 段输出 `The book of Overwatch.`。`detected=en` 语言检测正确、`no_speech_prob=0`（未判无语音），即 **Whisper tiny 在这段带背景音、语速较快的英文对话上识别能力不足**，非音频抽取、非语言、非阈值问题。对照实验 `best_of=5`、`suppress_nst=true`、`no_context=false` 均无改善且耗时翻 5 倍（已在 asr_jni 回退并注明）。
- **结论/建议**：tiny（39M）对这类素材不可靠，需换 **base/small** 模型实测（用户设置里可切换，需下载对应 q8_0）。x86 模拟器软解 q8_0 跑不动 base/small，此项留真机验收。诊断日志已带 `detected=` 语言字段，便于后续判断。
- 308/308 单测通过；诊断包重打 `deliverables/v3.5.7-hotfix/Fern-v3.5.7-asr-diagnostic-debug.apk`（77,146,089 字节，SHA-256 `4e355bd529b3d6116843472f4aef7a0e09038edb98d0e5c405e8a25f2161bb93`）。未升版本/未出 Release/未提交 GitHub。

## 🔧 v3.5.7-hotfix（2026-11-30，ASR 失败后无法重试，待用户确认）

- 用户反馈：语音识别到 `3/4` 后显示「未识别到语音」，对话框只有「关闭 / 识别画面字幕」，无法重新语音识别。
- 根因 1：`AsrWorkSelectionPolicy` 只看阶段优先级，`SUCCEEDED` 与 `FAILED` 同级；同名 Work 被 REPLACE 后，旧的 `SUCCEEDED(cueCount=0)` 记录会盖掉新的 `FAILED`，于是失败被显示成「未识别到语音」。改为先比 `WorkInfo.generation`，再比阶段优先级；新增 2 单测。
- 根因 2：`AsrDialog` 在 `done`（含 `failed` 与零字幕）时主按钮固定为「识别画面字幕」，没有 ASR 重试入口。新增 `AsrDialogActions` 纯逻辑：`failed` / `cancelled` / 零字幕 → 主按钮「重新生成」，「识别画面字幕」降为次按钮；有字幕 → 「查看字幕」；运行中禁用。新增 4 单测。
- 根因 3：部分分块成功但质量过滤后零可用片段时，Worker 仍返回 `success(0)`，既误导又会留下旧成功记录。新增 `AsrResultPolicy.failureReason()`：全块失败 → 「语音识别失败」，零可用 → 「未识别到有效语音」，均按失败上报；3 单测。
- `AsrProgressMapper` 失败/零字幕文案统一提示「可重新生成」；更新 2 单测断言。
- 用户后续截图「解码音频 100% 5%」长时间不动：根因是解码完成后到首块识别前要加载 100MB+ 模型，旧代码没有上报新阶段，UI 一直显示解码文案。Worker 现在依次上报「加载语音模型…」→「模型已加载，正在预热第一段…」，区分慢加载与假死。
- 两个百分比说明：画面左上「语音字幕」是 ASR 总进度（0–5% 解码音频、5–50% 语音识别 `i/n`、50–100% 翻译）；画面顶部居中「硬字幕识别」是 OCR 抽帧段落进度（第 x/y 段）；对话框内进度与「语音字幕」是同一个 ASR 百分比。
- tiny 模型停在「1/4 16%」误读澄清：`5 + 1*45/4 = 16`，进度在分块**完成后**才推进，16% 表示第一块已结束、第二块正在跑；27% 表示第二块已结束。不是卡死。Worker 现改为分块**开始前**上报「模型已加载，正在识别第 1 段…」/「语音识别 N/M（进行中）」，完成后上报「本段 {costMs/1000}s」；并打 `asr chunk i localSegments=N costMs=X` 日志定位慢块。tiny 正常单块 <10s，某块几十秒说明该段 token/幻觉多而非死锁。未改线程策略（8 线程上限保留），待耗时日志确认后再定。
- 用户导出崩溃日志为空（CrashLogStore 只抓 Java 未捕获异常，native 耗时不记录），确认是慢而非崩。按用户要求替换 `AsrModel` 三档为 **q8_0 量化版**：tiny 43.5MB / base 81.8MB / small 264MB（原 f16 为 77.7/148/488MB），内存带宽减半。语言策略是 `auto`，故用多语言 q8_0 而非 `.en` 专用版。新增 2 单测校验文件名/URL 一致与量化格式。旧 f16 文件名不再识别，用户需在设置里重新下载（约 43MB）；目录里旧 f16 文件残留不会自动删除，可手动清理。

验收清单：
- [x] `:app:testDebugUnitTest :app:assembleDebug -PincludeEmulatorAbi=true` 成功，295/295 单测通过。
- 用户问「本段 Xs 在哪看」：显示在画面左上「语音字幕」浮层的阶段文字、生成字幕对话框的进度文字。但完成瞬间上报会被下一块的「进行中」立刻覆盖，来不及看。改为每块开始时带「上段 Xs」，耗时持续可见（静音块记 0s）。
- 用户四张截图（18:01-18:03）：tiny q8_0 每块仍 30-40s（16%→27%→38%），4/4 后「生成失败」。两份崩溃日志均为空 → native/Work 逻辑失败，不是 Java 崩溃。诊断黑洞：`AsrProgressMapper` FAILED 分支固定文案吞掉 Worker 原因。修复：① Worker 失败原因写入 outputData `asr_failure_reason`（progress 异步可能丢），`AsrViewModel` FAILED 时优先读它；② mapper FAILED 透传具体原因；③ 音频解码失败补「视频可能无音轨」；④ 新增 `AsrDurationPolicy`：元数据 durationMs=0 时用 MediaMetadataRetriever 读真实时长兜底（截图视频 91s 却按默认 120s 切出空白块→Whisper 幻觉→零可用），3 单测。
- [x] debug 包归档 `deliverables/v3.5.7-hotfix/Fern-v3.5.7-asr-retry-debug.apk`（76,392,740 字节，SHA-256 `52e28f564a243d07a1ffbc4d83d904d2d42a2c5802e3c638c3095cd4bd7fa208`），302/302 单测通过。
- 用户 6 张截图（18:14-18:18）+ 第三份空崩溃日志：tiny q8_0 每块耗时 **49s / 42s / 43s**（正常应 <10s），耗时持续显示生效；但失败文案仍是通用「生成失败」。根因：`AsrDialog` 的 `failed` 分支硬编码文案，完全不读 `progress.stage`——上一轮失败原因透传的最后一公里漏了。新增 `AsrDialogText.failure()` 拼装具体原因并抽成纯函数，2 单测；Dialog 改用该函数。现在失败会显示「未识别到有效语音，可重新生成；…」等真实原因。
- **ASR 慢的真正根因**：CMake 里 `-O3` 只加在 `vidlingo_whisper` target（只编译 asr_jni.cpp + whisper.cpp 调度层），真正做矩阵乘法的 `ggml-base` / `ggml-cpu` / `ggml` 是独立 target；AGP debug 传 `CMAKE_BUILD_TYPE=Debug`，ggml 走 **-O0**。用 `compile_commands.json` 实证：`ggml-quants.c` 无 `-O3`。修复：CMake 在 `FetchContent_MakeAvailable(ggml)` 后给 `ggml` / `ggml-base` / `ggml-cpu` target 统一加 `-O3`（纯编译优化、零 ABI 风险）。重建后 compile_commands 确认 arm64 与 x86_64 的 `ggml-quants.c` 均带 `-O3`。
- 关于 dotprod：交叉编译时 ggml 的 `check_cxx_source_runs` 跑不了目标架构程序，`GGML_MACHINE_SUPPORTS_dotprod` 探测失败，`GGML_CPU_ARM_ARCH` 为空 → q8_0 量化点积退化为 int16 NEON 模拟（代码实证 quants.c 的 `#else` 分支）。静态启用 `armv8.2-a+dotprod` 会让 ARMv8.0 老设备 SIGILL 崩溃；`GGML_CPU_ALL_VARIANTS` 又强制 `GGML_BACKEND_DL`（dlopen 多 so，与 release `-fvisibility=hidden --exclude-libs` 冲突）。两者风险过高，本轮不动，另立任务评估运行时分发。
- [x] debug 包归档 `deliverables/v3.5.7-hotfix/Fern-v3.5.7-asr-retry-debug.apk`（75,976,729 字节，SHA-256 `10696d445f569ed1e063e0598df4f23262ff022ba91053cefcb792ef53c8f5ae`），304/304 单测通过。
- [ ] 真机：装新包重跑，确认 ① 失败时显示具体原因；② ggml `-O3` 后 tiny 每块耗时应显著下降（目标 <10s）。若仍 40s+，再评估 dotprod 运行时分发。
- [ ] 未升版本（仍 v3.5.7 / versionCode 30）、未重出 Release、未提交 GitHub，等待用户确认。

### ASR "未识别到有效语音" 根因定位 + 诊断日志（2026-11-30 晚）

- 用户 4 张截图（18:35）显示 tiny q8_0 每块 2–4s（速度已修好）、4/4 跑完却「未识别到有效语音」；导出的崩溃日志为「（暂无崩溃日志）」。
- **结论：不是崩溃，也不是重试逻辑问题**——`CoroutineWorker` 判定零可用片段后正常 `Result.failure()`，`CrashLogStore` 只抓未捕获异常，所以崩溃日志必然为空。
- 模拟器复现完整链路（debug 包 + 预置模型 + `DebugAsrReceiver`）：`durationMs metadata=0 probed=91917 resolved=91917` → `pcm bytes=2941344` → `asr chunks=4` → `whisper_full code=0`（识别无错）但 `segments=0`。即 Whisper 把每一整块都判成无语音（默认 `no_speech_thold=0.6` 且 `logprob_thold=-1.0` 同时满足即丢弃分段）。
- 对照实验：临时放宽 `no_speech_thold=0.95` / `logprob_thold=-2.0` 后每段 `segments=1`，但文本是 `[Birds]` / `(crying)` / `[music]` / `(crickets chirping)`，仍被 `AsrQuality` 全部过滤为零可用。证明 re.mp4 的 AAC 音轨（44.1kHz、91.9s）是纯环境音/背景音，无语音内容；放宽阈值只会注入幻觉并多耗 CPU，**已回退阈值改动**。
- 用户视频是硬字幕短剧，正确路径是「识别画面字幕」（OCR），ASR 无能为力；失败对话框现已有该次按钮。
- 交付价值：用户无法导出 adb logcat，只能导出「崩溃日志」。因此新增 `CrashLogStore.appendDiagnostic()`，把 ASR 关键状态写进**同一个可导出文件** `diag-asr.txt`（单文件滚动 ≤64KB，不占 5 份崩溃日志配额，避免按秒分文件被 prune 冲掉 start/失败原因）。Worker 的 start、时长兜底、PCM 字节、分块数、每块 `localSegments/costMs/text`、总数、可用数、最终失败原因全部落盘。`isLogFile()` 抽纯函数 + 2 单测。
- 模拟器验收：诊断日志完整 12 行，末行 `ASR FAILED reason=未识别到有效语音 chunks=4 failedChunks=0 raw=0 usable=0`；用户下次失败后在设置页「导出崩溃日志」即可拿到全部诊断，无需 adb。
- [x] 306/306 单测通过；debug 包 `deliverables/v3.5.7-hotfix/Fern-v3.5.7-asr-diagnostic-debug.apk`（77,145,985 字节，SHA-256 `fa5038af91bf48aa2cd93e70594a5cf2a242e9f592f2700c8ae3790f628b0cfe`）。
- [ ] 未升版本、未重出 Release、未提交 GitHub，等待用户确认。

## 📦 v3.5.7 正式版（2026-11-30）

- versionCode=30 / versionName=3.5.7；Room DB 11 不变；release 仅 arm64-v8a，R8 + shrinkResources。
- 合入下方 v3.5.6-hotfix 全部修复；286/286 JVM 单测通过、0 失败。
- 签名沿用 `app/fern-release.jks`（alias `fern`，证书 CN=Fern，SHA-256 `4307eae0fd712d6f...130435`），与 v3.5.6 为同一证书；材料只写本地 `local.properties`（已 gitignore）。
- 交付：`deliverables/v3.5.7/Fern-v3.5.7-release-signed.apk`（27,650,245 字节；v2 签名有效；SHA-256 `b6f26ca600f7c91d464b09dc289bc21b75c087fb60b715c1b08a056979d20be2`）。验收图 6 张同目录。
- GitHub：`main` 分支提交 `810dfe9` 已推送（`https://github.com/keykong1189/fern.git`）。

## 🔧 v3.5.6-hotfix（2026-11-29，用户反馈补丁，封版后唯一例外）

- 退出播放页 / 返回首页 / 跳转复习 / 删除当前视频：立即解绑 PlayerView、停播并释放 ExoPlayer；进入后台暂停并记位置，回前台按需恢复。Activity 作用域 PlayerViewModel 不再留下后台播放。
- 硬字幕 OCR：绿色框是已识别硬字幕的遮挡区域；结果写入 `hard_cues`，字幕列表新增「硬字幕 OCR」切换可查看，无软字幕时气泡用 OCR 文本兜底。OCR 完成后默认不画绿色框，需要遮挡原画面时在「⋮ → 字幕 → 高级设置 → 显示硬字幕遮挡框」开启。
- 硬字幕识别不完整：OCR 取样框扩为以原框为中心的宽横条（至少 90% 画幅宽、上下各扩 60% 高度）；拉丁/中文 OCR 结果合并去重并按阅读顺序拼接，避免双语字幕只取其中一种；合并间隔与时长按抽帧步长动态计算；>2 小时视频降到 4s 抽帧，仍覆盖全片。
- ASR 进度卡在 12%：Whisper 模型 context 原来每个 30s 分块都重新加载/释放；改为一次加载、全分块复用会话，进度显示「语音识别 i/n」。
- ASR 生成不要求视频播放，WorkManager 后台执行；关闭对话框后画面上继续显示通用进度条并可取消。
- 无软字幕时「遮挡字幕」跳过无效模式（如只有英文时不再先切到隐藏中文），点击即有可见反馈。
- 播放器竖向手势改为上滑增大、下滑减小（音量与亮度一致）。
- 框选硬字幕时临时切 Fit 显示整帧，松手按实际 Fill 反投影；解决 Crop 裁切导致字幕下半部分框不到。
- 长视频硬字幕 OCR：>10min 1fps、>30min 0.5fps；1 小时视频覆盖全片且抽帧减半，不再只识别前 30 分钟。
- ASR：Whisper 语言改自动检测，不再强制英文；全部分块异常按失败上报，不再误报「未识别到语音」。
- 模型下载中误报「已下载」：`AsrModelManager.isDownloaded` 改为结合 DownloadManager 任务状态判断，下载中/暂停/失败均不算已下载。
- 先硬字幕再删字幕后 ASR 自动取消：`AsrWorkSelectionPolicy` 按阶段优先级选 Work，避免旧 CANCELLED 记录盖掉新排队任务。
- 硬字幕台词识别条数偏少（根因）：`FrameExtractor` 用 `OPTION_CLOSEST_SYNC` 只取最近关键帧。re.mp4 的 I 帧间隔 10.67s，500ms 抽帧反复拿到同一帧 → 92s 视频只识别出 9 句（实际约 22 句）。改 `OPTION_CLOSEST` 解码到精确时间点，并复用 retriever 避免每帧 setDataSource。
- 硬字幕列表仍出现同一句多条（用户 11-30 长截图）：`HardCueMerger` 原字符编辑距离 0.80 对长句 OCR 漂移过严；改字符 + token 双相似度、阈值 0.68，并从重复样本中选与多数相近且长度接近中位数的文本，避免把乱码拼进字幕。旧数据展示前由 `HardCueDisplay.dedupe()` 再合并，无需重跑 OCR。
- 首次 ASR 点取消后无法再用语音识别：`CANCELLED` 被当成终态，对话框只给「识别画面字幕」。改为可重试状态，确认按钮显示「重新生成」，状态文案提示可重试；进度条浮层隐藏。
- ASR 提速：Whisper native 在 debug 包也启用 `-O3`（此前 debug 走 -O0，比 release 慢数倍）；线程数由固定 4 改为按核心数最多 8；纯静音分块先做 RMS/峰值检测再跳过 Whisper。
- 语音识别停在「解码音频 0%」：`AudioExtractor.extractPcmWithProgress()` 每 250ms 上报解码比例，Worker 把 0–5% 分配给解码、5–50% 语音识别、50–100% 翻译。
- 中文字幕遮挡无效 / 挖空英文被模糊：`MixedSubtitleSplitter` 把硬字幕 OCR 的中英混排拆成 `zh`/`en`；底栏遮挡菜单补齐「隐藏中文 / 模糊中文 / 挖空练习」；`BLUR_ZH` 只模糊中文，`CLOZE` 不再模糊整行。字幕气泡中英分行显示。首轮截图仍混排的根因：`VideoPlayerScreen.visibleCue` 的硬字幕兜底直接 `Cue("", hc.text, hc.text)` 把 raw 塞进 en，绕过了拆分。
- 拖动进度条时画面跟随：`beginScrub/scrubTo/endScrub` 分段同步 ExoPlayer，拖动期间暂停 tick 回写，避免旧位置弹回。
- 硬字幕自动定位：多帧全画面 OCR → 底部文字行并集 bbox → 保存后直接开始 OCR；引导页与「⋮」高级设置均可触发。过程中画面顶部常驻「正在自动识别字幕位置…」且按钮禁用；成功后 Toast「已自动定位字幕区域，正在识别画面字幕」，随后由 OCR 进度接续提示。
- 自动定位失败根因（模拟器 re.mp4）：媒体库 `durationMs=0`（导入元数据缺失）导致 locator 直接返回 null。新增 `AutoBboxDurationPolicy.resolve()`，用播放器已解析时长兜底；实测 bbox `x=0.02, y=0.421, w=0.96, h=0.166`，成功进入 OCR。
- 双语分行兜底根因修复（用户 11-30 六图）：新增 `HardCueDisplay.cueAt()` 统一按时间取已拆分的 Cue；`VideoPlayerScreen.visibleCue` 不再绕过 `MixedSubtitleSplitter`。气泡现为英文行 + 中文行；「隐藏中文」只留英文行，中文遮挡/挖空对硬字幕生效。

验收清单：
- [x] `./gradlew :app:testDebugUnitTest :app:assembleDebug -PincludeEmulatorAbi=true --no-daemon` 成功，286/286 单测通过。
- [x] 新增/更新单测：播放生命周期 5、手势方向 2、遮挡轮转 2、硬字幕展示 3、OCR 抽帧 4、OCR 取样扩展 3、OCR 行合并 2、OCR 合并步长 1、OCR 模糊合并 5、Fit 反投影 1、遮挡框菜单 1、ASR 语言 1、ASR 进度映射 4、ASR 任务条映射 3、ASR 取消重试、ASR 下载可用性、ASR Work 选择、ASR 线程策略 1、静音跳过 2、中英拆分、遮挡 blur 分离、自动 bbox 策略、时长兜底 3。
- [x] 模拟器实测 re.mp4：CLOSEST_SYNC 只识别 9 句（I 帧间隔 10.67s）；换 OPTION_CLOSEST 后识别 140 条（抽帧回到真实时间点）。重复长句合并、取消重试、提速策略由单测覆盖。
- [x] 模拟器验收自动定位提示：`deliverables/v3.5.6-hotfix/auto_hint_verify/auto_fix3_01.png` / `_06.png` 顶部常驻提示 + 禁用按钮；`_07.png` 成功 Toast；`_10.png` 起 OCR 进度接续。自动 bbox 日志 `samples=2 -> x=0.02, y=0.421, w=0.96, h=0.166`。
- [x] 模拟器验收双语分行：`deliverables/v3.5.6-hotfix/auto_hint_verify/paused_at_25.png` 气泡英文行 + 中文行独立显示；`bilingual_hide_zh.png` 选「隐藏中文」后只剩英文行，中文遮挡生效。
- [ ] 真机：ASR 提速倍数、长视频 OCR 进度与取消、自动 bbox 对不同字幕位置的覆盖率。

## ✅ 项目正式封版（2026-11-29）

**Fern 项目已正式结项，代码冻结，停止新增功能与改动代码。最终版本 v3.5.6（versionCode 29 / versionName 3.5.6），Room DB 11 不变。**

- 最终交付：`deliverables/v3.5.6/Fern-v3.5.6-release-signed.apk`（27,632,869 字节；arm64-v8a only；v2 签名有效；SHA-256 `083b3455923142d6c9d18b40faecf41037e8f345d031646206949d4e456b7d0b`）。
- 验收结论：231 / 231 JVM 单测通过；17 张验收图 + `deliverables/v3.5.6/v3.5.6_框选修复与交付报告.md`；硬字幕框选实时红底虚线反馈、松手反投影回屏误差 ≤2px。
- 范围冻结：下方所有条目均为历史进度/历史技术债记录，**不再执行、不再排期、不再新增代码**。真机待验项仅作归档备注。
- 最终能力：本地+网络播放器（Crop 填满、长短布局切换）、绿洲 UI 与植物图鉴打卡、FSRS-4.5 复习闭环与端侧 Whisper ASR / ML Kit OCR、点词查词→收藏→复习联动全部完成。

## 📦 历史进度（原「新任务从这里开始」，2026-11-27 整理）

**v3.5.6 硬字幕框选实时反馈与 Crop 坐标修复完成（2026-11-29）**：`HardSubtitleOverlay` 新增容器像素 `liveRect`，按下即红底半透明虚线框实时跟随 dragStart/dragEnd；松手时用 `VideoBoxProjector.unprojectBoxForCrop()` 反投影整帧 bbox 入库（Crop 裁切偏移参与计算），不再把容器坐标直接存库。框选模式下 `videoGestures` 整体让位，快进/音量/亮度/单击双击不再抢手势。新增反向拖拽、竖屏 Crop 往返单测。versionCode=29 / versionName=3.5.6，DB 11 不变。

**v3.5.5 字幕气泡压扁完成（2026-11-29）**：`FloatingCueBubble` 改为 Box 布局——序号与双语横排，拖动手柄压成顶部 36×4dp 细线，⋮ 缩到右上角，去纵向图标列/多余 Spacer，16dp 圆角，高度仅由文字决定；点词查词与拖动保留。versionCode=28 / versionName=3.5.5，229 单测通过，签名包与截图在 `deliverables/v3.5.5/`。DB 11 不变。

**v3.5.4 字幕断字 / 复习页 / 生词本 / 完成页 / 框选清除完成（2026-11-29）**：`SubtitleTextLayout` 原文保留 + NBSP 保护句尾数字，气泡/字幕列表/脚本统一，点词查词保留；复习四档按钮深莫兰迪 + 1dp 描边、卡片留白压缩、进度「已复习/总数」、无画面改 TTS 纯音频兜底、完成页条件分支移除旧 SurfaceView 修穿模；生词本状态单行精简、无释义降噪、次要操作浅灰、排序胶囊 ▼；硬字幕有框时右上角「× 清除框选」+ 高级设置「重新框选/清除框选」+ 失败超时自动清框；今日目标花朵 30dp。229 单测通过，versionCode=27 / versionName=3.5.4，签名包与截图在 `deliverables/v3.5.4/`。DB 11 不变。

**v3.5.3 全局反馈审计 + CEFR 截断修复完成（2026-11-29）**：新增 `core/ui/FeedbackIndication.kt`（主题内统一水波纹 + 轻量触觉，设置开关经 `HapticPulse.enabled` 实时生效，90ms 去抖）；`HapticPulse` 3 单测。播放器切句越界补 Toast，禁止静默。设置页 CEFR 改自绘紧凑胶囊 + `ChipLayoutPolicy`（4 单测），280dp 窄屏也不截断。首页今日目标恢复花朵图标。220 单测通过，versionCode=26 / versionName=3.5.3，签名包与截图在 `deliverables/v3.5.3/`。DB 11 不变。

**v3.5.2 全局消肿完成（2026-11-29）**：撤销无障碍强制放大——主题全局 `LocalMinimumInteractiveComponentSize=0dp`；新增 `core/ui/CompactTouch.kt` / `CompactLayoutPolicy.kt` 实现「视觉紧凑 + 48dp 透明热区」分离。首页目标卡去大花盆、分类胶囊缩小、视频两列等宽（奇数补位）、滚动改为「顶部两行固定+下方滚动」；底栏/播放器/设置/生词本/复习全面紧凑化。213 单测通过。versionCode=25 / versionName=3.5.2；签名包与 5 图在 `deliverables/v3.5.2/`。DB 11 不变。

**v3.5 体验缝合完成（2026-11-29）**：播放器与生词/复习打通——收藏/听写完成弹数据流向胶囊（含可点「去复习 ->」，跳 Tab 并置顶目标卡）；播放器菜单改两级（一级 6 项，自动滚动/自动分段/编辑字幕/导入生成/硬字幕等收进「高级设置」）；首进播放器半透明引导（DataStore 一次性）。新增 `core/ui/FlowSnackbar.kt`、`feature/player/PlayerMenuCatalog.kt`、`PlayerMenuSheet.kt`、`PlayerFirstRunGuide.kt` + 8 单测；210 单测全通过。versionCode=24 / versionName=3.5.0；签名包与 7 图在 `deliverables/v3.5/`。DB 11 不变。

**v1.8.1 紧急布局修复完成（2026-11-28）**：播放页改分层——视频层独占空间（真实比例居中，横屏上下留黑边），顶部标题栏与底部当前句/控制条移至视频外黑边区并用渐变背景；视频画面内不再有标题、字幕提示、控制面板等实体遮挡，仅保留字幕层（用户需要）。控制条仍为播放/±10s/进度/全屏/⋮，深绿渐变无膏药块。versionCode=7 / versionName=1.8.1；截图 `deliverables/v1.8.1-player/`。

**v1.8 播放页重构完成（2026-11-28 追加）**：根布局移除 `verticalScroll`，视频区固定（COMPACT 300dp / MEDIUM·EXPANDED 占满左侧），分析/挖空/脚本/听力模式/倍速遮罩循环全部 BottomSheet；控制条仅保留播放暂停、±10s、进度、全屏、⋮，深绿毛玻璃 + 鼠尾草绿柔光主按钮；当前句面板无字幕提示「点击生成字幕」并带上一句/重播/下一句/挖空悬浮图标；深色弹层统一 #1E231E。145 单测通过；截图 `deliverables/v1.8-player/`（浅控制条 / 深控制条 / 深色分析 BottomSheet）。未重出 Release（本次仅要求截图）。

**v1.8.0 终极扩展完成（2026-11-28）**：五维度全部落地并按序自检——① 触觉反馈开关（默认开）+ 全局 pressScale 0.96 + 封面共享转场（AnimatedContent 淡入淡出兜底）；② 音量/亮度竖线指示器（松手 1s 淡出）+ 字幕字号小/中/大、遮罩 0–60%；③ 时段问候语 + 树叶打卡日历；④ 全局错误边界 + 优雅播放失败重试 + Dialog/BottomSheet/输入框暖深色；⑤ 知识养花：DB 9→10（plant_state / plant_collection），每 10 XP 1 滴（每日上限 10），1 滴=10 XP，满 100 升级，连续 3 天未学习枯萎，5 级开花入图鉴并随机新种子。versionCode=6 / versionName=1.8.0；截图 `deliverables/v1.8-ui/`。

> 下方各阶段标题里的「等待确认」及未勾选条目均为历史记录；项目已结项，相关遗留项仅归档留痕，**不再执行**。

**v1.7 封版完成（2026-11-28）**：媒体库标题改「绿洲」（不改全局名称、其他页面无 TopBar）；封面 Bug 根治——SAF `FileDescriptor` 优先 + `getFrameAtTime/OPTION_CLOSEST_SYNC` 多 option 回退 + 日志，mp4 不再误降级音符，仅 wav/mp3 用音符，其余用字母渐变占位；新增蕨叶矢量 adaptive launcher icon（燕麦背景 + 鼠尾草绿蕨叶），桌面图标已确认生效。Eco 分类图标、晨雾 7.2/8.4s 呼吸、完成页 11s 落叶保留。截图 `deliverables/v1.7-ui/01_home_light.png`（顶部裁切并补偿模拟器 System UI ANR 暗化，真实 re.mp4 画面可见）。README 更新到 v1.7.0 / DB 9。

**v1.6.3 全面去冗与沉浸完成（等待用户确认 3 张截图，未出 Release）**：全局 TopAppBar 关闭，状态栏透明（setDecorFitsSystemWindows(false) + enableEdgeToEdge），媒体库/复习/生词/设置均无默认顶栏；设置页改内置 24sp SemiBold 小标题；播放页顶栏改为控制层显示时半透明毛玻璃浮层。视觉细化：进度槽暖灰绿、评分按钮莫兰迪/深墨绿、分割线暖木低绿、状态字删为圆点、播放标签缩至 10sp、阴影改橄榄绿/低透明黑、晨雾光晕 7.2s/8.4s 极慢呼吸、XP 进度露珠、分类 Eco 图标、完成页 11s 落叶。三张浅色图在 `deliverables/v1.6.3-ui/`。确认后再生成 Release。

**v1.6.2 排版降噪第一阶段完成（等待用户确认浅色图，未出深色/Release）**：媒体库标题 30→24sp/Bold→SemiBold、顶部“+” 46→40dp、未选中分类胶囊透明无边框、绿色面积收敛（仅进度/按钮/选中态）、网格标题 13sp Medium + 状态 10sp 浅灰；复习完成页删除冗余英文副标题，突出“今日完成”与 XP。两张浅色图在 `deliverables/v1.6.2-ui/`。确认后再出深色图与 Release。

**v1.6.1 温室绿洲主题完成（等待验收）**：Color.kt/Theme.kt 迁移到 Greenhouse Oasis（浅 #6B8E23/#F8F6F0、深 #8FBC8F/#121612、陶土红 #C86A50、深棕/深绿弥散阴影）；Theme.kt 提供 LocalIsDarkTheme；媒体库/复习页顶部加 5% radialGradient 晨雾微光。物理微交互：pressScale 0.96（底栏/评分/导入/分类/设置/播放控件）、当前句灵动岛 spring 呼吸 1.0→1.02→1.0、评分按钮低饱和四色、全局圆角 20–24dp、播放控制条绿调毛玻璃 + 橄榄绿渐变进度。138 单测通过；Release v1.6.1（versionCode=4）构建成功。截图/APK 在 `deliverables/v1.6.1-ui/`。

**v1.6 终极开发完成（等待验收）**：底栏 48dp/20dp 图标/weight 热区；DB 9（sourceType/videoUrl，迁移 8→9 不丢数据，schema 9.json）；网络直链导入（网盘域名 Toast 拦截）+ media3-datasource-okhttp + SimpleCache 500MB 边下边播；网络云端占位、音频音符兜底、缓冲菊花、死链/文件失效提示；NetworkMonitor 离线禁用 LLM；设置页一键清理失效媒体；WebDAV 同步（拉→合并→PUT，SyncMerger 3 冲突单测 + JSON round-trip）+ 局域网 P2P（ServerSocket JSON 服务 + ZXing 二维码 + ML Kit 扫码，只传 JSON）。138 单测通过；Release v1.6.0（versionCode=3）构建成功。截图/APK 在 `deliverables/v1.6-ui/`。

**v1.5 真实落地完成（等待用户验收）**：DB 7→8（folders 表 + media_items.folderId/lastPlayedAt，旧数据全保留，schema 8.json）；MediaRepository/ViewModel 接真实最近播放、双列网格、分类胶囊、新建分类、长按移动/删除；XP/连胜 DataStore + XpManager（复习 Good +4、听写全对 +10）；播放页 XP 灵动岛、收藏心跳 + 轻量操作行；复习页答案弹性展开、环形进度、完成页（真实 XP）；enableEdgeToEdge + 各页安全区；底部导航改 Instagram 极简纯图标（选中实心/未选中线性灰、无标签/底块/阴影、点击弹性缩放）。133 单测通过，assembleDebug/installDebug 成功；模拟器验证迁移不丢数据、分类移动、Edge 安全区；截图 `deliverables/v1.5-ui/`（浅/深 + 拼图）。

**v1.4 静态 UI 出图完成（等待用户确认排版，未接逻辑）**：基于 v1.3 极简基调，独立 debug 预览 `app/src/debug/java/com/vidlingo/app/debug/v14/V14Screens.kt` + `V14GalleryActivity`；媒体库改「继续学习」超宽主卡 + 2 列 LazyVerticalGrid + 每日目标渐变进度条 + 打卡日历弹窗 + 无播放欢迎卡；播放页加听写完美拼写 XP 灵动岛、收藏心跳动画 + "+1"；复习页加 AnimatedVisibility 答案展开、环形进度、AnimatedContent 今日完成结算页。浅色 6 图 + 深色 4 图 + 拼图在 `deliverables/v1.4-ui/`。假数据、假状态（XP/连胜/目标未接 DataStore/Room）。编译安装成功，截图无 ANR/无溢出。确认后再移植正式页接真实逻辑。

**当前进度**：**v1.2 UI 设计系统重构 + 视觉精修完成，等待最终验收**。不改业务逻辑；128 单测全通过；`assembleRelease` 成功（20.26 MiB）。精修引入 `material-icons-extended`（Compose BOM 管理版本），播放控制条极简、媒体库/复习/生词/设置细节打磨。截图在 `deliverables/v1.2-ui-refine/`（重点页面浅/深），初版截图仍在 `deliverables/v1.2-ui/`。

**v1.2 视觉精修已完成**：
- [x] 引入 `material-icons-extended`，播放/暂停/±10s/全屏/更多全部使用 Rounded 真图标。
- [x] 播放控制条：仅保留居中放大播放/暂停、两侧 ±10s、右上全屏与更多菜单；倍速/遮罩/脚本/导入字幕/分析/听写/未掌握词/重播/下一句/单句循环收进 ⋮；按钮无底色仅图标阴影；进度圆点 12dp；当前句与翻译居中；分析卡改半透明黑毛玻璃；盲听工具栏改整体胶囊。
- [x] 媒体库：渐变从底部 50% 起、角标胶囊+1dp 描边、卡片去阴影纯平、标题加大加粗。
- [x] 复习：评分按钮 45% 透明马卡龙色 + onSurface 文字、片段圆角 16dp、问题上下留白加大。
- [x] 生词：字母块 40dp、单词 20sp、词性灰色独立、排序/跳转/详情去边框。
- [x] 设置：主题与 CEFR 选择器去边框用底色、禁用态保存 Key 透明、测试按钮 48dp/12dp 圆角。

**v1.2 UI 重构已完成**：
- [x] 新建 `core/ui/theme/{Color,Type,Shape}.kt`：Indigo #4F46E5 主色、Amber #F59E0B 强调、浅色 #F8FAFC / 深色 #0F172A；卡片 16dp、按钮 12dp、输入 8dp；Display 24 / Title 20 / Body 16 / Label 12；英文词条圆体优先（系统不支持时回退 sans）。
- [x] `Theme.kt` 全局接入 colorScheme / typography / shapes，所有页面自动生效。
- [x] 播放页：状态栏隐藏、顶部渐变遮罩；控制条与工具栏播放 2.8s 后淡出、点击画面中部唤回；半透明毛玻璃控制条、加粗 4dp 可拖动进度条与放大圆点；字幕去黑底改强阴影；遮挡色块改 #334155 圆角；分段按钮与卡片化学习面板；分析卡片带圆角/阴影浮层。
- [x] 导航改为 `NavHost` + fade 转场，底部/侧边导航图标选中弹跳；ReviewViewModel 提到 Activity 作用域修复 NavHost 内 Hilt 注入。
- [x] 媒体库：16dp 卡片、ContentScale.Crop 封面、底部渐变、双语/无字幕/ASR 角标、时长、4dp 底部进度、ExtendedFAB 主色。
- [x] 复习页：600dp 居中卡片、圆角片段区、Again/Hard/Good/Easy 红/橙/绿/蓝等分按钮；生词本圆形字母块 + 词性/IPA/释义 + 矢量空态；设置页分组标题主色竖条。
- [x] 列表 `AnimatedVisibility` 淡入；无新增依赖；icons-core 不提供 Pause/Replay/Forward 圆体图标，播放键用 Rounded.PlayArrow，快退/快进用文字标签，未引入 icons-extended。

**v1.1 收尾（APK 瘦身与打包配置）已完成**：
- [x] `packaging.jniLibs.excludes` 默认排除 `x86` / `x86_64` / `armeabi-v7a`，仅保留 `arm64-v8a`；`-PincludeEmulatorAbi=true` 时临时保留 x86_64 供模拟器联调。CMake 仍按 arm64-v8a + x86_64 编译。
- [x] release 开启 `isMinifyEnabled=true` / `isShrinkResources=true`；`proguard-rules.pro` 保留 JNI `WhisperJni`、Room、Hilt、WorkManager、Media3、ML Kit、Retrofit 的反射边界；构建无缺失规则错误。
- [x] 体积：release 60.9 MiB → **20.16 MiB**；debug 72.7 MiB（旧配置）；native 从 46.2 MiB 降至 14.0 MiB（仅 arm64）。
- [x] 验证：128 单测通过；x86_64 release 验证包（同混淆规则）在模拟器打开正常、视频画面可见、tiny 模型 ASR 跑通并生成 JFK 英文 Cue（`source=ASR`），字幕层与脚本面板正确显示；模型下载入口与 tiny 已下载状态保留，模型未入 APK。
- [x] `versionCode=2` / `versionName=1.1.0`；README 已同步；release 合并清单无 debug 接收器。

**v1.1 第 2 段（模块 12 Whisper ASR 兜底）已完成**：
- [x] whisper.cpp 源码 + CMake/NDK 26.3.11579264，JNI `WhisperJni.transcribe()`；x86_64/arm64-v8a 两个 ABI 均编译通过。
- [x] `AsrEngine` 接口；DownloadManager 下载 tiny/base/small 到 app files，不入 APK；首次使用弹窗提示本地处理、不传云、耗时。
- [x] `MIGRATION_6_7`：cue 表加 `source` 列（默认 SUBTITLE）；原因是 ASR Cue 需标记来源并与外挂字幕区分。旧行不改、不清库。
- [x] WorkManager：全片 PCM16k mono → 30s 分块 → Whisper → 20 句/批 LLM 翻译 → 双语 Cue 写 DB（`source=ASR`）；进度显示与可取消。
- [x] 无外挂字幕时打开播放器加载 DB Cue；字幕层与脚本面板可显示，复用分析/听写/挖空链路。
- [x] 模拟器 x86_64 JNI 跑通：tiny 模型解析 JFK 11s 音频，日志 `whisper_full code=0 segments=1`，生成英文 Cue。10 分钟 base 模型性能标为真机待验（模拟器 11s 音频耗时约 63s）。

**v1.1 第 1 段已完成**：
- [x] `FrameExtractor` / `AudioExtractor` 接口与 MediaMetadataRetriever / MediaExtractor+MediaCodec 实现；JVM fake 单测 + 重采样/时间策略单测。
- [x] `MIGRATION_5_6`：新建 `hard_cue` 表 + `idx_hard_cue_media` / `idx_hard_cue_media_time` 索引；原因是 2fps OCR 结果需按媒体/时间查询与播放遮挡，不改旧表、不清库。
- [x] DataStore 记录每视频归一化字幕 bbox；播放页拖框选区；WorkManager 2fps 抽帧、ML Kit v2 拉丁+中文 OCR、相邻同文本合并与 bbox 并集、WorkInfo 进度。
- [x] `projectBox` 正确处理黑边/缩放；竖屏、横屏、全屏遮挡截图已输出。
- [x] PlayerController 接口暂缓（用户允许）；当前仍通过 PlayerViewModel 收口播放器实例。

**v1.0.0 封版清单**：
- [x] `versionCode=1` / `versionName="1.0.0"`；`aapt dump badging` 已核对。
- [x] `assembleDebug` 成功；107 单测通过。
- [x] `README.md`：项目简介、构建说明、Word Atlas CC BY 4.0、免责声明（纯本地 / 不提供视频源 / 用户自填 Key）。
- [x] 稳定 APK 已归档至 `deliverables/v1.0.0/`。
- [x] Phase 5 v1.1 两段均已完成；等待最终复盘。

**Phase 4 第 2 段（模块 10）已完成**：
- 生词列表：底部导航「生词」入口；下拉切换最近添加 / 到期复习 / 字母序 / 出现次数；每词显示释义/IPA、出现集数、总次数、最后位置（点击跳转）；空态文案按指令实现。
- 单词详情：跨集句子合并 + 词级片段播放；音标/释义取最近一次成功 `SentenceAnalysis.words`；SRS 卡片显示 due/stability/reps/state；「忘记这个词」重置为 NEW 并清空复习记录。
- 听力盲区：按 `confusionType` 聚合，洞察文案含占比（如“你最常听错的是 th 音（占比 40%）”）+ 进度条；点击类型展开原词 vs 输入词、原句与回放。
- DB 升到 **5**：`MIGRATION_4_5` 只加列、不清数据；`word_entry.lastStartMs/touchedAt` 支撑最后出现位置跳转与最近添加排序，`listening_blind_spots.mediaItemId/contextSentence/clipStartMs/clipEndMs` 支撑盲区明细回放；IPA 只改 JSON 解析，不是升版原因。schema `5.json` 已导出；迁移链 1→2→3→4→5 不可跳级。
- 单测新增：跨集同词合并、盲区聚合占比、排序、SRS 选卡、迁移 4→5、IPA 解析；全量 98 通过。

**Phase 4 第 3 段（模块 13）已完成**：
- 设置页保留学习分组；数据分组新增导出/导入备份、分析缓存勾选（默认关）、导入确认弹窗。
- JSON 备份包含媒体 URI（不含视频文件）、WordEntry（含 tokenizerVersion）、ReviewCard 全字段（含 FSRS）、SentenceAnalysis（可选）、设置（CEFR/保留率/主题）、空 notes、盲区记录；**不含 API Key**。
- 冲突策略：同 ID 卡按 `lastReviewAt` 取新；同 ID 媒体保留本地字段但同步更大的 `lastPositionMs`；新卡直接插入；WordEntry 按 `tokenizerVersion` 取新；分析缓存按 `createdAt` 取新；盲区按 `lastAt/count` 取新。3 种指定场景 + 媒体/词/盲区单测均通过。
- SAF OpenDocumentTree 导出，文件名 `vidlingo_backup_yyyyMMdd_HHmmss.json`；导入前确认文案按指令。
- 全新环境恢复测试通过：10 卡 / 5 词 / 3 视频 / 1 盲区 → 导出 → 卸载重装空态 → 导入 → 全部恢复；视频 URI 存在但无权限时播放器显示“请重新授权视频访问权限”。
- **本次未升 DB 版本**（仅 DAO 查询 + JSON 编解码 + UI，无表结构变化）。

**关键约束**：
- Room DB 版本 **7**，schema `1.json`~`7.json` 已导出；迁移链 1→2→3→4→5→6→7 不可跳级、禁止清数据。下一个模块若需新表，写 `MIGRATION_7_8` + 迁移单测。
- 真机待验：Whisper ARM64 native 链路、base 模型 10 分钟视频 <5 分钟、实际音频识别准确率与翻译质量。
- 合作规则：一次只做一段；UI 先 Preview；耗时操作 IO 线程；网络超时/重试/缓存；每模块先写单测 + 验收清单；冲突先列备选待确认；完成后停止。
- **每次 Migration 必须在交付时说明“改了什么、为什么”**，不能让迁移链变成黑盒；模块 13 若再升版，同样要求。仅改 JSON 解析/非表结构不升版。
- FSRS-4.5 已定稿，后续 Phase 不再改 SRS 算法；`gap` 只服务挖空打分，掌握判定走 `MasteryPolicy`。
- 打包约束：默认 APK 只含 arm64-v8a；x86_64 模拟器联调必须带 `-PincludeEmulatorAbi=true`，否则 JNI/ASR 不可用。release APK 未签名，分发前需配置签名。
- 验证命令与工具链见下方「本机工具链备忘」；模块 10 验收时 AVD `vidlingo_x86` 已启动并设为 1080x2340，触控注入不稳时用键盘 Tab/DPAD 导航。

---

## 第 0 步遗留（第 0 步验收通过，2026-11-26）

- [x] 模块 1（MediaItem）落地时，在同一提交中完成以下 5 项，然后勾掉本条：
  - [x] 删除 `app/src/main/java/com/vidlingo/core/database/DbBootstrapEntity.kt`
  - [x] 从 `@Database(entities = [...])` 中移除 `DbBootstrapEntity::class`
  - [x] 新增 `MediaItem` 实体
  - [x] DB 版本仍保持 1（应用未发布，无需迁移）
  - [x] 重新导出并同步更新 `app/schemas/` 下的 schema JSON（现仅 `media_items` 表）

## 本机工具链备忘

- 运行 `gradlew` 必须显式设置环境变量：
  `JAVA_HOME=C:/dev-tools/jdk/jdk17.0.21_0`
  说明：`local.properties` 的 `org.gradle.java.home` 对 Gradle 有效，但 wrapper 启动 JVM 之前就需要 `JAVA_HOME`，二者不可互相替代。
  示例：
  ```bash
  JAVA_HOME="C:/dev-tools/jdk/jdk17.0.21_0" ./gradlew :app:testDebugUnitTest :app:assembleDebug
  ```
- Android SDK 通过 junction 复用本机已有组件：
  - `%LOCALAPPDATA%\Android\Sdk\platforms\android-34` → `C:\dev-tools\plat\android-34`
  - `%LOCALAPPDATA%\Android\Sdk\build-tools\34.0.0` → `C:\dev-tools\bt\android-14`
  换机器或重装 SDK 时需重建 junction（PowerShell）：
  ```powershell
  $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
  New-Item -ItemType Junction -Path (Join-Path $sdk 'platforms\android-34') -Target 'C:\dev-tools\plat\android-34' -Force
  New-Item -ItemType Junction -Path (Join-Path $sdk 'build-tools\34.0.0') -Target 'C:\dev-tools\bt\android-14' -Force
  ```
  对应版本：Android 平台 API 34，build-tools 34.0.0；JDK 17。

## 当前状态

- [x] 第 0 步：骨架 / 依赖 / 包结构 / 单测 / APK 验收通过。
- [x] 第 1 步：Phase 1（播放 + 字幕 + 遮盖 + UI 规范）代码完成；31 个 JVM 单测通过，assembleDebug 成功。
- [x] 模拟器验收（Android 14 x86_64 AVD `vidlingo_x86`）：导入 flower.mp4 与用户提供的 re.mp4，重启后 URI 权限仍有效、卡片可播；手动 SRT 导入后双语字幕贴在视频底部；COMPACT 单列、MEDIUM 网格+左右分栏、EXPANDED Rail+三栏；横屏/竖屏视频均按真实比例不裁切；旋转后仍在播放页且播放位置保留；全屏进出与字幕位置正确；深色模式与 1.3x 字体无溢出。
- [x] 模拟器验收中修复：控制条两行避免 COMPACT 溢出、面板文字在深色视频页改白色、字幕选择器 MIME 改 `*/*`（SRT 可被选中）、MEDIUM/EXPANDED 补控制条、用保存 MediaItem ID 替代保存对象以保旋转状态、缩小控制按钮字号保证标签完整。
- [ ] 真机待验（不阻塞第 2 步）：A-B 循环误差 <100ms、字幕跟随 <50ms、1080p 连续 30 分钟流畅。用户有真机时补测，结果单独反馈。
- [ ] 本机无 BIOS 虚拟化：ARM64 镜像无法在 x86 主机启动；已安装 x86_64 镜像并用软件/宿主加速启动 AVD。

## Phase 1.5：目录树授权 + 字幕自动匹配（第 2 步完成后单独投喂指令）

- [ ] 用 `ACTION_OPEN_DOCUMENT_TREE` 授权视频所在目录树。
- [ ] 授权后 `SubtitleAutoMatcher` 在同目录扫描 `视频名.srt` / `.zh.srt` / `.en.srt` / `.vtt` / `.ass`。
- [ ] 首次进入媒体库弹一次性引导，说明「授权目录可自动匹配字幕，不上传」。
- [ ] 拒绝授权时回退手动导入，不反复弹。
- 当前状态：维持手动导入兜底；第 2 步照常进行。

## 折叠屏（维持当前方案，不新增依赖）

- 不引入 `androidx.window:window-info`，继续用宽度断点降级为 EXPANDED。
- 保留三条约束：代码注释预留 WindowInfoTracker 接入点、`isFolded` 参数预留、本 TODO 条目保持。
- [ ] 有折叠屏真机且确认新增依赖后再细化铰链监听。

## 第 2 步 · 第 0 小步：LLM 配置 + 网络层骨架（完成，等待确认）

- [x] 设置页新增 LLM 配置分组：API Key（密码输入 + 显示/隐藏切换）、Base URL（默认 `https://api.openai.com/v1`）、模型名（默认 `gpt-4o-mini`）、测试连接按钮。
- [x] API Key 用 `androidx.security:security-crypto:1.1.0-alpha06` 的 `EncryptedSharedPreferences` + Keystore 存储；Base URL / 模型名用 DataStore。
- [x] Key 只显示前 4 后 4（`skTE***abcd`）；网络日志中 Authorization 固定为 `Bearer ****`；Logcat 搜索完整 Key（前 8 位）结果数为 0。
- [x] OkHttpClient 单例：connect 10s / read 60s / write 30s；debug 脱敏日志拦截器；重试拦截器（网络错误/5xx 最多 3 次，1s/2s/4s 退避，4xx 不重试）。
- [x] Retrofit 运行时可变 baseUrl（变化时重建）；`LlmService.chat()` + ChatRequest/ChatResponse/Message DTO；自研 `JsonConverterFactory`（用 org.json，未引入未列出的 JSON 库）。
- [x] 错误映射密封类 `LlmError`（NetworkError / AuthError / RateLimit / ServerError / ParseError）+ `isRetryable()`。
- [x] 单测：超时 3 项断言、退避 1/2/4s + 4xx 不重试、错误映射 7 类、Key 脱敏 3 例，共 4 个网络用例通过（全量 35 用例）。
- [x] 模拟器验证：配置杀进程重开仍在；本地 mock 服务返回 200 显示绿色对勾 + 560ms；错误 Key 返回 401 显示「认证失败」且仅 1 次请求（无重试）。
- 测试基础设施（仅 debug）：`app/src/debug` 允许明文连本机 mock、提供 `DebugConfigReceiver` 便于自动化写配置；release 不含。
- 说明：切换“显示”仅作用于尚未保存的输入；已保存的 Key 永不完整呈现。
- 备选（未采用）：Gson / Moshi 作为 JSON converter 会新增依赖，当前用 org.json 自研 converter 以满足“不引入未列出的重型依赖”。

## 模块 5 前置约束（用户第 0 小步验收追加）

- [x] `DebugConfigReceiver` 改 `android:exported="false"`，action 改为应用专属前缀 `com.vidlingo.app.DEBUG_CONFIG`。
- [x] `JsonConverterFactory` 加固：剥离 ```json 围栏、提取第一个 `{` 到最后一个 `}`、字段缺失/类型不符用 opt* 兜底；已加单测。
- [x] `LlmRepository` 明确不做缓存，只负责发请求 + 错误映射；缓存由模块 5 的 `SentenceAnalysisDao` 负责。
- [ ] **release 构建前确认 `DebugConfigReceiver` 已被 build type 隔离，不进入 release 包**（已放 `app/src/debug`，发布前复核合并 manifest）。

## 模块 5：句子分析 + 缓存 + 批量预分析 + 点词查词（完成，等待确认）

- [x] `SentenceAnalysis` / `CueEntity` 实体 + DAO；`cue.en` 上 `idx_cue_en` 索引已导出到 schema。
- [x] 缓存优先：`MD5(sentence.trim().lowercase())` 命中 SUCCESS 直接返回；PENDING/FAILED 会重新请求；失败存原始返回。
- [x] 固定 system prompt + `response_format=json_object`；解析用 `extractJsonObject` 兜底围栏/前后文字/字段缺失。
- [x] 点句分析 UI（字幕点击 / 分析按钮）与分析卡片；点单词查词 + `otherOccurrences` 最多 5 条 + 点击跳转播放。
- [x] 失败：网络错误由 OkHttp 拦截器 3 次退避；4xx/Auth 不重试；离线显示「离线，联网后重试」+ 重试按钮。
- [x] 批量：导入字幕后自动 `WorkManager` 入队；`Semaphore(3)` 并发；`setProgress` 上报并在播放页显示进度。
- [x] 分批策略：每 100 句一个 `OneTimeWorkRequest`，完成后入队下一批（每批远低于 10 分钟限制）；不使用 `setExpedited` 以免配额受限；已 SUCCESS 的句子缓存命中自动跳过，实现断点续跑。
- [x] 单测：39 个全部通过，其中新增 3 个分析 JSON/hash 用例；畸形 JSON 容错另有 1 个网络层用例。
- [x] 模拟器验证：同句两次分析 Logcat 为 `network call 1 / cache hit 1 / parse failed 0`；100 句进度截图 6% → SUCCEEDED；离线截图显示「离线，联网后重试」。
- 调试辅助（仅 debug）：`useLocalMockConfig`、`clearCurrentCache` 按钮，用于自动化验收；release 不含。
- 说明：为 JVM 单测引入 `org.json:json` **testImplementation**（仅测试classpath，不进 APK）；运行时仍用 Android framework 实现。

## 模块 4 + 7（完成，等待确认）

- [x] `core/mastery/UserMasteryProvider.kt` + 默认实现 + 常量（GAP_UNSEEN=0.8 / GAP_SEEN_NO_SRS=0.5）；Hilt 绑定已由默认实现替换为 `SrsUserMasteryProvider`。
- [x] 模块 4：ClozeGenerator（功能词黑名单、5 条权重常量、top-k、相邻不遮、70+ 短语整体遮、轻量词形归一）、三态渐进提示、点击记失败进 SRS。
- [x] 模块 7：ReviewCard + SM-2（Again0/Hard3/Good4/Easy5，ef 下限 1.3，1/6/interval*ef，q<3 重置）、四档评分 UI、到期数量、片段播放、收藏来源。
- [x] 片段边界：比例估算 + 200ms 余量 + clamp + 600ms 下限居中扩展；句子卡使用整句 cue。
- [x] 54 个单测通过；20 句挖空人眼检查记录已输出（全部命中短语或实词，详见最终交付说明）。
- [x] 模拟器验证：收藏 world 后复习页显示「今日到期 1 张」、单词卡与四档按钮；片段播放器已接入。
- 待优化（真机）：片段播放误差 <200ms 需真机测量；挖空 hover 三态在真机手感需人工确认。

## 补充验证：无短语句子的单字难词

- [x] 10 句不含任何短语的普通英文句子，10/10 挖中的是单字实词（名词/动词/形容词/副词），无功能词、无短语，达到「至少 7 句」要求。
- 结论：无需调权。测试集中没有短语，`isPhrase` 固定 1f 的短语候选未触发；`difficulty/userGap/pos` 正常选出内容词。
- 部分句子选中的词与直觉预期不同（如 `curious` 而非 `astronomer`），但同为高分难词，属于多解正常情况；未改代码。

## 技术债

- [ ] **userGap 权重校准**：当前用户无 SRS 记录，`DefaultUserMasteryProvider` 对所有非基础词返回 0.8，`SrsUserMasteryProvider` 依赖真实复习数据；Phase 3 完成后用真实数据验证 `ClozeWeights.USER_GAP = 0.40f` 是否合理，并记录调整前后对比。
- [ ] **短语 vs 单字难词权重平衡**：本轮验证 10/10 命中单字难词，暂不调权；Phase 3 真实数据后若出现短语压过单字的情况，记录调整前后对比。

## 第 2 步整体收尾（2026-11-26）

- [x] Phase 2 完成：第 0 小步 + 模块 5 + 模块 4 + 模块 7 全部交付并验收通过。
- [x] 全量单测 55 个通过：第 0 小步网络层 5；模块 5 解析/JSON 3；模块 4 挖空 6；模块 7 SM-2 6 + 片段边界 4；Phase 1 既有 31。
- [x] 第 2 步总体验收清单已输出给用户。
- [x] 第 3 步第 1 段：模块 6 听写完成，61 单测通过，assembleDebug 成功。

## 第 3 步 · 模块 6 听写（第 1 段完成，等待确认）

- [x] 三态状态机 PLAYING → INPUT → RESULT；原片 cue start/end 播放 1-3 遍，间隔 0.6s、句末静音 0.3s，`PlaybackParameters(speed, pitch=1f)`。
- [x] 填空听写复用 ClozeResult；整句听写不显示原文；UI 切换。
- [x] TokenStatus/TokenResult；tokenize（保留缩写、小写、去标点）；LCS 对齐 + 就近配对；编辑距离阈值 SPELLING；6 类混淆规则 PHONETIC；MISSING/EXTRA。
- [x] 逐词染色与行内反馈：正确词 + 🔊 片段播放 + 原因 + 音标；错误词自动进 ReviewCard（source=dictation）；PHONETIC 写入 `listening_blind_spots`；连续 3 次全对由 DataStore streak 标记移除。
- [x] 键盘：INPUT 态不拦空格，Ctrl+Space 重播、Shift+Space 慢速、Tab 显隐答案、Enter 提交/下一句、Esc 退出。
- [x] 模拟器验证：输入 `I sink so` 对 `I think so`，sink 标橙色 PHONETIC，显示「th 咬舌，不是 s · 音标:θ」；复习页到期从 1 张变 2 张，错误词进入生词本。
- [x] DB 1→2 迁移：`review_cards.source` + `listening_blind_spots`，未清数据升级成功，媒体/字幕/卡片数据保留；schema 1.json/2.json 均已导出。
- 技术冲突说明：模块 6 新增表必须先做 1→2；原计划模块 7 FSRS 的 1→2 顺延为 **2→3**，待用户确认。备选：① 当前方案（推荐，保留真实迁移链）；② 将听写表塞进 1 的 schema 后清库（违反禁止清数据）；③ 模块 7 合并进同一个 1→2 迁移（需重做已交付的迁移）。
- 模拟器修复：SAF 权限失效时 `displayName`/`readText` 不再崩溃；ExoPlayer 操作改回主线程。

## 第 3 步 · 模块 7 升级 FSRS-4.5（第 2 段完成，等待确认）

- [x] 用户已确认版本链：1→2 听写（已交付不重做），FSRS 顺延为 **2→3**；禁止清数据。
- [x] 前置确认：schema `2.json` 含 `listening_blind_spots`；`3.json` 中该表未变，`review_cards` 仅多出 stability/difficulty/reps/lastReviewAt 四列。
- [x] `core/srs/FsrsWeights.kt`：17 权重 w0-w16 常量 + fsrs4anki/ts-fsrs 来源注释 + `trained()` 重训入口（未来换权重不改算法）。
- [x] `core/srs/Fsrs.kt`：S₀/D₀、R(t,S)、I=9S(1/r-1)、next S（recall/forget）、D 均值回归、四档评分调度。
- [x] `core/srs/Sm2ToFsrs.kt`：SM-2→FSRS 推导注释（S=I、D 双锚点线性插值、lastReviewAt 反推、reps/lapses/state/dueAt 保留）。
- [x] `Migrations.MIGRATION_2_3`：加 4 列 + 逐卡回填；SM-2 旧列保留为历史快照；`AppModule` 注册完整迁移链。
- [x] 迁移单测：5 张卡（NEW / LEARNING(Again) / REVIEW(Good) / HARD 后 / AGAIN 后）+ SQL 级代理测试（4 ALTER + 5 UPDATE）；断言 dueAt/lapses/state/SM-2 快照不丢。
- [x] FSRS 单测：四档 × 新卡/旧卡、目标保留率 0.8/0.9/0.95 间隔递减、7 天模拟分布、遗忘后 S≤原值、难度序。
- [x] 设置页新增「复习调度（FSRS）」目标保留率滑块 0.80–0.95，默认 0.90，DataStore 持久化；`SrsRepository.grade` 读该值调度。
- [x] 模拟器验证：覆盖安装 v2→v3 未清数据，媒体库 flower.mp4 卡片与复习页「今日到期 2 张 / world」均保留；无崩溃；滑块显示 0.90。
- [x] **曲线已按用户决策 A 切换为 FSRS-4.5 官方公式**（2026-11-27）：`R(t,S)=(1+19t/81S)^(-0.5)`、`I=(81/19)S(r^(-2)-1)`，常量 `CURVE_FACTOR=19/81`、`CURVE_DECAY=0.5` 标注 ts-fsrs 来源。旧 4.0 曲线已废弃。
- [x] 17 权重经核实原本就是官方 4.5 值（w5=1.2298，来源 URL 保留），未改动权重。
- [x] 迁移表不受曲线影响：`Sm2ToFsrs` 不经过遗忘曲线，且 R(S,S)=0.9 在两条曲线下都精确成立；5 卡 S/D/dueAt 全部不变。
- [x] 单测新增：R(6,6)/R(10,10) ∈ 0.89..0.91、R(12,6)≈0.825、I(10,0.8)∈23.9..24.0、I(10,0.95)∈4.6..4.7；保留 `I(S,0.9)=S` 断言。全量 73 单测通过。
- [x] 模拟器覆盖安装复核：复习页「今日到期 2 张 / world」与视频缩略图保留；滑块 0.90→0.94，`force-stop` 重开后仍为 0.94（持久化通过），已恢复默认 0.90。
- [ ] 待真机验证：FSRS 间隔体验、保留率调节后的复习负荷（不阻塞）。

## 第 3 步 · 模块 8 三档模式（第 3 段完成，Phase 3 收尾）

- [x] `core/model/ListeningMode.kt` 三档枚举；`feature/player/ListeningModeController.kt` 纯决策逻辑（盲听遮罩强制 NONE、字幕显隐、0.75x）。
- [x] per-video 模式偏好存 DataStore（`listen_mode_<mediaId>`），杀进程重开仍恢复上次模式。
- [x] 顶部 `SingleChoiceSegmentedButtonRow` 三档工具栏；COMPACT/MEDIUM/EXPANDED 均在视频上方固定高度，全屏为叠加层，不参与视频布局计算。
- [x] 字幕 overlay 在视频容器内，隐藏只是不绘制，视频区域尺寸不变；三档切换无 Layout 跳动。
- [x] 遮罩/倍速保存恢复：进入盲听存旧值并强制 NONE/0.75x，切出恢复；改为同步 `changeMode` 修正快速连点导致恢复值被覆盖的问题。
- [x] 盲听专属：重播 / 下一句 / 单句循环开关；键盘 Space 按档分流（盲听=重播+切验证，验证=显隐字幕，精听=播放暂停）。
- [x] 单测：ListeningModeController 4 例；全量 77 通过，assembleDebug 成功。
- [x] 模拟器验证：三档切换字幕显隐正确；盲听遮罩 NONE 且 0.75x，切出恢复 HIDE_ZH/1.0x；杀进程重开仍是盲听且 0.75x；暂停在同一 cue 上切档，视频帧与当前句不变（位置不丢）。
- 排查记录：一次 ANR 出现在媒体库且系统日志显示 system_server 锁竞争，强制停止重启后消失，判定为模拟器瞬态（非应用主线程阻塞）。

## Phase 3 完成（2026-11-27）

- [x] 第 3 步三段全部交付：模块 6 听写 → 模块 7 FSRS-4.5 升级（1→2 听写迁移、2→3 FSRS 迁移）→ 模块 8 三档模式。
- [x] 全量 77 单测通过：Phase 1+2 基线 55；模块 6 听写 5；模块 7 FSRS 核心 10（FsrsTest 7 + Sm2ToFsrsTest 3）+ 迁移 3；模块 8 三档 4。
- [x] 第 3 步总体验收清单已输出给用户。等待第 4 步指令。

## 第 4 步 · 第 0 小步 + 模块 9（第 1 段完成，等待确认）

### 词表来源决策（用户确认选方案 1：开放授权数据）
- [x] CEFR asset `app/src/main/assets/cefr_levels.json`（7330 词，111KB）。来源：Word Atlas contributors（github.com/designfuchen/word-atlas，CC BY 4.0）；功能词由项目内置 CEFR_BASIC/HIGH_FREQUENCY 补齐。来源与协议写在 `CefrLexicon.kt` 文件头与 JSON 的 `_source`/`_license` 字段。
- [x] 词形归一化（复数/过去式/进行/不规则）+ 100 常见词覆盖率单测通过（>90%）。Oxford 5000 因 OUP 版权未内置。

### 第 0 小步
- [x] `WordEntry` / `DensityBucket` 两表合并为 **MIGRATION_3_4**（schema 4.json 已导出），迁移单测造 3 视频旧数据断言新表为空、旧表不丢；模拟器覆盖安装 v3→v4 后 flower.mp4 卡片保留。
- [x] `VocabularyWorker` 计算词频与 30 秒难度桶，chain 在句子分析链最后一环之后；`TOKENIZER_VERSION=1`，规则变更自动重算；字幕替换按 mediaId 先删后插。

### 模块 9
- [x] `MasteryPolicy`：REVIEW && reps>=3 && stability>=7d；gap 只服务挖空打分；基础词归「认识（未复习）」不进未掌握清单。
- [x] 热力图：读取 DensityBucket，绿/黄/红三段阈值，点击 seek 到桶起点；COMPACT/MEDIUM/EXPANDED 三档截图验证。颜色阈值抽成纯函数单测。
- [x] CEFR 高亮：B1 绿 / B2 橙 / C1+ 红；用户水平存 DataStore，设置页 A1-C2 选择器（默认 B1）；脚本视图时间戳+双语+高亮+当前句高亮+已掌握置灰，点击词复用点词查词。
- [x] 脚本视图：COMPACT/MEDIUM 全屏 ModalBottomSheet，EXPANDED 右侧面板；点击任意行 seek。
- [x] 未掌握词清单：按次数降序，过滤已掌握与 CEFR_BASIC，一键/单个加入 SRS（source=vocabulary）。
- [x] 全量 83 单测通过；模拟器截图：三档热力图、脚本高亮、未掌握词清单、设置页水平选择。
- 修复：脚本视图深色背景对比度；未掌握词弹窗不透明背景；热力图桶间加间隔避免视觉合并。

### 待办（第 4 步后续）
- [x] 第 2 段：模块 10 生词本 + 跨集统计 + 听力盲区（98 单测通过，截图见 `deliverables/phase4-2/`）。
- [x] 第 3 段：模块 13 设置与数据备份（JSON 导出/导入 + 冲突策略；107 单测通过，截图见 `deliverables/phase4-3/`）。

## 播放页小鹦式重构 · v2.2 打磨（2026-11-28）

- [x] 底栏歧义：播放页全局底栏/侧栏始终隐藏（`showNavigation=false`）；顶栏淡出时左上角常驻 30dp 半透明返回按钮。全局 Instagram 底栏补 10sp 文字标签（媒体库/复习/生词/设置）。
- [x] 长视频布局 A 去重：三层控制区第三层只保留逐句复读 / AB 复读 / 遮挡板 / 倍速；跳过空白、字幕模式移入「播放工具」BottomSheet，入口不丢。
- [x] 字幕列表自适应：`LazyColumn` item 改为 `wrapContentHeight`，行距 1dp、内边距收紧，当前句高亮背景紧贴文字；自动居中仍用 72dp 估算高度。
- [x] 兼容验收：竖屏短剧布局分别播放竖屏（720×1280）与横屏（960×540）源；设备横屏下竖屏源按比例居中留黑边，控制区无重叠。
- [x] 全量 150 单测通过；`versionCode=11` / `versionName=2.2.0`；截图与 Release 在 `deliverables/v2.2-ui/`。

## 设置页视觉重构 · v2.3（2026-11-28）

- [x] `SettingsScreen.kt` 整体重写：5 个 20dp 圆角纯色卡片分组（外观与交互 / 学习设置 / LLM 配置 / 数据同步 / 备份与恢复），标题在卡片外 12sp 浅灰；卡片间距 24dp；滚动区补 `navigationBarsPadding()`。
- [x] 按钮降噪：`测试连接`/`立即同步`/`导出备份` 改主题色胶囊（宽度随文字），其余改 TextButton；`一键清理失效媒体` 用陶土红 #C86A50。
- [x] 输入框改无边框浅灰底（深色 #293029）+ 12dp 圆角，聚焦才浮现主题绿细边；Switch 开启鼠尾草绿、关闭浅灰；Checkbox 同步；Slider 浅绿轨道 + 纯白带微阴影圆点。
- [x] 播放页末行工具补简短中文说明（单句循环 / AB 区间 / 遮挡字幕 / 播放倍速），控制区加 `navigationBarsPadding()`，文字不再被系统导航栏遮住。
- [x] 截图：`deliverables/v2.3-ui/`（浅色全景 + 深色局部 3 张 + 末行标签特写）；`versionCode=12` / `versionName=2.3.0`。

## v2.3.1 追加修复（2026-11-28）

- [x] 控制区末行工具改 `Arrangement.SpaceEvenly` + 每项 `widthIn(min=52.dp)`，6 项/4 项均整行等距；竖屏实机截图确认不再左挤。
- [x] 播放失败态新增「重新授权」：SAF `ACTION_OPEN_DOCUMENT` → `takePersistableUriPermission` → `MediaDao.updateUri` → 重新 prepare。用于修复重装后 `content://` 授权丢失导致的「文件已失效」。
- [x] 分类删除：媒体库分类胶囊长按 → 确认弹窗 → `MediaLibraryViewModel.deleteFolder` → `FolderDao.deleteAndUnassign`（视频转未分类，不删文件）。长按「Listening」实测 DB 分类与归属均清除，测试后已恢复数据。
- [x] 横屏视频验收：有效横屏源（960×540）画面/字幕/控制区正常；用户截图中的 re.mp4 是 SAF 授权失效，不是布局问题。
- [x] 截图 `deliverables/v2.3-ui/06`~`09`；`versionCode=13` / `versionName=2.3.1`。

## v2.3.2 本地视频播放修复（2026-11-28）

- [x] 根因：`PlayerViewModel.ensurePlayer()` 把 `streamingCache.cacheDataSourceFactory`（OkHttp + 500MB 缓存）直接交给 `DefaultMediaSourceFactory`，导致 **所有** URI 都走 HttpDataSource，`content://` 本地文件报 `Malformed URL`；「重新导入/重新授权」都无效。
- [x] 修复：改用 `DefaultDataSource.Factory(context, cacheFactory)` 按 scheme 分流——`content://` → `ContentDataSource`（SAF），`http(s)` → 缓存 + OkHttp。
- [x] `reauthorizeMedia` 只请求 READ 持久化权限（此前同时请求 WRITE 会让持久化失败）；`PlaybackUriResolver` 纯函数 + 3 个单测保护本地 URI 不被误判为 HTTP。
- [x] 实机验证：re.mp4 正常播放（进度 00:05/01:31、双语字幕正常、无错误弹窗、日志无 Malformed URL）；截图 `deliverables/v2.3-ui/10_re_mp4_plays.png`。
- [x] `versionCode=14` / `versionName=2.3.2`。

## v2.5.0 终极交付（2026-11-28，封版）

- [x] 阶段一：签名配置（`app/fern-release.jks`，自签名，v2 scheme）；`CrashLogStore` 本地落盘最近 5 份（≤64KB/份），设置页「导出/清空崩溃日志」。
- [x] 阶段二：目录树授权（设置页「授权视频目录」→ DataStore 持久化 → `SubtitleAutoMatcher` 同名字幕扫描）；失效媒体弹窗重新绑定（保留进度）；离线/无 Key 分析降级 `LocalAnalysisFallback`（本地 CEFR 词级，UI 标「离线基础模式」）；release ABI 补 `x86_64`；折叠屏按宽度差降级 EXPANDED。
- [x] 阶段三：`PlayerController` 接口 + `ExoPlayerController` 持有实例，ViewModel 只保留业务状态；`FullMigrationChainTest` 用 schema 1~11 验证 v1→v11 数据零丢失；`ClozeWeights.UserGapWeightProvider` 动态权重接口占位（TODO 待真实数据校准）。
- [x] 阶段四：5 个 androidTest 全通过（4 条链路逻辑锚点 + DB 全链迁移）；模拟器人工截图 5 张。
- [x] 全局显示名改 **Fern**（`app_name` + 欢迎语）；包名与代码符号保持 `VidLingo` 避免迁移断裂；图标沿用极简蕨叶。
- [x] 153 JVM 单测 + 5 androidTest 全通过；`versionCode=15` / `versionName=2.5.0`；Release 已签名（`deliverables/v2.5/VidLingo-v2.5.0-release-signed.apk`，47 MiB）。
- [x] 报告：`deliverables/v2.5/全链路闭环测试报告.md`、`真机验收清单.md`；README 更新到 v2.5 封版。

## v3.0.0 包体瘦身与发布（2026-11-28，封版）

- [x] 排查确认反弹根因：v2.5 的 release 打入 `x86_64` native 库 20.40 MiB；APK 从 v2.3.2 的 26.29 MiB 涨到 46.75 MiB。
- [x] R8 / 资源压缩复核：`isMinifyEnabled=true`、`isShrinkResources=true` 保持开启；`minifyReleaseWithR8`、`shrinkReleaseRes` 均执行，无 proguard 报错；新增组件在 `mapping.txt` 中全部保留。
- [x] 依赖复核：单模块无 `api(...)`；测试库全部 `testImplementation` / `androidTestImplementation` / `debugImplementation`，未入 release；无未使用运行库。
- [x] 资源复核：源码无图片/字体/raw 资源；release `res/` 仅 0.24 MiB；CEFR 与 ML Kit 模型为功能必需。
- [x] ABI 收紧：默认仅 `arm64-v8a`，永久排除 `armeabi-v7a` / `x86`；`x86_64` 改由 `-PincludeEmulatorAbi=true` 显式开启（已验证配置可用）。
- [x] 版本升级 `versionCode=16` / `versionName=3.0.0`；153 JVM 单测通过；`assembleRelease` 成功；签名 v2 scheme 校验通过。
- [x] 最终包 27,583,157 字节（26.31 MiB），低于 35 MB；归档 `deliverables/v3.0.0/Fern-v3.0.0-release-signed.apk` 与 `app-release-signed.apk`；报告 `deliverables/v3.0.0/包体瘦身与发布交付报告.md`。
- [x] README 更新到 v3.0.0 封版；DB 仍为 v11、迁移链不变，本次无 schema 变更。

## v3.0.0 竖屏播放页闭环修复（2026-11-28，bugfix 重包）

- [x] 硬字幕框：工具表新增重新框选 / 清除遮挡框 / 清除已识别遮挡字幕；拖框时与松手后都有提示，框错可重来。
- [x] ASR 幻觉：`AsrQuality` 过滤 `[Birds]` / `(crying)` 一类环境音片段，0 句时不写库并引导改用硬字幕 OCR。
- [x] 新用户引导：`SubtitleOnboarding` 三步入口（框选画面字幕 / 生成语音字幕 / 导入 SRT-VTT），有字幕后自动隐藏。
- [x] ASR 进度闭环：对话框不再点开始即关闭；`AsrProgressMapper` 显示排队/进度/完成句数/失败/取消，完成可查看字幕或跳到 OCR；Worker outputData 写入句数，页面自动刷新字幕。
- [x] 竖屏视频铺满可用高度；系统返回/侧滑由 `BackHandler` 接管，全屏先退全屏、否则回媒体库，不再退出 App。
- [x] 字幕模式与倍速解耦：`ListeningModeController.speedFor` 恒返回用户倍速，`changeMode` 只管遮罩；修复平板切字幕模式倍速跳变。
- [x] 沉浸全屏：`PlayerTopOverlay` 顶栏、控件淡出常驻按钮、工具表三处入口；全屏隐藏系统栏，系统返回先退全屏。
- [x] 播完重播：`PlaybackControlPolicy.shouldRestart` + ViewModel/Controller seek 到 0；进度条支持拖动 seek（点击也保留），位置夹取到 0..duration。
- [x] 164 JVM 单测通过；Release 重包签名 v2 有效，26.33 MiB / arm64-v8a only；报告 `deliverables/v3.0.0/竖屏播放页闭环修复报告.md`。

## v3.1.0 紧急修复：P0/P1 Bug 与文案（2026-11-28）

- [x] P0 幽灵进度条：`core/task/TaskProgress` 显式终态；`PlayerViewModel` Worker 收集全终态清空 + 30s 心跳超时守护 + `clearHardOcrProgress()`；页面 `onDispose` 强制重置；局部 `TaskProgressBadge` 替代硬编码浮层；`HardSubtitleScheduler.cancel()`。
- [x] P0 视频挤压：`core/ui/VideoStagePolicy` 按容器/比例锁定舞台高度（≤40%、与列表长度无关）；长布局统一固定高度贴顶，字幕列表 `weight(1f)` 独立滚动。
- [x] ASR 下载状态：`AsrDownloadPolicy` 区分连接中/下载中 x%/失败/超时（20s 连接 / 60s 停滞）；`AsrModelManager` 跟踪变化时刻、读 DownloadManager 原因中文、重试前移除旧任务；`AsrDialog` 中文阶段 + 失败重试按钮。
- [x] P1 枚举中文化：`PlayerLabels` 映射 HIDE_EN/NONE 等为中文；工具面板/学习面板无枚举名泄漏，单测断言无大写 token。
- [x] P1 反馈：轻量 `actionToast`（字幕模式/遮挡/循环/A-B/倍速/上下句无字幕）；工具面板底部上滑提示；引导卡与录音面板防截断。
- [x] 人性化：竖屏短视频常驻「字幕列表」图标 + 半屏中英双语 BottomSheet；工具项改名「查看全部字幕（切换长布局）」。
- [x] 184 JVM 单测全通过（新增 20）；`assembleRelease` 成功；签名 v2 有效；`versionCode=17`/`versionName=3.1.0`；包 27,615,881 字节（26.34 MiB）、仅 arm64-v8a。
- [x] 模拟器验收 7 张截图（`deliverables/v3.1.0/验收截图/`）：长布局竖屏视频比例锁定、字幕列表半屏、Toast、工具面板上滑提示、退出无进度条残留；报告 `deliverables/v3.1.0/v3.1.0_紧急修复交付报告.md`。

## v3.1.1 播放页最后视觉清扫（2026-11-28）

- [x] 面板去白化：`VidLingoColors.SheetLight/SheetDark`；播放页全部 ModalBottomSheet/DropdownMenu 统一暖色底（浅色燕麦米 / 深色 `#1E231E`），工具面板底部渐变同步取面板色。
- [x] 药丸按钮去实心浅绿：`SheetOption` 改透明底 + 1dp 绿色描边 + 绿字；不再出现整屏浅绿块。
- [x] 长视频快捷栏上下各 12dp Spacer，与画面和字幕列表形成呼吸区。
- [x] 全部字幕面板：`CueContextList` 支持外部调色板，标题/列表同底色、同圆角面板，文字改用主题 `onSurface/onSurfaceVariant`；浅/深色均无色差断层。
- [x] 画面圆角：`AdaptiveVideoContainer.cornerRadius=16dp`（仅非沉浸全屏），长/短布局舞台同步 16dp 圆角；顶栏悬浮键位于圆角安全区内。
- [x] 184 JVM 单测全通过；`assembleRelease` 成功、v2 签名有效；`versionCode=18`/`versionName=3.1.1`；包 27,615,881 字节（26.34 MiB）、仅 arm64-v8a。
- [x] 模拟器 3 张验收截图（`deliverables/v3.1.1/验收截图/`）：长布局留白、深色工具面板描边、深色全部字幕融合；报告 `deliverables/v3.1.1/v3.1.1_视觉清扫交付报告.md`。

## v3.2 三维度拟真 UX 打磨（2026-11-29）

- [x] 维度一：查词 3 步可达；遮挡字幕一级入口；空状态引导文案（媒体库「导入第一个视频…」+ 无 Key 离线提示）；清空崩溃日志加二次确认。
- [x] 维度二：热区全部 ≥48dp（顶栏三键/播放键/字幕更多/底栏/快捷栏/药丸/取消键）；主色 `#6B8E23→#55761B`、错误色 `#C86A50→#A94E36` 提升对比度；辅助文字去 alpha 衰减。
- [x] 维度二：1.3x 字体末行 6 项等距 + min 宽度 + 超宽兜底滚动，CEFR 胶囊单行省略；选中态改「加粗+底色+勾选图标」三重标识。
- [x] 维度二：新增 `core/ui/UxAccessibilityPolicy.kt`（热区≥48dp、对比度≥4.5:1）+ 4 个 JVM 单测防回归。
- [x] 维度三：移除长按偷偷切 2x 的隐藏手势；进度条命中区 48dp + 两端 48dp 避系统手势 + 拖动/抬手双点兜底 seek；非法 URL Toast「请输入 http/https 视频直链」。
- [x] 维度三：连点上下句 20 次无卡死、缓冲期狂点无闪退（实测 + 无 FATAL 日志）。
- [x] 188 JVM 单测全通过（新增 4）；`assembleRelease` 成功；`versionCode=19`/`versionName=3.2.0`；包 27,615,881 字节（26.34 MiB）、仅 arm64-v8a、v2 签名有效。
- [x] 5 张验收截图（`deliverables/v3.2/验收截图/`）；报告 `deliverables/v3.2/v3.2_用户体验验收报告.md`。
- [ ] P2 遗留：查词 3 步→2 步（气泡内嵌词义浮层，需交互重构）；极限甩动 seek 真机复测；URL 弱网键盘遮挡拟人化。

## v3.3 横竖屏布局紧急修复（2026-11-29）

- [x] P0 巨大黑边：`AdaptiveVideoContainer` 加 `alignment`/`backdrop`（WarmGlow 暖深渐变 `#101510→#161C15`）；短剧布局 TopCenter 贴顶、画面下方暖色填充；横屏/大屏舞台按 VideoStagePolicy 锁 ≤40% 屏高、引导卡占剩余并可滚动（不再挤没画面）。
- [x] P0 字幕气泡：`FloatingCueBubble` 改 BottomCenter + fillMaxWidth + 左右 12dp padding，去 widthIn(max=300/420dp) 内容收缩。
- [x] P1 深色底栏：未选中图标/文字 alpha 0.55→0.85，对比度 3.43:1→6.44:1。
- [x] 回归：48dp 热区/长按取消 2x/进度条 48dp 命中区+避边缘手势/无障碍单测均未回退。
- [x] 188 JVM 单测全通过；assembleRelease 成功、v2 签名有效；versionCode=20/versionName=3.3.0；包 27,615,881 字节（26.34 MiB）、仅 arm64-v8a。
- [x] 模拟器双向分辨率（1080×2340 / 2340×1080）5 张验收截图（`deliverables/v3.3/验收截图/`）；报告 `v3.3_横竖屏布局修复交付报告.md`。

## v3.4.2 网络直链导入键盘遮挡修复（2026-11-29）

- [x] 定位到 `MediaLibraryScreen.NetworkImportDialog`（AlertDialog + 两个 OutlinedTextField）；Dialog `modifier=Modifier.imePadding()`、内容 Column 再叠 `imePadding()+verticalScroll`。
- [x] 非法 URL 红色警示：`isError` + 红色 supportingText；点击输入框（InteractionSource 的 Press/Focus）或改文字即消失；保留原 Toast 文案。
- [x] 校验抽纯 JVM `core/media/NetworkUrlPolicy.kt`（http/https + 非空 host + 网盘黑名单），新增 5 单测；总 202 单测全通过。
- [x] assembleRelease 成功、v2 签名有效；versionCode=23/versionName=3.4.2；包 27,632,825 字节（26.36 MiB）、仅 arm64-v8a。
- [x] 模拟器 1080×2340 实跑：键盘弹起时 URL 输入框与取消/导入全可见；非法输入红框+Toast；点输入框红框消失。2 图 + 报告 `deliverables/v3.4.2/`。

## v3.4.1 查词路径缩短：轻量词义浮层（2026-11-29）

- [x] 字幕气泡英文行改 `ClickableText` + `word` string annotation：点具体词 → `AnalysisViewModel.showQuickGloss`，点词间/中文仍走原完整分析；遮罩态先揭示再出浮层。
- [x] `QuickGloss` 模型 + `QuickGlossPolicy` 纯逻辑：当前句分析缓存 → 最近成功分析 → 内置高频词典（约 200 词，含 IPA/中文） → CEFR 等级兜底 → 未知引导；不联网、不编造释义。新增 7 个 JVM 单测。
- [x] `QuickGlossRepository` 只读本地 DB/CEFR（IO 线程）；`AnalysisViewModel` 新增 quickGloss 状态、`openFullLookup` 收起浮层后复用原查词链路。
- [x] `WordTooltip` 半透明浮层：单词 + 音标 + CEFR 徽章 + 语境中文释义 + 详情/收藏（48dp 热区）；位于字幕气泡之上、人物主体之下，点空白自动消失；暂停态可查词。
- [x] 197 JVM 单测全通过（新增 7）；assembleRelease 成功、v2 签名有效；versionCode=22/versionName=3.4.1；包 27,632,825 字节（26.36 MiB）、仅 arm64-v8a。
- [x] 模拟器实跑验收 3 图（`deliverables/v3.4.1/验收截图/`）：点词即译浮层、详情进完整卡片、收藏 Toast；报告 `v3.4.1_即点即译交付报告.md`。

## v3.4 Crop 填满终极修复（2026-11-29）

- [x] P0 无效留白：`AdaptiveVideoContainer` 新增 `VideoFill.Crop`（默认），画面 Box 填满舞台；关键=`PlayerView.resizeMode=ZOOM`（Media3 的 CROP）factory/update 双处设置，消除 PlayerView 内部 FIT 黑边。横屏视频竖屏看裁左右、竖屏视频横屏看裁上下。
- [x] P0 布局 B 横屏：`windowSize != COMPACT` 由 40% 高居中舞台改 Row 左右分栏（左 weight 1.9 视频填满 Crop + 右 weight 1 引导卡/字幕列表可滚动）；竖屏短剧 weight(1f)+Crop 铺满；长布局舞台同改 Crop。
- [x] P1 字幕气泡：默认悬浮画面底部；新增 `⋯` 拖动柄上下调高度（px→dp，clamp 0~200dp），正文点击查词独立不冲突；实测拖动生效且查词面板正常。
- [x] 防回退：`VideoBoxProjector` 加 fill 参数（Crop max scale 负 offset）+ `unprojectBoxForCrop`（框选反投影回整帧）；`HardSubtitleOverlay` 传 Crop；`dragBox` 改反投影。新增 2 个 Crop 单测。
- [x] 190 JVM 单测全通过（新增 2）；assembleRelease 成功、v2 签名有效；versionCode=21/versionName=3.4.0；包 27,615,881 字节（26.34 MiB）、仅 arm64-v8a。
- [x] 模拟器双向分辨率 5 张验收截图（`deliverables/v3.4/验收截图/`）：横屏视频竖屏 Crop 填满、竖屏视频横屏左右分栏、长布局快捷栏+多句列表正常、气泡拖动、正文查词；报告 `v3.4_Crop填满修复交付报告.md`。
- [ ] 遗留：Fit/Crop 切换开关（个别主体偏边缘的素材可回退 Fit，本次按默认 Crop 需求未引入）。
