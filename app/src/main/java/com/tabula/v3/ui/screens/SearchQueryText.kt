package com.tabula.v3.ui.screens

/**
 * r676：全局搜索与相册内搜索共用的查询归一化 —— 以前两处各写一套（相册侧还漏了归一化与单字拦截）。
 */
object SearchQueryText {

    /** 全/半角、大小写归一。 */
    fun normalize(raw: String): String =
        java.text.Normalizer.normalize(raw.trim(), java.text.Normalizer.Form.NFKC).lowercase()

    /** 空白分词（多词 AND 的「词」）。 */
    fun terms(raw: String): List<String> =
        normalize(raw).split(' ', '\t', '\n').filter { it.isNotBlank() }

    /** 纯 ASCII 单字符噪声太大；中文单字可能就有意义（如「猫」）。 */
    fun longEnough(term: String): Boolean =
        term.any { it.code > 0x7F } || term.length >= 2
}
