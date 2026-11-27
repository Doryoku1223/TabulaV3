package com.liangqing.photos.deck

import androidx.annotation.StringRes
import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.Identity
import com.liangqing.photos.sync.MediaType
import com.tabula.v3.R

/** 牌堆里这一张来自哪一侧 —— 决定上滑到底做什么。 */
enum class DeckSource {
    /** 本机相册（原有整理流程）。 */
    LOCAL,

    /** 只在 NAS 上：上滑 = 把 NAS 那份移进隔离区（可还原）。 */
    NAS_ONLY,

    /** 只在手机上：上滑 = 移入系统回收站。 */
    PHONE_ONLY,

    /** 同名但字节数不同：上滑 = 只把 NAS 旧版移进隔离区，手机那份不动。 */
    SIZE_MISMATCH,

    /** 隔离区里已经删过一次的：上滑 = **放回原位**，绝不做永久删除。 */
    QUARANTINE
}

/** 上滑一次要对这一张做什么。与 [DeckSource] 一一对应，单独成枚举便于单测与界面文案共用。 */
enum class DisposalAction {
    TRASH_PHONE,
    QUARANTINE_NAS,

    /** r665（用户拍板）：隔离区条目上滑 = 从 NAS 彻底删除，必须二次确认。 */
    DELETE_QUARANTINE
}

/**
 * 牌堆里的一张，可能是本机的，也可能是 NAS 清单里的。
 *
 * 刻意不塞进 `ImageFile`：那是个「本机 MediaStore 行」的模型，硬塞远端条目会让
 * `uri`/`id`/`bucketDisplayName` 这些字段含义漂移，后面每一处用到它们的地方都要重新想一遍。
 */
/**
 * 牌堆里可以选的四类 NAS 清单。用户可只挑其中一类整理，而不是混在一起。
 *
 * task: deckdisposal-i18n —— 收口完成：过渡期的 `label: String` 已删，现在只有 [labelRes] 一个来源
 * （中英资源见 `strings_deck.xml`）；两个消费点均已改为 `stringResource(kind.labelRes)`。
 */
enum class DeckListKind(@StringRes val labelRes: Int) {
    NAS_ONLY(R.string.deck_kind_nas_only),
    PHONE_ONLY(R.string.deck_kind_phone_only),
    SIZE_MISMATCH(R.string.deck_kind_size_mismatch),

    /**
     * r642：「NAS 上的冗余副本」（同字节 ≥1MB 且 ≥2 份，每组留一份）。
     * 与前三类不同，它**不是同步差异**，也不进牌堆整理范围 —— 只是图库里的清理入口。
     */
    NAS_DUPLICATE(R.string.deck_kind_nas_duplicate),
    QUARANTINE(R.string.deck_kind_quarantine);

    fun matches(source: DeckSource): Boolean = when (this) {
        NAS_ONLY -> source == DeckSource.NAS_ONLY
        PHONE_ONLY -> source == DeckSource.PHONE_ONLY
        SIZE_MISMATCH -> source == DeckSource.SIZE_MISMATCH
        // 重复副本没有对应的 [DeckSource]：它不参与「整理范围 → NAS」的牌堆。
        NAS_DUPLICATE -> false
        QUARANTINE -> source == DeckSource.QUARANTINE
    }
}

data class DeckMedia(
    val source: DeckSource,
    /** 身份键；跨四类清单唯一，也用作图片/视频缓存键。 */
    val key: String,
    val displayName: String,
    val isVideo: Boolean,
    /** NAS 副本路径（NAS_ONLY / SIZE_MISMATCH / QUARANTINE 有值）。 */
    val nasPaths: List<String> = emptyList(),
    /** 手机 URI（PHONE_ONLY / SIZE_MISMATCH 有值）。 */
    val phoneUris: List<String> = emptyList(),
    /** r667：手机侧相对目录（MediaStore RELATIVE_PATH，如 `DCIM/Camera/`）—— 查看器「位置/路径」用，
     *  否则只能拿 content:// URI 冒充文件位置（用户报障：手机独有的 EXIF 信息里位置不是手机上的位置）。 */
    val phoneRelativePaths: List<String> = emptyList(),
    val sizeBytes: Long? = null,
    val timeMillis: Long? = null,
    /** 隔离区项的原路径；放回时用它。 */
    val restorePath: String? = null
) {
    /** NAS 侧的主路径：缩略图与详情都取第一个副本。 */
    val primaryNasPath: String? get() = nasPaths.firstOrNull()
}

