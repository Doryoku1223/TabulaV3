package com.tabula.v3.ui.screens

/**
 * 图库「NAS 清单」段头的说明文字，从 DeckScreen 主函数抽出（夜间主题 3，r134）。
 * 纯时间格式化，零 Composable 依赖，有单测钉住"今天只写时刻、更早带日期"的规则。
 * r505（图库优化②用户勾选）：「同步差异 · HH:mm 更新」看不出在说什么——这行报的
 * 本来就是上次扫描/对齐完成的时间，改成直白的「上次扫描 HH:mm」。
 */
internal fun nasSyncNote(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = millis }
    val now = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
    val hm = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(cal.time)
    val sameDay = cal.get(java.util.Calendar.YEAR) == now.get(java.util.Calendar.YEAR) &&
        cal.get(java.util.Calendar.DAY_OF_YEAR) == now.get(java.util.Calendar.DAY_OF_YEAR)
    return if (sameDay) "上次扫描 $hm" else "上次扫描 " +
        java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(cal.time)
}
