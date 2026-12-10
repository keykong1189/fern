# Fern

**把视频变成可复习的英语课。** Fern 是一款纯本地优先的 Android 英语学习工具：导入视频/字幕，点词即译、收藏生词，用 FSRS 调度复习，并把每一次学习变成植物园里的一株植物。

> 显示名 Fern，包名仍为 `com.vidlingo.app`。当前版本 v3.9.0 / versionCode 47。

## 核心说明

| 说明 |
| --- | --- |
| 纯本地 | 视频、字幕、学习数据默认只留在设备本地；文件访问使用 SAF `content://` URI。LLM 与 WebDAV 均为用户主动配置的可选项。 |
| FSRS 复习 | FSRS-4.5 官方 17 权重，掌握判定 `REVIEW && reps>=3 && stability>=7d`；SM-2 迁移工具内置。 |
| 端侧 AI | Moonshine Base 做本地英文 ASR（模型随包内置），ML Kit 做拉丁/中文 OCR 与硬字幕遮挡；音频、字幕、视频不进云。 |
| 植物园打卡 | 绿洲首页、XP/连胜、每日目标与树叶打卡；学习积累水滴，养出植物并收入图鉴。 |
| 数据闭环 | 点词查词 → 收藏 → 复习置顶 → 盲区重播 → JSON 备份，链路完整。 |
| 沉浸播放器 | Crop 填满、长短布局切换、双语字幕气泡、A-B 复听、听写纠错、硬字幕框选。 |

## 功能一览

- 媒体库：双列视频卡片、分类胶囊、继续学习、本地 SAF 与公开 HTTP(S) 直链导入。
- 字幕：SRT/VTT 解析、CEFR 高亮、难度热力图、即点即译浮层、字幕列表与脚本视图。
- 字幕编辑：文本/说话人修改、相邻句合并、光标拆分、毫秒级时间微调、整句平移、全局延迟与 SRT 导出。
- SAF 授权：授权失效时在任意页面提示重新绑定；Debug/Release 统一签名，换包不再反复丢授权。
- 学习：挖空练习、听写纠错、四档 FSRS 评分、错词跳复习、听力盲区聚合。
- 生词本：跨集词频合并、IPA/释义、原句跳转、FSRS 状态单行展示。
- 同步：WebDAV 学习数据 JSON 同步；局域网 P2P 只传学习数据，不传视频。
- 备份：JSON 导出/导入，覆盖媒体 URI、生词、卡片、盲区与设置；**不含 API Key**。

## 功能截图

> 把截图放进 `docs/screenshots/` 并保持下列文件名，即可在 GitHub 页面显示。可先用 `deliverables/v3.5.7/` 中的验收图做占位。

| 功能 | 建议文件名 | 内容 |
| --- | --- | --- |
| 绿洲首页 | `01-oasis.png` | 今日目标、植物卡片、视频两列网格 |
| 播放器 | `02-player.png` | Crop 填满、双语字幕气泡、点词浮层 |
| 硬字幕框选 | `03-hardsub.png` | 红底虚线实时框与清除入口 |
| 复习卡 | `04-review.png` | FSRS 四档评分与进度 |
| 植物园 | `05-garden.png` | 图鉴、水滴与开花状态 |

可直接替换的 Markdown 片段：

```markdown
![绿洲首页](docs/screenshots/01-oasis.png)
![播放器](docs/screenshots/02-player.png)
![硬字幕框选](docs/screenshots/03-hardsub.png)
![复习卡](docs/screenshots/04-review.png)
![植物园](docs/screenshots/05-garden.png)
```

## 配置 DeepSeek API Key（可选）

LLM 仅用于句子分析等增强功能；不配置也能使用本地 CEFR 释义、ASR 与 OCR。

