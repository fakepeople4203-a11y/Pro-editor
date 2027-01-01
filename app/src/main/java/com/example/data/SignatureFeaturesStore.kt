package com.example.data

import android.content.Context
import com.example.engine.DoctorQualityReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SavedDoctorReportSummary(
    val id: String,
    val projectTitle: String,
    val scannedAtMs: Long,
    val totalChecks: Int,
    val passedCount: Int,
    val warningCount: Int,
    val criticalCount: Int,
    val resolvedCount: Int,
    val remainingCount: Int,
    val healthScore: Int
)

/**
 * Lightweight local JSON persistence for AI Edit Doctor scan history
 * and recent analysis history across app restarts.
 */
class SignatureFeaturesStore(private val storageDir: File) {

    constructor(context: Context) : this(File(context.filesDir, "signature_features").apply { mkdirs() })

    private val reportsFile = File(storageDir, "doctor_reports_v1.json")
    private val mutex = Mutex()

    private val _reportHistory = MutableStateFlow<List<SavedDoctorReportSummary>>(emptyList())
    val reportHistory: StateFlow<List<SavedDoctorReportSummary>> = _reportHistory.asStateFlow()

    init {
        storageDir.mkdirs()
        _reportHistory.value = loadReportsSync()
    }

    suspend fun saveDoctorReport(report: DoctorQualityReport) = mutex.withLock {
        val summary = SavedDoctorReportSummary(
            id = report.id,
            projectTitle = report.projectTitle,
            scannedAtMs = report.scannedAtMs,
            totalChecks = report.totalChecks,
            passedCount = report.passedCount,
            warningCount = report.warningCount,
            criticalCount = report.criticalCount,
            resolvedCount = report.resolvedCount,
            remainingCount = report.remainingCount,
            healthScore = report.healthScore
        )
        val updated = (listOf(summary) + _reportHistory.value.filterNot { it.id == summary.id }).take(25)
        _reportHistory.value = updated
        persistReports(updated)
    }

    suspend fun deleteReport(id: String) = mutex.withLock {
        val updated = _reportHistory.value.filterNot { it.id == id }
        _reportHistory.value = updated
        persistReports(updated)
    }

    suspend fun clearAllReports() = mutex.withLock {
        _reportHistory.value = emptyList()
        withContext(Dispatchers.IO) {
            if (reportsFile.exists()) reportsFile.delete()
        }
    }

    fun totalStorageBytes(): Long {
        if (!storageDir.exists()) return 0L
        return storageDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private suspend fun persistReports(list: List<SavedDoctorReportSummary>) {
        withContext(Dispatchers.IO) {
            val arr = JSONArray()
            list.forEach { s ->
                arr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("projectTitle", s.projectTitle)
                        put("scannedAtMs", s.scannedAtMs)
                        put("totalChecks", s.totalChecks)
                        put("passedCount", s.passedCount)
                        put("warningCount", s.warningCount)
                        put("criticalCount", s.criticalCount)
                        put("resolvedCount", s.resolvedCount)
                        put("remainingCount", s.remainingCount)
                        put("healthScore", s.healthScore)
                    }
                )
            }
            reportsFile.parentFile?.mkdirs()
            reportsFile.writeText(arr.toString())
        }
    }

    private fun loadReportsSync(): List<SavedDoctorReportSummary> {
        if (!reportsFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(reportsFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        SavedDoctorReportSummary(
                            id = o.optString("id"),
                            projectTitle = o.optString("projectTitle", "Untitled Edit"),
                            scannedAtMs = o.optLong("scannedAtMs", 0L),
                            totalChecks = o.optInt("totalChecks", 0),
                            passedCount = o.optInt("passedCount", 0),
                            warningCount = o.optInt("warningCount", 0),
                            criticalCount = o.optInt("criticalCount", 0),
                            resolvedCount = o.optInt("resolvedCount", 0),
                            remainingCount = o.optInt("remainingCount", 0),
                            healthScore = o.optInt("healthScore", 100)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
