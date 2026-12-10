# v3.9 UI 重塑 · 最终真机验收

## 设备与环境

- 真机平板：`2410CRP4CC`，Android 17，arm64-v8a
- 横屏：3200×2136；竖屏：2136×3200
- Debug：46 / 3.8.6
- Signed Release：46 / 3.8.6
- Release SHA-256：`74ad79abcc1b26d8e9d03fc70989aef44cff6a79342fc5f23635dd7706fe7757`
- Release 副本：`final-acceptance/Fern-v3.8.6-ui-redesign-release.apk`

## 本轮完成项

1. **16 KB 兼容警告**
   - `compileSdk 36`，targetSdk 仍 34
   - Manifest 增加 `android:pageSizeCompat="enabled"`
   - Debug 包仍会由 Android 17 对可调试应用提示；**签名 Release 实测不再弹出**
   - APK zipalign `-P16` 验证通过；唯一 4 KB ELF 段来自预编译 ML Kit helper，无法在本仓库重编；Release 走兼容声明后不影响用户

2. **首次启动权限自检**
   - DataStore 记录上次自检 versionCode，新装/更新后请求
   - Android 13+：`READ_MEDIA_VIDEO`、`READ_MEDIA_AUDIO`、`POST_NOTIFICATIONS`
   - Android 12-：`READ_EXTERNAL_STORAGE`
   - 真机首次启动确认系统逐项请求；未授权时 Fern 显示「需要手机授权」与「去设置」

3. **音频播放器不再黑屏**
   - 新增 `SoftAudioStage`：波形 + 音频标题 + “音频文件 · 无视频画面”
   - `AudioStagePolicy` 单测：MP3/M4A/FLAC 判定为音频，MP4/MKV 不是

4. **状态栏衔接**
   - `MainActivity` 设置状态栏/导航栏透明，图标颜色跟随深浅主题
   - 播放器根层不再额外 statusBarsPadding，暗色舞台延伸到状态栏下方
   - 真机横竖屏确认无灰白割裂条

5. **字幕引导改为一次性弹窗**
   - 移除常驻“添加字幕”入口和右侧引导面板
   - 每个媒体首次进入且无字幕时自动打开 `ModalBottomSheet`
   - DataStore 按 mediaId 记忆，关闭后再进不重复弹
   - 宽屏 2×2 按钮，四个字幕来源完整可见

6. **播放器空间优化**
   - 字幕识别后也不再在页面内嵌字幕列表；视频始终占满控制区以上全部空间
   - 字幕列表统一从底部「字幕列表」半屏弹窗查看，横竖屏/长短视频一致

7. **视频卡片统一**
   - 所有卡片固定 184dp 高、112dp 封面、30dp 圆角
   - 横竖屏源只影响封面裁切，不再改变卡片高度或圆角
   - 共享转场缩略图同样裁剪，避免直圆混用

8. **re.mp4 真机验证**
   - `C:/Users/w1781/Downloads/re.mp4` 推送到平板并导入
   - 720×1080 / 01:31，真机播放画面正常，非黑屏
   - 竖屏播放器布局正常

## 验证结果

- 全量单测 **599/599**，0 失败
- Debug 构建成功
- Signed Release 构建成功
- 真机平板横屏/竖屏均完成截图验收
- 版本仍 46 / 3.8.6，未提交、未打 Release Tag

## 截图

见 `final-acceptance/`：

- `01-release-portrait-home.png`
- `02-tablet-portrait-player-asr.png`
- `03-landscape-full-stage.png`
- `04-auto-subtitle-sheet.png`
- `05-first-run-permissions.png`
- `06-audio-stage.png`
- `07-portrait-player-no-inline-list.png`
