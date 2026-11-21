package com.example.shiftsync

import android.content.ClipData
import android.content.Context
import android.content.Intent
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

private class CaptureTimetable : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: Context, input: Uri): Intent =
        super.createIntent(context, input).apply {
            clipData = ClipData.newRawUri("Ảnh thời khóa biểu", input)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
}

@Composable
internal fun TimetableImportPanel(user: User, onApplied: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val directory = remember(context) { File(context.cacheDir, "timetable-capture") }
    var captureName by rememberSaveable { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf<Set<TimetableCell>?>(null) }

    fun readImage(uri: Uri, temporary: File? = null) {
        scanning = true
        message = null
        scope.launch {
            try {
                val bitmap = loadTimetableImage(context, uri)
                AppState.saveTimetable(user.id, bitmap)
                val detected = recognizeTimetable(bitmap)
                if (detected == null) {
                    message = "Chưa đọc rõ bảng UIT. Hãy thử ảnh chụp thẳng, đủ cột thứ và hàng tiết, hoặc đánh dấu thủ công."
                } else {
                    val alreadyBusy = (1..7).flatMap { day ->
                        SLOTS.filter { AppState.isBusyDow(user.id, day, it.index) }
                            .map { TimetableCell(day, it.index) }
                    }
                    draft = detected + alreadyBusy
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                message = "Không thể mở, lưu hoặc đọc ảnh này. Hãy thử chụp lại hoặc chọn ảnh khác."
            } finally {
                scanning = false
                temporary?.delete()
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) readImage(uri)
    }
    val camera = rememberLauncherForActivityResult(remember { CaptureTimetable() }) { saved ->
        val file = captureName?.let { File(directory, it) }
        captureName = null
        if (saved && file != null) {
            readImage(FileProvider.getUriForFile(context, "${context.packageName}.timetable", file), file)
        } else {
            file?.delete()
        }
    }

    PixelPanel {
        PixelHeading("Ảnh thời khóa biểu", PixelGlyph.CAMERA, "Mẫu bảng theo thứ và tiết của UIT", Peach)
        Button(
            enabled = !scanning && captureName == null,
            onClick = {
                try {
                    directory.mkdirs()
                    val file = File.createTempFile("timetable-", ".jpg", directory)
                    captureName = file.name
                    camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.timetable", file))
                } catch (_: Exception) {
                    captureName?.let { File(directory, it).delete() }
                    captureName = null
                    message = "Không thể mở camera. Bạn có thể chọn ảnh từ thư viện."
                }
            }
        ) { Text("Chụp ảnh thời khóa biểu") }
        OutlinedButton(
            enabled = !scanning && captureName == null,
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
