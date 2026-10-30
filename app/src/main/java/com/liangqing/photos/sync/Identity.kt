package com.liangqing.photos.sync

@JvmInline
value class Identity(val key: String)

object Identities {

    // 故意保留大小写：NAS 共享盘区分大小写（Camera 与 camera 是两个不同目录），
    // 折叠大小写会把 A.JPG 与 A.jpg 两张不同照片并成一个身份，删除时互相连带。
    // 不折叠最坏只会漏匹配（留下未同步的副本），而误合并是丢数据。
    fun of(displayName: String, sizeBytes: Long): Identity = Identity(displayName + "@" + sizeBytes)

    /**
     * 从身份键取回字节数，供积压报告算「搬进隔离区要占多少空间」。
     * 文件名本身可以含 '@'，所以只认最后一个 '@' 之后的部分；取不到就返回 null，由调用方按未知处理。
     */
    fun sizeBytesOf(identity: Identity): Long? =
        identity.key.substringAfterLast('@', "").toLongOrNull()
}
