package com.tabula.v3.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Canvas
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.CalendarRangePolicy
import com.tabula.v3.data.model.CleanupScope
import com.tabula.v3.data.model.CleanupScopeFilter
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.model.MediaClassification
import com.tabula.v3.data.model.MediaFilter
import com.tabula.v3.data.model.TimePreset
import com.tabula.v3.data.model.TimePeriod
import com.tabula.v3.data.repository.AlbumCleanupEngine
import com.tabula.v3.data.repository.AlbumCleanupInfo
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 清理模式枚举
 */
enum class CleanupMode {
    GLOBAL, // 全局整理
    ALBUM,  // 图集专清
    MONTH,  // 月份专清
    /** NAS 四个清单：与本机整理同一套牌堆交互，上滑语义按来源分派。 */
    NAS
}

/**
 * 月份信息数据类
 */
data class MonthInfo(
    val year: Int,
    val month: Int,  // 1-12
    val imageCount: Int,
    val coverImageId: Long?,
    val images: List<ImageFile>
) {
    val id: String get() = "$year-$month"
    
    /** 用于清理引擎的虚拟 Album ID（以 month_ 前缀区分） */
    val cleanupAlbumId: String get() = "month_${year}_${month}"
    
    val displayName: String get() {
        // 一律带年份：只写「10月」时，跨年的同一段月份在列表里长得一模一样，
        // 而这里每一行都会被执行成"清掉这一整个月"，认错代价太大。
        return "${year}年${month}月"
    }
    
    /**
     * 创建用于清理引擎的虚拟 Album 对象
     */
    fun toVirtualAlbum(): Album {
        return Album(
            id = cleanupAlbumId,
            name = displayName,
            coverImageId = coverImageId,
            imageCount = imageCount
        )
    }
}

fun buildMonthInfos(allImages: List<ImageFile>): List<MonthInfo> {
    if (allImages.isEmpty()) return emptyList()

    val calendar = Calendar.getInstance()
    return allImages.groupBy { image ->
        calendar.timeInMillis = image.dateModified
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1  // Calendar.MONTH 是 0-11
        "$year-$month"
    }.map { (key, images) ->
        val parts = key.split("-")
        val year = parts[0].toInt()
        val month = parts[1].toInt()
        // 按时间倒序排列图片，取最新的作为封面
        val sortedImages = images.sortedByDescending { it.dateModified }
        MonthInfo(
            year = year,
            month = month,
            imageCount = images.size,
            coverImageId = sortedImages.firstOrNull()?.id,
            images = sortedImages
        )
    }.sortedWith(compareByDescending<MonthInfo> { it.year }.thenByDescending { it.month })
}