1. 在 [DeepSeek 开放平台](https://platform.deepseek.com/) 申请 API Key。
2. 打开 Fern → **设置** → **LLM 配置**。
3. 填写：
   - Base URL：`https://api.deepseek.com`（官方 OpenAI 兼容地址；填 `https://api.deepseek.com/v1` 也可）
   - Model：`deepseek-v4-flash`（推荐）或 `deepseek-v4-pro`
   - API Key：你的 Key
4. 保存后即可使用分析功能。

Key 只保存在设备本地 `EncryptedSharedPreferences`，不写入 DataStore、不进备份 JSON、不打印到日志。费用与数据政策由你和 DeepSeek 之间自行承担。

## 用 Alist 导入网盘视频

Fern 只接受**公开 HTTP(S) 视频直链**，不解析网盘分享页，也不携带 Cookie。

1. 在 Alist 中挂载你的网盘并确认文件可匿名访问。
2. 在 Alist 文件页复制**下载直链**（通常是带 `/d/` 的 URL），不要复制分享页 HTML 链接。
3. 打开 Fern 媒体库 → **网络视频直链** → 粘贴 URL → 导入。
4. 播放器通过 OkHttp 边下边播；若无法播放，请确认 URL 返回视频内容且支持 Range 请求。

需要登录、签名或 Cookie 的资源请先通过 Alist 转成可公开访问的直链。WebDAV 同步只同步学习数据 JSON，不同步视频。

## 自己编译

环境要求：

| 项 | 版本 |
| --- | --- |
| JDK | 17（本项目使用 17.0.21 验证） |
| Gradle Wrapper | 8.7（`gradle/wrapper/gradle-wrapper.properties`） |
| Android SDK Platform | 34 |
| Android SDK Build-Tools | 34.0.0 |
| NDK | 26.3.11579264 |
| CMake | 3.22.1 |
| AGP / Kotlin | 8.5.2 / 2.0.21（见 `gradle/libs.versions.toml`） |

步骤：

```bash
cp local.properties.example local.properties
# 编辑 local.properties：填写 sdk.dir；如需签名 Release，再填写 signing.* 或设置 SIGNING_* 环境变量

./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

产物：

```text
app/build/outputs/apk/debug/app-debug.apk
app/build/outputs/apk/release/app-release.apk          # 配置签名后
app/build/outputs/apk/release/app-release-unsigned.apk # 未配置签名时
```

> APK 产物被 `.gitignore` 排除，不会提交到本仓库；本地归档在 `deliverables/v3.x/`。

Release 默认只打包 `arm64-v8a`。x86_64 仅供模拟器联调，需显式加参数，且不要用于 Release：

```bash
./gradlew :app:assembleDebug -PincludeEmulatorAbi=true
```

签名材料只从环境变量或 `local.properties` 读取；仓库内不含密码或私钥。环境变量优先级高于 `local.properties`：

```text
SIGNING_STORE_FILE        # 例如 app/your-release.jks
SIGNING_STORE_PASSWORD
SIGNING_KEY_ALIAS
SIGNING_KEY_PASSWORD
SIGNING_PASSWORD          # 可选：store/key 密码相同时可只设这一项
```

`local.properties`、`*.jks`、`*.keystore`、`*.apk` 均已被 `.gitignore` 排除。

## 第三方组件与协议

| 组件 | 引入方式 | 协议 / 合规说明 |
| --- | --- | --- |
| Fern 自身代码 | 仓库源码 | MIT，见 `LICENSE`。 |
| Moonshine Voice 0.1.6 | Gradle 依赖（`ai.moonshine:moonshine-voice`，见 `gradle/libs.versions.toml`）；base-en 模型随 APK 内置 | 以 SDK 自带许可为准；语音识别完全在设备本地执行。 |
| ML Kit Text Recognition / Chinese 16.0.1、Barcode Scanning 17.3.0 | Gradle 依赖（`com.google.mlkit:*`，见 `gradle/libs.versions.toml`） | Google 专有 SDK，**不是开源协议**，使用受 [ML Kit Terms](https://developers.google.com/ml-kit/terms) 与 Google APIs Terms 约束。OCR 在端侧处理；SDK 可能联系 Google 获取模型更新、兼容性信息并上报性能/使用指标，上架时需按 Google 要求做数据披露。 |
| CEFR 词表 | 本地 asset `app/src/main/assets/cefr_levels.json`（7330 词） | CC BY 4.0，来自 [Word Atlas contributors](https://github.com/designfuchen/word-atlas)；来源同时写在 `CefrLexicon.kt` 文件头与 JSON 元数据中。MIT 许可不覆盖该数据集。 |
| AndroidX / Compose / Media3 / Room / Hilt / Retrofit / OkHttp 等 | Gradle 依赖 | 各自许可证（主要为 Apache-2.0），由版本目录锁定版本。 |

本项目 MIT 许可不覆盖上述第三方组件；分发二进制或二次开发时请一并遵守其条款。

## 版本历史

- **v3.9.0**（2026-12-10）：Soft Tactile 界面重塑（提亮浅色、统一卡片、状态栏衔接）；播放器双形态回归——电视剧模式按真实比例显示并常驻字幕列表、短剧模式铺满并从底部查看字幕；首次启动权限自检、MP3 音频舞台、16 KB 对齐兼容声明。600 单测通过。
- **v3.8.6**（2026-12-09）：SAF 授权失效全局提示与导入说明；Debug/Release 统一签名；字幕导出在列表内显示保存路径；时间微调显示毫秒并支持整句 ±1s 平移。566 单测通过。
- **v3.8.5**（2026-12-09）：完整字幕编辑器——文本/说话人修改、相邻句合并、光标拆分、±0.1s 时间微调、全局延迟与 SRT 导出。
- **v3.7.2**（2026-12-08）：字幕断句规则统一为 `SpeakerAwareCueBuilder`，移除旧碎片规则；584 单测通过。
- **v3.5.8**（2026-12-03）：ASR 终态切换到 Moonshine Base（移除 Whisper 模型/依赖/UI）；修复逐 AAC 帧重采样累积导致的约 1ms/s 字幕时间轴漂移；生成字幕时暂停播放、模型资产后台预热，识别 RTF 回到 14.4×；无 LLM Key 时提示仅生成英文字幕；支持按视频填写专名（本地保守校正）。439 单测通过。
- **v3.5.7**（2026-11-30）：v3.5.6 封版后的用户反馈补丁合入并升版。修复播放残留、硬字幕漏句/重复/中英混排、自动定位字幕区域、ASR 取消重试与提速、中文字幕遮挡、拖动进度条画面跟随等；286 单测通过。当前 release 包为 unsigned，上架前需用自有证书签名。
- **v3.5.6**（2026-11-29，最终封版）：硬字幕框选实时红底虚线反馈 + Crop 反投影修正，231 单测通过。
- v3.5.5：字幕气泡压扁与排版降噪。
- v3.5.4：字幕断字、复习卡/完成页、生词本降噪、清除框选。
- v3.5.3：全局点击反馈审计、CEFR 胶囊截断修复。
- v3.5.2：撤销全局放大，恢复紧凑视觉与 48dp 透明热区。
- v3.5：播放器与生词/复习数据流向缝合。

更早的版本说明、验收图与报告见 `deliverables/`。

## 隐私与免责声明

- Fern 不提供视频源，也不内置任何影视内容；视频由用户自行导入并授权访问。
- 媒体文件、字幕、学习数据默认只保存在设备本地；LLM 功能需要用户自行填写 Key。
- 若向第三方模型发送字幕文本，请自行评估服务条款、费用与隐私风险。
- JSON 备份只保存媒体 URI 与学习数据；在新设备恢复后 SAF 权限可能失效，需要重新授权。
- 当前仓库不含可用的 Release 签名密钥；正式分发前请替换为自有证书。
