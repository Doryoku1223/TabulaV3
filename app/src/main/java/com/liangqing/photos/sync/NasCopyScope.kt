package com.liangqing.photos.sync

/**
 * r647：同名同大小 ≠ 同一张 —— 隔离 NAS 副本前的**父目录弱校验**。
 *
 * 身份键只有「文件名@字节数」，所以两张不同照片只要名字和大小撞上就会被并成一个身份。
 * 极端但真实的形态：连拍 / 多设备汇总时，`IMG_0001.jpg` 在手机上是 Camera 拍的，
 * NAS 上另有一份微信存下来的同名同大小副本。手机删掉自己那张时，老逻辑把 **两份** 都搬进
 * 隔离区 —— 用户看到的是「我删了一张，怎么别的也没了」。
 *
 * 这里只做一件很轻的事：如果 NAS 上这个身份有多个副本、且它们分布在**不同的目录**，
 * 就优先只搬「路径里的某级目录名与手机那份的父目录同名」的副本，其余保留原处。
 * 三条安全边界：
 *
 * 1. 只有一份副本 → 原样放行（无可分歧）。
 * 2. 读不到手机相对路径、或没有一条能对上 → 原样放行（**猜不到就不动**，宁可留垃圾）。
 * 3. 全部副本都对上 → 原样放行（没有分歧可切）。
 *
 * 「某级目录同名」而不是「直接父目录同名」是必需的：同一个相册的第二份副本往往在月份子目录里
 * （`Camera/2023-04/x.jpg`），直接父目录名是 `2023-04`、与手机那份对不上 ——
 * 按直接父目录切会把**同一张照片的两份副本**拆开，违反「一次删除要把该身份的副本全搬走」。
 *
 * 也就是说它只在「有明确分歧、且能明确归属」时才收窄；即便判断错，后果也只是把疑似另一张
 * 照片的副本留在原处（多一条积压），绝不会因此少搬用户真正想清掉的那份。
 */
object NasCopyScope {

    /** 收窄结果。[heldBack] 是因父目录对不上而被保留的副本。 */
    data class Scoped(
        val paths: List<String>,
        val heldBack: List<String>
    )

    /**
     * @param nasPaths 该身份在 NAS 上的全部副本路径（任意顺序）
     * @param phoneRelativePaths 被删的手机条目相对路径（例如 `DCIM/Camera/IMG_0001.jpg`）
     */
    fun narrow(
        nasPaths: Collection<String>,
        phoneRelativePaths: Collection<String>
    ): Scoped {
        val all = nasPaths.filter { it.isNotBlank() }.distinct().sorted()
        if (all.size <= 1) return Scoped(all, emptyList())

        val wanted = phoneRelativePaths.mapNotNull { folderOf(it) }.toSet()
        if (wanted.isEmpty()) return Scoped(all, emptyList())

        val matched = all.filter { path -> ancestorsOf(path).any { it in wanted } }
        // 一份都对不上（目录被改过名）或全都对得上：没有可切的分歧，保持老行为。
        if (matched.isEmpty() || matched.size == all.size) return Scoped(all, emptyList())

        return Scoped(matched, all - matched.toSet())
    }

    /** 父目录的**最后一段**（`Backup/Albums/Camera/x.jpg` → `Camera`）。没有 '/' 时为 null。 */
    internal fun folderOf(path: String): String? {
        if (!path.contains('/')) return null
        val parent = path.substringBeforeLast('/')
        val name = parent.substringAfterLast('/')
        return name.ifBlank { null }
    }

    /** NAS 路径上**每一级目录名**（`Backup/Albums/Camera/x.jpg` → Backup, Albums, Camera）。 */
    internal fun ancestorsOf(path: String): List<String> =
        path.substringBeforeLast('/', "").split('/').filter { it.isNotBlank() }
}
