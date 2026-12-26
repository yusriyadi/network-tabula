package com.tellabs.networktabula.domain.model

enum class ProbeWindow(val label: String) {
    TODAY("Today"),
    LAST_24_HOURS("Last 24h")
}

enum class NetworkFilter(val label: String) {
    ALL("All"),
    WIFI("Wi-Fi"),
    MOBILE("Mobile")
}

enum class SortOption(val label: String) {
    USAGE("Usage ↓"),
    NAME("Name A–Z")
}

enum class TransportKind {
    WIFI,
    MOBILE
}

enum class UidResolutionStatus {
    RESOLVED_SINGLE,
    SHARED_UID,
    SPECIAL_UID,
    UNRESOLVED
}

enum class NetworkQueryStatus {
    SUCCESS,
    SUCCESS_EMPTY,
    SUCCESS_LIMITED_PRE_Q,
    PERMISSION_DENIED,
    FAILED
}

data class RawBucket(
    val uid: Int,
    val rxBytes: Long,
    val txBytes: Long
)

data class UidBytes(
    val uid: Int,
    val rxBytes: Long,
    val txBytes: Long
) {
    val totalBytes: Long get() = rxBytes + txBytes
}

data class NetworkProbeResult(
    val transport: TransportKind,
    val status: NetworkQueryStatus,
    val bucketCount: Int,
    val uidTotals: Map<Int, UidBytes>,
    val totalRxBytes: Long,
    val totalTxBytes: Long,
    val note: String? = null
) {
    val totalBytes: Long get() = totalRxBytes + totalTxBytes
}

data class ProbeUidRow(
    val uid: Int,
    val displayName: String,
    val subtitle: String,
    val resolutionStatus: UidResolutionStatus,
    val isSystemApp: Boolean,
    val wifiBytes: Long,
    val mobileBytes: Long,
    val totalBytes: Long
) {
    fun bytesFor(filter: NetworkFilter): Long = when (filter) {
        NetworkFilter.ALL -> totalBytes
        NetworkFilter.WIFI -> wifiBytes
        NetworkFilter.MOBILE -> mobileBytes
    }
}

data class ProbeDeviceInfo(
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val sdkInt: Int,
    val timeZoneId: String
)

data class ProbeReport(
    val window: ProbeWindow,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val collectedAtMillis: Long,
    val durationMillis: Long,
    val deviceInfo: ProbeDeviceInfo,
    val wifiResult: NetworkProbeResult,
    val mobileResult: NetworkProbeResult,
    val rows: List<ProbeUidRow>,
    val resolvedSingleCount: Int,
    val sharedUidCount: Int,
    val specialUidCount: Int,
    val unresolvedUidCount: Int
) {
    val combinedTotalBytes: Long
        get() = wifiResult.totalBytes + mobileResult.totalBytes

    val distinctUidCount: Int
        get() = rows.size
}
