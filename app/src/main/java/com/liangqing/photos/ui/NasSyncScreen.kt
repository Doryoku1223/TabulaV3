package com.liangqing.photos.ui

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.liangqing.photos.app.NasDuplicateUiPolicy
import com.liangqing.photos.app.progressText
import com.liangqing.photos.sync.SyncPolicy
import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.IntentSender
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.foundation.background
import com.tabula.v3.ui.components.lqScreenBackground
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.RuleFolder
// r614（用户报障⑧）：密码显隐开关的两个图标。
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
// r614（用户报障⑧）：浅色模式下输入框/按钮描边显式取色用。
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tabula.v3.data.repository.NasDuplicatePolicy
import com.tabula.v3.data.repository.StorageStatsManager
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqRadius
import kotlin.math.roundToInt
import com.liangqing.photos.app.ConnectionStatus
import com.liangqing.photos.app.NasSyncViewModel
import com.liangqing.photos.app.SyncPreview
import com.liangqing.photos.app.SyncUiState
import com.liangqing.photos.phone.PhoneFolder
import com.liangqing.photos.nas.PathProbeReport
import com.liangqing.photos.sync.AbortReason
import com.liangqing.photos.sync.BacklogBlock
import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.NasDeletePolicy
import com.liangqing.photos.sync.PhoneDeletePolicy
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.screens.Divider
import com.tabula.v3.ui.screens.SectionHeader
import com.tabula.v3.ui.screens.SettingsSection
import com.tabula.v3.ui.screens.SettingsSpacing
import com.tabula.v3.ui.screens.SettingsGroup
import com.tabula.v3.ui.screens.CustomBottomSheet
import com.tabula.v3.ui.screens.OptionItem
import com.tabula.v3.ui.screens.SettingsItem
import com.tabula.v3.ui.screens.SettingsSwitchItem
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqColor

