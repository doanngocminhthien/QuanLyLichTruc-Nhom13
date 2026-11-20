@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.shiftsync

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

@Composable
fun AvailabilityScreen(user: User) {
    val ctx = LocalContext.current
    val today = LocalDate.now()
    var weekOffset by remember { mutableIntStateOf(0) }
    val selected = remember { mutableStateListOf<Int>() }
    var alertMsg by remember { mutableStateOf<String?>(null) }
    val limit = AppState.weeklyLimit

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            val result = runCatching {
                val bitmap = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    ?: error("Ảnh không hợp lệ")
                AppState.saveTimetable(user.id, bitmap)
            }
            if (result.isFailure) alertMsg = "Không thể mở hoặc lưu ảnh thời khóa biểu."
        }
    }

    val week = AppState.mondayOf(today).plusWeeks(weekOffset.toLong())
    LaunchedEnsure(week)
    val already = AppState.weekCount(user.id, week)
    val candidates = AppState.shifts
        .filter { it.date == week || (it.date.isAfter(week) && it.date.isBefore(week.plusWeeks(1))) }
        .filter { AppState.checkRegister(user.id, it, checkLimit = false) == null }
        .sortedWith(compareBy({ it.date }, { it.slot }))

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PixelPanel {
            PixelHeading("Lịch học của bạn", PixelGlyph.BOOK, "Chạm vào ô để đánh dấu giờ bận học.")
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val minGridWidth = 400.dp
                val gridWidth = maxWidth.coerceAtLeast(minGridWidth)
                val scrolls = maxWidth < minGridWidth
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (scrolls) {
                        Text("Vuốt ngang để xem đủ tuần.", style = MaterialTheme.typography.bodySmall)
                    }
                    Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        Column(Modifier.width(gridWidth)) {
                            Row {
                                Spacer(Modifier.width(50.dp))
                                DAY_SHORT.forEach {
                                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            SLOTS.forEach { slot ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(slot.label, Modifier.width(50.dp), style = MaterialTheme.typography.labelMedium)
                                    for (dow in 1..7) {
                                        val busy = AppState.isBusyDow(user.id, dow, slot.index)
                                        Box(
                                            Modifier.weight(1f).heightIn(min = 50.dp).padding(1.dp)
                                                .clip(MaterialTheme.shapes.small)
                                                .background(if (busy) Peach else Mint)
                                                .clickable {
                                                    AppState.setBusy(user.id, dow, slot.index, !busy)
                                                    selected.clear()
                                                }
                                                .semantics {
                                                    contentDescription = "${DAY_LONG[dow - 1]}, ca ${slot.label}"
                                                    stateDescription = if (busy) "Bận học" else "Rảnh"
                                                },
                                            contentAlignment = Alignment.Center
                                        ) { Text(if (busy) "Học" else "Rảnh", style = MaterialTheme.typography.labelSmall) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        PixelPanel {
                    PixelHeading("Ảnh thời khóa biểu", PixelGlyph.CAMERA, color = Peach)
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text("Chọn ảnh từ thư viện") }
                    AppState.timetableImages[user.id]?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(), contentDescription = "Ảnh thời khóa biểu",
                            modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Fit
                        )
                        Button(onClick = {
                            // DEMO: giả lập OCR bằng dữ liệu mẫu. Bản thật: dùng ML Kit Text Recognition.
                            listOf(1 to 0, 2 to 1, 3 to 0, 4 to 1, 5 to 0).forEach { (d, s) -> AppState.setBusy(user.id, d, s, true) }
                            selected.clear()
                            Toast.makeText(ctx, "Đã điền lịch mẫu", Toast.LENGTH_SHORT).show()
                        }) { Text("Điền lịch mẫu") }
                        Text("Đối chiếu ảnh rồi đánh dấu lịch học thực tế ở bảng trên.", style = MaterialTheme.typography.bodySmall)
                    }
        }

        PixelPanel {
            PixelHeading("Ca có thể làm", PixelGlyph.CALENDAR)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = weekOffset == 0, onClick = { weekOffset = 0; selected.clear() }, label = { Text("Tuần này") })
                FilterChip(selected = weekOffset == 1, onClick = { weekOffset = 1; selected.clear() }, label = { Text("Tuần sau") })
            }
            Text(
                "Đã nhận: $already · Đang chọn: ${selected.size} · Giới hạn: $limit ca/tuần",
                color = if (already + selected.size >= limit) MaterialTheme.colorScheme.error else Color.Unspecified
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val room = (limit - already).coerceAtLeast(0)
                    val onePerDay = candidates.distinctBy { it.date }
                    val rest = candidates.filter { it !in onePerDay }
                    selected.clear()
                    selected.addAll((onePerDay + rest).take(room).map { it.id })
                    if (room == 0) alertMsg = "Bạn đã đạt giới hạn $limit ca trong tuần này."
                }) { Text("Tự động chọn") }
                OutlinedButton(onClick = { selected.clear() }) { Text("Xóa chọn") }
            }

            if (candidates.isEmpty()) Text("Không còn ca phù hợp (đã đủ người / trùng lịch học / đã qua).", color = Color.Gray)
            candidates.forEach { s ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        if (s.id in selected) selected.remove(s.id)
                        else if (already + selected.size >= limit) alertMsg = "Đã đạt giới hạn $limit ca/tuần. Không thể chọn thêm."
                        else selected.add(s.id)
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = s.id in selected, onCheckedChange = null)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Text(AppState.shiftLabel(s), fontSize = 13.sp)
                        Text("Còn ${s.capacity - s.staff.size} chỗ", fontSize = 11.sp, color = Color.Gray)
                    }
                }
            }

            Button(
                enabled = selected.isNotEmpty(),
                onClick = {
                    val failures = selected.toList().mapNotNull { id ->
                        val shift = AppState.shiftById(id)
                        AppState.assign(user.id, id, false)?.let { error ->
                            "${shift?.let(AppState::shiftLabel) ?: "Ca $id"} · $error"
                        }
                    }
                    val summary = "Đã đăng ký ${selected.size - failures.size}/${selected.size} ca."
                    selected.clear()
                    if (failures.isEmpty()) Toast.makeText(ctx, summary, Toast.LENGTH_SHORT).show()
                    else alertMsg = (listOf(summary) + failures).joinToString("\n")
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Đăng ký ${selected.size} ca đã chọn") }
        }
    }

    alertMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { alertMsg = null },
            title = { Text("Kiểm tra ca đã chọn") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { alertMsg = null }) { Text("Đã hiểu") } }
        )
    }
}

@Composable
private fun LaunchedEnsure(week: LocalDate) {
    androidx.compose.runtime.LaunchedEffect(week) { AppState.ensureWeek(week) }
}
