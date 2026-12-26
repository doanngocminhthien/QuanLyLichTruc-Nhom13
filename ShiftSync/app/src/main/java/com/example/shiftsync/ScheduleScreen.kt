@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.shiftsync

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.rememberDatePickerState

private val OpenShift = Color(0xFFDDECF7)
private val FullShift = Color(0xFFECE8E0)
private val BusyShift = Color(0xFFFFDCD5)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleScreen(user: User) {
    val isAdmin = user.role == Role.ADMIN
    val today = LocalDate.now()
    var weekStart by remember { mutableStateOf(AppState.mondayOf(today)) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var monthView by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<Int?>(null) }
    var alertMsg by remember { mutableStateOf<String?>(null) }

    fun goWeek(delta: Long) {
        weekStart = weekStart.plusWeeks(delta)
        AppState.ensureWeek(weekStart)
        selectedId = null
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScheduleOverview(user, today)
        ShiftSearchPanel(user) { alertMsg = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val colors = FilterChipDefaults.filterChipColors(containerColor = Paper, selectedContainerColor = Mint)
            FilterChip(selected = !monthView, onClick = { monthView = false }, label = { Text("Xem theo tuần") }, colors = colors)
            FilterChip(
                selected = monthView,
                onClick = { monthView = true; AppState.ensureMonth(month) },
                label = { Text("Xem theo tháng") },
                colors = colors
            )
        }

        if (!monthView) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { goWeek(-1) }, modifier = Modifier.semantics { contentDescription = "Tuần trước" }) { Text("‹", fontSize = 24.sp) }
                Text("${weekStart.format(DATE_FMT)} – ${weekStart.plusDays(6).format(DATE_FMT)}/${weekStart.year}", fontWeight = FontWeight.Bold)
                TextButton(onClick = { goWeek(1) }, modifier = Modifier.semantics { contentDescription = "Tuần sau" }) { Text("›", fontSize = 24.sp) }
            }

            if (!isAdmin) {
                val c = AppState.weekCount(user.id, weekStart)
                val limit = AppState.weeklyLimit
                Column(
                    Modifier.fillMaxWidth().background(Paper, MaterialTheme.shapes.medium).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text("Số ca đã nhận trong tuần: $c / $limit", style = MaterialTheme.typography.labelLarge)
                    LinearProgressIndicator(
                        progress = { (c.toFloat() / limit).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                        trackColor = Mint,
                        color = if (c >= limit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Lưới lịch tuần: cột = thứ, hàng = ca
            Column(
                Modifier.fillMaxWidth().background(Paper, MaterialTheme.shapes.large)
                    .border(1.dp, Line, MaterialTheme.shapes.large).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.width(46.dp))
                    for (d in 0..6) {
                        val date = weekStart.plusDays(d.toLong())
                        Column(
                            Modifier.weight(1f).padding(1.dp)
                                .background(if (date == today) Mint else Color.Transparent, RoundedCornerShape(8.dp))
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(DAY_SHORT[d], fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                date.format(DATE_FMT), fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                for (slot in SLOTS) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.width(46.dp)) {
                            PixelIcon(slot.pixelGlyph(), MaterialTheme.colorScheme.tertiary, Modifier.size(16.dp))
                            Text(slot.label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(slot.start, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        for (d in 0..6) {
                            val date = weekStart.plusDays(d.toLong())
                            val shift = AppState.shiftAt(date, slot.index)
                            ShiftCell(Modifier.weight(1f), shift, user, shift != null && shift.id == selectedId) {
                                if (shift != null) selectedId = shift.id
                            }
                        }
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (isAdmin) ScheduleLegend("Chưa phân ca", Peach) else ScheduleLegend("Ca của tôi", Mint)
                ScheduleLegend("Còn chỗ", OpenShift)
                ScheduleLegend("Đầy", FullShift)
                if (!isAdmin) ScheduleLegend("Trùng lịch học", BusyShift)
            }

            val sel = selectedId?.let { AppState.shiftById(it) }
            if (sel != null) ShiftDetail(sel, user) { alertMsg = it }
            else Text("Chạm vào một ô để xem chi tiết ca.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        } else {
            MonthView(user, month, onMonth = { month = it; AppState.ensureMonth(it) }) { date ->
                weekStart = AppState.mondayOf(date)
                AppState.ensureWeek(weekStart)
                monthView = false
            }
        }
    }

    alertMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { alertMsg = null },
            title = { Text("⚠️ Cảnh báo") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { alertMsg = null }) { Text("Đã hiểu") } }
        )
    }
}



@Composable
private fun ShiftSearchPanel(user: User, onAlert: (String) -> Unit) {
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var selectedStaffId by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showStaffMenu by remember { mutableStateOf(false) }
    var selectedShiftId by remember { mutableStateOf<Int?>(null) }

    val staffMembers = AppState.users
        .filter { it.role == Role.STAFF }
        .sortedBy { it.name }

    val selectedStaff = staffMembers.firstOrNull { it.id == selectedStaffId }
    val hasFilter = selectedDate != null || selectedStaffId != null

    val results = if (hasFilter) {
        AppState.shifts
            .filter { shift ->
                (selectedDate == null || shift.date == selectedDate) &&
                        (selectedStaffId == null ||
                                shift.staff.any { it == selectedStaffId })
            }
            .sortedWith(compareBy<Shift> { it.date }.thenBy { it.slot })
    } else {
        emptyList()
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Paper)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Tìm / lọc ca trực", fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            selectedDate?.let {
                                "Ngày: ${it.format(DATE_FMT)}/${it.year}"
                            } ?: "Chọn ngày",
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { showStaffMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                selectedStaff?.name ?: "Chọn thành viên",
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }

                        DropdownMenu(
                            expanded = showStaffMenu,
                            onDismissRequest = { showStaffMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Tất cả thành viên") },
                                onClick = {
                                    selectedStaffId = null
                                    selectedShiftId = null
                                    showStaffMenu = false
                                }
                            )

                            staffMembers.forEach { member ->
                                DropdownMenuItem(
                                    text = { Text(member.name) },
                                    onClick = {
                                        selectedStaffId = member.id
                                        selectedShiftId = null
                                        showStaffMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (hasFilter) {
                    TextButton(onClick = {
                        selectedDate = null
                        selectedStaffId = null
                        selectedShiftId = null
                    }) {
                        Text("Xóa bộ lọc")
                    }
                }
            }
        }

        if (hasFilter) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Kết quả tìm kiếm: ${results.size} ca",
                        fontWeight = FontWeight.Bold
                    )

                    if (results.isEmpty()) {
                        Text("Không tìm thấy ca phù hợp với bộ lọc.")
                    } else {
                        results.forEach { shift ->
                            val names = shift.staff.joinToString {
                                AppState.userName(it)
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    selectedShiftId = shift.id
                                },
                                colors = CardDefaults.cardColors(
                                    containerColor =
                                        if (selectedShiftId == shift.id) Mint else Paper
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        AppState.shiftLabel(shift),
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    Text(
                                        "Nhân viên: ${names.ifBlank { "Chưa phân công" }}",
                                        fontSize = 13.sp
                                    )

                                    Text(
                                        "Số người: ${shift.staff.size}/${shift.capacity}",
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        selectedShiftId?.let {
                            AppState.shiftById(it)
                        }?.let { shift ->
                            ShiftDetail(shift, user, onAlert)
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis =
                (selectedDate ?: LocalDate.now()).toEpochDay() * 86_400_000L
        )

        AlertDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val date = LocalDate.ofEpochDay(
                            millis / 86_400_000L
                        )
                        selectedDate = date
                        AppState.ensureWeek(AppState.mondayOf(date))
                        selectedShiftId = null
                    }
                    showDatePicker = false
                }) {
                    Text("Áp dụng")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDatePicker = false
                }) {
                    Text("Hủy")
                }
            },
            text = {
                DatePicker(state = datePickerState)
            }
        )
    }
}


@Composable //Hiển thị thông tin tổng quan lịch.
private fun ScheduleOverview(user: User, today: LocalDate) {
    val admin = user.role == Role.ADMIN
    val nextShift = if (admin) null else AppState.shifts.asSequence()
        .filter { user.id in it.staff && !AppState.hasStarted(it) }
        .minWithOrNull(compareBy(Shift::date, Shift::slot))
    val slot = nextShift?.let { SLOTS[it.slot] }
    val assignedToday = if (admin) AppState.shifts.count { it.date == today && it.staff.isNotEmpty() } else 0
    val waiting = if (admin) AppState.swaps.count { it.status == SwapStatus.WAIT_ADMIN } else 0

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = Ink, contentColor = Paper)
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (admin) "Hôm nay · ${today.format(DATE_FMT)}" else "Ca tiếp theo",
                    style = MaterialTheme.typography.labelLarge,
                    color = Mint
                )
                Text(
                    when {
                        admin -> "$assignedToday ca đã phân"
                        slot != null -> "Ca ${slot.label} · ${slot.start}–${slot.end}"
                        else -> "Chưa có ca sắp tới"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                when {
                    admin -> Text("$waiting yêu cầu đổi ca chờ duyệt", style = MaterialTheme.typography.bodySmall, color = Mint)
                    nextShift != null -> Text(
                        "${DAY_LONG[nextShift.date.dayOfWeek.value - 1]} · ${nextShift.date.format(DATE_FMT)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Mint
                    )
                }
            }
            Box(
                Modifier.size(58.dp).background(Peach, RoundedCornerShape(17.dp)),
                contentAlignment = Alignment.Center
            ) {
                PixelIcon(slot?.pixelGlyph() ?: PixelGlyph.CALENDAR, Ink, Modifier.size(36.dp))
            }
        }
    }
}

