package com.liangqing.photos.app

import androidx.annotation.StringRes
import com.liangqing.photos.nas.NasClient
import com.liangqing.photos.nas.NasConnectivityProbe
import com.liangqing.photos.nas.NasEncoding
import com.liangqing.photos.nas.NasPath
import com.liangqing.photos.nas.WebDavConfig
import com.liangqing.photos.nas.WebDavNasClient
import com.tabula.v3.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// task: p1-7-connection —— NAS「连接 / 配置」块从 NasSyncViewModel 原位搬出。
//
// 边界为什么是这几个函数：它们共同回答同一个问题 —— **这套 WebDAV 配置对不对、能不能连上，
// 以及连上以后拼 URL / 认证头怎么拼**。urlFor / authHeader 是「配置的下游产物」，
// saveConnection / ensureConnectionChecked / testConnection / isConnectionConfigured 是
// 「配置的写入与自检」，两者共用同一份 `endpoint/username/password/shareName` 读数，
// 拆成两处就会各自去读偏好、各自判断「填全了没有」。
//
// 留在宿主的（刻意不搬）：
// ① `connectionStatus` 本身 —— 它是界面直接读的 Compose 状态（`vm.connectionStatus`），
//    而且扫描收尾（scanAndPlan）也要写它（NasConnectionBannerPolicy.afterScan）；搬进普通类
//    会多一层转发却没有多出任何可测性。这里只通过 [ConnectionConfigHost.setStatus] 回写。
// ② `policy` / `proposed` / `activeRoot` —— 换配置后的连锁后果，属于宿主的清单三载体；
//    收在 [ConnectionConfigHost.applyConnection] 一个调用里，顺序与搬出前逐字一致。
//
// 这条窄口的意义：`testConnection` 以前绑在 AndroidViewModel 上，`WebDavNasClient` 直接 new，
// 探针根本没法在纯 JVM 里跑（要 Context / Keystore / 网络）。现在客户端走 [NasConnectionActions]
// 的 `clientFactory` 注入，三条分支（配置不全 / 探针通过 / 探针抛异常）都能被单测钉住，
// 见 `NasConnectionActionsTest`。

/**
 * task: p1-7-connection —— 设置页「保存」一次性提交的六件套。
 *
 * 单独建类型只是为了让 [ConnectionConfigHost.applyConnection] 只有**一个**参数：
 * 六个回调参数（还是六个 String）在宿主的匿名实现里全是同名同类型，写反了编译器不吭声。
 */
internal data class NasConnectionDraft(
    val endpoint: String,
    val username: String,
    val password: String,
    val shareName: String,
    val photosBackupPath: String,
    val quarantinePath: String
)

/**
 * task: p1-7-connection —— 连接块要读写的宿主面。
 *
 * 七个读（配置四件套 + 照片根 + 开关 + 当前横幅状态）与三个写（落盘 / 回写状态 / 取文案），
 * 就是搬出前这块代码碰过的全部宿主状态。为**这一块**单独定义，而不是把 ViewModel 递进来：
 * 单测里用假实现直接构造，不需要 Context / Room / SharedPreferences。
 */
internal interface ConnectionConfigHost {
    val endpoint: String
    val username: String
    val password: String
    val shareName: String

    /** 偏好里配置出来的照片备份根；共享名或路径没填全时为 null。 */
    val photosRoot: NasPath?

    /** NAS 功能总开关：关着时进页面不补跑自检。 */
    val nasEnabled: Boolean

    /** 当前横幅状态（判断「已经测过了」用）。 */
    val status: ConnectionStatus

    /** 六个字段落盘 + 宿主的连锁后果（重算 policy、作废本轮提案、重建 activeRoot）。 */
    fun applyConnection(draft: NasConnectionDraft)

    /** 取一条资源文案（宿主是 AndroidViewModel，资源通过回调注入，便于单测）。 */
    fun string(@StringRes id: Int): String

    /** 等价于宿主的 `connectionStatus = next`。 */
    fun setStatus(next: ConnectionStatus)
}

/**
 * task: p1-7-connection —— 「NAS 连接 / 配置」的完整状态与动作。
 *
 * 从 [NasSyncViewModel] 原位搬出（r267 / r275 / r485 / r834 那几段）。**不是 ViewModel**：
 * 它只持有一个「正在跑的那次自检」的 Job，其余全走 [ConnectionConfigHost]。
 *
 * 行为与搬出前逐行一致：保存后立刻自检；连点「重新检测」只保留最后一次；
 * 一个字段都没填时标 Unknown（全新安装不吓人）、填了一部分才报「没填全」；
 * 自检失败不清 `state`（刻意不复用宿主的 withClient）。
 */
