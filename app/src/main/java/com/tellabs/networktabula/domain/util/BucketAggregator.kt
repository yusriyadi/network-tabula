package com.tellabs.networktabula.domain.util

import com.tellabs.networktabula.domain.model.RawBucket
import com.tellabs.networktabula.domain.model.UidBytes

/**
 * Pure aggregation helper that merges multiple NetworkStats buckets per UID.
 * Does not discard negative/special UIDs (e.g. UID_REMOVED, UID_TETHERING).
 */
object BucketAggregator {
    fun aggregateByUid(buckets: Iterable<RawBucket>): Map<Int, UidBytes> {
        val totals = LinkedHashMap<Int, Pair<Long, Long>>()
        for (bucket in buckets) {
            val rx = bucket.rxBytes.coerceAtLeast(0L)
            val tx = bucket.txBytes.coerceAtLeast(0L)
            val current = totals[bucket.uid]
            if (current == null) {
                totals[bucket.uid] = rx to tx
            } else {
                totals[bucket.uid] = (current.first + rx) to (current.second + tx)
            }
        }
        return totals.mapValues { (uid, pair) ->
            UidBytes(
                uid = uid,
                rxBytes = pair.first,
                txBytes = pair.second
            )
        }
    }
}
