package com.tellabs.networktabula.presentation.probe

import android.content.ActivityNotFoundException
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tellabs.networktabula.domain.model.NetworkFilter
import com.tellabs.networktabula.domain.model.NetworkProbeResult
import com.tellabs.networktabula.domain.model.NetworkQueryStatus
import com.tellabs.networktabula.domain.model.ProbeReport
import com.tellabs.networktabula.domain.model.ProbeUidRow
import com.tellabs.networktabula.domain.model.ProbeWindow
import com.tellabs.networktabula.domain.model.SortOption
import com.tellabs.networktabula.domain.model.UidResolutionStatus
import com.tellabs.networktabula.domain.util.ByteFormatter
import com.tellabs.networktabula.presentation.theme.BorderInk
import com.tellabs.networktabula.presentation.theme.CardWhite
import com.tellabs.networktabula.presentation.theme.CoralDeep
import com.tellabs.networktabula.presentation.theme.Ink
import com.tellabs.networktabula.presentation.theme.InkMuted
import com.tellabs.networktabula.presentation.theme.MintBackground
import com.tellabs.networktabula.presentation.theme.MintDeep
import com.tellabs.networktabula.presentation.theme.MintSurface
import com.tellabs.networktabula.presentation.theme.SoftCoral
import com.tellabs.networktabula.presentation.theme.YellowDeep
import com.tellabs.networktabula.presentation.theme.YellowSurface
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CardBorder = BorderStroke(1.5.dp, BorderInk)
private val TimeFormatter = DateTimeFormatter.ofPattern("dd MMM HH:mm:ss", Locale.getDefault())

@Composable
fun ProbeScreen(
    viewModel: ProbeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionState(autoRunIfGranted = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val filteredRows = uiState.filteredRows

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MintBackground)
            .safeDrawingPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HeaderSection()
            }

            if (!uiState.hasUsageAccess) {
                item {
                    UsageAccessOnboardingCard(
                        revoked = uiState.permissionRevokedAfterProbe,
                        onOpenSettings = {
                            openUsageAccessSettings(context, viewModel)
                        },
                        onRecheck = {
                            viewModel.refreshPermissionState(autoRunIfGranted = true)
                        }
                    )
                }
            } else {
                item {
                    ControlsRow(
                        selectedWindow = uiState.selectedWindow,
                        isLoading = uiState.isLoading,
                        onSelectWindow = viewModel::selectWindow,
                        onRefresh = viewModel::runProbe
                    )
                }

                uiState.errorMessage?.let { error ->
                    item {
                        NoticeCard(
                            title = "Query Error",
                            body = error,
                            containerColor = SoftCoral,
                            contentColor = CoralDeep
                        )
                    }
                }

                if (uiState.isLoading && uiState.report == null) {
                    item {
                        LoadingCard()
                    }
                }

                uiState.report?.let { report ->
                    item {
                        TotalSummaryCard(report = report)
                    }

                    item {
                        TransportBreakdownRow(
                            wifi = report.wifiResult,
                            mobile = report.mobileResult
                        )
                    }

                    report.wifiResult.note?.let { note ->
                        item {
                            NoticeCard(
                                title = "Wi-Fi Note",
                                body = note,
                                containerColor = if (report.wifiResult.status == NetworkQueryStatus.FAILED) {
                                    SoftCoral
                                } else {
                                    YellowSurface
                                },
                                contentColor = if (report.wifiResult.status == NetworkQueryStatus.FAILED) {
                                    CoralDeep
                                } else {
                                    YellowDeep
                                }
                            )
                        }
                    }

                    report.mobileResult.note?.let { note ->
                        item {
                            NoticeCard(
                                title = "Mobile Note",
                                body = note,
                                containerColor = if (report.mobileResult.status == NetworkQueryStatus.FAILED) {
                                    SoftCoral
                                } else {
                                    YellowSurface
                                },
                                contentColor = if (report.mobileResult.status == NetworkQueryStatus.FAILED) {
                                    CoralDeep
                                } else {
                                    YellowDeep
                                }
                            )
                        }
                    }

                    item {
                        DiagnosticsCard(report = report)
                    }

                    item {
                        ListFilterCard(
                            networkFilter = uiState.networkFilter,
                            sortOption = uiState.sortOption,
                            showSystemApps = uiState.showSystemApps,
                            systemRowCount = uiState.systemRowCount,
                            onSelectFilter = viewModel::selectNetworkFilter,
                            onSelectSort = viewModel::selectSortOption,
                            onToggleSystemApps = viewModel::setShowSystemApps
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Apps & UIDs",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Ink
                            )
                            Text(
                                text = "Showing ${filteredRows.size} of ${report.rows.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted
                            )
                        }
                    }

                    if (report.rows.isEmpty()) {
                        item {
                            EmptyDataCard(
                                message = "No usage buckets returned for ${report.window.label}. Android flushes NetworkStats lazily (often 1–2h delay), so very recent apps may appear later."
                            )
                        }
                    } else if (filteredRows.isEmpty()) {
                        item {
                            val detail = when (uiState.networkFilter) {
                                NetworkFilter.ALL -> "No non-system entries with usage found."
                                NetworkFilter.WIFI -> "No entries match Wi-Fi usage with the current filter."
                                NetworkFilter.MOBILE -> "No entries match Mobile usage with the current filter."
                            }
                            EmptyDataCard(
                                message = "$detail Try switching the network filter or checking \"Show system apps\"."
                            )
                        }
                    } else {
                        items(
                            items = filteredRows,
                            key = { it.uid }
                        ) { row ->
                            UidProbeRowCard(
                                row = row,
                                activeFilter = uiState.networkFilter
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Local only · No INTERNET, READ_PHONE_STATE, QUERY_ALL_PACKAGES, VPN, or root.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted
                )
            }
        }
    }
}

