package com.liangqing.photos.sync

enum class PhoneDeletePolicy {
    MIRROR,
    PHONE_ONLY
}

enum class NasDeletePolicy {
    MIRROR,
    NAS_ONLY
}

enum class DeletionSource {
    CULL_SESSION,
    GALLERY_OR_OTHER
}

data class SyncPolicy(
    val phoneDelete: PhoneDeletePolicy,
    val nasDelete: NasDeletePolicy,
    val allowBulkMirror: Boolean,
    val scaleRatio: Float,
    val scaleCap: Int,
    /**
     * 绝对下限。没有它，`min(基线×5%, 上限)` 在小库上会算出 0（3×0.05 取整为 0），
     * 于是"删 1 张"也触发熔断、每轮都要人工过目 —— 而小库的误删上限本就只有几张，
     * 隔离区完全兜得住，不值得为此牺牲可用性。
     */
    val scaleFloor: Int,
    val gallerySingleConfirmMax: Int,
    val galleryBulkBlockedAbove: Int,
    /**
     * §4.8.2 匹配率熔断。NAS 侧是增量备份（只增不减），所以"手机上有的几乎都该在 NAS 上"
     * 是一条由前提本身保证的不变量；一旦 `匹配数/手机总数` 明显低于 1，说明身份键假设不成立
     * （备份工具改过名、或备份根本没覆盖全库），此时"NAS 独有"≈ 整个库，清理等于把备份全搬走。
     */
    val backlogMinPhoneMatchRate: Float
) {
    companion object {
        fun default() = SyncPolicy(
            phoneDelete = PhoneDeletePolicy.PHONE_ONLY,
            nasDelete = NasDeletePolicy.MIRROR,
            allowBulkMirror = false,
            scaleRatio = 0.05f,
            scaleCap = 300,
            scaleFloor = 5,
            gallerySingleConfirmMax = 30,
            galleryBulkBlockedAbove = 300,
            backlogMinPhoneMatchRate = 0.8f
        )
    }
}
