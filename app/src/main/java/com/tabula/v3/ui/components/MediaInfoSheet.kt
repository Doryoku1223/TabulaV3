package com.tabula.v3.ui.components

import android.content.pm.ActivityInfo
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.theme.LqViewerTone
import com.tabula.v3.ui.util.findActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

/**
 * 收起态的信息胶囊。默认只留这一枚，不挡画面；点一下展开抽屉。
 *
 * 没有任何可显示的信息时整个不出现 —— 一排"未知"比不给更糟。
 */
@Composable
fun MediaInfoPill(
    info: MediaInfo?,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    /** 控制栏里用紧凑版：只留图标 +「详情」，否则竖屏下长摘要会把进度条挤没。 */
    compact: Boolean = false
) {
    val summary = info?.summary ?: return
    Row(
        modifier = modifier
            .clip(GlassShape.Pill)
            .background(LqViewerTone.Pill)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onToggle() }
            .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            Icons.Filled.Info,
            contentDescription = null,
            tint = LqViewerTone.Accent,
            modifier = Modifier.size(15.dp)
        )
        if (!compact) {
            Text(
                text = joinedInfoText(summary),
                color = Color.White.copy(alpha = 0.88f),
                fontSize = LqFont.Caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // r592（用户报障「信息胶囊里的『详情』两个字挤成两行」）：
                // Row 里无 weight 的子项按顺序各取全部可用宽度 —— 摘要先量完就把宽度吃光，
                // 末尾的「详情」只剩两个字宽，于是折成两行。摘要改为「吃剩余宽度、按内容收窄」，
                // 非加权的「详情」先量、永远拿到完整宽度。
                modifier = Modifier.weight(1f, fill = false)
            )
        }
        if (!expanded) {
            Text(
                // task: mediainfo-sheet-crashlog
                text = stringResource(R.string.mis_pill_detail),
                color = LqViewerTone.Accent,
                fontSize = LqFont.Caption,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                // 不许折行：即使父级给得再窄也保持一行（宁可被裁也不拆字）
                softWrap = false
            )
        }
    }
}

/**
 * 详情抽屉打开时给视频块让位的高度（估算值，抽屉真实高度由内容决定、上限 82% 屏高）。
 * 两个查看器共用这一个数 —— 曾经一边 380 一边 360，同一份抽屉在两边顶起的高度不一样。
 *
 * r945：调用点会用**视口高度的 45%** 给它封顶（`SwipeableViewerOverlay.infoSheetReserve`）。
 * 原因：这个 380 是按「元数据稀薄的竖屏视频」估的；横屏全屏时视口只有 ~411dp，
 * 380 让完再扣控制条预留，画面可用高度会归零。竖屏下封顶值 ≈401dp，观感与 380 一致。
 * 真正的「随抽屉内容高度」方案要改两处回调 + 动画，属独立一轮，见 docs/TODO.md。
 */
val ViewerInfoSheetHeight = 380.dp

/**
 * 详细信息抽屉（底部半屏）。
 *
 * 四组分区、左键右值；没有数据的行不出现。坐标一行可点击复制。
 * 高度上限按屏幕高度算：横屏只有 400 多 dp，写死会让顶部被裁掉。
 */
