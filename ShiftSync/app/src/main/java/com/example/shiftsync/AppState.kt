package com.example.shiftsync

import android.content.Context
import android.database.sqlite.SQLiteException
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/** Trạng thái dùng chung trên thiết bị, được lưu bằng SQLite. */
object AppState {
    private val accounts = mutableStateListOf(
        User("admin", "Quản lý Hùng", "123", Role.ADMIN),
        User("an", "Nguyễn Văn An", "123", Role.STAFF, 25000),
        User("binh", "Trần Thị Bình", "123", Role.STAFF, 27000),
        User("chi", "Lê Minh Chi", "123", Role.STAFF, 25000),
        User("dung", "Phạm Quốc Dũng", "123", Role.STAFF, 30000)
    )

    val users: List<User> get() = accounts
    private lateinit var database: ShiftSyncDatabase
    private val initialization = Mutex()

    suspend fun initialize(context: Context) = initialization.withLock {
        if (::database.isInitialized) return@withLock
        val store = ShiftSyncDatabase(context.applicationContext, users.toList(), workData())
        try {
            val data = withContext(Dispatchers.IO) { store.load() }
            accounts.replaceWith(data.users)
            weeklyLimit = data.work.weeklyLimit
            busy.replaceWith(data.work.busy)
            shifts.replaceWith(data.work.shifts)
            swaps.replaceWith(data.work.swaps)
            notifications.replaceWith(data.work.notifications)
            attendance.replaceWith(data.work.attendance)
            timetableImages.putAll(data.timetables)
            counter = (shifts.map { it.id } + swaps.map { it.id } +
                notifications.map { it.id } + attendance.map { it.id }).maxOrNull()?.plus(1) ?: 1
            database = store
        } finally {
            if (!::database.isInitialized) store.close()
        }
    }

    fun save() {
        database.saveWork(workData())
    }

    private fun workData() = WorkData(weeklyLimit, busy.toList(), shifts.toList(), swaps.toList(), notifications.toList(), attendance.toList())

    private fun <T> MutableList<T>.replaceWith(values: List<T>) {
        clear()
        addAll(values)
    }

    suspend fun register(name: String, id: String, password: String): String? {
        val normalized = id.trim().lowercase()
        if (name.isBlank() || name.trim().length > 80) return "Họ tên phải có từ 1 đến 80 ký tự."
        if (!normalized.matches(Regex("[a-z0-9_]{3,24}"))) return "Tên đăng nhập cần 3–24 ký tự, gồm chữ a–z, số hoặc dấu gạch dưới."
        if (accounts.any { it.id == normalized }) return "Tên đăng nhập đã tồn tại."
        if (password.length !in 8..128 || password.isBlank()) return "Mật khẩu cần từ 8 đến 128 ký tự."
        val hashed = withContext(Dispatchers.Default) { hashPassword(password) }
        val user = User(normalized, name.trim(), hashed, Role.STAFF)
        try {
            database.addUser(user)
        } catch (_: SQLiteException) {
            return "Không thể lưu tài khoản. Hãy thử lại."
        }
        accounts.add(user)
        return null
    }

    suspend fun login(id: String, password: String): Boolean {
        val user = accounts.firstOrNull { it.id == id.trim().lowercase() } ?: return false
        if (!withContext(Dispatchers.Default) { passwordMatches(password, user.password) }) return false
        currentUser = user
        return true
    }

    fun updateEmployee(id: String, rate: Int, grantAdmin: Boolean): String? {
        if (currentUser?.role != Role.ADMIN) return "Chỉ quản lý được chỉnh tài khoản."
        val index = accounts.indexOfFirst { it.id == id && it.role == Role.STAFF }
        if (index < 0 || rate !in 1..10_000_000) return "Nhân viên hoặc mức lương không hợp lệ."
        if (grantAdmin && shifts.any { id in it.staff && !hasStarted(it) })
            return "Hãy gỡ các ca sắp tới của nhân viên trước khi cấp quyền quản lý."
        val updated = accounts[index].copy(hourlyRate = rate, role = if (grantAdmin) Role.ADMIN else Role.STAFF)
        database.updateEmployee(updated)
        accounts[index] = updated
        return null
    }

