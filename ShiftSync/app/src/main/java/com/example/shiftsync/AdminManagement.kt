package com.example.shiftsync

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun AnnouncementPanel() {
    var forShift by remember { mutableStateOf(false) }
    var choice by remember { mutableStateOf<Int?>(null) }
    var message by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    val staff = AppState.users.filter { it.role == Role.STAFF }.map { it.id }.toSet()
    val available = AppState.shifts.filter {
        !it.date.isBefore(java.time.LocalDate.now()) && it.staff.any(staff::contains)
    }.sortedWith(compareBy({ it.date }, { it.slot }))
    val chosen = available.firstOrNull { it.id == choice }
    val count = if (forShift) chosen?.staff?.count { it in staff } ?: 0 else staff.size

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Gửi thông báo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!forShift, { forShift = false; feedback = "" }, { Text("Tất cả") })
                FilterChip(forShift, { forShift = true; feedback = "" }, { Text("Theo ca") })
            }
            if (forShift) {
                OutlinedButton(onClick = { picking = true }, enabled = available.isNotEmpty()) {
                    Text(chosen?.let(AppState::shiftLabel) ?: "Chọn ca")
                }
                if (available.isEmpty()) Text("Chưa có ca từ hôm nay đã được phân người.")
            }
            Text("$count nhân viên nhận thông báo")
            OutlinedTextField(
                message, { message = it.take(500); feedback = "" }, Modifier.fillMaxWidth(),
                label = { Text("Nội dung") }, supportingText = { Text("${message.length}/500") },
                minLines = 2, maxLines = 5
            )
            Button(onClick = { confirming = true }, enabled = count > 0 && message.isNotBlank()) { Text("Gửi thông báo") }
            if (feedback.isNotBlank()) Text(feedback)
        }
    }

    if (picking) AlertDialog(
        onDismissRequest = { picking = false },
        title = { Text("Chọn ca nhận thông báo") },
        text = {
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(available, key = { it.id }) { shift ->
                    TextButton(onClick = { choice = shift.id; picking = false; feedback = "" }) {
                        Text(AppState.shiftLabel(shift))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { picking = false }) { Text("Đóng") } }
    )
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("Gửi cho $count nhân viên?") },
        text = { Text(if (forShift) chosen?.let(AppState::shiftLabel) ?: "Ca không còn hợp lệ." else "Toàn bộ nhân viên") },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text("Quay lại") } },
        confirmButton = {
            TextButton(enabled = count > 0, onClick = {
                confirming = false
                feedback = AppState.sendAnnouncement(message, if (forShift) checkNotNull(chosen).id else null)
                if (feedback.startsWith("Đã gửi")) message = ""
            }) { Text("Gửi") }
        }
    )
}

@Composable
fun EmployeePanel() {
    var query by remember { mutableStateOf("") }
    var employee by remember { mutableStateOf<User?>(null) }
    var rate by remember { mutableStateOf("") }
    var grant by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Nhân viên & lương theo giờ", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Tìm tên hoặc tài khoản") }, singleLine = true)
            val matches = AppState.users.filter {
                it.role == Role.STAFF && (it.name.contains(query.trim(), true) || it.id.contains(query.trim(), true))
            }
            if (matches.isEmpty()) Text("Không tìm thấy nhân viên.")
            matches.forEach { user ->
                OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                    employee = user
                    rate = user.hourlyRate.toString()
                    grant = false
                    error = null
                }) { Text("${user.name} · ${user.hourlyRate} đ/giờ") }
            }
        }
    }
    employee?.let { user ->
        AlertDialog(
            onDismissRequest = { employee = null },
            title = { Text(user.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(rate, { rate = it.filter(Char::isDigit).take(8) }, label = { Text("Lương theo giờ (đ)") }, singleLine = true)
                    FilterChip(grant, { grant = !grant }, { Text("Cấp quyền quản lý") })
                    if (grant) Text("Tài khoản sẽ dùng giao diện quản lý sau khi đăng nhập lại.")
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            dismissButton = { TextButton(onClick = { employee = null }) { Text("Hủy") } },
            confirmButton = {
                TextButton(onClick = {
                    error = AppState.updateEmployee(user.id, rate.toIntOrNull() ?: 0, grant)
                    if (error == null) employee = null
                }) { Text("Lưu") }
            }
        )
    }
}
