package com.liangqing.photos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.tabula.v3.ui.components.LivePhotoMiniBadge
import com.tabula.v3.ui.theme.LqFont
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * r543：截图回归（Roborazzi）可行性验证 —— **不是**正式 golden 断言。
 *
 * 只回答一个问题：JVM 上跑 Robolectric NATIVE 渲染时，**中文会不会变成方块**。
 * 若中文正常，下一轮再把设置页 / 四清单页接进来做真正的 golden 对比；
 * 若中文是方块，这条路对本项目价值大打折扣（全站中文 UI），需换方案（打进测试字体或放弃）。
 *
 * 同时顺带验证两件项目特有的东西：
 * - 自绘徽标 [LivePhotoMiniBadge]（纯 Canvas，两层 CircleShape）能否被正确栅格化；
 * - LqFont 档位在 JVM 渲染下是否与真机同量级（不做像素断言，只看观感）。
 *
 * 产物：`app/build/outputs/roborazzi/r543_cjk_smoke.png`
 * 跑法：`./gradlew :app:testDebugUnitTest --tests "*ScreenshotSmokeTest*" -Proborazzi.test.record=true`
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotSmokeTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun chineseAndBadgesRender() {
        compose.setContent {
            MaterialTheme {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFFF5F6F8))
                        .padding(24.dp)
                ) {
                    Text(
                        text = "两清 · 中文渲染验证",
                        fontSize = LqFont.Title,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1C1C1E)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "相机 12 项 · 隔离区 5 项 · 大小不同 1 项",
                        fontSize = LqFont.Caption,
                        color = Color(0xFF6B7280)
                    )
                    Spacer(Modifier.height(20.dp))

                    // 徽标 / 文字签并排：与 r542 统一后的宫格完全同款
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LivePhotoMiniBadge()
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "HDR",
                            color = Color.White,
                            fontSize = LqFont.Micro,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "录屏",
                            color = Color.White,
                            fontSize = LqFont.Micro,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(Modifier.height(20.dp))
                    // 玻璃卡片底：与 glassCardSurface 同色阶，验证圆角 + 半透明白在 JVM 下是否正常
                    Column(
                        Modifier
                            .size(width = 320.dp, height = 96.dp)
                            .background(Color.White.copy(alpha = 0.46f), RoundedCornerShape(20.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "设置 · 浏览体验",
                            fontSize = LqFont.Body,
                            color = Color(0xFF1C1C1E)
                        )
                        Text(
                            text = "随机漫步 / 已看过的照片 0 张",
                            fontSize = LqFont.Micro,
                            color = Color(0xFF6B7280)
                        )
                    }
                }
            }
        }

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r543_cjk_smoke.png")
    }
}
