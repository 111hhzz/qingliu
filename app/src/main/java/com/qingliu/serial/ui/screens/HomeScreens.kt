package com.qingliu.serial.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingliu.serial.AppController
import com.qingliu.serial.Screen
import com.qingliu.serial.core.model.DeviceProfile
import com.qingliu.serial.core.model.LinkType
import com.qingliu.serial.core.model.ScannedDevice
import com.qingliu.serial.core.model.Session
import com.qingliu.serial.core.transport.ConnectionState
import com.qingliu.serial.ui.Fmt
import com.qingliu.serial.ui.LocalPalette
import com.qingliu.serial.ui.MainTab
import com.qingliu.serial.ui.Permissions
import com.qingliu.serial.ui.QBottomBar
import com.qingliu.serial.ui.QButton
import com.qingliu.serial.ui.QButtonKind
import com.qingliu.serial.ui.QCard
import com.qingliu.serial.ui.QIcon
import com.qingliu.serial.ui.QIconButton
import com.qingliu.serial.ui.QInlineButton
import com.qingliu.serial.ui.QScreen
import com.qingliu.serial.ui.QSectionLabel
import com.qingliu.serial.ui.QSegmented
import com.qingliu.serial.ui.QTag
import com.qingliu.serial.ui.QText

private fun Modifier.dashedBorder(color: Color, radius: Dp, width: Dp = 1.dp, dash: Float = 9f, gap: Float = 7f): Modifier =
    drawBehind {
        val w = width.toPx()
        val r = radius.toPx() - w / 2f
        drawRoundRect(
            color = color,
            topLeft = Offset(w / 2f, w / 2f),
            size = Size(size.width - w, size.height - w),
            cornerRadius = CornerRadius(r.coerceAtLeast(0f), r.coerceAtLeast(0f)),
            style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap)))
        )
    }

@Composable
fun AppBottomBar(controller: AppController, active: MainTab) {
    QBottomBar(active = active, onSelect = { tab ->
        when (tab) {
            MainTab.HOME -> controller.switchTab(Screen.Home)
            MainTab.LOGS -> controller.switchTab(Screen.Logs)
            MainTab.TOOLS -> controller.switchTab(Screen.ProtocolTools)
            MainTab.SETTINGS -> controller.switchTab(Screen.Settings)
        }
    })
}

