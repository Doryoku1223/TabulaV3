package com.tabula.v3.ui.screens

import androidx.compose.animation.AnimatedVisibility
import com.tabula.v3.ui.util.LqSizeFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.tabula.v3.ui.components.lqScreenBackground
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.components.JustifiedNoteText
import com.tabula.v3.ui.components.glassCardSurface
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.data.model.AlbumStorageInfo
import com.tabula.v3.data.model.ReleasableEstimate
import com.tabula.v3.data.model.StorageScanResult
import com.tabula.v3.data.repository.StorageStatsManager
import com.tabula.v3.ui.components.AlbumCoverThumb
import com.tabula.v3.ui.components.GlassDivider
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.tabula.v3.ui.components.rememberReduceMotion
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.components.LqButton
import com.tabula.v3.ui.components.LqButtonTone
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.theme.LqIconTint
import com.tabula.v3.ui.theme.LqTrendTone

/**
 * 综合统计页面
 *
 * 展示图片存储占用情况和各图集空间大小
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun StatisticsScreen(
    onBack: () -> Unit,
    /**
     * 最大 20 张照片的合计字节，用于渲染「最大 20 张照片」那一行。
     *
     * r610 曾把这两个参数从签名上删掉，理由是"接进来也从未渲染"；真相是链路在
     * [StorageOpportunityCard] 那一层断掉了（没再转给 [OpportunityRowsContent]），
     * 结果这一行在图库之外的所有入口永远不出现。现在整条链路显式透传、且**不给默认值**：
     * 漏传就编译不过，杜绝再靠 0L 静默隐藏。
     */
    topLargeFilesBytes: Long,
    /** 点「查看」→ 大文件浏览页。 */
    onOpenTopLargeFiles: () -> Unit,
    /** r360：回收站待清理字节（来自 MainActivity 的软删记账），用于「约可释放」估算。 */
    recycleBinBytes: Long = 0L,
    onOpenRecycleBin: () -> Unit = {},
    onOpenDuplicates: () -> Unit = {},
    /** r570（夜班拍板 P1-③「整理量」口径）：NAS 隔离区待处置条数。 */
    quarantineCount: Int = 0,
    onOpenQuarantine: () -> Unit = {},
    /** r575：重复照片「一键清理」可释放字节与张数（与查重页同一检测器算出）。 */
    duplicateReleasableBytes: Long = 0L,
    duplicatePlanCount: Int = 0,
    duplicateComputing: Boolean = false,
    /** r651：点相册行 → 直接进图库里的同名相册浏览器（用户要求）。 */
    onOpenAlbum: (String) -> Unit = {}
    // 注：`topLargeFilesBytes` / `onOpenTopLargeFiles` 之所以放在前面且不带默认值，
    // 是为了让「大文件行」的两个数据/回调无法再被漏传而静默退化成 0L / {}。
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()

    // r594：整理账本（累计 / 今天 / 本周 / 本月）。prefs 同步读，进页面一次即可。
    val cleanupStats = remember {
        val store = com.tabula.v3.data.repository.CleanupStatsStore(context)
        store.load() to store.summary()
    }
    val ledgerStats = cleanupStats.first
    val ledgerSummary = cleanupStats.second

    // r868（P3-06）：导出用的按日账本原文 + SAF 保存器。
    // 用 `CreateDocument("text/csv")` 让系统文件选择器接管保存位置，App 不申请存储权限。
    val ledgerDays = remember {
        com.tabula.v3.data.repository.CleanupStatsStore(context).days()
    }
    // r869（P3-03）：最近 7 天序列（含今天）。纯函数生成，缺记录的日子补 0 —— 柱状图不能"跳日"。
    val ledgerTrend = remember(ledgerDays) {
        com.tabula.v3.data.repository.CleanupLedgerTrend.lastDays(ledgerDays, System.currentTimeMillis())
    }
    val exportLedgerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        // 用户取消时 uri 为 null —— 直接忽略，绝不 `!!`。
        if (uri != null) {
            // task: i18n-18 —— 表头随当前界面语言生成（CSV 是文件产物，导出后语言变更不回写）。
            val csv = com.tabula.v3.data.repository.CleanupLedgerCsv.render(ledgerDays, context.resources)
            // 写文件放 IO 线程：400 行虽然很快，但主线程碰 ContentResolver 是 lint 与习惯都不允许的。
            scope.launch {
                // r885（P2-13 真机）：以前这里写完就静默收工，用户只看到选择器关掉，
                // 不知道文件落到哪 —— 而 SAF 的落点是**文件选择器上次用过的目录**
                // （实测 Download/com.mmbox.xbrowser/），第二次导出还会被系统改名为
                // 「… (1).csv」且不提示覆盖。所以回执必须带**实际落点**，不能只说"成功"。
                val location = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        // 旧写法 `openOutputStream(uri)?.use {}`：返回 null 时静默当作成功，同样吞掉失败。
                        val out = context.contentResolver.openOutputStream(uri)
                            ?: error("openOutputStream 返回 null")
                        out.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                        // task: statistics-i18n —— 非 composable 回调，用 getString 取模板，不引入 Context 到辅助函数。
                        safLocationLabel(
                            uri = uri,
                            internalStorageTemplate =
                                context.getString(R.string.statistics_saf_internal_storage_path),
                            sdCardTemplate = context.getString(R.string.statistics_saf_sd_card_path),
                            fallbackLabel =
                                context.getString(R.string.statistics_saf_fallback_location)
                        )
                    }.getOrNull()
                }
                android.widget.Toast.makeText(
                    context,
                    if (location != null) {
                        context.getString(R.string.statistics_export_saved_to, location)
                    } else {
                        context.getString(R.string.statistics_export_failed)
                    },
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }
    
    // 存储统计管理器
    val storageStatsManager = remember { StorageStatsManager.getInstance(context) }
    val scanResult by storageStatsManager.scanResult.collectAsState()
    val isScanning by storageStatsManager.isScanning.collectAsState()

    // r651（用户第二次报障）：进页面就按图库同一条规则重算相册封面 ——
    // 旧缓存里没有 coverImageId 也能立刻出缩略图，不必先点「重新扫描」；
    // 增删照片后下次进来跟着变，和图库瓦片保持一致。
    LaunchedEffect(Unit) { storageStatsManager.refreshAlbumCovers() }
    
    // 扫描进度（原始值）
    var rawScanProgress by remember { mutableFloatStateOf(0f) }
    
    // 平滑的扫描进度动画
    val smoothScanProgress = remember { Animatable(0f) }
    
    // 当原始进度变化时，平滑动画到目标值
    LaunchedEffect(rawScanProgress) {
        if (rawScanProgress > smoothScanProgress.value) {
            // 计算动画时长：进度差越大，动画越长，但有上下限
            val progressDiff = rawScanProgress - smoothScanProgress.value
            val duration = (progressDiff * 800).toInt().coerceIn(150, 500)
            
            smoothScanProgress.animateTo(
                targetValue = rawScanProgress,
                animationSpec = tween(
                    durationMillis = duration,
                    easing = FastOutSlowInEasing
                )
            )
        }
    }
    
    // 扫描开始时重置
    LaunchedEffect(isScanning) {
        if (isScanning) {
            rawScanProgress = 0f
            smoothScanProgress.snapTo(0f)
        }
    }
    
    // 初始化加载上次扫描结果
    LaunchedEffect(Unit) {
        storageStatsManager.initialize()
    }
    
    // 配色
    val backgroundColor = LqColor.background(isDarkTheme)
    val cardColor = com.tabula.v3.ui.components.lqCardColor(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText()
    // r681（用户拍板）：设置家族主按钮统一 AccentBlue（原金 EyeGold，金只留品牌时刻）。
    val accentColor = LqColor.AccentBlue
    val surfaceColor = LqColor.fillOnCard(isDarkTheme)
    
    // 圆环进度动画 - 使用 Animatable 实现更丝滑的效果
    val progressAnimatable = remember { Animatable(0f) }
    
    LaunchedEffect(scanResult.scanTimestamp, scanResult.imageStorageRatio) {
        if (scanResult.scanTimestamp > 0) {
            // 延迟一点启动动画，让界面先渲染
            delay(150)
            // 使用 spring 动画，更加自然流畅
            progressAnimatable.animateTo(
                targetValue = scanResult.imageStorageRatio,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessVeryLow
                )
            )
        }
    }
    
    // 重置动画（重新扫描时）
    LaunchedEffect(isScanning) {
        if (isScanning) {
            progressAnimatable.snapTo(0f)
        }
    }
    
    val animatedProgress = progressAnimatable.value

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(lqScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor))
            .statusBarsPadding()
    ) {
        // ========== 顶部栏（r601：统一 LqTopBar —— 56dp / 左右 12dp / 标题居中） ==========
        // r678（用户）：设置入口叫「综合统计」，页内顶栏还写「存储统计」——两处名字统一。
        LqTopBar(
            title = stringResource(R.string.statistics_title),
            textColor = textColor,
            onBack = {
                HapticFeedback.lightTap(context)
                onBack()
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                // r786：宽屏左右对称补白（内容上限 640dp），窄屏补白为 0、内边距 16。
                .padding(
                    horizontal = com.tabula.v3.ui.components.LqResponsive.contentHorizontal() +
                        com.tabula.v3.ui.components.LqResponsive.wideSideGutter()
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            // r650（用户报障「各个板块的间距没有统一，可释放空间、累计整理、相册占用详情
            // 这几个板块的间距和前面板块的间距有点大」）：根因是**双重叠加** —— 这里已给
            // 20dp，每个 item 里又加了一个 Spacer(SectionGap≈28dp)，实际 48dp。
            // 现在只保留这一层，统一 24dp；item 内的 Spacer 全部删掉。
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // ========== 顶部圆环卡片 ==========
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassCardSurface(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, 20.dp)
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        // 圆环图表
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(200.dp)
                        ) {
                            StorageCircularChart(
                                progress = animatedProgress,
                                isScanning = isScanning,
                                scanProgress = smoothScanProgress.value,
                                size = 200.dp,
                                color = accentColor,
                                trackColor = surfaceColor,
                                isDarkTheme = isDarkTheme
                            )
                            
                            // 中心内容
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                if (isScanning) {
                                    ScanningIndicator(accentColor = accentColor)
                                } else if (scanResult.scanTimestamp > 0) {
                                    Text(
                                        text = "${(animatedProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = LqFont.Hero
                                        ),
                                        color = textColor
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = LqSizeFormat.of(scanResult.totalImageStorage),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = accentColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(R.string.statistics_image_usage_label),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = secondaryTextColor
                                    )
                                } else {
                                    // 首次使用引导
                                    Icon(
                                        imageVector = Icons.Outlined.Storage,
                                        contentDescription = null,
                                        tint = accentColor.copy(alpha = 0.6f),
                                        modifier = Modifier.size(52.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = stringResource(R.string.statistics_empty_title),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = textColor
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.statistics_empty_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = secondaryTextColor,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        // 扫描按钮
                        ScanButton(
                            isScanning = isScanning,
                            hasPreviousScan = scanResult.scanTimestamp > 0,
                            accentColor = accentColor,
                            onClick = {
                                HapticFeedback.mediumTap(context)
                                scope.launch {
                                    storageStatsManager.performScan { progress ->
                                        rawScanProgress = progress
                                    }
                                }
                            }
                        )
                        
                        // 上次扫描时间
                        AnimatedVisibility(
                            visible = scanResult.scanTimestamp > 0 && !isScanning,
                            enter = fadeIn(tween(300)),
                            exit = fadeOut(tween(300))
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = stringResource(
                                        R.string.statistics_last_scan,
                                        formatTimestamp(scanResult.scanTimestamp)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryTextColor.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
            }
            
            // ========== 存储概览卡片 ==========
            if (scanResult.scanTimestamp > 0 && !isScanning) {
                item {
                    StorageOverviewCard(
                        scanResult = scanResult,
                        cardColor = cardColor,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = accentColor,
                        surfaceColor = surfaceColor
                    )
                }
            }
            
            // r360 / §0.4 #7：视频占用 + 约可释放 + 点段直达（不新建页，复用既有统计页）。
            if (scanResult.scanTimestamp > 0 && !isScanning) {
                item {
                    StorageOpportunityCard(
                        videoBytes = scanResult.totalVideoStorage,
                        recycleBinBytes = recycleBinBytes,
                        onOpenRecycleBin = onOpenRecycleBin,
                        onOpenDuplicates = onOpenDuplicates,
                        quarantineCount = quarantineCount,
                        onOpenQuarantine = onOpenQuarantine,
                        duplicateReleasableBytes = duplicateReleasableBytes,
                        duplicatePlanCount = duplicatePlanCount,
                        duplicateComputing = duplicateComputing,
                        topLargeFilesBytes = topLargeFilesBytes,
                        onOpenTopLargeFiles = onOpenTopLargeFiles,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = accentColor
                    )
                }
            }
            
            // r594（用户拍板 B）：累计整理战果 —— 与「可释放空间」互补：
            // 那张卡回答「还剩多少要清」，这张卡回答「已经清掉多少」。
            item {
                CleanupLedgerCard(
                    stats = ledgerStats,
                    summary = ledgerSummary,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    accentColor = accentColor,
                    onExport = {
                        val stamp = java.time.LocalDate.now()
                            .format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
                        exportLedgerLauncher.launch(
                            context.getString(R.string.statistics_export_filename, stamp)
                        )
                    },
                    exportEnabled = ledgerDays.isNotEmpty(),
                    trend = ledgerTrend
                )
            }

            // ========== 图集存储列表（标题与卡片同一个 item） ==========
            if (scanResult.albumStorageList.isNotEmpty() && !isScanning) {
                // r650：分开两个 item 时，LazyColumn 会在标题与卡片之间也插一道 24dp，
                // 与「标题→卡片」应有的 7dp（SectionHeader 自带 bottom）不一致。
                // 包进同一个 item 后，标题只贴着自己那张卡，和设置页 SettingsSection 同构。
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // r601：改用设置页同款 SectionHeader（13sp / 常规 / 0.55）。
                        SectionHeader(
                            title = stringResource(R.string.statistics_album_section_title),
                            textColor = textColor,
                            // task: plurals
                            trailingText = pluralStringResource(
                                R.plurals.statistics_album_section_count,
                                scanResult.albumStorageList.size,
                                scanResult.albumStorageList.size
                            )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassCardSurface(
                                    com.tabula.v3.ui.theme.LocalIsDarkTheme.current,
                                    20.dp
                                )
                        ) {
                            scanResult.albumStorageList.forEachIndexed { index, album ->
                                AlbumStorageRow(
                                    album = album,
                                    totalImageStorage = scanResult.totalImageStorage,
                                    textColor = textColor,
                                    secondaryTextColor = secondaryTextColor,
                                    accentColor = accentColor,
                                    surfaceColor = surfaceColor,
                                    isDarkTheme = isDarkTheme,
                                    index = index,
                                    onOpen = { onOpenAlbum(album.bucketName) }
                                )

                                if (index < scanResult.albumStorageList.size - 1) {
                                    GlassDivider(
                                        isDarkTheme = isDarkTheme,
                                        // 行首缩略图 48dp + 行内 16dp + 与标题间距 12dp
                                        startPadding = 76.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }
            
            // 底部留白
            item {
                Spacer(modifier = Modifier.height(20.dp).navigationBarsPadding())
            }
        }
    }
}

/**
 * 扫描中指示器
 */
@Composable
private fun ScanningIndicator(accentColor: Color) {
    val infiniteTransition = rememberInfiniteTransition(label = "scanning")
    
    // 脉冲缩放动画
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    
    // 透明度动画
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )
    
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.Storage,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier
                .size(40.dp)
                .scale(scale)
                .alpha(alpha)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.statistics_scanning),
            style = MaterialTheme.typography.titleMedium,
            color = accentColor,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * 扫描按钮
 */
@Composable
private fun ScanButton(
    isScanning: Boolean,
    hasPreviousScan: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "button")
    
    // 扫描时的旋转动画 - 更慢更流畅
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )
    
    // r679（用户：「整个设置页面都排查一下，需要统一」）：裸 Material Button（52dp/16dp 圆角/
    // 自定义禁用色）迁 LqButton Primary——44dp/14dp 圆角/强调色实心，旋转图标经 leading 保留。
    LqButton(
        text = when {
            isScanning -> stringResource(R.string.statistics_scan_button_scanning)
            hasPreviousScan -> stringResource(R.string.statistics_scan_button_rescan)
            else -> stringResource(R.string.statistics_scan_button_start)
        },
        onClick = { onClick() },
        enabled = !isScanning,
        tone = LqButtonTone.Primary,
        accentColor = accentColor,
        fillWidth = true,
        leading = {
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = null,
                modifier = Modifier
                    .size(20.dp)
                    .then(if (isScanning) Modifier.rotate(rotation) else Modifier)
            )
        }
    )
}

/**
 * 存储圆环图表
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun StorageCircularChart(
    progress: Float,
    isScanning: Boolean,
    scanProgress: Float,  // 已经是平滑处理后的值
    size: Dp,
    color: Color,
    trackColor: Color,
    isDarkTheme: Boolean
) {
    val strokeWidth = with(androidx.compose.ui.platform.LocalDensity.current) { 14.dp.toPx() }
    
    val infiniteTransition = rememberInfiniteTransition(label = "chart")
    
    // 扫描时的旋转动画 - 缓慢平稳旋转
    val scanRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(5000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanRotation"
    )
    
    // 渐变色 - 更柔和
    val gradientColors = listOf(
        color,
        color.copy(alpha = 0.85f),
        color.copy(alpha = 0.7f)
    )
    
    Canvas(
        modifier = Modifier
            .size(size)
            .then(if (isScanning) Modifier.rotate(scanRotation) else Modifier)
    ) {
        // 背景轨道
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
        
        // 进度弧
        val sweepAngle = if (isScanning) {
            // 扫描时：基础弧度 + 随平滑进度增长
            // 使用更大的基础弧度，让进度条一开始就有明显的视觉反馈
            90f + 270f * scanProgress
        } else {
            360f * progress
        }
        
        if (sweepAngle > 0) {
            drawArc(
                brush = Brush.sweepGradient(gradientColors),
                startAngle = -90f,
                sweepAngle = sweepAngle.coerceAtMost(360f),
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
    }
}


/**
 * r360 / §0.4 #7：可释放空间 + 视频占用 + 点段直达。
 * ⚠️ 可释放是**保守估算**：只含回收站待清理，重复照片未提供可释放字节数据源，
 * 所以只给「去清理」入口、不计入估算，文案必须写清（见 [ReleasableEstimate]）。
 */
@Composable
private fun StorageOpportunityCard(
    videoBytes: Long,
    recycleBinBytes: Long,
    onOpenRecycleBin: () -> Unit,
    onOpenDuplicates: () -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    // task: P1-1 大文件页接线 —— 本卡是链路中间层，必须原样透传，否则下面那行永远不渲染。
    topLargeFilesBytes: Long,
    onOpenTopLargeFiles: () -> Unit,
    quarantineCount: Int = 0,
    onOpenQuarantine: () -> Unit = {},
    duplicateReleasableBytes: Long = 0L,
    duplicatePlanCount: Int = 0,
    duplicateComputing: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassCardSurface(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, 20.dp)
            .padding(16.dp)
    ) {
        // r610：标题行整块抽成 StorageOpportunityHeader —— 本卡只剩四块拼接，
        // 寄存器从 186 降下来（与大数字同基线的 chip / 口径说明都在子函数里）。
        StorageOpportunityHeader(
            recycleBinBytes = recycleBinBytes,
            duplicateReleasableBytes = duplicateReleasableBytes,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            accentColor = accentColor
        )

        Spacer(modifier = Modifier.height(12.dp))

        // r573：四行抽顶层——卡本体只留标题/大数字/口径注，寄存器从 207 降下来。
        OpportunityRowsContent(
            recycleBinBytes = recycleBinBytes,
            quarantineCount = quarantineCount,
            videoBytes = videoBytes,
            onOpenRecycleBin = onOpenRecycleBin,
            onOpenDuplicates = onOpenDuplicates,
            onOpenQuarantine = onOpenQuarantine,
            duplicateReleasableBytes = duplicateReleasableBytes,
            duplicatePlanCount = duplicatePlanCount,
            duplicateComputing = duplicateComputing,
            topLargeFilesBytes = topLargeFilesBytes,
            onOpenTopLargeFiles = onOpenTopLargeFiles,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            accentColor = accentColor
        )

        Spacer(modifier = Modifier.height(8.dp))
        // r604（用户 2026-11-18）：底部口径注要两端对齐。`TextAlign.Justify` 对中文无效
        // （只拉伸词间空格，汉字之间没有空格），所以走 r308 的真·两端对齐组件。
        JustifiedNoteText(
            text = stringResource(R.string.statistics_opportunity_note),
            color = secondaryTextColor,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

/**
 * r610：「可释放空间」卡的标题行 —— 标题 + 估算 chip + 大数字 + 右侧口径说明。
 *
 * 从 [StorageOpportunityCard] 抽出来只因为寄存器：这四条文案 / 四个颜色 / 两个 Long 在同一个
 * 函数里与下方四行明细同时存活，186 就上去了。抽出来后卡本体只剩四块拼接。
 */
@Composable
@Suppress("ModifierMissing", "ComposeModifierMissing") // 只在本文件内被调用，调用方不传 modifier
private fun StorageOpportunityHeader(
    recycleBinBytes: Long,
    duplicateReleasableBytes: Long,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color
) {
    val isDarkTheme = LocalIsDarkTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.statistics_opportunity_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = textColor
                )
                // 估算 chip：与标题同基线、弱底，标明口径。
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        // r975：999dp 没有圆角档位——胶囊半径会被钳到半高，与「半高」写法逐像素相同，
                        // 为此新开一档只有 1 个消费者的「胶囊档」不划算，保留字面量并在此说明。
                        .clip(RoundedCornerShape(999.dp))
                        .background(LqColor.fillStrong(isDarkTheme))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.statistics_opportunity_estimate_chip),
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryTextColor
                    )
                }
            }
            Text(
                text = LqSizeFormat.of(
                    ReleasableEstimate.of(recycleBinBytes, duplicateReleasableBytes)
                ),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = accentColor
            )
        }
        Text(
            text = stringResource(R.string.statistics_opportunity_basis),
            style = MaterialTheme.typography.bodySmall,
            color = secondaryTextColor
        )
    }
}

