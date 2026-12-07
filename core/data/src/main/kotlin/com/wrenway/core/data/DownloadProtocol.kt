package com.wrenway.core.data

internal data class ContentRange(val start: Long, val end: Long, val total: Long)

internal object DownloadProtocol {
    private val pattern = Regex("^bytes (\\d+)-(\\d+)/(\\d+|\\*)$")

    fun parseContentRange(value: String?): ContentRange? {
        val match = pattern.find(value?.trim().orEmpty()) ?: return null
        val (start, end, total) = match.destructured
        return ContentRange(
            start = start.toLongOrNull() ?: return null,
            end = end.toLongOrNull() ?: return null,
            total = if (total == "*") 0L else total.toLongOrNull() ?: return null,
        )
    }
}