/**
 * 从四个清单拼出牌堆条目。**纯函数**，顺序固定（先 NAS 独有，再手机独有、大小不同、隔离区），
 * 这样每次进整理范围看到的次序一致，不会因为 Map 遍历顺序而跳。
 */
object DeckMediaSource {

    /** 只要选中的那几类。空集合 = 不整理任何 NAS 清单（与"全部"是两回事，避免误把四类混在一起）。 */
    fun filterByKinds(items: List<DeckMedia>, kinds: Set<DeckListKind>): List<DeckMedia> {
        if (kinds.isEmpty()) return emptyList()
        return items.filter { item -> kinds.any { it.matches(item.source) } }
    }

    fun fromBacklog(
        report: BacklogReport,
        quarantine: List<QuarantinedRef> = emptyList()
    ): List<DeckMedia> = buildList {
        report.nasOnly.forEach { item ->
            add(
                DeckMedia(
                    source = DeckSource.NAS_ONLY,
                    key = item.identity.key,
                    displayName = item.identity.key.substringBeforeLast('@'),
                    isVideo = isVideoKey(item.identity.key),
                    nasPaths = item.paths,
                    sizeBytes = item.sizeBytes,
                    timeMillis = item.lastModifiedMillis
                )
            )
        }
        report.phoneOnly.forEach { item ->
            add(
                DeckMedia(
                    source = DeckSource.PHONE_ONLY,
                    key = item.identity.key,
                    displayName = item.identity.key.substringBeforeLast('@'),
                    isVideo = item.mediaType == MediaType.VIDEO,
                    phoneUris = item.uris,
                    phoneRelativePaths = item.relativePaths,
                    timeMillis = item.takenAtMillis
                )
            )
        }
        report.sizeMismatch.forEach { item ->
            add(
                DeckMedia(
                    source = DeckSource.SIZE_MISMATCH,
                    key = item.nasIdentity.key,
                    displayName = item.displayName,
                    isVideo = item.isVideo,
                    nasPaths = item.nasPaths,
                    phoneUris = item.phoneUris,
                    phoneRelativePaths = item.phoneRelativePaths,
                    sizeBytes = item.nasSizeBytes,
                    timeMillis = item.timeMillis
                )
            )
        }
        quarantine.forEach { item ->
            add(
                DeckMedia(
                    source = DeckSource.QUARANTINE,
                    key = item.key,
                    displayName = item.displayName,
                    isVideo = item.isVideo,
                    nasPaths = listOf(item.path),
                    sizeBytes = item.sizeBytes,
                    timeMillis = item.lastModifiedMillis,
                    restorePath = item.restorePath
                )
            )
        }
    }

    private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "mkv", "avi", "3gp", "webm", "m4v")

    internal fun isVideoKey(key: String): Boolean =
        key.substringBeforeLast('@').substringAfterLast('.', "").lowercase() in VIDEO_EXTENSIONS
}

/** 隔离区条目在牌堆里需要的最小信息（由 `QuarantineRepository` 的模型映射而来）。 */
data class QuarantinedRef(
    val key: String,
    val displayName: String,
    val isVideo: Boolean,
    val path: String,
    val restorePath: String,
    val sizeBytes: Long? = null,
    val lastModifiedMillis: Long? = null
)

/**
 * 上滑语义。**隔离区只允许放回**：那里已经是删过一次的东西，再删就是永久删除，
 * 而牌堆里没有第二次确认的机会。这条规则单独成函数，用单测钉死。
 */
