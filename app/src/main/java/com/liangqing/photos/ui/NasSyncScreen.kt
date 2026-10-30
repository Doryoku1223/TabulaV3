package com.liangqing.photos.ui

import androidx.compose.foundation.layout.width
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.liangqing.photos.sync.NasOnlyItem
import com.liangqing.photos.sync.PhoneOnlyItem
import com.liangqing.photos.sync.SizeMismatchItem
import com.liangqing.photos.sync.SyncPolicy
import android.app.Activity
import android.app.Application
import android.content.IntentSender
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.RuleFolder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt
import com.liangqing.photos.app.NasSyncViewModel
import com.liangqing.photos.app.SyncPreview
import com.liangqing.photos.app.SyncUiState
import com.liangqing.photos.phone.PhoneFolder
import com.liangqing.photos.nas.PathProbeReport
import com.liangqing.photos.sync.AbortReason
import com.liangqing.photos.sync.BacklogBlock
import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.MediaType
import com.liangqing.photos.sync.NasDeletePolicy
import com.liangqing.photos.sync.PhoneDeletePolicy
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.screens.Divider
import com.tabula.v3.ui.screens.SectionHeader
import com.tabula.v3.ui.screens.SettingsGroup
import com.tabula.v3.ui.screens.SettingsSwitchItem
import com.tabula.v3.ui.theme.LocalIsDarkTheme

/**
 * 外观完全复用应用既有设置页的构件（SectionHeader / SettingsGroup / Divider / SettingsSwitchItem），
 * 因此深色模式与「液态玻璃」模式会自动跟随，不需要在这里另写一套配色。
 */
