package com.tabula.v3.permission

import com.tabula.v3.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPermissionPolicyTest {

    /** Android 13 以下通知默认就开着，没有运行时权限这回事，入口不该出现。 */
    @Test
    fun entryOnlyExistsFromAndroid13() {
        assertFalse(NotificationPermissionPolicy.entryVisible(32))
        assertTrue(NotificationPermissionPolicy.entryVisible(33))
        assertTrue(NotificationPermissionPolicy.entryVisible(36))
    }

    /** task: i18n-batch —— 文案迁 strings_i18n_tail4.xml，纯策略只回资源键。 */
    @Test
    fun statusTextTellsGrantedFromDenied() {
        assertEquals(R.string.notif_perm_granted, NotificationPermissionPolicy.statusTextRes(granted = true))
        assertEquals(R.string.notif_perm_denied, NotificationPermissionPolicy.statusTextRes(granted = false))
    }

    /** 一次都没问过：只能走系统授权弹框，去设置页反而绕远。 */
    @Test
    fun neverAskedOpensTheSystemDialog() {
        assertEquals(
            NotificationPermissionPolicy.Action.REQUEST_DIALOG,
            NotificationPermissionPolicy.actionFor(
                granted = false, askedBefore = false, shouldShowRationale = false
            )
        )
    }

    /** 拒过一次但系统还允许再弹：仍然弹框。 */
    @Test
    fun askedOnceButStillDialogableOpensTheDialogAgain() {
        assertEquals(
            NotificationPermissionPolicy.Action.REQUEST_DIALOG,
            NotificationPermissionPolicy.actionFor(
                granted = false, askedBefore = true, shouldShowRationale = true
            )
        )
    }

    /**
     * 永久拒绝后再 launch 系统一声不响 —— 这正是 r243「点了没反应」的形状。
     * 必须改送系统通知设置页。
     */
    @Test
    fun permanentlyDeniedGoesToSystemSettingsInsteadOfSilentlyDoingNothing() {
        assertEquals(
            NotificationPermissionPolicy.Action.SYSTEM_SETTINGS,
            NotificationPermissionPolicy.actionFor(
                granted = false, askedBefore = true, shouldShowRationale = false
            )
        )
    }

    /** 已开启时点进来是为了能关掉，弹框在已授权状态下不会出现。 */
    @Test
    fun alreadyGrantedGoesToSystemSettingsSoItCanBeTurnedOff() {
        assertEquals(
            NotificationPermissionPolicy.Action.SYSTEM_SETTINGS,
            NotificationPermissionPolicy.actionFor(
                granted = true, askedBefore = true, shouldShowRationale = false
            )
        )
    }
}