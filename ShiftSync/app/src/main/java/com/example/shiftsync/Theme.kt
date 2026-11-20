package com.example.shiftsync

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal val Ink = Color(0xFF173D38)
internal val Cream = Color(0xFFFFF8EB)
internal val Paper = Color(0xFFFFFDF7)
internal val Mint = Color(0xFFD5EFE2)
internal val Peach = Color(0xFFFFDFC7)
internal val Line = Color(0xFFDEDCCE)

@Composable
fun ShiftSyncTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Ink,
            primaryContainer = Mint,
            onPrimaryContainer = Ink,
            background = Cream,
            onBackground = Ink,
            surface = Paper,
            onSurface = Ink,
            surfaceVariant = Color(0xFFF3EBDC),
            onSurfaceVariant = Color(0xFF48605A),
            outline = Color(0xFF707B70),
            outlineVariant = Line,
            secondaryContainer = Mint,
            onSecondaryContainer = Ink,
            secondary = Color(0xFF276859),
            tertiary = Color(0xFF89492A),
            tertiaryContainer = Peach,
            onTertiaryContainer = Color(0xFF562711)
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(26.dp)
        ),
        content = content
    )
}