/**
 * 外观完全复用应用既有设置页的构件（SectionHeader / SettingsGroup / Divider / SettingsSwitchItem），
 * 因此深色模式与「液态玻璃」模式会自动跟随，不需要在这里另写一套配色。
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun NasSyncScreen(
    onBack: () -> Unit,
    /** 「去图库看清单」：整页直接跳到图库，不在同步设置里再放一份图片浏览。 */
    onOpenGallery: () -> Unit = {},
    /** 「同步历史报告」：每一轮扫描的时间、两侧总数、四类差异与熔断/失败原因。 */
    onOpenHistory: () -> Unit = {},
    /** Activity 级的系统回收站授权入口。必须由 Activity 发起，页面自己 startIntentSenderForResult 收不到回调。 */
    onRequestTrashConsent: (IntentSender, (Boolean) -> Unit) -> Unit
) {
    val application = LocalContext.current.applicationContext as Application
    val vm: NasSyncViewModel = viewModel(factory = ViewModelProvider.AndroidViewModelFactory(application))
    // r266：逐项放行弹窗的状态已收进 NasResultSection，页面顶层不再持有。
    // r200 ④ 后台周期扫描：周期 / 允许时段两个选择面板。
    var showPeriodSheet by remember { mutableStateOf(false) }
    var showWindowSheet by remember { mutableStateOf(false) }
    /** Android 13+ 通知授权。拒绝也不拦扫描，Worker 里 canNotify 会再判一次。 */
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 静默：拒绝时 NasNotifier 自行跳过 */ }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val isDarkTheme = LocalIsDarkTheme.current
    // 配色逐条对齐 SettingsScreen 的同名变量，液态玻璃模式下由 SettingsGroup 自己换玻璃底，
    // 这里不能再叠一层半透明白，否则卡片会比其他设置页更亮。
    val backgroundColor = LqColor.background(isDarkTheme)
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    val cardColor = when {
        isLiquidGlass -> TabulaColors.LiquidGlass.GlassSurface
        isDarkTheme -> Color(0xFF1C1C1E)
        else -> Color.White
    }
    val textColor = when {
        // 液态玻璃深色档是深色渐变底，必须白字。
        isLiquidGlass -> if (isDarkTheme) Color.White else Color.Black
        isDarkTheme -> Color.White
        else -> Color.Black
    }
    val secondaryTextColor = if (isLiquidGlass && isDarkTheme)
        Color(0xFFD0D0D0) else LqColor.secondaryText()

    val state = vm.state
    val policy = vm.policy
    var showFolderPicker by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    // 自动扫描间隔选择弹窗（与设置页「彻底删除方式」同一交互：SettingsItem 行 + BottomSheet 选项）
    var showAutoScanSheet by remember { mutableStateOf(false) }
    val mirrorPhone = policy.phoneDelete == PhoneDeletePolicy.MIRROR
    val mirrorNas = policy.nasDelete == NasDeletePolicy.MIRROR

    // 配置齐全就让页面自己先测一次：用户最想知道"通没通"，不该还要再点一下。
    LaunchedEffect(Unit) {
        if (!vm.nasEnabled) return@LaunchedEffect
        vm.ensureConnectionChecked()
        // 先把上一次的清单摆出来（冷启动重扫全库要几十秒，只给空白等于没有这个功能），
        // 过期则在后台对齐 —— 见 NasSyncViewModel.restoreCachedBacklog。
        vm.restoreCachedBacklog()
    }

    Column(
        Modifier
            .fillMaxSize()
            .then(lqScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor))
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
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = LqFont.Title),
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
            // r266 方案 A：首屏从 10 个平级块收成 4 个有标题的语义区。
            // ① 状态卡 / ② 本轮结果 / ③ 常用 —— 只在启用 NAS 时出现。
            if (vm.nasEnabled) {
                NasStatusCard(vm, state, cardColor, textColor, secondaryTextColor, isDarkTheme)
                NasResultSection(
                    vm = vm,
                    state = state,
                    cardColor = cardColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    isDarkTheme = isDarkTheme,
                    onOpenGallery = onOpenGallery,
                    onRequestTrashConsent = onRequestTrashConsent
                )
                SettingsSection("常用", textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                    NasCommonCard(
                        vm = vm,
                        cardColor = cardColor,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        isDarkTheme = isDarkTheme,
                        onOpenGallery = onOpenGallery,
                        onOpenHistory = onOpenHistory
                    )
                }
            }

            // ④ 设置：总开关始终可见（未启用时整页只剩这一张卡）。
            SettingsSection("设置", textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                NasEnableCard(vm, cardColor, textColor, isDarkTheme)
            }

            if (vm.nasEnabled) {
                // 连接、备份范围、方向开关都属于「一次性配置」，默认收起。
                SettingsGroup(cardColor) {
                    SettingsItem(
                        icon = Icons.Outlined.Cloud,
                        iconTint = LqColor.secondaryText(),
                        title = if (showSettings) "收起同步设置" else "同步设置",
                        value = "连接 / 备份范围 / 方向 / 自动扫描",
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = { showSettings = !showSettings }
                    )
                }

            if (showSettings) {
                SettingsSection("连接", textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                    SettingsGroup(cardColor) {
                        ConnectionStatusRow(vm, textColor, secondaryTextColor)
                        Divider(isDarkTheme)
                        ConnectionFields(vm)
                    }
                }

                SettingsSection("备份范围", textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                    SettingsGroup(cardColor) {
                        // 与设置页的其它条目用同一个 SettingsItem：图标底色块、标题、右侧值、箭头都由它决定。
                        // 之前这里手搓了一行，图标尺寸、缩进、右侧文字样式都和别处不一样，整页看着"没对齐"。
                        SettingsItem(
                            icon = Icons.Outlined.Folder,
                            iconTint = LqColor.AccentBlue,
                            title = "同步的手机文件夹",
                            value = if (vm.syncFolders.isEmpty()) "全部" else "已选 ${vm.syncFolders.size} 个",
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            onClick = {
                                vm.loadPhoneFolders()
                                showFolderPicker = true
                            }
                        )
                        Divider(isDarkTheme)
                        Caption(
                            "只同步这里选中的文件夹。没备份到 NAS 的文件夹如果不排除，会永远出现在「手机独有」里，" +
                                "清单和匹配率都不准。默认全部。"
                        )
                    }
                }

                SettingsSection("同步方向（各自独立）", textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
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
                                "手机删掉的会隔离到 NAS 的 _liangqing_quarantine，可在「图库 → 隔离区」逐项放回，直到你手动删除。注意：备份完删手机腾空间也会连带删 NAS 备份。"
                            else
                                "NAS 保持不动。后果：手机这份从此没有 NAS 备份，两个库永久分叉，工具不再提示。"
                        )

                        Divider(isDarkTheme)

                        SettingsSwitchItem(
                            icon = Icons.Outlined.CloudDone,
                            iconTint = LqColor.AccentBlue,
                            title = "NAS 删除时：镜像删除",
                            textColor = textColor,
                            checked = mirrorNas,
                            onCheckedChange = { vm.updatePolicy(mirrorPhone, it, policy.allowBulkMirror) }
                        )
                        Caption(
                            if (mirrorNas)
                                "NAS 上消失的照片会进手机系统「最近删除」，保留期限由系统决定，可在那里恢复。"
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

                SettingsSection("自动扫描", textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                    SettingsGroup(cardColor) {
                        SettingsItem(
                            icon = Icons.Outlined.Autorenew,
                            iconTint = LqColor.AccentBlue,
                            title = "打开 App 时自动扫描",
                            value = when (vm.autoScanIntervalMinutes) {
                                0 -> "每次都扫"
                                -1 -> "仅手动扫描"
                                else -> "间隔 " + vm.autoScanIntervalMinutes + " 分钟"
                            },
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            onClick = { showAutoScanSheet = true }
                        )
                        Divider(isDarkTheme)
                        Caption("只在 WiFi 下自动扫描；手动刷新不受间隔与网络限制。")
                        InfoDetail(
                            "自动扫描只在 WiFi（非计费网络）下跑，移动数据下会跳过、下次开 App 再试；" +
                                "节流期间打开 App 只显示上次扫描结果，不联网；手动刷新（NAS 同步页按钮、图库刷新、" +
                                "清单页重新扫描）永远立即扫，不受间隔与网络限制。"
                        )
                    }
                }

                // r200 ⑥：上次执行断点。只提示，用户不点就完全不生效。
                if (vm.offersResume()) {
                    SettingsSection("上次执行", textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                        SettingsGroup(cardColor) {
                            SettingsItem(
                                icon = Icons.Outlined.History,
                                iconTint = Color(0xFFFF9500),
                                title = com.liangqing.photos.sync.ExecutionCheckpointPolicy.progressLabel(vm.checkpoint),
                                value = "继续",
                                textColor = textColor,
                                secondaryTextColor = secondaryTextColor,
                                onClick = { vm.resumeLastExecution() }
                            )
                            Divider(isDarkTheme)
                            Caption("重新扫描并跳过上次已完成的项；仍需你在预览里确认才会执行，不会自动动文件。")
                        }
                    }
                }

                // r200 ④/⑤：后台周期扫描与通知。复用设置页同款构件，深浅主题自动跟随。
                SettingsSection("后台周期扫描", textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                    SettingsGroup(cardColor) {
                        SettingsSwitchItem(
                            icon = Icons.Outlined.Autorenew,
                            iconTint = LqColor.AccentBlue,
                            title = "启用后台周期扫描",
                            textColor = textColor,
                            checked = vm.schedule.enabled,
                            onCheckedChange = { enabled ->
                                if (enabled && vm.schedule.notifyEnabled) requestNotificationPermissionIfNeeded()
                                vm.updateSchedule(vm.schedule.copy(enabled = enabled))
                            }
                        )
                        Divider(isDarkTheme)
                        SettingsItem(
                            icon = Icons.Outlined.Autorenew,
                            iconTint = LqColor.secondaryText(),
                            title = "扫描周期",
                            value = com.liangqing.photos.nas.NasSchedulePolicy.periodLabel(vm.schedule.intervalHours),
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            onClick = { showPeriodSheet = true }
                        )
                        Divider(isDarkTheme)
                        SettingsSwitchItem(
                            icon = Icons.Outlined.Cloud,
                            iconTint = Color(0xFF34C759),
                            title = "仅充电时扫描",
                            textColor = textColor,
                            checked = vm.schedule.requireCharging,
                            onCheckedChange = { vm.updateSchedule(vm.schedule.copy(requireCharging = it)) }
                        )
                        Divider(isDarkTheme)
                        SettingsSwitchItem(
                            icon = Icons.Outlined.Cloud,
                            iconTint = Color(0xFF34C759),
                            title = "仅 WiFi（非计费网络）",
                            textColor = textColor,
                            checked = vm.schedule.requireUnmetered,
                            onCheckedChange = { vm.updateSchedule(vm.schedule.copy(requireUnmetered = it)) }
                        )
                        Divider(isDarkTheme)
                        SettingsItem(
                            icon = Icons.Outlined.History,
                            iconTint = LqColor.secondaryText(),
                            title = "允许时段",
                            value = com.liangqing.photos.nas.NasSchedulePolicy.windowLabel(
                                vm.schedule.startHour, vm.schedule.endHour
                            ),
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            onClick = { showWindowSheet = true }
                        )
                        Divider(isDarkTheme)
                        SettingsSwitchItem(
                            icon = Icons.Outlined.CloudDone,
                            iconTint = LqColor.AccentBlue,
                            title = "扫描完成通知",
                            textColor = textColor,
                            checked = vm.schedule.notifyEnabled,
                            onCheckedChange = { notify ->
                                if (notify) requestNotificationPermissionIfNeeded()
                                vm.updateSchedule(vm.schedule.copy(notifyEnabled = notify))
                            }
                        )
                        Divider(isDarkTheme)
                        Caption("后台只做只读扫描，不执行任何删除 / 隔离。")
                        InfoDetail(
                            "后台只做只读扫描与对账，不执行任何删除 / 隔离。App 没打开时按系统调度运行，" +
                                "国产 ROM 可能延迟；没授权通知时照常扫描，只是不弹提醒。"
                        )
                    }
                }
            }

            // 「文件到底在哪」直接写出来；4 行长说明收进「ⓘ 详情」，实测结论原文一个字不删。
            if (vm.endpoint.isNotBlank() && vm.shareName.isNotBlank()) {
                SettingsGroup(cardColor) {
                    Column(
                        Modifier.padding(top = 16.dp, start = 16.dp, end = 16.dp),
                        Arrangement.spacedBy(4.dp)
                    ) {
                        Detail("NAS 上的备份目录", secondaryTextColor)
                        Detail(
                            "/" + vm.shareName.trim('/') + "/" + vm.photosBackupPath.trim('/'),
                            textColor
                        )
                    }
                    InfoDetail(
                        "在极空间里就是「" + vm.shareName + "」共享下的 " + vm.photosBackupPath + "。\n" +
                            "按月份归档是极空间后来才加的功能（2026-10-31 对整库逐层核对：Camera 上层约 15400 个是老备份，" +
                            "月份目录 2021–2024 只有约 130 个、2025 年 1429 个、2026 年 1986 个）：较早备份的照片仍留在原文件夹，" +
                            "较新备份的会进月份子目录（如 Camera/2026-07/）。" +
                            "工具递归扫描，文件在哪一层都算数；同一张照片若有重复副本，隔离时会一起搬走。"
                    )
                }
            }

            // r266：扫描按钮与两行时间已并入 NasStatusCard；三份报告已并入
            // NasCommonCard（重复文件 / 抽样检测）与 NasResultSection（跳过的目录）。

            // r266：状态分支与逐项放行弹窗已并入 NasResultSection；
            // 「在图库中查看 / 同步历史报告」两行与三份只读报告已并入 NasCommonCard，功能一个没少。

            Spacer(Modifier.height(28.dp).navigationBarsPadding())
            }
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

    // 自动扫描间隔：与设置页「彻底删除方式」同一交互形态（BottomSheet + OptionItem）。
    if (showAutoScanSheet) {
        CustomBottomSheet(
            title = "打开 App 时自动扫描",
            onDismiss = { showAutoScanSheet = false },
            containerColor = cardColor,
            textColor = textColor
        ) {
            com.tabula.v3.ui.screens.OptionItem(
                "每次都扫", vm.autoScanIntervalMinutes == 0, LqColor.AccentBlue, textColor
            ) {
                vm.updateAutoScanInterval(0)
                showAutoScanSheet = false
            }
            com.tabula.v3.ui.screens.OptionItem(
                "间隔 15 分钟", vm.autoScanIntervalMinutes == 15, LqColor.AccentBlue, textColor
            ) {
                vm.updateAutoScanInterval(15)
                showAutoScanSheet = false
            }
            com.tabula.v3.ui.screens.OptionItem(
                "间隔 30 分钟", vm.autoScanIntervalMinutes == 30, LqColor.AccentBlue, textColor
            ) {
                vm.updateAutoScanInterval(30)
                showAutoScanSheet = false
            }
            com.tabula.v3.ui.screens.OptionItem(
                "仅手动扫描", vm.autoScanIntervalMinutes == -1, LqColor.AccentBlue, textColor
            ) {
                vm.updateAutoScanInterval(-1)
                showAutoScanSheet = false
            }
        }
    }

    // r200 ④ 扫描周期：只给预设值，避免 WorkManager 周期低于 15 分钟下限。
    if (showPeriodSheet) {
        CustomBottomSheet(
            title = "扫描周期",
            onDismiss = { showPeriodSheet = false },
            containerColor = cardColor,
            textColor = textColor
        ) {
            com.liangqing.photos.nas.NasSchedulePolicy.PERIOD_HOURS.forEach { hours ->
                OptionItem(
                    com.liangqing.photos.nas.NasSchedulePolicy.periodLabel(hours),
                    vm.schedule.intervalHours == hours,
                    LqColor.AccentBlue, textColor
                ) {
                    vm.updateSchedule(vm.schedule.copy(intervalHours = hours))
                    showPeriodSheet = false
                }
            }
        }
    }

    // r200 ④ 允许时段：全天 / 白天 / 夜间（跨午夜那支由纯函数判）。
    if (showWindowSheet) {
        CustomBottomSheet(
            title = "允许时段",
            onDismiss = { showWindowSheet = false },
            containerColor = cardColor,
            textColor = textColor
        ) {
            listOf(0 to 0, 8 to 22, 22 to 8).forEach { (start, end) ->
                OptionItem(
                    com.liangqing.photos.nas.NasSchedulePolicy.windowLabel(start, end),
                    vm.schedule.startHour == start && vm.schedule.endHour == end,
                    LqColor.AccentBlue, textColor
                ) {
                    vm.updateSchedule(vm.schedule.copy(startHour = start, endHour = end))
                    showWindowSheet = false
                }
            }
        }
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
    val backgroundColor = LqColor.background(isDarkTheme)
    val cardColor = com.tabula.v3.ui.components.lqCardColor(isDarkTheme)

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
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = LqFont.Title),
                    color = textColor,
                    modifier = Modifier.align(Alignment.Center)
                )
                TextButton(
                    onClick = { onConfirm(draft) },
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) { Text("确定", color = LqColor.AccentBlue, fontWeight = FontWeight.Bold) }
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
                    color = LqColor.AccentBlue,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { draft = folders.mapTo(HashSet()) { it.relativePath } }
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    "清空",
                    color = secondaryTextColor,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { draft = emptySet() }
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
                    // r177：选择集里可能有"已不在手机上"的残留键（文件夹被删/改名、媒体库重建后
                    // 路径变了）。此前它们被计入"已选 N 个"却不出现在列表里 —— 用户勾了 13 个
                    // 看到的却是 14。列出来让人看得见、可取消；**不自动清除**：媒体库重建时文件夹
                    // 会暂时消失，自动清会让勾选集悄悄缩水（清空了更糟：空集合 = 全部）。
                    val currentKeys = folders.mapTo(HashSet()) { it.relativePath }
                    val staleKeys = draft.filterNot { it in currentKeys }.sorted()
                    if (staleKeys.isNotEmpty()) {
                        item(key = "stale_header") {
                            Text(
                                "以下 ${staleKeys.size} 个文件夹当前不在手机上（仍然计入范围，点一下可去掉）：",
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryTextColor,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                            Divider(isDarkTheme)
                        }
                        itemsIndexed(staleKeys, key = { _, key -> key }) { index, key ->
                            val checked = key in draft
                            FolderRow(
                                title = folderName(key),
                                subtitle = folderParent(key) + " · 已不在手机上",
                                checked = checked,
                                textColor = textColor,
                                secondaryTextColor = secondaryTextColor
                            ) {
                                draft = if (checked) draft - key else draft + key
                            }
                            if (index != staleKeys.lastIndex) Divider(isDarkTheme)
                        }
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
            .background(if (checked) LqColor.AccentBlue.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(LqColor.AccentBlue.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Folder, contentDescription = null, tint = LqColor.AccentBlue, modifier = Modifier.size(20.dp))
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
                tint = LqColor.AccentBlue,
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

/**
 * EyeGold 是 #FFD54F，白字压上去对比度只有 1.5:1；应用自己的金色按钮一律用黑字
 * （见 RecycleBinScreen 的确认按钮），这里沿用同一配对。
 */
// ==================== r266：四区分层的统一构件 ====================
// 之前这一页有 6 种按钮写法、4 套说明字号、2 套卡片容器。这里只留 3 档按钮、
// 1 个 Caption 出口、1 个「ⓘ 详情」承载长文；所有颜色从 LqColor token 取。

@Composable
private fun PrimaryActionButton(
    text: String,
    dark: Boolean,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    // r377（P2 方案 A）：长按 = 深度刷新（全量 PROPFIND）。null = 无长按。
    onLongClick: (() -> Unit)? = null
) {
    val spec = NasActionStyle.spec(NasActionKind.PRIMARY, dark)
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(LqRadius.Tile),
        color = if (enabled) spec.containerColor else spec.containerColor.copy(alpha = 0.38f),
        modifier = modifier
            .fillMaxWidth()
            .height(spec.heightDp.dp)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SecondaryActionButton(
    text: String,
    dark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val spec = NasActionStyle.spec(NasActionKind.SECONDARY, dark)
    OutlinedButton(
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = spec.containerColor,
            contentColor = spec.contentColor
        ),
        // r640（用户报障⑩同族）：边框显式取色——浅色液态玻璃 outlineVariant 是 19% 白，
        // 「按上面的内容执行」边框在白玻璃卡上隐形；spec.borderColor 深浅各自给实值。
        border = spec.borderColor?.let { androidx.compose.foundation.BorderStroke(1.dp, it) },
        shape = RoundedCornerShape(LqRadius.Tile),
        modifier = modifier.fillMaxWidth().height(spec.heightDp.dp)
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

/** 文字动作：唯一蓝，不占固定高度。用于「重新扫描」「重新检测」「详情」这类轻量入口。 */
@Composable
private fun TextAction(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val spec = NasActionStyle.spec(NasActionKind.TEXT, LocalIsDarkTheme.current)
    Text(
        text = text,
        color = spec.contentColor,
        fontSize = LqFont.Caption,
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(8.dp)
    )
}

/** 长说明统一收进这里，默认只占一行「ⓘ 详情」；实测结论原文一个字不删。 */
@Composable
private fun InfoDetail(text: String) {
    var expanded by remember { mutableStateOf(false) }
    // r549：折叠按钮 + 展开后的正文是上下两段，显式包 Column。
    Column(Modifier.fillMaxWidth()) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { expanded = !expanded }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (expanded) "ⓘ 收起详情" else "ⓘ 详情",
            color = LqColor.AccentBlue,
            fontSize = LqFont.Caption
        )
    }
    if (expanded) {
        Text(
            text,
            fontSize = LqFont.Caption,
            lineHeight = 16.sp,
            color = LqColor.secondaryText(),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
        )
    }
    }
}

/** 一句结论 + 可选动作。原来失败是飘在背景上的裸红字，旁边孤零零一个描边按钮。 */
@Composable
private fun StatusBanner(
    message: String,
    error: Boolean,
    cardColor: Color,
    textColor: Color,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    SettingsGroup(cardColor) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (error) Color(0xFFFF3B30) else Color(0xFF34C759))
            )
            Spacer(Modifier.width(10.dp))
            Text(
                message,
                fontSize = LqFont.Body,
                color = if (error) MaterialTheme.colorScheme.error else textColor,
                modifier = Modifier.weight(1f)
            )
            if (actionText != null && onAction != null) TextAction(actionText) { onAction() }
        }
    }
}

