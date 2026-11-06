package com.tabula.v3.data.repository

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * r248：「重复照片清理」已处理记录的持久化（用户拍板方案 A——已处理列表页 + 单个恢复 + 全部重置）。
 *
 * 记录两类决定，重开 App 后跳过/保留的组不再回到清理队列；反悔走「已处理记录」页：
 * - [DECISION_SKIP]：整组跳过。id = [com.tabula.v3.data.repository.SimilarGroup.id]
 *   （`startTime_首键`，与检测器冷却机制同款，跨会话稳定）。
 * - [DECISION_KEEP]：一对「两张都保留」。id = [pairId]——两键排序拼接，
 *   与 keep/candidate 谁在前无关（keepOf 按 member 集合确定性选主，但排序拼接更稳）。
 *
 * **删除不进这里**：软删走回收站过滤（r247 修的那条），还原照片组自然重现，
 * 持久化删除决定反而会让「还原后组回不来」。
 *
 * JSON 存独立 prefs；坏段跳过、不抛异常。条目 ≈100B/条，几百组无压力。
 */
class DuplicateHandledStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class Entry(val id: String, val decision: String, val atMillis: Long)

    fun load(): List<Entry> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id")
                val decision = o.optString("decision")
                if (id.isEmpty() || (decision != DECISION_SKIP && decision != DECISION_KEEP)) return@mapNotNull null
                Entry(id, decision, o.optLong("at"))
            }
        } catch (_: Exception) {
            emptyList()  // 坏数据一律当没存过，别让偏好文件毁掉页面
        }
    }

    /** 同 id 覆盖（理论上不该发生，防御性 upsert），时间戳刷新为最近一次决定。 */
    fun add(id: String, decision: String) {
        require(decision == DECISION_SKIP || decision == DECISION_KEEP)
        val rest = load().filterNot { it.id == id }
        save(rest + Entry(id, decision, System.currentTimeMillis()))
    }

    fun remove(id: String) {
        save(load().filterNot { it.id == id })
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    private fun save(entries: List<Entry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(JSONObject().put("id", e.id).put("decision", e.decision).put("at", e.atMillis))
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "duplicate_handled"
        private const val KEY = "handled_entries"
        const val DECISION_SKIP = "skip"
        const val DECISION_KEEP = "keep"

        /** 一对「两张都保留」的稳定 id：两键排序拼接，顺序无关。 */
        fun pairId(keepKey: String, candidateKey: String): String =
            "pair:" + listOf(keepKey, candidateKey).sorted().joinToString(">")
    }
}
