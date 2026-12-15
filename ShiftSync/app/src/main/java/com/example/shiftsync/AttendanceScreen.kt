package com.example.shiftsync

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun AttendanceScreen(user: User) {
    val isAdmin = user.role == Role.ADMIN
    val context = LocalContext.current
    var checkIn by rememberSaveable { mutableStateOf(true) }
    var shiftId by rememberSaveable { mutableStateOf<Int?>(null) }
    var zoom by remember { mutableStateOf<Attendance?>(null) }
    var filter by rememberSaveable { mutableStateOf("") }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { photo ->
        val id = shiftId
        if (photo != null && id != null) {
            val error = AppState.addAttendance(user.id, id, checkIn, photo)
            Toast.makeText(context, error ?: "Đã lưu ảnh chấm công", Toast.LENGTH_SHORT).show()
        }
    }
    val myShifts = if (isAdmin) emptyList() else AppState.shifts
        .filter { user.id in it.staff && it.date == LocalDate.now() }
        .sortedBy { it.slot }
    val selected = myShifts.firstOrNull { it.id == shiftId }

    fun capture(entering: Boolean) {
        val error = if (selected == null) "Hãy chọn ca trước"
            else AppState.attendanceError(user.id, selected.id, entering)
        if (error != null) {
            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
            return
        }
        checkIn = entering
        try {
            camera.launch(null)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Thiết bị không có ứng dụng camera.", Toast.LENGTH_SHORT).show()
        }
    }

    val query = filter.trim()
    val histories = AppState.attendance
        .filter { isAdmin || it.userId == user.id }
        .groupBy { it.userId to it.shiftId }
        .values.filter { records ->
            !isAdmin || AppState.userName(records.first().userId).contains(query, ignoreCase = true) ||
                records.any { it.time.format(DATETIME_FMT).contains(query) }
        }
    val activeRecords = histories.firstOrNull { it.first().shiftId == selected?.id }.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isAdmin) {
            item {
                PixelPanel {
                    PixelHeading("Chọn ca hôm nay", PixelGlyph.CALENDAR)
                    if (myShifts.isEmpty()) {
                        Text("Hôm nay bạn chưa có ca. Bạn có thể đăng ký ở tab Lịch.")
                    }
                    Column(Modifier.selectableGroup()) {
                        myShifts.forEach { shift ->
                            val chosen = selected?.id == shift.id
                            val shape = MaterialTheme.shapes.small
                            Row(
                                Modifier.fillMaxWidth().clip(shape).heightIn(min = 48.dp)
                                    .background(if (chosen) Mint else Paper)
                                    .selectable(chosen, role = SemanticsRole.RadioButton) { shiftId = shift.id }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = chosen, onClick = null)
                                Text(AppState.shiftLabel(shift), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            if (selected != null) {
                item {
                    PixelPanel {
                        PixelHeading("Ảnh của ca đang chọn", PixelGlyph.CAMERA, color = Peach)
                        PhotoPair(activeRecords, onView = { zoom = it }, onCapture = ::capture)
                    }
                }
            }
        }
        item {
            if (isAdmin) {
                PixelPanel {
                    PixelHeading("Ảnh chấm công của nhân viên", PixelGlyph.CAMERA, color = Peach)
                    OutlinedTextField(
                        value = filter,
                        onValueChange = { filter = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Tìm theo tên hoặc ngày") },
                        placeholder = { Text("dd/MM/yyyy") },
                        singleLine = true
                    )
                }
            } else {
                Text("Lịch sử chấm công của tôi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
        if (histories.isEmpty()) {
            item {
                PixelEmpty(
                    if (query.isEmpty()) "Chưa có dữ liệu chấm công." else "Không tìm thấy ảnh chấm công.",
                    PixelGlyph.CAMERA
                )
            }
        }
        items(histories, key = { group -> group.first().let { "${it.userId}/${it.shiftId}" } }) { group ->
            val record = group.first()
            val shift = AppState.shiftById(record.shiftId)
            PixelPanel {
                PixelHeading(
                    if (isAdmin) AppState.userName(record.userId) else shift?.let(AppState::shiftLabel) ?: "Ca đã chấm công",
                    PixelGlyph.CALENDAR,
                    detail = if (isAdmin) shift?.let(AppState::shiftLabel) else null
                )
                PhotoPair(group, onView = { zoom = it })
            }
        }
    }

    zoom?.let { record ->
        AlertDialog(
            onDismissRequest = { zoom = null },
            title = { Text(if (record.isCheckIn) "Ảnh vào ca" else "Ảnh cuối ca") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(record.time.format(DATETIME_FMT))
                    record.photo?.let { photo ->
                        Image(
                            bitmap = photo.asImageBitmap(),
                            contentDescription = "Ảnh chấm công đã lưu",
                            modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { zoom = null }) { Text("Đóng") } }
        )
    }
}

@Composable
private fun PhotoPair(records: List<Attendance>, onView: (Attendance) -> Unit, onCapture: ((Boolean) -> Unit)? = null) {
    val start = records.firstOrNull { it.isCheckIn }
    val end = records.firstOrNull { !it.isCheckIn }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 260.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PhotoSlot(true, start, onView, onCapture, Modifier.weight(1f))
                PhotoSlot(false, end, onView, onCapture, Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PhotoSlot(true, start, onView, onCapture, Modifier.fillMaxWidth())
                PhotoSlot(false, end, onView, onCapture, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun PhotoSlot(
    entering: Boolean,
    record: Attendance?,
    onView: (Attendance) -> Unit,
    onCapture: ((Boolean) -> Unit)?,
    modifier: Modifier
) {
    val label = if (entering) "Ảnh vào ca" else "Ảnh cuối ca"
    val shape = MaterialTheme.shapes.small
    Column(
        modifier.clip(shape).background(if (entering) Mint else Peach).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        if (record == null) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = 72.dp).background(Paper, shape),
                contentAlignment = Alignment.Center
            ) {
                PixelIcon(PixelGlyph.CAMERA, MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onCapture == null) Text("Chưa có ảnh", style = MaterialTheme.typography.bodySmall)
            else Button(onClick = { onCapture(entering) }, modifier = Modifier.fillMaxWidth()) {
                Text(if (entering) "Chụp vào ca" else "Chụp cuối ca")
            }
        } else {
            if (record.photo == null) {
                Text("Không tìm thấy tệp ảnh", style = MaterialTheme.typography.bodySmall)
            } else {
                Image(
                    bitmap = record.photo.asImageBitmap(),
                    contentDescription = label,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1.5f).clip(shape)
                        .clickable(onClickLabel = "Xem ảnh lớn") { onView(record) },
                    contentScale = ContentScale.Crop
                )
            }
            Text(record.time.format(DATETIME_FMT), style = MaterialTheme.typography.bodySmall)
        }
    }
}