/** ① 状态卡：首屏唯一焦点，回答「通没通 / 扫没扫 / 怎么扫」。 */
@Composable
private fun NasStatusCard(
    vm: NasSyncViewModel,
    state: SyncUiState,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean
) {
    SettingsGroup(cardColor) {
        ConnectionStatusRow(vm, textColor, secondaryTextColor)
        Divider(isDarkTheme)
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            Arrangement.spacedBy(2.dp)
        ) {
            vm.cacheSavedAtMillis?.let { millis ->
                val cal = java.util.Calendar.getInstance().apply { timeInMillis = millis }
                val now = java.util.Calendar.getInstance()
                val hm = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(cal.time)
                val sameDay = cal.get(java.util.Calendar.YEAR) == now.get(java.util.Calendar.YEAR) &&
                    cal.get(java.util.Calendar.DAY_OF_YEAR) == now.get(java.util.Calendar.DAY_OF_YEAR)
                val dirs = vm.lastScanDirs?.let { (visited, pruned) ->
                    if (pruned > 0) "（列 $visited 个目录，跳过 $pruned 个未变）" else "（列 $visited 个目录）"
                }.orEmpty()
                val text = if (sameDay) "上次扫描：今天 $hm" else {
                    "上次扫描：" + java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(cal.time)
                } + dirs
                Text(text, fontSize = LqFont.Caption, color = secondaryTextColor)
            }
            if (vm.lastSyncAtMillis > 0L) {
                Text(
                    "上次执行同步：" + formatSyncStamp(vm.lastSyncAtMillis),
                    fontSize = LqFont.Caption,
                    color = secondaryTextColor
                )
            }
            if (vm.cacheSavedAtMillis == null && vm.lastSyncAtMillis <= 0L) {
                Text("还没扫描过", fontSize = LqFont.Caption, color = secondaryTextColor)
            }
        }
        val toastCtx = androidx.compose.ui.platform.LocalContext.current
        PrimaryActionButton(
            text = if (state is SyncUiState.Scanning) state.progressText() else "扫描并预览",
            dark = isDarkTheme,
            enabled = state !is SyncUiState.Scanning,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            // r377（P2 方案 A）：点按 = 差量刷新；长按 = 深度刷新（全量 PROPFIND，Toast 明示）。
            onClick = { vm.scanAndPlan() },
            onLongClick = {
                android.widget.Toast.makeText(toastCtx, "全量扫描中（忽略目录快照）", android.widget.Toast.LENGTH_SHORT).show()
                vm.scanAndPlanDeep()
            }
        )
    }
}

