package com.liangqing.photos.nas

object NasEncoding {

    private val HEX = "0123456789ABCDEF".toCharArray()

    fun decode(href: String): String {
        if (!href.contains('%')) return href

        val out = StringBuilder(href.length)
        val pending = ArrayList<Byte>(8)
        var i = 0

        while (i < href.length) {
            val c = href[i]
            if (c == '%' && i + 2 < href.length) {
                val hi = hexDigit(href[i + 1])
                val lo = hexDigit(href[i + 2])
                if (hi >= 0 && lo >= 0) {
                    pending.add(((hi shl 4) or lo).toByte())
                    i += 3
                    continue
                }
            }

            flushPending(out, pending)
            out.append(c)
            i++
        }

        flushPending(out, pending)
        return out.toString()
    }

    private fun flushPending(out: StringBuilder, pending: ArrayList<Byte>) {
        if (pending.isEmpty()) return
        out.append(pending.toByteArray().toString(Charsets.UTF_8))
        pending.clear()
    }

    fun encode(path: String): String {
        val sb = StringBuilder(path.length + 16)
        for (byte in path.toByteArray(Charsets.UTF_8)) {
            val b = byte.toInt() and 0xFF
            if (isUnreserved(b)) sb.append(b.toChar()) else {
                sb.append('%')
                sb.append(HEX[b ushr 4])
                sb.append(HEX[b and 0x0F])
            }
        }
        return sb.toString()
    }

    private fun isUnreserved(b: Int) =
        (b in 'a'.code..'z'.code) || (b in 'A'.code..'Z'.code) || (b in '0'.code..'9'.code) ||
            b == '-'.code || b == '.'.code || b == '_'.code || b == '~'.code || b == '/'.code

    private fun hexDigit(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> -1
    }
}