/**
 * 整理范围的两段筛选（时间 / 类型）。
 *
 * 刻意**没有**参考图里的"相册"段 —— 这个面板的主体本来就是相册/月份列表，
 * 再放一排相册 chip 等于把同一个选择摆两处，还会互相打架。相册的选择继续由列表承担。
 *
 * 语言沿用上面的分段控件：圆角 10dp、未选 #F2F2F7 / 暗色 #2C2C2E、选中用 accent 淡底 + accent 字。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CleanupScopeSection(
    scope: CleanupScope,
    onScopeChange: (CleanupScope) -> Unit,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    context: android.content.Context,
    scanState: com.tabula.v3.data.media.FeatureScanUiState = com.tabula.v3.data.media.FeatureScanUiState(),
    onScan: () -> Unit = {},
    videosBlocked: Boolean = false,
    /** NAS 段：这颗按钮该扫 NAS，不是本机深扫（用户 2026-11-05 拍板方案 A）。 */
    nasMode: Boolean = false,
    onScanNas: (() -> Unit)? = null,
    nasScanning: Boolean = false,
    /** r204：rangeLabel 是已生效日期范围写在 chip 上的文案（入口已并入月份 Tab 的月历卡）。 */
    rangeLabel: String? = null,
    /** r222 第 2 轮：月份 Tab 下钻本身就是时间选择——隐藏时间 chip 行（省固定区高度）。 */
    skipTimeRow: Boolean = false,
    /**
     * r226：类型行也收进折叠条（用户 2026-11-06 报「固定内容太多，类型也可以折叠」）。
     * 折叠条外观与「时间快筛」那条完全一致，不另造一种控件。
     */
    foldTypeRow: Boolean = false
) {
    val chipBackground = if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
    var typeRowOpen by remember { mutableStateOf(false) }

    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
        if (!skipTimeRow) {
        Text(
            text = "时间",
            color = secondaryTextColor,
            fontSize = LqFont.Caption,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // r204：「选日期」入口并入月份 Tab 的月历卡，时间行不再放 chip。
            // 范围生效时这里显示一枚可点的激活 chip（点一下清除回「全部」），
            // 让图集 / NAS 段也能看到并取消当前范围。
            TimePreset.entries.forEach { preset ->
                if (preset == TimePreset.RANGE) return@forEach
                ScopeChip(
                    label = CleanupScopeFilter.labelOf(preset),
                    selected = scope.time == preset,
                    chipBackground = chipBackground,
                    accentColor = accentColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        onScopeChange(scope.copy(time = preset))
                    }
                )
            }
            if (scope.time == TimePreset.RANGE && rangeLabel != null) {
                ScopeChip(
                    label = "$rangeLabel ✕",
                    selected = true,
                    chipBackground = chipBackground,
                    accentColor = accentColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        onScopeChange(
                            scope.copy(
                                time = TimePreset.ALL,
                                rangeStartMillis = 0L,
                                rangeEndMillis = 0L
                            )
                        )
                    }
                )
            }
        }
        }

        // 类型 chip 本体只写一份：折叠条与否共用，避免两处各维护一遍选项。
        val typeChips: @Composable () -> Unit = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TYPE_FILTERS.forEach { filter ->
                    // r201：实况 / 屏幕录制不再置灰。开 App 已自动在后台扫全库，
                    // 没出结论的那 1–2 秒用「扫描中 42%」如实说明，点选先记下范围，
                    // 扫完由 scanVersion 触发重算、自动回填结果（三态仍是"不知道 ≠ 不是"）。
                    val needsScan = !filter.isCheap && !scanState.hasData
                    ScopeChip(
                        label = MediaClassification.labelOf(filter),
                        selected = scope.filter == filter,
                        hint = if (needsScan) {
                            if (scanState.isScanning) {
                                "扫描中 ${(scanState.progress * 100).toInt().coerceIn(0, 100)}%"
                            } else {
                                "待全库扫描"
                            }
                        } else null,
                        chipBackground = chipBackground,
                        accentColor = accentColor,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            onScopeChange(scope.copy(filter = filter))
                            // 点了就排队：万一自动扫描被跳过（或刚扫完缓存被清空），当场补一次。
                            if (needsScan && !scanState.isScanning && !nasMode) onScan()
                        }
                    )
                }
            }
        }

        if (foldTypeRow) {
            // 折叠条与「时间快筛」那条同一外观（圆角 10dp、同一 chipBackground、同一字号）。
            // 收起时把当前选中的类型写在条上，收起来也看得见范围是什么。
            val pickedType = if (scope.filter == MediaFilter.ALL) null
            else MediaClassification.labelOf(scope.filter)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(chipBackground)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { typeRowOpen = !typeRowOpen }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        typeRowOpen -> "收起类型 ▲"
                        pickedType != null -> "筛选 ⚙ 类型：$pickedType ▼"
                        else -> "筛选 ⚙ 类型（照片 / 视频 / GIF / RAW / 截图 / 全景 / 实况 / 录屏） ▼"
                    },
                    color = secondaryTextColor,
                    fontSize = LqFont.Caption,
                    modifier = Modifier.weight(1f)
                )
            }
            if (typeRowOpen) {
                Box(Modifier.padding(top = 8.dp)) { typeChips() }
            }
        } else {
            Text(
                text = "类型",
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)
            )
            typeChips()
        }

        if (videosBlocked) {
            // 「视频」筛不出东西有两种原因：库里确实没有，或者压根没给视频权限。
            // 后者从界面上完全看不出来（MediaStore 只是安静地返回 0 行），必须写明。
            Text(
                text = "系统没有授予「照片和视频」里的视频权限，所以「视频」筛不出内容。" +
                    "到「设置 → 应用 → 两清 → 权限」里允许视频，回到本页会自动重查。",
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        // NAS 段：这一段该扫的是 NAS。以前这里显示的是本机深扫那颗按钮（判实况/屏幕录制用），
        // 点下去动的是手机 MediaStore —— 用户 2026-11-05 报「应该改为扫描 NAS」，拍板方案 A。
        if (nasMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // 「（只读，不动任何文件）」单独一行：用户报它挤在按钮旁边看不清（2026-11-06）。
                // 两行同字号，只是断行，不做二级字号 —— 一条说明里出现两种字号更像装饰。
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (nasScanning) "正在扫描 NAS…"
                        else "扫描 NAS 与手机的对账差异",
                        color = secondaryTextColor,
                        fontSize = LqFont.Caption
                    )
                    if (!nasScanning) {
                        Text(
                            text = "（只读，不动任何文件）",
                            color = secondaryTextColor,
                            fontSize = LqFont.Caption
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(9.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = onScanNas != null && !nasScanning
                        ) {
                            HapticFeedback.lightTap(context)
                            onScanNas?.invoke()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (nasScanning) "扫描中…" else "扫描 NAS",
                        color = accentColor,
                        fontSize = LqFont.Caption,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else if (scanState.isScanning) {
            val percent = (scanState.progress * 100).toInt().coerceIn(0, 100)
            Text(
                text = "正在扫描 ${scanState.done} / ${scanState.total}（$percent%）",
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                modifier = Modifier.padding(top = 14.dp)
            )
            androidx.compose.material3.LinearProgressIndicator(
                progress = { scanState.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                color = accentColor
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = scanState.note ?: if (scanState.hasData) {
                        "已扫 ${scanState.scannedItems} 项，命中 ${scanState.hits} 项"
                    } else {
                        "「实况」「屏幕录制」由 App 后台自动全库扫描；没出结论也能先选，扫完自动回填"
                    },
                    color = secondaryTextColor,
                    fontSize = LqFont.Caption,
                    modifier = Modifier.weight(1f)
                )
                // 扫描按钮与筛选 chip 同一外观（圆角描边），不再是一行裸文字
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(9.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            HapticFeedback.lightTap(context)
                            onScan()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (scanState.hasData) "重新扫描" else "扫描全库",
                        color = accentColor,
                        fontSize = LqFont.Caption,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

/** 只有这两类需要扫；其余一次查询就能定完。 */
private val TYPE_FILTERS = listOf(
    MediaFilter.ALL,
    MediaFilter.PHOTO,
    MediaFilter.VIDEO,
    MediaFilter.GIF,
    MediaFilter.RAW,
    MediaFilter.SCREENSHOT,
    MediaFilter.PANORAMA,
    MediaFilter.LIVE,
    MediaFilter.SCREEN_RECORDING
)

@Composable
private fun ScopeChip(
    label: String,
    selected: Boolean,
    chipBackground: Color,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    hint: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    selected -> accentColor.copy(alpha = 0.14f)
                    else -> chipBackground
                }
            )
            .then(
                if (selected) Modifier.border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                else Modifier
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = LqFont.Caption,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) accentColor else textColor
        )
        if (hint != null) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = hint, fontSize = LqFont.Micro, color = secondaryTextColor.copy(alpha = 0.7f))
        }
    }
}

/**
 * 「整理范围」页：选择要从哪些图集 / 月份开始整理，以及时间与类型范围。
 *
 * 它曾经是自下而上的 ModalBottomSheet，现在是整屏一页（进出动画由 DeckScreen 统一做成从右往左）。
 * 提供：
 * - 模式切换（全局整理 / 图集 / 月份）
 * - 时间与类型范围
 * - 图集（可多选，合并成一批）或月份列表
 * - 已完成的图集会显示勾选标记，单选时会弹窗确认重新整理
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumCleanupScopePage(
    albums: List<Album>,
    albumCleanupInfos: List<AlbumCleanupInfo>,
    /** 已勾选的图集。可以多选 —— 整理一批图集没必要一次一个来回。 */
    selectedAlbumIds: Set<String>,
    analyzingAlbumId: String?,
    analysisProgress: Float,
    onToggleAlbum: (Album) -> Unit,
    onSwitchToGlobal: () -> Unit,
    onDismiss: () -> Unit,
    onStartCleanup: () -> Unit,
    onResetAndStartCleanup: ((Album) -> Unit)? = null,  // 重置并重新开始清理（用于已完成的图集）
    // 月份专清相关参数
    allImages: List<ImageFile> = emptyList(),
    // r222 第 2 轮：月份 Tab 改三级下钻，旧「月份列表多选」参数族退役；
    // 选择落在 scope.periods（多段并集），开始整理走 onStartPeriodsCleanup（虚拟图集通路）。
    onStartPeriodsCleanup: (() -> Unit)? = null,
    // 整理范围（时间 / 类型）。相册段由下面的列表本身承担，不重复放。
    scope: CleanupScope = CleanupScope(),
    onScopeChange: (CleanupScope) -> Unit = {},
    /** 时钟从外面传进来，"今天/往年今日"才能被单测和预览稳定地复现。 */
    nowMillis: Long = System.currentTimeMillis(),
    /** 深扫缓存：实况/屏幕录制两项只能靠它，没扫过时接口返回 null（= 不知道）。 */
    featureLookup: com.tabula.v3.data.model.MediaFeatureLookup = com.tabula.v3.data.model.MediaFeatureLookup.NONE,
    featureScan: com.tabula.v3.data.media.FeatureScanUiState = com.tabula.v3.data.media.FeatureScanUiState(),
    onScanFeatures: () -> Unit = {},
    /** 「视频」筛不出东西是因为没授权，而不是因为库里没有。 */
    videosBlockedByPermission: Boolean = false,
    /** NAS 四个清单的条数摘要；为空表示还没有可用的扫描结论。 */
    nasBacklogCounts: NasBacklogCounts? = null,
    /** NAS 侧封面加载（路径→URL / Basic 头）。null 时 NAS 封面退回图标。 */
    nasUrlFor: ((String) -> String)? = null,
    nasAuthHeader: (() -> String)? = null,
    /** 勾选了哪几类 NAS 清单。空 = 还没选，此时不给"开始整理"。 */
    selectedNasKinds: Set<com.liangqing.photos.deck.DeckListKind> = emptySet(),
    onToggleNasKind: (com.liangqing.photos.deck.DeckListKind) -> Unit = {},
    /** 从 NAS 清单开始整理（进入牌堆，先手机后 NAS 的加载顺序由牌堆自己处理）。 */
    onStartNasCleanup: (() -> Unit)? = null,
    /** NAS 段的「扫描 NAS」：调 scanAndPlan（PROPFIND + 手机快照对账），只读、不执行。 */
    onScanNas: (() -> Unit)? = null,
    nasScanning: Boolean = false
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val context = LocalContext.current
    
    val containerColor = if (isDarkTheme) Color(0xFF1C1C1E) else Color.White
    val textColor = if (isDarkTheme) Color.White else TabulaColors.CatBlack
    val secondaryTextColor = if (isDarkTheme) Color(0xFF8E8E93) else Color(0xFF8E8E93)
    val accentColor = Color(0xFF007AFF)

    // r222：月份 Tab 选择的时间段持久化（重开 App 恢复；点「全部/清除」清空）。
    val calendarPrefs = com.tabula.v3.data.preferences.rememberAppPreferences()

    // 清理模式状态
    var cleanupMode by remember { mutableStateOf(CleanupMode.ALBUM) }

    // 开着 NAS 段时用户选了它，随后在设置里关掉总开关：退回图集段，
    // 否则会停在一个没有入口可点的分段上。
    LaunchedEffect(nasBacklogCounts) {
        if (nasBacklogCounts == null && cleanupMode == CleanupMode.NAS) {
            cleanupMode = CleanupMode.ALBUM
        }
    }

    // 确认弹窗状态（用于已完成图集的重新整理提醒；月份弹窗随旧列表在 r222 退役）
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var pendingResetAlbum by remember { mutableStateOf<Album?>(null) }
    
    // 获取清理引擎实例（用于获取月份的清理信息）
    val albumCleanupEngine = remember { AlbumCleanupEngine.getInstance(context) }
    
    // 预先构建 cleanupInfo Map，避免每次重组时 O(n) 查找
    val cleanupInfoMap = remember(albumCleanupInfos) {
        albumCleanupInfos.associateBy { it.album.id }
    }
    
    /**
     * 范围生效后的图片集。
     *
     * 列表张数、月份分组、开始按钮上的数字必须出自**同一份**筛选结果 ——
     * 否则会出现面板写着 320 张、点进去还是 29000 张，那比不给筛选更让人误删。
     * 默认范围直接复用原 List，不为了算一遍而复制 29000 个元素。
     */
    val scopedImages by produceState(
        initialValue = allImages,
        key1 = allImages,
        key2 = scope,
        // r201：scanVersion 让"张数没变但缓存换了"的那一轮也重算 —— 用户扫描期间点选的
        // 「实况 / 屏幕录制」要在扫完那一刻自动回填结果，而不是停在空列表上。
        key3 = featureScan.scannedItems to featureScan.scanVersion
    ) {
        value = if (scope.isDefault) {
            allImages
        } else {
            withContext(Dispatchers.Default) {
                CleanupScopeFilter.apply(allImages, scope, nowMillis, features = featureLookup)
            }
        }
    }

    // r226 性能：这两份派生结果只有「图集」Tab 用得上。以前在时间 Tab 每点一个月，
    // 主线程都要把全库分组一次、再带排序算一次 displayAlbums —— 这是"批量选月卡顿"的另一半
    // （前一半是筛选里每条目 new Calendar，已在 CleanupScopeFilter 修掉）。
    val scopedCountByBucket: Map<String?, Int> = remember(scopedImages, scope, cleanupMode) {
        when {
            cleanupMode != CleanupMode.ALBUM -> emptyMap()
            scope.isDefault -> emptyMap()
            else -> scopedImages.groupingBy { it.bucketDisplayName }.eachCount()
        }
    }

    /** 范围下某图集还剩多少张；默认范围时沿用传入的总数，避免多算一次。 */
    fun countOf(album: Album): Int =
        if (scope.isDefault) album.imageCount else scopedCountByBucket[album.name] ?: 0

    // 显示所有图集（包括已完成的），已完成的会有特殊标记
    // 排序规则：
    // 1. 普通图集（有照片、未完成）按照片数量降序
    // 2. 已完成的图集
    // 3. 空图集（照片数量为0）放到最后
    //
    // 带范围时，**范围下为 0 张的图集直接不出现** —— 列出来只会让人点进去发现是空的。
    val displayAlbums = remember(albums, cleanupInfoMap, scope, scopedCountByBucket, cleanupMode) {
        if (cleanupMode != CleanupMode.ALBUM) emptyList()
        else {
        val visible = if (scope.isDefault) albums else albums.filter { (scopedCountByBucket[it.name] ?: 0) > 0 }
        visible.sortedWith(
            compareBy<Album> { album ->
                val cleanupInfo = cleanupInfoMap[album.id]
                val isCompleted = cleanupInfo?.isCompleted == true
                val isEmpty = countOf(album) == 0
                when {
                    isEmpty -> 2        // 空图集放最后
                    isCompleted -> 1    // 已完成的图集次之
                    else -> 0           // 普通图集在前面
                }
            }.thenByDescending { countOf(it) }  // 同类别内按（范围下的）张数降序排列
        )
        }
    }

    // r222 第 2 轮：旧「月份列表 + MonthCalendarCard」退役（buildMonthInfos 函数与单测保留，
    // 逐月记账引擎路径仍由 selectedCleanupMonth 单选状态服务，第 3 轮统一清理）。

    // 获取导航栏高度，用于底部内边距
    val navigationBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    
    // 它曾经是自下而上的 ModalBottomSheet，与全应用的"从右往左进页"不是一回事；
    // 现在就是一页整屏内容，进出动画交给调用方（DeckScreen）统一做。
    BackHandler(enabled = true) { onDismiss() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(containerColor)
            .statusBarsPadding()
            .padding(bottom = maxOf(navigationBarPadding, 16.dp))  // 沉浸式：内容底部留出导航栏安全距离，最小16dp
    ) {
            // 顶栏：与回收站、设置、相册页同一套（56dp 行高、返回箭头 + 左对齐标题）。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "返回",
                        tint = textColor
                    )
                }
                Text(
                    text = "整理范围",
                    color = textColor,
                    fontSize = LqFont.Title,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }
            
            // 三合一模式切换分段控件（全局整理 / 图集专清 / 月份专清）
            // 没启用 NAS 同步时不显示 NAS 那一段 —— 一个点了只会说"还没有清单"的入口是噪音。
            CleanupModeToggle(
                currentMode = cleanupMode,
                onModeChange = { mode ->
                    HapticFeedback.lightTap(context)
                    if (mode == CleanupMode.GLOBAL) {
                        // 全局整理直接触发切换
                        onSwitchToGlobal()
                    } else {
                        cleanupMode = mode
                    }
                },
                showNas = nasBacklogCounts != null,
                isDarkTheme = isDarkTheme,
                accentColor = accentColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            )
            
            Spacer(modifier = Modifier.height(8.dp))

            // 整理范围（时间 / 类型）。图集与月份两种专清下有意义；全局整理是点完就跳转的。
            if (cleanupMode != CleanupMode.GLOBAL) {
                // r222 第 2 轮：月份 Tab 下钻本身就是时间选择——隐藏时间行（省固定区），
                // 快筛（全部/今天/往年今日/随机一天）收进折叠条。
                if (cleanupMode == CleanupMode.MONTH) {
                    var quickFilterOpen by remember { mutableStateOf(false) }
                    val chipBackground = if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
                    Column(Modifier.padding(horizontal = 24.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(chipBackground)
                                .clickable(
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() }
                                ) { quickFilterOpen = !quickFilterOpen }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (quickFilterOpen) "收起快筛 ▲"
                                else "筛选 ⚙ 时间快筛（今天 / 往年今日 / 随机一天） ▼",
                                color = secondaryTextColor,
                                fontSize = LqFont.Caption,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (quickFilterOpen) {
                            FlowRow(
                                modifier = Modifier.padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    TimePreset.ALL to "全部",
                                    TimePreset.TODAY to "今天",
                                    TimePreset.ANNIVERSARY to "往年今日",
                                    TimePreset.RANDOM_DAY to "随机一天"
                                ).forEach { (preset, label) ->
                                    ScopeChip(
                                        label = label,
                                        selected = scope.time == preset,
                                        chipBackground = chipBackground,
                                        accentColor = accentColor,
                                        textColor = textColor,
                                        secondaryTextColor = secondaryTextColor,
                                        onClick = {
                                            HapticFeedback.lightTap(context)
                                            onScopeChange(
                                                if (preset == TimePreset.ALL) scope.copy(
                                                    time = TimePreset.ALL, periods = emptyList(),
                                                    rangeStartMillis = 0L, rangeEndMillis = 0L
                                                ).also {
                                                    calendarPrefs.cleanupPeriodsRaw = null
                                                }
                                                else scope.copy(time = preset, periods = emptyList())
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                CleanupScopeSection(
                    scope = scope,
                    onScopeChange = onScopeChange,
                    accentColor = accentColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    isDarkTheme = isDarkTheme,
                    context = context,
                    scanState = featureScan,
                    onScan = onScanFeatures,
                    videosBlocked = videosBlockedByPermission,
                    nasMode = cleanupMode == CleanupMode.NAS,
                    onScanNas = onScanNas,
                    nasScanning = nasScanning,
                    rangeLabel = if (scope.time == TimePreset.RANGE) {
                        CalendarRangePolicy.formatRangeFromMillis(
                            scope.rangeStartMillis, scope.rangeEndMillis
                        )
                    } else null,
                    skipTimeRow = cleanupMode == CleanupMode.MONTH,
                    foldTypeRow = cleanupMode == CleanupMode.MONTH
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // 根据模式显示不同的列表（全局模式会直接跳转，不在这里处理）
            when (cleanupMode) {
                CleanupMode.GLOBAL -> {
                    // 全局模式不需要显示列表，点击后会直接跳转
                }
                CleanupMode.ALBUM -> {
                    // 图集列表
                    if (displayAlbums.isEmpty()) {
                        // 空状态
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = secondaryTextColor,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                // 带范围时绝不能说"所有图集已整理完毕" —— 那是"这个范围里没有"，
                                // 说成"整理完了"会让人以为已经清过，直接跳过这批。
                                Text(
                                    text = if (scope.isDefault) "所有图集已整理完毕" else "当前范围下没有图集",
                                    color = secondaryTextColor,
                                    fontSize = LqFont.Callout
                                )
                                if (!scope.isDefault) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "换个时间或类型，或把范围清回「全部」",
                                        color = secondaryTextColor,
                                        fontSize = LqFont.Caption
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                        ) {
                            items(displayAlbums, key = { it.id }) { album ->
                                val info = cleanupInfoMap[album.id]
                                val isSelected = album.id in selectedAlbumIds
                                val isAnalyzing = analyzingAlbumId == album.id
                                
                                AlbumCleanupItem(
                                    album = album,
                                    displayCount = countOf(album),
                                    info = info,
                                    isSelected = isSelected,
                                    isAnalyzing = isAnalyzing,
                                    analysisProgress = if (isAnalyzing) analysisProgress else (info?.analysisProgress ?: 0f),
                                    accentColor = accentColor,
                                    textColor = textColor,
                                    secondaryTextColor = secondaryTextColor,
                                    isDarkTheme = isDarkTheme,
                                    onClick = {
                                        HapticFeedback.lightTap(context)
                                        onToggleAlbum(album)
                                    }
                                )
                            }
                        }
                    }
                }
                
                CleanupMode.NAS -> {
                    // 图集与月份两个分支各自有 LazyColumn 兜住滚动，只有这一段是裸 Column：
                    // 四张卡 + 两条说明超过剩余屏高时，最后一行被屏幕底边切掉且滚不动（用户报障）。
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    ) {
                        NasBacklogSection(
                            counts = nasBacklogCounts,
                            nasUrlFor = nasUrlFor,
                            nasAuthHeader = nasAuthHeader,
                            selected = selectedNasKinds,
                            onToggle = onToggleNasKind,
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            isDarkTheme = isDarkTheme,
                            accentColor = accentColor
                        )
                        // 末尾留白：滚到底时最后一行不该贴着屏幕边。
                        Spacer(Modifier.height(24.dp))
                    }
                }
                CleanupMode.MONTH -> {
                    // r222 第 2 轮：三级下钻选择器（年横条+柱状分布 → 月沉浸封面网格 → 日热力日历）。
                    // 选择直接落 scope.periods（多段并集）并持久化；开始按钮张数与 scopedImages 同源。
                    if (allImages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "没有找到照片",
                                color = secondaryTextColor,
                                fontSize = LqFont.Callout
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            // r226：这里的可滑内容以前贴到屏幕两边（0dp），而上方固定区是 24dp，
                            // 用户逐页对照挑出来的。页边距只在这一处给，item 内部不再各自加。
                            contentPadding = PaddingValues(horizontal = 24.dp)
                        ) {
                            item(key = "month-drilldown") {
                                MonthDrilldownPicker(
                                    images = allImages,
                                    nowMillis = nowMillis,
                                    periods = scope.periods,
                                    isDarkTheme = isDarkTheme,
                                    accentColor = accentColor,
                                    textColor = textColor,
                                    secondaryTextColor = secondaryTextColor,
                                    onPeriodsChange = { next ->
                                        calendarPrefs.cleanupPeriodsRaw =
                                            if (next.isEmpty()) null else TimePeriod.serialize(next)
                                        onScopeChange(
                                            scope.copy(
                                                time = if (next.isEmpty()) TimePreset.ALL else TimePreset.RANGE,
                                                periods = next,
                                                // 单区间退居兼容位：多段模式下清零，避免两套并存
                                                rangeStartMillis = 0L,
                                                rangeEndMillis = 0L
                                            )
                                        )
                                    }
                                )
                            }
                            if (scope.periods.isNotEmpty() && scopedImages.isEmpty()) {
                                item(key = "month-empty-range") {
                                    Text(
                                        text = "这个范围里没有照片，点上面的 ✕ 调整",
                                        color = secondaryTextColor,
                                        fontSize = LqFont.Callout,
                                        modifier = Modifier.padding(vertical = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            
            // 底部开始按钮 - 根据模式显示不同状态（全局模式不显示按钮）
            val showStartButton = when (cleanupMode) {
                CleanupMode.GLOBAL -> false  // 全局模式点击后直接跳转，不需要开始按钮
                CleanupMode.ALBUM -> selectedAlbumIds.isNotEmpty() && displayAlbums.isNotEmpty()
                // r204：月份 Tab 框了日期范围（月历卡）就算做了选择，不必再点整月。
                // r222 第 2 轮：三级下钻选了段（periods）且范围下有照片就能开始。
                CleanupMode.MONTH ->
                    scope.periods.isNotEmpty() && scopedImages.isNotEmpty()
                // NAS 模式：有可处置的条目才给入口。
                CleanupMode.NAS -> selectedNasKinds.isNotEmpty() && nasBacklogCounts?.hasAny == true
            }

            if (showStartButton) {
                Spacer(modifier = Modifier.height(16.dp))

                // 多选时按"全部选中"算张数；只有单选时才谈"这一个图集已完成"。
                val pickedAlbums = albums.filter { it.id in selectedAlbumIds }
                val singleAlbum = pickedAlbums.singleOrNull()
                val selectedAlbumInfo = singleAlbum?.let { cleanupInfoMap[it.id] }
                val isAlbumCompleted = selectedAlbumInfo?.isCompleted == true

                // r222：月份 Tab 的张数就是 periods 过滤后的 scopedImages —— 与下钻回执同源。
                val startCount = when (cleanupMode) {
                    CleanupMode.MONTH -> scopedImages.size
                    else -> pickedAlbums.sumOf { countOf(it) }
                }
                
                Button(
                    onClick = {
                        HapticFeedback.mediumTap(context)
                        when (cleanupMode) {
                            CleanupMode.GLOBAL -> {
                                // 全局模式不会到达这里，因为 showStartButton 为 false
                            }
                            CleanupMode.ALBUM -> {
                                if (singleAlbum != null && isAlbumCompleted) {
                                    // 已完成的图集，显示确认弹窗
                                    pendingResetAlbum = singleAlbum
                                    showResetConfirmDialog = true
                                } else {
                                    onStartCleanup()
                                }
                            }
                            CleanupMode.NAS -> onStartNasCleanup?.invoke()
                            CleanupMode.MONTH -> onStartPeriodsCleanup?.invoke()
                        }
                    },
                    enabled = analyzingAlbumId == null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        disabledContainerColor = accentColor.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(50.dp)
                ) {
                    if (analyzingAlbumId != null) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "正在分析...",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = when {
                                // 多选时把"几个图集、一共多少张"都写在按钮上，免得点下去才发现范围不对。
                                cleanupMode == CleanupMode.ALBUM && selectedAlbumIds.size > 1 ->
                                    "开始整理 ${selectedAlbumIds.size} 个图集 · $startCount 张"
                                // 按钮上复述真实张数：范围一改，这里必须跟着变，
                                // 否则"选了 GIF 却还写着 29000 张"会让人怀疑筛选没生效。
                                scope.isDefault -> "开始整理"
                                else -> "开始整理 · $startCount 张"
                            },
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = LqFont.Callout
                        )
                    }
                }
            }
        }
    
    // 重新整理确认弹窗（r222：月份分支随旧列表退役，只剩图集）
    if (showResetConfirmDialog && pendingResetAlbum != null) {
        val targetName = pendingResetAlbum?.name ?: ""

        AlertDialog(
            onDismissRequest = {
                showResetConfirmDialog = false
                pendingResetAlbum = null
            },
            containerColor = containerColor,
            title = {
                Text(
                    text = "重新整理",
                    color = textColor,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "「$targetName」已经整理完毕。\n\n是否重新整理这个图集？",
                    color = if (isDarkTheme) Color(0xFFAEAEB2) else Color(0xFF3C3C43)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingResetAlbum?.let { album ->
                            onResetAndStartCleanup?.invoke(album)
                        }
                        showResetConfirmDialog = false
                        pendingResetAlbum = null
                    }
                ) {
                    Text(
                        text = "重新整理",
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showResetConfirmDialog = false
                        pendingResetAlbum = null
                    }
                ) {
                    Text(
                        text = "取消",
                        color = secondaryTextColor
                    )
                }
            }
        )
    }
}

/**
 * 图集清理列表项
 */
@Composable
private fun AlbumCleanupItem(
    album: Album,
    displayCount: Int,
    info: AlbumCleanupInfo?,
    isSelected: Boolean,
    isAnalyzing: Boolean,
    analysisProgress: Float,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    
    // 背景色动画
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) {
            accentColor.copy(alpha = 0.1f)
        } else {
            Color.Transparent
        },
        label = "ItemBackground"
    )
    
    // 计算进度显示
    val showProgress = info != null && info.totalGroups > 0
    val cleanupProgress = info?.let { 
        if (it.totalGroups > 0) it.processedGroups.toFloat() / it.totalGroups else 0f 
    } ?: 0f
    
    // 状态文本
    val statusText = when {
        isAnalyzing -> "分析中..."
        info?.isCompleted == true -> "已完成"
        info?.totalGroups ?: -1 < 0 -> "点击开始分析"
        info?.totalGroups == 0 -> null  // 无相似照片时不显示文字
        else -> "共 ${info?.totalGroups} 组 · 剩余 ${info?.remainingGroups} 组"
    }
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 封面图
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFF2F2F7))
        ) {
            album.coverImageId?.let { coverId ->
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data("content://media/external/images/media/$coverId")
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            } ?: run {
                // 无封面时显示颜色块
                val albumColor = album.color?.let { Color(it) } ?: Color(0xFF7986CB)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(albumColor.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = album.name.take(1),
                        color = albumColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = LqFont.Title
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.width(12.dp))
        
        // 名称和状态
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = album.name,
                color = textColor,
                fontWeight = FontWeight.Medium,
                fontSize = LqFont.Callout,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            
            Spacer(modifier = Modifier.height(2.dp))
            
            Text(
                text = "$displayCount 张",
                color = secondaryTextColor,
                fontSize = LqFont.Caption
            )
            
            // 状态文本（移除进度条，进度显示在右侧圆环上）
            if (statusText != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = statusText,
                    color = if (info?.isCompleted == true) Color(0xFF34C759) else secondaryTextColor,
                    fontSize = LqFont.Caption
                )
            }
        }
        
        Spacer(modifier = Modifier.width(12.dp))
        
        // 右侧：带圆环进度的选择按钮
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center
        ) {
            if (info?.isCompleted == true) {
                // 已完成的图集显示勾选图标
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "已完成",
                    tint = Color(0xFF34C759),
                    modifier = Modifier.size(28.dp)
                )
            } else {
                // 带圆环进度的选择按钮
                CircularProgressRadioButton(
                    isSelected = isSelected,
                    isAnalyzing = isAnalyzing,
                    analysisProgress = analysisProgress,
                    cleanupProgress = cleanupProgress,
                    showProgress = showProgress,
                    accentColor = accentColor,
                    trackColor = secondaryTextColor.copy(alpha = 0.3f),
                    onClick = onClick
                )
            }
        }
    }
}

/**
 * 带圆环进度的选择按钮
 */
@Composable
private fun CircularProgressRadioButton(
    isSelected: Boolean,
    isAnalyzing: Boolean,
    analysisProgress: Float,
    cleanupProgress: Float,
    showProgress: Boolean,
    accentColor: Color,
    trackColor: Color,
    onClick: () -> Unit
) {
    val size = 28.dp
    val strokeWidth = 3.dp
    
    // 动画化的进度值
    val animatedProgress by animateFloatAsState(
        targetValue = when {
            isAnalyzing -> analysisProgress
            showProgress -> cleanupProgress
            else -> 0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "CircularProgress"
    )
    
    // 选中状态的内圆动画
    val innerCircleScale by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "InnerCircle"
    )
    
    Box(
        modifier = Modifier
            .size(size)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val canvasSize = size.toPx()
            val strokePx = strokeWidth.toPx()
            val radius = (canvasSize - strokePx) / 2
            
            // 绘制背景圆环（track）
            drawCircle(
                color = trackColor,
                radius = radius,
                style = Stroke(width = strokePx)
            )
            
            // 绘制进度圆环
            if (animatedProgress > 0f) {
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    size = androidx.compose.ui.geometry.Size(canvasSize - strokePx, canvasSize - strokePx),
                    topLeft = androidx.compose.ui.geometry.Offset(strokePx / 2, strokePx / 2)
                )
            }
            
            // 绘制选中状态的内圆
            if (innerCircleScale > 0f) {
                val innerRadius = radius * 0.5f * innerCircleScale
                drawCircle(
                    color = accentColor,
                    radius = innerRadius
                )
            }
        }
    }
}