@Composable
fun NasSyncScreen(onBack: () -> Unit, onNavigateToQuarantine: () -> Unit) {
    val application = LocalContext.current.applicationContext as Application
    val vm: NasSyncViewModel = viewModel(factory = ViewModelProvider.AndroidViewModelFactory(application))

    val isDarkTheme = LocalIsDarkTheme.current
    // 配色逐条对齐 SettingsScreen 的同名变量，液态玻璃模式下由 SettingsGroup 自己换玻璃底，
    // 这里不能再叠一层半透明白，否则卡片会比其他设置页更亮。
    val backgroundColor = if (isDarkTheme) Color.Black else Color(0xFFF2F2F7)
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    val cardColor = when {
        isLiquidGlass -> TabulaColors.LiquidGlass.GlassSurface
        isDarkTheme -> Color(0xFF1C1C1E)
        else -> Color.White
    }
    val textColor = when {
        isLiquidGlass -> TabulaColors.LiquidGlass.TextPrimary
        isDarkTheme -> Color.White
        else -> Color.Black
    }
    val secondaryTextColor = Color(0xFF8E8E93)

    val state = vm.state
    val policy = vm.policy
    var showFolderPicker by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val mirrorPhone = policy.phoneDelete == PhoneDeletePolicy.MIRROR
    val mirrorNas = policy.nasDelete == NasDeletePolicy.MIRROR

    Column(
        Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = textColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "NAS 同步",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                color = textColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 连接、备份范围、方向开关都属于"一次性配置"，默认收起；
            // 主路径只留"扫描 → 看结果 → 处理"，减少每次都要滚过一屏表单的摩擦。
            OutlinedButton(
                onClick = { showSettings = !showSettings },
                colors = neutralButtonColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (showSettings) "收起同步设置" else "同步设置（连接 / 备份范围 / 同步方向）", fontWeight = FontWeight.Bold) }

            if (showSettings) {
                SectionHeader("连接", textColor)
                SettingsGroup(cardColor) {
                    ConnectionFields(vm)
                }

                Spacer(Modifier.height(12.dp))

                SectionHeader("备份范围", textColor)
                SettingsGroup(cardColor) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                vm.loadPhoneFolders()
                                showFolderPicker = true
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.Folder, contentDescription = null, tint = Color(0xFF0A84FF), modifier = Modifier.size(22.dp))
                        Column(Modifier.weight(1f)) {
                            Text("同步的手机文件夹", color = textColor, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (vm.syncFolders.isEmpty()) {
                                    "全部文件夹"
                                } else {
                                    "已选 ${vm.syncFolders.size} 个文件夹"
                                },
                                color = secondaryTextColor,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text("选择", color = Color(0xFF0A84FF), style = MaterialTheme.typography.bodySmall)
                    }
                    Caption(
                        "只同步这里选中的文件夹。没备份到 NAS 的文件夹如果不排除，会永远出现在「手机独有」里，" +
                            "清单和匹配率都不准。默认全部。"
                    )
                }

                SectionHeader("同步方向（各自独立）", textColor)
                SettingsGroup(cardColor) {
                    SettingsSwitchItem(
                        icon = Icons.Outlined.CloudOff,
                        iconTint = Color(0xFFFF9500),
                        title = "手机删除时：镜像删除",
                        textColor = textColor,
                        checked = mirrorPhone,
                        onCheckedChange = { vm.updatePolicy(it, mirrorNas, policy.allowBulkMirror) }
                    )
                    Caption(
                        if (mirrorPhone)
                            "手机删掉的会隔离到 NAS 的 _liangqing_quarantine，30 天内可还原。注意：备份完删手机腾空间也会连带删 NAS 备份。"
                        else
                            "NAS 保持不动。后果：手机这份从此没有 NAS 备份，两个库永久分叉，工具不再提示。"
                    )

                    Divider(isDarkTheme)

                    SettingsSwitchItem(
                        icon = Icons.Outlined.CloudDone,
                        iconTint = Color(0xFF0A84FF),
                        title = "NAS 删除时：镜像删除",
                        textColor = textColor,
                        checked = mirrorNas,
                        onCheckedChange = { vm.updatePolicy(mirrorPhone, it, policy.allowBulkMirror) }
                    )
                    Caption(
                        if (mirrorNas)
                            "NAS 上消失的照片会进手机系统回收站，30 天可恢复。"
                        else
                            "手机保持不动。后果：手机那份从此没有 NAS 备份，两个库永久分叉，工具不再提示。"
                    )

                    Divider(isDarkTheme)

                    SettingsSwitchItem(
                        icon = Icons.Outlined.RuleFolder,
                        iconTint = Color(0xFFFF3B30),
                        title = "允许大批量镜像（临时）",
                        textColor = textColor,
                        checked = policy.allowBulkMirror,
                        onCheckedChange = { vm.updatePolicy(mirrorPhone, mirrorNas, it) }
                    )
                    Caption("平时关闭。打开后，相册里一次删超过 300 项也会按上面的档位执行 —— 这是腾空间误删归档的最后闸门。")
                }


            }

            Spacer(Modifier.height(12.dp))

            // 把"文件到底在哪"直接写出来：用户找不到备份目录时，光看输入框里的相对路径
            // 并不知道它在 NAS 上的完整位置。
            if (vm.endpoint.isNotBlank() && vm.shareName.isNotBlank()) {
                SettingsGroup(cardColor) {
                    Column(Modifier.padding(16.dp), Arrangement.spacedBy(4.dp)) {
                        Detail("NAS 上的备份目录", secondaryTextColor)
                        Detail(
                            "/" + vm.shareName.trim('/') + "/" + vm.photosBackupPath.trim('/'),
                            textColor
                        )
                        Detail(
                            "在极空间里就是「" + vm.shareName + "」共享下的 " + vm.photosBackupPath + "。" +
                                "相册 App 会在这里面再建空的月份目录，但文件本身仍在原文件夹里。",
                            secondaryTextColor
                        )
                    }
                }
            }

            Button(
                onClick = { vm.scanAndPlan() },
                enabled = state !is SyncUiState.Scanning,
                colors = goldButtonColors(),
                shape = RoundedCornerShape(12.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    if (state is SyncUiState.Scanning) "扫描中…" else "扫描并预览",
                    fontWeight = FontWeight.Bold
                )
            }

            when (state) {
                is SyncUiState.MissingConfiguration ->
                    Caption("还没配好 NAS 地址、账号或共享路径。", error = true, startIndent = 4.dp)

                is SyncUiState.Failed ->
                    Caption("失败：${state.message}", error = true, startIndent = 4.dp)

                is SyncUiState.Planned -> {
                    PreviewCard(state.preview, cardColor, textColor, secondaryTextColor, onConfirm = { vm.confirmAndExecute() })

                    state.probe?.firstFailure?.let {
                        SettingsGroup(cardColor) {
                            ProbeCard(state.probe!!, textColor, secondaryTextColor)
                        }
                    }

                    if (state.preview.abort == AbortReason.SCALE_CIRCUIT_BREAKER) {
                        SettingsGroup(cardColor) {
                            Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "本轮已被熔断，什么都不会动。",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = textColor
                                )
                                Detail(
                                    "如果这批消失是你在 NAS 上手动清出来的，用下面的按钮承认它：" +
                                        "只把新状态写成基线，手机和 NAS 都不碰。不点的话下一轮还会算出同一批消失、再次熔断。",
                                    secondaryTextColor
                                )
                                Button(
                                    onClick = { vm.rebaseAndCommit() },
                                    colors = goldButtonColors(),
                                    shape = RoundedCornerShape(12.dp),
                                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                                    modifier = Modifier.fillMaxWidth().height(46.dp)
                                ) { Text("只重建基线，本轮不删任何东西", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }

                    SectionHeader("历史积压（两侧从未对齐的部分）", textColor)
                    SettingsGroup(cardColor) {
                        BacklogBody(state.backlog, textColor, secondaryTextColor, onClean = { keys -> vm.cleanBacklog(keys) }, vm = vm)
                    }
                }

                is SyncUiState.Executed -> {
                    PreviewCard(state.preview, cardColor, textColor, secondaryTextColor, onConfirm = { })
                    ResultCard(state, cardColor, textColor, secondaryTextColor, vm)
                }

                is SyncUiState.RebaseReported -> SettingsGroup(cardColor) {
                    Column(Modifier.padding(16.dp), Arrangement.spacedBy(6.dp)) {
                        Text("基线已重建", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = textColor)
                        Detail("手机与 NAS 都没有被改动，本轮零删除。", textColor)
                        Detail(
                            if (state.report.baselineCommitted) "可以重新扫描了。"
                            else "基线未提交（有 NAS 失败），下轮会补做。",
                            if (state.report.baselineCommitted) secondaryTextColor else MaterialTheme.colorScheme.error
                        )
                    }
                }

                is SyncUiState.BacklogCleaned -> SettingsGroup(cardColor) {
                    Column(Modifier.padding(16.dp), Arrangement.spacedBy(6.dp)) {
                        Text("积压清理完成", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = textColor)
                        Detail("已把 ${state.report.nasPathsMoved} 个副本移入隔离区，手机侧未做任何改动。", textColor)
                        Detail("隔离只是搬走，不释放 NAS 空间；要腾空间需在隔离区页面手动清空。", secondaryTextColor)
                        state.report.nasFailures.forEach { Detail("NAS 失败：$it", MaterialTheme.colorScheme.error) }
                    }
                }

                SyncUiState.Idle, SyncUiState.Scanning -> Unit
            }

            SectionHeader("可逆性", textColor)
            SettingsGroup(cardColor) {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
                    Text(
                        "同步删除一律搬进隔离区，不直接硬删；逐项还原在这里。",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryTextColor
                    )
                    OutlinedButton(
                        onClick = onNavigateToQuarantine,
                        colors = neutralButtonColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("查看 NAS 隔离区", fontWeight = FontWeight.Bold) }
                }
            }

            Spacer(Modifier.height(28.dp).navigationBarsPadding())
        }
    }

    if (showFolderPicker) {
        FolderPickerDialog(
            folders = vm.phoneFolders,
            loading = vm.foldersLoading,
            selected = vm.syncFolders,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            onConfirm = {
                vm.updateSyncFolders(it)
                showFolderPicker = false
            },
            onDismiss = { showFolderPicker = false }
        )
    }
}