object DeckDisposal {

    fun actionFor(source: DeckSource): DisposalAction = when (source) {
        DeckSource.LOCAL -> DisposalAction.TRASH_PHONE
        DeckSource.NAS_ONLY -> DisposalAction.QUARANTINE_NAS
        DeckSource.PHONE_ONLY -> DisposalAction.TRASH_PHONE
        DeckSource.SIZE_MISMATCH -> DisposalAction.QUARANTINE_NAS
        // r665（用户拍板）：隔离区项上滑 = 彻底删除（不可恢复），界面必须先二次确认。
        DeckSource.QUARANTINE -> DisposalAction.DELETE_QUARANTINE
    }

    /**
     * 上滑提示文案：写清"这一下动的是哪一侧"，避免用户以为删的是手机上的那张。
     *
     * task: deckdisposal-i18n —— 返回资源键而非硬编码中文（中英见 `strings_deck.xml`），
     * 调用方用 `stringResource(...)` / `getString(...)` 取词。
     */
    @StringRes
    fun labelResFor(source: DeckSource): Int = when (source) {
        DeckSource.LOCAL -> R.string.deck_disposal_trash_phone
        DeckSource.NAS_ONLY -> R.string.deck_disposal_nas_to_quarantine
        DeckSource.PHONE_ONLY -> R.string.deck_disposal_phone_to_trash
        DeckSource.SIZE_MISMATCH -> R.string.deck_disposal_nas_old_to_quarantine
        DeckSource.QUARANTINE -> R.string.deck_disposal_delete_forever_confirm
    }

    /** 下滑（保留）文案。r666：隔离区下滑 = 放回原位。 */
    @StringRes
    fun keepLabelResFor(source: DeckSource): Int = when (source) {
        DeckSource.QUARANTINE -> R.string.deck_disposal_restore
        else -> R.string.deck_disposal_keep
    }

    /**
     * 上滑的**短**文案，用于卡片左上角的来源角标（"隔离区 · 上滑放回"）。
     *
     * 本机卡片页底部没有手势提示行，NAS 页也不该多出一行；但上滑在这里按来源分派，
     * 不写出来用户就看不出"这一下动的是哪一侧"。角标本来就贴在卡片上，把动作并进去
     * 既不增加行数，也仍然一眼可读。
     */
    @StringRes
    fun shortLabelResFor(source: DeckSource): Int = when (source) {
        DeckSource.LOCAL -> R.string.deck_disposal_short_trash
        DeckSource.NAS_ONLY -> R.string.deck_disposal_short_quarantine
        DeckSource.PHONE_ONLY -> R.string.deck_disposal_short_trash_phone
        DeckSource.SIZE_MISMATCH -> R.string.deck_disposal_short_quarantine_old
        DeckSource.QUARANTINE -> R.string.deck_disposal_short_delete_forever
    }
}

/**
 * 卡片底部两行元数据。**与本机卡片共用同一套格式化**（`CardMetadata`），
 * 否则同一页上「本机那张」和「NAS 那张」的时间写法、大小写法会各是各的。
 */
object DeckMetaText {

    fun linesFor(item: DeckMedia): Pair<String?, String?> {
        val first = item.timeMillis?.let { com.tabula.v3.ui.util.CardMetadata.dateText(it) }
        // 第二行与本机卡片同构：本机是「名称 · 大小」（CardStack.rememberCardMetadataLines）。
        // 不用 NAS 上的月份目录 —— 那一层就是 "2023-10"，与第一行的 "2023-10-12 01:54" 重复，
        // 一列两个日期看起来像 bug。
        val name = item.displayName.substringBeforeLast('.', item.displayName).takeIf { it.isNotEmpty() }
        val size = item.sizeBytes?.let { com.tabula.v3.ui.util.LqSizeFormat.of(it) }
        val second = listOfNotNull(name, size).joinToString(" · ")
        return first to second.ifEmpty { null }
    }
}
