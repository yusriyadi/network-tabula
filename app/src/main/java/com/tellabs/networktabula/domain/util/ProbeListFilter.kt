package com.tellabs.networktabula.domain.util

import com.tellabs.networktabula.domain.model.NetworkFilter
import com.tellabs.networktabula.domain.model.ProbeUidRow
import com.tellabs.networktabula.domain.model.SortOption

/**
 * Pure filtering and sorting helper for the Milestone 1 UID/app usage list.
 */
object ProbeListFilter {
    fun apply(
        rows: List<ProbeUidRow>,
        networkFilter: NetworkFilter,
        sortOption: SortOption,
        showSystemApps: Boolean
    ): List<ProbeUidRow> {
        val filtered = rows.filter { row ->
            val matchesSystem = showSystemApps || !row.isSystemApp
            val matchesNetwork = when (networkFilter) {
                NetworkFilter.ALL -> row.totalBytes > 0L
                NetworkFilter.WIFI -> row.wifiBytes > 0L
                NetworkFilter.MOBILE -> row.mobileBytes > 0L
            }
            matchesSystem && matchesNetwork
        }

        return when (sortOption) {
            SortOption.USAGE -> filtered.sortedWith(
                compareByDescending<ProbeUidRow> { it.bytesFor(networkFilter) }
                    .thenBy { it.displayName.lowercase() }
            )

            SortOption.NAME -> filtered.sortedWith(
                compareBy<ProbeUidRow> { it.displayName.lowercase() }
                    .thenByDescending { it.bytesFor(networkFilter) }
            )
        }
    }
}
