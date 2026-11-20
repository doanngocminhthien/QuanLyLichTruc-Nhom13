@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.shiftsync

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppState.initialize(this)
        setContent {
            ShiftSyncTheme {
                Surface(Modifier.fillMaxSize()) { AppRoot() }
            }
        }
    }
}

@Composable
fun AppRoot() {
    var registering by remember { mutableStateOf(false) }
    val user = AppState.currentUser
    when {
        user != null -> androidx.compose.runtime.key(user.id) { MainScreen(user) }
        registering -> RegisterScreen(onBack = { registering = false })
        else -> LoginScreen(onRegister = { registering = true })
    }
}

@Composable
fun MainScreen(user: User) {
    val isAdmin = user.role == Role.ADMIN
    val tabs = if (isAdmin)
        listOf("Lịch" to "📅", "Duyệt ca" to "✅", "Chấm công" to "📸", "Thống kê" to "📊", "Cài đặt" to "⚙️")
    else
        listOf("Lịch" to "📅", "Lịch học" to "🎓", "Chấm công" to "📸", "Đổi ca" to "🔄", "Thống kê" to "📊")

    var tab by remember { mutableIntStateOf(0) }
    var showNotif by remember { mutableStateOf(false) }
    val unread = AppState.notifications.count { it.userId == user.id && !it.read }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (showNotif) "Thông báo" else tabs[tab].first) },
                navigationIcon = {
                    if (showNotif) TextButton(onClick = { showNotif = false }) { Text("← Quay lại", color = Color.White) }
                    else Text(if (isAdmin) "  👑" else "  👤")
                },
                actions = {
                    TextButton(onClick = { showNotif = true }) {
                        Text("🔔" + if (unread > 0) " $unread" else "", color = Color.White)
                    }
                    TextButton(onClick = { AppState.currentUser = null }) { Text("Thoát", color = Color.White) }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White
                )
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i && !showNotif,
                        onClick = { tab = i; showNotif = false },
                        icon = { Text(icon) },
                        label = { Text(label, fontSize = 10.sp, maxLines = 1) }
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
