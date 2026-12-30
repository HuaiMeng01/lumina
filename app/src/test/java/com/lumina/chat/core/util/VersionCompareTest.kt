package com.lumina.chat.core.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionCompareTest {
    @Test
    fun comparesVersionPartsNumerically() {
        assertTrue(VersionCompare.isNewer("v0.1.10", "0.1.2"))
        assertTrue(VersionCompare.isNewer("0.2.0", "0.1.9"))
        assertFalse(VersionCompare.isNewer("0.1.0", "0.1.0"))
        assertFalse(VersionCompare.isNewer("0.1.0-debug", "0.1.0"))
        assertFalse(VersionCompare.isNewer("v0.1.0", "0.1.1"))
    }

    @Test
    fun handlesLeadingVPrefixAndSuffixes() {
        assertTrue(VersionCompare.isNewer("v1.0.0", "v0.9.9"))
        assertTrue(VersionCompare.isNewer("release-0.1.2", "0.1.1"))
        assertTrue(VersionCompare.isNewer("0.1", "0.0.9"))
    }

    @Test
    fun comparesPatchSuffixAfterBaseVersion() {
        assertTrue(VersionCompare.isNewer("1.1.3-01b", "1.1.3"))
        assertTrue(VersionCompare.isNewer("1.1.4-01b", "1.1.4"))
        assertTrue(VersionCompare.isNewer("1.1.4-02b", "1.1.4-01b"))
        assertTrue(VersionCompare.isNewer("1.1.4-01b", "1.1.3"))
        assertTrue(VersionCompare.isNewer("1.1.4-01b", "1.1.3-01b"))
        assertTrue(VersionCompare.isNewer("1.1.3-02b", "1.1.3-01b"))
        assertFalse(VersionCompare.isNewer("1.1.3-01b", "1.1.3-02b"))
        assertFalse(VersionCompare.isNewer("1.1.3-01b", "1.1.4"))
        assertTrue(VersionCompare.isNewer("1.1.3-01b", "1.1.2-09b"))
        assertFalse(VersionCompare.isNewer("1.1.3-01b-debug", "1.1.3-01b"))
    }
}