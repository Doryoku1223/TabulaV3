package com.liangqing.photos.app

import android.content.Context
import androidx.core.content.edit
import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.nas.NasSchedule
import com.liangqing.photos.nas.NasSchedulePolicy
import com.liangqing.photos.sync.ExecutionCheckpoint
import com.liangqing.photos.sync.NasDeletePolicy
import com.liangqing.photos.sync.PhoneDeletePolicy
import com.liangqing.photos.sync.SyncPolicy

/**
 * NAS 连接的设置项。
 *
 * 凭证存放在应用私有 SharedPreferences（沙箱内、不导出）。**密码单独加密**（r834）：
 * 走 [SecretBox]（Android Keystore 里的 AES-256-GCM，密钥不可导出，不引 security-crypto）；
 * 用户名 / 地址 / 路径仍是明文 —— 它们不是秘密，且要能被用户核对。
 * 历史明文在首次读取时自动迁移成密文。
 */
class NasPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var endpoint: String
        get() = prefs.getString(KEY_ENDPOINT, DEFAULT_ENDPOINT)!!
        set(value) = prefs.edit().putString(KEY_ENDPOINT, value.trimEnd('/')).apply()

    var username: String
        get() = prefs.getString(KEY_USERNAME, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_USERNAME, value).apply()

    /**
     * NAS 密码。**落盘是加密的**（r834）：写入走 [SecretBox]，读取时识别 `enc:v1:` 前缀。
     *
     * 迁移：旧版本存的是明文 —— 第一次读到明文就地加密回写（同一个键覆盖），用户无感知。
     * 解不开时（换机 / 备份恢复到新设备，Keystore 密钥不跟机走）返回空串并清掉这条，
     * 让设置页表现成"没配过密码"，用户重填即可，而不是拿一串乱码去连 NAS。
     */
    var password: String
        get() {
            val raw = prefs.getString(KEY_PASSWORD, "").orEmpty()
            if (raw.isEmpty()) return ""
            if (!SecretBox.isEncrypted(raw)) {
                // 旧明文：能加就顺手迁移，加不了（Keystore 不可用）就按原样用，不阻断连接。
                SecretBox.encrypt(raw)?.let { prefs.edit().putString(KEY_PASSWORD, it).apply() }
                return raw
            }
            return SecretBox.decryptIfNeeded(raw) ?: run {
                prefs.edit().remove(KEY_PASSWORD).apply()
                ""
            }
        }
        set(value) {
            // 加密失败退回明文：宁可少一层保护，也不能让用户连不上 NAS。
            val stored = SecretBox.encrypt(value) ?: value
            prefs.edit().putString(KEY_PASSWORD, stored).apply()
        }

    /** 相册备份根，相对共享路径。 */
    var photosBackupRelativePath: String
        get() = prefs.getString(KEY_PHOTOS_PATH, DEFAULT_PHOTOS_PATH)!!
        set(value) = prefs.edit().putString(KEY_PHOTOS_PATH, value.trim('/')).apply()

    /**
     * 隔离区根，**相对共享路径**，而不是相对相册备份根。
     *
     * 之前它挂在备份目录里面（`<备份根>/_liangqing_quarantine`），实测发现极空间的相册 App
     * 会把备份目录整体重新索引，于是"已隔离"的照片又出现在相册里，等于隔离没生效。
     * 用户已把该目录搬到 `临时备份/图片暂存/` 下，所以这里必须能与备份根完全脱钩。
     */
    var quarantineRelativePath: String
        get() = prefs.getString(KEY_QUARANTINE_PATH, DEFAULT_QUARANTINE_PATH)!!
        set(value) = prefs.edit().putString(KEY_QUARANTINE_PATH, value.trim('/')).apply()

    var shareName: String
        get() = prefs.getString(KEY_SHARE_NAME, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_SHARE_NAME, value.trim('/')).apply()

    /**
     * 备份范围：只同步这些手机文件夹（按 RELATIVE_PATH 匹配，统一以 / 结尾）。**空集合 = 全部**。
     *
     * 用户只把部分文件夹备份到了 NAS，不收窄范围的话，没备份过的那一半会永远出现在
     * 「手机独有」里，甚至被当成「NAS 上删过」的来源 —— 清单和同步都不可信。
     */
    var syncFolders: Set<String>
        get() = prefs.getStringSet(KEY_SYNC_FOLDERS, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_SYNC_FOLDERS, value).apply()

    /**
     * 核对时被"忽略"的身份（NAS 多 / 手机多 / 大小不同 都适用）。
     *
     * 历史累积里必然有一批"我就是要留着"的差异（例如 2019 年以前的 NAS 老照片、
     * 或故意只存在手机上的截图）。没有这份名单，4380 项只能一页页翻，
     * 而且每次重新扫描都要从头再看一遍。
     */
    var ignoredIdentities: Set<String>
        get() = prefs.getStringSet(KEY_IGNORED_IDENTITIES, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_IGNORED_IDENTITIES, value).apply()

    // 这里曾有「隔离区保留天数」：从没被读过，也不做自动清理，却让界面文案承诺「30 天可还原」。
    // r172 把承诺改成指向真实存在的「逐项放回 / 手动删除」，死设置一并删掉。

    /**
     * NAS 功能总开关。关掉时，连接设置与「整理范围 → NAS」整段都不出现 ——
     * 不用 NAS 的人不该在一堆连接参数和四份清单里翻。
     *
     * 从没显式设过时**按"是否已填过凭证"推断**：老用户配好了 NAS，升级后不该突然发现
     * 自己的功能没了；全新安装则默认关闭。这个推断只在用户没点过开关时生效，点过就是显式的。
     */
    var nasSyncEnabled: Boolean
        get() = if (prefs.contains(KEY_NAS_ENABLED)) {
            prefs.getBoolean(KEY_NAS_ENABLED, false)
        } else {
            hasStoredCredentials
        }
        set(value) = prefs.edit().putBoolean(KEY_NAS_ENABLED, value).apply()

    val hasStoredCredentials: Boolean
        get() = username.isNotBlank() && password.isNotBlank() && shareName.isNotBlank()

    /**
     * 上次读到的隔离区条数，-1 = 还没读过。
     *
     * 只给「图库 → NAS 清单」那一行显示用：打开图库就为一个计数去跑一次 PROPFIND，
     * 每次进图库都要等网络，代价不值得。隔离区页面本身永远是实时读取的。
     */
    var quarantineCount: Int
        get() = prefs.getInt(KEY_QUARANTINE_COUNT, -1)
        set(value) = prefs.edit().putInt(KEY_QUARANTINE_COUNT, value).apply()

    /**
     * 打开 App 时自动扫描的最小间隔（分钟）。0 = 每次都扫（原始行为），15/30 = 节流，
     * -1 = 只手动扫。手动刷新永远不受限 —— 节流只管冷启动那一次后台扫描。
     */
    var autoScanIntervalMinutes: Int
        get() = prefs.getInt(KEY_AUTO_SCAN_INTERVAL, 15)
        set(value) = prefs.edit().putInt(KEY_AUTO_SCAN_INTERVAL, value).apply()

    /** 上一次扫描成功收尾的时刻（毫秒），0 = 还没扫过。节流判断的依据。 */
    var lastScanAtMillis: Long
        get() = prefs.getLong(KEY_LAST_SCAN_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SCAN_AT, value).apply()

    /** 上一次真正执行过同步动作（执行/rebase/清理/逐项放行）的时刻，0 = 一次都没执行过。 */
    var lastSyncAtMillis: Long
        get() = prefs.getLong(KEY_LAST_SYNC_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SYNC_AT, value).apply()

    // ===== r200 ④ 后台周期扫描 / ⑤ 通知 / ⑥ 执行断点 =====

    /** 后台周期扫描总开关。关掉时 NasScheduleManager 会 cancelUniqueWork，Worker 也会自行短路。 */
    var backgroundScanEnabled: Boolean
        get() = prefs.getBoolean(KEY_BG_SCAN_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_BG_SCAN_ENABLED, value).apply()

    var backgroundIntervalHours: Int
        get() = prefs.getInt(KEY_BG_INTERVAL_HOURS, 12)
        set(value) = prefs.edit().putInt(KEY_BG_INTERVAL_HOURS, value).apply()

    var backgroundRequireCharging: Boolean
        get() = prefs.getBoolean(KEY_BG_REQUIRE_CHARGING, true)
        set(value) = prefs.edit().putBoolean(KEY_BG_REQUIRE_CHARGING, value).apply()

    var backgroundRequireUnmetered: Boolean
        get() = prefs.getBoolean(KEY_BG_REQUIRE_UNMETERED, true)
        set(value) = prefs.edit().putBoolean(KEY_BG_REQUIRE_UNMETERED, value).apply()

    var backgroundStartHour: Int
        get() = prefs.getInt(KEY_BG_START_HOUR, 0)
        set(value) = prefs.edit().putInt(KEY_BG_START_HOUR, value).apply()

    var backgroundEndHour: Int
        get() = prefs.getInt(KEY_BG_END_HOUR, 0)
        set(value) = prefs.edit().putInt(KEY_BG_END_HOUR, value).apply()

    /** ⑤ 后台扫完是否弹通知。关掉后 Worker 照常扫描、照常写历史报告，只是不打扰。 */
    var scanNotifyEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCAN_NOTIFY, true)
        set(value) = prefs.edit().putBoolean(KEY_SCAN_NOTIFY, value).apply()

    fun schedule(): NasSchedule = NasSchedule(
        enabled = backgroundScanEnabled,
        intervalHours = if (NasSchedulePolicy.isValidPeriodHours(backgroundIntervalHours)) backgroundIntervalHours else 12,
        requireCharging = backgroundRequireCharging,
        requireUnmetered = backgroundRequireUnmetered,
        startHour = backgroundStartHour,
        endHour = backgroundEndHour,
        notifyEnabled = scanNotifyEnabled
    )

    fun updateSchedule(schedule: NasSchedule) {
        prefs.edit()
            .putBoolean(KEY_BG_SCAN_ENABLED, schedule.enabled)
            .putInt(KEY_BG_INTERVAL_HOURS, schedule.intervalHours)
            .putBoolean(KEY_BG_REQUIRE_CHARGING, schedule.requireCharging)
            .putBoolean(KEY_BG_REQUIRE_UNMETERED, schedule.requireUnmetered)
            .putInt(KEY_BG_START_HOUR, schedule.startHour)
            .putInt(KEY_BG_END_HOUR, schedule.endHour)
            .putBoolean(KEY_SCAN_NOTIFY, schedule.notifyEnabled)
            .apply()
    }

    /** ⑥ 断点：只存已完成的身份键，换行分隔，不碰密码字段。 */
    fun checkpoint(): ExecutionCheckpoint = ExecutionCheckpoint(
        total = prefs.getInt(KEY_EXEC_TOTAL, 0),
        completedKeys = (prefs.getString(KEY_EXEC_DONE, "") ?: "")
            .split('\n').filter { it.isNotBlank() }.toSet(),
        atMillis = prefs.getLong(KEY_EXEC_AT, 0L)
    )

    /** 每兑现一个动作记一次；atMillis 只在第一次写，中途不断续 TTL。 */
    fun markExecutionDone(total: Int, key: String) {
        val previous = checkpoint()
        val editor = prefs.edit()
            .putInt(KEY_EXEC_TOTAL, total)
            .putString(KEY_EXEC_DONE, (previous.completedKeys + key).joinToString("\n"))
        if (previous.atMillis <= 0L) editor.putLong(KEY_EXEC_AT, System.currentTimeMillis())
        editor.apply()
    }

    fun clearCheckpoint() {
        prefs.edit()
            .remove(KEY_EXEC_TOTAL)
            .remove(KEY_EXEC_DONE)
            .remove(KEY_EXEC_AT)
            .apply()
    }

    fun policy(): SyncPolicy = SyncPolicy.default().copy(
        phoneDelete = if (prefs.getBoolean(KEY_MIRROR_PHONE, false)) PhoneDeletePolicy.MIRROR else PhoneDeletePolicy.PHONE_ONLY,
        nasDelete = if (prefs.getBoolean(KEY_MIRROR_NAS, true)) NasDeletePolicy.MIRROR else NasDeletePolicy.NAS_ONLY,
        allowBulkMirror = prefs.getBoolean(KEY_ALLOW_BULK, false)
    )

    fun setMirrorOnPhoneDelete(enabled: Boolean) = prefs.edit().putBoolean(KEY_MIRROR_PHONE, enabled).apply()

    fun setMirrorOnNasDelete(enabled: Boolean) = prefs.edit { putBoolean(KEY_MIRROR_NAS, enabled) }

    fun setAllowBulkMirror(enabled: Boolean) = prefs.edit { putBoolean(KEY_ALLOW_BULK, enabled) }

    fun configuredPhotosRoot(): NasPath? {
        val share = shareName
        if (share.isBlank()) return null
        return NasPath.of("/$share/${photosBackupRelativePath.trim('/')}")
    }

    /**
     * 隔离区没配好时退回备份根下面的旧位置，而不是返回 null —— 否则一次误清输入框就会让
     * MOVE 目标变得不确定，而 MOVE 是不可逆的。
     */
    fun configuredQuarantineRoot(): NasPath? {
        val photosRoot = configuredPhotosRoot() ?: return null
        val relative = quarantineRelativePath
        if (relative.isBlank()) return photosRoot.child(LEGACY_QUARANTINE_DIR_NAME)
        val share = shareName
        return NasPath.of("/$share/$relative")
    }

    companion object {
        private const val PREFS_NAME = "liangqing-nas"
        private const val KEY_ENDPOINT = "endpoint"
        private const val KEY_USERNAME = "username"
        private const val KEY_PASSWORD = "password"
        private const val KEY_SHARE_NAME = "share_name"
        private const val KEY_PHOTOS_PATH = "photos_path"
        private const val KEY_QUARANTINE_PATH = "quarantine_path"
        private const val KEY_MIRROR_PHONE = "mirror_on_phone_delete"
        private const val KEY_MIRROR_NAS = "mirror_on_nas_delete"
        private const val KEY_ALLOW_BULK = "allow_bulk_mirror"
        private const val KEY_SYNC_FOLDERS = "sync_folders"
        private const val KEY_IGNORED_IDENTITIES = "ignored_identities"
        private const val KEY_NAS_ENABLED = "nas_enabled"
        private const val KEY_QUARANTINE_COUNT = "quarantine_count"
        private const val KEY_AUTO_SCAN_INTERVAL = "auto_scan_interval"
        private const val KEY_LAST_SCAN_AT = "last_scan_at"
        private const val KEY_LAST_SYNC_AT = "last_sync_at"
        // r200 ④ 后台周期扫描 / ⑤ 通知 / ⑥ 断点
        private const val KEY_BG_SCAN_ENABLED = "bg_scan_enabled"
        private const val KEY_BG_INTERVAL_HOURS = "bg_scan_interval_hours"
        private const val KEY_BG_REQUIRE_CHARGING = "bg_scan_require_charging"
        private const val KEY_BG_REQUIRE_UNMETERED = "bg_scan_require_unmetered"
        private const val KEY_BG_START_HOUR = "bg_scan_start_hour"
        private const val KEY_BG_END_HOUR = "bg_scan_end_hour"
        private const val KEY_SCAN_NOTIFY = "scan_notify_enabled"
        private const val KEY_EXEC_TOTAL = "exec_checkpoint_total"
        private const val KEY_EXEC_DONE = "exec_checkpoint_done"
        private const val KEY_EXEC_AT = "exec_checkpoint_at"

        private const val DEFAULT_ENDPOINT = "http://192.168.6.110:5005"
        private const val DEFAULT_PHOTOS_PATH = "网盘备份/手机/diting/diting相册备份"

        /** 用户已把隔离目录搬到备份根之外；放备份根里面会被极空间相册重新索引。 */
        private const val DEFAULT_QUARANTINE_PATH = "临时备份/图片暂存/_liangqing_quarantine"
        const val LEGACY_QUARANTINE_DIR_NAME = "_liangqing_quarantine"
    }
}
