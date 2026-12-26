package com.tellabs.networktabula.presentation.probe

import com.tellabs.networktabula.domain.model.NetworkFilter
import com.tellabs.networktabula.domain.model.ProbeReport
import com.tellabs.networktabula.domain.model.ProbeUidRow
import com.tellabs.networktabula.domain.model.ProbeWindow
import com.tellabs.networktabula.domain.model.SortOption
import com.tellabs.networktabula.domain.util.ProbeListFilter

data class ProbeUiState(
    val hasUsageAccess: Boolean = false,
    val permissionRevokedAfterProbe: Boolean = false,
    val selectedWindow: ProbeWindow = ProbeWindow.TODAY,
    val networkFilter: NetworkFilter = NetworkFilter.ALL,
    val sortOption: SortOption = SortOption.USAGE,
    val showSystemApps: Boolean = true,
    val isLoading: Boolean = false,
    val report: ProbeReport? = null,
    val errorMessage: String? = null
) {
    val filteredRows: List<ProbeUidRow>
        get() = report?.let {
            ProbeListFilter.apply(
                rows = it.rows,
                networkFilter = networkFilter,
                sortOption = sortOption,
                showSystemApps = showSystemApps
            )
        }.orEmpty()

    val systemRowCount: Int
        get() = report?.rows?.count { it.isSystemApp } ?: 0
}
