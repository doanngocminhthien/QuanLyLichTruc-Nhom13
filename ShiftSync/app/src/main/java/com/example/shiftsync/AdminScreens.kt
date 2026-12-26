@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.shiftsync

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

@Composable
fun ApprovalScreen() {
    val context = LocalContext.current
    val pending = AppState.swaps.filter { it.status == SwapStatus.WAIT_ADMIN }
    val history = AppState.swaps.filter { it.status != SwapStatus.WAIT_ADMIN }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PixelPanel {
            PixelHeading("Yêu cầu chờ duyệt (${pending.size})", PixelGlyph.APPROVAL, color = Peach)
            if (pending.isEmpty()) Text("Không có yêu cầu nào đang chờ.")
        }
        pending.forEach { r ->
            SwapCard(r) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { AppState.adminDecide(r.id, true)?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() } }) { Text("Duyệt") }
                    OutlinedButton(onClick = { AppState.adminDecide(r.id, false)?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() } }) { Text("Từ chối") }
                }
            }
        }
        Text("Lịch sử / đang chờ đồng nghiệp", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        if (history.isEmpty()) PixelEmpty("Chưa có yêu cầu trong mục này.", PixelGlyph.SWAP)
        history.forEach { SwapCard(it) }
    }
}

private fun money(v: Double): String = "%,d đ".format(v.toLong())

