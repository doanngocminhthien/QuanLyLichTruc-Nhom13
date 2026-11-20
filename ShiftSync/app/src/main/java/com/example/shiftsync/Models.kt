package com.example.shiftsync

import android.graphics.Bitmap
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

enum class Role { ADMIN, STAFF }

data class User(
    val id: String,
    val name: String,
    val password: String,
    val role: Role,
    val hourlyRate: Int = 25000
)

data class SlotType(val index: Int, val label: String, val start: String, val end: String, val hours: Double)

val SLOTS = listOf(
    SlotType(0, "Sáng", "07:00", "12:00", 5.0),
    SlotType(1, "Chiều", "13:00", "17:00", 4.0),
    SlotType(2, "Tối", "17:30", "22:00", 4.5)
)

val DAY_SHORT = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
val DAY_LONG = listOf("Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ nhật")
val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
val DATETIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")

data class Shift(
    val id: Int,
    val date: LocalDate,
    val slot: Int,
    val capacity: Int,
    val staff: List<String>
)

enum class SwapStatus { WAIT_PEER, WAIT_ADMIN, APPROVED, REJECTED_PEER, REJECTED_ADMIN }

fun SwapStatus.label(): String = when (this) {
    SwapStatus.WAIT_PEER -> "⏳ Chờ đồng nghiệp trả lời"
    SwapStatus.WAIT_ADMIN -> "⏳ Chờ quản lý duyệt"
    SwapStatus.APPROVED -> "✅ Đã được duyệt"
    SwapStatus.REJECTED_PEER -> "❌ Đồng nghiệp từ chối"
    SwapStatus.REJECTED_ADMIN -> "❌ Quản lý từ chối / hủy"
}

data class SwapRequest(
    val id: Int,
    val fromUser: String,
    val toUser: String,
    val fromShiftId: Int,
    val toShiftId: Int,
    val status: SwapStatus
)

data class AppNotification(
    val id: Int,
    val userId: String,
    val text: String,
    val time: LocalDateTime,
    val read: Boolean = false
)

data class Attendance(
    val id: Int,
    val userId: String,
    val shiftId: Int,
    val isCheckIn: Boolean,
    val photo: Bitmap,
    val time: LocalDateTime
)
