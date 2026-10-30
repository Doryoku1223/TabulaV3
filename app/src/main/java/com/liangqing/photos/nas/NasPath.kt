package com.liangqing.photos.nas

@JvmInline
value class NasPath(val value: String) {

    val name: String
        get() = value.substringAfterLast('/')

    val isRoot: Boolean
        get() = value == ROOT

    fun child(segment: String) =
        NasPath(if (isRoot) "$ROOT$segment" else "$value/$segment")

    /** `/a/b` 的父级是 `/a`；`/a` 的父级是根。 */
    fun parent(): NasPath = NasPath(value.substringBeforeLast('/', ROOT).ifEmpty { ROOT })

    fun startsWith(prefix: NasPath): Boolean =
        value == prefix.value || value.startsWith("${prefix.value}/")

    companion object {
        const val ROOT = "/"

        fun of(rawPath: String): NasPath = NasPath(normalize(rawPath))

        internal fun normalize(rawPath: String): String {
            val withLeading = if (rawPath.startsWith(ROOT)) rawPath else "$ROOT$rawPath"
            if (withLeading == ROOT) return ROOT
            return withLeading.trimEnd('/')
        }
    }
}
