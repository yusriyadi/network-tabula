package com.tellabs.networktabula

import com.tellabs.networktabula.domain.model.NetworkFilter
import com.tellabs.networktabula.domain.model.ProbeUidRow
import com.tellabs.networktabula.domain.model.SortOption
import com.tellabs.networktabula.domain.model.UidResolutionStatus
import com.tellabs.networktabula.domain.util.ProbeListFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class ProbeListFilterTest {
    private val sampleRows = listOf(
        ProbeUidRow(
            uid = 10100,
            displayName = "YouTube",
            subtitle = "UID 10100 · com.google.android.youtube",
            resolutionStatus = UidResolutionStatus.RESOLVED_SINGLE,
            isSystemApp = false,
            wifiBytes = 500L,
            mobileBytes = 100L,
            totalBytes = 600L
        ),
        ProbeUidRow(
            uid = 10101,
            displayName = "alpha App",
            subtitle = "UID 10101 · com.example.alpha",
            resolutionStatus = UidResolutionStatus.RESOLVED_SINGLE,
            isSystemApp = false,
            wifiBytes = 0L,
            mobileBytes = 400L,
            totalBytes = 400L
        ),
        ProbeUidRow(
            uid = 1000,
            displayName = "Android System",
            subtitle = "System UID (1000)",
            resolutionStatus = UidResolutionStatus.SPECIAL_UID,
            isSystemApp = true,
            wifiBytes = 900L,
            mobileBytes = 50L,
            totalBytes = 950L
        )
    )

    @Test
    fun filtersByWifiAndSortsByWifiUsageDescending() {
        val result = ProbeListFilter.apply(
            rows = sampleRows,
            networkFilter = NetworkFilter.WIFI,
            sortOption = SortOption.USAGE,
            showSystemApps = true
        )
        assertEquals(listOf("Android System", "YouTube"), result.map { it.displayName })
    }

    @Test
    fun filtersByMobileAndHidesSystemApps() {
        val result = ProbeListFilter.apply(
            rows = sampleRows,
            networkFilter = NetworkFilter.MOBILE,
            sortOption = SortOption.USAGE,
            showSystemApps = false
        )
        assertEquals(listOf("alpha App", "YouTube"), result.map { it.displayName })
    }

    @Test
    fun sortsByNameCaseInsensitive() {
        val result = ProbeListFilter.apply(
            rows = sampleRows,
            networkFilter = NetworkFilter.ALL,
            sortOption = SortOption.NAME,
            showSystemApps = true
        )
        assertEquals(
            listOf("alpha App", "Android System", "YouTube"),
            result.map { it.displayName }
        )
    }

    @Test
    fun hidesSystemAppsOnAllFilter() {
        val result = ProbeListFilter.apply(
            rows = sampleRows,
            networkFilter = NetworkFilter.ALL,
            sortOption = SortOption.USAGE,
            showSystemApps = false
        )
        assertEquals(listOf("YouTube", "alpha App"), result.map { it.displayName })
    }
}
