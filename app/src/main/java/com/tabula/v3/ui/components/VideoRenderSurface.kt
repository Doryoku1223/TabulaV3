package com.tabula.v3.ui.components

import android.content.Context
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/**
 * r846：Media3 的渲染面。
 *
 * 用官方 `PlayerView` 但**关掉它自带的控制栏**（`useController = false`）—— App 的播放控制栏
 * 是自绘的（r675/r759 拍板的横竖版落点），交给 PlayerView 会多出一条浮层进度条，正是当初
 * 用户报障「进度条遮挡视频」的东西。
 *
 * [resizeMode] 默认 `RESIZE_MODE_ZOOM`（= centerCrop）：牌堆卡片是 3:4、视频常是 16:9，
 * 必须盖满卡片而不是留黑边。旧版为这件事手写过 `fitCover()` 改 layoutParams，现在由
 * PlayerView 自己算，代码更少也不会跟比例回调赛跑。
 */
@Composable
@androidx.annotation.OptIn(UnstableApi::class)
internal fun VideoRenderSurface(
    player: Player?,
    modifier: Modifier = Modifier,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            PassthroughFrame(context).apply {
                addView(
                    PlayerView(context).apply {
                        useController = false
                        this.resizeMode = resizeMode
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    }
                )
            }
        },
        update = { frame ->
            // 每帧重设同一个 player 是幂等的；换来的是不必在组合里维护 View 引用。
            (frame.getChildAt(0) as? PlayerView)?.player = player
        },
        onRelease = { frame ->
            // 先摘引用再让外部 release：PlayerView 拿着已释放的 player 会持续报错。
            (frame.getChildAt(0) as? PlayerView)?.player = null
        }
    )
}

/**
 * 一律不碰触摸的容器。
 *
 * 必须重写 `dispatchTouchEvent` 而不是只重写 `onTouchEvent`：ViewGroup 的 dispatch 会把事件
 * 转给子 View（PlayerView 里的 SurfaceView 会自己接下来），只要有任何子孙消费，Compose 就把
 * 这一整块判给 interop view，牌堆的左右滑随即失效（实测过，光靠 `pointerInteropFilter { false }`
 * 不够）。这里从最外层直接返回 false，事件才会回到 Compose 的手势识别器。
 *
 * 牌堆卡片与查看器共用这一份 —— 两处此前各写了一个同名类，改一处漏一处。
 */
internal class PassthroughFrame(context: Context) : FrameLayout(context) {

    init {
        isClickable = false
        isFocusable = false
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean = false

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean = false

    // 本类刻意不消费触摸（否则牌堆的滑动会失效），不是漏写 performClick。
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = false
}
