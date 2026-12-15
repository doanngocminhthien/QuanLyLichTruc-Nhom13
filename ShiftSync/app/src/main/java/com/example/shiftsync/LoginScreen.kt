@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.shiftsync

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(onRegister: () -> Unit) {
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    Box(
        Modifier.fillMaxSize().background(Cream).verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.background(Mint, RoundedCornerShape(10.dp)).padding(7.dp)) {
                    PixelIcon(PixelGlyph.CALENDAR, Ink)
                }
                Text("ShiftSync", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Image(
                painter = painterResource(R.drawable.shift_cafe_pixel),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(1.9f).clip(MaterialTheme.shapes.extraLarge)
            )
            Card(
                modifier = Modifier.fillMaxWidth().border(1.dp, Line, MaterialTheme.shapes.large),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = Paper)
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Đăng nhập", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = username, onValueChange = { username = it },
                        label = { Text("Tên đăng nhập") }, singleLine = true,
                        shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password, onValueChange = { password = it },
                        label = { Text("Mật khẩu") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()
                    )
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Button(
                        onClick = {
                            submitting = true
                            error = null
                            scope.launch {
                                try {
                                    if (!AppState.login(username, password)) error = "Sai tên đăng nhập hoặc mật khẩu."
                                } finally {
                                    submitting = false
                                }
                            }
                        },
                        enabled = !submitting,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) { Text(if (submitting) "Đang đăng nhập…" else "Đăng nhập", fontWeight = FontWeight.SemiBold) }
                    TextButton(onClick = onRegister, enabled = !submitting, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Tạo tài khoản nhân viên")
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Mint)
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text("Tài khoản demo · Mật khẩu 123", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = { username = "admin"; password = "123" }, label = { Text("admin") })
                        AssistChip(onClick = { username = "an"; password = "123" }, label = { Text("an") })
                        AssistChip(onClick = { username = "binh"; password = "123" }, label = { Text("binh") })
                    }
                }
            }
        }
    }
}

@Composable
fun RegisterScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    androidx.activity.compose.BackHandler { if (!submitting) onBack() }
    Box(
        Modifier.fillMaxSize().background(Cream).verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onBack, enabled = !submitting) { Text("‹ Quay lại đăng nhập") }
            PixelPanel {
                PixelHeading("Tạo tài khoản", PixelGlyph.BOOK, "Tài khoản dành cho nhân viên", Peach)
                OutlinedTextField(
                    name, { name = it }, Modifier.fillMaxWidth(),
                    label = { Text("Họ và tên") }, singleLine = true
                )
                OutlinedTextField(
                    username, { username = it }, Modifier.fillMaxWidth(),
                    label = { Text("Tên đăng nhập") }, singleLine = true
                )
                OutlinedTextField(
                    password, { password = it }, Modifier.fillMaxWidth(),
                    label = { Text("Mật khẩu") }, supportingText = { Text("Ít nhất 8 ký tự") },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                OutlinedTextField(
                    confirm, { confirm = it }, Modifier.fillMaxWidth(),
                    label = { Text("Xác nhận mật khẩu") },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    enabled = !submitting,
                    onClick = {
                        if (password != confirm) {
                            error = "Hai mật khẩu chưa khớp."
                        } else {
                            submitting = true
                            error = null
                            scope.launch {
                                try {
                                    error = AppState.register(name, username, password)
                                    if (error == null) {
                                        android.widget.Toast.makeText(context, "Đã tạo tài khoản. Bạn có thể đăng nhập.", android.widget.Toast.LENGTH_SHORT).show()
                                        onBack()
                                    }
                                } finally {
                                    submitting = false
                                }
                            }
                        }
                    }
                ) { Text(if (submitting) "Đang đăng ký…" else "Đăng ký") }
            }
        }
    }
}
