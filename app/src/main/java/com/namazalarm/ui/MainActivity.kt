package com.namazalarm.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.namazalarm.ui.alarms.AddEditAlarmScreen
import com.namazalarm.ui.alarms.AlarmsScreen
import com.namazalarm.ui.home.HomeScreen
import com.namazalarm.ui.prayer.PrayerScreen
import com.namazalarm.ui.settings.SettingsScreen
import com.namazalarm.ui.sound.SoundLibraryScreen
import com.namazalarm.ui.theme.NamazAlarmTheme

object Routes {
    const val HOME = "home"
    const val ALARMS = "alarms"
    const val PRAYER = "prayer"
    const val SETTINGS = "settings"
    const val ADD_ALARM = "add_alarm"
    const val EDIT_ALARM = "edit_alarm/{id}"
    const val SOUNDS = "sounds"
    fun editAlarm(id: Long) = "edit_alarm/$id"
}

class MainActivity : ComponentActivity() {

    private val notifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            val vm: MainViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            NamazAlarmTheme(theme = settings.theme) {
                AppNav(vm)
            }
        }
    }
}

@Composable
fun AppNav(vm: MainViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: Routes.HOME
    val showBottomBar = route in listOf(Routes.HOME, Routes.ALARMS, Routes.PRAYER, Routes.SETTINGS)

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    listOf(
                        Routes.HOME to "Home" to Icons.Filled.Home,
                        Routes.ALARMS to "Alarms" to Icons.Filled.AccessTime,
                        Routes.PRAYER to "Prayer" to Icons.Filled.List,
                        Routes.SETTINGS to "Settings" to Icons.Filled.Settings
                    ).forEach { (pair, icon) ->
                        val (r, label) = pair
                        NavigationBarItem(
                            selected = route == r,
                            onClick = { nav.navigate(r) { popUpTo(Routes.HOME); launchSingleTop = true } },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.padding(padding)) {
            composable(Routes.HOME) { HomeScreen(vm, nav) }
            composable(Routes.ALARMS) { AlarmsScreen(vm, nav) }
            composable(Routes.PRAYER) { PrayerScreen(vm) }
            composable(Routes.SETTINGS) { SettingsScreen(vm) }
            composable(Routes.ADD_ALARM) { AddEditAlarmScreen(vm, nav, null) }
            composable(
                Routes.EDIT_ALARM,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { back ->
                AddEditAlarmScreen(vm, nav, back.arguments?.getLong("id"))
            }
            composable(Routes.SOUNDS) { SoundLibraryScreen(vm, nav) }
        }
    }
}
