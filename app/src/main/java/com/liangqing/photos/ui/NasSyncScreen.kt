package com.liangqing.photos.ui

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.RuleFolder
// r614（用户报障⑧）：密码显隐开关的两个图标。
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
// r614（用户报障⑧）：浅色模式下输入框/按钮描边显式取色用。
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tabula.v3.R
import com.tabula.v3.ui.components.LqButton
import com.tabula.v3.ui.components.LqConfirmDialog
import com.tabula.v3.ui.components.LqButtonTone
import com.tabula.v3.ui.components.InfoDetail
import com.tabula.v3.ui.theme.LqFont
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
        // r754：观感统一到 LqTopBar
        com.tabula.v3.ui.components.LqTopBar(
            title = stringResource(R.string.nas_sync_title),
            textColor = textColor,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // r793：宽屏补白。720dp 上原来只有 16dp ⇒ 卡片横跨 688dp（比设置页 640dp 上限宽 48dp），
                // 与设置页/统计页口径不一致；补 wideSideGutter() 后居中、左右对称（实测 24px/24px→96px/97px）。
                .padding(
                    horizontal = com.tabula.v3.ui.components.LqResponsive.contentHorizontal() +
                        com.tabula.v3.ui.components.LqResponsive.wideSideGutter()
                ),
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
                SettingsSection(stringResource(R.string.nas_sync_section_common), textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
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
            SettingsSection(stringResource(R.string.nas_sync_section_settings), textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                NasEnableCard(vm, cardColor, textColor, isDarkTheme)
            }

            if (vm.nasEnabled) {
                // 连接、备份范围、方向开关都属于「一次性配置」，默认收起。
                SettingsGroup(cardColor) {
                    // r642（用户报障）：标题从「同步设置」变「收起同步设置」时行内文字会多折一行
                    // （4 字 → 6 字，把右侧的值挤成两行 → 整行三行）。标题与右值**恒定不变**，
                    // 展开与否由下面区块的出现/消失表达，行高再也不变。
                    SettingsItem(
                        icon = Icons.Outlined.Cloud,
                        iconTint = LqColor.secondaryText(),
                        title = stringResource(R.string.nas_sync_settings_group_title),
                        // r643：右值限宽 42% 后四项会在「方/向」中间折行（难看），这里只留三项，
                        // 整行回到一行；「自动扫描」那一块展开后就在下面，不必挤在摘要里。
                        value = stringResource(R.string.nas_sync_settings_group_value),
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = { showSettings = !showSettings }
                    )
                }

            if (showSettings) {
                SettingsSection(stringResource(R.string.nas_sync_section_connection), textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                    SettingsGroup(cardColor) {
                        ConnectionStatusRow(vm, textColor, secondaryTextColor)
                        Divider(isDarkTheme)
                        ConnectionFields(vm)
                    }
                }

                SettingsSection(stringResource(R.string.nas_sync_section_scope), textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                    SettingsGroup(cardColor) {
                        // 与设置页的其它条目用同一个 SettingsItem：图标底色块、标题、右侧值、箭头都由它决定。
                        // 之前这里手搓了一行，图标尺寸、缩进、右侧文字样式都和别处不一样，整页看着"没对齐"。
                        SettingsItem(
                            icon = Icons.Outlined.Folder,
                            iconTint = LqColor.AccentBlue,
                            title = stringResource(R.string.nas_sync_phone_folders_title),
                            value = if (vm.syncFolders.isEmpty()) stringResource(R.string.nas_sync_phone_folders_all)
                            else stringResource(R.string.nas_sync_phone_folders_selected_count, vm.syncFolders.size),
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            onClick = {
                                vm.loadPhoneFolders()
                                showFolderPicker = true
                            }
                        )
                        Divider(isDarkTheme)
                        Caption(
                            stringResource(R.string.nas_sync_phone_folders_caption)
                        )
                    }
                }

                SettingsSection(stringResource(R.string.nas_sync_section_direction), textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                    SettingsGroup(cardColor) {
                        SettingsSwitchItem(
                            icon = Icons.Outlined.CloudOff,
                            iconTint = Color(0xFFFF9500),
                            title = stringResource(R.string.nas_sync_phone_delete_mirror_title),
                            textColor = textColor,
                            checked = mirrorPhone,
                            onCheckedChange = { vm.updatePolicy(it, mirrorNas, policy.allowBulkMirror) }
                        )
                        Caption(
                            if (mirrorPhone)
                                // r656（用户拍板文案候选 A）：88 字精到 39 字，代价是丢具体路径名与放回入口——
                                // 实际路径与放回动作在「图库 → 隔离区」页里有完整说明，这里不重复。
                                stringResource(R.string.nas_sync_phone_delete_mirror_on)
                            else
                                stringResource(R.string.nas_sync_phone_delete_mirror_off)
                        )

                        Divider(isDarkTheme)

                        SettingsSwitchItem(
                            icon = Icons.Outlined.CloudDone,
                            iconTint = LqColor.AccentBlue,
                            title = stringResource(R.string.nas_sync_nas_delete_mirror_title),
                            textColor = textColor,
                            checked = mirrorNas,
                            onCheckedChange = { vm.updatePolicy(mirrorPhone, it, policy.allowBulkMirror) }
                        )
                        Caption(
                            if (mirrorNas)
                                stringResource(R.string.nas_sync_nas_delete_mirror_on)
                            else
                                stringResource(R.string.nas_sync_nas_delete_mirror_off)
                        )

                        Divider(isDarkTheme)

                        SettingsSwitchItem(
                            icon = Icons.Outlined.RuleFolder,
                            iconTint = Color(0xFFFF3B30),
                            title = stringResource(R.string.nas_sync_bulk_mirror_title),
                            textColor = textColor,
                            checked = policy.allowBulkMirror,
                            onCheckedChange = { vm.updatePolicy(mirrorPhone, mirrorNas, it) }
                        )
                        Caption(stringResource(R.string.nas_sync_bulk_mirror_caption))
                    }
                }

                SettingsSection(stringResource(R.string.nas_sync_section_auto_scan), textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                    SettingsGroup(cardColor) {
                        SettingsItem(
                            icon = Icons.Outlined.Autorenew,
                            iconTint = LqColor.AccentBlue,
                            title = stringResource(R.string.nas_sync_auto_scan_title),
                            value = when (vm.autoScanIntervalMinutes) {
                                0 -> stringResource(R.string.nas_sync_auto_scan_every_time)
                                -1 -> stringResource(R.string.nas_sync_auto_scan_manual_only)
                                else -> stringResource(R.string.nas_sync_auto_scan_interval_value, vm.autoScanIntervalMinutes)
                            },
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            onClick = { showAutoScanSheet = true }
                        )
                        Divider(isDarkTheme)
                        Caption(stringResource(R.string.nas_sync_auto_scan_caption))
                        InfoDetail(
                            stringResource(R.string.nas_sync_auto_scan_detail)
                        )
                    }
                }

                // r200 ⑥：上次执行断点。只提示，用户不点就完全不生效。
                if (vm.offersResume()) {
                    SettingsSection(stringResource(R.string.nas_sync_section_last_execution), textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                        SettingsGroup(cardColor) {
                            SettingsItem(
                                icon = Icons.Outlined.History,
                                iconTint = Color(0xFFFF9500),
                                title = com.liangqing.photos.sync.ExecutionCheckpointPolicy.progressLabel(vm.checkpoint),
                                value = stringResource(R.string.nas_sync_resume),
                                textColor = textColor,
                                secondaryTextColor = secondaryTextColor,
                                onClick = { vm.resumeLastExecution() }
                            )
                            Divider(isDarkTheme)
                            Caption(stringResource(R.string.nas_sync_resume_caption))
                        }
                    }
                }

                // r200 ④/⑤：后台周期扫描与通知。复用设置页同款构件，深浅主题自动跟随。
                SettingsSection(stringResource(R.string.nas_sync_section_background), textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
                    SettingsGroup(cardColor) {
                        SettingsSwitchItem(
                            icon = Icons.Outlined.Autorenew,
                            iconTint = LqColor.AccentBlue,
                            title = stringResource(R.string.nas_sync_background_enable),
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
                            title = stringResource(R.string.nas_sync_period_title),
                            value = com.liangqing.photos.nas.NasSchedulePolicy.periodLabel(vm.schedule.intervalHours),
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            onClick = { showPeriodSheet = true }
                        )
                        Divider(isDarkTheme)
                        SettingsSwitchItem(
                            icon = Icons.Outlined.Cloud,
                            iconTint = Color(0xFF34C759),
                            title = stringResource(R.string.nas_sync_require_charging),
                            textColor = textColor,
                            checked = vm.schedule.requireCharging,
                            onCheckedChange = { vm.updateSchedule(vm.schedule.copy(requireCharging = it)) }
                        )
                        Divider(isDarkTheme)
                        SettingsSwitchItem(
                            icon = Icons.Outlined.Cloud,
                            iconTint = Color(0xFF34C759),
                            title = stringResource(R.string.nas_sync_require_unmetered),
                            textColor = textColor,
                            checked = vm.schedule.requireUnmetered,
                            onCheckedChange = { vm.updateSchedule(vm.schedule.copy(requireUnmetered = it)) }
                        )
                        Divider(isDarkTheme)
                        SettingsItem(
                            icon = Icons.Outlined.History,
                            iconTint = LqColor.secondaryText(),
                            title = stringResource(R.string.nas_sync_window_title),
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
                            title = stringResource(R.string.nas_sync_notify_title),
                            textColor = textColor,
                            checked = vm.schedule.notifyEnabled,
                            onCheckedChange = { notify ->
                                if (notify) requestNotificationPermissionIfNeeded()
                                vm.updateSchedule(vm.schedule.copy(notifyEnabled = notify))
                            }
                        )
                        Divider(isDarkTheme)
                        Caption(stringResource(R.string.nas_sync_background_caption))
                        InfoDetail(
                            stringResource(R.string.nas_sync_background_detail)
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
                        Detail(stringResource(R.string.nas_sync_backup_dir_label), secondaryTextColor)
                        Detail(
                            "/" + vm.shareName.trim('/') + "/" + vm.photosBackupPath.trim('/'),
                            textColor
                        )
                    }
                    // r642（用户报障）：不写死品牌 —— 群晖 / 威联通 / 绿联 / TrueNAS 等都能用；
                    // 也不假设「按月份建目录」：有的 NAS 会建（Camera/2026-07/），有的不会，代码递归扫描、两种都算。
                    InfoDetail(
                        stringResource(R.string.nas_sync_backup_dir_detail, vm.shareName, vm.photosBackupPath)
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
            folders = vm.phoneFolders.toImmutableList(),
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
            title = stringResource(R.string.nas_sync_auto_scan_title),
            onDismiss = { showAutoScanSheet = false },
            containerColor = cardColor,
            textColor = textColor
        ) {
            com.tabula.v3.ui.screens.OptionItem(
                stringResource(R.string.nas_sync_auto_scan_every_time), vm.autoScanIntervalMinutes == 0, LqColor.AccentBlue, textColor
            ) {
                vm.updateAutoScanInterval(0)
                showAutoScanSheet = false
            }
            com.tabula.v3.ui.screens.OptionItem(
                stringResource(R.string.nas_sync_auto_scan_15), vm.autoScanIntervalMinutes == 15, LqColor.AccentBlue, textColor
            ) {
                vm.updateAutoScanInterval(15)
                showAutoScanSheet = false
            }
            com.tabula.v3.ui.screens.OptionItem(
                stringResource(R.string.nas_sync_auto_scan_30), vm.autoScanIntervalMinutes == 30, LqColor.AccentBlue, textColor
            ) {
                vm.updateAutoScanInterval(30)
                showAutoScanSheet = false
            }
            com.tabula.v3.ui.screens.OptionItem(
                stringResource(R.string.nas_sync_auto_scan_manual_only), vm.autoScanIntervalMinutes == -1, LqColor.AccentBlue, textColor
            ) {
                vm.updateAutoScanInterval(-1)
                showAutoScanSheet = false
            }
        }
    }

    // r200 ④ 扫描周期：只给预设值，避免 WorkManager 周期低于 15 分钟下限。
    if (showPeriodSheet) {
        CustomBottomSheet(
            title = stringResource(R.string.nas_sync_period_title),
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
            title = stringResource(R.string.nas_sync_window_title),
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
    // r797：叶子/页内私有签名吃不可变集合，调用点 toImmutableList/Set() 转换，不动 VM 状态类型。
    folders: kotlinx.collections.immutable.ImmutableList<PhoneFolder>,
    loading: Boolean,
    // r797：这一项**保持 Set** —— 弹层内部用它当 draft 的可变初始值（全选/清空/逐项勾选都在改它），
    // 改成 ImmutableSet 会把本地状态与 5 处 draft 赋值一起拖下水，收益不抵改动面。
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
    // r800：这一页是**整页式弹窗**（`Dialog` + `fillMaxSize`），不是 `*Screen.kt`，
    // 所以 r796 那条按 `*Screen.kt` 枚举的宽屏护栏扫不到它 —— 720dp 上文件夹行原来铺满整宽
    // （左缘 16dp / 右缘 16dp）。补白与「已处理记录」弹窗同口径：加在左右内边距上。
    val gutter = com.tabula.v3.ui.components.LqResponsive.wideSideGutter()

    // 用整页而不是 AlertDialog：一是与其余页面同一种外壳（返回箭头 + 居中标题 + 右上确定），
    // 二是弹窗高度受限时列表会被裁掉（实测只看得见五六行，几百个文件夹根本翻不完）。
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .statusBarsPadding()
        ) {
            // r754：观感统一到 LqTopBar；右侧「确定」走 trailing 槽
            com.tabula.v3.ui.components.LqTopBar(
                title = stringResource(R.string.nas_sync_folder_picker_title),
                textColor = textColor,
                onBack = onDismiss,
                trailing = {
                    TextButton(onClick = { onConfirm(draft) }) {
                        Text(stringResource(R.string.nas_sync_confirm), color = LqColor.AccentBlue, fontWeight = FontWeight.Bold)
                    }
                }
            )

            // 分区标题有自己的左缩（`SettingsSpacing.HeaderStart`），套一层带补白的 Box 才能
            // 与下面加过 gutter 的行左缘对齐（r800）。
            Box(Modifier.fillMaxWidth().padding(horizontal = gutter)) {
                SectionHeader(stringResource(R.string.nas_sync_section_scope), textColor)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp + gutter, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (draft.isEmpty()) stringResource(R.string.nas_sync_folder_picker_all, folders.size)
                    else stringResource(R.string.nas_sync_folder_picker_selected, draft.size, folders.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor
                )
                Box(Modifier.weight(1f))
                Text(
                    stringResource(R.string.nas_sync_select_all),
                    color = LqColor.AccentBlue,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { draft = folders.mapTo(HashSet()) { it.relativePath } }
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    stringResource(R.string.nas_sync_clear),
                    color = secondaryTextColor,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { draft = emptySet() }
                )
            }

            when {
                loading -> Text(
                    stringResource(R.string.nas_sync_folders_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(16.dp).padding(horizontal = gutter)
                )
                folders.isEmpty() -> Text(
                    stringResource(R.string.nas_sync_folders_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(16.dp).padding(horizontal = gutter)
                )
                else -> androidx.compose.foundation.lazy.LazyColumn(
                    // 卡片外壳与设置页的 SettingsGroup 一致。
                    // 底部留白是独立的：弹窗窗口里 navigationBarsPadding 实测拿不到手势条高度，
                    // 只靠它的话最后一行会被手势条压住 —— 也就是"名字显示不全"。
                    Modifier
                        .weight(1f)
                        .padding(start = 16.dp + gutter, end = 16.dp + gutter, top = 4.dp, bottom = 12.dp)
                        .navigationBarsPadding()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardColor),
                    contentPadding = PaddingValues(bottom = PICKER_BOTTOM_CLEARANCE)
                ) {
                    itemsIndexed(folders, key = { _, folder -> folder.relativePath }) { index, folder ->
                        val checked = folder.relativePath in draft
                        FolderRow(
                            title = folderName(folder.relativePath),
                            subtitle = if (folder.hasVideo)
                                stringResource(
                                    R.string.nas_sync_folder_subtitle_items_video,
                                    folderParent(folder.relativePath), folder.itemCount
                                )
                            else
                                stringResource(
                                    R.string.nas_sync_folder_subtitle_items,
                                    folderParent(folder.relativePath), folder.itemCount
                                ),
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
                                stringResource(R.string.nas_sync_stale_folders_header, staleKeys.size),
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
                                subtitle = stringResource(R.string.nas_sync_folder_subtitle_stale, folderParent(key)),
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
                contentDescription = stringResource(R.string.nas_sync_checked),
                tint = LqColor.AccentBlue,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** 只取最后一段当标题：整条路径塞一行必然被截断，而人认文件夹靠的就是最后那个名字。 */
private fun folderName(path: String): String = path.trimEnd('/').substringAfterLast('/')

/** 父路径放在说明行里 —— 同名的 Camera 有很多个，得能分清是哪个父目录下的。 */
// task: nassync-widgetguide-service-i18n
@Composable
private fun folderParent(path: String): String {
    val parent = path.trimEnd('/').substringBeforeLast('/', missingDelimiterValue = "")
    return parent.ifEmpty { stringResource(R.string.nss_root_folder) }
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
    // r650：改用全 App 唯一的 LqButton（44dp / 14dp 圆角 / 15sp SemiBold），
    // 颜色仍取 spec，避免 NAS 页自成一套几何。
    if (onLongClick == null) {
        LqButton(
            text = text,
            onClick = onClick,
            tone = LqButtonTone.Primary,
            accentColor = spec.containerColor,
            enabled = enabled,
            fillWidth = true,
            modifier = modifier
        )
    } else {
        // 长按 = 深度刷新（r377），LqButton 没有长按入口 —— 只在需要的那几处保留原实现。
        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            shape = RoundedCornerShape(14.dp),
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
                // r682（用户实锤「扫描并预览蓝底黑字」）：长按分支的 Text 原来没传 color，
                // 吃主题 onSurface（浅色近黑）——蓝底黑字。显式跟 spec.contentColor（白），
                // 字体字号与 LqButton 分支同口径（SemiBold / Callout）。
                Text(
                    text,
                    color = spec.contentColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = LqFont.Callout
                )
            }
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
    // r793（用户拍板「迁到 LqButton」）：这是全 App 最后一个绕过 LqButton 的按钮 ——
    // 同页的 PrimaryActionButton(r650) 与 ScanButton(r679) 早就迁了，只剩它还直接调
    // 原生 OutlinedButton。几何本来就一致（14dp 圆角 / 44dp 高 / SemiBold），
    // 差别只在「描边色要浅色实色」与「文字色跟 spec」—— 两者都通过 override 参数传入，
    // 观感逐像素不变，但以后改按钮几何只改 LqButton 一处。
    LqButton(
        text = text,
        onClick = onClick,
        tone = LqButtonTone.Secondary,
        accentColor = spec.containerColor,
        textColorOverride = spec.contentColor,
        borderColorOverride = spec.borderColor,
        fillWidth = true,
        modifier = modifier
    )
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

// r652：长说明折叠件抽成共享构件（com.tabula.v3.ui.components.InfoDetail）——
// 用户要求「顶部备注折叠，参考其他浏览器做法，反正要统一」。私有实现删除，
// 本页 4 处调用点签名不变（默认 horizontalPadding = 16dp，观感与原来一字不差）。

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
                val hm = com.tabula.v3.ui.util.LqDateFormat.time(millis)
                val sameDay = cal.get(java.util.Calendar.YEAR) == now.get(java.util.Calendar.YEAR) &&
                    cal.get(java.util.Calendar.DAY_OF_YEAR) == now.get(java.util.Calendar.DAY_OF_YEAR)
                val dirs = vm.lastScanDirs?.let { (visited, pruned) ->
                    if (pruned > 0) stringResource(R.string.nas_sync_last_scan_dirs_pruned, visited, pruned)
                    else stringResource(R.string.nas_sync_last_scan_dirs, visited)
                }.orEmpty()
                val text = if (sameDay) stringResource(R.string.nas_sync_last_scan_today, hm) else {
                    stringResource(R.string.nas_sync_last_scan_at, com.tabula.v3.ui.util.LqDateFormat.shortDateTime(millis))
                } + dirs
                Text(text, fontSize = LqFont.Caption, color = secondaryTextColor)
            }
            if (vm.lastSyncAtMillis > 0L) {
                Text(
                    stringResource(R.string.nas_sync_last_sync, formatSyncStamp(vm.lastSyncAtMillis)),
                    fontSize = LqFont.Caption,
                    color = secondaryTextColor
                )
            }
            if (vm.cacheSavedAtMillis == null && vm.lastSyncAtMillis <= 0L) {
                Text(stringResource(R.string.nas_sync_never_scanned), fontSize = LqFont.Caption, color = secondaryTextColor)
            }
        }
        val toastCtx = androidx.compose.ui.platform.LocalContext.current
        PrimaryActionButton(
            text = if (state is SyncUiState.Scanning) state.progressText() else stringResource(R.string.nas_sync_scan_preview),
            dark = isDarkTheme,
            enabled = state !is SyncUiState.Scanning,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            // r377（P2 方案 A）：点按 = 差量刷新；长按 = 深度刷新（全量 PROPFIND，Toast 明示）。
            onClick = { vm.scanAndPlan() },
            onLongClick = {
                android.widget.Toast.makeText(toastCtx, toastCtx.getString(R.string.nss_toast_full_scan), android.widget.Toast.LENGTH_SHORT).show()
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
            title = stringResource(R.string.nas_sync_enable_title),
            textColor = textColor,
            checked = vm.nasEnabled,
            onCheckedChange = { vm.updateNasEnabled(it) }
        )
        Divider(isDarkTheme)
        Caption(
            if (vm.nasEnabled) stringResource(R.string.nas_sync_enable_caption_on)
            else stringResource(R.string.nas_sync_enable_caption_off)
        )
        InfoDetail(
            stringResource(R.string.nas_sync_enable_detail)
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
            title = stringResource(R.string.nas_sync_open_in_gallery),
            value = if (vm.quarantineCount > 0) stringResource(R.string.nas_sync_quarantine_count, vm.quarantineCount) else "",
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            onClick = onOpenGallery
        )
        Divider(isDarkTheme)
        SettingsItem(
            icon = Icons.Outlined.History,
            iconTint = LqColor.secondaryText(),
            title = stringResource(R.string.nas_sync_history_report),
            value = if (vm.scanHistory.isNotEmpty()) stringResource(R.string.nas_sync_rounds_count, vm.scanHistory.size) else "",
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            onClick = {
                vm.refreshScanHistory()
                onOpenHistory()
            }
        )
        Divider(isDarkTheme)
        NasDuplicateReportRow(
            loading = vm.nasDupLoading,
            redundantCount = com.liangqing.photos.deck.NasDuplicateItems.redundantCount(vm.nasDuplicateGroups),
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            onClick = {
                vm.loadNasDuplicates()
                onOpenGallery()
            }
        )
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

    SettingsSection(stringResource(R.string.nas_sync_section_result), textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
        when (state) {
            is SyncUiState.MissingConfiguration ->
                StatusBanner(stringResource(R.string.nas_sync_missing_config), true, cardColor, textColor)

            is SyncUiState.Failed -> StatusBanner(
                stringResource(R.string.nas_sync_failed, state.message), true, cardColor, textColor,
                stringResource(R.string.nas_sync_rescan)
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
                                stringResource(R.string.nas_sync_circuit_breaker_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = textColor
                            )
                            Detail(
                                if (breaker == AbortReason.SCALE_CIRCUIT_BREAKER)
                                    stringResource(R.string.nas_sync_circuit_breaker_nas_detail)
                                else
                                    stringResource(R.string.nas_sync_circuit_breaker_phone_detail),
                                secondaryTextColor
                            )
                            if (breaker == AbortReason.SCALE_CIRCUIT_BREAKER) {
                                SecondaryActionButton(
                                    stringResource(R.string.nas_sync_rebase_only),
                                    dark = isDarkTheme,
                                    onClick = { vm.rebaseAndCommit() }
                                )
                            }
                            SecondaryActionButton(
                                stringResource(R.string.nas_sync_review_release),
                                dark = isDarkTheme,
                                onClick = { approvedKeys = emptySet(); showRelease = true }
                            )
                        }
                    }
                }

                SettingsSection(stringResource(R.string.nas_sync_section_backlog), textColor, topGap = SettingsSpacing.SectionGap - 12.dp) {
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
                    Text(stringResource(R.string.nas_sync_rebase_done_title), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = textColor)
                    Detail(stringResource(R.string.nas_sync_rebase_done_body), textColor)
                    Detail(
                        if (state.report.baselineCommitted) stringResource(R.string.nas_sync_rebase_done_can_rescan)
                        else stringResource(R.string.nas_sync_rebase_not_committed),
                        if (state.report.baselineCommitted) secondaryTextColor else MaterialTheme.colorScheme.error
                    )
                }
            }

            is SyncUiState.BacklogCleaned -> SettingsGroup(cardColor) {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.nas_sync_backlog_cleaned_title), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = textColor)
                    Detail(stringResource(R.string.nss_backlog_cleaned_body, state.report.nasPathsMoved), textColor)
                    Detail(stringResource(R.string.nas_sync_backlog_cleaned_detail), secondaryTextColor)
                    state.report.nasFailures.forEach { Detail(stringResource(R.string.nas_sync_nas_failure, it), MaterialTheme.colorScheme.error) }
                }
            }

            SyncUiState.Idle -> Unit
            is SyncUiState.Scanning -> Unit
    }
    }

    PrunedDirectoriesNote(vm.lastPrunedDirectories.toImmutableList(), cardColor, textColor, secondaryTextColor)

    if (showRelease) {
        val candidates = vm.releaseCandidates()
        LqConfirmDialog(
            title = stringResource(R.string.nas_sync_review_release),
            text = stringResource(R.string.nas_sync_release_dialog_text, candidates.size),
            confirmText = stringResource(R.string.nas_sync_release_confirm, approvedKeys.size),
            cancelText = stringResource(R.string.nas_sync_cancel),
            confirmEnabled = approvedKeys.isNotEmpty(),
            onConfirm = {
                vm.confirmRelease(approvedKeys)
                approvedKeys = emptySet()
                showRelease = false
            },
            onDismiss = { showRelease = false }
        ) {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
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
                                stringResource(R.string.nas_sync_candidate_subtitle, candidate.reason, candidate.nasPaths.size),
                                fontSize = LqFont.Micro,
                                color = secondaryTextColor
                            )
                        }
                    }
                }
                if (candidates.size > 50) {
                    Text(
                        stringResource(R.string.nas_sync_release_more_hidden, candidates.size - 50),
                        fontSize = LqFont.Caption,
                        color = secondaryTextColor
                    )
                }
            }
        }
    }
}

