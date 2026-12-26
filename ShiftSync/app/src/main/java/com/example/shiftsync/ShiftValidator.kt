package com.example.shiftsync

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Kết quả kiểm tra ca trực.
 */
data class ShiftValidationResult(
    val isValid: Boolean,
    val errors: List<String>
)

/**
 * Module kiểm tra ca trực:
 * 1. Ngày trực hợp lệ (không null, hợp lệ theo thời gian)
 * 2. Giờ bắt đầu / giờ kết thúc (đúng định dạng, giờ bắt đầu phải trước giờ kết thúc)
 * 3. Người được phân công hợp lệ (tài khoản tồn tại, là STAFF, không vượt capacity, không trùng lặp, không bị bận học)
 */
object ShiftValidator {
    private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun validate(
        date: LocalDate?,
        startTimeStr: String,
        endTimeStr: String,
        assignedStaffIds: List<String>,
        capacity: Int = 2,
        slotIndex: Int? = null,
        existingUsers: List<User> = AppState.users,
        busyList: List<String> = AppState.busy
    ): ShiftValidationResult {
        val errors = mutableListOf<String>()

        // 1. Kiểm tra ngày trực
        if (date == null) {
            errors.add("Ngày trực không được để trống.")
        }

        // 2. Kiểm tra giờ bắt đầu và kết thúc
        var startTime: LocalTime? = null
        var endTime: LocalTime? = null

        val cleanStart = startTimeStr.trim()
        val cleanEnd = endTimeStr.trim()

        if (cleanStart.isBlank()) {
            errors.add("Giờ bắt đầu không được để trống.")
        } else {
            try {
                startTime = LocalTime.parse(cleanStart, TIME_FORMATTER)
            } catch (_: DateTimeParseException) {
                errors.add("Giờ bắt đầu không đúng định dạng (HH:mm, VD: 07:00).")
            }
        }

        if (cleanEnd.isBlank()) {
            errors.add("Giờ kết thúc không được để trống.")
        } else {
            try {
                endTime = LocalTime.parse(cleanEnd, TIME_FORMATTER)
            } catch (_: DateTimeParseException) {
                errors.add("Giờ kết thúc không đúng định dạng (HH:mm, VD: 12:00).")
            }
        }

        if (startTime != null && endTime != null) {
            if (!startTime.isBefore(endTime)) {
                errors.add("Giờ bắt đầu ($cleanStart) phải nhỏ hơn giờ kết thúc ($cleanEnd).")
            }
        }

        // 3. Kiểm tra người được phân công
        if (capacity < 1) {
            errors.add("Sức chứa ca trực phải từ 1 người trở lên.")
        }

        if (assignedStaffIds.size > capacity) {
            errors.add("Số lượng người được phân công (${assignedStaffIds.size}) vượt quá sức chứa tối đa ($capacity).")
        }

        val uniqueStaff = assignedStaffIds.distinct()
        if (uniqueStaff.size < assignedStaffIds.size) {
            errors.add("Danh sách nhân viên bị trùng lặp.")
        }

        val validStaffUsers = existingUsers.filter { it.role == Role.STAFF }.map { it.id }.toSet()
        for (staffId in uniqueStaff) {
            val user = existingUsers.firstOrNull { it.id == staffId }
            if (user == null) {
                errors.add("Tài khoản '$staffId' không tồn tại trong hệ thống.")
            } else if (user.role != Role.STAFF) {
                errors.add("Tài khoản '${user.name}' ($staffId) không phải là nhân viên.")
            }

            // Kiểm tra lịch bận nếu có date và slotIndex
            if (date != null && slotIndex != null) {
                val dow = date.dayOfWeek.value
                val busyKey = "$staffId|$dow|$slotIndex"
                if (busyList.contains(busyKey)) {
                    val staffName = user?.name ?: staffId
                    errors.add("Nhân viên '$staffName' bị trùng lịch học vào ca này.")
                }
            }
        }

        return ShiftValidationResult(
            isValid = errors.isEmpty(),
            errors = errors
        )
    }

    /**
     * Hàm tiện ích kiểm tra nhanh đối tượng Shift có sẵn.
     */
    fun validate(
        shift: Shift,
        existingUsers: List<User> = AppState.users,
        busyList: List<String> = AppState.busy
    ): ShiftValidationResult {
        val slot = SLOTS.getOrNull(shift.slot)
        val startTime = slot?.start ?: "07:00"
        val endTime = slot?.end ?: "12:00"

        return validate(
            date = shift.date,
            startTimeStr = startTime,
            endTimeStr = endTime,
            assignedStaffIds = shift.staff,
            capacity = shift.capacity,
            slotIndex = shift.slot,
            existingUsers = existingUsers,
            busyList = busyList
        )
    }
}