/**
 * 清理模式切换分段控件 - iOS风格三段式设计
 * 
 * 三个选项：全局整理 / 图集专清 / 月份专清
 * - 全局整理：点击后切换到全局整理页面
 * - 图集专清：按图集分组进行整理
 * - 月份专清：按月份分组进行整理
 */
@Composable
private fun CleanupModeToggle(
    currentMode: CleanupMode,
    onModeChange: (CleanupMode) -> Unit,
    isDarkTheme: Boolean,
    accentColor: Color,
    /** 没启用 NAS 同步时不给这一段：关掉的功能不该留一个点进去就空的入口。 */
    showNas: Boolean = true,
    modifier: Modifier = Modifier
) {
    // 容器背景色
    val containerColor = if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
    
    // 滑块背景色
    val selectedBgColor = if (isDarkTheme) Color(0xFF48484A) else Color.White
    
    // 文字颜色
    val selectedTextColor = if (isDarkTheme) Color.White else Color.Black
    val unselectedTextColor = if (isDarkTheme) Color(0xFF8E8E93) else Color(0xFF8E8E93)
    
    // 三个按钮的配置
    data class ToggleItem(
        val mode: CleanupMode,
        val label: String,
        val icon: androidx.compose.ui.graphics.vector.ImageVector? = null
    )
    
    val toggleItems = listOf(
        ToggleItem(CleanupMode.GLOBAL, "全局", Icons.Rounded.Public),
        ToggleItem(CleanupMode.ALBUM, "图集"),
        ToggleItem(CleanupMode.MONTH, "时间"),
        ToggleItem(CleanupMode.NAS, "NAS", Icons.Outlined.Cloud)
    ).filter { showNas || it.mode != CleanupMode.NAS }
    
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(containerColor)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            toggleItems.forEach { item ->
                val isSelected = currentMode == item.mode
                // 全局模式永远不显示为选中状态（因为点击后会跳转）
                val showAsSelected = isSelected && item.mode != CleanupMode.GLOBAL
                
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (showAsSelected) selectedBgColor else Color.Transparent
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            onModeChange(item.mode)
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        // 全局模式显示图标
                        if (item.icon != null) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = item.label,
                            fontSize = LqFont.Body,
                            fontWeight = if (showAsSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = when {
                                item.mode == CleanupMode.GLOBAL -> accentColor  // 全局模式始终用强调色
                                showAsSelected -> selectedTextColor
                                else -> unselectedTextColor
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * 月份清理列表项
 */
@Composable
private fun MonthCleanupItem(
    monthInfo: MonthInfo,
    info: AlbumCleanupInfo?,
    isSelected: Boolean,
    isAnalyzing: Boolean,
    analysisProgress: Float,
    accentColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    
    // 背景色动画
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) {
            accentColor.copy(alpha = 0.1f)
        } else {
            Color.Transparent
        },
        label = "MonthItemBackground"
    )
    
    // 计算进度显示
    val showProgress = info != null && info.totalGroups > 0
    val cleanupProgress = info?.let { 
        if (it.totalGroups > 0) it.processedGroups.toFloat() / it.totalGroups else 0f 
    } ?: 0f
    
    // 状态文本
    val statusText = when {
        isAnalyzing -> "分析中..."
        info?.isCompleted == true -> "已完成"
        info?.totalGroups ?: -1 < 0 -> null  // 未分析，不显示状态
        info?.totalGroups == 0 -> null  // 无相似照片时不显示文字
        else -> "共 ${info?.totalGroups} 组 · 剩余 ${info?.remainingGroups} 组"
    }
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 封面图
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFF2F2F7))
        ) {
            monthInfo.coverImageId?.let { coverId ->
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data("content://media/external/images/media/$coverId")
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            } ?: run {
                // 无封面时显示日历图标
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(accentColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.width(12.dp))
        
        // 名称和数量
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = monthInfo.displayName,
                color = textColor,
                fontWeight = FontWeight.Medium,
                fontSize = LqFont.Callout,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            
            Spacer(modifier = Modifier.height(2.dp))
            
            Text(
                text = "${monthInfo.imageCount} 张照片",
                color = secondaryTextColor,
                fontSize = LqFont.Caption
            )
            
            // 状态文本
            if (statusText != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = statusText,
                    color = if (info?.isCompleted == true) Color(0xFF34C759) else secondaryTextColor,
                    fontSize = LqFont.Caption
                )
            }
        }
        
        Spacer(modifier = Modifier.width(12.dp))
        
        // 右侧：带圆环进度的选择按钮（与图集专清一致）
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center
        ) {
            if (info?.isCompleted == true) {
                // 已完成的月份显示勾选图标
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "已完成",
                    tint = Color(0xFF34C759),
                    modifier = Modifier.size(28.dp)
                )
            } else {
                // 带圆环进度的选择按钮
                CircularProgressRadioButton(
                    isSelected = isSelected,
                    isAnalyzing = isAnalyzing,
                    analysisProgress = analysisProgress,
                    cleanupProgress = cleanupProgress,
                    showProgress = showProgress,
                    accentColor = accentColor,
                    trackColor = secondaryTextColor.copy(alpha = 0.3f),
                    onClick = onClick
                )
            }
        }
    }
}

