@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.shiftsync

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SwapScreen(user: User) {
    val ctx = LocalContext.current
    var myPick by remember { mutableStateOf<Int?>(null) }
    var theirPick by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var alertMsg by remember { mutableStateOf<String?>(null) }

    val order = compareBy<Shift>({ it.date }, { it.slot })
    val mine = AppState.shifts.filter { user.id in it.staff && !AppState.hasStarted(it) }.sortedWith(order).take(30)
    val theirs = AppState.shifts
        .filter { user.id !in it.staff && !AppState.hasStarted(it) && it.staff.isNotEmpty() }
        .sortedWith(order)
        .flatMap { s -> s.staff.filter { it != user.id }.map { u -> s.id to u } }
        .take(40)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PixelPanel {
            PixelHeading("Yêu cầu mới", PixelGlyph.SWAP, "Đồng nghiệp đồng ý trước khi quản lý duyệt.", Peach)
            Text("Ca bạn đổi đi", style = MaterialTheme.typography.labelLarge)
            PickerDropdown(
                label = myPick?.let(AppState::shiftById)?.let(AppState::shiftLabel) ?: "Chọn ca của bạn ▾",
                options = mine, text = AppState::shiftLabel, onPick = { myPick = it.id }
            )
            Text("Ca bạn muốn nhận", style = MaterialTheme.typography.labelLarge)
            PickerDropdown(
                label = theirPick?.let { (sid, u) -> AppState.shiftById(sid)?.let { "${AppState.userName(u)} · ${AppState.shiftLabel(it)}" } }
                    ?: "Chọn ca của đồng nghiệp ▾",
                options = theirs,
                text = { (sid, u) -> AppState.shiftById(sid)?.let { "${AppState.userName(u)} · ${AppState.shiftLabel(it)}" }.orEmpty() },
                onPick = { theirPick = it }
            )
            Button(
                enabled = myPick != null && theirPick != null,
                onClick = {
                    val from = myPick ?: return@Button
                    val (toShift, colleague) = theirPick ?: return@Button
                    val error = AppState.createSwap(user.id, colleague, from, toShift)
                    if (error != null) alertMsg = error else {
                        myPick = null
                        theirPick = null
                        Toast.makeText(ctx, "Đã gửi yêu cầu đổi ca", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Gửi yêu cầu đổi ca") }
        }
        ShiftStatusPanel(user)
        Text("Yêu cầu liên quan đến tôi", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        val list = AppState.swaps.filter { it.fromUser == user.id || it.toUser == user.id }
        if (list.isEmpty()) PixelEmpty("Chưa có yêu cầu nào.", PixelGlyph.SWAP)
        list.forEach { r ->
            SwapCard(r) {
                if (r.toUser == user.id && r.status == SwapStatus.WAIT_PEER) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { AppState.peerRespond(r.id, true) }) { Text("Chấp nhận") }
                        OutlinedButton(onClick = { AppState.peerRespond(r.id, false) }) { Text("Từ chối") }
                    }
                }
            }
        }
    }

    alertMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { alertMsg = null },
            title = { Text("Không thể gửi yêu cầu") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { alertMsg = null }) { Text("Đã hiểu") } }
        )
    }
}

@Composable
private fun <T> PickerDropdown(label: String, options: List<T>, text: (T) -> String, onPick: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(label, maxLines = 2, fontSize = 13.sp) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (options.isEmpty()) DropdownMenuItem(text = { Text("Không có lựa chọn") }, onClick = { expanded = false })
            options.forEach { o ->
                DropdownMenuItem(text = { Text(text(o), fontSize = 13.sp) }, onClick = { expanded = false; onPick(o) })
            }
        }
    }
}

@Composable
fun SwapCard(r: SwapRequest, actions: @Composable () -> Unit = {}) {
    val a = AppState.shiftById(r.fromShiftId)
    val b = AppState.shiftById(r.toShiftId)
    val color = when (r.status) {
        SwapStatus.WAIT_PEER, SwapStatus.WAIT_ADMIN -> Peach
        SwapStatus.APPROVED -> Mint
        SwapStatus.REJECTED_PEER, SwapStatus.REJECTED_ADMIN -> MaterialTheme.colorScheme.errorContainer
    }
    PixelPanel {
        PixelHeading(r.status.label(), if (r.status == SwapStatus.APPROVED) PixelGlyph.APPROVAL else PixelGlyph.SWAP, color = color)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 248.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SwapShift("Người gửi", r.fromUser, a, Modifier.weight(1f))
                    SwapShift("Đồng nghiệp", r.toUser, b, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SwapShift("Người gửi", r.fromUser, a, Modifier.fillMaxWidth())
                    SwapShift("Đồng nghiệp", r.toUser, b, Modifier.fillMaxWidth())
                }
            }
        }
        actions()
    }
}

@Composable
private fun SwapShift(label: String, userId: String, shift: Shift?, modifier: Modifier) {
    Column(
        modifier.background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small).padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(AppState.userName(userId), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text(shift?.let(AppState::shiftLabel) ?: "Ca không còn trong lịch", style = MaterialTheme.typography.bodySmall)
    }
}