@Composable
fun OnboardingScreen(controller: AppController) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        controller.finishOnboarding()
    }
    var platform by remember { mutableStateOf(if (Build.VERSION.SDK_INT >= 31) 12 else 11) }
    val btGranted = Permissions.hasBluetooth(ctx)
    val notifPerm = Permissions.notification().firstOrNull()
    val notifGranted = notifPerm == null || Permissions.isGranted(ctx, notifPerm)
    val allGranted = btGranted && notifGranted

    Column(modifier = Modifier.fillMaxSize().background(p.bg)) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 22.dp)
        ) {
            OnboardingBrandmark()
            QText(
                "清流串口",
                size = 31.sp,
                weight = FontWeight.Bold,
                letterSpacing = (-0.9).sp,
                modifier = Modifier.padding(top = 16.dp)
            )
            QText(
                "水站现场的蓝牙串口操控台\n只连设备，不连互联网",
                size = 14.5.sp,
                color = p.sub,
                lineHeight = 22.5.sp,
                modifier = Modifier.padding(top = 6.dp)
            )

            QCard(modifier = Modifier.padding(top = 20.dp), padding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                PromiseRow("bluetooth", p.primary, p.primarySoft, "SPP 与 BLE UART", "NUS 默认，可自定义 UUID")
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line2))
                PromiseRow("hash", p.teal, p.tealSoft, "字节清晰可见", "文本 / HEX · 校验 · Modbus RTU")
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line2))
                PromiseRow("book", p.amber, p.amberSoft, "记录本地保留", "采样点 · 样本编号 · 操作人")
            }

            QCard(modifier = Modifier.padding(top = 12.dp)) {
                QText("开始前检查", size = 16.sp, weight = FontWeight.Bold)
                QSegmented(
                    options = listOf(12, 11),
                    selected = platform,
                    label = { if (it == 12) "Android 12 及以上" else "Android 11 及以下" },
                    onSelect = { platform = it },
                    compact = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                )
                Spacer(Modifier.height(6.dp))
                if (platform == 12) {
                    PermissionRow(
                        icon = "bluetooth",
                        color = p.primary,
                        soft = p.primarySoft,
                        title = "附近设备",
                        desc = "扫描并连接蓝牙串口",
                        state = if (btGranted) "已允许" else "待授权",
                        stateColor = if (btGranted) p.green else p.amber
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(p.line2))
                    PermissionRow(
                        icon = "info",
                        color = p.sub,
                        soft = p.surface3,
                        title = "通知（推荐）",
                        desc = "连接期间显示前台服务通知",
                        state = if (notifGranted) "已允许" else "待授权",
                        stateColor = if (notifGranted) p.green else p.faint
                    )
                } else {
                    PermissionRow(
                        icon = "map-pin",
                        color = p.primary,
                        soft = p.primarySoft,
                        title = "位置信息",
                        desc = "Android 11 及以下扫描蓝牙时需要",
                        state = if (btGranted) "已允许" else "待授权",
                        stateColor = if (btGranted) p.green else p.amber
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(p.line2))
                    PermissionRow(
                        icon = "info",
                        color = p.sub,
                        soft = p.surface3,
                        title = "通知（可选）",
                        desc = "连接期间显示保活通知，断线时及时提醒",
                        state = if (notifGranted) "已允许" else "待授权",
                        stateColor = if (notifGranted) p.green else p.faint
                    )
                }
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().background(p.card.copy(alpha = 0.97f))
        ) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(p.line2))
            Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 12.dp)) {
                QButton(
                    text = if (allGranted) "已就绪，进入设备页" else "同意授权",
                    icon = if (allGranted) "check" else "shield-check",
                    onClick = {
                        if (allGranted) {
                            controller.finishOnboarding()
                        } else {
                            launcher.launch(Permissions.all())
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    height = 52.dp,
                    size = 16.sp
                )
                QButton(
                    text = "先浏览",
                    onClick = { controller.finishOnboarding() },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    kind = QButtonKind.GHOST,
                    height = 38.dp,
                    size = 13.5.sp
                )
            }
        }
    }
}

@Composable
private fun OnboardingBrandmark() {
    Box(
        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(
            Brush.linearGradient(
                colors = listOf(Color(0xFF0B6BFF), Color(0xFF0A7CE8), Color(0xFF0A9B8A)),
                start = Offset.Zero,
                end = Offset(64f, 64f)
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(42.dp)) {
            val s = size.width / 48f
            val top = Path().apply {
                moveTo(8 * s, 20 * s)
                cubicTo(13.5f * s, 11 * s, 18.5f * s, 11 * s, 24 * s, 20 * s)
                cubicTo(29.5f * s, 29 * s, 34.5f * s, 29 * s, 40 * s, 20 * s)
            }
            drawPath(
                top,
                Color.White.copy(alpha = 0.48f),
                style = Stroke(width = 2.2f * s, cap = StrokeCap.Round)
            )
            val main = Path().apply {
                moveTo(8 * s, 29 * s)
                cubicTo(13.5f * s, 20 * s, 18.5f * s, 20 * s, 24 * s, 29 * s)
                cubicTo(29.5f * s, 38 * s, 34.5f * s, 38 * s, 40 * s, 29 * s)
            }
            drawPath(
                main,
                Color.White,
                style = Stroke(width = 3.2f * s, cap = StrokeCap.Round)
            )
            listOf(8f, 24f, 40f).forEach { x ->
                drawCircle(Color.White, radius = 3f * s, center = Offset(x * s, 29f * s))
            }
        }
    }
}

@Composable
private fun PromiseRow(icon: String, color: Color, soft: Color, title: String, desc: String) {
    val p = LocalPalette.current
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(soft),
            contentAlignment = Alignment.Center
        ) {
            QIcon(icon, 18.dp, color)
        }
        Column(modifier = Modifier.padding(start = 11.dp)) {
            QText(title, size = 14.sp, weight = FontWeight.SemiBold)
            QText(desc, size = 12.sp, color = p.sub, modifier = Modifier.padding(top = 1.dp))
        }
    }
}

