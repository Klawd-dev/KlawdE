package com.example.feature.grades

import java.util.Locale

/**
 * Pure deterministic calculation engine for weighted averages,
 * configurable rounding thresholds (e.g. 4.50 / 4.60 / 4.65),
 * and "how many 5s in a row to reach target" hints.
 */
object GradesCalculator {

    fun arithmeticAverage(values: List<Int>): Float {
        if (values.isEmpty()) return 0f
        return values.sum().toFloat() / values.size.toFloat()
    }

    fun weightedAverage(pairs: List<Pair<Int, Int>>): Float {
        if (pairs.isEmpty()) return 0f
        var sumWeighted = 0f
        var sumWeights = 0f
        for ((value, weight) in pairs) {
            val w = weight.coerceAtLeast(1).toFloat()
            sumWeighted += value * w
            sumWeights += w
        }
        return if (sumWeights <= 0f) 0f else sumWeighted / sumWeights
    }

    /**
     * Converts weighted average to integer final mark using fractional threshold
     * (e.g. threshold = 4.60 means fractional part >= 0.60 rounds up:
     * 4.60 -> 5, 3.60 -> 4, 4.59 -> 4).
     */
    fun predictFinal(weighted: Float, threshold: Float): Int {
        if (weighted <= 0f) return 0
        val fractionalThreshold = (threshold - kotlin.math.floor(threshold.toDouble()).toFloat())
            .coerceIn(0.45f, 0.75f)
        val floorVal = kotlin.math.floor(weighted.toDouble()).toInt()
        val frac = weighted - floorVal
        val rounded = if (frac + 0.0001f >= fractionalThreshold) floorVal + 1 else floorVal
        return rounded.coerceIn(2, 5)
    }

    fun nextTargetThreshold(currentWeighted: Float, roundingThreshold: Float): Pair<Int, Float>? {
        val fractional = (roundingThreshold - kotlin.math.floor(roundingThreshold.toDouble()).toFloat())
            .coerceIn(0.45f, 0.75f)
        val predicted = predictFinal(currentWeighted, roundingThreshold)
        if (predicted >= 5 || predicted <= 0) return null
        val targetMark = predicted + 1
        val targetAvg = (targetMark - 1) + fractional
        return targetMark to targetAvg
    }

    /**
     * Returns minimal number of consecutive `5`s of weight [weight] required
     * to reach or exceed [targetAverage]. Caps at 30 to stay practical.
     */
    fun countFivesNeeded(
        currentPairs: List<Pair<Int, Int>>,
        targetAverage: Float,
        weight: Int,
    ): Int? {
        if (currentPairs.isEmpty()) return null
        val w = weight.coerceAtLeast(1).toFloat()
        var sumWeighted = 0f
        var sumWeights = 0f
        for ((v, wt) in currentPairs) {
            val fw = wt.coerceAtLeast(1).toFloat()
            sumWeighted += v * fw
            sumWeights += fw
        }
        if (sumWeighted / sumWeights + 0.0001f >= targetAverage) return 0
        for (count in 1..30) {
            val nextAvg = (sumWeighted + 5f * w * count) / (sumWeights + w * count)
            if (nextAvg + 0.0001f >= targetAverage) return count
        }
        return null
    }

    fun formatAvg(value: Float): String {
        if (value <= 0f) return "—"
        return String.format(Locale.US, "%.2f", value)
    }
}
