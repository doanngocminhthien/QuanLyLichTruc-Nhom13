@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.shiftsync

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ShiftSyncTheme {
                Surface(Modifier.fillMaxSize()) { OpenApp() }
            }
        }
    }

    @Composable
    private fun OpenApp() {
        var ready by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }
        var attempt by remember { mutableIntStateOf(0) }

        LaunchedEffect(attempt) {
            try {
                AppState.initialize(this@MainActivity)
                ready = true
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("ShiftSync", "Cannot open the local database", error)
                failed = true
            }
        }

        if (ready) {
            AppRoot()
        } else {
            Box(contentAlignment = Alignment.Center) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (failed) "Không mở được dữ liệu trên thiết bị." else "Đang mở dữ liệu…")
                    if (failed) TextButton(onClick = { failed = false; attempt++ }) { Text("Thử lại") }
                }
            }
        }
    }
}

@Composable //Kiểm tra trạng thái đăng nhập để quyết định hiển thị màn hình Đăng nhập, Đăng ký hay màn hình chính.
fun AppRoot() {
    var registering by remember { mutableStateOf(false) }
    val user = AppState.currentUser
    when {
        user != null -> androidx.compose.runtime.key(user.id) { MainScreen(user) }
        registering -> RegisterScreen(onBack = { registering = false })
        else -> LoginScreen(onRegister = { registering = true })
    }
}

@Composable //Tạo thanh điều hướng và xác định các màn hình theo vai trò Admin hoặc Staf
fun MainScreen(user: User) {
    val isAdmin = user.role == Role.ADMIN
    val tabs = if (isAdmin)
        listOf("Lịch" to PixelGlyph.CALENDAR, "Duyệt ca" to PixelGlyph.APPROVAL, "Chấm công" to PixelGlyph.CAMERA,
            "Thống kê" to PixelGlyph.CHART, "Cài đặt" to PixelGlyph.SETTINGS)
    else
        listOf("Lịch" to PixelGlyph.CALENDAR, "Lịch học" to PixelGlyph.BOOK, "Chấm công" to PixelGlyph.CAMERA,
            "Đổi ca" to PixelGlyph.SWAP, "Thống kê" to PixelGlyph.CHART)

    var tab by remember { mutableIntStateOf(0) }
    var showNotif by remember { mutableStateOf(false) }
    val unread = AppState.notifications.count { it.userId == user.id && !it.read }

    Scaffold(
        containerColor = Cream,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        if (showNotif) "Thông báo" else tabs[tab].first,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    if (showNotif) TextButton(onClick = { showNotif = false }) { Text("‹ Quay lại") }
                    else Column(Modifier.padding(start = 16.dp)) {
                        Text("ShiftSync", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(if (isAdmin) "Quản lý" else "Nhân viên", style = MaterialTheme.typography.labelSmall)
                    }
                },
                actions = {
                    TextButton(
                        onClick = { showNotif = true },
                        modifier = Modifier.semantics {
                            contentDescription = if (unread == 0) "Thông báo" else "Thông báo, $unread chưa đọc"
                        }
                    ) {
                        BadgedBox(badge = {
                            if (unread > 0) Badge(containerColor = Peach, contentColor = Ink) {
                                Text(if (unread > 99) "99+" else unread.toString())
                            }
                        }) {
                            PixelIcon(PixelGlyph.BELL, Ink)
                        }
                    }
                    TextButton(onClick = { AppState.currentUser = null }) { Text("Thoát") }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Cream,
                    titleContentColor = Ink,
                    navigationIconContentColor = Ink
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Paper, tonalElevation = 0.dp) {
                tabs.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i && !showNotif,
                        onClick = { tab = i; showNotif = false },
                        icon = { PixelIcon(icon, if (tab == i && !showNotif) Ink else MaterialTheme.colorScheme.onSurfaceVariant) },
                        label = { Text(label, fontSize = 10.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = Mint,
                            selectedTextColor = Ink,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            if (showNotif) {
                NotificationsScreen(user)
            } else if (isAdmin) {
                when (tab) {
                    0 -> ScheduleScreen(user)
                    1 -> ApprovalScreen()
                    2 -> AttendanceScreen(user)
                    3 -> StatsScreen(user)
                    else -> SettingsScreen()
                }
            } else {
                when (tab) {
                    0 -> ScheduleScreen(user)
                    1 -> AvailabilityScreen(user)
                    2 -> AttendanceScreen(user)
                    3 -> SwapScreen(user)
                    else -> StatsScreen(user)
                }
            }
        }
    }
}