/** NAS 四个清单的条数摘要。界面只需要"有没有"和"各多少"，不在这里做任何判断。 */
data class NasBacklogCounts(
    val nasOnly: Int,
    val phoneOnly: Int,
    val sizeMismatch: Int,
    val quarantine: Int,
    /** 各清单第一条的封面：手机侧 content:// 或 NAS 侧路径，给整理范围列表项当缩略图。 */
    val phoneOnlyCoverUri: String? = null,
    val sizeMismatchCoverUri: String? = null,
    val nasOnlyCoverPath: String? = null,
    val quarantineCoverPath: String? = null,
    /** 结论来自缓存、还没对齐：界面要说明"正在后台刷新"。 */
    val fromCache: Boolean = false,
    /**
     * 前三类有没有扫描结论。隔离区是实时读的、不依赖扫描，所以**不能**用它来判断
     * "扫过没有" —— 有 2000 项隔离区但一次都没扫过是很正常的状态。
     */
    val fromScan: Boolean = false
) {
    val total: Int get() = nasOnly + phoneOnly + sizeMismatch + quarantine
    val hasAny: Boolean get() = total > 0
}

/**
 * 「整理范围 → NAS」这一段的说明区。
 *
 * 不在这里给逐项列表：整理是在牌堆里逐张过的，给一份长清单反而把用户挡在外面。
 * 这里只回答两个问题：有多少项、上滑分别会动哪一侧。
 */
