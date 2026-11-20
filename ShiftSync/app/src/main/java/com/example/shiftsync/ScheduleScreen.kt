@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.shiftsync

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth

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
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !monthView, onClick = { monthView = false }, label = { Text("Xem theo tuần") })
            FilterChip(
                selected = monthView,
                onClick = { monthView = true; AppState.ensureMonth(month) },
                label = { Text("Xem theo tháng") }
            )
        }

        if (!monthView) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { goWeek(-1) }) { Text("◀") }
                Text("${weekStart.format(DATE_FMT)} – ${weekStart.plusDays(6).format(DATE_FMT)}/${weekStart.year}", fontWeight = FontWeight.Bold)
                TextButton(onClick = { goWeek(1) }) { Text("▶") }
            }

            if (!isAdmin) {
                val c = AppState.weekCount(user.id, weekStart)
                val limit = AppState.weeklyLimit
                Text("Số ca đã nhận tuần này: $c / $limit", color = if (c >= limit) MaterialTheme.colorScheme.error else Color.Unspecified)
                LinearProgressIndicator(
                    progress = { (c.toFloat() / limit).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = if (c >= limit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            // Lưới lịch tuần: cột = thứ, hàng = ca
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.width(46.dp))
                for (d in 0..6) {
                    val date = weekStart.plusDays(d.toLong())
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(DAY_SHORT[d], fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            date.format(DATE_FMT), fontSize = 9.sp,
                            color = if (date == today) MaterialTheme.colorScheme.primary else Color.Gray
                        )
                    }
                }
            }
            for (slot in SLOTS) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(46.dp)) {
                        Text(slot.label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(slot.start, fontSize = 9.sp, color = Color.Gray)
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
            Text(
                if (isAdmin) "🟧 Chưa có ai   🟦 Còn chỗ   ⬜ Đầy" else "🟩 Ca của tôi   🟦 Còn chỗ   ⬜ Đầy   🟥 Bận học",
                fontSize = 12.sp
            )

            val sel = selectedId?.let { AppState.shiftById(it) }
            if (sel != null) ShiftDetail(sel, user) { alertMsg = it }
            else Text("Chạm vào một ô để xem chi tiết ca.", color = Color.Gray, fontSize = 13.sp)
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
        mine -> Color(0xFFC5E9DA) to "✔ $count"
        busy -> Color(0xFFFFDAD8) to "Học"
        full -> Color(0xFFE0E0E0) to "Đầy"
        isAdmin && shift.staff.isEmpty() -> Color(0xFFFFE0B2) to count
        else -> Color(0xFFD9EBFF) to count
    }
    Box(
        modifier = modifier
            .height(54.dp)
            .padding(1.5.dp)
            .alpha(if (past) 0.5f else 1f)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp)) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 11.sp, textAlign = TextAlign.Center, color = Color.Black)
    }
}

@Composable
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

@Composable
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
