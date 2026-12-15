package com.rioagent.diagnostics

data class DecisionLogEntry(
    val timestampNs: Long,
    val state: String,
    val selectedTask: String,
    val action: String,
    val confidence: Float
)

data class PerformanceMetrics(
    var avgFrameMs: Double = 0.0,
    var avgDecisionMs: Double = 0.0,
    var framesProcessed: Long = 0,
    var decisionsMade: Long = 0,
    var errors: Long = 0
)

class DiagnosticLogger {

    private val logs = mutableListOf<DecisionLogEntry>()
    private val metrics = PerformanceMetrics()

    fun logDecision(entry: DecisionLogEntry) {
        logs.add(entry)
        if (logs.size > 500) logs.removeAt(0)
    }

    fun getRecentLogs(limit: Int = 50): List<DecisionLogEntry> =
        logs.takeLast(limit)

    fun recordFrame(ms: Double) {
        metrics.framesProcessed++
        metrics.avgFrameMs = (metrics.avgFrameMs * (metrics.framesProcessed - 1) + ms) / metrics.framesProcessed
    }

    fun recordDecision(ms: Double) {
        metrics.decisionsMade++
        metrics.avgDecisionMs = (metrics.avgDecisionMs * (metrics.decisionsMade - 1) + ms) / metrics.decisionsMade
    }

    fun recordError() { metrics.errors++ }

    fun getMetrics(): PerformanceMetrics = metrics
}
