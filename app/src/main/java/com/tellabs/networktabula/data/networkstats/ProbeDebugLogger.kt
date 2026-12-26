package com.tellabs.networktabula.data.networkstats

import android.util.Log
import com.tellabs.networktabula.BuildConfig
import com.tellabs.networktabula.domain.model.ProbeReport
import com.tellabs.networktabula.domain.util.ByteFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug-only diagnostic logger for Milestone 1 verification.
 * Emits nothing in release builds per PRD Section 11 (Milestone 1).
 */
@Singleton
class ProbeDebugLogger @Inject constructor() {
    fun logReport(report: ProbeReport) {
        if (!BuildConfig.DEBUG) return

        Log.d(
            TAG,
            buildString {
                append("Probe window=${report.window.name} ")
                append("range=[${report.startTimeMillis}..${report.endTimeMillis}] ")
                append("tz=${report.deviceInfo.timeZoneId} ")
                append("durationMs=${report.durationMillis} ")
                append("api=${report.deviceInfo.sdkInt} (${report.deviceInfo.androidRelease}) ")
                append("device=${report.deviceInfo.manufacturer} ${report.deviceInfo.model}\n")
                append("  WIFI: status=${report.wifiResult.status} ")
                append("buckets=${report.wifiResult.bucketCount} ")
                append("total=${ByteFormatter.format(report.wifiResult.totalBytes)} ")
                append("uids=${report.wifiResult.uidTotals.size}\n")
                append("  MOBILE: status=${report.mobileResult.status} ")
                append("buckets=${report.mobileResult.bucketCount} ")
                append("total=${ByteFormatter.format(report.mobileResult.totalBytes)} ")
                append("uids=${report.mobileResult.uidTotals.size}\n")
                append("  UID resolution: single=${report.resolvedSingleCount} ")
                append("shared=${report.sharedUidCount} ")
                append("special=${report.specialUidCount} ")
                append("unresolved=${report.unresolvedUidCount}")
            }
        )
    }

    private companion object {
        const val TAG = "NetworkTabulaProbe"
    }
}