/**
 * 备份范围选择。默认(空集合) = 全部文件夹；只要勾了至少一个，就只统计勾中的那些。
 *
 * 用"勾选"而不是"排除"：用户脑子里想的是"我只备份了这几类"，而不是"我要排除其余全部"。
 */
@Composable
private fun FolderPickerDialog(
    folders: List<PhoneFolder>,
    loading: Boolean,
    selected: Set<String>,
    textColor: Color,
    secondaryTextColor: Color,
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(folders) { mutableStateOf(selected) }
    val isDarkTheme = LocalIsDarkTheme.current
    val backgroundColor = if (isDarkTheme) Color.Black else Color(0xFFF2F2F7)
    val cardColor = if (isDarkTheme) Color(0xFF1C1C1E) else Color.White

    // 用整页而不是 AlertDialog：一是与其余页面同一种外壳（返回箭头 + 居中标题 + 右上确定），
    // 二是弹窗高度受限时列表会被裁掉（实测只看得见五六行，几百个文件夹根本翻不完）。
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .statusBarsPadding()
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "返回",
                        tint = textColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    "选择要同步的文件夹",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                    color = textColor,
                    modifier = Modifier.align(Alignment.Center)
                )
                TextButton(
                    onClick = { onConfirm(draft) },
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) { Text("确定", color = Color(0xFF0A84FF), fontWeight = FontWeight.Bold) }
            }

            SectionHeader("备份范围", textColor)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (draft.isEmpty()) "全部 ${folders.size} 个文件夹（不勾选 = 全部）" else "已选 ${draft.size} / ${folders.size} 个文件夹",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor
                )
                Box(Modifier.weight(1f))
                Text(
                    "全选",
                    color = Color(0xFF0A84FF),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable { draft = folders.mapTo(HashSet()) { it.relativePath } }
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    "清空",
                    color = secondaryTextColor,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable { draft = emptySet() }
                )
            }

            when {
                loading -> Text(
                    "读取手机文件夹…",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(16.dp)
                )
                folders.isEmpty() -> Text(
                    "没有可选的文件夹。",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(16.dp)
                )
                else -> androidx.compose.foundation.lazy.LazyColumn(
                    // 卡片外壳与设置页的 SettingsGroup 一致。
                    // 底部留白是独立的：弹窗窗口里 navigationBarsPadding 实测拿不到手势条高度，
                    // 只靠它的话最后一行会被手势条压住 —— 也就是"名字显示不全"。
                    Modifier
                        .weight(1f)
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
                        .navigationBarsPadding()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardColor),
                    contentPadding = PaddingValues(bottom = PICKER_BOTTOM_CLEARANCE)
                ) {
                    itemsIndexed(folders, key = { _, folder -> folder.relativePath }) { index, folder ->
                        val checked = folder.relativePath in draft
                        FolderRow(
                            title = folderName(folder.relativePath),
                            subtitle = folderParent(folder.relativePath) + " · " + folder.itemCount + " 项" +
                                if (folder.hasVideo) " · 含视频" else "",
                            checked = checked,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor
                        ) {
                            draft = if (checked) draft - folder.relativePath else draft + folder.relativePath
                        }
                        if (index != folders.lastIndex) Divider(isDarkTheme)
                    }
                }
            }
        }
    }
}

/** 设置页每一行都是"标题 + 次级说明"，这里照搬：标题只放最后一段，父路径放说明里。 */
@Composable
private fun FolderRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    textColor: Color,
    secondaryTextColor: Color,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (checked) Color(0xFF0A84FF).copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0A84FF).copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Folder, contentDescription = null, tint = Color(0xFF0A84FF), modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = textColor,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
        if (checked) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "已选中",
                tint = Color(0xFF0A84FF),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** 只取最后一段当标题：整条路径塞一行必然被截断，而人认文件夹靠的就是最后那个名字。 */
private fun folderName(path: String): String = path.trimEnd('/').substringAfterLast('/')

/** 父路径放在说明行里 —— 同名的 Camera 有很多个，得能分清是哪个父目录下的。 */
private fun folderParent(path: String): String {
    val parent = path.trimEnd('/').substringBeforeLast('/', missingDelimiterValue = "")
    return parent.ifEmpty { "根目录" }
}

private fun percent(rate: Float): String = "${(rate * 100).roundToInt()}%"

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> String.format("%.1f GB", bytes / 1e9)
    bytes >= 1_000_000 -> String.format("%.1f MB", bytes / 1e6)
    bytes >= 1_000 -> "${bytes / 1000} KB"
    else -> "$bytes B"
}

/**
 * EyeGold 是 #FFD54F，白字压上去对比度只有 1.5:1；应用自己的金色按钮一律用黑字
 * （见 RecycleBinScreen 的确认按钮），这里沿用同一配对。
 */
@Composable
private fun goldButtonColors() = ButtonDefaults.buttonColors(
    containerColor = TabulaColors.EyeGold,
    contentColor = TabulaColors.CatBlack,
    disabledContainerColor = TabulaColors.EyeGold.copy(alpha = 0.38f),
    disabledContentColor = TabulaColors.CatBlack.copy(alpha = 0.5f)
)