    fun sendAnnouncement(message: String, shiftId: Int?): String {
        if (currentUser?.role != Role.ADMIN) return "Chỉ quản lý được gửi thông báo."
        val body = message.trim()
        if (body.isEmpty() || body.length > 500) return "Nhập nội dung từ 1 đến 500 ký tự."
        val shift = shiftId?.let(::shiftById)
        if (shiftId != null && shift == null) return "Không tìm thấy ca đã chọn."
        val recipients = users.filter { it.role == Role.STAFF && (shift == null || it.id in shift.staff) }.map { it.id }
        if (recipients.isEmpty()) return "Chưa có nhân viên trong phạm vi đã chọn."
        val title = shift?.let(::shiftLabel) ?: "Toàn bộ nhân viên"
        recipients.distinct().forEach { notify(it, "Thông báo quản lý · $title\n$body") }
        save()
        return "Đã gửi cho ${recipients.distinct().size} nhân viên."
    }

    var currentUser by mutableStateOf<User?>(null)
    var weeklyLimit by mutableIntStateOf(4)

    val shifts = mutableStateListOf<Shift>()
    /** "userId|thứ(1..7)|ca(0..2)" = ca bận học */
    val busy = mutableStateListOf<String>()
    val swaps = mutableStateListOf<SwapRequest>()
    val notifications = mutableStateListOf<AppNotification>()
    val attendance = mutableStateListOf<Attendance>()
    val timetableImages = mutableStateMapOf<String, Bitmap>()

    private var counter = 1
    private fun nid() = counter++

    init {
        val m = mondayOf(LocalDate.now())
        for (w in -1..3) ensureWeek(m.plusWeeks(w.toLong()))
        // Dữ liệu mẫu cho 3 tuần (trước, hiện tại, sau)
        for (i in shifts.indices) {
            val s = shifts[i]
            if (s.date.isBefore(m.minusWeeks(1)) || !s.date.isBefore(m.plusWeeks(2))) continue
            val staff = when {
                s.id % 11 == 0 -> listOf("binh", "dung")
                s.id % 13 == 0 -> listOf("an")
                s.id % 5 == 0 -> listOf("binh")
                s.id % 7 == 0 -> listOf("chi")
                else -> emptyList()
            }
            shifts[i] = s.copy(staff = staff)
        }
        busy.add("an|1|0"); busy.add("an|3|0"); busy.add("an|2|1")
        notify("admin", "Chào mừng! Đây là dữ liệu demo của ShiftSync.")
    }

    // ---------- Ngày / ca ----------
    fun mondayOf(d: LocalDate): LocalDate = d.minusDays((d.dayOfWeek.value - 1).toLong())

    fun ensureWeek(monday: LocalDate) {
        val existing = shifts.mapTo(mutableSetOf()) { it.date to it.slot }
        for (day in 0..6) {
            val date = monday.plusDays(day.toLong())
            for (slot in SLOTS) {
                if ((date to slot.index) !in existing) {
                    shifts.add(Shift(nid(), date, slot.index, 2, emptyList()))
                }
            }
        }
    }

    fun ensureMonth(m: YearMonth) {
        var w = mondayOf(m.atDay(1))
        while (!w.isAfter(m.atEndOfMonth())) {
            ensureWeek(w)
            w = w.plusWeeks(1)
        }
    }

    fun shiftAt(date: LocalDate, slot: Int): Shift? = shifts.firstOrNull { it.date == date && it.slot == slot }
    fun shiftById(id: Int): Shift? = shifts.firstOrNull { it.id == id }

    // ---------- Kiểm tra ca trực ----------
    fun validateShift(
        date: LocalDate?,
        startTime: String,
        endTime: String,
        staffIds: List<String>,
        capacity: Int = 2,
        slotIndex: Int? = null
    ): ShiftValidationResult {
        return ShiftValidator.validate(
            date = date,
            startTimeStr = startTime,
            endTimeStr = endTime,
            assignedStaffIds = staffIds,
            capacity = capacity,
            slotIndex = slotIndex,
            existingUsers = users,
            busyList = busy
        )
    }

    fun validateShift(shift: Shift): ShiftValidationResult {
        return ShiftValidator.validate(shift, users, busy)
    }