/**
 * r594（用户拍板 B）：累计整理战果。
 *
 * 与上面「可释放空间」是一对：那张卡回答**还剩多少要清**（待处置余量），
 * 这张卡回答**已经清掉多少**（历史累计）。两个口径不能混着说。
 *
 * 诚实边界（写在卡里，不只写在文档里）：
 * - 「累计」含升级前的老账（那时没有日期，只有总数）；
 * - 今天/本周/本月从本版开始按日统计，**不做反推**；
 * - 回收站还原、彻底删除都不回退累计——它统计「历史上决定清理过多少」。
 */
@Composable
private fun CleanupLedgerCard(
    stats: com.tabula.v3.data.repository.CleanupStatsStore.Stats,
    summary: com.tabula.v3.data.repository.CleanupLedger.Summary,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    /** P3-06（r868）：导出按日账本为 CSV；null 时不渲染入口（用于无账本场景）。 */
    onExport: (() -> Unit)? = null,
    exportEnabled: Boolean = false,
    /** P3-03（r869）：最近 7 天序列（含今天，升序）。空列表时不渲染趋势条。 */
    trend: List<com.tabula.v3.data.repository.CleanupLedgerTrend.Point> = emptyList()
) {
    val isDarkTheme = LocalIsDarkTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassCardSurface(isDarkTheme, 20.dp)
            .padding(16.dp)
    ) {
        // r626：头部行抽顶层降寄存器。
        LedgerHeader(stats, textColor, secondaryTextColor, accentColor)

        Spacer(modifier = Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            LedgerCell(
                stringResource(R.string.statistics_ledger_today),
                summary.todayCount, textColor, secondaryTextColor, Modifier.weight(1f)
            )
            LedgerCell(
                stringResource(R.string.statistics_ledger_week),
                summary.weekCount, textColor, secondaryTextColor, Modifier.weight(1f)
            )
            LedgerCell(
                stringResource(R.string.statistics_ledger_month),
                summary.monthCount, textColor, secondaryTextColor, Modifier.weight(1f)
            )
        }

        // r869（P3-03）：近 7 天趋势。放在三格下面 —— 三格回答"多少"，这里回答"最近是怎样"。
        if (trend.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            LedgerTrendRow(trend, textColor, secondaryTextColor, accentColor)
        }

        Spacer(modifier = Modifier.height(8.dp))
        // r604：同上，两端对齐。
        JustifiedNoteText(
            text = stringResource(R.string.statistics_ledger_note),
            color = secondaryTextColor,
            style = MaterialTheme.typography.bodySmall
        )

        // r868（P3-06）：导出按日账本。空账本置灰 —— 导出只有表头的文件没有意义，
        // 而「按日记录从本版开始」这句已经在上面写过了，这里不重复加提示。
        onExport?.let { export ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TrailingLink(
                    text = stringResource(R.string.statistics_ledger_export_csv),
                    color = if (exportEnabled) accentColor else secondaryTextColor.copy(alpha = 0.5f),
                    onClick = export,
                    enabled = exportEnabled
                )
            }
        }
    }
}

