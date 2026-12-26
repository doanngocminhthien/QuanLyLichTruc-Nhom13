package com.example.shiftsync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ShiftValidatorTest {

    private val sampleUsers = listOf(
        User("admin", "Quản lý Hùng", "123", Role.ADMIN),
        User("an", "Nguyễn Văn An", "123", Role.STAFF),
        User("binh", "Trần Thị Bình", "123", Role.STAFF),
        User("chi", "Lê Minh Chi", "123", Role.STAFF)
    )

    private val sampleBusyList = listOf(
        "an|1|0", // an bận Thứ 2, ca 0
        "binh|2|1" // binh bận Thứ 3, ca 1
    )

    @Test
    fun validShift_returnsTrue() {
        val result = ShiftValidator.validate(
            date = LocalDate.of(2026, 12, 28), // Thứ 2
            startTimeStr = "07:00",
            endTimeStr = "12:00",
            assignedStaffIds = listOf("an", "binh"),
            capacity = 2,
            slotIndex = 1, // ca 1 (không dính busy an|1|0)
            existingUsers = sampleUsers,
            busyList = sampleBusyList
        )

        assertTrue(result.isValid)
        assertTrue(result.errors.isEmpty())
    }

    @Test
    fun invalidDate_returnsError() {
        val result = ShiftValidator.validate(
            date = null,
            startTimeStr = "07:00",
            endTimeStr = "12:00",
            assignedStaffIds = listOf("an"),
            capacity = 2,
            existingUsers = sampleUsers
        )

        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("Ngày trực không được để trống") })
    }

    @Test
    fun startTimeAfterEndTime_returnsError() {
        val result = ShiftValidator.validate(
            date = LocalDate.of(2026, 12, 28),
            startTimeStr = "13:00",
            endTimeStr = "10:00",
            assignedStaffIds = listOf("an"),
            capacity = 2,
            existingUsers = sampleUsers
        )

        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("phải nhỏ hơn giờ kết thúc") })
    }

    @Test
    fun invalidTimeFormat_returnsError() {
        val result = ShiftValidator.validate(
            date = LocalDate.of(2026, 12, 28),
            startTimeStr = "7:00 AM",
            endTimeStr = "12:00",
            assignedStaffIds = listOf("an"),
            capacity = 2,
            existingUsers = sampleUsers
        )

        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("định dạng") })
    }

    @Test
    fun staffExceedsCapacity_returnsError() {
        val result = ShiftValidator.validate(
            date = LocalDate.of(2026, 12, 28),
            startTimeStr = "07:00",
            endTimeStr = "12:00",
            assignedStaffIds = listOf("an", "binh", "chi"),
            capacity = 2,
            existingUsers = sampleUsers
        )

        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("vượt quá sức chứa tối đa") })
    }

    @Test
    fun nonExistentUserOrAdminAssigned_returnsError() {
        val result = ShiftValidator.validate(
            date = LocalDate.of(2026, 12, 28),
            startTimeStr = "07:00",
            endTimeStr = "12:00",
            assignedStaffIds = listOf("admin", "unknown_user"),
            capacity = 2,
            existingUsers = sampleUsers
        )

        assertFalse(result.isValid)
        assertEquals(2, result.errors.size)
        assertTrue(result.errors.any { it.contains("không phải là nhân viên") })
        assertTrue(result.errors.any { it.contains("không tồn tại") })
    }

    @Test
    fun staffConflictWithBusySchedule_returnsError() {
        val result = ShiftValidator.validate(
            date = LocalDate.of(2026, 12, 28), // Thứ 2 (dow = 1)
            startTimeStr = "07:00",
            endTimeStr = "12:00",
            assignedStaffIds = listOf("an"),
            capacity = 2,
            slotIndex = 0, // an|1|0
            existingUsers = sampleUsers,
            busyList = sampleBusyList
        )

        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("bị trùng lịch học") })
    }
}