/**
 * 设置项下面的说明文字。
 *
 * **不再缩进到标题下面**：缩进 64dp 是为了对齐图标后的标题，但说明是整段话，
 * 跟着缩进右边只剩半行字；其余设置页的说明也是贴着卡片内容左边缘写的（12sp、次级色）。
 */
@Composable
private fun Caption(text: String, error: Boolean = false) {
    // r644（用户报障：各板块小字备注没有两端对齐）：中文走 TextAlign.Justify 没有效果
    // （Compose 只拉词间空白，中文没空格），改用全 App 唯一的两端对齐构件 ——
    // 它按可用宽度自然断行再均摊字距，每行左右缘都落在 20dp 基准线上；末行不拉伸。
    com.tabula.v3.ui.components.JustifiedNoteText(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = LqFont.Caption,
            lineHeight = 16.sp
        ),
        // r266：唯一 Caption 出口，去掉 0.7 透明度 —— 那档在浅色背景上低于小字 AA 4.5:1。
        color = if (error) MaterialTheme.colorScheme.error else LqColor.secondaryText(),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp)
    )
}

// r606：本地 SectionTitle 已换成 SettingsSection（标题 + 卡片包进同一节点），
// 否则外层 Column 的 spacedBy(12) 会插在标题和卡片之间，和设置页的 7dp 对不上。

