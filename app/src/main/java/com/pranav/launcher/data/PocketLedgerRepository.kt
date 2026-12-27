package com.pranav.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.security.MessageDigest
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Immutable
data class LedgerHistoryPoint(
    val label: String,
    val wealth: Double,
    val debt: Double,
    val netWorth: Double,
    val timestampMillis: Long = 0L
)

@Immutable
data class PocketLedgerSummary(
    val totalWealth: Double,
    val totalDebt: Double,
    val netWorth: Double,
    val lastUpdatedMillis: Long,
    val lastUpdatedText: String,
    val history: List<LedgerHistoryPoint>,
    val sourceAuthority: String,
    val packageName: String
)

enum class PocketLedgerStatus {
    LOADING,
    LOADED,
    NOT_INSTALLED,
    NO_SNAPSHOT,
    PERMISSION_DENIED,
    ERROR
}

@Immutable
data class PocketLedgerUiState(
    val status: PocketLedgerStatus = PocketLedgerStatus.LOADING,
    val summary: PocketLedgerSummary? = null,
    val matchedPackageName: String? = null,
    val expectedAuthority: String = DEFAULT_AUTHORITY,
    val expectedPermission: String = DEFAULT_PERMISSION,
    val message: String? = null,
    val exactError: String? = null,
    val launcherCertHex8: String? = null,
    val ledgerCertHex8: String? = null
)

private const val DEFAULT_PACKAGE_ID = "com.pocketledger.app"
private const val DEFAULT_AUTHORITY = "$DEFAULT_PACKAGE_ID.ledger_summary"
private const val DEFAULT_PERMISSION = "$DEFAULT_PACKAGE_ID.permission.READ_LEDGER_SUMMARY"

/**
 * Reads a live, read-only JSON summary from Pocket Ledger's signature-protected ContentProvider
 * (`content://com.pocketledger.app.ledger_summary`).
 * Automatically discovers Pocket Ledger's exact installed package/authority if present.
 */
object PocketLedgerRepository {

    private const val TAG = "PocketLedgerRepo"
    private const val AUTHORITY_SUFFIX = ".ledger_summary"

    private val candidatePackages = listOf(
        DEFAULT_PACKAGE_ID,
        "com.pranav.pocketledger",
        "com.pocketledger",
        "com.pranav.ledger"
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val inrFormatter: NumberFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }

    fun formatInr(amount: Double): String {
        if (!amount.isFinite()) return "₹0"
        val rounded = kotlin.math.round(amount).let { if (it == 0.0) 0.0 else it }
        return runCatching {
            inrFormatter.format(rounded)
        }.getOrElse {
            val sign = if (rounded < 0.0) "-" else ""
            "${sign}₹${kotlin.math.abs(rounded).toLong()}"
        }
    }

    fun formatCompactInr(amount: Double): String {
        if (!amount.isFinite()) return "₹0"
        val abs = kotlin.math.abs(amount)
        if (abs < 0.5) return "₹0"
        val sign = if (amount < 0.0) "-" else ""
        return when {
            abs >= 1_00_00_000.0 -> "${sign}₹${formatOneDecimal(abs / 1_00_00_000.0)}Cr"
            abs >= 1_00_000.0 -> "${sign}₹${formatOneDecimal(abs / 1_00_000.0)}L"
            abs >= 1_000.0 -> "${sign}₹${formatOneDecimal(abs / 1_000.0)}k"
            else -> "${sign}₹${kotlin.math.round(abs).toLong()}"
        }
    }

    private fun formatOneDecimal(value: Double): String {
        val formatted = String.format(Locale.US, "%.1f", value)
        return formatted.removeSuffix(".0")
    }

    suspend fun loadSummary(context: Context): PocketLedgerUiState = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val matched = findPocketLedgerPackageAndAuthority(pm)
        val packageName = matched?.first
        val authority = matched?.second ?: DEFAULT_AUTHORITY

        if (packageName == null && matched?.second == null) {
            return@withContext PocketLedgerUiState(
                status = PocketLedgerStatus.NOT_INSTALLED,
                matchedPackageName = null,
                expectedAuthority = DEFAULT_AUTHORITY,
                message = "Pocket Ledger isn't installed yet. Install and open Pocket Ledger once to sync your snapshot."
            )
        }

        val uri = Uri.parse("content://$authority")

