package com.liangqing.photos.ui

import android.graphics.Bitmap
import androidx.core.net.toUri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liangqing.photos.deck.DeckMedia
import com.liangqing.photos.deck.DeckSource
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.theme.LqSurfaceTone
import com.tabula.v3.ui.theme.TabulaColors

/**
 * 牌堆里的 NAS 卡片。
 *
 * 与 [com.tabula.v3.ui.components.ImageCard] 并列而不是改造它：那个组件吃的是本机 `ImageFile`，
 * 而 NAS 条目只有远端路径 —— 硬塞会让 `uri`/`id` 这些字段含义漂移，后面每处用到它们的地方都要重想。
 *
 * **先手机后 NAS**：手机照片照常立刻可用，NAS 卡片在这一侧按需加载缩略图（取头部先出半张、
 * 再换完整图），命中内存缓存时接近本地。加载失败的格子只显示占位图标，不阻塞整理。
 */
@Composable
fun NasDeckCard(
    item: DeckMedia,
    /** 取远端 URL / 鉴权头。传回调而不是 VM：卡片只负责画一张图，不该知道同步状态机。 */
    urlFor: (String) -> String,
    authHeader: () -> String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    elevation: Dp = 8.dp,
    /** 卡片底部的两行元数据。 */
    metadataLines: Pair<String?, String?> = null to null,
    /** r719（用户拍板 A1）：图/视频帧加载后回传实测宽高比——NAS 条目没有宽高列，
     *  「自适应卡片样式」只能靠这一步实测（手机卡走 ImageFile 的宽高列）。 */
    onAspectRatio: ((Float) -> Unit)? = null
) {
    // 与 NasDeckPlace 同一条：回调参数不能直接进 LaunchedEffect。
    val latestUrlFor by androidx.compose.runtime.rememberUpdatedState(urlFor)
    val latestAuth by androidx.compose.runtime.rememberUpdatedState(authHeader)
    val targetPx = with(LocalDensity.current) { 360.dp.toPx().toInt() }
    var frame by remember(item.key) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(item.key) { mutableStateOf(true) }

    // r658（用户报障：整理「手机独有」时牌堆全是黑卡，一张图都不显示）：
    // 手机独有条目**没有 NAS 副本**（`nasPaths` 为空），原来这里直接 return，卡片只剩
    // `LqSurfaceTone.PhotoBackdrop` 的黑底 + 占位图标。改成退回本机取图 —— 缩略图与手机牌堆同源
    // （`ContentResolver.loadThumbnail`），视频同样取首帧。
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(item.key) {
        val path = item.primaryNasPath
        if (path == null) {
            val localUri = item.phoneUris.firstOrNull()
            frame = if (localUri != null) {
                withContext(Dispatchers.IO) { loadLocalCardThumbnail(context, localUri, targetPx) }
            } else {
                null
            }
            loading = false
            return@LaunchedEffect
        }
        val url = latestUrlFor(path)
        val auth = latestAuth()
        // **不取头部当画面**。牌堆一次只显示一张，省这点流量不值当；而截断的 JPEG
        // 解出来是"上半张 + 下半部全黑"（实测），配上 Crop 就成了整张卡片下半截发黑、
        // 元数据悬在空处 —— 与本机卡片满版铺开的观感完全对不上。
        // 网格里可以两段加载（一屏十几格，先出个占位有意义），这里不行。
        frame = withContext(Dispatchers.IO) {
            if (item.isVideo) {
                loadVideoFrame(url, auth, targetPx)
            } else {
                loadImageThumbnail(url, auth, targetPx, prefixOnly = false)
            }
        }
        loading = false
        frame?.let { bmp ->
            if (bmp.height > 0) {
                onAspectRatio?.invoke(bmp.width.toFloat() / bmp.height.toFloat())
            }
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(LqSurfaceTone.PhotoBackdrop),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = frame
        when {
            bitmap != null -> Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    if (item.isVideo) Icons.Outlined.PlayCircleOutline else Icons.Outlined.BrokenImage,
                    contentDescription = null,
                    tint = LqColor.secondaryText(),
                    modifier = Modifier.size(30.dp)
                )
                if (loading) {
                    Text(
                        stringResource(R.string.nas_deck_loading),
                        color = LqColor.secondaryText(),
                        fontSize = LqFont.Micro,
                        modifier = Modifier.padding(top = 44.dp)
                    )
                } else {
                    // r666（用户：「牌堆里有黑色不显示的照片」）：加载失败要说清楚是「无法预览」，
                    // 不能只剩一块近黑底 —— 0 字节文件 / 远端抽帧失败都属于这一类。
                    Text(
                        stringResource(R.string.nas_deck_preview_unavailable),
                        color = LqColor.secondaryText(),
                        fontSize = LqFont.Micro,
                        modifier = Modifier.padding(top = 44.dp)
                    )
                }
            }
        }

        // 来源角标：必须一眼看出"这一张动的是 NAS"，否则会误以为删的是手机上的那张。
        Row(
            Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(LqRadius.Inset))
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.CloudQueue,
                contentDescription = null,
                tint = TabulaColors.EyeGold,
                modifier = Modifier.size(11.dp)
            )
            androidx.compose.foundation.layout.Spacer(Modifier.size(4.dp))
            // 角标里带上"上滑做什么"：本机卡片页底部没有手势提示行，NAS 页也不该多一行；
            // 但这里上滑按来源分派（隔离区是**放回**，不是再删一次），不写出来就看不出动的是哪一侧。
            Text(
                text = stringResource(
                    R.string.nas_deck_source_badge,
                    stringResource(sourceLabelRes(item.source)),
                    // task: deckdisposal-i18n —— 短文案也走资源，不再拼硬编码中文。
                    stringResource(com.liangqing.photos.deck.DeckDisposal.shortLabelResFor(item.source))
                ),
                color = TabulaColors.EyeGold,
                fontSize = LqFont.Micro,
                fontWeight = FontWeight.Medium
            )
        }

        val (line1, line2) = metadataLines
        // r943 同口径（本机卡 r942 已修，这处是同病）：320dp + 系统字号 2.0 下，卡片扣掉外层
        // 24dp×2 内边距、0.85 宽比、14dp×2 文字内边距后，可用文本宽只剩约 203dp，而
        // 「2026-11-25 21:03」按 15sp×2.0 单行就要约 202dp —— 正好卡在边界上，实测被省略成
        // 「2026-11-25 2…」。只给第一行一个「随 fontScale 反向收缩、夹在 [Micro, Body]」的字号：
        // 物理字号不再跟着翻倍。1.0 档 15/1.0 夹回 15sp ⇒ 与改动前逐像素一致；2.0 档落到 11sp。
        // 第二行不动：它本来就是 Micro（已是下限），套同一公式得 max(11, 11/2)=11sp，等价于不改。
        val metaFontScale = LocalDensity.current.fontScale
        val line1Size = (LqFont.Body.value / metaFontScale)
            .coerceIn(LqFont.Micro.value, LqFont.Body.value).sp
        if (!line1.isNullOrEmpty() || !line2.isNullOrEmpty()) {
            // 字号与内边距逐条对齐本机 ImageCard（Body Medium / Micro 72% 白，14dp 左右、22dp 上）。
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)))
                    )
                    .padding(start = 14.dp, end = 14.dp, top = 22.dp, bottom = 12.dp)
            ) {
                line1?.let {
                    Text(it, color = Color.White, fontSize = line1Size, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                line2?.let {
                    Text(it, color = Color.White.copy(alpha = 0.72f), fontSize = LqFont.Micro, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/**
 * 本机缩略图（手机独有 / 大小不同那侧的手机副本）。失败返回 null，卡片退回占位图标。
 *
 * 视频走 `MediaMetadataRetriever` 取一帧：`loadThumbnail` 对部分视频（无内嵌缩略图、
 * 编码特殊）会直接抛异常 —— 实机上就是那张「2026-09-01 · front」的前置摄像头视频，
 * 卡片只剩黑底 + 播放图标（用户报障的黑卡就是它）。
 */
private suspend fun loadLocalCardThumbnail(
    context: android.content.Context,
    uriString: String,
    targetPx: Int
): Bitmap? {
    val uri = uriString.toUri()
    val fromMediaStore = runCatching {
        context.contentResolver.loadThumbnail(uri, android.util.Size(targetPx, targetPx), null)
    }.getOrNull()
    if (fromMediaStore != null) return fromMediaStore

    // r753：视频首帧走共享 VideoPoster（缓存 + 降采样），调用方已在 IO 协程里。
    return com.tabula.v3.ui.util.VideoPoster.load(context, uri)
}

// task: grouping-deck-i18n —— 来源角标文案走资源（中英见 strings_grouping.xml）。
private fun sourceLabelRes(source: DeckSource): Int = when (source) {
    DeckSource.NAS_ONLY -> R.string.nas_deck_source_nas_only
    DeckSource.PHONE_ONLY -> R.string.nas_deck_source_phone_only
    DeckSource.SIZE_MISMATCH -> R.string.nas_deck_source_size_mismatch
    DeckSource.QUARANTINE -> R.string.nas_deck_source_quarantine
    DeckSource.LOCAL -> R.string.nas_deck_source_local
}
