package com.tellabs.networktabula.presentation.probe

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tellabs.networktabula.data.networkstats.NetworkStatsDataSource
import com.tellabs.networktabula.data.networkstats.UsageAccessChecker
import com.tellabs.networktabula.domain.model.NetworkFilter
import com.tellabs.networktabula.domain.model.NetworkQueryStatus
import com.tellabs.networktabula.domain.model.ProbeWindow
import com.tellabs.networktabula.domain.model.SortOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProbeViewModel @Inject constructor(
    private val usageAccessChecker: UsageAccessChecker,
    private val dataSource: NetworkStatsDataSource
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProbeUiState())
    val uiState: StateFlow<ProbeUiState> = _uiState.asStateFlow()

    init {
        refreshPermissionState(autoRunIfGranted = true)
    }

    fun refreshPermissionState(autoRunIfGranted: Boolean = false) {
        val granted = usageAccessChecker.hasUsageAccess()
        val previouslyGranted = _uiState.value.hasUsageAccess
        val hadReport = _uiState.value.report != null

        _uiState.update { state ->
            state.copy(
                hasUsageAccess = granted,
                permissionRevokedAfterProbe = !granted && (previouslyGranted || hadReport),
                report = if (granted) state.report else null,
                errorMessage = if (granted) state.errorMessage else null
            )
        }

        val shouldAutoRun = granted &&
            !_uiState.value.isLoading &&
            (_uiState.value.report == null || (autoRunIfGranted && !previouslyGranted))
        if (shouldAutoRun) {
            runProbe()
        }
    }

    fun selectWindow(window: ProbeWindow) {
        if (_uiState.value.selectedWindow == window) return
        _uiState.update { it.copy(selectedWindow = window) }
        if (_uiState.value.hasUsageAccess) {
            runProbe()
        }
    }

    fun selectNetworkFilter(filter: NetworkFilter) {
        _uiState.update { it.copy(networkFilter = filter) }
    }

    fun selectSortOption(option: SortOption) {
        _uiState.update { it.copy(sortOption = option) }
    }

    fun setShowSystemApps(show: Boolean) {
        _uiState.update { it.copy(showSystemApps = show) }
    }

    fun runProbe() {
        val granted = usageAccessChecker.hasUsageAccess()
        if (!granted) {
            _uiState.update {
                it.copy(
                    hasUsageAccess = false,
                    permissionRevokedAfterProbe = it.report != null,
                    isLoading = false,
                    report = null
                )
            }
            return
        }

        val window = _uiState.value.selectedWindow
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    hasUsageAccess = true,
                    permissionRevokedAfterProbe = false,
                    isLoading = true,
                    errorMessage = null
                )
            }
            try {
                val report = dataSource.runProbe(window)
                val bothDenied = report.wifiResult.status == NetworkQueryStatus.PERMISSION_DENIED &&
                    report.mobileResult.status == NetworkQueryStatus.PERMISSION_DENIED
                _uiState.update {
                    it.copy(
                        hasUsageAccess = !bothDenied,
                        permissionRevokedAfterProbe = bothDenied,
                        isLoading = false,
                        report = if (bothDenied) null else report
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Probe failed: ${e.javaClass.simpleName}: ${e.message ?: "unknown error"}"
                    )
                }
            }
        }
    }

    fun createUsageAccessIntent(): Intent = usageAccessChecker.createUsageAccessSettingsIntent()
}
