package com.liangqing.photos.app

import android.content.ContentResolver
import android.content.IntentSender
import android.net.Uri
import android.provider.MediaStore
import com.liangqing.photos.sync.PhoneDeletion
import com.liangqing.photos.sync.PhoneMediaDeleter

/**
 * 手机侧删除一律走系统"移入回收站"，且**一次授权处理整批** —— 逐张请求会在几百项时弹出几百个系统框。
 *
 * `createTrashRequest` 只是生成一个待用户确认的 IntentSender，并不真的删；因此本类返回
 * `NeedsUserConsent`，由界面启动该 IntentSender。基线在此轮保留这些条目，用户确认后才会在下轮
 * 看到它们消失 —— 而那时 NAS 侧副本也已不在基线里，不会被误算成用户新做的删除。
 */
class MediaStorePhoneDeleter(private val resolver: ContentResolver) : PhoneMediaDeleter {

    @Volatile
    var pendingIntentSender: IntentSender? = null
        private set

    override suspend fun moveToTrash(uris: List<String>): PhoneDeletion {
        if (uris.isEmpty()) return PhoneDeletion.Done

        return try {
            val request = MediaStore.createTrashRequest(resolver, uris.map { Uri.parse(it) }, true)
            pendingIntentSender = request.intentSender
            PhoneDeletion.NeedsUserConsent
        } catch (e: SecurityException) {
            PhoneDeletion.Failed(e.message ?: "SecurityException")
        } catch (e: Exception) {
            PhoneDeletion.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    fun consumeIntentSender(): IntentSender? = pendingIntentSender.also { pendingIntentSender = null }
}
