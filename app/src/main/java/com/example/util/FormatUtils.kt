package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object FormatUtils {
    private val ruSymbols = DecimalFormatSymbols(Locale("ru", "RU")).apply {
        groupingSeparator = '\u00A0' // non-breaking space for Russian thousands
        decimalSeparator = ','
    }

    private val integerFormatter = DecimalFormat("#,##0", ruSymbols)
    private val kmTwoDecimalsFormatter = DecimalFormat("0.00", ruSymbols)
    private val kmOneDecimalFormatter = DecimalFormat("0.0", ruSymbols)

    fun formatSteps(steps: Int): String = integerFormatter.format(steps)

    fun calculateDistanceMeters(steps: Int, stepLengthCm: Int): Double {
        return steps.coerceAtLeast(0) * (stepLengthCm.coerceIn(30, 120) / 100.0)
    }

    fun formatDistanceKm(meters: Double, compact: Boolean = false): String {
        val km = meters / 1000.0
        return if (compact && km >= 10.0) {
            kmOneDecimalFormatter.format(km)
        } else {
            kmTwoDecimalsFormatter.format(km)
        }
    }

    fun formatDistanceSmart(meters: Double): Pair<String, String> {
        return if (meters < 1000.0 && meters > 0.0) {
            Pair(integerFormatter.format(meters.toInt()), "м")
        } else {
            Pair(kmTwoDecimalsFormatter.format(meters / 1000.0), "км")
        }
    }
}
