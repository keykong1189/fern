# VidLingo TODO — 已结项归档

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
