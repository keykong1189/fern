package com.vidlingo.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.vidlingo.app.BuildConfig
import com.vidlingo.app.R
import com.vidlingo.core.crash.CrashLogStore
import com.vidlingo.core.mastery.CefrLevel
import com.vidlingo.core.storage.ThemeMode
import com.vidlingo.core.storage.WebDavConfig
import com.vidlingo.core.sync.QrCode
import java.util.Date
import java.util.Locale
import com.vidlingo.core.ui.ChipLayoutPolicy
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.compactHit
import com.vidlingo.core.ui.pressScale
import com.vidlingo.core.ui.theme.VidLingoColors
import com.vidlingo.core.ui.theme.VidLingoShapes
import com.vidlingo.feature.subtitle.SubtitleFontSize
import com.vidlingo.feature.sync.QrScanScreen

private val SageGreen = Color(0xFF8FBC8F)
private val Terracotta = Color(0xFFC86A50)
private val PaleTrackLight = Color(0xFFE6EFE4)
private val PaleTrackDark = Color(0xFF354335)

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    hapticsEnabled: Boolean = true,
    onHapticsEnabledChange: (Boolean) -> Unit = {},
    subtitleFontSize: SubtitleFontSize = SubtitleFontSize.MEDIUM,
    onSubtitleFontSizeChange: (SubtitleFontSize) -> Unit = {},
    subtitleMaskAlpha: Float = 0.22f,
    onSubtitleMaskAlphaChange: (Float) -> Unit = {},
    cueDelayMs: Long = 0L,
    onCueDelayMsChange: (Long) -> Unit = {},
    baseUrl: String,
    onBaseUrlChange: (String) -> Unit,
    model: String,
    onModelChange: (String) -> Unit,
    desiredRetention: Float,
    onDesiredRetentionChange: (Float) -> Unit,
    userCefrLevel: CefrLevel,
    onUserCefrLevelChange: (CefrLevel) -> Unit,
    stagedKey: String,
    savedKeyMasked: String,
    onKeyChange: (String) -> Unit,
    onSaveKey: () -> Unit,
    connectionState: ConnectionState,
    onTestConnection: () -> Unit,
    onUseLocalMockConfig: () -> Unit,
    includeAnalysisCache: Boolean = false,
    onIncludeAnalysisCacheChange: (Boolean) -> Unit = {},
    backupState: BackupState = BackupState.Idle,
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    pendingImport: Boolean = false,
    onConfirmImport: () -> Unit = {},
    onCancelImport: () -> Unit = {},
    webDavConfig: WebDavConfig = WebDavConfig(),
    onWebDavConfigChange: (String, String, String) -> Unit = { _, _, _ -> },
    syncState: String = "",
    p2pUrl: String = "",
    onWebDavSync: () -> Unit = {},
    onP2pStart: () -> Unit = {},
    onP2pScan: (String) -> Unit = {},
    onCleanupInvalidMedia: () -> Unit = {},
    onAuthorizeMediaTree: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showQrScan by remember { mutableStateOf(false) }
    var crashExportHint by remember { mutableStateOf<String?>(null) }
    // v3.2 P1：清空崩溃日志不可逆，必须二次确认。
    var showClearCrashConfirm by remember { mutableStateOf(false) }
    val crashContext = LocalContext.current
    val crashExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val count = CrashLogStore.list(crashContext).size
            crashContext.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(CrashLogStore.readAll(crashContext).toByteArray())
            }
            crashExportHint = "已导出 $count 份崩溃日志"
        }
    }
    val dark = MaterialTheme.colorScheme.background == VidLingoColors.BackgroundDark
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                "设置",
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // ── 外观与交互 ────────────────────────────────
            SettingsGroup("外观与交互") {
                ChoiceChips(
                    items = ThemeMode.entries.map { mode ->
                        when (mode) {
                            ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                            ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                            ThemeMode.DARK -> stringResource(R.string.theme_dark)
                        } to mode
                    },
                    selected = themeMode,
                    onSelect = onThemeModeChange,
                )
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "触觉反馈",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = hapticsEnabled,
                        onCheckedChange = onHapticsEnabledChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = SageGreen,
                            uncheckedThumbColor = Color(0xFFB9C1B9),
                            uncheckedTrackColor = if (dark) PaleTrackDark else Color(0xFFDDE3DD),
                            checkedBorderColor = Color.Transparent,
                            uncheckedBorderColor = Color.Transparent,
                        ),
                        modifier = Modifier.pressScale(),
                    )
                }
                SettingLabel("字幕字号")
                ChoiceChips(
                    items = SubtitleFontSize.entries.map { size ->
                        when (size) {
                            SubtitleFontSize.SMALL -> "小"
                            SubtitleFontSize.MEDIUM -> "中"
                            SubtitleFontSize.LARGE -> "大"
                        } to size
                    },
                    selected = subtitleFontSize,
                    onSelect = onSubtitleFontSizeChange,
                )
                SettingLabel("字幕背景遮罩 ${(subtitleMaskAlpha * 100).toInt()}%")
                SoftSlider(
                    value = subtitleMaskAlpha,
                    onValueChange = onSubtitleMaskAlphaChange,
                    valueRange = 0f..0.6f,
                    dark = dark,
                )
                SettingLabel(
                    "全局字幕延迟 ${if (cueDelayMs >= 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", cueDelayMs / 1000f)}s",
                )
                SoftSlider(
                    value = cueDelayMs / 1000f,
                    onValueChange = { onCueDelayMsChange((it * 1000).toLong()) },
                    valueRange = -2f..2f,
                    dark = dark,
                )
            }

            // ── 学习设置 ──────────────────────────────────
            SettingsGroup("学习设置") {
                SettingLabel(stringResource(R.string.settings_cefr_level))
                ChoiceChips(
                    items = CefrLevel.entries.map { it.name to it },
                    selected = userCefrLevel,
                    onSelect = onUserCefrLevelChange,
                    dense = true,
                )
                SettingLabel(stringResource(R.string.settings_retention, "%.2f".format(desiredRetention)))
                SoftSlider(
                    value = desiredRetention,
                    onValueChange = onDesiredRetentionChange,
                    valueRange = 0.8f..0.95f,
                    steps = 14,
                    dark = dark,
                )
            }

            // ── LLM 配置 ──────────────────────────────────
            SettingsGroup(stringResource(R.string.settings_llm)) {
                var reveal by remember { mutableStateOf(false) }
                var editingKey by remember { mutableStateOf(false) }
                val keyValue = if (editingKey) stagedKey else stagedKey.ifBlank { savedKeyMasked }
                SoftTextField(
                    value = keyValue,
                    onValueChange = onKeyChange,
                    label = stringResource(R.string.settings_api_key),
                    visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(
                            onClick = { reveal = !reveal },
                        ) {
                            Text(if (reveal) "隐藏" else "显示", fontSize = 12.sp)
                        }
                    },
                    supportingText = {
                        if (savedKeyMasked.isBlank()) {
                            Text(
                                "未配置 Key：可直接用离线基础查词；填入 Key 后点「测试连接」即可联网分析。",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(stringResource(R.string.key_saved_hint, savedKeyMasked), fontSize = 11.sp)
                        }
                    },
                    onFocusChanged = { focused ->
                        when {
                            focused && !editingKey -> {
                                editingKey = true
                                onKeyChange("")
                            }
                            !focused && editingKey -> {
                                editingKey = false
                                onKeyChange("")
                            }
                        }
                    },
                )
                ActionRow {
                    QuietTextButton(
                        text = stringResource(R.string.save_key),
                        onClick = onSaveKey,
                        enabled = stagedKey.isNotBlank(),
                    )
                    PillButton(
                        text = stringResource(R.string.test_connection),
                        onClick = onTestConnection,
                        enabled = connectionState !is ConnectionState.Loading,
                    )
                }
                SoftTextField(value = baseUrl, onValueChange = onBaseUrlChange, label = stringResource(R.string.settings_base_url))
                SoftTextField(value = model, onValueChange = onModelChange, label = stringResource(R.string.settings_model))
                if (com.vidlingo.app.BuildConfig.DEBUG) {
                    QuietTextButton(text = "使用本机测试服务（debug）", onClick = onUseLocalMockConfig)
                }
                ConnectionHint(connectionState)
            }

            // ── 数据同步 ──────────────────────────────────
            SettingsGroup("数据同步") {
                ActionRow {
                    PillButton(text = "授权视频目录", onClick = onAuthorizeMediaTree)
                }
                Text(
                    "授权后导入视频会自动匹配同名字幕（.srt/.vtt），仅读本地文件。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SoftTextField(
                    value = webDavConfig.url,
                    onValueChange = { onWebDavConfigChange(it, webDavConfig.username, webDavConfig.password) },
                    label = "WebDAV URL",
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftTextField(
                        value = webDavConfig.username,
                        onValueChange = { onWebDavConfigChange(webDavConfig.url, it, webDavConfig.password) },
                        label = "账号",
                        modifier = Modifier.weight(1f),
                    )
                    SoftTextField(
                        value = webDavConfig.password,
                        onValueChange = { onWebDavConfigChange(webDavConfig.url, webDavConfig.username, it) },
                        label = "密码",
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.weight(1f),
                    )
                }
                ActionRow {
                    PillButton(text = "立即同步", onClick = onWebDavSync)
                    QuietTextButton(text = "开启局域网配对", onClick = onP2pStart)
                    QuietTextButton(text = "扫码配对", onClick = { showQrScan = true })
                }
                if (p2pUrl.isNotBlank()) {
                    Image(
                        QrCode.encode(p2pUrl, 320).asImageBitmap(),
                        contentDescription = "配对二维码",
                        modifier = Modifier.size(160.dp).align(Alignment.CenterHorizontally),
                    )
                    Text(p2pUrl, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (syncState.isNotBlank()) {
                    Text(syncState, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                }
                ActionRow {
                    QuietTextButton(text = "一键清理失效媒体", onClick = onCleanupInvalidMedia, destructive = true)
                }
            }

            // ── 备份与恢复 ────────────────────────────────
            SettingsGroup("备份与恢复") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.heightIn(min = 40.dp),
                ) {
                    Checkbox(
                        checked = includeAnalysisCache,
                        onCheckedChange = onIncludeAnalysisCacheChange,
                        colors = CheckboxDefaults.colors(
                            checkedColor = SageGreen,
                            uncheckedColor = Color(0xFFB9C1B9),
                        ),
                    )
                    Text(
                        stringResource(R.string.backup_include_analysis),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                ActionRow {
                    QuietTextButton(
                        text = stringResource(R.string.backup_import),
                        onClick = onImportBackup,
                        enabled = backupState !is BackupState.Working,
                    )
                    PillButton(
                        text = stringResource(R.string.backup_export),
                        onClick = onExportBackup,
                        enabled = backupState !is BackupState.Working,
                    )
                }
                when (backupState) {
                    BackupState.Idle -> Unit
                    BackupState.Working -> Text(stringResource(R.string.backup_working), fontSize = 12.sp)
                    is BackupState.Success -> Text(backupState.message, fontSize = 12.sp)
                    is BackupState.Failure -> Text(
                        stringResource(R.string.backup_failed, backupState.message),
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                    )
                }
                ActionRow {
                    QuietTextButton(text = "导出崩溃日志", onClick = {
                        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault()).format(Date())
                        crashExportLauncher.launch("fern_crash_$stamp.txt")
                    })
                    QuietTextButton(text = "清空崩溃日志", onClick = { showClearCrashConfirm = true }, destructive = true)
                }
                crashExportHint?.let { Text(it, fontSize = 12.sp, color = SageGreen) }
            }

            // ── 版本信息 ──────────────────────────────────
            Text(
                "Fern ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 8.dp),
            )
        }

        if (showClearCrashConfirm) {
            AlertDialog(
                onDismissRequest = { showClearCrashConfirm = false },
                containerColor = MaterialTheme.colorScheme.surface,
                title = { Text("清空崩溃日志？") },
                text = { Text("清空后本地日志将无法恢复。建议先点「导出崩溃日志」保存一份。") },
                confirmButton = {
                    TextButton(onClick = {
                        CrashLogStore.clear(crashContext)
                        crashExportHint = "已清空"
                        showClearCrashConfirm = false
                    }) { Text("确认清空", color = Terracotta) }
                },
                dismissButton = {
                    TextButton(onClick = { showClearCrashConfirm = false }) { Text("取消") }
                },
            )
        }

        if (pendingImport) {
            AlertDialog(
                onDismissRequest = onCancelImport,
                containerColor = MaterialTheme.colorScheme.surface,
                title = { Text(stringResource(R.string.backup_import)) },
                text = { Text(stringResource(R.string.backup_import_confirm)) },
                confirmButton = { TextButton(onClick = onConfirmImport) { Text("继续") } },
                dismissButton = { TextButton(onClick = onCancelImport) { Text("取消") } },
            )
        }
        if (showQrScan) {
            Dialog(onDismissRequest = { showQrScan = false }) {
                Box(
                    Modifier
                        .size(320.dp)
                        .clip(VidLingoShapes.Card)
                        .background(MaterialTheme.colorScheme.surface),
                ) {
                    QrScanScreen { url ->
                        showQrScan = false
                        onP2pScan(url)
                    }
                }
            }
        }
    }
}

