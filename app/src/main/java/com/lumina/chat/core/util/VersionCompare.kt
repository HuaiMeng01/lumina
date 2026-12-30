package com.lumina.chat.core.util

/**
 * 比较版本号（支持 `v0.1.1`、`0.1.1-debug`，以及测试版 `1.3.1-01b` 这类写法）。
 * 规则：`1.3.1 < 1.3.1-01b < 1.3.1-02b < 1.3.2`；
 * 数字段逐段比较，主版本相同时再比较 `-NNb` 测试版序号。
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
        val leftFix = parseFix(left)
        val rightFix = parseFix(right)
        if (leftFix != rightFix) return leftFix.compareTo(rightFix)
        return 0
    }

    fun isNewer(remote: String, current: String): Boolean = compare(remote, current) > 0

    /** 是否为 `1.3.1-01b` 这类测试版 */
    fun isBetaVersion(raw: String): Boolean = FIX_REGEX.containsMatchIn(normalize(raw))

    /** 测试版所属的基准正式版：`1.3.1-02b` → `1.3.1` */
    fun betaBaseVersion(raw: String): String? {
        val normalized = normalize(raw)
        val match = FIX_REGEX.find(normalized) ?: return null
        return normalized.substring(0, match.range.first).ifBlank { null }
    }

    /** 上一个补丁正式版：`1.3.2` → `1.3.1`，用于把基准 `1.3.1` 的测试版日志汇总进 `1.3.2` */
    fun previousPatchVersion(raw: String): String? {
        val normalized = normalize(raw)
        if (isBetaVersion(normalized)) return null
        val match = VERSION_REGEX.find(normalized) ?: return null
        val parts = match.groupValues[1].split('.').map { it.toIntOrNull() ?: return null }.toMutableList()
        if (parts.isEmpty() || parts.last() <= 0) return null
        parts[parts.lastIndex] = parts.last() - 1
        return parts.joinToString(".")
    }

    private fun normalize(raw: String): String = raw.trim().removePrefix("v").removePrefix("V")

    private fun parse(raw: String): List<Int> {
        val normalized = normalize(raw)
        val match = VERSION_REGEX.find(normalized) ?: return listOf(0)
        return match.groupValues[1].split('.').map { it.toIntOrNull() ?: 0 }
    }

    private fun parseFix(raw: String): Int {
        val normalized = normalize(raw)
        return FIX_REGEX.find(normalized)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    private val VERSION_REGEX = Regex("(\\d+(?:\\.\\d+)*)")
    private val FIX_REGEX = Regex("-0*(\\d+)b(?:-|$)")
}
