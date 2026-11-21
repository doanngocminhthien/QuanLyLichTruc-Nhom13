package com.example.shiftsync

import java.text.Normalizer
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class TimetableCell(val day: Int, val slot: Int)
internal data class TimetableWord(val text: String, val x: Int, val y: Int)

/**
 * UIT's weekly grid has six weekday columns and ten equally spaced period rows.
 * Occupied cells are light and can span multiple rows. The empty cells are gray.
 */
internal object UitTimetable {
    private val accents = Regex("""\p{M}+""")
    private val weekday = Regex("""^thu\s*([2-7])$""")
    private val period = Regex("""^tiet\s*(10|[1-9])\b""")
    private val clockRange = Regex("""(\d{1,2})\s*:\s*(\d{2})\s*[-–—]\s*(\d{1,2})\s*:\s*(\d{2})""")
    private val periodTimes = listOf(
        450 to 495, 495 to 540, 540 to 585, 600 to 645, 645 to 690,
        780 to 825, 825 to 870, 870 to 915, 930 to 975, 975 to 1020
    )

    fun read(
        words: List<TimetableWord>,
        width: Int,
        height: Int,
        luminance: (x: Int, y: Int) -> Int
    ): Set<TimetableCell>? {
        val normalized = words.map { it.copy(text = normalize(it.text)) }
        val days = normalized.mapNotNull { word ->
            weekday.matchEntire(word.text)?.groupValues?.get(1)?.toInt()?.let { it to word }
        }.groupBy({ it.first }, { it.second }).mapNotNull { (day, matches) ->
            matches.singleOrNull()?.let { day to it }
        }
        if (days.size < 4) return null
        val columns = fit(days.map { (day, word) -> day to word.x }) ?: return null
        val headerY = days.map { it.second.y }.average()
        if (days.any { abs(it.second.y - headerY) > columns.step * 0.20 }) return null

        val periodColumn = columns.at(1)
        val periods = normalized.filter { word ->
            abs(word.x - periodColumn) < columns.step * 0.42 && word.y > headerY
        }.mapNotNull { word ->
            period.find(word.text)?.groupValues?.get(1)?.toInt()?.let { it to word.y }
        }.distinctBy { it.first }
        if (periods.size < 6) return null
        val rows = fit(periods) ?: return null
        if (rows.at(1) - headerY !in (rows.step * 0.30)..(rows.step * 1.15)) return null
        if (!matchesPeriodTimes(normalized, periodColumn, columns.step, rows)) return null

        val samples = buildMap {
            for (day in 2..7) for (number in 1..10) {
                val x = columns.at(day)
                val y = rows.at(number) + rows.step * 0.17
                val scores = mutableListOf<Int>()
                for (dy in -2..2) for (dx in -4..4) {
                    val px = (x + dx * columns.step * 0.085).roundToInt()
                    val py = (y + dy * rows.step * 0.095).roundToInt()
                    if (px !in 0 until width || py !in 0 until height) return null
                    scores.add(luminance(px, py))
                }
                put(day to number, scores.sorted()[scores.size * 3 / 4])
            }
        }
        val levels = samples.values.sorted()
        val gray = levels[levels.size / 10]
        val white = levels.last()
        if (white - gray < 20) return null
        val threshold = (gray + white) / 2

        return buildSet {
            for ((cell, shade) in samples) {
                if (shade <= threshold) continue
                val (day, number) = cell
                val (start, end) = periodTimes[number - 1]
                for (slot in SLOTS) {
                    if (start < minutes(slot.end) && end > minutes(slot.start)) {
                        add(TimetableCell(day - 1, slot.index))
                    }
                }
            }
        }.takeIf { it.isNotEmpty() }
    }

    private fun matchesPeriodTimes(words: List<TimetableWord>, x: Double, columnWidth: Double, rows: Axis): Boolean {
        val confirmed = words.filter { abs(it.x - x) < columnWidth * 0.48 }.mapNotNull { word ->
            val range = clockRange.find(word.text) ?: return@mapNotNull null
            val values = range.groupValues.drop(1).map(String::toInt)
            val number = ((word.y - rows.origin) / rows.step - 0.35).roundToInt()
            val expected = periodTimes.getOrNull(number - 1) ?: return@mapNotNull null
            number.takeIf { expected == (values[0] * 60 + values[1] to values[2] * 60 + values[3]) }
        }.distinct()
        return confirmed.size >= 3
    }

    private data class Axis(val origin: Double, val step: Double) {
        fun at(index: Int) = origin + index * step
    }

    private fun fit(points: List<Pair<Int, Int>>): Axis? {
        val indexMean = points.map { it.first }.average()
        val valueMean = points.map { it.second }.average()
        val variance = points.sumOf { (i, _) -> (i - indexMean) * (i - indexMean) }
        if (variance <= 0) return null
        val step = points.sumOf { (i, v) -> (i - indexMean) * (v - valueMean) } / variance
        if (step < 12.0) return null
        val axis = Axis(valueMean - indexMean * step, step)
        return axis.takeIf { points.all { (i, value) -> abs(value - axis.at(i)) < step * 0.30 } }
    }

    private fun normalize(text: String) =
        accents.replace(Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD), "").trim()

    private fun minutes(time: String): Int = LocalTime.parse(time).toSecondOfDay() / 60
}
