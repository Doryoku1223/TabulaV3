package com.tabula.v3.ui.screens

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.util.Log
import android.widget.Toast
import com.tabula.v3.R
import com.tabula.v3.widget.TabulaWidgetProvider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.theme.LqIconTint
import com.tabula.v3.ui.theme.LqColor

/**
 * 小组件添加引导底部弹窗
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WidgetGuideBottomSheet(
    onDismiss: () -> Unit,
    containerColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color
) {
    val context = LocalContext.current
    val isColorOSDevice = isColorOS()
    val isDarkTheme = LocalIsDarkTheme.current
    val isLiquidGlassEnabled = LocalLiquidGlassEnabled.current
    
    // 液态玻璃模式下使用更不透明的背景
    val effectiveContainerColor = if (isLiquidGlassEnabled) {
        // r972：两档面就是卡片面 / 页面底色（逐位同值），只叠一个 95% 不透明度。
        if (isDarkTheme) LqColor.card(true).copy(alpha = 0.95f)
        else LqColor.background(false).copy(alpha = 0.95f)
    } else {
        containerColor
    }
    
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = effectiveContainerColor,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            // 标题
            Text(
                text = stringResource(R.string.wg_title),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = textColor,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            // ColorOS 设备提示
            if (isColorOSDevice) {
                Text(
                    text = stringResource(R.string.wg_coloros_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = LqIconTint.Orange,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }
            
            // 非 ColorOS 设备显示自动添加按钮
            if (!isColorOSDevice) {
                WidgetGuideButton(
                    title = stringResource(R.string.wg_auto_add_title),
                    subtitle = stringResource(R.string.wg_auto_add_subtitle),
                    accentColor = accentColor,
                    textColor = textColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        tryRequestPinWidget(context, onDismiss)
                    }
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // 打开小组件选择器
                WidgetGuideButton(
                    title = stringResource(R.string.wg_open_picker_title),
                    subtitle = stringResource(R.string.wg_open_picker_subtitle),
                    accentColor = LqIconTint.Indigo,
                    textColor = textColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        tryOpenWidgetPicker(context, onDismiss)
                    }
                )
                
                Spacer(modifier = Modifier.height(20.dp))
                
                Text(
                    text = stringResource(R.string.wg_fallback_intro),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = textColor,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            } else {
                Text(
                    text = stringResource(R.string.wg_manual_intro),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = textColor,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
            
            // 步骤说明 - ColorOS 特定
            val steps = if (isColorOSDevice) {
                listOf(
                    stringResource(R.string.wg_step_coloros_1),
                    stringResource(R.string.wg_step_coloros_2),
                    stringResource(R.string.wg_step_coloros_3),
                    stringResource(R.string.wg_step_coloros_4, stringResource(R.string.widget_name)),
                    stringResource(R.string.wg_step_coloros_5)
                )
            } else {
                listOf(
                    stringResource(R.string.wg_step_generic_1),
                    stringResource(R.string.wg_step_generic_2),
                    stringResource(R.string.wg_step_generic_3, stringResource(R.string.widget_name))
                )
            }
            
            steps.forEach { step ->
                Text(
                    text = step,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 8.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 关闭按钮
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(LqRadius.Tile))
                    .background(accentColor.copy(alpha = 0.15f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        HapticFeedback.lightTap(context)
                        onDismiss()
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.wg_done),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = accentColor
                )
            }
        }
    }
}

/**
 * 引导按钮组件
 */