@Composable
private fun ScheduleLegend(label: String, color: Color) {
    Text(
        label,
        modifier = Modifier.background(color, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelSmall,
        color = Ink
    )
}

@Composable // Hiển thị từng ô ca trong lưới lịch.
private fun ShiftCell(modifier: Modifier, shift: Shift?, user: User, selected: Boolean, onClick: () -> Unit) {
    if (shift == null) {
        Box(modifier.height(54.dp))
        return
    }
    val isAdmin = user.role == Role.ADMIN
    val mine = user.id in shift.staff
    val full = shift.staff.size >= shift.capacity
    val busy = !isAdmin && AppState.isBusy(user.id, shift.date, shift.slot)
    val past = shift.date.isBefore(LocalDate.now())
    val count = "${shift.staff.size}/${shift.capacity}"
    val (bg, label) = when {
        mine -> Mint to "✔ $count"
        busy -> BusyShift to "Học"
        full -> FullShift to "Đầy"
        isAdmin && shift.staff.isEmpty() -> Peach to count
        else -> OpenShift to count
    }
    val borderColor by animateColorAsState(if (selected) Ink else Color.Transparent, label = "shift selection")
    Box(
        modifier = modifier
            .height(54.dp)
            .padding(1.5.dp)
            .alpha(if (past) 0.5f else 1f)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(2.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = "${AppState.shiftLabel(shift)}, $label" },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 10.sp, textAlign = TextAlign.Center, color = Ink)
    }
}

