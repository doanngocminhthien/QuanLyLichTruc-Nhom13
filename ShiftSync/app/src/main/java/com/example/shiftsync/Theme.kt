package com.example.shiftsync

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun ShiftSyncTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF164A77),
            primaryContainer = Color(0xFFD9EBFF),
            onPrimaryContainer = Color(0xFF102E48),
            background = Color(0xFFF6F8FC),
            surface = Color(0xFFF6F8FC),
            surfaceVariant = Color(0xFFE5EDF6),
            onSurfaceVariant = Color(0xFF394C60),
            secondaryContainer = Color(0xFFCCEEE8),
            secondary = Color(0xFF12665E),
            tertiary = Color(0xFF8A4E0B)
        ),
        content = content
    )
}
