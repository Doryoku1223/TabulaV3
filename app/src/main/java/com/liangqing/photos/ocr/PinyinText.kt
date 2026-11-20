package com.liangqing.photos.ocr

import android.icu.text.Transliterator

/**
 * r676：OCR 文本 → 全拼 + 首字母（用系统自带 ICU「Han-Latin」，不引第三方拼音库）。
 *
 * - 全拼去分隔：「你好 nihao」→ `nihaonihao`，支持「nihao」子串；
 * - 首字母：「你好 nihao」→ `nhn`，支持「nh」这种极简输入；
 * - 非中文（英文/数字）原样保留字母，数字与标点丢弃。
 */
object PinyinText {

    private val transliterator: Transliterator? by lazy {
        runCatching { Transliterator.getInstance("Han-Latin; Latin-ASCII; Lower") }.getOrNull()
    }

    fun of(text: String): Pair<String, String> {
        if (text.isEmpty()) return "" to ""
        val converted = runCatching { transliterator?.transliterate(text) }
            .getOrNull()
            ?.lowercase()
            ?: text.lowercase()
        val syllables = converted.split(Regex("[\\s']+")).filter { it.isNotEmpty() }
        val pinyin = buildString {
            for (syllable in syllables) {
                for (c in syllable) if (c in 'a'..'z') append(c)
            }
        }
        val initials = buildString {
            for (syllable in syllables) {
                syllable.firstOrNull { it in 'a'..'z' }?.let { append(it) }
            }
        }
        return pinyin to initials
    }
}