/**
 * r869（P3-03）：近 7 天迷你柱状图。
 *
 * 高度按**当期最大张数**归一化（不是按固定基数）：账本量级从个位数到几百张都有，
 * 固定基数会让新用户看到一排贴地的线。0 张的日子画一条浅色底柱，避免"那天不存在"的错觉。
 */
@Composable
private fun LedgerTrendRow(
    points: List<com.tabula.v3.data.repository.CleanupLedgerTrend.Point>,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color
) {
    val max = points.maxOfOrNull { it.count }?.coerceAtLeast(1L) ?: 1L
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.statistics_trend_range, points.size),
                style = MaterialTheme.typography.labelMedium,
                color = secondaryTextColor
            )
            Text(
                text = stringResource(R.string.statistics_trend_total, points.sumOf { it.count }),
                style = MaterialTheme.typography.labelMedium,
                color = textColor
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            for (point in points) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 最小 4dp：0 张也要有一条可见的底线，读者才知道"这天查过、是 0"。
                    val barHeight = (4 + 32f * (point.count.toFloat() / max)).dp
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(barHeight)
                            // r975：3dp 不并进 LqRadius.Bar（2dp）——柱高 4~36dp，并档会改圆角像素。
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (point.count > 0L) accentColor.copy(alpha = 0.85f)
                                else secondaryTextColor.copy(alpha = 0.18f)
                            )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    // 只标日号（26/25/…）：7 列挤在 320dp 上，写「11-26」会互相压。
                    Text(
                        text = "${point.dayKey % 100}",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryTextColor,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Clip
                    )
                }
            }
        }
    }
}

