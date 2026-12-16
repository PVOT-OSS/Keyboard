/*
 * SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
 * SPDX-License-Identifier: Apache-2.0
 */

package org.prauga.keyboard.benchmark

import java.util.Locale

internal class Rate {
    var hits = 0
        private set

    var total = 0
        private set

    fun add(hit: Boolean) {
        total++
        if (hit) hits++
    }

    override fun toString(): String =
        if (total == 0) "n/a" else String.format(Locale.ROOT, "%.4f", hits.toDouble() / total)
}

internal class BenchmarkReport(val label: String) {
    val noisyTop1 = Rate()
    val noisyTop3 = Rate()
    val cleanKept = Rate()
    val protectedChanged = Rate()
    val predictionTop3 = Rate()
    val latenciesMs = mutableListOf<Double>()

    fun toJson(): String {
        val sorted = latenciesMs.sorted()
        val mean = if (sorted.isEmpty()) 0.0 else sorted.average()
        val p95 =
            if (sorted.isEmpty()) 0.0
            else sorted[(sorted.size * P95).toInt().coerceAtMost(sorted.size - 1)]
        return String.format(
            Locale.ROOT,
            "{\"label\":\"%s\",\"noisyTop1\":%s,\"noisyTop3\":%s,\"cleanKept\":%s," +
                "\"protectedFalseCorrection\":%s,\"predictionTop3\":%s,\"words\":%d," +
                "\"latencyMeanMs\":%.2f,\"latencyP95Ms\":%.2f}",
            label,
            noisyTop1,
            noisyTop3,
            cleanKept,
            protectedChanged,
            predictionTop3,
            noisyTop1.total,
            mean,
            p95,
        )
    }

    private companion object {
        const val P95 = 0.95
    }
}
