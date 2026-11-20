@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.shiftsync

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.OutlinedTextField

@Composable
fun AttendanceScreen(user: User) {
    val isAdmin = user.role == Role.ADMIN
    val ctx = LocalContext.current
    var checkIn by rememberSaveable { mutableStateOf(true) }
    var shiftId by rememberSaveable { mutableStateOf<Int?>(null) }
    var zoom by remember { mutableStateOf<Attendance?>(null) }

    var filter by rememberSaveable { mutableStateOf("") }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap: Bitmap? ->
        val id = shiftId
        if (bitmap != null && id != null) {
            val error = AppState.addAttendance(user.id, id, checkIn, bitmap)
            Toast.makeText(ctx, error ?: "Đã lưu ảnh chấm công", Toast.LENGTH_SHORT).show()
        }
    }
    val capture: (Boolean) -> Unit = capture@{ entering ->
        val id = shiftId
        val error = if (id == null) "Hãy chọn ca trước" else AppState.attendanceError(user.id, id, entering)
        if (error != null) {
            Toast.makeText(ctx, error, Toast.LENGTH_SHORT).show()
            return@capture
        }
        checkIn = entering
        try {
            camera.launch(null)
        } catch (_: android.content.ActivityNotFoundException) {
            Toast.makeText(ctx, "Thiết bị không có ứng dụng camera.", Toast.LENGTH_SHORT).show()
        }
    }

    val myShifts = AppState.shifts
        .filter { user.id in it.staff && it.date == LocalDate.now() }
        .sortedBy { it.slot }
    val records = AppState.attendance.filter {
        if (!isAdmin) it.userId == user.id
        else AppState.userName(it.userId).contains(filter.trim(), ignoreCase = true) ||
            it.time.format(DATETIME_FMT).contains(filter.trim())
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!isAdmin) {
            Text("Chọn ca cần chấm công (hôm nay)", fontWeight = FontWeight.Bold)
            if (myShifts.isEmpty()) Text("Hôm nay bạn chưa có ca nào. Hãy đăng ký ca ở tab Lịch.", color = Color.Gray)
            myShifts.forEach { s ->
                Row(Modifier.fillMaxWidth().clickable { shiftId = s.id }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = shiftId == s.id, onClick = { shiftId = s.id })
                    Text(AppState.shiftLabel(s), fontSize = 13.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { capture(true) }) { Text("Ảnh vào ca") }
                OutlinedButton(onClick = { capture(false) }) { Text("Ảnh cuối ca") }
            }
        }

        Text(if (isAdmin) "Ảnh chấm công của nhân viên" else "Lịch sử chấm công của tôi", fontWeight = FontWeight.Bold)
        if (isAdmin) OutlinedTextField(
            filter, { filter = it }, Modifier.fillMaxWidth(),
            label = { Text("Tìm theo tên hoặc ngày dd/MM/yyyy") }, singleLine = true
        )
        if (records.isEmpty()) Text("Chưa có dữ liệu chấm công.", color = Color.Gray)
        records.forEach { a ->
            val s = AppState.shiftById(a.shiftId)
            Card(Modifier.fillMaxWidth().clickable { zoom = a }) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        bitmap = a.photo.asImageBitmap(), contentDescription = null,
                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(AppState.userName(a.userId) + " · " + if (a.isCheckIn) "VÀO ca" else "CUỐI ca", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        if (s != null) Text(AppState.shiftLabel(s), fontSize = 12.sp)
                        Text(a.time.format(DATETIME_FMT), fontSize = 12.sp, color = Color.Gray)
                    }
                }
            }
        }
    }

    zoom?.let { a ->
        AlertDialog(
            onDismissRequest = { zoom = null },
            confirmButton = { TextButton(onClick = { zoom = null }) { Text("Đóng") } },
            text = {
                Image(bitmap = a.photo.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.Fit)
            }
        )
    }
}