        val rawJson = try {
            readJsonFromProvider(context, uri)
        } catch (se: SecurityException) {
            val launcherHex8 = getSigningCertSha256Prefix8(pm, context.packageName)
            val ledgerPkg = packageName ?: authority.removeSuffix(AUTHORITY_SUFFIX)
            val ledgerHex8 = getSigningCertSha256Prefix8(pm, ledgerPkg)
            val exactMsg = se.message?.takeIf { it.isNotBlank() } ?: se.toString()
            Log.w(
                TAG,
                "SecurityException reading $uri: $exactMsg (launcher=$launcherHex8, ledger=$ledgerHex8)",
                se
            )
            val summaryMsg = when {
                launcherHex8 != null && ledgerHex8 != null && launcherHex8 != ledgerHex8 ->
                    "Both apps are signed with different certificates. Sign both with the same release keystore and reinstall."
                launcherHex8 != null && ledgerHex8 != null && launcherHex8 == ledgerHex8 ->
                    "Signing certificates match! Check the declared permission string or provider configuration below."
                else ->
                    "Access denied when reading $authority. Inspect the diagnostic details below."
            }
            return@withContext PocketLedgerUiState(
                status = PocketLedgerStatus.PERMISSION_DENIED,
                matchedPackageName = packageName,
                expectedAuthority = authority,
                expectedPermission = DEFAULT_PERMISSION,
                message = summaryMsg,
                exactError = exactMsg,
                launcherCertHex8 = launcherHex8,
                ledgerCertHex8 = ledgerHex8
            )
        } catch (t: Throwable) {
            val exactMsg = t.message?.takeIf { it.isNotBlank() } ?: t.toString()
            Log.w(TAG, "Error querying $uri: $exactMsg", t)
            return@withContext PocketLedgerUiState(
                status = PocketLedgerStatus.ERROR,
                matchedPackageName = packageName,
                expectedAuthority = authority,
                expectedPermission = DEFAULT_PERMISSION,
                message = "Could not read snapshot (${t.javaClass.simpleName}).",
                exactError = exactMsg
            )
        }

        if (rawJson.isNullOrBlank()) {
            return@withContext PocketLedgerUiState(
                status = PocketLedgerStatus.NO_SNAPSHOT,
                matchedPackageName = packageName,
                expectedAuthority = authority,
                message = "No summary snapshot yet. Open Pocket Ledger once to publish your latest totals."
            )
        }

        val parsed = runCatching {
            parseSummaryJson(rawJson, authority, packageName ?: authority.removeSuffix(AUTHORITY_SUFFIX))
        }.getOrElse { err ->
            val exactMsg = err.message?.takeIf { it.isNotBlank() } ?: err.toString()
            Log.w(TAG, "Malformed ledger summary JSON from $uri: $exactMsg", err)
            return@withContext PocketLedgerUiState(
                status = PocketLedgerStatus.ERROR,
                matchedPackageName = packageName,
                expectedAuthority = authority,
                expectedPermission = DEFAULT_PERMISSION,
                message = "Invalid summary data from Pocket Ledger.",
                exactError = exactMsg
            )
        }

