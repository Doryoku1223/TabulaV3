package com.tabula.v3.ui.components

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.tabula.v3.R
import com.tabula.v3.data.model.ImageFile

/**
 * r231：本地照片/视频的系统分享。
 *
 * 动手前实测：全 main 源码 `ACTION_SEND`/`createChooser` **0 命中** —— 在这个 App 里看到一张
 * 想发给别人，只能退出 App 去系统相册找，而"这张到底在哪个相册"恰恰是用户开这个 App 要解决的问题。
 *
 * 只走 MediaStore 的 content URI ＋ 读授权标志，**不需要 FileProvider**（Manifest 里没有，也不打算加）：
 * 媒体库 URI 本身可授权。ClipData 也必须填 —— 只加 intent flags 时，多文件分享里除第一条以外的
 * URI 拿不到授权，收方会静默少几张，那种"看起来分享成功了"最难查。
 *
 * NAS 远端项不在这里：远端要先落到本地缓存才能分享，那是另一件事，没有顺手糊成"填个地址也能发"。
 */

/** 通配 MIME 的字面量。注释正文里不能直接写它们（星号紧跟斜杠会提前闭合注释块），所以给名字。 */
const val IMAGE_WILDCARD = "image/*"
const val VIDEO_WILDCARD = "video/*"
const val ANY_WILDCARD = "*/*"

/**
 * 一个分享目标。查看器的本地页给 [ImageFile]，而「手机独有」清单的条目虽然其实是本机
 * content URI，却走查看器的远端管线（只带 `localUri`）—— 统一成这个形状之后，
 * 分享这条链路不需要知道条目来自哪张表。
 */
data class ShareTarget(
    val uri: Uri,
    val mimeType: String? = null,
    val isVideo: Boolean = false
) {
    /** 类型缺失时按视频/照片给同类通配，不能给空 —— 空类型会让选择器里一半应用变灰。 */
    val type: String get() = mimeType ?: if (isVideo) VIDEO_WILDCARD else IMAGE_WILDCARD
}

object ShareIntents {

    /** 从本地 ImageFile 造目标。 */
    fun targetOf(image: ImageFile): ShareTarget =
        ShareTarget(image.uri, image.mimeType, image.isVideo)

    /**
     * 能不能分享：只认本地可读的 URI。
     * 「手机独有」清单有一条已知情况（`PhoneOnlyItem.toRecycleImageFile()`：uris 为空时也给条目），
     * 所以这不是防"不可能发生的事"，是那道边界的闸门。
     */
    fun isShareable(uri: Uri?): Boolean = uri?.scheme == "content" || uri?.scheme == "file"

    /** 单张。 */
    fun single(target: ShareTarget): Intent =
        base(Intent.ACTION_SEND).apply {
            type = target.type
            putExtra(Intent.EXTRA_STREAM, target.uri)
            clipData = ClipData.newRawUri(null, target.uri)
        }

    /** 多张：图与视频混在一起时给全通配，否则收方按类型过滤会丢掉另一类。 */
    fun multiple(targets: List<ShareTarget>): Intent {
        val uris = targets.map { it.uri }
        return base(Intent.ACTION_SEND_MULTIPLE).apply {
            type = commonType(targets)
            putExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            clipData = ClipData.newRawUri(null, uris[0]).apply {
                uris.drop(1).forEach { uri -> addItem(ClipData.Item(uri)) }
            }
        }
    }

    /** 这批共用的 MIME：只有一种就照它给，否则退回同类通配；跨图与视频时给全通配。 */
    fun commonType(targets: List<ShareTarget>): String {
        val types = targets.map { it.type }
        if (types.size == 1) return types.first()
        return when {
            types.all { it.startsWith("image/") } -> IMAGE_WILDCARD
            types.all { it.startsWith("video/") } -> VIDEO_WILDCARD
            else -> ANY_WILDCARD
        }
    }

    // task: i18n-tail-3 —— 标题进资源；纯函数拿不到 Context，标题由调用方（本文件 launchShare）给。
    /** 选择器标题。 */
    fun chooser(context: Context, send: Intent): Intent =
        Intent.createChooser(send, context.getString(R.string.share_chooser_title))

    private fun base(action: String) = Intent(action).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

/**
 * 拿到一个"分享这批"的动作：过滤掉不可分享的，一条走 SEND、多条走 SEND_MULTIPLE。
 *
 * @return 实际发出去的目标数；0 表示这批没有一条能分享。
 */
@Composable
fun rememberShareLauncher(): (List<ShareTarget>) -> Int {
    val context = LocalContext.current
    return remember(context) {
        { targets ->
            val shareable = targets.filter { ShareIntents.isShareable(it.uri) }
            if (shareable.isEmpty()) 0
            else {
                val send = if (shareable.size == 1) ShareIntents.single(shareable.first())
                else ShareIntents.multiple(shareable)
                launchShare(context, send)
                shareable.size
            }
        }
    }
}

/** 单独拆出来：没有应用能响应 SEND 时系统抛 ActivityNotFound，这里给一条提示而不是静默失败。 */
fun launchShare(context: Context, send: Intent): Boolean = try {
    context.startActivity(ShareIntents.chooser(context, send))
    true
} catch (e: android.content.ActivityNotFoundException) {
    android.widget.Toast.makeText(
        context,
        context.getString(R.string.share_no_receiver),
        android.widget.Toast.LENGTH_SHORT
    ).show()
    false
}
