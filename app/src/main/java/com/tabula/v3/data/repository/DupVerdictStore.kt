package com.tabula.v3.data.repository

import android.content.Context
import androidx.core.content.edit
import java.security.MessageDigest

/**
 * r663（用户拍板：进页自动校验 + 结果持久化）：
 *
 * 重复组的内容校验一组 N 份就是 2N 个 Range 请求，每次进页重跑既慢又耗流量。
 * 结论按「组大小 + 成员路径 + 成员修改时间」生成签名持久化；文件没变直接命中缓存，
 * 路径或修改时间变了签名就变，自动当作未校验重跑。
 */
object DupVerdictSignature {

    fun of(group: NasDuplicatePolicy.Group): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(group.sizeBytes.toString().toByteArray())
        group.members.sortedBy { it.path }.forEach { member ->
            md.update('|'.code.toByte())
            md.update(member.path.toByteArray())
            md.update('@'.code.toByte())
            md.update((member.modifiedAtMillis ?: -1L).toString().toByteArray())
        }
        return md.digest().take(12).joinToString("") { byte ->
            (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
        }
    }
}

/** 校验结论的本地存取（SharedPreferences；只存签名 → 结论名，体量很小）。 */
class DupVerdictStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    /** r668（用户报障：整组保留「不起作用」）：已保留组的签名，永久移出重复清单（可撤销）。 */
    private val keptPrefs = appContext.getSharedPreferences(KEPT_PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): Map<String, NasContentCheck.Verdict> = prefs.all.mapNotNull { (key, value) ->
        val name = value as? String ?: return@mapNotNull null
        runCatching { NasContentCheck.Verdict.valueOf(name) }.getOrNull()?.let { key to it }
    }.toMap()

    fun put(signature: String, verdict: NasContentCheck.Verdict) {
        prefs.edit { putString(signature, verdict.name) }
    }

    /** 只保留当前清单里还能对上的签名 —— 文件换了、组消失了，旧结论不再堆积。 */
    fun retainOnly(signatures: Set<String>) {
        val stale = prefs.all.keys - signatures
        if (stale.isEmpty()) return
        prefs.edit { stale.forEach { remove(it) } }
    }

    fun loadKeptGroups(): Set<String> =
        keptPrefs.all.filterValues { it is Boolean }.keys.toSet()

    fun putKeptGroup(signature: String) {
        keptPrefs.edit { putBoolean(signature, true) }
    }

    fun clearKeptGroups() {
        keptPrefs.edit { clear() }
    }

    private companion object {
        const val PREFS_NAME = "lq-dup-verdicts"
        const val KEPT_PREFS_NAME = "lq-dup-kept"
    }
}