@Composable
private fun WidgetGuideButton(
    title: String,
    subtitle: String,
    accentColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LqRadius.Tile))
            .background(accentColor.copy(alpha = 0.15f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = textColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = textColor.copy(alpha = 0.6f)
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * 检测是否是 ColorOS / OPPO / OnePlus / realme 设备
 */
private fun isColorOS(): Boolean {
    return try {
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        manufacturer.contains("oppo") || 
        manufacturer.contains("oneplus") || 
        manufacturer.contains("realme") ||
        brand.contains("oppo") || 
        brand.contains("oneplus") || 
        brand.contains("realme")
    } catch (e: Exception) {
        false
    }
}

/**
 * 尝试通过系统 API 请求添加小组件
 */
private fun tryRequestPinWidget(context: android.content.Context, onSuccess: () -> Unit) {
    val tag = "WidgetPin"
    
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
        Log.w(tag, "Android 版本低于 8.0，不支持 requestPinAppWidget")
        Toast.makeText(context, context.getString(R.string.wg_toast_unsupported_version), Toast.LENGTH_LONG).show()
        return
    }
    
    // ColorOS 设备对 requestPinAppWidget 支持有问题，直接提示手动添加
    if (isColorOS()) {
        Log.w(tag, "检测到 ColorOS 设备，requestPinAppWidget 可能无效")
        Toast.makeText(context, context.getString(R.string.wg_toast_coloros), Toast.LENGTH_LONG).show()
        return
    }
    
    val appWidgetManager = AppWidgetManager.getInstance(context)
    val widgetComponent = ComponentName(context, TabulaWidgetProvider::class.java)
    
    Log.d(tag, "检查 requestPinAppWidget 支持状态...")
    Log.d(tag, "isRequestPinAppWidgetSupported: ${appWidgetManager.isRequestPinAppWidgetSupported}")
    Log.d(tag, "设备信息: ${Build.MANUFACTURER} / ${Build.BRAND} / ${Build.MODEL}")
    
    if (appWidgetManager.isRequestPinAppWidgetSupported) {
        try {
            Log.d(tag, "调用 requestPinAppWidget...")
            val success = appWidgetManager.requestPinAppWidget(widgetComponent, null, null)
            Log.d(tag, "requestPinAppWidget 返回: $success")
            
            if (success) {
                Toast.makeText(context, context.getString(R.string.wg_toast_confirm_dialog), Toast.LENGTH_LONG).show()
                onSuccess()
            } else {
                Toast.makeText(context, context.getString(R.string.wg_toast_pin_failed), Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Log.e(tag, "requestPinAppWidget 异常: ${e.message}", e)
            Toast.makeText(context, context.getString(R.string.wg_toast_pin_error, "${e.message}"), Toast.LENGTH_LONG).show()
        }
    } else {
        Log.w(tag, "启动器不支持 requestPinAppWidget")
        Toast.makeText(context, context.getString(R.string.wg_toast_launcher_unsupported), Toast.LENGTH_LONG).show()
    }
}

/**
 * 尝试打开系统小组件选择器
 */
private fun tryOpenWidgetPicker(context: android.content.Context, onSuccess: () -> Unit) {
    val tag = "WidgetPicker"
    
    Log.d(tag, "设备信息: ${Build.MANUFACTURER} / ${Build.BRAND} / ${Build.MODEL}")
    
    // 获取默认启动器包名
    val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_HOME)
    }
    val defaultLauncher = context.packageManager.resolveActivity(launcherIntent, 0)?.activityInfo?.packageName
    Log.d(tag, "默认启动器: $defaultLauncher")
    
    // 构建 Intent 列表
    val intentsToTry = mutableListOf<Intent>()
    
    // 1. 根据默认启动器动态添加 Intent
    defaultLauncher?.let { launcher ->
        // 常见的小组件选择器 Activity 名称
        val widgetActivities = listOf(
            "$launcher.widget.WidgetContainerActivity",
            "$launcher.widget.WidgetPickerActivity",
            "$launcher.WidgetPicker",
            "$launcher.widget.WidgetsFullSheet",
            "com.android.launcher3.widget.WidgetsFullSheet",
            "com.android.launcher3.WidgetPicker"
        )
        widgetActivities.forEach { activityName ->
            intentsToTry.add(Intent().apply {
                setClassName(launcher, activityName)
            })
        }
    }
    
    // 2. ColorOS / OPPO 特定
    if (isColorOS()) {
        intentsToTry.addAll(listOf(
            // ColorOS 14+ 卡片中心
            Intent().apply {
                setClassName("com.heytap.cardcenter", "com.heytap.cardcenter.ui.CardCenterActivity")
            },
            Intent().apply {
                setClassName("com.heytap.cardcenter", "com.heytap.cardcenter.MainActivity")
            },
            // OPPO Launcher
            Intent().apply {
                setClassName("com.oppo.launcher", "com.oppo.launcher.widget.WidgetContainerActivity")
            },
            Intent().apply {
                setClassName("com.oppo.launcher", "com.oppo.launcher.WidgetPicker")
            },
            // com.android.launcher（ColorOS 定制）
            Intent().apply {
                setClassName("com.android.launcher", "com.android.launcher.widget.WidgetContainerActivity")
            },
            Intent().apply {
                setClassName("com.android.launcher", "com.android.launcher.widget.WidgetPickerActivity")
            },
            Intent().apply {
                setClassName("com.android.launcher", "com.android.launcher.WidgetPicker")
            },
            Intent().apply {
                setClassName("com.android.launcher", "com.oppo.launcher.widget.WidgetContainerActivity")
            }
        ))
    }
    
    // 3. 其他厂商启动器
    intentsToTry.addAll(listOf(
        // MIUI
        Intent().apply {
            setClassName("com.miui.home", "com.miui.home.launcher.widget.WidgetPickerActivity")
        },
        // 华为 EMUI / HarmonyOS
        Intent().apply {
            setClassName("com.huawei.android.launcher", "com.huawei.android.launcher.widgetmanager.WidgetManagerActivity")
        },
        // 三星 One UI
        Intent().apply {
            setClassName("com.sec.android.app.launcher", "com.android.launcher3.widget.WidgetsFullSheet")
        },
        // Pixel Launcher
        Intent().apply {
            setClassName("com.google.android.apps.nexuslauncher", "com.android.launcher3.widget.WidgetsFullSheet")
        },
        // 通用 AOSP Launcher3
        Intent().apply {
            setClassName("com.android.launcher3", "com.android.launcher3.widget.WidgetsFullSheet")
        }
    ))
    
    // 4. 尝试启动各个 Intent
    for (intent in intentsToTry) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolveInfo = context.packageManager.resolveActivity(intent, 0)
            if (resolveInfo != null) {
                Log.d(tag, "尝试启动: ${intent.component}")
                context.startActivity(intent)
                Toast.makeText(context, context.getString(R.string.wg_toast_found_in_list, context.getString(R.string.widget_name)), Toast.LENGTH_LONG).show()
                onSuccess()
                return
            } else {
                Log.d(tag, "无法解析: ${intent.component}")
            }
        } catch (e: Exception) {
            Log.d(tag, "Intent 失败: ${intent.component}, 错误: ${e.message}")
        }
    }
    
    // 5. 所有方式都失败，不再跳转到桌面设置，直接提示手动操作
    Log.w(tag, "无法打开小组件选择器，所有 Intent 均失败")
    Toast.makeText(
        context, 
        context.getString(R.string.wg_toast_picker_failed, context.getString(R.string.widget_name)), 
        Toast.LENGTH_LONG
    ).show()
}