    private fun update(s: Shift) {
        val i = shifts.indexOfFirst { it.id == s.id }
        if (i >= 0) shifts[i] = s
    }

    fun changeCapacity(id: Int, delta: Int) {
        if (currentUser?.role != Role.ADMIN) return
        val shift = shiftById(id) ?: return
        val size = shift.capacity + delta
        if (size >= maxOf(1, shift.staff.size)) {
            update(shift.copy(capacity = size))
            save()
        }
    }

    fun hasStarted(shift: Shift): Boolean =
        !LocalDateTime.now().isBefore(shift.date.atTime(java.time.LocalTime.parse(SLOTS[shift.slot].start)))

    private fun notifyAdmins(message: String) {
        users.filter { it.role == Role.ADMIN }.forEach { notify(it.id, message) }
    }

    fun userName(id: String): String = users.firstOrNull { it.id == id }?.name ?: id

    fun shiftLabel(s: Shift): String {
        val t = SLOTS[s.slot]
        return "Ca ${t.label} (${t.start}–${t.end}) ${DAY_LONG[s.date.dayOfWeek.value - 1]} ${s.date.format(DATE_FMT)}"
    }

    fun weekCount(uid: String, monday: LocalDate): Int =
        shifts.count { uid in it.staff && !it.date.isBefore(monday) && it.date.isBefore(monday.plusWeeks(1)) }

    // ---------- Lịch bận học ----------
    fun isBusy(uid: String, date: LocalDate, slot: Int) = busy.contains("$uid|${date.dayOfWeek.value}|$slot")
    fun isBusyDow(uid: String, dow: Int, slot: Int) = busy.contains("$uid|$dow|$slot")
    fun saveTimetable(uid: String, bitmap: Bitmap) {
        database.saveTimetable(uid, bitmap)
        timetableImages[uid] = bitmap
    }

    fun setBusy(uid: String, dow: Int, slot: Int, value: Boolean) {
        val key = "$uid|$dow|$slot"
        if (value && !busy.contains(key)) busy.add(key)
        if (!value) busy.remove(key)
        save()
    }

    internal fun saveBusyTimetable(uid: String, cells: Set<TimetableCell>) {
        val prefix = "$uid|"
        val previous = busy.filter { it.startsWith(prefix) }
        busy.removeAll(previous.toSet())
        busy.addAll(cells.map { "$uid|${it.day}|${it.slot}" })
        try {
            save()
        } catch (exception: Exception) {
            busy.removeAll { it.startsWith(prefix) }
            busy.addAll(previous)
            throw exception
        }
    }

    // ---------- Đăng ký / phân ca ----------
    /** Trả về thông báo lỗi, hoặc null nếu hợp lệ. */
    fun checkRegister(uid: String, s: Shift, checkLimit: Boolean = true): String? {
        if (hasStarted(s)) return "Ca này đã bắt đầu."
        if (uid in s.staff) return "Đã đăng ký ca này rồi."
        if (s.staff.size >= s.capacity) return "Ca này đã đủ người."
        if (isBusy(uid, s.date, s.slot)) return "Ca này trùng lịch học."
        if (checkLimit && weekCount(uid, mondayOf(s.date)) >= weeklyLimit)
            return "Đã đạt giới hạn $weeklyLimit ca/tuần. Không thể chọn thêm ca trong tuần này."
        return null
    }

    fun assign(uid: String, shiftId: Int, byAdmin: Boolean): String? {
        val actor = currentUser ?: return "Bạn cần đăng nhập."
        if (byAdmin && actor.role != Role.ADMIN || !byAdmin && actor.id != uid)
            return "Bạn không có quyền phân ca này."
        if (users.none { it.id == uid && it.role == Role.STAFF }) return "Nhân viên không hợp lệ."
        val s = shiftById(shiftId) ?: return "Không tìm thấy ca."
        checkRegister(uid, s)?.let { return it }
        update(s.copy(staff = s.staff + uid))
        if (byAdmin) {
            notify(uid, "Bạn được phân ca mới: ${shiftLabel(s)}")
        } else {
            notify(uid, "Đăng ký thành công: ${shiftLabel(s)}")
            notifyAdmins("${userName(uid)} vừa đăng ký ${shiftLabel(s)}")
        }
        save()
        return null
    }