@Composable
private fun PermissionRow(
    icon: String,
    color: Color,
    soft: Color,
    title: String,
    desc: String,
    state: String,
    stateColor: Color
) {
    val p = LocalPalette.current
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(soft),
            contentAlignment = Alignment.Center
        ) {
            QIcon(icon, 18.dp, color)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
            QText(title, size = 13.5.sp, weight = FontWeight.SemiBold)
            QText(desc, size = 11.5.sp, color = p.sub, modifier = Modifier.padding(top = 2.dp))
        }
        QText(state, size = 11.5.sp, color = stateColor, weight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun HomeScreen(controller: AppController) {
    val p = LocalPalette.current
    val devices by controller.repo.devices.collectAsState()
    val commands by controller.repo.commands.collectAsState()
    val sessions by controller.repo.sessions.collectAsState()
    val state by controller.connection.state.collectAsState()
    val favorites by controller.settingsStore.favorites.collectAsState()
    val tick = controller.clockTick
    val sortedDevices = devices.sortedWith(compareByDescending<DeviceProfile> { it.mac.uppercase() in favorites })
    val lastTarget: DeviceProfile? = controller.lastProfile?.let { lp ->
        devices.firstOrNull { it.mac.equals(lp.mac, ignoreCase = true) && it.linkType == lp.linkType } ?: lp
    } ?: devices.firstOrNull()
    val openLastDevice: () -> Unit = {
        if (lastTarget == null) {
            controller.toast("还没有上次设备，请先扫描或添加设备")
        } else {
            controller.navigate(
                Screen.Connect(
                    deviceId = lastTarget.id,
                    mac = lastTarget.mac,
                    name = lastTarget.name,
                    linkType = lastTarget.linkType
                )
            )
        }
    }

    QScreen(
        title = "设备",
        main = true,
        actions = {
            QIconButton(
                icon = "scan",
                onClick = { controller.navigate(Screen.Scan) },
                tint = p.primary,
                bg = p.primarySoft,
                description = "扫描附近设备"
            )
        },
        bottomBar = { AppBottomBar(controller, MainTab.HOME) }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 26.dp)
        ) {
            when (val st = state) {
                is ConnectionState.Connected -> {
                    val cur = sessions.firstOrNull { it.isRunning }
                    ConnectedCard(controller, st.profile, cur, tick)
                }
                is ConnectionState.Connecting -> StatusCard("正在连接 " + st.profile.name + "…")
                is ConnectionState.Reconnecting -> StatusCard("正在重连 " + st.profile.name + "（" + st.attempt + "/" + st.maxAttempts + "）…")
                is ConnectionState.Failed -> DisconnectedCard(controller, st.message, openLastDevice)
                is ConnectionState.Disconnected -> DisconnectedCard(controller, null, openLastDevice)
            }

            QSectionLabel("快捷操作")
            val highRiskCount = commands.count { it.isHighRisk || it.isEstop }
            val cmdSub = commands.size.toString() + " 条" + if (highRiskCount > 0) " · " + highRiskCount + " 条高风险" else ""
            QuickTile(
                title = "快捷命令",
                sub = cmdSub,
                icon = "zap",
                color = p.primary,
                soft = p.primarySoft,
                wide = true,
                modifier = Modifier.fillMaxWidth(),
                onClick = { controller.navigate(Screen.Commands) }
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickTile(
                    title = "自动任务",
                    sub = "定时 / 顺序发送",
                    icon = "repeat",
                    color = p.violet,
                    soft = p.violetSoft,
                    modifier = Modifier.weight(1f),
                    onClick = { controller.navigate(Screen.Tasks) }
                )
                QuickTile(
                    title = "协议工具",
                    sub = "校验 · Modbus",
                    icon = "cpu",
                    color = p.amber,
                    soft = p.amberSoft,
                    modifier = Modifier.weight(1f),
                    onClick = { controller.navigate(Screen.ProtocolTools) }
                )
            }

            QSectionLabel("我的设备")
            if (devices.isEmpty()) {
                QCard(radius = 12.dp, padding = PaddingValues(horizontal = 16.dp, vertical = 15.dp)) {
                    QText("尚无设备", size = 14.5.sp, weight = FontWeight.SemiBold)
                    QText("扫描附近设备，或手动添加蓝牙设备档案。", size = 12.sp, color = p.sub, modifier = Modifier.padding(top = 3.dp))
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(p.card).border(1.dp, p.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp)
                ) {
                    sortedDevices.forEachIndexed { index, d ->
                        if (index > 0) Box(Modifier.fillMaxWidth().padding(start = 52.dp).height(1.dp).background(p.line2))
                        val connected = state is ConnectionState.Connected &&
                            (state as ConnectionState.Connected).profile.mac.equals(d.mac, ignoreCase = true) &&
                            (state as ConnectionState.Connected).profile.linkType == d.linkType
                        DeviceRow(
                            device = d,
                            connected = connected,
                            favorite = d.mac.uppercase() in favorites,
                            onOpen = { controller.navigate(Screen.DeviceProfileScreen(deviceId = d.id)) },
                            onConnect = {
                                controller.navigate(
                                    Screen.Connect(
                                        deviceId = d.id,
                                        mac = d.mac,
                                        name = d.name,
                                        linkType = d.linkType
                                    )
                                )
                            },
                            onEnter = { controller.navigate(Screen.Terminal) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            ScanAddCard { controller.navigate(Screen.Scan) }
        }
    }
}

@Composable
private fun ConnectedCard(controller: AppController, profile: DeviceProfile, session: Session?, tick: Long) {
    val elapsed = if (controller.connectedAt > 0) (tick - controller.connectedAt).coerceAtLeast(0) else 0L
    val errorCount = controller.displayFrames.count { it.error }
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(
            Brush.linearGradient(
                colors = listOf(Color(0xFF0B1930), Color(0xFF0F2C4B), Color(0xFF0D4052)),
                start = Offset.Zero,
                end = Offset(900f, 900f)
            )
        )
    ) {
        Canvas(
            modifier = Modifier.align(Alignment.TopEnd).size(210.dp)
                .offset(x = 18.dp, y = (-24).dp).alpha(0.55f)
        ) {
            val s = size.width / 210f
            drawCircle(Color(0x2478C8FF), radius = 80f * s, center = Offset(155f * s, 45f * s), style = Stroke(width = 1f * s))
            drawCircle(
                Color(0x3378C8FF),
                radius = 56f * s,
                center = Offset(155f * s, 45f * s),
                style = Stroke(width = 1f * s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * s, 5f * s)))
            )
            drawCircle(Color(0x3D6EEBD2), radius = 32f * s, center = Offset(155f * s, 45f * s), style = Stroke(width = 1f * s))
            val wave = Path().apply {
                moveTo(84f * s, 56f * s)
                lineTo(109f * s, 56f * s)
                lineTo(121f * s, 37f * s)
                lineTo(136f * s, 68f * s)
                lineTo(146f * s, 56f * s)
                lineTo(164f * s, 56f * s)
            }
            drawPath(wave, Color(0x8C82F0DC), style = Stroke(width = 1.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(Color(0xFF8CF0DE), radius = 2.4f * s, center = Offset(84f * s, 56f * s))
            drawCircle(Color(0xFF8CF0DE), radius = 2.4f * s, center = Offset(164f * s, 56f * s))
        }
        Canvas(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(62.dp).alpha(0.5f)
        ) {
            val sx = size.width / 390f
            val sy = size.height / 62f
            val w1 = Path().apply {
                moveTo(0f, 38f * sy)
                cubicTo(60f * sx, 10f * sy, 110f * sx, 58f * sy, 180f * sx, 34f * sy)
                cubicTo(250f * sx, 10f * sy, 300f * sx, 8f * sy, 390f * sx, 30f * sy)
            }
            drawPath(w1, Color(0x575ADCC8), style = Stroke(width = 1.5f * sx))
            val w2 = Path().apply {
                moveTo(0f, 48f * sy)
                cubicTo(70f * sx, 24f * sy, 130f * sx, 64f * sy, 210f * sx, 42f * sy)
                cubicTo(290f * sx, 20f * sy, 320f * sx, 20f * sy, 390f * sx, 40f * sy)
            }
            drawPath(w2, Color(0x405AAAFF), style = Stroke(width = 1.2f * sx))
        }
        Column(modifier = Modifier.fillMaxWidth().padding(start = 17.dp, end = 17.dp, top = 17.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.height(22.dp).clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF1ED3A6).copy(alpha = 0.18f)).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF47E6C2)))
                    QText("已连接", size = 10.5.sp, color = Color(0xFF8FF2DF), weight = FontWeight.SemiBold, modifier = Modifier.padding(start = 5.dp), maxLines = 1)
                }
            }
            QText(
                profile.name,
                size = 21.sp,
                color = Color.White,
                weight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                modifier = Modifier.padding(top = 12.dp),
                maxLines = 1
            )
            Row(modifier = Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                QText(profile.linkType.label + " · ", size = 11.5.sp, color = Color.White.copy(alpha = 0.64f), maxLines = 1)
                QText(profile.mac, size = 11.5.sp, color = Color.White.copy(alpha = 0.82f), mono = true, maxLines = 1)
            }
            Spacer(Modifier.height(15.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.12f)))
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 13.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCell("本次会话", Fmt.duration(elapsed), Modifier.weight(1.15f))
                StatCell("RX / TX 帧数", (session?.rxCount ?: 0).toString() + " / " + (session?.txCount ?: 0), Modifier.weight(1f))
                StatCell("协议 / CRC", errorCount.toString() + " 异常", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 15.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CardAction("进入终端", icon = "terminal", primaryStyle = true, modifier = Modifier.weight(1f)) { controller.navigate(Screen.Terminal) }
                CardAction("断开", icon = null, primaryStyle = false, modifier = Modifier.width(84.dp)) { controller.disconnect() }
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        QText(value, size = 14.5.sp, color = Color.White, weight = FontWeight.Bold, mono = true, maxLines = 1)
        QText(label, size = 10.5.sp, color = Color.White.copy(alpha = 0.56f), modifier = Modifier.padding(top = 2.dp), maxLines = 1)
    }
}

