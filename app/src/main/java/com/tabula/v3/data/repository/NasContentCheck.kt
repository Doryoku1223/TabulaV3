package com.tabula.v3.data.repository

import java.security.MessageDigest

/**
 * r644（用户要求「加内容校验」）：NAS 重复文件的**内容校验**规则。
 *
 * 旧口径（r252–r643）只按**字节数**分组，界面上却写成「同字节」「字节完全相同」——
 * 那是假话：大小相同不等于内容相同（两张不同照片大小正好一样、备份工具截断的副本都会中招）。
 *
 * 现在补一层内容校验：每份文件取**头 256 KB + 尾 256 KB**算 SHA-256，同组摘要全等才判
 * 「内容一致」。为什么不全量哈希：NAS 上一个 4 GB 视频算一次要整份下载，几十组就是几十 GB
 * 流量；首尾抽样对「真副本」与「转存/重命名副本」都能命中，代价只有 512 KB/份。
 *
 * 边界（界面上必须写出来）：抽样一致**不是**逐字节一致的数学证明 —— 头尾相同、中间不同的
 * 文件理论上存在（例如两张同尺寸照片，EXIF 与像素都不同时被抽到同一头尾窗口的概率极低，
 * 但不能说为零）。所以文案一律用「首尾抽样一致」，不写「完全相同」。
 */
object NasContentCheck {

    /** 每份文件从哪里取样本：头 SAMPLE_BYTES + 尾 SAMPLE_BYTES。 */
    const val SAMPLE_BYTES = 256 * 1024

    enum class Verdict {
        /** 全组摘要一致（首尾抽样相同）。 */
        SAME,

        /** 至少两份摘要不同 —— 大小相同但内容不同，不是重复。 */
        DIFFERS,

        /** 拉不到内容（NAS 离线 / 服务器不认 Range / 读超时），结论未知。 */
        UNKNOWN
    }

    /**
     * 需要下载的字节区间。文件不超过 [SAMPLE_BYTES]×2 时只取整份（head 覆盖全部、tail 为 null）；
     * 否则头尾各一段，中间不下载。
     */
    data class Ranges(val head: LongRange, val tail: LongRange?)

    fun ranges(sizeBytes: Long): Ranges {
        if (sizeBytes <= 0L) return Ranges(0L..0L, null)
        val sample = SAMPLE_BYTES.toLong()
        if (sizeBytes <= sample * 2L) return Ranges(0L..(sizeBytes - 1L), null)
        return Ranges(0L..(sample - 1L), (sizeBytes - sample)..(sizeBytes - 1L))
    }

    /** 头 + 尾样本的 SHA-256（十六进制小写）。传 null 尾表示整份已在 head 里。 */
    fun digest(head: ByteArray, tail: ByteArray?): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(head)
        if (tail != null && tail.isNotEmpty()) md.update(tail)
        return md.digest().joinToString("") { byte ->
            val v = byte.toInt() and 0xFF
            v.toString(16).padStart(2, '0')
        }
    }

    /**
     * 一组文件的结论。
     *
     * - 只要有两份**拉到了**且摘要不同 ⇒ [Verdict.DIFFERS]（已经能证明不是重复，不必等全组）
     * - 全部拉到且摘要一致 ⇒ [Verdict.SAME]
     * - 其余（有拉不到的、不足两份） ⇒ [Verdict.UNKNOWN]，「不知道」不冒充「一样」
     */
    fun verdict(digests: List<String?>): Verdict {
        val known = digests.filterNotNull().distinct()
        if (known.size > 1) return Verdict.DIFFERS
        if (digests.size >= 2 && known.size == 1 && digests.all { it != null }) return Verdict.SAME
        return Verdict.UNKNOWN
    }
}