/** ④ 设置区的总开关：未启用时整页只留这一张卡。 */
@Composable
private fun NasEnableCard(
    vm: NasSyncViewModel,
    cardColor: Color,
    textColor: Color,
    isDarkTheme: Boolean
) {
    SettingsGroup(cardColor) {
        SettingsSwitchItem(
            icon = Icons.Outlined.Cloud,
            iconTint = LqColor.AccentBlue,
            title = "启用 NAS 同步",
            textColor = textColor,
            checked = vm.nasEnabled,
            onCheckedChange = { vm.updateNasEnabled(it) }
        )
        Divider(isDarkTheme)
        Caption(
            if (vm.nasEnabled) "已启用：连接设置、「整理范围 → NAS」与图库里的 NAS 清单都会出现。"
            else "关闭后不连接 NAS，也不扫描照片。"
        )
        InfoDetail(
            "关闭时不会连接 NAS，也不会扫描你的照片；「整理范围」里不会出现 NAS，" +
                "图库里也不会有 NAS 清单。打开后才需要填地址和账号。"
        )
    }
}

/** ③ 常用：4 个入口全部是 SettingsItem（图标 + 标题 + 右值 + 箭头），不再有裸文字按钮。 */
@Composable
private fun NasCommonCard(
    vm: NasSyncViewModel,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    onOpenGallery: () -> Unit,
    onOpenHistory: () -> Unit
) {
    SettingsGroup(cardColor) {
        SettingsItem(
            icon = Icons.Outlined.Image,
            iconTint = Color(0xFF34C759),
            title = "在图库中查看",
            value = if (vm.quarantineCount > 0) "隔离区 ${vm.quarantineCount} 项" else "",
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            onClick = onOpenGallery
        )
        Divider(isDarkTheme)
        SettingsItem(
            icon = Icons.Outlined.History,
            iconTint = LqColor.secondaryText(),
            title = "同步历史报告",
            value = if (vm.scanHistory.isNotEmpty()) "${vm.scanHistory.size} 轮" else "",
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            onClick = {
                vm.refreshScanHistory()
                onOpenHistory()
            }
        )
        Divider(isDarkTheme)
        NasDuplicateReportRow(vm, textColor, secondaryTextColor)
        // r614（用户报障⑦）：「抽样检测实况（200 项）」删除——当时为测试 app 加的
        // 内容探针自检入口，用户拍板功能稳定后不再需要。
    }
}