/** 账本一格：上面标签、下面张数。 */
@Composable
private fun LedgerCell(
    label: String,
    count: Long,
    textColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = secondaryTextColor
        )
        Text(
            text = pluralStringResource(R.plurals.statistics_count_photos, count.toInt(), count),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = textColor
        )
    }
}

/** r573：可释放卡的四个行（回收站/隔离区/重复/视频）——36dp 圆角图标+标题/副标题+操作。 */
@Composable
private fun OpportunityRowsContent(
    recycleBinBytes: Long,
    quarantineCount: Int,
    videoBytes: Long,
    onOpenRecycleBin: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenQuarantine: () -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    // task: P1-1 大文件页接线 —— 刻意不给默认值：整条链路任何一层漏传都会编译失败，
    // 而不是像 r610 那样悄悄按 0L 处理、让「最大 20 张照片」整行消失。
    // 位置遵守 ComposeParameterOrder（无默认值参数排在带默认值参数之前）。
    topLargeFilesBytes: Long,
    onOpenTopLargeFiles: () -> Unit,
    duplicateReleasableBytes: Long = 0L,
    duplicatePlanCount: Int = 0,
    duplicateComputing: Boolean = false
) {
    val isDarkTheme = LocalIsDarkTheme.current
    Column {
        // r650（用户报障「四项图标都是金色的，看不清也不好看」）：每行一个固定色，
        // 与设置页图标底块的取色习惯一致（回收站橙 / 隔离区蓝 / 重复照片紫 / 视频青 / 大图绿）。
        OpportunityRow(
            icon = Icons.Outlined.Delete,
            iconTint = LqIconTint.Orange,
            title = stringResource(R.string.statistics_row_recycle_bin),
            hint = stringResource(
                R.string.statistics_row_recycle_bin_hint,
                LqSizeFormat.of(recycleBinBytes)
            ),
            trailing = {
                TrailingLink(
                    stringResource(R.string.statistics_row_action_recycle_bin),
                    accentColor,
                    onOpenRecycleBin
                )
            },
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        GlassDivider(isDarkTheme = isDarkTheme, startPadding = 0.dp)

        // r570/r571：NAS 隔离区待处置条数——「整理量」口径的第一处余量（见卡底口径注）。
        // 条数 ≤0 时不渲染：NAS 没开（或已清空）的用户看到「0 项」是噪音，与图库行为一致。
        if (quarantineCount > 0) {
            OpportunityRow(
                icon = Icons.Outlined.Archive,
                iconTint = LqColor.AccentBlue,
                title = stringResource(R.string.statistics_row_quarantine),
                hint = stringResource(R.string.statistics_row_quarantine_hint, quarantineCount),
                trailing = {
                    TrailingLink(
                        stringResource(R.string.statistics_row_action_quarantine),
                        accentColor,
                        onOpenQuarantine
                    )
                },
                textColor = textColor,
                secondaryTextColor = secondaryTextColor
            )
            GlassDivider(isDarkTheme = isDarkTheme, startPadding = 0.dp)
        }

        OpportunityRow(
            icon = Icons.Outlined.Collections,
            iconTint = LqIconTint.Indigo,
            title = stringResource(R.string.statistics_row_duplicates),
            hint = when {
                duplicateComputing -> stringResource(R.string.statistics_row_duplicates_computing)
                duplicatePlanCount > 0 -> stringResource(
                    R.string.statistics_row_duplicates_plan,
                    duplicatePlanCount,
                    LqSizeFormat.of(duplicateReleasableBytes)
                )
                else -> stringResource(R.string.statistics_row_duplicates_none)
            },
            trailing = {
                TrailingLink(
                    stringResource(R.string.statistics_row_action_duplicates),
                    accentColor,
                    onOpenDuplicates
                )
            },
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        GlassDivider(isDarkTheme = isDarkTheme, startPadding = 0.dp)

        OpportunityRow(
            icon = Icons.Outlined.Movie,
            iconTint = LqIconTint.VideoBlue,
            title = stringResource(R.string.statistics_row_video),
            hint = stringResource(R.string.statistics_row_video_hint),
            trailing = {
                Text(
                    LqSizeFormat.of(videoBytes),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = textColor
                )
            },
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        GlassDivider(isDarkTheme = isDarkTheme, startPadding = 0.dp)

        // r598：最大 20 张照片——点进浏览页（纯浏览，清理走查重页/相册页）。
        if (topLargeFilesBytes > 0L) {
            OpportunityRow(
                icon = Icons.Outlined.PhotoLibrary,
                iconTint = LqIconTint.GreenAlt,
                title = stringResource(R.string.statistics_row_large_files),
                hint = stringResource(
                    R.string.statistics_row_large_files_hint,
                    LqSizeFormat.of(topLargeFilesBytes)
                ),
                trailing = {
                    TrailingLink(
                        stringResource(R.string.statistics_row_action_view),
                        accentColor,
                        onOpenTopLargeFiles
                    )
                },
                textColor = textColor,
                secondaryTextColor = secondaryTextColor
            )
        }
    }
}

/**
 * r600：行尾链接（去回收站 / 去隔离区 / 去清理 / 查看）——**右端必须与同卡内的数值同一条竖线**。
 *
 * 报障现场（用户 2026-11-18）：「可释放空间、累计整理，右边文字没有整体对齐」。
 * 量了像素：卡片内容右缘 985px（1080 宽 / 2.5x）；「234.4 MB」「约 0 B」「回收站 + 完全相同的副本」
 * 都到 985，但「去回收站 / 去清理」只到 **953** —— 正好差 32px（12.8dp）。
 * 根因是 M3 `TextButton` 的 `TextButtonContentPadding` 左右各 12dp + `defaultMinSize(minWidth = 58dp)`
 * 把文字往里推、再居中；卡片右列于是参差。
 *
 * 所以这里不用 TextButton：裸 `Text` + `clickable`，**右侧不留内边距**（靠卡片自身 16dp 收边），
 * 左侧留 12dp 与标题列拉开距离，上下各 8dp 保证可点高度（行本身还有 8dp 竖向 padding）。
 */
@Composable
private fun TrailingLink(
    text: String,
    color: Color,
    onClick: () -> Unit,
    // r868：默认可用，既有 5 个调用点不受影响；导出链接在空账本时置灰。
    enabled: Boolean = true
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(LqRadius.Inset))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp)
    )
}

