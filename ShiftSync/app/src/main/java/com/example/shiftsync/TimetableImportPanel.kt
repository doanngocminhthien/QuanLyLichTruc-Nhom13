package com.example.shiftsync

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun TimetableImportPanel(user: User, onApplied: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf<Set<TimetableCell>?>(null) }

    fun readImage(uri: Uri) {
        scanning = true
        message = null
        scope.launch {
            try {
                val bitmap = loadTimetableImage(context, uri)
                when (val result = recognizeTimetable(bitmap)) {
                    TimetableReadResult.Unsupported -> {
                        message = "Không tìm thấy thời khóa biểu UIT trong ảnh. Hãy chọn ảnh bảng lịch có cột thứ và hàng tiết."
                    }
                    TimetableReadResult.Incomplete -> {
                        message = "Ảnh thời khóa biểu thiếu hoặc mờ thông tin. Hãy chọn ảnh rõ, đủ các cột thứ và toàn bộ hàng tiết kèm giờ."
                    }
                    is TimetableReadResult.Ready -> {
                        AppState.saveTimetable(user.id, bitmap)
                        val alreadyBusy = (1..7).flatMap { day ->
                            SLOTS.filter { AppState.isBusyDow(user.id, day, it.index) }
                                .map { TimetableCell(day, it.index) }
                        }
                        draft = result.cells + alreadyBusy
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                message = "Không thể xử lý tệp ảnh. Hãy chọn lại ảnh hoặc thử tệp khác."
            } finally {
                scanning = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) readImage(uri)
    }

    PixelPanel {
        PixelHeading("Ảnh thời khóa biểu", PixelGlyph.CALENDAR, "Mẫu bảng theo thứ và tiết của UIT", Peach)
        Button(
            enabled = !scanning,
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        ) { Text("Chọn ảnh từ thư viện") }
        if (scanning) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Đang đọc thời khóa biểu…", style = MaterialTheme.typography.bodySmall)
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        AppState.timetableImages[user.id]?.let { bitmap ->
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Ảnh thời khóa biểu",
                modifier = Modifier.fillMaxWidth().height(170.dp),
                contentScale = ContentScale.Fit
            )
        }
    }

    draft?.let { cells ->
        AlertDialog(
            onDismissRequest = { draft = null },
            title = { Text("Kiểm tra giờ bận học") },
            text = {
                Column(
                    Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Đối chiếu các ô được đánh dấu với ảnh. Các ô đã lưu cũng được chọn sẵn.")
                    AppState.timetableImages[user.id]?.let { image ->
                        Image(
                            bitmap = image.asImageBitmap(),
                            contentDescription = "Ảnh dùng để đối chiếu",
                            modifier = Modifier.fillMaxWidth().height(116.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                    for (day in 1..7) {
                        Text(DAY_LONG[day - 1], style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (slot in SLOTS) {
                                val cell = TimetableCell(day, slot.index)
                                FilterChip(
                                    selected = cell in cells,
                                    onClick = { draft = if (cell in cells) cells - cell else cells + cell },
                                    modifier = Modifier.widthIn(min = 54.dp),
                                    label = { Text(slot.label) }
                                )
                            }
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { draft = null }) { Text("Hủy") } },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        AppState.saveBusyTimetable(user.id, cells)
                        onApplied()
                        message = "Đã lưu ${cells.size} ô bận học."
                    } catch (_: Exception) {
                        message = "Không thể lưu giờ bận học. Hãy thử lại."
                    } finally {
                        draft = null
                    }
                }) { Text("Lưu giờ bận học") }
            }
        )
    }
}
