package com.tellabs.networktabula.data.networkstats

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.RemoteException
import android.os.SystemClock
import com.tellabs.networktabula.di.IoDispatcher
import com.tellabs.networktabula.domain.model.NetworkProbeResult
import com.tellabs.networktabula.domain.model.NetworkQueryStatus
import com.tellabs.networktabula.domain.model.ProbeDeviceInfo
import com.tellabs.networktabula.domain.model.ProbeReport
import com.tellabs.networktabula.domain.model.ProbeUidRow
import com.tellabs.networktabula.domain.model.ProbeWindow
import com.tellabs.networktabula.domain.model.RawBucket
import com.tellabs.networktabula.domain.model.TransportKind
import com.tellabs.networktabula.domain.model.UidResolutionStatus
import com.tellabs.networktabula.domain.util.BucketAggregator
import com.tellabs.networktabula.domain.util.DayBounds
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Milestone 1 platform data source for proving NetworkStatsManager behavior.
 * Queries querySummary() (not queryDetails()) separately for Wi-Fi and mobile
 * with subscriberId = null to avoid requesting READ_PHONE_STATE.
 */
@Singleton
class NetworkStatsDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val debugLogger: ProbeDebugLogger
) {
    suspend fun runProbe(window: ProbeWindow): ProbeReport = withContext(ioDispatcher) {
        val startedAt = SystemClock.elapsedRealtime()
        val nowMillis = System.currentTimeMillis()
        val zoneId = ZoneId.systemDefault()
        val bounds = DayBounds.forWindow(window = window, nowMillis = nowMillis, zoneId = zoneId)

        val statsManager = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
        val wifiResult = if (statsManager == null) {
            unavailableResult(TransportKind.WIFI, "NetworkStatsManager unavailable on this device.")
        } else {
            @Suppress("DEPRECATION")
            queryTransport(
                statsManager = statsManager,
                transport = TransportKind.WIFI,
                networkType = ConnectivityManager.TYPE_WIFI,
                startTimeMillis = bounds.startTimeMillis,
                endTimeMillis = bounds.endTimeMillis
            )
        }

        val mobileResult = if (statsManager == null) {
            unavailableResult(TransportKind.MOBILE, "NetworkStatsManager unavailable on this device.")
        } else {
            @Suppress("DEPRECATION")
            queryTransport(
                statsManager = statsManager,
                transport = TransportKind.MOBILE,
                networkType = ConnectivityManager.TYPE_MOBILE,
                startTimeMillis = bounds.startTimeMillis,
                endTimeMillis = bounds.endTimeMillis
            )
        }

        val visibleAppsByUid = buildVisibleAppsIndex()
        val allUids = (wifiResult.uidTotals.keys + mobileResult.uidTotals.keys).toSortedSet()
        var singleCount = 0
        var sharedCount = 0
        var specialCount = 0
        var unresolvedCount = 0

        val rows = allUids.map { uid ->
            val resolved = resolveUid(uid, visibleAppsByUid)
            when (resolved.status) {
                UidResolutionStatus.RESOLVED_SINGLE -> singleCount++
                UidResolutionStatus.SHARED_UID -> sharedCount++
                UidResolutionStatus.SPECIAL_UID -> specialCount++
                UidResolutionStatus.UNRESOLVED -> unresolvedCount++
            }
            val wifiBytes = wifiResult.uidTotals[uid]?.totalBytes ?: 0L
            val mobileBytes = mobileResult.uidTotals[uid]?.totalBytes ?: 0L
            ProbeUidRow(
                uid = uid,
                displayName = resolved.displayName,
                subtitle = resolved.subtitle,
                resolutionStatus = resolved.status,
                isSystemApp = resolved.isSystemApp,
                wifiBytes = wifiBytes,
                mobileBytes = mobileBytes,
                totalBytes = wifiBytes + mobileBytes
            )
        }.sortedByDescending { it.totalBytes }

        val report = ProbeReport(
            window = window,
            startTimeMillis = bounds.startTimeMillis,
            endTimeMillis = bounds.endTimeMillis,
            collectedAtMillis = nowMillis,
            durationMillis = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L),
            deviceInfo = ProbeDeviceInfo(
                manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Unknown" },
                model = Build.MODEL.orEmpty().ifBlank { "Unknown" },
                androidRelease = Build.VERSION.RELEASE.orEmpty().ifBlank { "Unknown" },
                sdkInt = Build.VERSION.SDK_INT,
                timeZoneId = bounds.zoneId
            ),
            wifiResult = wifiResult,
            mobileResult = mobileResult,
            rows = rows,
            resolvedSingleCount = singleCount,
            sharedUidCount = sharedCount,
            specialUidCount = specialCount,
            unresolvedUidCount = unresolvedCount
        )
        debugLogger.logReport(report)
        report
    }

    private fun queryTransport(
        statsManager: NetworkStatsManager,
        transport: TransportKind,
        networkType: Int,
        startTimeMillis: Long,
        endTimeMillis: Long
    ): NetworkProbeResult {
        val rawBuckets = ArrayList<RawBucket>()
        return try {
            val networkStats = statsManager.querySummary(
                networkType,
                null,
                startTimeMillis,
                endTimeMillis
            )
            if (networkStats == null) {
                return NetworkProbeResult(
                    transport = transport,
                    status = NetworkQueryStatus.SUCCESS_EMPTY,
                    bucketCount = 0,
                    uidTotals = emptyMap(),
                    totalRxBytes = 0L,
                    totalTxBytes = 0L,
                    note = preQMobileNoteIfApplicable(transport, empty = true)
                )
            }

            val bucket = NetworkStats.Bucket()
            networkStats.use { stats ->
                while (stats.hasNextBucket()) {
                    if (!stats.getNextBucket(bucket)) break
                    rawBuckets.add(
                        RawBucket(
                            uid = bucket.uid,
                            rxBytes = bucket.rxBytes,
                            txBytes = bucket.txBytes
                        )
                    )
                }
            }

            val uidTotals = BucketAggregator.aggregateByUid(rawBuckets)
            val totalRx = uidTotals.values.sumOf { it.rxBytes }
            val totalTx = uidTotals.values.sumOf { it.txBytes }
            val isEmpty = rawBuckets.isEmpty() || (totalRx + totalTx == 0L)
            val isPreQMobile = transport == TransportKind.MOBILE &&
                Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

            val status = when {
                isPreQMobile && isEmpty -> NetworkQueryStatus.SUCCESS_LIMITED_PRE_Q
                isEmpty -> NetworkQueryStatus.SUCCESS_EMPTY
                else -> NetworkQueryStatus.SUCCESS
            }
            val note = when {
                isPreQMobile ->
                    "Android < 10 (API ${Build.VERSION.SDK_INT}): queried with subscriberId = null (no READ_PHONE_STATE). Mobile data may read 0 or incomplete."
                isEmpty -> "Android returned no usage buckets for this window."
                else -> null
            }

            NetworkProbeResult(
                transport = transport,
                status = status,
                bucketCount = rawBuckets.size,
                uidTotals = uidTotals,
                totalRxBytes = totalRx,
                totalTxBytes = totalTx,
                note = note
            )
        } catch (e: SecurityException) {
            NetworkProbeResult(
                transport = transport,
                status = NetworkQueryStatus.PERMISSION_DENIED,
                bucketCount = 0,
                uidTotals = emptyMap(),
                totalRxBytes = 0L,
                totalTxBytes = 0L,
                note = "SecurityException: Usage Access missing or revoked (${e.message ?: "no detail"})."
            )
        } catch (e: RemoteException) {
            NetworkProbeResult(
                transport = transport,
                status = NetworkQueryStatus.FAILED,
                bucketCount = 0,
                uidTotals = emptyMap(),
                totalRxBytes = 0L,
                totalTxBytes = 0L,
                note = "RemoteException: ${e.message ?: "system service failed"}."
            )
        } catch (e: RuntimeException) {
            NetworkProbeResult(
                transport = transport,
                status = NetworkQueryStatus.FAILED,
                bucketCount = 0,
                uidTotals = emptyMap(),
                totalRxBytes = 0L,
                totalTxBytes = 0L,
                note = "Unexpected error: ${e.javaClass.simpleName}: ${e.message ?: "unknown"}."
            )
        }
    }

    private fun preQMobileNoteIfApplicable(transport: TransportKind, empty: Boolean): String? {
        if (transport == TransportKind.MOBILE && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return "Android < 10 (API ${Build.VERSION.SDK_INT}): subscriberId = null without READ_PHONE_STATE may return empty mobile stats."
        }
        return if (empty) "Android returned null NetworkStats." else null
    }

    private fun unavailableResult(transport: TransportKind, message: String) = NetworkProbeResult(
        transport = transport,
        status = NetworkQueryStatus.FAILED,
        bucketCount = 0,
        uidTotals = emptyMap(),
        totalRxBytes = 0L,
        totalTxBytes = 0L,
        note = message
    )

    /**
     * Builds a UID -> visible apps index from the narrow <queries> declarations
     * in AndroidManifest.xml (MAIN+LAUNCHER and https VIEW intents).
     */
    private fun buildVisibleAppsIndex(): Map<Int, List<AppEntry>> {
        val pm = context.packageManager
        val byUid = LinkedHashMap<Int, LinkedHashMap<String, AppEntry>>()
        val intents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
        )

        for (intent in intents) {
            val resolved = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(intent, 0)
                }
            } catch (_: RuntimeException) {
                emptyList()
            }

            for (info in resolved) {
                val appInfo = info.activityInfo?.applicationInfo ?: continue
                val pkg = appInfo.packageName ?: continue
                val uidMap = byUid.getOrPut(appInfo.uid) { LinkedHashMap() }
                if (pkg !in uidMap) {
                    val label = runCatching {
                        pm.getApplicationLabel(appInfo).toString()
                    }.getOrDefault(pkg).ifBlank { pkg }
                    uidMap[pkg] = AppEntry(
                        packageName = pkg,
                        label = label,
                        isSystemApp = isSystemOnlyApp(appInfo)
                    )
                }
            }
        }
        return byUid.mapValues { it.value.values.toList() }
    }

    private fun resolveUid(
        uid: Int,
        visibleAppsByUid: Map<Int, List<AppEntry>>
    ): ResolvedUid {
        when (uid) {
            NetworkStats.Bucket.UID_REMOVED -> return ResolvedUid(
                displayName = "Removed apps",
                subtitle = "Special UID ($uid)",
                status = UidResolutionStatus.SPECIAL_UID,
                isSystemApp = true
            )
            NetworkStats.Bucket.UID_TETHERING -> return ResolvedUid(
                displayName = "Hotspot / Tethering",
                subtitle = "Special UID ($uid)",
                status = UidResolutionStatus.SPECIAL_UID,
                isSystemApp = true
            )
            NetworkStats.Bucket.UID_ALL -> return ResolvedUid(
                displayName = "All UIDs bucket",
                subtitle = "Special UID ($uid)",
                status = UidResolutionStatus.SPECIAL_UID,
                isSystemApp = true
            )
        }

        // 1. Prefer packages visible via <queries> (fast and works cleanly on Android 11+).
        val indexed = visibleAppsByUid[uid]
        if (!indexed.isNullOrEmpty()) {
            return formatResolvedEntries(uid, indexed)
        }

        // 2. Fallback to PackageManager.getPackagesForUid() for other visible packages/services.
        val pm = context.packageManager
        val packages = try {
            pm.getPackagesForUid(uid)?.toList().orEmpty()
        } catch (_: RuntimeException) {
            emptyList()
        }
        if (packages.isNotEmpty()) {
            val entries = packages.map { pkg ->
                val appInfo = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getApplicationInfo(pkg, 0)
                    }
                }.getOrNull()
                val label = if (appInfo != null) {
                    runCatching { pm.getApplicationLabel(appInfo).toString() }
                        .getOrDefault(pkg)
                        .ifBlank { pkg }
                } else {
                    pkg
                }
                val isSystem = appInfo?.let { isSystemOnlyApp(it) }
                    ?: (uid < Process.FIRST_APPLICATION_UID)
                AppEntry(packageName = pkg, label = label, isSystemApp = isSystem)
            }
            return formatResolvedEntries(uid, entries)
        }

        // 3. Well-known Android core/daemon UIDs.
        val wellKnown = wellKnownSystemUidName(uid)
        if (wellKnown != null) {
            return ResolvedUid(
                displayName = wellKnown,
                subtitle = "System UID ($uid)",
                status = UidResolutionStatus.SPECIAL_UID,
                isSystemApp = true
            )
        }

        // 4. Multi-user / Work Profile / Dual Apps (userId = uid / 100_000).
        if (uid >= PER_USER_RANGE) {
            val userId = uid / PER_USER_RANGE
            val appId = uid % PER_USER_RANGE
            return ResolvedUid(
                displayName = "Other profile / clone app",
                subtitle = "User $userId · App ID $appId (UID $uid)",
                status = UidResolutionStatus.UNRESOLVED,
                isSystemApp = appId < Process.FIRST_APPLICATION_UID
            )
        }

        return ResolvedUid(
            displayName = "Unresolved UID $uid",
            subtitle = if (uid < Process.FIRST_APPLICATION_UID) {
                "System component UID ($uid)"
            } else {
                "Hidden by Android package visibility or uninstalled"
            },
            status = UidResolutionStatus.UNRESOLVED,
            isSystemApp = uid < Process.FIRST_APPLICATION_UID
        )
    }

    private fun formatResolvedEntries(uid: Int, entries: List<AppEntry>): ResolvedUid {
        val allSystem = entries.all { it.isSystemApp } || uid < Process.FIRST_APPLICATION_UID
        return if (entries.size == 1) {
            val entry = entries.first()
            ResolvedUid(
                displayName = entry.label,
                subtitle = "UID $uid · ${entry.packageName}",
                status = UidResolutionStatus.RESOLVED_SINGLE,
                isSystemApp = allSystem
            )
        } else {
            val preview = entries.take(3).joinToString(", ") { it.label } +
                if (entries.size > 3) " +${entries.size - 3} more" else ""
            ResolvedUid(
                displayName = "Shared UID (${entries.size} packages)",
                subtitle = "UID $uid · $preview",
                status = UidResolutionStatus.SHARED_UID,
                isSystemApp = allSystem
            )
        }
    }

    /**
     * Treats pure preinstalled system components (FLAG_SYSTEM without FLAG_UPDATED_SYSTEM_APP)
     * as system apps, so updated user-facing apps like Chrome/YouTube stay visible when
     * "Show system apps" is unchecked.
     */
    private fun isSystemOnlyApp(appInfo: ApplicationInfo): Boolean {
        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        return isSystem && !isUpdatedSystem
    }

    private fun wellKnownSystemUidName(uid: Int): String? = when (uid) {
        Process.ROOT_UID -> "Root / Kernel"
        Process.SYSTEM_UID -> "Android System"
        1001 -> "Phone / Radio"
        1002 -> "Bluetooth"
        1010 -> "Wi-Fi Service"
        1013 -> "Media Server"
        1021 -> "GPS / Location"
        1051 -> "mDNS Service"
        1052 -> "DNS / Netd"
        1073 -> "Network Stack"
        Process.SHELL_UID -> "Shell"
        else -> null
    }

    private data class AppEntry(
        val packageName: String,
        val label: String,
        val isSystemApp: Boolean
    )

    private data class ResolvedUid(
        val displayName: String,
        val subtitle: String,
        val status: UidResolutionStatus,
        val isSystemApp: Boolean
    )

    private companion object {
        const val PER_USER_RANGE = 100_000
    }
}