@Composable
private fun OpportunityRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    hint: String,
    trailing: @Composable () -> Unit,
    textColor: Color,
    secondaryTextColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(LqRadius.Chip))
                .background(LqColor.fillStrong(LocalIsDarkTheme.current)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = textColor)
            Text(text = hint, style = MaterialTheme.typography.bodySmall, color = secondaryTextColor)
        }
        trailing()
    }
}

/**
 * 存储概览卡片
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun StorageOverviewCard(
    scanResult: StorageScanResult,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    surfaceColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(androidx.compose.foundation.layout.IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StorageInfoItem(
            icon = Icons.Outlined.PhotoLibrary,
            label = stringResource(R.string.statistics_overview_image_total),
            value = LqSizeFormat.of(scanResult.totalImageStorage),
            change = scanResult.totalStorageChange,
            accentColor = accentColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            cardColor = cardColor,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        
        StorageInfoItem(
            icon = Icons.Outlined.Storage,
            label = stringResource(R.string.statistics_overview_device_storage),
            value = LqSizeFormat.of(scanResult.totalPhoneStorage),
            subValue = stringResource(
                R.string.statistics_overview_used,
                LqSizeFormat.of(scanResult.usedPhoneStorage)
            ),
            accentColor = LqColor.AccentBlue,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            cardColor = cardColor,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

/**
 * 存储信息项
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun StorageInfoItem(
    icon: ImageVector,
    label: String,
    value: String,
    change: Long? = null,
    subValue: String? = null,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    cardColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .glassCardSurface(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, 16.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 顶部：图标和标签
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(LqRadius.Chip))
                    .background(accentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryTextColor,
                fontWeight = FontWeight.Medium
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // 底部：数值和变化
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = textColor
            )
            
            Spacer(modifier = Modifier.height(4.dp))
            
            // 变化指示或副标题
            if (change != null && change != 0L) {
                val isIncrease = change > 0
                // r975：涨=红、跌=绿（涨代表占用变多），一对色收在 LqTrendTone。
                val trendColor = if (isIncrease) LqTrendTone.Up else LqTrendTone.Down
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(LqRadius.Badge))
                        .background(trendColor.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = if (isIncrease) 
                            Icons.AutoMirrored.Outlined.TrendingUp 
                        else 
                            Icons.AutoMirrored.Outlined.TrendingDown,
                        contentDescription = null,
                        tint = trendColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${if (isIncrease) "+" else ""}${LqSizeFormat.of(kotlin.math.abs(change))}",
                        style = MaterialTheme.typography.labelMedium,
                        color = trendColor,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else if (subValue != null) {
                Text(
                    text = subValue,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor.copy(alpha = 0.7f)
                )
            } else {
                // 占位，保持高度一致
                Text(
                    text = stringResource(R.string.statistics_overview_no_change),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor.copy(alpha = 0.4f)
                )
            }
        }
    }
}

/**
 * 相册存储行
 */