/** ② 本轮结果：把原来散在页面各处的状态分支、弹窗、剪枝清单收在同一区。 */
@Composable
private fun NasResultSection(
    vm: NasSyncViewModel,
    state: SyncUiState,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    onOpenGallery: () -> Unit,
    onRequestTrashConsent: (IntentSender, (Boolean) -> Unit) -> Unit
) {
    if (state is SyncUiState.Idle || state is SyncUiState.Scanning) return@NasResultSection
    var showRelease by remember { mutableStateOf(false) }
    var approvedKeys by remember { mutableStateOf(emptySet<String>()) }

    SettingsSection("本轮结果", textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
        when (state) {
            is SyncUiState.MissingConfiguration ->
                StatusBanner("还没配好 NAS 地址、账号或共享路径。", true, cardColor, textColor)

            is SyncUiState.Failed -> StatusBanner(
                "失败：${state.message}", true, cardColor, textColor, "重新扫描"
            ) { vm.scanAndPlan() }

            is SyncUiState.Planned -> {
                // r614（用户报障④）：把积压传进预览卡，「两端一致」时解释它与「历史积压」的关系。
                PreviewCard(state.preview, cardColor, textColor, secondaryTextColor, onConfirm = { vm.confirmAndExecute() }, backlog = state.backlog)

                state.probe?.firstFailure?.let {
                    SettingsGroup(cardColor) { ProbeCard(state.probe, textColor, secondaryTextColor) }
                }

                val breaker = state.preview.abort
                if (breaker == AbortReason.SCALE_CIRCUIT_BREAKER ||
                    breaker == AbortReason.PHONE_SCALE_CIRCUIT_BREAKER
                ) {
                    SettingsGroup(cardColor) {
                        Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
                            Text(
                                "本轮已被熔断，什么都不会动。",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = textColor
                            )
                            Detail(
                                if (breaker == AbortReason.SCALE_CIRCUIT_BREAKER)
                                    "如果这批消失是你在 NAS 上手动清出来的，可以「只重建基线」承认它（零删除）；" +
                                        "也可以逐项过目，只对确认过的几项执行镜像删除。"
                                else
                                    "手机侧读到的条目比上次少得离谱，先确认相册权限没被收回。" +
                                        "若确实是自己在手机上删的，可以逐项过目后只放行那几项。",
                                secondaryTextColor
                            )
                            if (breaker == AbortReason.SCALE_CIRCUIT_BREAKER) {
                                SecondaryActionButton(
                                    "只重建基线，本轮不删任何东西",
                                    dark = isDarkTheme,
                                    onClick = { vm.rebaseAndCommit() }
                                )
                            }
                            SecondaryActionButton(
                                "逐项过目并放行",
                                dark = isDarkTheme,
                                onClick = { approvedKeys = emptySet(); showRelease = true }
                            )
                        }
                    }
                }

                SettingsSection("历史积压（两侧从未对齐的部分）", textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                    SettingsGroup(cardColor) {
                        BacklogSummary(
                            backlog = state.backlog,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            onOpenGallery = onOpenGallery,
                            vm = vm
                        )
                    }
                }
            }

            is SyncUiState.Executed -> {
                PreviewCard(state.preview, cardColor, textColor, secondaryTextColor, onConfirm = { })
                ResultCard(state, cardColor, textColor, secondaryTextColor, vm, onRequestTrashConsent)
            }

            is SyncUiState.RebaseReported -> SettingsGroup(cardColor) {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(6.dp)) {
                    Text("基线已重建", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = textColor)
                    Detail("手机与 NAS 都没有被改动，本轮零删除。", textColor)
                    Detail(
                        if (state.report.baselineCommitted) "可以重新扫描了。"
                        else "基线未写入（本轮扫描不完整），重新扫描后再点。",
                        if (state.report.baselineCommitted) secondaryTextColor else MaterialTheme.colorScheme.error
                    )
                }
            }

            is SyncUiState.BacklogCleaned -> SettingsGroup(cardColor) {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(6.dp)) {
                    Text("积压清理完成", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = textColor)
                    Detail("已把 ${state.report.nasPathsMoved} 个副本移入隔离区，手机侧未做任何改动。", textColor)
                    Detail("隔离只是搬走，不释放 NAS 空间；要腾空间需在「图库 → 隔离区」里勾选后手动删除。", secondaryTextColor)
                    state.report.nasFailures.forEach { Detail("NAS 失败：$it", MaterialTheme.colorScheme.error) }
                }
            }

            SyncUiState.Idle -> Unit
            is SyncUiState.Scanning -> Unit
    }
    }

    PrunedDirectoriesNote(vm.lastPrunedDirectories, cardColor, textColor, secondaryTextColor)

    if (showRelease) {
        val candidates = vm.releaseCandidates()
        AlertDialog(
            onDismissRequest = { showRelease = false },
            title = { Text("逐项过目并放行", fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        "共 ${candidates.size} 项疑似消失。只勾你确认是自己清理的那些；没勾的一律不动。" +
                            "放行后会按同步方向执行镜像动作，不是只改基线。",
                        fontSize = LqFont.Caption,
                        color = secondaryTextColor
                    )
                    candidates.take(50).forEach { candidate ->
                        val key = candidate.identity.key
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(
                                checked = key in approvedKeys,
                                onCheckedChange = { on ->
                                    approvedKeys = if (on) approvedKeys + key else approvedKeys - key
                                }
                            )
                            Column {
                                Text(key.substringBefore('@'), fontSize = LqFont.Caption, color = textColor)
                                Text(
                                    candidate.reason + " · " + candidate.nasPaths.size + " 个副本",
                                    fontSize = LqFont.Micro,
                                    color = secondaryTextColor
                                )
                            }
                        }
                    }
                    if (candidates.size > 50) {
                        Text(
                            "另有 ${candidates.size - 50} 项未列出；本轮只放行你勾中的项。",
                            fontSize = LqFont.Caption,
                            color = secondaryTextColor
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = approvedKeys.isNotEmpty(),
                    onClick = {
                        vm.confirmRelease(approvedKeys)
                        approvedKeys = emptySet()
                        showRelease = false
                    }
                ) { Text("放行选中 ${approvedKeys.size} 项", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showRelease = false }) { Text("取消") } }
        )
    }
}