@Composable
private fun NasBacklogSection(
    counts: NasBacklogCounts?,
    nasUrlFor: ((String) -> String)? = null,
    nasAuthHeader: (() -> String)? = null,
    selected: Set<com.liangqing.photos.deck.DeckListKind>,
    onToggle: (com.liangqing.photos.deck.DeckListKind) -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    accentColor: Color
) {
    Column(Modifier.fillMaxWidth()) {
        if (counts == null) {
            Text(
                "还没启用 NAS 同步。在「设置 → NAS 同步」里打开后才有这四个清单。",
                color = secondaryTextColor,
                fontSize = LqFont.Body,
                modifier = Modifier.padding(vertical = 12.dp)
            )
            return@Column
        }
        // 一次都没扫过：前三类必然是 0，直接摆出来会让人以为"真的没有差异"。
        // 隔离区是实时读的，所以仍然把四张卡摆出来，只在上面说明前三类还没有结论。
        if (!counts.fromScan) {
            Text(
                "还没有扫描结论：NAS 独有 / 手机独有 / 大小不同 现在都是 0，不代表真的没有差异。" +
                    "先回到「NAS 同步」点一次「扫描并预览」。隔离区是实时读取的，不受影响。",
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 10.dp)
            )
        }
        // 四类各选各的：不默认全选，避免把"只想清 NAS 独有"的人顺手带进隔离区。
        // 呈现方式与图集/月份专清的列表项统一：左缩略图、中间名称/备注、右选择圆点。
        val nasKinds = listOf(
            com.liangqing.photos.deck.DeckListKind.NAS_ONLY to counts.nasOnly,
            com.liangqing.photos.deck.DeckListKind.PHONE_ONLY to counts.phoneOnly,
            com.liangqing.photos.deck.DeckListKind.SIZE_MISMATCH to counts.sizeMismatch,
            com.liangqing.photos.deck.DeckListKind.QUARANTINE to counts.quarantine
        )
        Column(Modifier.fillMaxWidth()) {
            nasKinds.forEach { (kind, count) ->
                val coverUri = when (kind) {
                    com.liangqing.photos.deck.DeckListKind.NAS_ONLY -> null
                    com.liangqing.photos.deck.DeckListKind.PHONE_ONLY -> counts.phoneOnlyCoverUri
                    com.liangqing.photos.deck.DeckListKind.SIZE_MISMATCH -> counts.sizeMismatchCoverUri
                    com.liangqing.photos.deck.DeckListKind.QUARANTINE -> null
                }
                val coverNasPath = when (kind) {
                    com.liangqing.photos.deck.DeckListKind.NAS_ONLY -> counts.nasOnlyCoverPath
                    com.liangqing.photos.deck.DeckListKind.QUARANTINE -> counts.quarantineCoverPath
                    else -> null
                }
                NasKindListItem(
                    kind = kind,
                    count = count,
                    selected = kind in selected,
                    coverLocalUri = coverUri,
                    coverNasPath = coverNasPath,
                    nasUrlFor = nasUrlFor,
                    nasAuthHeader = nasAuthHeader,
                    onToggle = onToggle,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    isDarkTheme = isDarkTheme,
                    accentColor = accentColor
                )
            }
        }
        if (counts.fromCache) {
            Text(
                "当前是上次扫描的结论，正在后台重新对齐；对齐后数量可能变化。",
                color = accentColor,
                fontSize = LqFont.Caption,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp)
            )
        }
        Text(
            "选哪几类就整理哪几类，不会混在一起。上滑：NAS 独有 → NAS 那份移进隔离区（可还原）；" +
                "手机独有 → 移入系统回收站；大小不同 → 只动 NAS 旧版；隔离区 → 放回原位。下滑一律是保留。",
            color = secondaryTextColor,
            fontSize = LqFont.Caption,
            lineHeight = 17.sp,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 10.dp)
        )
    }
}

