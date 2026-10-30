package com.tabula.v3

import android.app.Application
import coil.Coil
import com.tabula.v3.di.CoilSetup

/**
 * Tabula Application
 *
 * 初始化全局单例配置
 */
class TabulaApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // 先装崩溃记录，后面任何初始化炸了都留得下痕迹
        com.liangqing.photos.app.CrashLog.install(this)
        // 上次崩在启动路径上时，把那个开关关掉，否则 App 永远进不去、日志也读不到
        recoveredAfterCrash = com.liangqing.photos.app.CrashLog.recoverUnbootableState(this)

        // 设置全局 Coil ImageLoader
        Coil.setImageLoader(CoilSetup.getImageLoader(this))
    }

    companion object {
        /** 供界面提示"为了恢复启动，已自动关闭地点显示"。 */
        var recoveredAfterCrash: Boolean = false
            private set
    }
}
