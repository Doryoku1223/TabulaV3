package com.tabula.v3.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r501（P1-5 用户拍板 A）：两级冷却的判定语义。
 *
 * 短戳（-1 = 72 分钟）：批次生成时的「在场戳」，防止「再来一组」秒重复，
 * 未翻到的照片 72 分钟后自动回池。
 * 长戳（7/12/24 天）：不再由批次生成打（原 P1-5 问题），翻过的照片走
 * seen keys（r454）永久排除——这里只验证纯函数对两种 days 值的时长语义。
 */
class PickCooldownTest {

    private val now = 1_700_000_000_000L
    private val hour = 60L * 60 * 1000
    private val day = 24L * hour

    @Test
    fun `未打戳的照片不在冷却期`() {
        assertFalse(AppPreferences.pickInCooldown(0L, 7, now))
    }

    @Test
    fun `长冷却 7 天内仍在冷却`() {
        assertTrue(AppPreferences.pickInCooldown(now - 3 * day, 7, now))
    }

    @Test
    fun `长冷却 7 天后过期`() {
        assertFalse(AppPreferences.pickInCooldown(now - 8 * day, 7, now))
    }

    @Test
    fun `短戳 72 分钟内仍在冷却`() {
        assertTrue(AppPreferences.pickInCooldown(now - hour, AppPreferences.BRIEF_COOLDOWN_DAYS, now))
    }

    @Test
    fun `短戳 72 分钟后过期回池`() {
        assertFalse(
            AppPreferences.pickInCooldown(
                now - AppPreferences.BRIEF_COOLDOWN_MILLIS - 1,
                AppPreferences.BRIEF_COOLDOWN_DAYS,
                now
            )
        )
    }

    @Test
    fun `短戳与长戳时长严格分层`() {
        // 短戳上限（72 分钟）必须远小于最短长冷却（7 天），
        // 保证「在场防重复」与「翻过长冷却」两层不会互相穿透。
        assertTrue(AppPreferences.BRIEF_COOLDOWN_MILLIS < 7 * day)
    }

    @Test
    fun `冷却天数为 0 时立即过期（防御）`() {
        assertFalse(AppPreferences.pickInCooldown(now - 1, 0, now))
    }
}
