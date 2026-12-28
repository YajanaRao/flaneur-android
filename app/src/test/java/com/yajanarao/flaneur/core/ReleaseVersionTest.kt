package com.yajanarao.flaneur.core

import org.junit.Assert.*
import org.junit.Test

class ReleaseVersionTest {
    @Test fun stableTagsSortNumerically() {
        val codes = listOf("v1.0.0", "v1.0.9", "v1.0.10", "v1.1.0", "v1.999.999", "v2.0.0")
            .map { releaseCode(it)!! }
        assertEquals(1_000_000, codes.first())
        assertTrue(codes.zipWithNext().all { (a, b) -> a < b })
    }

    @Test fun rejectsAmbiguousOrUnstableTags() {
        for (tag in listOf("v1.1.0-beta", "v1.00.0", "v1.0.1000", "v1.0", "../v2.0.0")) {
            assertNull(releaseCode(tag))
        }
    }
}