@Composable
private fun CardAction(
    text: String,
    icon: String?,
    primaryStyle: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    var m = modifier.height(42.dp).clip(shape)
        .background(if (primaryStyle) Color.White else Color.White.copy(alpha = 0.1f))
    if (!primaryStyle) m = m.border(1.dp, Color.White.copy(alpha = 0.2f), shape)
    Row(
        modifier = m.clickable { onClick() }.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        val fg = if (primaryStyle) Color(0xFF0C2747) else Color.White
        if (icon != null) {
            QIcon(icon, 18.dp, fg)
            Spacer(Modifier.width(7.dp))
        }
        QText(text, size = 14.sp, weight = FontWeight.SemiBold, color = fg, maxLines = 1)
    }
}

@Composable
private fun StatusCard(text: String) {
    val p = LocalPalette.current
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card)
            .border(1.dp, p.border, RoundedCornerShape(18.dp))
            .padding(horizontal = 18.dp, vertical = 22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            QIcon("bluetooth", 22.dp, p.primary)
            QText(text, size = 14.5.sp, weight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

@Composable
private fun DisconnectedCard(controller: AppController, error: String?, onLastDevice: () -> Unit) {
    val p = LocalPalette.current
    Column(
        modifier = Modifier.fillMaxWidth().background(p.card, RoundedCornerShape(18.dp))
            .dashedBorder(color = if (p.dark) p.border else Color(0xFFCFD8E2), radius = 18.dp)
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 18.dp)
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(11.dp)).background(p.primarySoft),
            contentAlignment = Alignment.Center
        ) {
            QIcon("bluetooth-off", 24.dp, p.primary)
        }
        QText(
            "尚未连接设备",
            size = 17.sp,
            weight = FontWeight.Bold,
            letterSpacing = (-0.17).sp,
            modifier = Modifier.padding(top = 11.dp)
        )
        if (!error.isNullOrBlank()) {
            QText(
                error,
                size = 12.5.sp,
                color = p.danger,
                lineHeight = 19.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QButton(
                text = "扫描附近设备",
                icon = "scan",
                onClick = { controller.navigate(Screen.Scan) },
                modifier = Modifier.weight(1f),
                height = 42.dp,
                size = 14.sp
            )
            QButton(
                text = "上次设备",
                icon = "refresh",
                onClick = onLastDevice,
                modifier = Modifier.weight(1f),
                height = 42.dp,
                size = 14.sp,
                kind = QButtonKind.SECONDARY
            )
        }
    }
}