@Composable //Hiển thị chi tiết khi chọn một ca.
private fun ShiftDetail(s: Shift, user: User, onAlert: (String) -> Unit) {
    val isAdmin = user.role == Role.ADMIN
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(AppState.shiftLabel(s), fontWeight = FontWeight.Bold)
            Text("Đã có ${s.staff.size}/${s.capacity} người · còn ${s.capacity - s.staff.size} chỗ")
            if (s.staff.isEmpty()) Text("Chưa có ai đăng ký", color = Color.Gray)
            s.staff.forEach { Text("• ${AppState.userName(it)}") }

            if (isAdmin) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sức chứa:")
                    OutlinedButton(onClick = {
                        if (s.capacity > 1 && s.capacity > s.staff.size) AppState.changeCapacity(s.id, -1)
                    }) { Text("−") }
                    Text("${s.capacity}", fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { AppState.changeCapacity(s.id, 1) }) { Text("+") }
                }
                Text("Phân ca cho nhân viên:", fontWeight = FontWeight.Bold)
                AppState.users.filter { it.role == Role.STAFF }.forEach { u ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        val c = AppState.weekCount(u.id, AppState.mondayOf(s.date))
                        Text("${u.name} ($c/${AppState.weeklyLimit})", Modifier.weight(1f).padding(end = 8.dp), fontSize = 13.sp)
                        if (u.id in s.staff) OutlinedButton(enabled = !AppState.hasStarted(s), onClick = { AppState.unassign(u.id, s.id) }) { Text("Gỡ") }
                        else Button(onClick = { AppState.assign(u.id, s.id, true)?.let(onAlert) }) { Text("Phân ca") }
                    }
                }
            } else {
                val mine = user.id in s.staff
                if (mine) {
                    OutlinedButton(onClick = {
                        if (AppState.hasStarted(s)) onAlert("Ca đã bắt đầu, không thể hủy.") else AppState.unassign(user.id, s.id)
                    }) { Text("Hủy đăng ký ca này") }
                } else {
                    val err = AppState.checkRegister(user.id, s)
                    Button(onClick = { AppState.assign(user.id, s.id, false)?.let(onAlert) }) { Text("Đăng ký ca này") }
                    if (err != null) Text(err, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable //Hiển thị lịch theo tháng.
private fun MonthView(user: User, month: YearMonth, onMonth: (YearMonth) -> Unit, onPick: (LocalDate) -> Unit) {
    val isAdmin = user.role == Role.ADMIN
    val today = LocalDate.now()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onMonth(month.minusMonths(1)) }) { Text("◀") }
        Text("Tháng ${month.monthValue}/${month.year}", fontWeight = FontWeight.Bold)
        TextButton(onClick = { onMonth(month.plusMonths(1)) }) { Text("▶") }
    }
    Row(Modifier.fillMaxWidth()) {
        DAY_SHORT.forEach {
            Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
    val offset = month.atDay(1).dayOfWeek.value - 1
    val len = month.lengthOfMonth()
    val rows = (offset + len + 6) / 7
    for (r in 0 until rows) {
        Row(Modifier.fillMaxWidth()) {
            for (c in 0..6) {
                val day = r * 7 + c - offset + 1
                if (day < 1 || day > len) {
                    Box(Modifier.weight(1f).height(56.dp))
                } else {
                    val date = month.atDay(day)
                    val cnt = AppState.shifts.filter { it.date == date }
                        .sumOf { if (isAdmin) it.staff.size else if (user.id in it.staff) 1 else 0 }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .padding(1.5.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (cnt > 0) Color(0xFFC8E6C9) else Color(0xFFF5F5F5))
                            .then(if (date == today) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)) else Modifier)
                            .clickable { onPick(date) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$day", fontSize = 13.sp, fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal)
                            if (cnt > 0) Text("$cnt ca", fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
    Text("Chạm vào một ngày để mở tuần chứa ngày đó. Ô xanh = có ca.", fontSize = 12.sp, color = Color.Gray)
}
