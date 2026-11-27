package com.tabula.v3.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.tabula.v3.MainActivity
import com.tabula.v3.R
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.data.repository.LocalImageRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

/**
 * Tabula 桌面小组件
 * 
 * 显示相册中待整理的照片数量，并提供快捷入口
 */
class TabulaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        // 更新所有小组件实例
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onEnabled(context: Context) {
        // 小组件首次添加时调用
    }

    override fun onDisabled(context: Context) {
        // 最后一个小组件被移除时调用
    }

    companion object {
        // 有趣的提示语列表（task: grouping-onboarding-widget-i18n）
        // 只存资源 id：RemoteViews 的文字在有 Context 的地方取，语言跟随启动器 locale。
        private val MOTIVATIONAL_MESSAGES = intArrayOf(
            R.string.widget_motivational_1,
            R.string.widget_motivational_2,
            R.string.widget_motivational_3,
            R.string.widget_motivational_4,
            R.string.widget_motivational_5,
            R.string.widget_motivational_6,
            R.string.widget_motivational_7,
            R.string.widget_motivational_8
        )

        /**
         * 更新单个小组件
         */
        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            CoroutineScope(Dispatchers.IO).launch {
                val repository = LocalImageRepository(context)
                val preferences = AppPreferences.getInstance(context)
                
                val imageCount = repository.getAllImages().size
                val lastKnownCount = preferences.lastKnownImageCount
                val hasNewImages = imageCount > lastKnownCount && lastKnownCount > 0
                
                // 保存当前数量
                preferences.lastKnownImageCount = imageCount
                
                withContext(Dispatchers.Main) {
                    val views = RemoteViews(context.packageName, R.layout.widget_tabula)
                    
                    // 格式化数字（添加千分位）
                    val formattedCount = NumberFormat.getNumberInstance(Locale.getDefault())
                        .format(imageCount)
                    
                    views.setTextViewText(R.id.widget_count, formattedCount)
                    
                    // 根据状态设置不同的提示语
                    val (description, cta) = when {
                        hasNewImages -> {
                            val newCount = imageCount - lastKnownCount
                            context.getString(R.string.widget_desc_new, newCount) to
                                context.getString(R.string.widget_cta_new)
                        }
                        imageCount == 0 -> {
                            context.getString(R.string.widget_desc_empty) to
                                context.getString(R.string.widget_cta_empty)
                        }
                        imageCount < 100 -> {
                            context.getString(R.string.widget_desc_photos) to
                                context.getString(R.string.widget_cta_tidy)
                        }
                        else -> {
                            context.getString(R.string.widget_desc_pending) to
                                context.getString(MOTIVATIONAL_MESSAGES.random())
                        }
                    }
                    
                    views.setTextViewText(R.id.widget_description, description)
                    views.setTextViewText(R.id.widget_cta, cta)
                    
                    // 设置点击事件 - 打开主应用
                    val intent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val pendingIntent = PendingIntent.getActivity(
                        context,
                        appWidgetId,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_count, pendingIntent)
                    views.setOnClickPendingIntent(R.id.widget_cta, pendingIntent)
                    
                    // 更新小组件
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            }
        }

        /**
         * 手动触发所有小组件更新
         */
        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, TabulaWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            
            for (appWidgetId in appWidgetIds) {
                updateAppWidget(context, appWidgetManager, appWidgetId)
            }
        }
    }
}
