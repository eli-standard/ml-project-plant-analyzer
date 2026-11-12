package com.example.test.benchmark

import kotlin.math.ceil

object MetricsCalculator {
    fun meanMs(samplesNs: List<Long>): Double =
        if (samplesNs.isEmpty()) 0.0 else samplesNs.average() / 1_000_000.0

    fun medianMs(samplesNs: List<Long>): Double {
        if (samplesNs.isEmpty()) return 0.0
        val sorted = samplesNs.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) {
            (sorted[mid - 1] + sorted[mid]) / 2.0 / 1_000_000.0
        } else {
            sorted[mid] / 1_000_000.0
        }
    }

    fun percentileMs(samplesNs: List<Long>, percentile: Double): Double {
        if (samplesNs.isEmpty()) return 0.0
        val sorted = samplesNs.sorted()
        val rank = ceil(percentile / 100.0 * sorted.size).toInt().coerceIn(1, sorted.size)
        return sorted[rank - 1] / 1_000_000.0
    }
}
