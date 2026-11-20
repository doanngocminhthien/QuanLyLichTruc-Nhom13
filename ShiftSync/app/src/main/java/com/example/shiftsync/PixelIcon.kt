package com.example.shiftsync

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.floor

internal enum class PixelGlyph(vararg val rows: String) {
    CALENDAR(
        "..#...#..", "..#...#..", ".#######.", ".#.....#.", ".#######.",
        ".#.#.#.#.", ".#.....#.", ".#######.", "........."
    ),
    BOOK(
        ".........", ".###.###.", ".#..#..#.", ".#..#..#.", ".#..#..#.",
        ".#..#..#.", ".###.###.", "....#....", "........."
    ),
    CAMERA(
        ".........", "...###...", ".#######.", ".#.....#.", ".#..#..#.",
        ".#.....#.", ".#######.", ".........", "........."
    ),
    SWAP(
        ".........", ".....#...", "......#..", ".#######.", "......#..",
        "..#......", ".#######.", "..#......", "...#....."
    ),
    CHART(
        ".........", "......##.", "......##.", "....####.", "....####.",
        "..######.", "..######.", ".########", "........."
    ),
    APPROVAL(
        ".........", ".#######.", ".#.....#.", ".#....##.", ".##..#.#.",
        ".#.#.#.#.", ".#..#..#.", ".#######.", "........."
    ),
    SETTINGS(
        "....#....", "..#.#.#..", "...###...", "..##.##..", "###...###",
        "..##.##..", "...###...", "..#.#.#..", "....#...."
    ),
    BELL(
        "....#....", "...###...", "..#...#..", "..#...#..", "..#...#..",
        ".#.....#.", ".#######.", ".........", "...###..."
    ),
    SUN(
        "....#....", ".#.....#.", "...###...", "..#####..", "#.#####.#",
        "..#####..", "...###...", ".#.....#.", "....#...."
    ),
    CLOUD(
        ".........", "...###...", "..#####..", "..######.", ".########",
        "#########", "########.", ".........", "........."
    ),
    MOON(
        "....##...", "..###....", ".###.....", ".###.....", ".####....",
        ".#####..#", "..######.", "...####..", "........."
    )
}

@Composable
internal fun PixelIcon(glyph: PixelGlyph, tint: Color, modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier) {
        val pixel = floor(size.minDimension / 9)
        val left = floor((size.width - 9 * pixel) / 2)
        val top = floor((size.height - 9 * pixel) / 2)
        glyph.rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, cell ->
                if (cell == '#') {
                    drawRect(tint, Offset(left + x * pixel, top + y * pixel), Size(pixel, pixel))
                }
            }
        }
    }
}

internal fun SlotType.pixelGlyph(): PixelGlyph = when (index) {
    0 -> PixelGlyph.SUN
    1 -> PixelGlyph.CLOUD
    else -> PixelGlyph.MOON
}
