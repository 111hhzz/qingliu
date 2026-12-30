package com.qingliu.serial

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.qingliu.serial.core.model.ThemeMode
import com.qingliu.serial.ui.DarkPalette
import com.qingliu.serial.ui.LightPalette
import com.qingliu.serial.ui.LocalPalette
import com.qingliu.serial.ui.screens.CommandEditScreen
import com.qingliu.serial.ui.screens.CommandsScreen
import com.qingliu.serial.ui.screens.ConnectScreen
import com.qingliu.serial.ui.screens.DeviceProfileScreen
import com.qingliu.serial.ui.screens.HomeScreen
import com.qingliu.serial.ui.screens.LogsScreen
import com.qingliu.serial.ui.screens.OnboardingScreen
import com.qingliu.serial.ui.screens.PrivacyScreen
import com.qingliu.serial.ui.screens.ProtocolToolsScreen
import com.qingliu.serial.ui.screens.ScanScreen
import com.qingliu.serial.ui.screens.SessionDetailScreen
import com.qingliu.serial.ui.screens.SettingsScreen
import com.qingliu.serial.ui.screens.TasksScreen
import com.qingliu.serial.ui.screens.TerminalScreen
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val controller = (application as SerialApplication).controller
        setContent {
            val settings by controller.settingsFlow.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val palette = if (dark) DarkPalette else LightPalette
            val colors = if (dark) {
                darkColorScheme(primary = palette.primary)
            } else {
                lightColorScheme(primary = palette.primary)
            }
            MiuixTheme(colors = colors) {
                CompositionLocalProvider(LocalPalette provides palette) {
                    val ctx = LocalContext.current
                    LaunchedEffect(controller.message) {
                        val m = controller.message
                        if (m != null) {
                            Toast.makeText(ctx, m.second, Toast.LENGTH_SHORT).show()
                            controller.clearMessage()
                        }
                    }
                    BackHandler(enabled = controller.backStack.size > 1) {
                        controller.back()
                    }
                    Box(
                        modifier = Modifier.fillMaxSize().background(palette.bg)
                            .statusBarsPadding().navigationBarsPadding().imePadding()
                    ) {
                        when (val screen = controller.backStack.lastOrNull() ?: Screen.Home) {
                            Screen.Onboarding -> OnboardingScreen(controller)
                            Screen.Home -> HomeScreen(controller)
                            Screen.Scan -> ScanScreen(controller)
                            is Screen.Connect -> ConnectScreen(controller, screen)
                            Screen.Terminal -> TerminalScreen(controller)
                            Screen.Commands -> CommandsScreen(controller)
                            is Screen.CommandEdit -> CommandEditScreen(controller, screen.commandId)
                            Screen.Tasks -> TasksScreen(controller)
                            Screen.ProtocolTools -> ProtocolToolsScreen(controller)
                            Screen.Logs -> LogsScreen(controller)
                            is Screen.SessionDetail -> SessionDetailScreen(controller, screen.sessionId)
                            is Screen.DeviceProfileScreen -> DeviceProfileScreen(controller, screen)
                            Screen.Settings -> SettingsScreen(controller)
                            Screen.Privacy -> PrivacyScreen(controller)
                        }
                    }
                }
            }
        }
    }
}