/**
 * 次级按钮不继承主题 primary，否则深色模式下会染成金色，跟「扫描并预览」抢视觉权重。
 * 沿用应用次级按钮的配对：深色模式白字、浅色模式黑字（见 BatchCompletionScreen）。
 */
@Composable
private fun neutralButtonColors() = ButtonDefaults.outlinedButtonColors(
    contentColor = LqColor.primaryText(LocalIsDarkTheme.current)
)

/**
 * 设置项下面的说明文字。
 *
 * **不再缩进到标题下面**：缩进 64dp 是为了对齐图标后的标题，但说明是整段话，
 * 跟着缩进右边只剩半行字；其余设置页的说明也是贴着卡片内容左边缘写的（12sp、次级色）。
 */
@Composable
private fun Caption(text: String, error: Boolean = false) {
    Text(
        text = text,
        fontSize = LqFont.Caption,
        lineHeight = 16.sp,
        // r266：唯一 Caption 出口，去掉 0.7 透明度 —— 那档在浅色背景上低于小字 AA 4.5:1。
        color = if (error) MaterialTheme.colorScheme.error else LqColor.secondaryText(),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp)
    )
}

// r606：本地 SectionTitle 已换成 SettingsSection（标题 + 卡片包进同一节点），
// 否则外层 Column 的 spacedBy(12) 会插在标题和卡片之间，和设置页的 7dp 对不上。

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

/**
 * 连接状态行。放在输入框上方：答案（通没通）比问题（填了什么）更该先看到。
 */
@Composable
private fun ConnectionStatusRow(vm: NasSyncViewModel, textColor: Color, secondaryTextColor: Color) {
    val status = vm.connectionStatus
    val dot = when (status) {
        is ConnectionStatus.Ok -> Color(0xFF34C759)
        is ConnectionStatus.Failed -> Color(0xFFFF3B30)
        ConnectionStatus.Checking -> Color(0xFFFF9500)
        ConnectionStatus.Unknown -> LqColor.secondaryText()
    }
    val title = when (status) {
        is ConnectionStatus.Ok -> "已连接"
        is ConnectionStatus.Failed -> "连接失败"
        ConnectionStatus.Checking -> "正在连接…"
        ConnectionStatus.Unknown -> "还没检测过"
    }
    val detail = when (status) {
        is ConnectionStatus.Ok -> "照片备份目录可访问：${status.path}"
        is ConnectionStatus.Failed -> status.reason + (status.hint?.let { "\n$it" } ?: "")
        ConnectionStatus.Checking -> null
        ConnectionStatus.Unknown -> "保存连接设置后会自动检测"
    }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(title, color = textColor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            detail?.let {
                Text(it, color = secondaryTextColor, fontSize = LqFont.Caption, lineHeight = 16.sp)
            }
        }
        if (status != ConnectionStatus.Checking) {
            TextAction("重新检测") { vm.testConnection() }
        }
    }
}