@Composable
private fun AlbumStorageRow(
    album: AlbumStorageInfo,
    totalImageStorage: Long,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    surfaceColor: Color,
    index: Int,
    onOpen: () -> Unit = {},
    isDarkTheme: Boolean = false
) {
    val ratio = if (totalImageStorage > 0) {
        (album.storageSize.toFloat() / totalImageStorage).coerceIn(0f, 1f)
    } else 0f
    
    // 进度条动画
    val animatedRatio by animateFloatAsState(
        targetValue = ratio,
        animationSpec = if (com.tabula.v3.ui.components.rememberReduceMotion()) {
            androidx.compose.animation.core.snap()
        } else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "progressBar"
    )
    
    // 根据排名设置不同颜色
    val iconColor = when (index) {
        0 -> accentColor
        1 -> LqColor.AccentBlue
        2 -> LqIconTint.GreenAlt
        else -> secondaryTextColor
    }
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // r651：整行可点 → 进图库的同名相册（用户要求「点击统计页里面的相册，
            // 可以直接跳转到图库的对应相册浏览器」）。
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) { onOpen() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 封面（r650 起用真实封面；r661 起直接调图库瓦片同一个 AlbumCoverThumb）。
        // r678（用户）：圆角 20dp 是图库大瓦片的档位，放在 48dp 行缩略图上「切得太圆」；
        // 与图库-其他相册的行缩略图（OtherAlbumsScreen 8dp）对齐——共享件默认值不动，
        // 这里显式传 8dp，图库瓦片不受影响。
        AlbumCoverThumb(
            coverImageId = album.coverImageId,
            isDarkTheme = isDarkTheme,
            cornerRadius = 8.dp,
            modifier = Modifier.size(48.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))
        
        // 名称和进度条
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.bucketName,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            
            Spacer(modifier = Modifier.height(6.dp))
            
            // 进度条（带动画，最小显示宽度）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(LqRadius.Bar))
                    .background(surfaceColor)
            ) {
                // 确保进度条有最小可见宽度（至少 2%）
                val displayRatio = if (animatedRatio > 0f) animatedRatio.coerceAtLeast(0.02f) else 0f
                Box(
                    modifier = Modifier
                        .fillMaxWidth(displayRatio)
                        .height(4.dp)
                        .clip(RoundedCornerShape(LqRadius.Bar))
                        .background(iconColor)
                )
            }
            
            Spacer(modifier = Modifier.height(4.dp))
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = pluralStringResource(R.plurals.statistics_count_photos, album.imageCount, album.imageCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor
                )
                Text(
                    text = " · ${String.format(java.util.Locale.US, "%.1f", ratio * 100)}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor.copy(alpha = 0.6f)
                )
            }
        }
        
        Spacer(modifier = Modifier.width(12.dp))
        
        // 大小和变化
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = LqSizeFormat.of(album.storageSize),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = textColor
                )
            }
            
            // 变化量
            if (album.hasChange) {
                val change = album.storageChange!!
                val isIncrease = change > 0
                val absChange = kotlin.math.abs(change)
                val trendColor = if (isIncrease) LqTrendTone.Up else LqTrendTone.Down
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(LqRadius.Thumbnail))
                        .background(trendColor.copy(alpha = 0.12f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = if (isIncrease) 
                            Icons.AutoMirrored.Outlined.TrendingUp 
                        else 
                            Icons.AutoMirrored.Outlined.TrendingDown,
                        contentDescription = null,
                        tint = trendColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "${if (isIncrease) "+" else "-"}${LqSizeFormat.of(absChange)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = trendColor
                    )
                }
            }
        }

        // r651：右侧箭头，明确「这一行点得进去」。
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = secondaryTextColor.copy(alpha = 0.55f),
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * 格式化时间戳
 *
 * task: statistics-i18n —— 相对时间文案走资源，故本函数改为 @Composable（私有、仅一处调用）。
 */