        PocketLedgerUiState(
            status = PocketLedgerStatus.LOADED,
            summary = parsed,
            matchedPackageName = packageName,
            expectedAuthority = authority
        )
    }

    /**
     * Returns the first 8 uppercase hex chars of the app's SHA-256 signing certificate fingerprint.
     * Uses GET_SIGNING_CERTIFICATES on API 28+ (and GET_SIGNATURES fallback on API 26–27).
     */
    private fun getSigningCertSha256Prefix8(pm: PackageManager, packageName: String): String? = runCatching {
        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val flags = PackageManager.GET_SIGNING_CERTIFICATES
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, flags)
            }
            val signingInfo = info.signingInfo ?: return@runCatching null
            val signers = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            signers?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return@runCatching null

        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        buildString(8) {
            for (i in 0 until 4) {
                append(String.format(Locale.US, "%02X", digest[i]))
            }
        }
    }.getOrNull()

    fun openPocketLedger(context: Context, matchedPackageName: String?): Boolean {
        val pm = context.packageManager
        val candidates = buildList {
            if (!matchedPackageName.isNullOrBlank()) add(matchedPackageName)
            addAll(candidatePackages)
        }.distinct()

        for (pkg in candidates) {
            val launch = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull() ?: continue
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = runCatching { context.startActivity(launch); true }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    /**
     * Dynamically locates Pocket Ledger by:
     * 1) Registered ContentProvider authority ending in `.ledger_summary`
     * 2) Known candidate package names (`com.pranav.pocketledger`, etc.)
     * 3) Installed launcher app whose name contains "Pocket Ledger"
     */
    private fun findPocketLedgerPackageAndAuthority(pm: PackageManager): Pair<String?, String>? {
        // 1. Check explicit candidate authorities directly via resolveContentProvider
        for (pkg in candidatePackages) {
            val auth = "$pkg$AUTHORITY_SUFFIX"
            val provider = resolveProvider(pm, auth)
            if (provider != null) {
                return provider.packageName to auth
            }
        }

        // 2. Scan installed apps for a matching Pocket Ledger package or label
        val apps = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
        }.getOrDefault(emptyList())

        for (info in apps) {
            val pkg = info.packageName ?: continue
            val lowerPkg = pkg.lowercase()
            val label = runCatching { pm.getApplicationLabel(info).toString().lowercase() }.getOrDefault("")
            if (lowerPkg.contains("pocketledger") || lowerPkg.contains("pocket.ledger") || label.contains("pocket ledger")) {
                val auth = "$pkg$AUTHORITY_SUFFIX"
                return pkg to auth
            }
        }

        // 3. Fallback: check if any candidate package is installed even if provider isn't registered yet
        for (pkg in candidatePackages) {
            val installed = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
            if (installed) {
                return pkg to "$pkg$AUTHORITY_SUFFIX"
            }
        }

        return null
    }

    private fun resolveProvider(pm: PackageManager, authority: String) = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveContentProvider(authority, PackageManager.ComponentInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.resolveContentProvider(authority, 0)
        }
    }.getOrNull()

    private fun readJsonFromProvider(context: Context, uri: Uri): String? {
        val resolver = context.contentResolver

        // Try standard query() first
        val fromQuery = resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val preferredCols = listOf("summary_json", "json", "data", "payload", "summary")
            val idx = preferredCols.firstNotNullOfOrNull { name ->
                cursor.getColumnIndex(name).takeIf { it >= 0 }
            } ?: 0
            if (idx in 0 until cursor.columnCount) cursor.getString(idx) else null
        }
        if (!fromQuery.isNullOrBlank()) return fromQuery

        // Fallback: openInputStream() in case Pocket Ledger streams raw JSON bytes
        val fromStream = try {
            resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        } catch (se: SecurityException) {
            throw se
        } catch (_: Throwable) {
            null
        }
        if (!fromStream.isNullOrBlank()) return fromStream

        // Fallback: call() bundle
        val fromCall = try {
            val bundle = resolver.call(uri, "get_summary", null, null)
            bundle?.getString("summary_json") ?: bundle?.getString("json") ?: bundle?.getString("data")
        } catch (se: SecurityException) {
            throw se
        } catch (_: Throwable) {
            null
        }
        return fromCall
    }

    private fun parseSummaryJson(
        rawJson: String,
        authority: String,
        packageName: String
    ): PocketLedgerSummary {
        val root: JsonObject = json.parseToJsonElement(rawJson).jsonObject

        val wealth = root.doubleField("totalWealth", "total_wealth", "wealth", "assets", "totalAssets") ?: 0.0
        val debt = root.doubleField("totalDebt", "total_debt", "debt", "liabilities", "totalLiabilities") ?: 0.0
        val netWorth = root.doubleField("netWorth", "net_worth", "net") ?: (wealth - debt)
        val updatedMillis = root.longField("lastUpdated", "last_updated", "updatedAt", "updated_at", "timestamp")
            ?: System.currentTimeMillis()
        val updatedStringRaw = root.stringField("lastUpdatedText", "last_updated_text")

        val historyArray = root["history"] as? JsonArray
            ?: root["snapshots"] as? JsonArray
            ?: root["timeline"] as? JsonArray
            ?: JsonArray(emptyList())

        val dateFmt = DateTimeFormatter.ofPattern("d MMM", Locale("en", "IN"))
        val history = historyArray.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val ptWealth = obj.doubleField("wealth", "totalWealth", "total_wealth", "assets") ?: 0.0
            val ptDebt = obj.doubleField("debt", "totalDebt", "total_debt", "liabilities") ?: 0.0
            val ptNet = obj.doubleField("netWorth", "net_worth", "net") ?: (ptWealth - ptDebt)
            val ptTs = obj.longField("timestamp", "dateMillis", "date_millis", "ts") ?: 0L
            val label = obj.stringField("label", "date", "month")
                ?: if (ptTs > 0L) {
                    Instant.ofEpochMilli(ptTs).atZone(ZoneId.systemDefault()).format(dateFmt)
                } else {
                    ""
                }
            LedgerHistoryPoint(
                label = label,
                wealth = ptWealth,
                debt = ptDebt,
                netWorth = ptNet,
                timestampMillis = ptTs
            )
        }

        val lastUpdatedText = updatedStringRaw ?: formatTimestamp(updatedMillis)

        return PocketLedgerSummary(
            totalWealth = wealth,
            totalDebt = debt,
            netWorth = netWorth,
            lastUpdatedMillis = updatedMillis,
            lastUpdatedText = lastUpdatedText,
            history = history,
            sourceAuthority = authority,
            packageName = packageName
        )
    }

    private fun formatTimestamp(millis: Long): String = runCatching {
        val zdt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        val fmt = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale("en", "IN"))
        zdt.format(fmt)
    }.getOrDefault("Recently")

    private fun JsonObject.doubleField(vararg names: String): Double? {
        for (name in names) {
            val el: JsonElement = this[name] ?: continue
            val p = el as? JsonPrimitive ?: continue
            p.doubleOrNull?.let { return it }
            p.content.toDoubleOrNull()?.let { return it }
        }
        return null
    }

    private fun JsonObject.longField(vararg names: String): Long? {
        for (name in names) {
            val el: JsonElement = this[name] ?: continue
            val p = el as? JsonPrimitive ?: continue
            p.longOrNull?.let { return it }
            p.content.toLongOrNull()?.let { return it }
        }
        return null
    }

    private fun JsonObject.stringField(vararg names: String): String? {
        for (name in names) {
            val el: JsonElement = this[name] ?: continue
            val value = runCatching { el.jsonPrimitive.content }.getOrNull()?.trim()
            if (!value.isNullOrEmpty()) return value
        }
        return null
    }
}