/**
 * r645（用户报障「每个板块的小字备注都没有两端对齐」）：这一页的小字说明**统一走
 * `JustifiedNoteText`**（全 App 唯一两端对齐构件）。以前这里只是普通 `Text`，中文字形
 * 天然贴边所以看着差不多，实际每行右缘参差半个字。
 *
 * 单行文字不受影响（末行不拉伸）；只有需要挤进 `Row` 的短计数请直接用 `Text`，
 * 别用这个（它按 `fillMaxWidth` 排版）。
 */
@Composable
private fun Detail(text: String, color: Color, modifier: Modifier = Modifier) {
    com.tabula.v3.ui.components.JustifiedNoteText(
        text = text,
        color = color,
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier
    )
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
        is ConnectionStatus.Ok -> stringResource(R.string.nas_sync_status_connected)
        is ConnectionStatus.Failed -> stringResource(R.string.nas_sync_status_failed)
        ConnectionStatus.Checking -> stringResource(R.string.nas_sync_status_connecting)
        ConnectionStatus.Unknown -> stringResource(R.string.nas_sync_status_unknown)
    }
    val detail = when (status) {
        is ConnectionStatus.Ok -> stringResource(R.string.nas_sync_status_ok_detail, status.path)
        is ConnectionStatus.Failed -> status.reason + (status.hint?.let { "\n$it" } ?: "")
        ConnectionStatus.Checking -> null
        ConnectionStatus.Unknown -> stringResource(R.string.nas_sync_status_unknown_detail)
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
            TextAction(stringResource(R.string.nas_sync_retest)) { vm.testConnection() }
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
        OutlinedTextField(endpoint, { endpoint = it }, label = { Text(stringResource(R.string.nas_sync_field_endpoint)) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(username, { username = it }, label = { Text(stringResource(R.string.nas_sync_field_username)) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            password, { password = it },
            label = { Text(stringResource(R.string.nas_sync_field_password)) },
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
                        contentDescription = if (showPassword) stringResource(R.string.nas_sync_hide_password)
                        else stringResource(R.string.nas_sync_show_password),
                        tint = LqColor.secondaryText()
                    )
                }
            },
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(share, { share = it }, label = { Text(stringResource(R.string.nas_sync_field_share)) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(photosPath, { photosPath = it }, label = { Text(stringResource(R.string.nas_sync_field_photos_path)) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(quarantinePath, { quarantinePath = it }, label = { Text(stringResource(R.string.nas_sync_field_quarantine_path)) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
        Detail(stringResource(R.string.nas_sync_quarantine_path_hint), LqColor.secondaryText())
        // r642（用户报障）：「保存连接设置」以前是 wrap-content、12dp 圆角、自取文字色的
        // OutlinedButton，和同页「按上面的内容执行」、与全 App 的 50dp 实心/描边按钮都不一样。
        // 统一走 SecondaryActionButton（同一档高度 / 圆角 / 字号 / 描边色）。
        SecondaryActionButton(
            text = stringResource(R.string.nas_sync_save_connection),
            dark = isDark,
            onClick = { vm.saveConnection(endpoint, username, password, share, photosPath, quarantinePath) }
        )
        Detail(
            stringResource(R.string.nas_sync_privacy_note),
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
                    stringResource(
                        R.string.nss_preview_copies_warning,
                        preview.nasItemsToQuarantine,
                        preview.nasPathsToMove
                    ),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFFF9500)
                )
            }

            // r645：这三个是**同一行里的三段短计数**，必须留在 Row 里（不能用两端对齐构件——
            // 它按 fillMaxWidth 排版，塞进 Row 会把后两段挤出屏幕）。
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.nas_sync_preview_phone_to_trash, preview.phoneEntriesToTrash), style = MaterialTheme.typography.bodySmall, color = secondaryTextColor)
                Text(stringResource(R.string.nas_sync_preview_nas_to_quarantine, preview.nasItemsToQuarantine), style = MaterialTheme.typography.bodySmall, color = secondaryTextColor)
                Text(stringResource(R.string.nas_sync_preview_file_copies, preview.nasPathsToMove), style = MaterialTheme.typography.bodySmall, color = secondaryTextColor)
            }
            if (preview.videos > 0) Detail(stringResource(R.string.nas_sync_preview_videos, preview.videos), secondaryTextColor)
            if (preview.newlyIndexed > 0) Detail(stringResource(R.string.nas_sync_preview_newly_indexed, preview.newlyIndexed), secondaryTextColor)
            if (preview.movedOnly > 0) Detail(stringResource(R.string.nas_sync_preview_moved_only, preview.movedOnly), secondaryTextColor)
            if (preview.heldForBulkGate > 0) Detail(stringResource(R.string.nas_sync_preview_bulk_gate, preview.heldForBulkGate), MaterialTheme.colorScheme.error)
            // r647：同名同大小但目录对不上的副本被保留在原处 —— 不搬也是动作的一部分，要说出来。
            if (preview.nasCopiesHeldBack > 0) {
                Detail(
                    stringResource(R.string.nas_sync_preview_copies_held_back, preview.nasCopiesHeldBack),
                    secondaryTextColor
                )
            }
            if (preview.unresolved > 0) Detail(stringResource(R.string.nas_sync_preview_unresolved, preview.unresolved), secondaryTextColor)
            preview.scanProblems.forEach { Detail(stringResource(R.string.nas_sync_preview_scan_problem, it), MaterialTheme.colorScheme.error) }

            if (preview.canExecute) {
                // r266：与页面其它次要动作同档（46dp 描边）。执行是危险动作，不抢「扫描并预览」的主按钮权重。
                SecondaryActionButton(
                    text = stringResource(R.string.nas_sync_execute),
                    dark = LocalIsDarkTheme.current,
                    onClick = onConfirm
                )
            } else if (preview.abort == null) {
                Detail(stringResource(R.string.nas_sync_preview_in_sync), secondaryTextColor)
                // r614（用户报障④）：用户实锤「明明 NAS 独有、手机独有都有内容，扫描却说两端一致，
                // 历史积压又显示差异 XXX 项，无法处理」。两个数字不是同一口径：扫描只对比
                // 「相对上次基线的变化」（没有新变化＝两端一致），历史积压是两侧从未对齐的
                // 累计存量——它不随扫描处置，要去四个清单逐项处理。这里一句话讲清楚，别让用户猜。
                val backlogDiff = (backlog?.nasOnly?.size ?: 0) + (backlog?.phoneOnlyCount ?: 0) + (backlog?.sizeMismatch?.size ?: 0)
                if (backlogDiff > 0) {
                    Detail(
                        stringResource(R.string.nas_sync_preview_backlog_note, backlogDiff),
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
            stringResource(R.string.nas_sync_probe_title),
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
            if (probe.failedAtShareRoot) stringResource(R.string.nas_sync_probe_share_root_failed)
            else stringResource(R.string.nas_sync_probe_deeper_failed),
            secondaryTextColor
        )
    }
}

private fun formatSyncStamp(millis: Long): String =
    com.tabula.v3.ui.util.LqDateFormat.shortDateTime(millis)

/** 剪枝只报数字时，用户没法核对「到底哪些目录被当成没变」。收起态只占一行。 */
/**
 * r196 内容探针的抽样自检。
 *
 * 命名规则认不出的那批 NAS 实况，只能靠拉文件尾部确认；但全量是 1.8 万次下载，
 * 所以先抽 200 项量出命中率，再决定要不要开"浏览到哪测到哪"。
 * **只读**：一个字节都不往 NAS 写，也不动任何清单。
 */
/**
 * r642：NAS 内重复文件入口。
 *
 * 以前这里是一个紧凑的展开报告：只有文字，没有缩略图，路径单行截断。用户要求改成
 * 「跳到图库 → NAS 清单，在那里新建一个瓦片，和四份清单共用一套浏览器」。
 * 现在这一行只负责跳转（并显示冗余副本数）；完整清单（缩略图 / 全路径 / 宫格列表 /
 * 多选后移隔离 / 查看器）在 `NasDuplicateCollectionScreen`。
 *
 * 红线不变：全程只 MOVE 进隔离区，不删除任何文件。
 */
@Composable
private fun NasDuplicateReportRow(
    loading: Boolean,
    /** 冗余副本数（每组留一份，只数其余的）—— 与瓦片、清单页同一个口径。 */
    redundantCount: Int,
    textColor: Color,
    secondaryTextColor: Color,
    onClick: () -> Unit
) {
    SettingsItem(
        icon = Icons.Outlined.RuleFolder,
        iconTint = LqColor.AccentBlue,
        title = stringResource(R.string.nas_sync_duplicates_title),
        value = when {
            loading -> stringResource(R.string.nas_sync_duplicates_loading)
            redundantCount == 0 -> stringResource(R.string.nas_sync_open_in_gallery)
            else -> stringResource(R.string.nas_sync_copies_count, redundantCount)
        },
        textColor = textColor,
        secondaryTextColor = secondaryTextColor,
        onClick = onClick
    )
}

@Composable
private fun PrunedDirectoriesNote(
    paths: kotlinx.collections.immutable.ImmutableList<String>,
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
            title = if (expanded) stringResource(R.string.nas_sync_pruned_collapse) else stringResource(R.string.nas_sync_pruned_expand),
            value = stringResource(R.string.nas_sync_count_items, paths.size),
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
            Text(stringResource(R.string.nas_sync_executed_title), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = textColor)
            Detail(stringResource(R.string.nas_sync_executed_nas, state.report.identitiesQuarantinedOnNas, state.report.nasPathsMoved), textColor)
            Detail(stringResource(R.string.nas_sync_executed_phone, state.report.phoneEntriesTrashed), textColor)
            if (state.report.phoneAwaitingConsent > 0) {
                // 系统回收站请求只是"生成了一个待确认的弹窗"，不点就什么都没删。
                // 以前这里只报数、不给入口，用户以为已经删完了。入口形态与手机独有清单页保持一致。
                // r656（用户拍板文案候选 B）：「等你在系统弹窗里确认」→「待系统弹窗确认」。
                Detail(stringResource(R.string.nas_sync_executed_awaiting_consent, state.report.phoneAwaitingConsent), secondaryTextColor)
                // r654（UI 自查）：OutlinedButton → LqButton（r650 规矩收尾；默认描边浅色玻璃隐形）。
                LqButton(
                    text = stringResource(R.string.nas_sync_executed_go_confirm, state.report.phoneAwaitingConsent),
                    onClick = {
                        val sender = vm.pendingConsentRequest()
                        if (sender == null) {
                            Toast.makeText(context, context.getString(R.string.nss_toast_no_pending_trash), Toast.LENGTH_SHORT).show()
                            vm.notifyConsentHandled()
                        } else {
                            onRequestTrashConsent(sender) { granted ->
                                vm.notifyConsentHandled()
                                Toast.makeText(
                                    context,
                                    if (granted) context.getString(R.string.nss_toast_trash_granted)
                                    else context.getString(R.string.nss_toast_trash_canceled),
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
                    tone = LqButtonTone.Secondary,
                    fillWidth = true
                )
            }
            if (state.report.heldForBulkGate > 0) Detail(stringResource(R.string.nas_sync_executed_bulk_gate, state.report.heldForBulkGate), secondaryTextColor)
            state.report.nasFailures.forEach { Detail(stringResource(R.string.nas_sync_nas_failure, it), MaterialTheme.colorScheme.error) }
            state.report.phoneFailures.forEach { Detail(stringResource(R.string.nas_sync_phone_failure, it), MaterialTheme.colorScheme.error) }
            Detail(
                if (state.report.baselineCommitted) stringResource(R.string.nas_sync_executed_baseline_ok)
                else stringResource(R.string.nas_sync_executed_baseline_missing),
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
                Detail(stringResource(R.string.nas_sync_backlog_diff, total), textColor)
                Box(Modifier.weight(1f))
                Detail(stringResource(R.string.nas_sync_backlog_match_rate, percent(backlog.phoneMatchRate)), secondaryTextColor)
            }
            Detail(stringResource(R.string.nas_sync_backlog_totals, backlog.phoneTotal, backlog.nasTotal, backlog.alignedCount), secondaryTextColor)

            // 忽略是单向的，必须留一条反悔入口。
            if (vm.ignoredCount > 0) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Detail(stringResource(R.string.nas_sync_backlog_ignored, vm.ignoredCount), secondaryTextColor)
                    Box(Modifier.weight(1f))
                    Text(
                        stringResource(R.string.nas_sync_restore),
                        color = LqColor.AccentBlue,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { vm.clearIgnoredIdentities() }
                    )
                }
            }

            backlog.block?.let { Detail(blockReason(it), MaterialTheme.colorScheme.error) }

            if (backlog.block == null && !showEntries) {
                Detail(stringResource(R.string.nas_sync_backlog_in_sync), secondaryTextColor)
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
                title = stringResource(R.string.nas_sync_backlog_organize),
                value = if (hasMismatch)
                    stringResource(R.string.nas_sync_backlog_counts_with_mismatch, backlog.nasOnly.size, backlog.phoneOnly.size, backlog.sizeMismatch.size)
                else
                    stringResource(R.string.nas_sync_backlog_counts, backlog.nasOnly.size, backlog.phoneOnly.size),
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                onClick = onOpenGallery
            )
        }

        // r647（用户拍板）：把「首尾抽样」接进对齐判断 —— 同名同大小也可能不是同一张。
        // 只提示，不删不移；数据源是本轮扫描的两侧快照 + 即时抽样。
        // r649（用户报障「对齐抽查的 UI 没有和其他地方对齐」）：原来这里是裸 Row + bodySmall，
        // 左边距 84px（其它行是 210px，差一整块图标位）、字号也比同卡其它行小一号，右侧
        // 「抽查 10 组」还被挤成两行。改成与「整理清单」完全同构的 SettingsItem：
        // 图标底块 + 标题 + 右值 + 箭头，整行可点；说明与回执缩进到标题列（64dp = 32 图标 + 16 间距）。
        if (backlog.block == null && backlog.alignedCount > 0) {
            val audit = vm.alignmentAudit
            Divider(LocalIsDarkTheme.current)
            SettingsItem(
                icon = Icons.Outlined.FactCheck,
                iconTint = LqColor.AccentBlue,
                title = stringResource(R.string.nss_audit_title),
                value = if (audit.running) {
                    stringResource(R.string.nas_sync_audit_running, audit.done, audit.total)
                } else {
                    stringResource(R.string.nas_sync_audit_start, minOf(10, backlog.alignedCount))
                },
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                onClick = { if (!audit.running) vm.auditAlignedContent() }
            )
            Column(
                Modifier.padding(start = 64.dp, end = 16.dp, bottom = 12.dp),
                Arrangement.spacedBy(6.dp)
            ) {
                Detail(
                    stringResource(R.string.nas_sync_audit_detail),
                    secondaryTextColor
                )
                audit.note?.let { line ->
                    Detail(line, if (audit.differs > 0) MaterialTheme.colorScheme.error else secondaryTextColor)
                }
                audit.suspects.take(5).forEach { suspect ->
                    Detail(
                        stringResource(R.string.nas_sync_audit_suspect, suspect.identity.key, suspect.nasCopies, suspect.phoneCopies),
                        MaterialTheme.colorScheme.error
                    )
                }
                if (audit.suspects.size > 5) {
                    Detail(stringResource(R.string.nas_sync_audit_more_suspects, audit.suspects.size - 5), secondaryTextColor)
                }
            }
        }
    }
}

// task: nassync-widgetguide-service-i18n
@Composable
private fun blockReason(block: BacklogBlock): String = when (block) {
    BacklogBlock.SCAN_INCOMPLETE -> stringResource(R.string.nss_block_scan_incomplete)
    BacklogBlock.PHONE_SIDE_EMPTY ->
        stringResource(R.string.nss_block_phone_side_empty)
    BacklogBlock.MATCH_RATE_TOO_LOW ->
        stringResource(R.string.nss_block_match_rate_low)
}
/** 文件夹列表末尾的留白，让最后一行能滚到手势条上方。 */
private val PICKER_BOTTOM_CLEARANCE = 48.dp