@Composable
private fun formatTimestamp(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp

    return when {
        diff < 60 * 1000 -> stringResource(R.string.statistics_time_just_now)
        diff < 60 * 60 * 1000 ->
            stringResource(R.string.statistics_time_minutes_ago, diff / (60 * 1000))
        diff < 24 * 60 * 60 * 1000 ->
            stringResource(R.string.statistics_time_hours_ago, diff / (60 * 60 * 1000))
        diff < 7 * 24 * 60 * 60 * 1000 ->
            stringResource(R.string.statistics_time_days_ago, diff / (24 * 60 * 60 * 1000))
        else -> {
            // 带年份：同一条"删掉的旧照"可能是几年前拍的，只写月日分不清是哪一年
            com.tabula.v3.ui.util.LqDateFormat.dateTime(timestamp)
        }
    }
}

/**
 * r626：「累计整理」卡头部行（标题 + 大数字 + 约占用）从 [CleanupLedgerCard] 抽出降寄存器。
 */
@Composable
private fun LedgerHeader(
    stats: com.tabula.v3.data.repository.CleanupStatsStore.Stats,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column {
            Text(
                text = stringResource(R.string.statistics_ledger_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = textColor
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "${stats.count}",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = accentColor
                )
                Text(
                    text = stringResource(R.string.statistics_ledger_count_suffix),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(bottom = 3.dp, start = 2.dp)
                )
            }
        }
        Text(
            text = stringResource(R.string.statistics_ledger_approx_size, LqSizeFormat.of(stats.bytes)),
            style = MaterialTheme.typography.bodySmall,
            color = secondaryTextColor
        )
    }
}