@Composable
private fun QuickTile(
    title: String,
    sub: String,
    icon: String,
    color: Color,
    soft: Color,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(12.dp)
    val base = modifier.clip(shape).background(p.card).border(1.dp, p.border, shape).clickable { onClick() }
    if (wide) {
        Row(
            modifier = base.padding(start = 14.dp, end = 14.dp, top = 13.dp, bottom = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(soft),
                contentAlignment = Alignment.Center
            ) {
                QIcon(icon, 18.dp, color)
            }
            Column(modifier = Modifier.padding(start = 12.dp)) {
                QText(title, size = 15.sp, weight = FontWeight.SemiBold, maxLines = 1)
                QText(sub, size = 10.8.sp, color = p.faint, modifier = Modifier.padding(top = 1.dp), maxLines = 1)
            }
        }
    } else {
        Column(modifier = base.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 11.dp)) {
            Box(
                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(soft),
                contentAlignment = Alignment.Center
            ) {
                QIcon(icon, 18.dp, color)
            }
            QText(title, size = 13.5.sp, weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 7.dp), maxLines = 1)
            QText(sub, size = 10.8.sp, color = p.faint, modifier = Modifier.padding(top = 1.dp), maxLines = 1)
        }
    }
}

@Composable
private fun DeviceRow(
    device: DeviceProfile,
    connected: Boolean,
    favorite: Boolean,
    onOpen: () -> Unit,
    onConnect: () -> Unit,
    onEnter: () -> Unit
) {
    val p = LocalPalette.current
    val isBle = device.linkType == LinkType.BLE
    Row(
        modifier = Modifier.fillMaxWidth().height(64.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
                .background(if (isBle) p.tealSoft else p.primarySoft),
            contentAlignment = Alignment.Center
        ) {
            QIcon(if (isBle) "ble" else "bluetooth", 22.dp, if (isBle) p.teal else p.primary)
        }
        Column(
            modifier = Modifier.weight(1f).clickable { onOpen() }.padding(horizontal = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                QText(device.name, size = 14.5.sp, weight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                if (favorite) {
                    QIcon("star-filled", 13.dp, p.amber, modifier = Modifier.padding(start = 4.dp))
                }
                if (connected) {
                    QTag("在线", p.green, p.greenSoft, modifier = Modifier.padding(start = 6.dp))
                }
                QTag(
                    device.linkType.label,
                    if (isBle) p.teal else p.primary,
                    if (isBle) p.tealSoft else p.primarySoft,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
            Row(
                modifier = Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QText(device.mac, size = 11.5.sp, color = p.sub, mono = true, maxLines = 1)
                if (device.lastConnectedAt > 0) {
                    MetaDot()
                    QText(Fmt.relative(device.lastConnectedAt), size = 11.5.sp, color = p.sub, maxLines = 1, modifier = Modifier.weight(1f))
                }
            }
        }
        Row(
            modifier = Modifier.height(32.dp).clip(RoundedCornerShape(10.dp)).background(p.primarySoft)
                .clickable { if (connected) onEnter() else onConnect() }
                .padding(start = 11.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QText(if (connected) "进入" else "连接", size = 12.5.sp, color = p.primary, weight = FontWeight.Bold, maxLines = 1)
            QIcon("chevron-right", 14.dp, p.primary, modifier = Modifier.padding(start = 4.dp))
        }
    }
}

@Composable
private fun MetaDot() {
    val p = LocalPalette.current
    Box(
        modifier = Modifier.padding(horizontal = 6.dp).size(2.dp).clip(CircleShape).background(if (p.dark) p.faint else Color(0xFFA9B4C1))
    )
}

@Composable
private fun ScanAddCard(onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().height(44.dp).background(p.card.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .dashedBorder(color = if (p.dark) p.faint else Color(0xFFC9D3DF), radius = 12.dp)
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        QIcon("scan", 18.dp, p.primary)
        Spacer(Modifier.width(7.dp))
        QText("扫描设备", size = 14.sp, color = p.primary, weight = FontWeight.SemiBold, maxLines = 1)
    }
}