@Composable
fun MediaInfoSheet(
    info: MediaInfo?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (info == null) return
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    // task: mediainfo-sheet-crashlog —— 复制回调是非 composable 的 lambda，先在这一层取好文案。
    val coordsCopiedText = stringResource(R.string.mis_toast_coords_copied)
    // r480：iOS sheet 语义——**抽屉任意处**下拖跟手，滚到顶（或本来就没滚）继续下拖、
    // 松手过阈值即关，否则回弹。之前抽屉是纯 Column 浮层只有右上 ✕ 能关，下滑不消失
    // （r480 用户报障修复）。手势挂在抽屉根部、**Initial pass 手写**：
    // 必须抢在内容区 verticalScroll（Main pass）之前判定，否则内容区一吃事件就滚走；
    // 内容没到顶时让路（不消费），由 scroll 正常滚回顶部。
    // 查看器根部的处置手势已在 infoExpanded 时循环内让路（SwipeableViewerOverlay r480）。
    // onDismiss 后 dragY 故意不清零：滑出动画带着拖后位置走；组合销毁 remember 重置。
    val scope = rememberCoroutineScope()
    val dragY = remember { Animatable(0f) }
    val scrollState = rememberScrollState()
    val dragThresholdPx = 240f

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val sheetMaxHeight = maxHeight * 0.82f
        // task: inset-audit —— 导航栏 inset 本来就吃着（下面那处 padding），缺的是
        // 同一 overlay 里 OcrTextSheet / 底部动作行那条**宽屏抬升**：edge-to-edge 下 a11y 根节点
        // 少算一条状态栏（真机 720dp：状态栏 77.3dp，nav 只有 ≈24dp），最后一条「状态栏高」的带子
        // 会整块落到树外。本抽屉底行（含可复制坐标行，可点）只离屏底 nav+20dp ⇒ 宽屏上被裁。
        // 口径与 OcrTextSheet 逐字一致：宽屏抬到「状态栏 + 8dp」，手机档 0dp（视觉逐像素不变，
        // 内容底部仍是下面 scroll 列自己的 20dp）。背景画在 padding 之前 ⇒ 抬升只挪内容、不撕纸面。
        val sheetBottomPad = if (LqResponsive.widthClass() == LqWidthClass.EXPANDED) {
            LqResponsive.bottomDockBottomPadding()
        } else {
            0.dp
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = sheetMaxHeight)
                .graphicsLayer { translationY = dragY.value }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        // r520：down 变量从未读取，但 awaitFirstDown 是挂起等待调用，必须保留。
                        awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        var totalY = 0f
                        var dragging = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (!event.changes.any { it.pressed }) break
                            val dy = event.changes
                                .sumOf { it.positionChange().y.toDouble() }.toFloat()
                            totalY += dy
                            // 内容在顶部 + 向下拖 ⇒ 抽屉跟手并消费（抢在子 scroll 前）；
                            // 其余情况（内容深处上滑/下滑）不消费，交给 verticalScroll。
                            if (scrollState.value == 0 && totalY > 0f) {
                                dragging = true
                                scope.launch {
                                    dragY.snapTo((dragY.value + dy).coerceAtLeast(0f))
                                }
                                event.changes.forEach { it.consume() }
                            }
                        }
                        if (dragging) {
                            if (dragY.value > dragThresholdPx) onDismiss()
                            else scope.launch { dragY.animateTo(0f) }
                        }
                    }
                }
                // r969：顶圆角与查看器 OCR 浮层统一走 `LqRadius.Sheet`（24dp，弹层那一档）。
                // 曾是这里 26dp、OCR 浮层 20dp（`Group`）—— 同一层皮两套圆角，纯属各写各的。
                .clip(RoundedCornerShape(topStart = LqRadius.Sheet, topEnd = LqRadius.Sheet))
                .background(LqViewerTone.Sheet)
                // task: inset-audit —— 与全仓其余 41 处统一成同一套导航栏 inset 写法
                // （原先写的是 windowInsetsPadding 包一层 WindowInsets.navigationBars，语义相同、只是多一种拼法）。
                .navigationBarsPadding()
                .padding(bottom = sheetBottomPad)
        ) {
            Box(
                Modifier
                    .padding(top = 9.dp, bottom = 4.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(LqRadius.Bar))
                    .background(Color.White.copy(alpha = 0.22f))
                    .align(Alignment.CenterHorizontally)
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 14.dp, top = 6.dp, bottom = 10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = info.title,
                        color = Color.White,
                        fontSize = LqFont.Body,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 19.sp
                    )
                    info.headline.takeIf { it.isNotEmpty() }?.let {
                        Text(
                            text = joinedInfoText(it),
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = LqFont.Micro,
                            modifier = Modifier.padding(top = 3.dp)
                        )
                    }
                }
                Box(
                    Modifier
                        .padding(start = 8.dp)
                        .size(26.dp)
                        .clip(GlassShape.Pill)
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.mis_cd_collapse),
                        tint = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(start = 18.dp, end = 18.dp, bottom = 20.dp)
            ) {
                info.sections.forEach { section ->
                    Text(
                        text = stringResource(section.titleRes),
                        color = LqViewerTone.Accent.copy(alpha = 0.92f),
                        fontSize = LqFont.Micro,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
                    )
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LqRadius.InnerBox))
                            .background(Color.White.copy(alpha = 0.045f))
                    ) {
                        section.rows.forEachIndexed { index, row ->
                            val rowValue = infoText(row.value)
                            if (index > 0) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp)
                                        .height(0.7.dp)
                                        .background(Color.White.copy(alpha = 0.08f))
                                )
                            }
                            InfoRowView(row, rowValue) {
                                if (row.copyable) {
                                    clipboard.setText(AnnotatedString(rowValue))
                                    android.widget.Toast
                                        .makeText(context, coordsCopiedText, android.widget.Toast.LENGTH_SHORT)
                                        .show()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRowView(row: InfoRow, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = row.copyable, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(row.labelRes),
            color = Color.White.copy(alpha = 0.55f),
            fontSize = LqFont.Caption,
            modifier = Modifier.width(76.dp)
        )
        Text(
            text = value,
            color = if (row.accent) LqViewerTone.ValueAccent else LqViewerTone.Value,
            fontSize = LqFont.Caption,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.End
        )
        if (row.copyable) {
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Outlined.ContentCopy,
                contentDescription = stringResource(R.string.mis_cd_copy),
                tint = LqViewerTone.Accent.copy(alpha = 0.75f),
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/** r759：横版视频「控制栏在画面下方」版式预留的高度（控制栏实测 ≈ 42dp + 呼吸位）。 */
private val VIDEO_CONTROLS_RESERVE = 52.dp

/**
 * 视频播放面：画面在上，控制栏在下方独立一栏。
 *
 * **不用系统 `MediaController`**：它的进度条浮在画面底部，会盖住内容（用户实测报障）。
 * 这里自绘控制栏，画面按比例缩放到剩余空间，控制条占据自己的高度，零遮挡。
 *
 * 触摸：点画面切换控制栏显隐；播放中 3 秒无操作自动淡出；全屏切横屏沉浸。
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
@androidx.annotation.OptIn(UnstableApi::class) // r846：PlayerView 的 resizeMode 常量在 media3 1.x 仍标 @UnstableApi
fun VideoPlayerSurface(
    url: String,
    authHeader: String?,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** 全屏按钮回调；由外层切横屏。为 null 时不显示全屏按钮。 */
    onRequestFullscreen: (() -> Unit)? = null,
    /** 控制栏右侧的附加按钮（信息面板）。 */
    trailing: (@Composable () -> Unit)? = null,
    /** 播放中控制栏自动淡出的毫秒数；0 表示不自动隐藏。 */
    autoHideMillis: Long = 3000L,
    /**
     * 是否渲染控制栏。查看器入场动画结束前传 false ——
     * 否则视频还没铺满屏幕，底部已经浮着一条控制栏，看起来像压在牌堆上。
     */
    showControls: Boolean = true,
    /**
     * 详情抽屉占掉的高度。>0 时整块「画面 + 控制栏」上移到剩余区域里居中，
     * 抽屉就不会盖住视频 —— 用户报的"视频跑最顶、进度条跑最底、很割裂"就是这个布局问题。
     */
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    /**
     * r675（用户拍板「不缩小视频画面，把进度条上移落到画面上，播放时自动消失、点击才出现」）：
     * 控制栏改为浮在画面底部；这个值 = 屏幕底部操作行的高度，控制栏再往上让开它，
     * 进度条不会被「恢复 / 删除」遮住，画面尺寸不变。
     */
    controlsBottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    /**
     * 播放器拿到真实视频宽高比后回调（r846 起由 Media3 的 `onVideoSizeChanged` 触发）。
     * 查看器的 Pager 页面按它撑开，否则视频被塞进默认的 1:1 方形页面里，观感比旧的全屏 Dialog 小一圈。
     */
    onAspectRatio: (Float) -> Unit = {}
) {
    val context = LocalContext.current
    // r846：解码、进度与控制状态统一收到 VideoPlaybackState（与牌堆卡片共用同一份引擎）。
    var controlsVisible by remember { mutableStateOf(true) }
    val playback = rememberVideoPlayback(
        url = url,
        authHeader = authHeader,
        loop = false,
        onAspectRatio = onAspectRatio,
        onError = onError,
        onComplete = { controlsVisible = true }
    )

    // **沉默的黑屏是最糟的结果**：空文件 / 无法解码时旧版 VideoView 常常既不回调 onPrepared、
    // 也不回调 onError，屏幕上就永远是黑的（用户截图里就是这样：横屏一整块黑，只剩右上"关闭"）。
    // Media3 大多数情况会走 onPlayerError，但网络源卡在 buffering 时同样没有错误，
    // 所以 8 秒看门狗保留：写清原因，用户才知道该关掉还是该查文件。
    LaunchedEffect(url) {
        delay(8_000)
        if (!playback.prepared && playback.errorText == null) {
            // task: mediainfo-sheet-crashlog —— LaunchedEffect 不是 composable 作用域，用 Context 取词。
            playback.errorText = context.getString(R.string.mis_video_error_unreadable)
        }
    }

    // 控制栏自动淡出
    LaunchedEffect(controlsVisible, playback.playing, autoHideMillis) {
        if (controlsVisible && playback.playing && autoHideMillis > 0) {
            delay(autoHideMillis)
            controlsVisible = false
        }
    }

    // r675（用户拍板）：画面吃满可用高度，控制栏**浮在画面底部**并再按 controlsBottomInset
    // 上移，让开查看器底部的「恢复 / 删除」操作行 —— 视频不缩小，进度条也不再被遮。
    // 高度仍然自己算：内层无界高度会算成 0（旧版实测踩过），且 View 必须与视频同比例，
    // 否则详情抽屉压小可用高度后画面会跑左上角。
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(bottom = bottomInset),
        contentAlignment = Alignment.Center
    ) {
        // r759（用户报障「横版视频的进度条遮挡视频」）：宽 > 高（横版）时，控制栏放到
        // **画面下方**的黑色留白里；竖版保持 r675 拍板的「浮在画面底部」不动（用户明确要求）。
        // 高度仍然自己算：内层无界高度会算成 0（旧版实测踩过），且 View 必须与视频同比例，
        // 否则详情抽屉压小可用高度后画面会跑左上角。
        val videoAspect = if (playback.aspectRatio > 0f) playback.aspectRatio else 16f / 9f
        val isLandscapeVideo = videoAspect > 1f
        val controlsReserve = if (isLandscapeVideo) VIDEO_CONTROLS_RESERVE else 0.dp
        val availableHeight = (maxHeight - controlsReserve).coerceAtLeast(0.dp)
        var videoWidth = maxWidth
        var videoHeight = maxWidth / videoAspect
        if (videoHeight > availableHeight) {
            videoHeight = availableHeight.coerceAtLeast(0.dp)
            videoWidth = availableHeight * videoAspect
        }

        // 画面本体：点一下切控制栏显隐。两套版式共用这一块，抽成 lambda 免得抄两遍
        // （横版/竖版只是控制栏的落点不同，画面与手势一模一样）。
        // r846：解码面换成 Media3 的 PlayerView（关掉自带控制栏）；缩放用 FIT 而不是卡片的 ZOOM ——
        // 查看器不能裁掉视频内容，容器已按真实比例算好尺寸，两者比例一致时填满且不裁。
        val videoCanvas: @Composable () -> Unit = {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { controlsVisible = !controlsVisible }
                    },
                contentAlignment = Alignment.Center
            ) {
                VideoRenderSurface(
                    player = playback.player,
                    modifier = Modifier.fillMaxSize(),
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                )
                playback.errorText?.let {
                    Text(
                        stringResource(R.string.mis_video_error_prefix, it),
                        color = LqViewerTone.Danger,
                        fontSize = LqFont.Caption,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        // 控制栏本体：播放中 3 秒淡出，点画面再出现。
        // r759：落点交给调用方（横版=画面下方的一条，竖版=画面底部浮层），栏体本身一份实现。
        val controlsBar: @Composable (Modifier) -> Unit = { barModifier ->
            androidx.compose.animation.AnimatedVisibility(
                visible = controlsVisible && showControls,
                modifier = barModifier,
                enter = fadeIn(tween(150)) + slideInVertically(tween(150)) { it },
                exit = fadeOut(tween(200)) + slideOutVertically(tween(200)) { it }
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(LqViewerTone.ControlsGradientStart, LqViewerTone.ControlsGradientEnd)
                            )
                        )
                        .padding(start = 14.dp, end = 10.dp, top = 4.dp, bottom = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButtonBox(
                            onClick = {
                                playback.togglePlay()
                                controlsVisible = true
                            }
                        ) {
                            Icon(
                                if (playback.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (playback.playing) {
                                    stringResource(R.string.mis_cd_pause)
                                } else {
                                    stringResource(R.string.mis_cd_play)
                                },
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Text(
                            MediaInfoBuilders.formatDuration(playback.positionMs) ?: "00:00",
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = LqFont.Micro,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        VideoProgressBar(
                            positionMs = playback.positionMs,
                            durationMs = playback.durationMs,
                            bufferedMs = playback.bufferedMs,
                            modifier = Modifier.weight(1f),
                            onSeek = { fraction ->
                                // r846：Media3 的 seekTo 收 Long（VideoView 是 Int），长视频不会溢出。
                                val target = (playback.durationMs * fraction).toLong().coerceAtLeast(0L)
                                playback.seekTo(target)
                                controlsVisible = true
                            }
                        )
                        Text(
                            MediaInfoBuilders.formatDuration(playback.durationMs) ?: "00:00",
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = LqFont.Micro,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        // r846（用户拍板 0.5 / 1 / 1.5 / 2）：倍速按钮，点一下切下一档，
                        // 按钮上直接显示当前速率（不弹菜单，控制栏只有 30dp 高，弹层会盖住画面）。
                        IconButtonBox(
                            onClick = {
                                playback.cycleSpeed()
                                controlsVisible = true
                            }
                        ) {
                            val speedContentDescription =
                                stringResource(R.string.mis_cd_playback_speed, playback.speed)
                            Text(
                                text = "${playback.speed}×",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = LqFont.Micro,
                                modifier = Modifier.semantics {
                                    // task: mediainfo-sheet-crashlog —— semantics 块不是 composable，
                                    // 文案在其外层（IconButtonBox 的 content 是 @Composable）取好。
                                    contentDescription = speedContentDescription
                                }
                            )
                        }
                        trailing?.invoke()
                        if (onRequestFullscreen != null) {
                            IconButtonBox(onClick = onRequestFullscreen) {
                                Icon(
                                    Icons.Filled.Fullscreen,
                                    contentDescription = stringResource(R.string.mis_cd_fullscreen),
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isLandscapeVideo) {
            // 横版：画面在上、控制栏紧跟其下，整体在可用区域里居中 —— 进度条不再压住画面。
            // r761（用户报障「进度条显示/隐藏会让视频一上一下」）：控制栏的**占位恒定**。
            // 以前把栏直接当 Column 的第二个子项，栏一淡出高度就没了 ⇒ Column 重新居中 ⇒ 画面跟着上下跳。
            // 现在给它一条固定高的卡槽（VIDEO_CONTROLS_RESERVE，与上面扣掉的高度同源），栏只在槽里淡入淡出。
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.width(videoWidth).height(videoHeight)) { videoCanvas() }
                Box(
                    modifier = Modifier
                        .width(videoWidth)
                        .height(VIDEO_CONTROLS_RESERVE),
                    contentAlignment = Alignment.TopCenter
                ) {
                    controlsBar(Modifier.fillMaxWidth())
                }
            }
        } else {
            // 竖版：维持 r675 拍板 —— 控制栏浮在画面底部，再按 controlsBottomInset 让开底部操作行。
            Box(Modifier.width(videoWidth).height(videoHeight)) {
                videoCanvas()
                controlsBar(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = controlsBottomInset)
                )
            }
        }
    }
}

@Composable
private fun IconButtonBox(
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(LqRadius.MicroChip))
            .background(Color.White.copy(alpha = 0.07f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** 自绘进度条：金色已播、白色缓冲、可拖动。比 Material Slider 更矮，不抢画面。 */
@Composable
private fun VideoProgressBar(
    positionMs: Long,
    durationMs: Long,
    bufferedMs: Long,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val fraction = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val buffered = if (durationMs > 0) (bufferedMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val animated by animateFloatAsState(fraction, tween(120), label = "progress")
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val shown = dragFraction ?: animated
    var widthPx by remember { mutableFloatStateOf(0f) }

    Box(
        modifier
            .height(28.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (durationMs > 0 && widthPx > 0f) {
                            dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                        }
                    },
                    onDragEnd = {
                        dragFraction?.let(onSeek)
                        dragFraction = null
                    },
                    onDragCancel = { dragFraction = null }
                ) { change, _ ->
                    if (durationMs > 0 && widthPx > 0f) {
                        dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                    }
                    change.consume()
                }
            }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .align(Alignment.CenterStart)
                .clip(RoundedCornerShape(LqRadius.Bar))
                .background(Color.White.copy(alpha = 0.16f))
        )
        Box(
            Modifier
                .fillMaxWidth(buffered)
                .height(4.dp)
                .align(Alignment.CenterStart)
                .clip(RoundedCornerShape(LqRadius.Bar))
                .background(Color.White.copy(alpha = 0.24f))
        )
        Box(
            Modifier
                .fillMaxWidth(shown)
                .height(4.dp)
                .align(Alignment.CenterStart)
                .clip(RoundedCornerShape(LqRadius.Bar))
                .background(LqViewerTone.Accent)
        )
        if (widthPx > 0f) {
            Box(
                Modifier
                    .offset { IntOffset((shown * widthPx).toInt(), 0) }
                    .size(13.dp)
                    .align(Alignment.CenterStart)
                    .clip(GlassShape.Pill)
                    .background(Color.White)
            )
        }
    }
}

/**
 * 全屏横屏沉浸：进入时锁定横屏、隐藏系统栏；退出恢复。
 *
 * 用 Activity 的 requestedOrientation + WindowInsetsController，而不是另起 Activity ——
 * 视频是远端流，换 Activity 会把播放器重建、进度清零。
 * NAS 查看器跑在 Dialog 里，隐藏系统栏必须作用在 Dialog 自己的窗口上。
 */
@Composable
fun LandscapeFullscreenEffect(enabled: Boolean) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context.findActivity()
    DisposableEffect(enabled, activity) {
        val window = dialogWindowOf(view) ?: activity?.window ?: return@DisposableEffect onDispose {}
        val originalOrientation = activity?.requestedOrientation
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        if (enabled) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        onDispose {
            if (originalOrientation != null) activity.requestedOrientation = originalOrientation
            controller.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }
}

/** 从 Compose 的 View 往上找 Dialog 的窗口；普通页面返回 null。 */
private fun dialogWindowOf(view: android.view.View): android.view.Window? {
    var parent: android.view.ViewParent? = view.parent
    while (parent != null) {
        if (parent is androidx.compose.ui.window.DialogWindowProvider) return parent.window
        parent = parent.parent
    }
    return null
}

/**
 * [InfoText] 的唯一解析点。
 *
 * 模型（`MediaInfoBuilders`）是纯函数、拿不到 Context，只存资源键；Context 只在这一层存在。
 * task: mediainfo-i18n
 */
@Composable
private fun infoText(text: InfoText): String = when (text) {
    is InfoText.Literal -> text.text
    is InfoText.Res -> stringResource(text.resId)
}

/** 摘要这类多段文字用「 · 」连接（原先在 builder 里拼好，迁资源后必须在这一层拼）。 */
@Composable
private fun joinedInfoText(parts: List<InfoText>): String = parts.map { infoText(it) }.joinToString(" · ")
