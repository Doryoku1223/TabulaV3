package com.tabula.v3.ui.components

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap

/**
 * r472 / iOS 27 N7③「减弱动态效果」全局适配：系统动画缩放全关
 * （ANIMATOR_DURATION_SCALE == 0 且 TRANSITION_ANIMATION_SCALE == 0，
 * 无障碍/开发者选项）⇒ 弹性/缩放动画应换成瞬时或淡入淡出。
 *
 * 读取一次（remember）——设置变化需重启 App 生效，与 iOS Reduce Motion 习惯一致。
 * 全仓 54 处 spring 分批接入（r472 起）；r461 已试点 ModeToggle 滑块。
 */

/** 系统动画是否已被全局关闭（减弱动态）。进程内读一次。 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        val r = context.contentResolver
        Settings.Global.getFloat(r, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f &&
            Settings.Global.getFloat(r, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) == 0f
    }
}
