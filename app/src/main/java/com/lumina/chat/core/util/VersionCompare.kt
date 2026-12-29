package com.lumina.chat.core.util

/**
 * 比较版本号（支持 `v0.1.1`、`0.1.1-debug` 这类写法）。
 * 按数字段逐段比较，缺失段按 0 处理。
 */
object VersionCompare {
    fun compare(left: String, right: String): Int {
        val leftParts = parse(left)
        val rightParts = parse(right)
        val size = maxOf(leftParts.size, rightParts.size)
        for (index in 0 until size) {
            val a = leftParts.getOrElse(index) { 0 }
            val b = rightParts.getOrElse(index) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }

    fun isNewer(remote: String, current: String): Boolean = compare(remote, current) > 0

    private fun parse(raw: String): List<Int> {
        val normalized = raw.trim().removePrefix("v").removePrefix("V")
        val match = VERSION_REGEX.find(normalized) ?: return listOf(0)
        return match.groupValues[1].split('.').map { it.toIntOrNull() ?: 0 }
    }

    private val VERSION_REGEX = Regex("(\\d+(?:\\.\\d+)*)")
}