/** 分组卡片：标题在卡片外，20dp 圆角纯色承载内容。 */
@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            title,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun SettingLabel(text: String) {
    Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun <T> ChoiceChips(
    items: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
    dense: Boolean = false,
) {
    // v3.5.3：弃用 M3 FilterChip（默认 16dp 内边距 + 18dp 勾选图标会把 B1 截成 ..），
    // 改用自绘紧凑胶囊；视觉极小、48dp 透明命中区不变，选中态底色 + ✓ + 文字色三重变化。
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(
            if (dense) ChipLayoutPolicy.DENSE_GAP_BETWEEN_DP.dp else 8.dp,
        ),
    ) {
        items.forEach { (label, value) ->
            val isSelected = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .compactHit()
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .clickable(onClick = { onSelect(value) })
                    .pressScale(),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(
                        if (dense) ChipLayoutPolicy.DENSE_GAP_DP.dp else 3.dp,
                    ),
                    modifier = Modifier.padding(
                        horizontal = if (dense) ChipLayoutPolicy.DENSE_PADDING_DP.dp else 6.dp,
                    ),
                ) {
                    if (isSelected) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "已选中",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(
                                if (dense) ChipLayoutPolicy.DENSE_CHECK_SIZE_DP.dp else 12.dp,
                            ),
                        )
                    }
                    Text(
                        label,
                        fontSize = if (dense) 10.sp else 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        }
    }
}