    fun unassign(uid: String, shiftId: Int) {
        val s = shiftById(shiftId) ?: return
        val actor = currentUser ?: return
        if ((actor.role != Role.ADMIN && actor.id != uid) || uid !in s.staff || hasStarted(s)) return
        update(s.copy(staff = s.staff - uid))
        for (i in swaps.indices) {
            val r = swaps[i]
            val pending = r.status == SwapStatus.WAIT_PEER || r.status == SwapStatus.WAIT_ADMIN
            if (pending && (r.fromShiftId == shiftId && r.fromUser == uid || r.toShiftId == shiftId && r.toUser == uid)) {
                swaps[i] = r.copy(status = SwapStatus.REJECTED_ADMIN)
                notify(r.fromUser, "Yêu cầu đổi ca đã hủy do phân công thay đổi.")
                notify(r.toUser, "Yêu cầu đổi ca đã hủy do phân công thay đổi.")
            }
        }
        notify(uid, "Ca đã được gỡ/hủy: ${shiftLabel(s)}")
        save()
    }

    // ---------- Đổi ca ----------
    fun createSwap(from: String, to: String, myShiftId: Int, theirShiftId: Int): String? {
        val a = shiftById(myShiftId) ?: return "Không tìm thấy ca của bạn."
        val b = shiftById(theirShiftId) ?: return "Không tìm thấy ca của đồng nghiệp."
        if (currentUser?.role != Role.STAFF || currentUser?.id != from || from == to || a.id == b.id) return "Yêu cầu đổi ca không hợp lệ."
        if (hasStarted(a) || hasStarted(b)) return "Một trong hai ca đã bắt đầu."
        if (from !in a.staff) return "Bạn không thuộc ca đã chọn."
        if (to !in b.staff) return "Đồng nghiệp không thuộc ca đã chọn."
        if (to in a.staff || from in b.staff) return "Một trong hai người đã có sẵn ca còn lại."
        val dup = swaps.any {
            (it.status == SwapStatus.WAIT_PEER || it.status == SwapStatus.WAIT_ADMIN) &&
                (it.fromShiftId == myShiftId || it.toShiftId == myShiftId ||
                    it.fromShiftId == theirShiftId || it.toShiftId == theirShiftId)
        }
        if (dup) return "Một trong các ca đang có yêu cầu đổi khác chờ xử lý."
        swaps.add(0, SwapRequest(nid(), from, to, myShiftId, theirShiftId, SwapStatus.WAIT_PEER))
        notify(to, "${userName(from)} muốn đổi ${shiftLabel(a)} lấy ${shiftLabel(b)} của bạn.")
        save()
        return null
    }

    fun peerRespond(id: Int, accept: Boolean) {
        val i = swaps.indexOfFirst { it.id == id }
        if (i < 0) return
        val r = swaps[i]
        if (currentUser?.id != r.toUser || r.status != SwapStatus.WAIT_PEER) return
        if (accept) {
            swaps[i] = r.copy(status = SwapStatus.WAIT_ADMIN)
            notifyAdmins("${userName(r.fromUser)} ⇄ ${userName(r.toUser)} đã thống nhất đổi ca, chờ bạn duyệt.")
            notify(r.fromUser, "${userName(r.toUser)} đã đồng ý đổi ca, đang chờ quản lý duyệt.")
        } else {
            swaps[i] = r.copy(status = SwapStatus.REJECTED_PEER)
            notify(r.fromUser, "${userName(r.toUser)} đã từ chối yêu cầu đổi ca của bạn.")
        }
        save()
    }

