package com.example.shiftsync

import android.content.Context
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDateTime
import java.time.LocalTime

enum class ShiftStatus(val label: String) {
    ASSIGNED("Được phân công"), CONFIRMED("Đã xác nhận"),
    COMPLETED("Đã hoàn thành"), SWAPPED("Đổi ca")
}

@Composable
fun ShiftStatusPanel(user: User) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("shift_status", Context.MODE_PRIVATE) }
    val saved = remember {
        mutableStateMapOf<String, String>().apply {
            prefs.all.forEach { (k, v) -> put(k, v as String) }
        }
    }
    val (past, upcoming) = AppState.shifts
        .filter { user.id in it.staff }
        .sortedWith(compareBy({ it.date }, { it.slot }))
        .partition { AppState.hasStarted(it) }

    PixelPanel {
        PixelHeading("Trạng thái ca của tôi", PixelGlyph.APPROVAL)
        (past.takeLast(3) + upcoming.take(5)).forEach { shift ->
            val key = "${shift.id}|${user.id}"
            val swapped = AppState.swaps.any {
                it.status == SwapStatus.APPROVED &&
                    (it.fromUser == user.id && it.toShiftId == shift.id ||
                        it.toUser == user.id && it.fromShiftId == shift.id)
            }
            val status = saved[key]?.let { ShiftStatus.valueOf(it) }
                ?: if (swapped) ShiftStatus.SWAPPED else ShiftStatus.ASSIGNED
            val ended = LocalDateTime.now()
                .isAfter(shift.date.atTime(LocalTime.parse(SLOTS[shift.slot].end)))
            val next = when (status) {
                ShiftStatus.COMPLETED -> null
                ShiftStatus.CONFIRMED -> if (ended) ShiftStatus.COMPLETED else null
                else -> ShiftStatus.CONFIRMED
            }

            Text(AppState.shiftLabel(shift))
            Text("Trạng thái: ${status.label}")
            if (next != null) {
                Button(onClick = {
                    saved[key] = next.name
                    prefs.edit().putString(key, next.name).apply()
                }) { Text(if (next == ShiftStatus.CONFIRMED) "Xác nhận ca" else "Hoàn thành") }
            }
        }
    }
}
