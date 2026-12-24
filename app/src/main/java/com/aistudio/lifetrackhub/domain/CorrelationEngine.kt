package com.aistudio.lifetrackhub.domain

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class CorrelationResult(
    val metricA: String,
    val metricB: String,
    val coefficient: Double,
    val sampleSize: Int,
    val insightText: String,
    val relationship: String,
    val confidence: String,
    val isSimulated: Boolean = false
)

object CorrelationEngine {
    private fun confidenceLevel(sampleSize: Int): String = when {
        sampleSize < 7 -> "low"
        sampleSize < 14 -> "medium"
        else -> "high"
    }

    private fun formatR(r: Double): String = if (r > 0) "+$r" else "$r"

    fun calculatePearsonCorrelation(x: List<Double>, y: List<Double>): Double {
        if (x.size != y.size || x.size < 3) return 0.0
        val xs = mutableListOf<Double>()
        val ys = mutableListOf<Double>()
        for (i in x.indices) {
            if (x[i].isFinite() && y[i].isFinite()) {
                xs.add(x[i])
                ys.add(y[i])
            }
        }
        val n = xs.size
        if (n < 3) return 0.0

        val sumX = xs.sum()
        val sumY = ys.sum()
        val sumX2 = xs.sumOf { it * it }
        val sumY2 = ys.sumOf { it * it }
        val sumXY = xs.indices.sumOf { xs[it] * ys[it] }

        val numerator = n * sumXY - sumX * sumY
        val varianceProduct = (n * sumX2 - sumX * sumX) * (n * sumY2 - sumY * sumY)
        if (!varianceProduct.isFinite() || varianceProduct <= 0.0) return 0.0

        val denominator = sqrt(varianceProduct)
        if (!denominator.isFinite() || denominator == 0.0) return 0.0

        val raw = (numerator / denominator).coerceIn(-1.0, 1.0)
        if (!raw.isFinite()) return 0.0
        val rounded = (raw * 100.0).roundToInt() / 100.0
        return if (abs(rounded) == 0.0) 0.0 else rounded
    }

    fun analyzeLifeMetricCorrelations(metrics: List<DailyLifeMetric>): List<CorrelationResult> {
        val active = metrics.filter { it.active }
        if (active.size < 3) return emptyList()

        val results = mutableListOf<CorrelationResult>()

        // 1. Sleep Hours vs Mood Level
        val sleepX = mutableListOf<Double>()
        val moodY = mutableListOf<Double>()
        active.forEach { m ->
            val s = m.sleepHours
            val md = m.moodLevel?.toDouble()
            if (s != null && s.isFinite() && md != null && md.isFinite()) {
                sleepX.add(s)
                moodY.add(md)
            }
        }
        if (sleepX.size >= 3) {
            val n = sleepX.size
            val r = calculatePearsonCorrelation(sleepX, moodY)
            val rStr = formatR(r)
            results.add(
                CorrelationResult(
                    metricA = "Sleep Duration",
                    metricB = "Mood Rating",
                    coefficient = r,
                    sampleSize = n,
                    confidence = confidenceLevel(n),
                    insightText = when {
                        r >= 0.2 -> "On the $n days you logged both, more sleep went with higher mood (r = $rStr)."
                        r <= -0.2 -> "On the $n days you logged both, more sleep went with lower mood (r = $rStr)."
                        else -> "On the $n days you logged both, sleep and mood showed little linear link (r = $rStr)."
                    },
                    relationship = when {
                        r >= 0.6 -> "Strong Positive"
                        r >= 0.2 -> "Moderate Positive"
                        r <= -0.4 -> "Strong Negative"
                        r <= -0.2 -> "Moderate Negative"
                        else -> "Neutral"
                    },
                    isSimulated = false
                )
            )
        }

        // 2. Focus Hours vs Energy Level
        val focusX = mutableListOf<Double>()
        val energyY = mutableListOf<Double>()
        active.forEach { m ->
            val f = m.focusHours
            val e = m.energyLevel?.toDouble()
            if (f != null && f.isFinite() && e != null && e.isFinite()) {
                focusX.add(f)
                energyY.add(e)
            }
        }
        if (focusX.size >= 3) {
            val n = focusX.size
            val r = calculatePearsonCorrelation(focusX, energyY)
            val rStr = formatR(r)
            results.add(
                CorrelationResult(
                    metricA = "Focus Hours",
                    metricB = "Energy Level",
                    coefficient = r,
                    sampleSize = n,
                    confidence = confidenceLevel(n),
                    insightText = when {
                        r >= 0.2 -> "On the $n days you logged both, more focus time went with higher energy (r = $rStr)."
                        r <= -0.2 -> "On the $n days you logged both, more focus time went with lower energy (r = $rStr)."
                        else -> "On the $n days you logged both, focus time and energy showed little linear link (r = $rStr)."
                    },
                    relationship = when {
                        r >= 0.5 -> "Strong Positive"
                        r >= 0.2 -> "Moderate Positive"
                        r <= -0.5 -> "Strong Negative"
                        r <= -0.2 -> "Moderate Negative"
                        else -> "Neutral"
                    },
                    isSimulated = false
                )
            )
        }

        // 3. Water Intake vs Energy Level
        val waterX = mutableListOf<Double>()
        val wEnergyY = mutableListOf<Double>()
        active.forEach { m ->
            val w = m.waterLitres
            val e = m.energyLevel?.toDouble()
            if (w != null && w.isFinite() && e != null && e.isFinite()) {
                waterX.add(w)
                wEnergyY.add(e)
            }
        }
        if (waterX.size >= 3) {
            val n = waterX.size
            val r = calculatePearsonCorrelation(waterX, wEnergyY)
            val rStr = formatR(r)
            results.add(
                CorrelationResult(
                    metricA = "Hydration (L)",
                    metricB = "Energy Level",
                    coefficient = r,
                    sampleSize = n,
                    confidence = confidenceLevel(n),
                    insightText = when {
                        r >= 0.2 -> "On the $n days you logged both, more water went with higher energy (r = $rStr)."
                        r <= -0.2 -> "On the $n days you logged both, more water went with lower energy (r = $rStr)."
                        else -> "On the $n days you logged both, water intake and energy showed little linear link (r = $rStr)."
                    },
                    relationship = when {
                        r >= 0.4 -> "Strong Positive"
                        r >= 0.2 -> "Moderate Positive"
                        r <= -0.4 -> "Strong Negative"
                        r <= -0.2 -> "Moderate Negative"
                        else -> "Neutral"
                    },
                    isSimulated = false
                )
            )
        }

        return results
    }
}