@Composable
private fun ConnectionFields(vm: NasSyncViewModel) {
    var endpoint by remember { mutableStateOf(vm.endpoint) }
    var username by remember { mutableStateOf(vm.username) }
    var password by remember { mutableStateOf(vm.password) }
    var share by remember { mutableStateOf(vm.shareName) }
    var photosPath by remember { mutableStateOf(vm.photosBackupPath) }
    var quarantinePath by remember { mutableStateOf(vm.quarantinePath) }
    // r614（用户报障⑧）：密码显隐开关，默认隐藏（维持原口令遮蔽）。
    var showPassword by remember { mutableStateOf(false) }

    // r614（用户报障⑧）：浅色液态玻璃主题下 colorScheme.outline 是 0x40FFFFFF（25% 透明白），
    // OutlinedTextField 的边框/标签与 OutlinedButton 的描边在浅色卡片上几乎隐形（用户实锤
    // 「输入框、按钮浅色模式看不清」）。这里显式取色，不再依赖 scheme：
    // 深色用透明白、浅色用实灰，聚焦统一 AccentBlue，文字用 LqColor.primaryText。
    val isDark = LocalIsDarkTheme.current
    val fieldBorderColor = if (isDark) Color(0x66FFFFFF) else Color(0xFFC7C7CD)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = LqColor.primaryText(isDark),
        unfocusedTextColor = LqColor.primaryText(isDark),
        focusedBorderColor = LqColor.AccentBlue,
        unfocusedBorderColor = fieldBorderColor,
        focusedLabelColor = LqColor.AccentBlue,
        unfocusedLabelColor = LqColor.secondaryText(),
        cursorColor = LqColor.AccentBlue
    )

    Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(endpoint, { endpoint = it }, label = { Text("WebDAV 地址") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(username, { username = it }, label = { Text("账号") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            password, { password = it },
            label = { Text("密码") },
            singleLine = true,
            // r614：显隐开关——眼睛图标切换口令/明文。
            visualTransformation = if (showPassword) {
                androidx.compose.ui.text.input.VisualTransformation.None
            } else {
                androidx.compose.ui.text.input.PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                        tint = LqColor.secondaryText()
                    )
                }
            },
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(share, { share = it }, label = { Text("共享名，如 sata11-…") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(photosPath, { photosPath = it }, label = { Text("相册备份相对路径") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(quarantinePath, { quarantinePath = it }, label = { Text("隔离区位置（相对共享名）") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
        Detail("请放在相册备份目录之外，否则极空间相册会把这些照片重新索引出来", LqColor.secondaryText())
        OutlinedButton(
            onClick = { vm.saveConnection(endpoint, username, password, share, photosPath, quarantinePath) },
            colors = neutralButtonColors(),
            // r614：按钮描边同输入框取色——浅色液态玻璃下 scheme.outline 是透明白，描边隐形。
            border = androidx.compose.foundation.BorderStroke(1.dp, fieldBorderColor),
            shape = RoundedCornerShape(12.dp)
        ) { Text("保存连接设置", fontWeight = FontWeight.Bold) }
        Detail(
            "只传文件名与大小等元数据到你自己的局域网 NAS；不上传任何照片或视频内容，无遥测。",
            LqColor.secondaryText()
        )
    }
}

@Composable
private fun PreviewCard(
    preview: SyncPreview,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    onConfirm: () -> Unit,
    /** r614（用户报障④）：Planned 态传入积压报告，用于「两端一致」时解释两者口径差异。 */
    backlog: com.liangqing.photos.sync.BacklogReport? = null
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
                // r266：与页面其它次要动作同档（46dp 描边）。执行是危险动作，不抢「扫描并预览」的主按钮权重。
                SecondaryActionButton(
                    text = "按上面的内容执行",
                    dark = LocalIsDarkTheme.current,
                    onClick = onConfirm
                )
            } else if (preview.abort == null) {
                Detail("两端一致，没有需要执行的动作。", secondaryTextColor)
                // r614（用户报障④）：用户实锤「明明 NAS 独有、手机独有都有内容，扫描却说两端一致，
                // 历史积压又显示差异 XXX 项，无法处理」。两个数字不是同一口径：扫描只对比
                // 「相对上次基线的变化」（没有新变化＝两端一致），历史积压是两侧从未对齐的
                // 累计存量——它不随扫描处置，要去四个清单逐项处理。这里一句话讲清楚，别让用户猜。
                val backlogDiff = (backlog?.nasOnly?.size ?: 0) + (backlog?.phoneOnlyCount ?: 0) + (backlog?.sizeMismatch?.size ?: 0)
                if (backlogDiff > 0) {
                    Detail(
                        "注意：下方「历史积压」$backlogDiff 项与本次扫描无关——那是两侧从未对齐的累计存量。" +
                            "扫描只处理相对上次基线的新变化；存量请在图库的 NAS 独有 / 手机独有清单里逐项处置。",
                        secondaryTextColor
                    )
                }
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

private fun formatSyncStamp(millis: Long): String =
    java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(millis))

/** 剪枝只报数字时，用户没法核对「到底哪些目录被当成没变」。收起态只占一行。 */
/**
 * r196 内容探针的抽样自检。
 *
 * 命名规则认不出的那批 NAS 实况，只能靠拉文件尾部确认；但全量是 1.8 万次下载，
 * 所以先抽 200 项量出命中率，再决定要不要开"浏览到哪测到哪"。
 * **只读**：一个字节都不往 NAS 写，也不动任何清单。
 */
/**
 * r252：NAS 内重复文件（只读报告）。同大小 ≥1MB 且 ≥2 份才成组；
 * 展开看每组路径；NAS 红线：本页不删任何 NAS 文件，处理动作在极空间 App 里做。
 */
@Composable
private fun NasDuplicateReportRow(vm: NasSyncViewModel, textColor: Color, secondaryTextColor: Color) {
    // r272：展开状态改由 ViewModel 持有 —— 局部 remember 在异步盘点重组中会被弄丢，
    // C3 验收实测「首次点击只变右值、要点两次才展开」。
    // r266：从裸 TextButton 换成 SettingsItem —— 图标、右值、点击区与同页其它入口一致。
    SettingsItem(
        icon = Icons.Outlined.RuleFolder,
        iconTint = LqColor.AccentBlue,
        title = "NAS 内重复文件",
        value = when {
            vm.nasDupLoading -> "正在盘点…"
            vm.nasDuplicateGroups.isEmpty() -> "只读报告"
            else -> "${vm.nasDuplicateGroups.size} 组"
        },
        textColor = textColor,
        secondaryTextColor = secondaryTextColor,
        showArrow = false,
        onClick = { vm.toggleNasDupExpanded() }
    )
    val detail = NasDuplicateUiPolicy.detailState(
        expanded = vm.nasDupExpanded,
        loading = vm.nasDupLoading,
        groupsEmpty = vm.nasDuplicateGroups.isEmpty()
    )
    if (detail != NasDuplicateUiPolicy.DetailState.Hidden) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
            if (detail == NasDuplicateUiPolicy.DetailState.Loading) {
                Text(
                    text = "正在盘点上次扫描的快照…",
                    fontSize = LqFont.Caption,
                    color = secondaryTextColor
                )
            } else if (vm.nasDuplicateGroups.isEmpty()) {
                Text(
                    text = "上次扫描的快照里没有发现同大小 ≥1 MB 的重复文件。",
                    fontSize = LqFont.Caption,
                    color = secondaryTextColor
                )
            } else {
                Text(
                    text = "${vm.nasDuplicateGroups.size} 组 · " +
                        "可释放 ${StorageStatsManager.formatBytesShort(NasDuplicatePolicy.totalWasted(vm.nasDuplicateGroups))}" +
                        "（留一份，其余为候选）· 上次扫描时点",
                    fontSize = LqFont.Caption,
                    color = secondaryTextColor
                )
                // r614（用户报障⑤）：原来 take(20) + 「其余 N 组略」——用户实锤「重复文件
                // 显示不全」。改成限高滚动列，全部组都能翻到（几百组也只是滚动条变长）。
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    // r638（用户拍板）：每组行尾加「移隔离」——组内留一份（路径序第一），
                    // 其余冗余副本移入 NAS 隔离区（可在隔离区放回）。红线保持：只 MOVE 不删除。
                    vm.nasDuplicateGroups.forEach { group ->
                        Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${group.members.size} 份 × ${StorageStatsManager.formatBytesShort(group.sizeBytes)}" +
                                        " · 可释放 ${StorageStatsManager.formatBytesShort(group.wastedBytes)}",
                                    fontSize = LqFont.Caption,
                                    color = secondaryTextColor,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "移隔离",
                                    fontSize = LqFont.Caption,
                                    fontWeight = FontWeight.Medium,
                                    color = LqColor.AccentBlue,
                                    modifier = Modifier
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { vm.quarantineDuplicateGroup(group) }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            // r638：写明保留哪一份——路径序第一（字节完全相同，留哪份无内容差异）。
                            val keepPath = group.members.map { it.path }.filter { it.isNotBlank() }.minOrNull()
                            Text(
                                text = "保留：$keepPath",
                                fontSize = LqFont.Micro,
                                color = secondaryTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 10.dp)
                            )
                            group.members.forEach { member ->
                                Text(
                                    text = member.path,
                                    fontSize = LqFont.Micro,
                                    color = secondaryTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 10.dp)
                                )
                            }
                        }
                    }
                }
                // r638：组级隔离进度 + 回执行。
                vm.dupQuarantineProgress?.let { (done, total) ->
                    Text(
                        text = "正在移入隔离区 $done / $total …",
                        fontSize = LqFont.Caption,
                        color = LqColor.AccentBlue,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                vm.dupActionMessage?.let { msg ->
                    Text(
                        text = msg,
                        fontSize = LqFont.Caption,
                        color = secondaryTextColor,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Text(
                    text = "「移隔离」只把冗余副本移入隔离区（可在隔离区放回），不删除任何文件；彻底删除请到极空间 App。处理完重新扫描即可更新。",
                    fontSize = LqFont.Micro,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            vm.nasDupLoadedAt?.let {
                Text(
                    text = "盘点于 ${java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(it))}",
                    fontSize = LqFont.Micro,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun PrunedDirectoriesNote(
    paths: List<String>,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color
) {
    if (paths.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    SettingsGroup(cardColor) {
        SettingsItem(
            icon = Icons.Outlined.Folder,
            iconTint = LqColor.secondaryText(),
            title = if (expanded) "收起跳过的目录" else "查看跳过的目录",
            value = "${paths.size} 个",
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            showArrow = false,
            onClick = { expanded = !expanded }
        )
        if (expanded) {
            Column(
                Modifier
                    .heightIn(max = 200.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            ) {
                paths.forEach { path ->
                    Text(
                        path,
                        fontSize = LqFont.Micro,
                        color = secondaryTextColor,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultCard(
    state: SyncUiState.Executed,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    vm: NasSyncViewModel,
    onRequestTrashConsent: (IntentSender, (Boolean) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    SettingsGroup(cardColor) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(6.dp)) {
            Text("执行完成", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = textColor)
            Detail("NAS 隔离 ${state.report.identitiesQuarantinedOnNas} 项（${state.report.nasPathsMoved} 个副本）", textColor)
            Detail("手机移入回收站 ${state.report.phoneEntriesTrashed} 项", textColor)
            if (state.report.phoneAwaitingConsent > 0) {
                // 系统回收站请求只是"生成了一个待确认的弹窗"，不点就什么都没删。
                // 以前这里只报数、不给入口，用户以为已经删完了。入口形态与手机独有清单页保持一致。
                Detail("另有 ${state.report.phoneAwaitingConsent} 项等你在系统弹窗里确认；不确认就还没进回收站。", secondaryTextColor)
                OutlinedButton(
                    onClick = {
                        val sender = vm.pendingConsentRequest()
                        if (sender == null) {
                            Toast.makeText(context, "没有待确认的回收站请求", Toast.LENGTH_SHORT).show()
                            vm.notifyConsentHandled()
                        } else {
                            onRequestTrashConsent(sender) { granted ->
                                vm.notifyConsentHandled()
                                Toast.makeText(
                                    context,
                                    if (granted) "已移入系统最近删除" else "已取消，照片没有进系统最近删除",
                                    Toast.LENGTH_SHORT
                                ).show()
                                if (granted) {
                                    // 系统落库有延迟，等一会儿再重扫，清单才会真的少掉这些项。
                                    scope.launch {
                                        delay(1200)
                                        vm.scanAndPlan()
                                    }
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("去系统确认移入回收站（${state.report.phoneAwaitingConsent} 项）", fontWeight = FontWeight.Bold) }
            }
            if (state.report.heldForBulkGate > 0) Detail("被闸门拦下 ${state.report.heldForBulkGate} 项", secondaryTextColor)
            state.report.nasFailures.forEach { Detail("NAS 失败：$it", MaterialTheme.colorScheme.error) }
            state.report.phoneFailures.forEach { Detail("手机失败：$it", MaterialTheme.colorScheme.error) }
            Detail(
                if (state.report.baselineCommitted) "基线已提交。重新扫描可确认状态。" else "基线未写入（本轮扫描不完整），下轮补做。",
                secondaryTextColor
            )
        }
    }
}
@Composable
private fun BacklogSummary(
    backlog: BacklogReport,
    textColor: Color,
    secondaryTextColor: Color,
    onOpenGallery: () -> Unit,
    vm: NasSyncViewModel
) {
    val total = backlog.nasOnly.size + backlog.phoneOnly.size
    val hasMismatch = backlog.sizeMismatch.isNotEmpty()
    val showEntries = backlog.block == null && (total > 0 || hasMismatch)

    // 外层不再包 16dp：入口行是 SettingsItem，自带 16dp 横向内边距；
    // 再套一层就会变成 32dp，图标和右侧箭头都比同页其它设置行往里缩一截。
    Column {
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
                        color = LqColor.AccentBlue,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { vm.clearIgnoredIdentities() }
                    )
                }
            }

            backlog.block?.let { Detail(blockReason(it), MaterialTheme.colorScheme.error) }

            if (backlog.block == null && !showEntries) {
                Detail("两侧一致，没有需要核对的历史差异。", secondaryTextColor)
            }
        }

        if (showEntries) {
            // 不再往各自的全屏页跳：三份清单都在「图库 → NAS 清单」里，
            // 那里与浏览其它文件夹是同一套宫格/筛选/批量条，用户不用为同一件事学两种操作。
            Divider(LocalIsDarkTheme.current)
            SettingsItem(
                icon = Icons.Outlined.Image,
                iconTint = LqColor.AccentBlue,
                // r270：真机 1200 宽下这行标题原来被挤成 3 行（去图库整／理这些清／单）。
                // 按用户拍板做文案减法、不动 SettingsItem 通用构件。真机 UI dump 实测 title
                // 列宽约 243px（每行约 4 个汉字），5 字的「去图库整理」仍会折 2 行，故收到 4 字。
                title = "整理清单",
                value = "NAS 多 ${backlog.nasOnly.size} · 手机多 ${backlog.phoneOnly.size}" +
                    if (hasMismatch) " · 大小不同 ${backlog.sizeMismatch.size}" else "",
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                onClick = onOpenGallery
            )
        }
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
/** 文件夹列表末尾的留白，让最后一行能滚到手势条上方。 */
private val PICKER_BOTTOM_CLEARANCE = 48.dp