    fun adminDecide(id: Int, approve: Boolean): String? {
        if (currentUser?.role != Role.ADMIN) return "Chỉ quản lý được duyệt."
        val i = swaps.indexOfFirst { it.id == id }
        if (i < 0) return "Không tìm thấy yêu cầu."
        val r = swaps[i]
        if (r.status != SwapStatus.WAIT_ADMIN) return "Yêu cầu không còn chờ duyệt."
        if (approve) {
            val a = shiftById(r.fromShiftId) ?: return "Không tìm thấy ca."
            val b = shiftById(r.toShiftId) ?: return "Không tìm thấy ca."
            if (hasStarted(a) || hasStarted(b)) return "Ca đã bắt đầu. Hãy từ chối yêu cầu này."
            if (r.fromUser !in a.staff || r.toUser !in b.staff || r.toUser in a.staff || r.fromUser in b.staff)
                return "Phân công đã thay đổi."
            if (isBusy(r.fromUser, b.date, b.slot) || isBusy(r.toUser, a.date, a.slot))
                return "Ca mới trùng lịch học."
            val weekA = mondayOf(a.date)
            val weekB = mondayOf(b.date)
            val extra = if (weekA == weekB) 0 else 1
            if (weekCount(r.fromUser, weekB) + extra > weeklyLimit ||
                weekCount(r.toUser, weekA) + extra > weeklyLimit) return "Ca mới vượt giới hạn tuần."
            update(a.copy(staff = a.staff - r.fromUser + r.toUser))
            update(b.copy(staff = b.staff - r.toUser + r.fromUser))
        }
        swaps[i] = r.copy(status = if (approve) SwapStatus.APPROVED else SwapStatus.REJECTED_ADMIN)
        val message = if (approve) "Yêu cầu đổi ca đã được duyệt." else "Yêu cầu đổi ca bị từ chối."
        notify(r.fromUser, message)
        notify(r.toUser, message)
        save()
        return null
    }

    fun attendanceError(uid: String, shiftId: Int, isIn: Boolean): String? {
        val shift = shiftById(shiftId) ?: return "Không tìm thấy ca."
        if (currentUser?.id != uid || uid !in shift.staff) return "Bạn chưa được phân vào ca này."
        if (shift.date != LocalDate.now()) return "Chỉ chấm công cho ca trong ngày."
        val records = attendance.filter { it.userId == uid && it.shiftId == shiftId }
        if (records.any { it.isCheckIn == isIn }) return "Bạn đã chấm công lượt này."
        if (!isIn && records.none { it.isCheckIn }) return "Hãy chấm công vào ca trước."
        return null
    }

    fun addAttendance(uid: String, shiftId: Int, isIn: Boolean, photo: Bitmap): String? {
        attendanceError(uid, shiftId, isIn)?.let { return it }
        val now = LocalDateTime.now()
        val kind = if (isIn) "VÀO CA" else "CUỐI CA"
        val stamped = stampBitmap(photo, "$kind ${now.format(DATETIME_FMT)}")
        val id = nid()
        try {
            database.saveAttendancePhoto(id, stamped)
        } catch (_: java.io.IOException) {
            return "Không thể lưu ảnh chấm công."
        }
        attendance.add(0, Attendance(id, uid, shiftId, isIn, stamped, now))
        notifyAdmins("${userName(uid)} đã chấm công $kind.")
        save()
        return null
    }

    // ---------- Thống kê ----------
    fun hours(uid: String, from: LocalDate, toExclusive: LocalDate): Double =
        shifts.filter { uid in it.staff && !it.date.isBefore(from) && it.date.isBefore(toExclusive) }
            .sumOf { SLOTS[it.slot].hours }

    fun shiftCount(uid: String, from: LocalDate, toExclusive: LocalDate): Int =
        shifts.count { uid in it.staff && !it.date.isBefore(from) && it.date.isBefore(toExclusive) }

    // ---------- Thông báo ----------
    fun notify(uid: String, text: String) {
        notifications.add(0, AppNotification(nid(), uid, text, LocalDateTime.now()))
    }
}

/** Chèn dòng ngày giờ vào đáy ảnh chụp. */
fun stampBitmap(src: Bitmap, text: String): Bitmap {
    val bmp = src.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = bmp.width / 15f
        typeface = Typeface.DEFAULT_BOLD
    }
    val pad = bmp.width / 40f
    val bg = Paint().apply { color = android.graphics.Color.argb(160, 0, 0, 0) }
    val h = paint.textSize + pad * 2
    canvas.drawRect(0f, bmp.height - h, bmp.width.toFloat(), bmp.height.toFloat(), bg)
    canvas.drawText(text, pad, bmp.height - pad * 1.2f, paint)
    return bmp
}