/**
 * r885（P2-13）：把 SAF 回调里的 content URI 翻成用户看得懂的落点。
 *
 * external storage provider（Downloads / 内部存储 / SD 卡都走它）给的 docId 形如
 * `primary:Download/com.mmbox.xbrowser/两清-清理记录-20261126.csv` 或 `1A2B-3C4D:DCIM/x.csv`，
 * 前面的卷号正是「内部存储 / SD 卡」之分，直接翻成人话。
 * 图片库这类 provider 只给 `msf:123`，翻不出目录 —— 退回文件名，保证回执永远有内容，
 * 也正好把系统自动改名的「… (1).csv」如实报给用户（否则他以为覆盖了）。
 *
 * task: statistics-i18n —— 三处可见文案由调用点在非 composable 回调里用 getString 取好再传入，
 * 本函数不碰 Context。
 */
private fun safLocationLabel(
    uri: android.net.Uri,
    internalStorageTemplate: String,
    sdCardTemplate: String,
    fallbackLabel: String
): String {
    val docId = runCatching {
        android.provider.DocumentsContract.getDocumentId(uri)
    }.getOrNull().orEmpty()
    when {
        docId.startsWith("raw:") -> return docId.removePrefix("raw:")
        docId.startsWith("primary:") ->
            return internalStorageTemplate.format(docId.removePrefix("primary:"))
        // SD 卡卷号固定是 "XXXX-XXXX:" 前缀（4-4 十六进制）。
        docId.length > 5 && docId[4] == '-' && docId.contains(':') ->
            return sdCardTemplate.format(docId.substringAfter(':'))
    }
    val tail = uri.lastPathSegment?.substringAfter(':')?.substringAfterLast('/')
    return if (!tail.isNullOrBlank()) tail else fallbackLabel
}
