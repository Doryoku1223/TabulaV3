package com.liangqing.photos.sync

import com.tabula.v3.data.repository.NasContentCheck

/**
 * r647（用户拍板）：把 r644 的「首尾各 256 KB 抽样」接进**对齐判断**，只提示、不动作。
 *
 * 同步链路至今只按「文件名 + 字节数」判对齐，所以「同名同大小但内容不同」会被当成同一张：
 * 它们不产生任何动作（也就不丢数据），但会污染匹配率，并且放大 [NasCopyScope] 说的那个合并风险。
 *
 * 这里的口径刻意保守：
 * - 只有**两侧都有**的身份才抽查（只在一侧的那批本来就在积压清单里）；
 * - 多副本的先查（合并风险最高的那批），其余按身份键排；
 * - 摘要出现两种 ⇒ 记「疑似不同」；拉不到 ⇒ 记「未知」；**绝不拿未知冒充一致**；
 * - 产出只有一张清单，不参与 [SyncPlanner]，永远不会因此产生删除或隔离。
 */
object AlignmentAudit {

    /** 一条「两侧同名同大小、但抽样对不上」的提示。 */
    data class Suspect(
        val identity: Identity,
        val nasPaths: List<String>,
        val phoneUris: List<String>,
        val nasCopies: Int,
        val phoneCopies: Int
    )

    /**
     * 抽查名单：NAS 副本数多的排前面 —— 一份身份在 NAS 上有多个副本时，合并风险最高。
     * 名单只取两侧都有的身份，且结果稳定（同风险按身份键）。
     */
    fun targets(observed: ObservedState, max: Int): List<Identity> {
        if (max <= 0) return emptyList()
        return observed.nasPathsByIdentity.keys
            .filter { it in observed.phoneByIdentity }
            .sortedWith(
                compareByDescending<Identity> { observed.nasPathsByIdentity.getValue(it).size }
                    .thenBy { it.key }
            )
            .take(max)
    }

    /**
     * 把一批抽样摘要判成「疑似不同」或 null。
     *
     * 只有 [NasContentCheck.Verdict.DIFFERS]（至少两份拉到了且摘要不同）才产出提示；
     * SAME 与 UNKNOWN 都不产出 —— 「不知道」不该被写成「有问题」，也不该写成「没问题」。
     */
    fun suspectOf(
        identity: Identity,
        nasPaths: List<String>,
        phoneUris: List<String>,
        digests: List<String?>
    ): Suspect? = if (NasContentCheck.verdict(digests) == NasContentCheck.Verdict.DIFFERS) {
        Suspect(
            identity = identity,
            nasPaths = nasPaths,
            phoneUris = phoneUris,
            nasCopies = nasPaths.size,
            phoneCopies = phoneUris.size
        )
    } else {
        null
    }
}
