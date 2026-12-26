package com.tellabs.networktabula

import com.tellabs.networktabula.domain.model.RawBucket
import com.tellabs.networktabula.domain.util.BucketAggregator
import org.junit.Assert.assertEquals
import org.junit.Test

class BucketAggregationTest {
    @Test
    fun aggregatesMultipleBucketsAndPreservesSpecialUids() {
        val buckets = listOf(
            RawBucket(uid = 10200, rxBytes = 100L, txBytes = 50L),
            RawBucket(uid = 10200, rxBytes = 400L, txBytes = 250L),
            RawBucket(uid = -4, rxBytes = 1000L, txBytes = 0L), // UID_REMOVED
            RawBucket(uid = -5, rxBytes = 200L, txBytes = 300L), // UID_TETHERING
            RawBucket(uid = 10300, rxBytes = -10L, txBytes = 40L) // clamp negative
        )

        val aggregated = BucketAggregator.aggregateByUid(buckets)

        assertEquals(4, aggregated.size)
        assertEquals(500L, aggregated[10200]?.rxBytes)
        assertEquals(300L, aggregated[10200]?.txBytes)
        assertEquals(800L, aggregated[10200]?.totalBytes)
        assertEquals(1000L, aggregated[-4]?.totalBytes)
        assertEquals(500L, aggregated[-5]?.totalBytes)
        assertEquals(40L, aggregated[10300]?.totalBytes)
    }
}