internal class NasConnectionActions(
    private val scope: CoroutineScope,
    private val host: ConnectionConfigHost,
    /**
     * 建客户端。生产实现是 `WebDavNasClient(WebDavConfig(...))`；
     * 抽成构造参数是为了让三条自检分支能在纯 JVM 单测里跑（不需要真 NAS）。
     */
    private val clientFactory: (WebDavConfig) -> NasClient = { WebDavNasClient(it) }
) {

    /**
     * 正在跑的那次自检。连点「重新检测」时只保留最后一次：上一次探测晚回来会把新结果
     * 覆盖成旧的（Checker 只是发出去了，回来的顺序不保证）。
     */
    private var job: Job? = null

    /** 配置是否「填全了」：四个字段一个都不能空。共享名空着就拼不出根路径。 */
    val isConfigured: Boolean
        get() = host.endpoint.isNotBlank() && host.username.isNotBlank() &&
            host.password.isNotBlank() && host.shareName.isNotBlank()

    /**
     * 拼出 NAS 上某个绝对路径的完整 URL，供清单里的缩略图直接用。
     *
     * r485：改用 [NasEncoding.encode] 逐段**严格**编码。`Uri.encode` 不会编码 `( ) ! * '`
     * 这些子分隔符，而极空间对未编码的括号实测取不到（`QuarkScan/…_001(1).jpg` 取图失败
     * ⇒ 缩略图空白格，日志里随后落到 `loadVideoFrame` 的 MediaMetadataRetriever）。
     * WebDAV 的扫描/搬运一直走 `NasEncoding`，所以「文件操作正常、只有缩略图空白」。
     */
    fun urlFor(nasPath: String): String =
        host.endpoint.trimEnd('/') +
            nasPath.split('/').joinToString("/") { NasEncoding.encode(it) }

    /**
     * Basic 头只在内存里拼，绝不写日志。
     *
     * r9xx（task: p1-7-connection）：从 `android.util.Base64` 换成 `java.util.Base64`。
     * 输出逐字节相同（NO_WRAP 与基本编码器都不折行），但前者在纯 JVM 单测里是桩实现，
     * 这条「认证头怎么拼」的护栏根本跑不起来。minSdk 31 ⇒ java.util.Base64 一直可用。
     */
    fun authHeader(): String =
        "Basic " + java.util.Base64.getEncoder()
            .encodeToString("${host.username}:${host.password}".toByteArray(Charsets.UTF_8))

    /**
     * 保存连接设置。落盘后立刻验证一次：不然用户只能"猜"自己填对没有。
     *
     * 落盘 + 宿主连锁后果（policy / proposed / activeRoot）都在 [ConnectionConfigHost.applyConnection]
     * 里，**顺序不能动**：`policy` 与 `activeRoot` 读的是刚写进去的新值。
     */
    fun saveConnection(
        endpoint: String,
        username: String,
        password: String,
        shareName: String,
        photosBackupPath: String,
        quarantinePath: String
    ): Job? {
        host.applyConnection(
            NasConnectionDraft(
                endpoint = endpoint,
                username = username,
                password = password,
                shareName = shareName,
                photosBackupPath = photosBackupPath,
                quarantinePath = quarantinePath
            )
        )
        return testConnection()
    }

    /**
     * 进页面时补跑一次（只在还没测过、且配置齐全时），避免每次返回都白打几个请求。
     */
    fun ensureConnectionChecked(): Job? {
        if (!host.nasEnabled) return null
        if (host.status is ConnectionStatus.Unknown && isConfigured) return testConnection()
        return null
    }

    /** 关掉 NAS 总开关时把横幅放回「没测过」。 */
    fun resetStatus() {
        host.setStatus(ConnectionStatus.Unknown)
    }

    /**
     * 连接自检。刻意不复用宿主的 `withClient`：那条路径会把异常写成 `state = Failed`，
     * 而"测一下连接"不该把页面上已有的扫描结果清掉。
     *
     * 返回 Job（搬出前是 Unit）只为让单测能 `join()`：MVVM 侧的调用点照样当 Unit 用。
     */
    fun testConnection(): Job? {
        val root = host.photosRoot
        if (root == null || !isConfigured) {
            // 全新安装时一个字段都没填，标成红色的"连接失败"是在吓人；
            // 只有"填了一部分"才值得报错。
            val touched = host.endpoint.isNotBlank() || host.username.isNotBlank() ||
                host.password.isNotBlank() || host.shareName.isNotBlank()
            host.setStatus(
                if (touched) {
                    ConnectionStatus.Failed(host.string(R.string.nasx_err_conn_missing_fields), null)
                } else {
                    ConnectionStatus.Unknown
                }
            )
            return null
        }
        job?.cancel()
        host.setStatus(ConnectionStatus.Checking)
        return scope.launch {
            val client = clientFactory(
                WebDavConfig(host.endpoint, host.username, host.password)
            )
            try {
                val report = withContext(Dispatchers.IO) { NasConnectivityProbe(client).probe(root) }
                // r275：映射提为 NasConnectionBannerPolicy.fromProbe（与扫描后刷新共用一份），文案零变化。
                host.setStatus(NasConnectionBannerPolicy.fromProbe(report, root))
            } catch (e: Exception) {
                host.setStatus(
                    ConnectionStatus.Failed(
                        reason = e.message ?: e.javaClass.simpleName,
                        hint = host.string(R.string.nasx_err_conn_unreachable)
                    )
                )
            } finally {
                runCatching { client.close() }
            }
        }
    }
}