@Composable
private fun HeaderSection() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Network Tabula",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Ink
            )
            Text(
                text = "Daily app data usage monitor",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted
            )
        }
        Surface(
            color = YellowSurface,
            shape = RoundedCornerShape(6.dp),
            border = CardBorder
        ) {
            Text(
                text = "M1.1 Probe",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = YellowDeep,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun UsageAccessOnboardingCard(
    revoked: Boolean,
    onOpenSettings: () -> Unit,
    onRecheck: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CardWhite,
        shape = RoundedCornerShape(8.dp),
        border = CardBorder
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = if (revoked) SoftCoral else YellowSurface,
                shape = RoundedCornerShape(6.dp),
                border = CardBorder
            ) {
                Text(
                    text = if (revoked) "Usage Access Revoked" else "Usage Access Needed",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (revoked) CoralDeep else YellowDeep,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Text(
                text = "Network Tabula reads Wi-Fi and mobile data totals directly from Android's NetworkStatsManager. Grant Usage Access in Settings so the app can run the API probe.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MintSurface,
                shape = RoundedCornerShape(6.dp),
                border = CardBorder
            ) {
                Text(
                    text = "Privacy: read-only, stays on your phone. No internet permission, no packet inspection, no VPN, no root.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MintDeep,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(6.dp),
                    border = CardBorder,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintSurface,
                        contentColor = MintDeep
                    )
                ) {
                    Text("Open Settings", fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onRecheck,
                    shape = RoundedCornerShape(6.dp),
                    border = CardBorder,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = YellowSurface,
                        contentColor = YellowDeep
                    )
                ) {
                    Text("Re-check", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ControlsRow(
    selectedWindow: ProbeWindow,
    isLoading: Boolean,
    onSelectWindow: (ProbeWindow) -> Unit,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProbeWindow.entries.forEach { window ->
            val selected = window == selectedWindow
            OutlinedButton(
                onClick = { onSelectWindow(window) },
                shape = RoundedCornerShape(6.dp),
                border = CardBorder,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (selected) YellowSurface else CardWhite,
                    contentColor = if (selected) YellowDeep else Ink
                )
            ) {
                Text(
                    text = window.label,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = onRefresh,
            enabled = !isLoading,
            shape = RoundedCornerShape(6.dp),
            border = CardBorder,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MintSurface,
                contentColor = MintDeep
            )
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MintDeep
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Run API probe",
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = if (isLoading) "Probing" else "Probe",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ListFilterCard(
    networkFilter: NetworkFilter,
    sortOption: SortOption,
    showSystemApps: Boolean,
    systemRowCount: Int,
    onSelectFilter: (NetworkFilter) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onToggleSystemApps: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CardWhite,
        shape = RoundedCornerShape(8.dp),
        border = CardBorder
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Filter & Sort",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Ink
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NetworkFilter.entries.forEach { filter ->
                    val selected = filter == networkFilter
                    OutlinedButton(
                        onClick = { onSelectFilter(filter) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(6.dp),
                        border = CardBorder,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selected) MintSurface else CardWhite,
                            contentColor = if (selected) MintDeep else Ink
                        )
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sort:",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = InkMuted
                )
                SortOption.entries.forEach { option ->
                    val selected = option == sortOption
                    OutlinedButton(
                        onClick = { onSelectSort(option) },
                        shape = RoundedCornerShape(6.dp),
                        border = CardBorder,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selected) YellowSurface else CardWhite,
                            contentColor = if (selected) YellowDeep else Ink
                        )
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleSystemApps(!showSystemApps) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Checkbox(
                    checked = showSystemApps,
                    onCheckedChange = onToggleSystemApps,
                    colors = CheckboxDefaults.colors(
                        checkedColor = MintDeep,
                        uncheckedColor = BorderInk,
                        checkmarkColor = MintBackground
                    ),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.size(4.dp))
                Text(
                    text = if (showSystemApps) {
                        "Show system apps ($systemRowCount)"
                    } else {
                        "Show system apps ($systemRowCount hidden)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Ink
                )
            }
        }
    }
}

@Composable
private fun TotalSummaryCard(report: ProbeReport) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MintSurface,
        shape = RoundedCornerShape(8.dp),
        border = CardBorder
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "${report.window.label} · Android NetworkStatsManager",
                style = MaterialTheme.typography.labelLarge,
                color = MintDeep
            )
            Text(
                text = ByteFormatter.format(report.combinedTotalBytes),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MintDeep
            )
            Text(
                text = "Checked ${formatTimestamp(report.collectedAtMillis, report.deviceInfo.timeZoneId)} · ${report.durationMillis} ms",
                style = MaterialTheme.typography.bodySmall,
                color = MintDeep.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun TransportBreakdownRow(
    wifi: NetworkProbeResult,
    mobile: NetworkProbeResult
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TransportCard(
            title = "Wi-Fi",
            result = wifi,
            containerColor = CardWhite,
            accentColor = MintDeep,
            modifier = Modifier.weight(1f)
        )
        TransportCard(
            title = "Mobile",
            result = mobile,
            containerColor = YellowSurface,
            accentColor = YellowDeep,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TransportCard(
    title: String,
    result: NetworkProbeResult,
    containerColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        border = CardBorder
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = accentColor
            )
            Text(
                text = ByteFormatter.format(result.totalBytes),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Ink
            )
            Text(
                text = "${statusLabel(result.status)} · ${result.bucketCount} buckets",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted
            )
        }
    }
}

@Composable
private fun DiagnosticsCard(report: ProbeReport) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CardWhite,
        shape = RoundedCornerShape(8.dp),
        border = CardBorder
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Probe Diagnostics",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Ink
            )
            Text(
                text = "${report.deviceInfo.manufacturer} ${report.deviceInfo.model} · Android ${report.deviceInfo.androidRelease} (API ${report.deviceInfo.sdkInt})",
                style = MaterialTheme.typography.bodySmall,
                color = Ink
            )
            Text(
                text = "Range (${report.deviceInfo.timeZoneId}): ${formatTimestamp(report.startTimeMillis, report.deviceInfo.timeZoneId)} → ${formatTimestamp(report.endTimeMillis, report.deviceInfo.timeZoneId)}",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted
            )
            Text(
                text = "UIDs: ${report.distinctUidCount} total · ${report.resolvedSingleCount} app · ${report.sharedUidCount} shared · ${report.specialUidCount} special · ${report.unresolvedUidCount} unresolved",
                style = MaterialTheme.typography.bodySmall,
                color = Ink
            )
            Text(
                text = "Note: Android flushes NetworkStats buckets lazily (often 1–2h delay), so apps used just now may appear later. Remaining unresolved UIDs are usually non-launcher services, clone/work profiles, or uninstalled apps.",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted
            )
        }
    }
}

@Composable
private fun UidProbeRowCard(
    row: ProbeUidRow,
    activeFilter: NetworkFilter
) {
    val badgeColor = when (row.resolutionStatus) {
        UidResolutionStatus.RESOLVED_SINGLE -> MintSurface
        UidResolutionStatus.SHARED_UID -> YellowSurface
        UidResolutionStatus.SPECIAL_UID -> Color(0xFFE9F2EC)
        UidResolutionStatus.UNRESOLVED -> SoftCoral
    }
    val badgeTextColor = when (row.resolutionStatus) {
        UidResolutionStatus.RESOLVED_SINGLE -> MintDeep
        UidResolutionStatus.SHARED_UID -> YellowDeep
        UidResolutionStatus.SPECIAL_UID -> Ink
        UidResolutionStatus.UNRESOLVED -> CoralDeep
    }
    val badgeLabel = when (row.resolutionStatus) {
        UidResolutionStatus.RESOLVED_SINGLE -> "App"
        UidResolutionStatus.SHARED_UID -> "Shared"
        UidResolutionStatus.SPECIAL_UID -> "Special"
        UidResolutionStatus.UNRESOLVED -> "Unresolved"
    }
    val primaryBytes = row.bytesFor(activeFilter)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CardWhite,
        shape = RoundedCornerShape(8.dp),
        border = CardBorder
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = row.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = ByteFormatter.format(primaryBytes),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = badgeColor,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeTextColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (row.isSystemApp) {
                        Surface(
                            color = YellowSurface,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "System",
                                style = MaterialTheme.typography.labelSmall,
                                color = YellowDeep,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "Wi-Fi ${ByteFormatter.format(row.wifiBytes)} · Mobile ${ByteFormatter.format(row.mobileBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted
                )
            }
        }
    }
}

