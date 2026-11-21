package com.example.shiftsync

import org.junit.Assert.assertEquals
import org.junit.Test

class UitTimetableTest {
    private val headers = (2..7).map { TimetableWord("Thứ $it", it * 100, 100) }
    private val times = listOf(
        "7:30 - 8:15", "8:15 - 9:00", "9:00 - 9:45", "10:00 - 10:45", "10:45 - 11:30",
        "13:00 - 13:45", "13:45 - 14:30", "14:30 - 15:15", "15:30 - 16:15", "16:15 - 17:00"
    )
    private val labels = times.flatMapIndexed { index, time ->
        val y = 124 + index * 40
        listOf(TimetableWord("Tiết ${index + 1}", 100, y), TimetableWord("($time)", 100, y + 16))
    }

    @Test
    fun readsMergedClassesFromTheUitLayout() {
        val classes = mapOf(2 to (1..5).toList(), 3 to (6..10).toList(), 4 to (1..10).toList(),
            5 to (1..3).toList(), 6 to (1..4).toList())
        val result = read(headers + labels, classes)
        assertEquals(
            TimetableReadResult.Ready(setOf(
                TimetableCell(1, 0), TimetableCell(2, 1), TimetableCell(3, 0),
                TimetableCell(3, 1), TimetableCell(4, 0), TimetableCell(5, 0)
            )),
            result
        )
    }

    @Test
    fun readsSinglePeriodAndToleratesSomeMissingOcrLabels() {
        val result = read(headers.drop(2) + labels.drop(6), mapOf(7 to listOf(10)))
        assertEquals(TimetableReadResult.Ready(setOf(TimetableCell(6, 1))), result)
    }

    @Test
    fun rejectsUnrecognizedTimingAndLowContrast() {
        val classes = mapOf(2 to listOf(1, 2))
        assertEquals(TimetableReadResult.Incomplete, read(headers + labels.map { it.copy(text = it.text.replace(':', '.')) }, classes))
        assertEquals(TimetableReadResult.Incomplete, read(headers + labels, classes, light = 211))
        assertEquals(TimetableReadResult.Incomplete, read(headers.take(3) + labels, classes))
    }

    @Test
    fun distinguishesUnrelatedImagesAndTimetableTitlesWithoutTheGrid() {
        assertEquals(TimetableReadResult.Unsupported, read(emptyList(), emptyMap()))
        assertEquals(TimetableReadResult.Unsupported, read(listOf(TimetableWord("Thứ 2", 200, 100)), emptyMap()))
        assertEquals(TimetableReadResult.Incomplete, read(listOf(TimetableWord("THỜI KHÓA BIỂU HỌC KỲ 1", 400, 50)), emptyMap()))
    }

    @Test
    fun rejectsATimetableWhenTheLastColumnOrRowIsCropped() {
        val classes = mapOf(2 to listOf(1, 2))
        assertEquals(TimetableReadResult.Incomplete, read(headers + labels, classes, width = 738))
        assertEquals(TimetableReadResult.Incomplete, read(headers + labels, classes, height = 502))
    }

    private fun read(
        words: List<TimetableWord>,
        classes: Map<Int, List<Int>>,
        light: Int = 252,
        width: Int = 800,
        height: Int = 560
    ) =
        UitTimetable.read(words, width, height) { x, y ->
            val day = (x + 50) / 100
            val number = (y - 112) / 40 + 1
            if (number in classes[day].orEmpty()) light else 199
        }
}