/** 无边框输入框：浅灰底 + 12dp 圆角，聚焦才浮现极细绿边。 */
@Composable
private fun SoftTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    onFocusChanged: (Boolean) -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val dark = MaterialTheme.colorScheme.background == VidLingoColors.BackgroundDark
    val fieldBg = if (dark) Color(0xFF293029) else Color(0xFFF2F4F7)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        supportingText = supportingText,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = fieldBg,
            unfocusedContainerColor = fieldBg,
            disabledContainerColor = fieldBg,
            focusedBorderColor = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            disabledBorderColor = Color.Transparent,
            focusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            cursorColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = modifier.onFocusChanged { state ->
            focused = state.isFocused
            onFocusChanged(state.isFocused)
        },
    )
}

/** 浅绿轨道 + 纯白带微阴影滑块圆点。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SoftSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    dark: Boolean,
    steps: Int = 0,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        colors = SliderDefaults.colors(
            activeTrackColor = SageGreen,
            inactiveTrackColor = if (dark) PaleTrackDark else PaleTrackLight,
            thumbColor = Color.White,
            activeTickColor = if (dark) PaleTrackDark else PaleTrackLight,
            inactiveTickColor = if (dark) PaleTrackDark else PaleTrackLight,
        ),
        thumb = {
            Box(
                Modifier
                    .size(16.dp)
                    .shadow(2.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        },
        modifier = Modifier.pressScale(),
    )
}

@Composable
private fun ActionRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun RowScope.PillButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = VidLingoShapes.Pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.primary,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        ),
        modifier = Modifier.pressScale(),
    ) {
        Text(text, fontSize = 12.sp)
    }
}

@Composable
private fun QuietTextButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(
            contentColor = if (destructive) Terracotta else MaterialTheme.colorScheme.primary,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        ),
        modifier = Modifier.pressScale(),
    ) {
        Text(text, fontSize = 12.sp)
    }
}

@Composable
private fun ConnectionHint(state: ConnectionState) {
    when (state) {
        ConnectionState.Idle -> Unit
        ConnectionState.Loading -> Text(stringResource(R.string.connection_testing), fontSize = 12.sp)
        is ConnectionState.Success -> Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                stringResource(R.string.connection_success, state.latencyMs),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp,
            )
        }
        is ConnectionState.Failure -> Text(
            stringResource(
                if (state.auth) R.string.connection_auth_failed else R.string.connection_failed,
                state.message,
            ),
            color = MaterialTheme.colorScheme.error,
            fontSize = 12.sp,
        )
    }
}

@Preview(showBackground = true, heightDp = 720)
@Composable
private fun SettingsScreenPreview() {
    VidLingoTheme {
        SettingsScreen(
            themeMode = ThemeMode.SYSTEM,
            onThemeModeChange = {},
            baseUrl = "https://api.openai.com/v1",
            onBaseUrlChange = {},
            model = "gpt-4o-mini",
            onModelChange = {},
            desiredRetention = 0.9f,
            onDesiredRetentionChange = {},
            userCefrLevel = CefrLevel.B1,
            onUserCefrLevelChange = {},
            stagedKey = "",
            savedKeyMasked = "sk12***cdef",
            onKeyChange = {},
            onSaveKey = {},
            connectionState = ConnectionState.Success(820),
            onTestConnection = {},
            onUseLocalMockConfig = {},
        )
    }
}
