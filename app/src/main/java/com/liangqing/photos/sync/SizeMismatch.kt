package com.liangqing.photos.sync

import androidx.compose.runtime.Immutable

/**
 * 「同名但字节数不同」的一对身份。
 *
 * 身份键是 `名字@大小`，所以备份工具重编码（HEIC→JPG、二次压缩、带 EXIF 重写）之后，
 * 同一张照片在两侧会变成**两个互不相干的身份**，分别掉进「NAS 多」与「手机多」。
 * 用户看到的是"NAS 上多出来几千张"，其中很大一部分其实是同一张照片的两个版本 ——
 * 这是历史累积里最难解释的一块，也是必须先展示出来的一块。
 *
 * 刻意**只做展示**：处置语义（保留哪一边、是否覆盖）风险很高，
 * 不进 SyncPlanner，避免任何自动动作。
 */
@Immutable // r771：全 val + 只读 list（nasPaths/phoneUris/phoneRelativePaths 不原地改），大小不同清单行可跳过重组。
data class SizeMismatchItem(
    val displayName: String,
    val nasIdentity: Identity,
    val nasPaths: List<String>,
    val nasSizeBytes: Long?,
    val phoneIdentity: Identity,
    val phoneUris: List<String>,
    val phoneSizeBytes: Long?,
    val phoneRelativePaths: List<String>,
    val isVideo: Boolean,
    /** 手机拍摄时间优先，没有就用 NAS 修改时间；两者都没有为 null（界面归入"时间未知"）。 */
    val timeMillis: Long? = null
)

object SizeMismatchDetector {

    /**
     * @param nasOnly 只存在于 NAS 的身份（含路径）
     * @param phoneOnly 只存在于手机的身份（含可操作条目）
     */
    fun detect(
        nasOnly: List<NasOnlyItem>,
        phoneOnly: List<PhoneOnlyItem>
    ): List<SizeMismatchItem> {
        if (nasOnly.isEmpty() || phoneOnly.isEmpty()) return emptyList()

        // 同名可能有多个不同大小的版本，所以按名字分组后再配对，不能一个名字只留一条。
        val nasByName = nasOnly.groupBy { nameOf(it.identity) }
        val phoneByName = phoneOnly.groupBy { nameOf(it.identity) }

        val result = mutableListOf<SizeMismatchItem>()
        for ((name, nasItems) in nasByName) {
            val phoneItems = phoneByName[name] ?: continue
            // 名字对上、但大小全都不同才算"重编码"；大小相同的那条本来就会被认成同一身份，不会出现在这两份清单里。
            for (nas in nasItems) {
                for (phone in phoneItems) {
                    result += SizeMismatchItem(
                        displayName = name,
                        nasIdentity = nas.identity,
                        nasPaths = nas.paths,
                        nasSizeBytes = nas.sizeBytes,
                        phoneIdentity = phone.identity,
                        phoneUris = phone.uris,
                        phoneSizeBytes = Identities.sizeBytesOf(phone.identity),
                        phoneRelativePaths = phone.relativePaths,
                        isVideo = phone.mediaType == MediaType.VIDEO,
                        timeMillis = phone.takenAtMillis ?: nas.lastModifiedMillis
                    )
                }
            }
        }
        return result.sortedWith(compareBy({ it.displayName }, { it.nasSizeBytes ?: 0L }))
    }

    internal fun nameOf(identity: Identity): String = identity.key.substringBeforeLast('@')
}