@Composable
private fun NoticeCard(
    title: String,
    body: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        border = CardBorder
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor
            )
        }
    }
}

@Composable
private fun LoadingCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CardWhite,
        shape = RoundedCornerShape(8.dp),
        border = CardBorder
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.5.dp,
                color = MintDeep
            )
            Text(
                text = "Querying NetworkStatsManager...",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink
            )
        }
    }
}

@Composable
private fun EmptyDataCard(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CardWhite,
        shape = RoundedCornerShape(8.dp),
        border = CardBorder
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = InkMuted,
            modifier = Modifier.padding(14.dp)
        )
    }
}

private fun statusLabel(status: NetworkQueryStatus): String = when (status) {
    NetworkQueryStatus.SUCCESS -> "OK"
    NetworkQueryStatus.SUCCESS_EMPTY -> "Empty"
    NetworkQueryStatus.SUCCESS_LIMITED_PRE_Q -> "Limited (API<29)"
    NetworkQueryStatus.PERMISSION_DENIED -> "Denied"
    NetworkQueryStatus.FAILED -> "Error"
}

private fun formatTimestamp(epochMillis: Long, zoneIdStr: String): String {
    val zoneId = runCatching { ZoneId.of(zoneIdStr) }.getOrDefault(ZoneId.systemDefault())
    return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(TimeFormatter)
}

private fun openUsageAccessSettings(context: Context, viewModel: ProbeViewModel) {
    val intent = viewModel.createUsageAccessIntent()
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(
            context,
            "Could not open Usage Access settings on this device.",
            Toast.LENGTH_LONG
        ).show()
    }
}
