package com.liangqing.photos.nas

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream

object MultiStatusParser {

    private const val START = XmlPullParser.START_TAG
    private const val END = XmlPullParser.END_TAG

    fun parse(stream: InputStream): List<NasItem> {
        // 必须开启命名空间处理：否则 getName() 返回带前缀的 "D:response"，所有标签匹配都会落空。
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
            .apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                setInput(stream, null)
            }
        val items = mutableListOf<NasItem>()

        var href: String? = null
        var committedSize: Long? = null
        var committedCollection = false
        var committedModified: String? = null

        var propSize: Long? = null
        var propCollection = false
        var propModified: String? = null
        var propStatusOk = true
        var insideResourceType = false
        var rootClosed = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == START) {
                when (parser.name) {
                    "response" -> {
                        href = null
                        committedSize = null
                        committedCollection = false
                        committedModified = null
                    }

                    "href" -> href = text(parser)

                    "propstat" -> {
                        propSize = null
                        propCollection = false
                        propModified = null
                        propStatusOk = true
                    }

                    "status" -> propStatusOk = text(parser).trim().startsWith("HTTP/1.1 2")
                    "getcontentlength" -> propSize = text(parser).trim().toLongOrNull()
                    "getlastmodified" -> propModified = text(parser)
                    "resourcetype" -> insideResourceType = true
                    "collection" -> if (insideResourceType) propCollection = true
                }
            } else if (event == END) {
                when (parser.name) {
                    "multistatus" -> rootClosed = true

                    "resourcetype" -> insideResourceType = false

                    "propstat" -> if (propStatusOk) {
                        propSize?.let { committedSize = it }
                        if (propCollection) committedCollection = true
                        propModified?.let { committedModified = it }
                    }

                    "response" -> href?.let { raw ->
                        val path = NasPath.of(NasEncoding.decode(raw.trim()))
                        items += NasItem(
                            path = path,
                            displayName = path.name,
                            sizeBytes = committedSize,
                            isCollection = committedCollection || raw.trim().endsWith("/"),
                            lastModified = committedModified
                        )
                    }
                }
            }
            event = parser.next()
        }

        if (!rootClosed) {
            throw TruncatedMultiStatusException(items.size)
        }
        return items
    }

    private fun text(parser: XmlPullParser): String =
        try {
            parser.nextText() ?: ""
        } catch (e: XmlPullParserException) {
            ""
        }
}

class TruncatedMultiStatusException(val entriesBeforeTruncation: Int) :
    IllegalStateException("PROPFIND 响应在闭合根标签前结束，已读出 $entriesBeforeTruncation 条；不可视为空目录")