/** 一类清单的选择列表项：左缩略图、中间名称/备注、右选择圆点。与图集/月份专清的列表项统一。 */
@Composable
private fun NasKindListItem(
    kind: com.liangqing.photos.deck.DeckListKind,
    count: Int,
    selected: Boolean,
    coverLocalUri: String?,
    coverNasPath: String?,
    nasUrlFor: ((String) -> String)? = null,
    nasAuthHeader: (() -> String)? = null,
    onToggle: (com.liangqing.photos.deck.DeckListKind) -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    accentColor: Color
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val icon = when (kind) {
        com.liangqing.photos.deck.DeckListKind.NAS_ONLY -> Icons.Outlined.CloudDone
        com.liangqing.photos.deck.DeckListKind.PHONE_ONLY -> Icons.Outlined.Smartphone
        com.liangqing.photos.deck.DeckListKind.SIZE_MISMATCH -> Icons.AutoMirrored.Outlined.Rule
        com.liangqing.photos.deck.DeckListKind.QUARANTINE -> Icons.Outlined.Lock
    }
    val bg = when {
        selected -> accentColor.copy(alpha = 0.10f)
        isDarkTheme -> Color(0xFF1C1C1E)
        else -> Color.White
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onToggle(kind) }
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 左侧：56dp 缩略图块。有真实封面（手机侧 URI 或 NAS 远端）就显示图，否则退回图标。
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when {
                        selected -> accentColor.copy(alpha = 0.15f)
                        isDarkTheme -> Color(0xFF2C2C2E)
                        else -> Color(0xFFE5E5EA)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                coverLocalUri != null -> coil.compose.AsyncImage(
                    model = coverLocalUri,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth()
                )
                coverNasPath != null && nasUrlFor != null && nasAuthHeader != null -> NasCoverRemoteThumb(
                    nasPath = coverNasPath,
                    urlFor = nasUrlFor,
                    authHeader = nasAuthHeader
                )
                else -> Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accentColor else secondaryTextColor,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        // 中间：名称 + 数量
        Column(Modifier.weight(1f)) {
            Text(
                text = kind.label,
                color = textColor,
                fontWeight = FontWeight.Medium,
                fontSize = LqFont.Callout,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$count 项",
                color = secondaryTextColor,
                fontSize = LqFont.Caption
            )
        }
        Spacer(Modifier.width(12.dp))
        // 右侧：选择圆点——与图集/月份专清同一构件（28dp 圆环按钮，48dp 触控区）
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressRadioButton(
                isSelected = selected,
                isAnalyzing = false,
                analysisProgress = 0f,
                cleanupProgress = 0f,
                showProgress = false,
                accentColor = accentColor,
                trackColor = secondaryTextColor.copy(alpha = 0.3f),
                onClick = { onToggle(kind) }
            )
        }
    }
}

/**
 * NAS 远端封面缩略图：图片取缩略图、视频取首帧，复用既有 WebDAV 管线（限流+缓存）。
 * 失败静默——封面是装饰，不报错。
 */
@Composable
private fun NasCoverRemoteThumb(
    nasPath: String,
    urlFor: (String) -> String,
    authHeader: () -> String
) {
    var bitmap by androidx.compose.runtime.remember(nasPath) {
        androidx.compose.runtime.mutableStateOf<android.graphics.Bitmap?>(null)
    }
    androidx.compose.runtime.LaunchedEffect(nasPath) {
        val loaded = com.liangqing.photos.ui.loadImageThumbnail(
            url = urlFor(nasPath),
            authHeader = authHeader(),
            targetPx = 160,
            prefixOnly = false
        ) ?: com.liangqing.photos.ui.loadVideoFrame(
            url = urlFor(nasPath),
            authHeader = authHeader(),
            targetPx = 160
        )
        if (loaded != null) bitmap = loaded
    }
    val decoded = bitmap
    if (decoded != null) {
        androidx.compose.foundation.Image(
            bitmap = decoded.asImageBitmap(),
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