/**
 * 次级按钮不继承主题 primary，否则深色模式下会染成金色，跟「扫描并预览」抢视觉权重。
 * 沿用应用次级按钮的配对：深色模式白字、浅色模式黑字（见 BatchCompletionScreen）。
 */
@Composable
private fun neutralButtonColors() = ButtonDefaults.outlinedButtonColors(
    contentColor = if (LocalIsDarkTheme.current) Color.White else TabulaColors.CatBlack
)

@Composable
private fun Caption(text: String, error: Boolean = false, startIndent: Dp = 64.dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) MaterialTheme.colorScheme.error else Color(0xFF8E8E93),
        modifier = Modifier.padding(start = startIndent, end = 16.dp, bottom = 12.dp)
    )
}

@Composable
private fun Detail(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = color, modifier = modifier)
}

@Composable
private fun Divider(isDarkTheme: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp)
            .height(1.dp)
            .background(if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFEFEFF1))
    )
}

@Composable
private fun ConnectionFields(vm: NasSyncViewModel) {
    var endpoint by remember { mutableStateOf(vm.endpoint) }
    var username by remember { mutableStateOf(vm.username) }
    var password by remember { mutableStateOf(vm.password) }
    var share by remember { mutableStateOf(vm.shareName) }
    var photosPath by remember { mutableStateOf(vm.photosBackupPath) }
    var quarantinePath by remember { mutableStateOf(vm.quarantinePath) }

    Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(endpoint, { endpoint = it }, label = { Text("WebDAV 地址") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(username, { username = it }, label = { Text("账号") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            password, { password = it },
            label = { Text("密码") },
            singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(share, { share = it }, label = { Text("共享名，如 sata11-…") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(photosPath, { photosPath = it }, label = { Text("相册备份相对路径") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(quarantinePath, { quarantinePath = it }, label = { Text("隔离区位置（相对共享名）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Detail("请放在相册备份目录之外，否则极空间相册会把这些照片重新索引出来", Color(0xFF8E8E93))
        OutlinedButton(
            onClick = { vm.saveConnection(endpoint, username, password, share, photosPath, quarantinePath) },
            colors = neutralButtonColors(),
            shape = RoundedCornerShape(12.dp)
        ) { Text("保存连接设置", fontWeight = FontWeight.Bold) }
        Detail(
            "只传文件名与大小等元数据到你自己的局域网 NAS；不上传任何照片或视频内容，无遥测。",
            Color(0xFF8E8E93)
        )
    }
}

@Composable
private fun PreviewCard(
    preview: SyncPreview,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    onConfirm: () -> Unit
) {
    SettingsGroup(cardColor) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Text(
                preview.headline,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = textColor
            )

            // 「副本」单独成行并加粗：一次删除会带走 NAS 上该身份的全部副本，
            // 用户看到的"1 张"可能实际动 3 个文件 —— 这是最容易误判的地方。
            if (preview.nasPathsToMove > preview.nasItemsToQuarantine) {
                Text(
                    "注意：${preview.nasItemsToQuarantine} 项在 NAS 上共有 ${preview.nasPathsToMove} 个副本，都会一起移入隔离区",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFFF9500)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Detail("手机→回收站 ${preview.phoneEntriesToTrash}", secondaryTextColor)
                Detail("NAS→隔离区 ${preview.nasItemsToQuarantine}", secondaryTextColor)
                Detail("文件副本 ${preview.nasPathsToMove}", secondaryTextColor)
            }
            if (preview.videos > 0) Detail("其中视频 ${preview.videos} 项", secondaryTextColor)
            if (preview.newlyIndexed > 0) Detail("新索引 ${preview.newlyIndexed} 项（只登记，不动文件）", secondaryTextColor)
            if (preview.movedOnly > 0) Detail("仅改路径 ${preview.movedOnly} 项", secondaryTextColor)
            if (preview.heldForBulkGate > 0) Detail("被大批量闸门拦下 ${preview.heldForBulkGate} 项", MaterialTheme.colorScheme.error)
            if (preview.unresolved > 0) Detail("无法对应 ${preview.unresolved} 项（保持不变）", secondaryTextColor)
            preview.scanProblems.forEach { Detail("扫描问题：$it", MaterialTheme.colorScheme.error) }

            if (preview.canExecute) {
                Button(
                    onClick = onConfirm,
                    colors = goldButtonColors(),
                    shape = RoundedCornerShape(12.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) { Text("按上面的内容执行", fontWeight = FontWeight.Bold) }
            } else if (preview.abort == null) {
                Detail("两端一致，没有需要执行的动作。", secondaryTextColor)
            }
        }
    }
}
@Composable
private fun ProbeCard(probe: PathProbeReport, textColor: Color, secondaryTextColor: Color) {
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(6.dp)) {
        Text(
            "逐级定位：第一个失败的层级",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = textColor
        )
        probe.steps.forEach { step ->
            val ok = step.outcome == PathProbeReport.OK
            Detail(
                (if (ok) "✔ " else "✕ ") + step.path.value,
                if (ok) secondaryTextColor else MaterialTheme.colorScheme.error
            )
        }
        Detail(
            if (probe.failedAtShareRoot) "共享根就不通：多半是共享名写错，或手机没连上家里的 WiFi。"
            else "共享根能通，问题在更深的路径。",
            secondaryTextColor
        )
    }
}

@Composable
private fun ResultCard(
    state: SyncUiState.Executed,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    vm: NasSyncViewModel
) {
    SettingsGroup(cardColor) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(6.dp)) {
            Text("执行完成", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = textColor)
            Detail("NAS 隔离 ${state.report.identitiesQuarantinedOnNas} 项（${state.report.nasPathsMoved} 个副本）", textColor)
            Detail("手机移入回收站 ${state.report.phoneEntriesTrashed} 项", textColor)
            if (state.report.phoneAwaitingConsent > 0) Detail("待系统确认 ${state.report.phoneAwaitingConsent} 项", secondaryTextColor)
            if (state.report.heldForBulkGate > 0) Detail("被闸门拦下 ${state.report.heldForBulkGate} 项", secondaryTextColor)
            state.report.nasFailures.forEach { Detail("NAS 失败：$it", MaterialTheme.colorScheme.error) }
            state.report.phoneFailures.forEach { Detail("手机失败：$it", MaterialTheme.colorScheme.error) }
            Detail(
                if (state.report.baselineCommitted) "基线已提交。重新扫描可确认状态。" else "基线未提交（有失败），下轮补做。",
                secondaryTextColor
            )
        }
    }
}
@Composable
private fun BacklogBody(
    backlog: BacklogReport,
    textColor: Color,
    secondaryTextColor: Color,
    onClean: (Set<String>) -> Unit,
    vm: NasSyncViewModel
) {
    var tab by remember(backlog) { mutableStateOf(BacklogTab.NAS_ONLY) }
    val total = backlog.nasOnly.size + backlog.phoneOnly.size

    Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Detail("差异 $total 项", textColor)
            Box(Modifier.weight(1f))
            Detail("匹配率 ${percent(backlog.phoneMatchRate)}", secondaryTextColor)
        }
        Detail("手机 ${backlog.phoneTotal} 项 / NAS ${backlog.nasTotal} 项 / 对齐 ${backlog.alignedCount} 项", secondaryTextColor)

        // 忽略是单向的，必须留一条反悔入口。
        if (vm.ignoredCount > 0) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Detail("已忽略 ${vm.ignoredCount} 项（不再列出）", secondaryTextColor)
                Box(Modifier.weight(1f))
                Text(
                    "恢复",
                    color = Color(0xFF0A84FF),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable { vm.clearIgnoredIdentities() }
                )
            }
        }

        backlog.block?.let { Detail(blockReason(it), MaterialTheme.colorScheme.error) }

        if (total > 0 && backlog.block == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BacklogTabChip("NAS 多 ${backlog.nasOnly.size}", tab == BacklogTab.NAS_ONLY, textColor) {
                    tab = BacklogTab.NAS_ONLY
                }
                BacklogTabChip("手机多 ${backlog.phoneOnly.size}", tab == BacklogTab.PHONE_ONLY, textColor) {
                    tab = BacklogTab.PHONE_ONLY
                }
                if (backlog.sizeMismatch.isNotEmpty()) {
                    BacklogTabChip("大小不同 ${backlog.sizeMismatch.size}", tab == BacklogTab.SIZE_MISMATCH, textColor) {
                        tab = BacklogTab.SIZE_MISMATCH
                    }
                }
            }
            when (tab) {
                BacklogTab.NAS_ONLY -> if (backlog.nasOnly.isNotEmpty()) {
                    NasBacklogSection(backlog, textColor, onClean, vm)
                } else {
                    Detail("NAS 上没有多余项。", secondaryTextColor)
                }

                BacklogTab.PHONE_ONLY -> if (backlog.phoneOnly.isNotEmpty()) {
                    PhoneOnlySection(backlog, textColor, secondaryTextColor, vm)
                } else {
                    Detail("手机上没有多余项。", secondaryTextColor)
                }

                BacklogTab.SIZE_MISMATCH -> SizeMismatchSection(backlog, textColor, secondaryTextColor, vm, onClean)
            }
        } else if (total == 0 && backlog.block == null) {
            Detail("两侧一致，没有需要核对的历史差异。", secondaryTextColor)
        }
    }
}

private enum class BacklogTab { NAS_ONLY, PHONE_ONLY, SIZE_MISMATCH }

@Composable
private fun BacklogTabChip(label: String, active: Boolean, textColor: Color, onClick: () -> Unit) {
    // 选中态原来是"淡蓝底 + 深色字"，深色模式下底和卡片几乎同色，字又是近黑的 —— 整颗按钮消失。
    // 现在选中 = 实心强调色 + 白字，未选中 = 中性灰底 + 正文色，两种主题下都读得出来。
    Text(
        text = label,
        fontSize = 13.sp,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        color = if (active) Color.White else textColor,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) Color(0xFF0A84FF) else Color(0xFF8E8E93).copy(alpha = 0.18f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

/**
 * 「同名但大小不同」—— 只展示，不给动作。
 *
 * 这一类的价值是**解释**：用户看到的"NAS 多出几千张"里，有相当一部分其实是同一张照片
 * 在备份时被重编码过（HEIC→JPG、二次压缩），身份键是"名字+大小"所以被拆成了两条。
 * 处置语义（保留哪边、是否覆盖）风险很高，需要单独的确认流，不能顺手给个按钮。
 */
@Composable
private fun SizeMismatchSection(
    backlog: BacklogReport,
    textColor: Color,
    secondaryTextColor: Color,
    vm: NasSyncViewModel,
    onClean: (Set<String>) -> Unit
) {
    var mode by remember(backlog) { mutableStateOf(MediaViewMode.LIST) }
    var selectionMode by remember(backlog) { mutableStateOf(false) }
    var picked by remember(backlog) { mutableStateOf(setOf<String>()) }
    var viewing by remember(backlog) { mutableStateOf<SizeMismatchItem?>(null) }

    Detail(
        "这 ${backlog.sizeMismatch.size} 组同名但字节数不同。多半是备份时被重编码过，" +
            "所以被算成了两条独立身份。它们目前**不会被自动处理**。",
        secondaryTextColor
    )

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f))
        if (selectionMode) {
            Text(
                "完成",
                color = Color(0xFF0A84FF),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.clickable { selectionMode = false }
            )
        }
        ViewModeToggle(mode, textColor) { mode = it }
    }

    // 处置 = 把 NAS 上的旧版本搬进隔离区，手机那份保持不动。
    // 复用已有的 QuarantineBacklog，不引入"覆盖"语义 —— 覆盖是唯一会丢数据的操作。
    val pickedItems = backlog.sizeMismatch.filter { it.nasIdentity.key in picked }
    if (pickedItems.isNotEmpty()) {
        Button(
            onClick = { onClean(pickedItems.map { it.nasIdentity.key }.toSet()) },
            colors = goldButtonColors(),
            shape = RoundedCornerShape(10.dp),
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "把选中的 ${pickedItems.size} 个 NAS 旧版移入隔离区",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Detail("手机上的版本不动；NAS 上的旧版本可随时在隔离区还原。", secondaryTextColor)
    }

    val byId = remember(backlog) { backlog.sizeMismatch.associateBy { it.nasIdentity.key + "|" + it.phoneIdentity.key } }
    MediaBrowser(
        items = backlog.sizeMismatch.map { item ->
            BrowserItem(
                id = item.nasIdentity.key + "|" + item.phoneIdentity.key,
                title = item.displayName,
                subtitle = "NAS ${formatBytes(item.nasSizeBytes ?: 0L)} ↔ 手机 ${formatBytes(item.phoneSizeBytes ?: 0L)}",
                isVideo = item.isVideo
            )
        },
        mode = mode,
        selected = picked,
        selectionMode = selectionMode,
        onSelect = { id ->
            selectionMode = true
            picked = picked + id
        },
        onToggle = { id ->
            selectionMode = true
            picked = if (id in picked) picked - id else picked + id
        },
        onOpen = { id -> viewing = byId[id] },
        tileColor = if (LocalIsDarkTheme.current) Color(0xFF1C1C1E) else Color.White,
        textColor = textColor,
        secondaryTextColor = secondaryTextColor,
        modifier = Modifier.heightIn(max = 520.dp)
    ) { browserItem, thumbModifier ->
        val item = byId[browserItem.id]
        Box(
            thumbModifier.background(Color(0xFF8E8E93).copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            RemoteNasThumbnail(
                path = item?.nasPaths?.firstOrNull(),
                displayName = browserItem.title,
                vm = vm,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    viewing?.let { item ->
        val path = item.nasPaths.firstOrNull()
        MediaViewerOverlay(
            title = item.displayName,
            subtitle = "NAS ${formatBytes(item.nasSizeBytes ?: 0L)} ↔ 手机 ${formatBytes(item.phoneSizeBytes ?: 0L)}",
            preview = rememberCachedThumbnail(path, vm),
            videoUrl = if (path != null && item.isVideo) vm.urlFor(path) else null,
            videoAuthHeader = vm.authHeader(),
            loadOriginal = if (path != null && !item.isVideo) {
                { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadOriginalBitmap(vm.urlFor(path), vm.authHeader()) } }
            } else null,
            onDismiss = { viewing = null }
        )
    }
}

@Composable
private fun NasBacklogSection(
    backlog: BacklogReport,
    textColor: Color,
    onClean: (Set<String>) -> Unit,
    vm: NasSyncViewModel
) {
    var listShown by remember(backlog) { mutableStateOf(false) }
    var mode by remember(backlog) { mutableStateOf(MediaViewMode.GRID) }
    var selectionMode by remember(backlog) { mutableStateOf(false) }
    var picked by remember(backlog) { mutableStateOf(setOf<String>()) }
    var viewing by remember(backlog) { mutableStateOf<NasOnlyItem?>(null) }
    val secondaryTextColor = Color(0xFF8E8E93)

    Spacer(Modifier.height(10.dp))
    Divider(LocalIsDarkTheme.current)
    OutlinedButton(
        onClick = { listShown = !listShown },
        colors = neutralButtonColors(),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) { Text(if (listShown) "收起 NAS 独有清单" else "查看 NAS 独有清单（${backlog.nasOnly.size} 项）", fontWeight = FontWeight.Bold) }

    if (!listShown) {
        Detail("NAS 上多出 ${backlog.nasOnly.size} 项（手机侧从未有过，或已手动清掉）", secondaryTextColor)
        return
    }

    val selectedItems = backlog.nasOnly.filter { it.identity.key in picked }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                selectionMode = true
                picked = if (picked.isEmpty()) backlog.nasOnly.map { it.identity.key }.toSet() else emptySet()
            }
    ) {
        Checkbox(
            checked = picked.isNotEmpty() && picked.size == backlog.nasOnly.size,
            onCheckedChange = { checkedAll ->
                selectionMode = true
                picked = if (checkedAll) backlog.nasOnly.map { item -> item.identity.key }.toSet() else emptySet()
            }
        )
        Text("全选 ${backlog.nasOnly.size} 项", style = MaterialTheme.typography.bodySmall, color = textColor)
        Box(Modifier.weight(1f))
        if (selectionMode) {
            Text(
                "完成",
                color = Color(0xFF0A84FF),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.clickable { selectionMode = false }
            )
        }
        ViewModeToggle(mode, textColor) { mode = it }
    }

    // 忽略：零风险处置。历史累积里常常先要"别再来烦我"，而不是删除。
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = {
                vm.ignoreIdentities(selectedItems.map { it.identity.key }.toSet())
                picked = emptySet()
            },
            enabled = selectedItems.isNotEmpty(),
            colors = neutralButtonColors(),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
        ) { Text("忽略 ${selectedItems.size}", fontSize = 13.sp) }

        if (backlog.canCleanUp) {
            Button(
                onClick = { onClean(selectedItems.map { it.identity.key }.toSet()) },
                enabled = selectedItems.isNotEmpty(),
                colors = goldButtonColors(),
                shape = RoundedCornerShape(10.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    if (selectedItems.isEmpty()) "先勾选" else "隔离 ${selectedItems.size}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
    Detail(
        if (selectionMode) "单击勾选，长按后拖动可连续勾选。「忽略」只是不再列出，不动任何文件。"
        else "长按任意一张进入选择；「忽略」只是不再列出，不动任何文件。",
        secondaryTextColor
    )

    val byId = remember(backlog) { backlog.nasOnly.associateBy { it.identity.key } }
    MediaBrowser(
        items = backlog.nasOnly.map { item ->
            BrowserItem(
                id = item.identity.key,
                title = item.identity.key.substringBeforeLast('@'),
                subtitle = item.paths.firstOrNull()?.trimEnd('/')?.split('/')?.takeLast(2)?.joinToString("/").orEmpty() +
                    " · " + formatBytes(item.sizeBytes ?: 0L) +
                    if (item.paths.size > 1) " · NAS ${item.paths.size} 处" else "",
                isVideo = isVideoName(item.identity.key.substringBeforeLast('@'))
            )
        },
        mode = mode,
        selected = picked,
        selectionMode = selectionMode,
        onSelect = { id ->
            selectionMode = true
            picked = picked + id
        },
        onToggle = { id ->
            selectionMode = true
            picked = if (id in picked) picked - id else picked + id
        },
        onOpen = { id -> viewing = byId[id] },
        tileColor = if (LocalIsDarkTheme.current) Color(0xFF1C1C1E) else Color.White,
        textColor = textColor,
        secondaryTextColor = secondaryTextColor,
        modifier = Modifier.heightIn(max = 520.dp)
    ) { browserItem, thumbModifier ->
        RemoteNasThumbnail(
            path = byId[browserItem.id]?.paths?.firstOrNull(),
            displayName = browserItem.title,
            vm = vm,
            modifier = thumbModifier
        )
    }

    viewing?.let { item ->
        val path = item.paths.firstOrNull()
        MediaViewerOverlay(
            title = item.identity.key.substringBeforeLast('@'),
            subtitle = path?.trimEnd('/')?.split('/')?.takeLast(2)?.joinToString("/").orEmpty(),
            preview = rememberCachedThumbnail(path, vm),
            videoUrl = if (path != null && isVideoName(item.identity.key)) vm.urlFor(path) else null,
            videoAuthHeader = vm.authHeader(),
            loadOriginal = if (path != null && !isVideoName(item.identity.key)) {
                { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadOriginalBitmap(vm.urlFor(path), vm.authHeader()) } }
            } else null,
            onDismiss = { viewing = null }
        )
    }
}

@Composable
private fun PhoneOnlySection(
    backlog: BacklogReport,
    textColor: Color,
    secondaryTextColor: Color,
    vm: NasSyncViewModel
) {
    val context = LocalContext.current
    var listShown by remember(backlog) { mutableStateOf(false) }
    var picked by remember(backlog) { mutableStateOf(setOf<String>()) }
    var mode by remember(backlog) { mutableStateOf(MediaViewMode.GRID) }
    var selectionMode by remember(backlog) { mutableStateOf(false) }
    var viewing by remember(backlog) { mutableStateOf<PhoneOnlyItem?>(null) }

    val shown = backlog.phoneOnly
    val selectedItems = shown.filter { it.identity.key in picked }
    val selectedUris = selectedItems.flatMap { it.uris }

    Spacer(Modifier.height(10.dp))
    Divider(LocalIsDarkTheme.current)
    OutlinedButton(
        onClick = { listShown = !listShown },
        colors = neutralButtonColors(),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) { Text(if (listShown) "收起手机独有清单" else "查看手机独有清单（${backlog.phoneOnly.size} 项）", fontWeight = FontWeight.Bold) }

    if (!listShown) {
        Detail("这些照片 NAS 上没有。可能是你从没备份过，也可能是你在 NAS 上删掉了它 —— 只有你自己能分辨。", secondaryTextColor)
        return
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                picked = if (picked.isEmpty()) shown.map { it.identity.key }.toSet() else emptySet()
            }
    ) {
        Checkbox(
            checked = picked.isNotEmpty() && picked.size == shown.size,
            onCheckedChange = {
                picked = if (it) shown.map { item -> item.identity.key }.toSet() else emptySet()
            }
        )
        Text("全选 ${shown.size} 项", style = MaterialTheme.typography.bodySmall, color = textColor)
        Box(Modifier.weight(1f))
        if (selectionMode) {
            Text(
                "完成",
                color = Color(0xFF0A84FF),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.clickable { selectionMode = false }
            )
        }
        ViewModeToggle(mode, textColor) { mode = it }
    }

    if (vm.phoneOnlyAwaitingConsent > 0) {
        OutlinedButton(
            onClick = {
                val sender = vm.pendingConsentRequest()
                if (sender != null) {
                    (context as? Activity)?.startIntentSenderForResult(sender, REQUEST_TRASH_CONSENT, null, 0, 0, 0)
                    vm.notifyPhoneOnlyConsentHandled()
                    picked = emptySet()
                } else {
                    Toast.makeText(context, "没有待确认的回收站请求", Toast.LENGTH_SHORT).show()
                }
            },
            colors = neutralButtonColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        ) { Text("去系统确认移入回收站（${vm.phoneOnlyAwaitingConsent} 项）", fontWeight = FontWeight.Bold) }
        Detail("系统弹窗确认后才真正进回收站。", secondaryTextColor)
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    vm.ignoreIdentities(selectedItems.map { it.identity.key }.toSet())
                    picked = emptySet()
                },
                enabled = selectedItems.isNotEmpty(),
                colors = neutralButtonColors(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) { Text("忽略 ${selectedItems.size}", fontSize = 13.sp) }
            Button(
                onClick = { vm.deletePhoneOnly(selectedUris) },
                enabled = selectedItems.isNotEmpty(),
                colors = goldButtonColors(),
                shape = RoundedCornerShape(10.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                modifier = Modifier.weight(1.4f)
            ) {
                Text(
                    if (selectedItems.isEmpty()) "先勾选" else "移入回收站 ${selectedItems.size}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
        Detail("进手机系统回收站，30 天内可在系统相册里还原；NAS 侧不受影响。", secondaryTextColor)
    }
    val byId = remember(shown) { shown.associateBy { it.identity.key } }
    MediaBrowser(
        items = shown.map { item ->
            BrowserItem(
                id = item.identity.key,
                title = item.identity.key.substringBeforeLast('@'),
                subtitle = item.relativePaths.joinToString(" · ") {
                    it.trimEnd('/').split('/').takeLast(2).joinToString("/")
                } + " · " + formatBytes(Identities.sizeBytesOf(item.identity) ?: 0L) +
                    if (item.uris.size > 1) " · 本机 ${item.uris.size} 处" else "",
                isVideo = item.mediaType == MediaType.VIDEO
            )
        },
        mode = mode,
        selected = picked,
        selectionMode = selectionMode,
        onSelect = { id ->
            selectionMode = true
            picked = picked + id
        },
        onToggle = {
            id ->
            selectionMode = true
            picked = if (id in picked) picked - id else picked + id
        },
        onOpen = { id -> viewing = byId[id] },
        tileColor = if (LocalIsDarkTheme.current) Color(0xFF1C1C1E) else Color.White,
        textColor = textColor,
        secondaryTextColor = secondaryTextColor,
        modifier = Modifier.heightIn(max = 520.dp)
    ) { browserItem, thumbModifier ->
        val uri = byId[browserItem.id]?.uris?.firstOrNull()
        Box(
            thumbModifier.background(Color(0xFF8E8E93).copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            if (uri != null) {
                coil.compose.AsyncImage(
                    model = uri,
                    contentDescription = browserItem.title,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Outlined.Image, contentDescription = null, tint = Color(0xFF8E8E93))
            }
        }
    }

    viewing?.let { item ->
        MediaViewerOverlay(
            title = item.identity.key.substringBeforeLast('@'),
            subtitle = item.relativePaths.firstOrNull()?.trimEnd('/')?.split('/')?.takeLast(2)?.joinToString("/").orEmpty(),
            preview = null,
            localUri = item.uris.firstOrNull(),
            onDismiss = { viewing = null }
        )
    }
}

private fun blockReason(block: BacklogBlock): String = when (block) {
    BacklogBlock.SCAN_INCOMPLETE -> "扫描不完整，积压清单不可信，本轮不给出。"
    BacklogBlock.PHONE_SIDE_EMPTY ->
        "手机侧一项都没读到（多半是没给照片权限）。此时整个 NAS 库都会看起来像\"手机删掉了\"，" +
            "隔离等于把备份全搬走 —— 已强制拦下。"
    BacklogBlock.MATCH_RATE_TOO_LOW ->
        "匹配率过低：手机上的照片在 NAS 上大面积找不到。增量备份下这不该发生，" +
            "多半是备份工具改过文件名或备份没覆盖全库。先核对，别清。"
}
private const val REQUEST_TRASH_CONSENT = 4021

/** 网格缩略图的解码目标尺寸。查看器取首帧时必须用同一档，否则缓存键对不上。 */
private const val THUMB_TARGET_DP = 220

/** 文件夹列表末尾的留白，让最后一行能滚到手势条上方。 */
private val PICKER_BOTTOM_CLEARANCE = 48.dp

/**
 * 查看器点开的第一帧：网格里刚解出来的那张。读不到就返回 null，让它直接从原图开始 ——
 * 这一格只是"立刻有画面"，不参与任何判断。
 */
@Composable
private fun rememberCachedThumbnail(path: String?, vm: NasSyncViewModel): android.graphics.Bitmap? {
    val targetPx = with(androidx.compose.ui.platform.LocalDensity.current) { THUMB_TARGET_DP.dp.toPx().toInt() }
    return remember(path) { path?.let { cachedThumbnail(vm.urlFor(it), targetPx) } }
}


/**
 * NAS 独有清单的缩略图。与隔离区共用同一套取图逻辑（远端字节 + 降采样 + 字节计量缓存），
 * 只是路径来源不同：这里是备份目录下的原路径，不是隔离区里的路径。
 */
@Composable
private fun RemoteNasThumbnail(
    path: String?,
    displayName: String,
    vm: NasSyncViewModel,
    modifier: Modifier
) {
    val isVideo = isVideoName(displayName)
    val targetPx = with(androidx.compose.ui.platform.LocalDensity.current) { THUMB_TARGET_DP.dp.toPx().toInt() }
    var frame by remember(path) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(path) {
        if (path == null) return@LaunchedEffect
        val url = vm.urlFor(path)
        val auth = vm.authHeader()
        if (isVideo) {
            frame = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadVideoFrame(url, auth, targetPx) }
        } else {
            frame = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                loadImageThumbnail(url, auth, targetPx, prefixOnly = true)
            }
            kotlinx.coroutines.delay(300)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                loadImageThumbnail(url, auth, targetPx, prefixOnly = false)
            }?.let { frame = it }
        }
    }

    Box(
        modifier.background(Color(0xFF8E8E93).copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = frame
        when {
            bitmap != null -> androidx.compose.foundation.Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = displayName,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            isVideo -> Icon(Icons.Outlined.PlayCircleOutline, contentDescription = "视频", tint = Color(0xFF8E8E93))
            else -> Icon(Icons.Outlined.Image, contentDescription = "照片", tint = Color(0xFF8E8E93))
        }
    }
}