@Composable
fun StatsScreen(user: User) {
    val isAdmin = user.role == Role.ADMIN
    val today = LocalDate.now()
    var monthMode by remember { mutableStateOf(false) }
    val from = if (monthMode) today.withDayOfMonth(1) else AppState.mondayOf(today)
    val to = if (monthMode) from.plusMonths(1) else from.plusWeeks(1)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PixelPanel {
            PixelHeading("Kỳ thống kê", PixelGlyph.CHART, "${from.format(DATE_FMT)} – ${to.minusDays(1).format(DATE_FMT)}")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !monthMode, onClick = { monthMode = false }, label = { Text("Tuần này") })
                FilterChip(selected = monthMode, onClick = { monthMode = true }, label = { Text("Tháng này") })
            }
        }

        if (!isAdmin) {
            val h = AppState.hours(user.id, from, to)
            val n = AppState.shiftCount(user.id, from, to)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox("Số ca", "$n", Modifier.weight(1f))
                StatBox("Giờ theo lịch", "%.1f h".format(h), Modifier.weight(1f))
            }
            PixelPanel {
                PixelHeading("Lương dự kiến", PixelGlyph.CHART, "${money(user.hourlyRate.toDouble())}/giờ", Peach)
                Text(money(h * user.hourlyRate), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }

            val bars = if (!monthMode) (0..6).map { d ->
                val day = from.plusDays(d.toLong())
                DAY_SHORT[d] to AppState.hours(user.id, day, day.plusDays(1))
            } else {
                val list = mutableListOf<Pair<String, Double>>()
                var w = AppState.mondayOf(from)
                var i = 1
                while (w.isBefore(to)) {
                    val s = if (w.isBefore(from)) from else w
                    val e = if (w.plusWeeks(1).isAfter(to)) to else w.plusWeeks(1)
                    list.add("Tuần $i" to AppState.hours(user.id, s, e))
                    w = w.plusWeeks(1); i++
                }
                list
            }
            PixelPanel {
                Text(if (monthMode) "Giờ theo lịch từng tuần" else "Giờ theo lịch từng ngày", fontWeight = FontWeight.Bold)
                BarChart(bars)
            }
        } else {
            val staff = AppState.users.filter { it.role == Role.STAFF || AppState.shiftCount(it.id, from, to) > 0 }
            val open = AppState.shifts.filter { !it.date.isBefore(from) && it.date.isBefore(to) }.sumOf { it.capacity - it.staff.size }
            val hoursByEmployee = staff.associateWith { AppState.hours(it.id, from, to) }
            val total = hoursByEmployee.entries.sumOf { (staffMember, hours) -> hours * staffMember.hourlyRate }
            PixelPanel {
                PixelHeading("Tổng chi lương dự kiến", PixelGlyph.CHART, "$open chỗ còn trống trong kỳ", Peach)
                Text(money(total), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
            PixelPanel {
                Text("Chi tiết theo nhân viên", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                hoursByEmployee.entries.forEachIndexed { index, (u, h) ->
                    if (index > 0) HorizontalDivider()
                    Text(u.name, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatValue("Ca", "${AppState.shiftCount(u.id, from, to)}", Modifier.weight(0.65f))
                        StatValue("Giờ", "%.1f".format(h), Modifier.weight(0.75f))
                        StatValue("Lương dự kiến", money(h * u.hourlyRate), Modifier.weight(1.6f))
                    }
                }
            }
            PixelPanel {
                Text("Giờ theo lịch từng nhân viên", fontWeight = FontWeight.Bold)
                BarChart(hoursByEmployee.map { (u, hours) -> u.name.substringAfterLast(' ') to hours })
            }
        }
    }
}

@Composable //Hiển thị các chỉ số thống kê.
private fun StatBox(title: String, value: String, modifier: Modifier) {
    PixelPanel(modifier) {
        StatValue(title, value)
    }
}

@Composable
private fun StatValue(title: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}
@Composable //Vẽ biểu đồ cột thống kê.
private fun BarChart(data: List<Pair<String, Double>>) {
    val max = (data.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
    Row(
        Modifier.fillMaxWidth().height(146.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        data.forEach { (label, v) ->
            Column(Modifier.width(42.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom)) {
                Text(if (v > 0) "%.1f".format(v) else "", fontSize = 10.sp)
                Box(
                    Modifier.width(24.dp).height((100 * v / max).dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                )
                Text(label, fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PixelPanel {
            PixelHeading("Giới hạn ca", PixelGlyph.SETTINGS, "Số ca tối đa mỗi tuần của một nhân viên")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    enabled = AppState.weeklyLimit > 1,
                    onClick = { if (AppState.weeklyLimit > 1) { AppState.weeklyLimit--; AppState.save() } }
                ) { Text("−") }
                Text("${AppState.weeklyLimit} ca", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedButton(
                    enabled = AppState.weeklyLimit < 21,
                    onClick = { if (AppState.weeklyLimit < 21) { AppState.weeklyLimit++; AppState.save() } }
                ) { Text("+") }
            }
        }
        PixelPanel {
            PixelHeading("Tạo lịch ca", PixelGlyph.CALENDAR, "3 ca mỗi ngày · 2 chỗ mỗi ca", Peach)
            Button(onClick = {
                val last = AppState.shifts.maxOf { it.date }
                AppState.ensureWeek(AppState.mondayOf(last).plusWeeks(1))
                AppState.save()
                Toast.makeText(ctx, "Đã tạo lịch tuần kế tiếp", Toast.LENGTH_SHORT).show()
            }) { Text("Tạo lịch tuần kế tiếp") }
        }
        ShiftValidationPanel()
        AnnouncementPanel()
        EmployeePanel()
    }
}

@Composable
fun NotificationsScreen(user: User) {
    val list = AppState.notifications.filter { it.userId == user.id }
    val unread = list.count { !it.read }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            PixelPanel {
                PixelHeading(if (unread > 0) "$unread thông báo chưa đọc" else "Đã đọc tất cả", PixelGlyph.BELL)
                OutlinedButton(
                    enabled = unread > 0,
                    onClick = {
                        for (i in AppState.notifications.indices) {
                            val n = AppState.notifications[i]
                            if (n.userId == user.id && !n.read) AppState.notifications[i] = n.copy(read = true)
                        }
                        AppState.save()
                    }
                ) { Text("Đánh dấu tất cả đã đọc") }
            }
        }
        if (list.isEmpty()) item { PixelEmpty("Chưa có thông báo.", PixelGlyph.BELL) }
        items(list, key = { it.id }) { n ->
            PixelPanel {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PixelBadge(notificationGlyph(n.text), if (n.read) MaterialTheme.colorScheme.surfaceVariant else Peach)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (!n.read) {
                            Text("Chưa đọc", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                        }
                        Text(n.text, style = MaterialTheme.typography.bodyMedium, fontWeight = if (n.read) FontWeight.Normal else FontWeight.SemiBold)
                        Text(n.time.format(DATETIME_FMT), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private fun notificationGlyph(message: String): PixelGlyph = when {
    message.startsWith("Thông báo quản lý ·") -> PixelGlyph.BELL
    message.contains("đổi ca", ignoreCase = true) || message.contains(" muốn đổi ") -> PixelGlyph.SWAP
    message.contains(" đã chấm công ") -> PixelGlyph.CAMERA
    message.startsWith("Bạn được phân ca") || message.startsWith("Đăng ký thành công:") ||
        message.startsWith("Ca đã được gỡ/hủy:") || message.contains(" vừa đăng ký Ca ") -> PixelGlyph.CALENDAR
    else -> PixelGlyph.BELL
}
