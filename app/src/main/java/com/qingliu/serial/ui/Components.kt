package com.qingliu.serial.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text

@Composable
fun QText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 14.sp,
    color: Color = LocalPalette.current.text,
    weight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    mono: Boolean = false,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = TextUnit.Unspecified
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size,
        fontWeight = weight,
        fontFamily = if (mono) FontFamily.Monospace else null,
        maxLines = maxLines,
        textAlign = textAlign,
        lineHeight = lineHeight,
        letterSpacing = letterSpacing,
        overflow = if (maxLines != Int.MAX_VALUE) TextOverflow.Ellipsis else TextOverflow.Clip
    )
}

enum class MainTab(val label: String, val icon: String) {
    HOME("设备", "bluetooth"),
    LOGS("记录", "history"),
    TOOLS("工具", "sliders"),
    SETTINGS("设置", "settings")
}

/** 主页面头部：大标题 + 蓝色短条 + 1px 分隔线（对应原型 .page-head）。 */
@Composable
private fun QPageHead(title: String, actions: @Composable RowScope.() -> Unit) {
    val p = LocalPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 15.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            QText(
                text = title,
                size = 30.sp,
                weight = FontWeight.Bold,
                maxLines = 1,
                letterSpacing = (-0.9).sp,
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = actions
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(p.border)) {
            Box(
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp)
                    .size(width = 22.dp, height = 2.dp).clip(RoundedCornerShape(1.dp)).background(p.primary)
            )
        }
        Spacer(Modifier.height(18.dp))
    }
}

/** 子页面顶栏：返回图标 + 居中标题 + 右侧操作（对应原型 .topbar）。 */
@Composable
private fun QTopBar(
    title: String,
    subtitle: String?,
    subtitleContent: (@Composable () -> Unit)?,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit
) {
    val p = LocalPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(start = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.width(52.dp), contentAlignment = Alignment.CenterStart) {
                if (onBack != null) {
                    QIconButton(
                        icon = "chevron-left",
                        onClick = onBack,
                        size = 36.dp,
                        iconSize = 22.dp,
                        tint = p.text,
                        bg = Color.Transparent,
                        borderColor = null,
                        description = "返回"
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                QText(
                    text = title,
                    size = 17.sp,
                    weight = FontWeight.Bold,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    letterSpacing = (-0.17).sp
                )
                if (subtitleContent != null) {
                    Box(modifier = Modifier.padding(top = 1.dp)) { subtitleContent() }
                } else if (!subtitle.isNullOrBlank()) {
                    QText(
                        text = subtitle,
                        size = 11.sp,
                        color = p.sub,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 1.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.widthIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                content = actions
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(p.border.copy(alpha = 0.75f)))
    }
}

@Composable
fun QScreen(
    title: String,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    main: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPalette.current
    Column(modifier = Modifier.fillMaxSize().background(p.bg)) {
        if (main) QPageHead(title = title, actions = actions)
        else QTopBar(title = title, subtitle = subtitle, subtitleContent = subtitleContent, onBack = onBack, actions = actions)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxSize(), content = content)
        }
        if (bottomBar != null) bottomBar()
    }
}

@Composable
fun QIconButton(
    icon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 20.dp,
    tint: Color = LocalPalette.current.text,
    bg: Color = LocalPalette.current.card,
    borderColor: Color? = null,
    description: String? = null
) {
    val shape = RoundedCornerShape(11.dp)
    var m = modifier.size(size).clip(shape).background(bg)
    if (borderColor != null) m = m.border(1.dp, borderColor, shape)
    Box(modifier = m.clickable { onClick() }, contentAlignment = Alignment.Center) {
        QIcon(name = icon, size = iconSize, color = tint, description = description)
    }
}

@Composable
fun QBottomBar(active: MainTab, onSelect: (MainTab) -> Unit) {
    val p = LocalPalette.current
    Column(modifier = Modifier.fillMaxWidth().background(p.card.copy(alpha = 0.97f))) {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(p.line2))
        Row(
            modifier = Modifier.fillMaxWidth().height(67.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val on = tab == active
                Column(
                    modifier = Modifier.weight(1f).clickable { onSelect(tab) }.padding(top = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(width = 46.dp, height = 28.dp).clip(RoundedCornerShape(9.dp))
                            .background(if (on) p.primarySoft else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        QIcon(name = tab.icon, size = 22.dp, color = if (on) p.primary else p.faint, description = tab.label)
                    }
                    Spacer(Modifier.height(2.dp))
                    QText(
                        text = tab.label,
                        size = 10.5.sp,
                        color = if (on) p.primary else p.faint,
                        weight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun QCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = LocalPalette.current.card,
    padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
    radius: Dp = 16.dp,
    borderColor: Color = LocalPalette.current.border,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(radius)
    var m = modifier.fillMaxWidth().clip(shape).background(color).border(1.dp, borderColor, shape)
    if (onClick != null) m = m.clickable { onClick() }
    Column(modifier = m.padding(padding), content = content)
}

enum class QButtonKind { PRIMARY, SECONDARY, DANGER, DANGER_SOFT, GHOST, DARK }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: QButtonKind = QButtonKind.PRIMARY,
    enabled: Boolean = true,
    height: Dp = 46.dp,
    size: TextUnit = 14.5.sp,
    mono: Boolean = false,
    icon: String? = null,
    iconSize: Dp = 18.dp
) {
    val p = LocalPalette.current
    val bg = when (kind) {
        QButtonKind.PRIMARY -> if (enabled) p.primary else p.primary.copy(alpha = 0.35f)
        QButtonKind.SECONDARY -> if (p.dark) p.cardAlt else p.card
        QButtonKind.DANGER -> if (enabled) p.danger else p.danger.copy(alpha = 0.35f)
        QButtonKind.DANGER_SOFT -> p.dangerSoft
        QButtonKind.GHOST -> Color.Transparent
        QButtonKind.DARK -> if (p.dark) p.cardAlt else Color(0xFF0E1726)
    }
    val fg = when (kind) {
        QButtonKind.PRIMARY, QButtonKind.DANGER, QButtonKind.DARK -> Color.White
        QButtonKind.DANGER_SOFT -> p.danger
        QButtonKind.GHOST -> p.primary
        QButtonKind.SECONDARY -> p.text
    }
    val shape = RoundedCornerShape(12.dp)
    var m = modifier.height(height).clip(shape).background(bg)
    if (kind == QButtonKind.SECONDARY) m = m.border(1.dp, p.border, shape)
    if (enabled) m = m.clickable { onClick() }
    Row(modifier = m.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (icon != null) {
            QIcon(name = icon, size = iconSize, color = if (enabled) fg else fg.copy(alpha = 0.5f))
            Spacer(Modifier.width(7.dp))
        }
        BasicText(
            text = text,
            modifier = Modifier.weight(1f, fill = false),
            style = TextStyle(
                color = if (enabled) fg else fg.copy(alpha = 0.5f),
                fontSize = size,
                fontWeight = FontWeight.SemiBold,
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
                textAlign = TextAlign.Center
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(
                minFontSize = if (size.value > 9f) 9.sp else size,
                maxFontSize = size,
                stepSize = 0.5.sp
            )
        )
    }
}

@Composable
fun QRow(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    trailingTextColor: Color = LocalPalette.current.sub,
    onClick: (() -> Unit)? = null,
    titleColor: Color = LocalPalette.current.text,
    trailing: (@Composable () -> Unit)? = null
) {
    val p = LocalPalette.current
    var m = modifier.fillMaxWidth()
    if (onClick != null) m = m.clickable { onClick() }
    Row(modifier = m.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            QText(title, size = 14.5.sp, color = titleColor, weight = FontWeight.SemiBold)
            if (!subtitle.isNullOrBlank()) {
                QText(subtitle, size = 12.sp, color = p.sub, modifier = Modifier.padding(top = 2.dp), lineHeight = 17.sp)
            }
        }
        if (trailingText != null) {
            if (trailingText == "›") {
                QIcon(
                    name = "chevron-right",
                    size = 18.dp,
                    color = if (p.dark) p.faint else Color(0xFFB3BECB),
                    modifier = Modifier.padding(start = 8.dp)
                )
            } else {
                QText(trailingText, size = 13.sp, color = trailingTextColor, modifier = Modifier.padding(start = 8.dp), maxLines = 1)
            }
        }
        if (trailing != null) {
            Box(modifier = Modifier.padding(start = 8.dp)) { trailing() }
        }
    }
}

@Composable
fun QSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
}

@Composable
fun QSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    QRow(
        title = title,
        subtitle = subtitle,
        trailing = { QSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled) }
    )
}

@Composable
fun QTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    mono: Boolean = false,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    minHeight: Dp = 46.dp,
    enabled: Boolean = true
) {
    val p = LocalPalette.current
    Box(
        modifier = modifier.fillMaxWidth().defaultMinSize(minHeight = minHeight).clip(RoundedCornerShape(10.dp))
            .background(p.cardAlt).border(1.dp, p.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty() && placeholder.isNotEmpty()) {
            QText(placeholder, size = if (mono) 13.5.sp else 14.sp, color = p.faint, maxLines = if (singleLine) 1 else 4)
        }
        BasicTextField(
            value = value,
            onValueChange = { if (enabled) onValueChange(it) },
            enabled = enabled,
            singleLine = singleLine,
            textStyle = TextStyle(
                color = if (enabled) p.text else p.faint,
                fontSize = if (mono) 14.sp else 15.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = if (mono) FontFamily.Monospace else null
            ),
            cursorBrush = SolidColor(p.primary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun QInlineNumber(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 64.dp,
    enabled: Boolean = true
) {
    val p = LocalPalette.current
    Column(modifier = modifier.width(width), horizontalAlignment = Alignment.End) {
        BasicTextField(
            value = value,
            onValueChange = { if (enabled) onValueChange(it.filter { ch -> ch.isDigit() }) },
            enabled = enabled,
            singleLine = true,
            textStyle = TextStyle(
                color = if (enabled) p.text else p.faint,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.End
            ),
            cursorBrush = SolidColor(p.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier.padding(top = 2.dp).fillMaxWidth().height(1.dp)
                .background(if (enabled) p.border else p.line2)
        )
    }
}

@Composable
fun <T> QSegmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    icon: ((T) -> String?)? = null
) {
    val p = LocalPalette.current
    Row(
        modifier = modifier.clip(RoundedCornerShape(12.dp))
            .background(if (p.dark) p.surface3 else Color(0xFFE8EDF2)).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { opt ->
            val active = opt == selected
            Box(
                modifier = Modifier.weight(1f).height(if (compact) 29.dp else 34.dp).clip(RoundedCornerShape(9.dp))
                    .background(if (active) p.card else Color.Transparent)
                    .clickable { onSelect(opt) },
                contentAlignment = Alignment.Center
            ) {
                val ic = icon?.invoke(opt)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    if (ic != null) {
                        QIcon(name = ic, size = 15.dp, color = if (active) p.text else p.sub)
                        Spacer(Modifier.width(5.dp))
                    }
                    QText(
                        text = label(opt),
                        size = if (compact) 12.sp else 13.sp,
                        weight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) p.text else p.sub,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun QTag(text: String, color: Color, bg: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        QText(text, size = 10.5.sp, color = color, weight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun QSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val p = LocalPalette.current
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, top = 14.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(width = 9.dp, height = 2.dp).clip(RoundedCornerShape(1.dp)).background(p.faint)
        )
        QText(
            text = text,
            size = 11.5.sp,
            color = p.faint,
            weight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            modifier = Modifier.padding(start = 7.dp).weight(1f)
        )
        if (trailing != null) trailing()
    }
}

@Composable
fun QDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmText: String? = "确定",
    onConfirm: (() -> Unit)? = null,
    dismissText: String = "取消",
    danger: Boolean = false,
    confirmEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.card).padding(20.dp)
        ) {
            QText(title, size = 18.sp, weight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            content()
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QButton(
                    text = dismissText,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    kind = QButtonKind.SECONDARY
                )
                if (onConfirm != null && confirmText != null) {
                    QButton(
                        text = confirmText,
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                        kind = if (danger) QButtonKind.DANGER else QButtonKind.PRIMARY,
                        enabled = confirmEnabled
                    )
                }
            }
        }
    }
}

@Composable
fun QHoldButton(
    text: String,
    durationMs: Long = 1500L,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    kind: QButtonKind = QButtonKind.DANGER,
    onConfirm: () -> Unit
) {
    val p = LocalPalette.current
    var progress by remember { mutableStateOf(0f) }
    val haptic = LocalHapticFeedback.current
    val bg = if (kind == QButtonKind.DANGER) p.danger else p.primary
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Box(
        modifier = modifier.height(50.dp).clip(RoundedCornerShape(12.dp)).background(bg)
            .pointerInput(enabled, durationMs) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        val startedAt = System.currentTimeMillis()
                        val anim = scope.launch {
                            while (true) {
                                withFrameNanos { }
                                progress = ((System.currentTimeMillis() - startedAt).toFloat() / durationMs).coerceIn(0f, 1f)
                                if (progress >= 1f) break
                            }
                        }
                        val held = withTimeoutOrNull(durationMs) {
                            tryAwaitRelease()
                            true
                        }
                        anim.cancel()
                        if (held == null) {
                            progress = 1f
                            try {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } catch (_: Exception) {
                            }
                            onConfirm()
                        }
                        progress = 0f
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.matchParentSize().clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.26f * progress))
        )
        QText(
            text = text,
            size = 14.5.sp,
            weight = FontWeight.SemiBold,
            color = if (enabled) Color.White else Color.White.copy(alpha = 0.6f),
            maxLines = 1
        )
    }
}

@Composable
fun QInlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalPalette.current.primary,
    size: TextUnit = 14.sp
) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(8.dp)).clickable { onClick() }.padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        QText(text, size = size, color = color, weight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun QGroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(p.card).border(1.dp, p.border, RoundedCornerShape(12.dp)),
        content = content
    )
}

@Composable
fun QSettingDivider(inset: Dp = 60.dp) {
    val p = LocalPalette.current
    Box(modifier = Modifier.fillMaxWidth().padding(start = inset).height(1.dp).background(p.line2))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QSettingRow(
    icon: String,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String? = null,
    titleColor: Color = LocalPalette.current.text,
    trailingText: String? = null,
    trailingColor: Color = LocalPalette.current.sub,
    trailingIcon: String? = null,
    trailingIconTint: Color = trailingColor,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val p = LocalPalette.current
    var m = Modifier.fillMaxWidth().defaultMinSize(minHeight = 54.dp)
    if (onClick != null) m = m.clickable { onClick() }
    Row(
        modifier = m.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            QIcon(name = icon, size = 19.dp, color = iconTint)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
            QText(title, size = 14.5.sp, color = titleColor, weight = FontWeight.SemiBold, maxLines = 2, lineHeight = 20.sp)
            if (!subtitle.isNullOrBlank()) {
                QText(subtitle, size = 12.sp, color = p.sub, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (trailingText != null) {
            BasicText(
                text = trailingText,
                modifier = Modifier.padding(start = 8.dp).widthIn(max = 116.dp),
                style = TextStyle(
                    color = trailingColor,
                    fontSize = 13.sp,
                    textAlign = TextAlign.End
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 13.sp, stepSize = 0.5.sp)
            )
        }
        if (trailingIcon != null) {
            QIcon(name = trailingIcon, size = 12.dp, color = trailingIconTint, modifier = Modifier.padding(start = 4.dp))
        }
        if (trailing != null) {
            Box(modifier = Modifier.padding(start = 8.dp)) { trailing() }
        }
        if (showChevron) {
            QIcon(
                name = "chevron-right",
                size = 18.dp,
                color = if (p.dark) p.faint else Color(0xFFB3BECB),
                modifier = Modifier.padding(start = if (trailingText != null || trailing != null) 4.dp else 8.dp)
            )
        }
    }
}

@Composable
fun QChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: String? = null,
    small: Boolean = false,
    alignStart: Boolean = false
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(10.dp)
    val bg = if (selected) (if (p.dark) p.primary else p.text) else p.card
    val fg = if (selected) Color.White else p.sub
    var m = modifier.height(if (small) 29.dp else 32.dp).clip(shape).background(bg)
    if (!selected) m = m.border(1.dp, p.border, shape)
    Row(
        modifier = m.clickable { onClick() }.padding(horizontal = if (small) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (alignStart) Arrangement.Start else Arrangement.Center
    ) {
        if (icon != null) {
            QIcon(name = icon, size = if (small) 14.dp else 15.dp, color = fg)
            Spacer(Modifier.width(5.dp))
        }
        QText(text, size = if (small) 11.5.sp else 12.5.sp, color = fg, weight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun QSheet(
    title: String,
    desc: String? = null,
    onDismiss: () -> Unit,
    leadingIcon: String? = null,
    leadingTint: Color = LocalPalette.current.danger,
    leadingBg: Color = LocalPalette.current.dangerSoft,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPalette.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.46f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(if (p.dark) p.card else Color(0xFFF5F7F9))
                    .navigationBarsPadding().imePadding()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 18.dp)
            ) {
                Box(
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp, bottom = 11.dp)
                        .size(width = 34.dp, height = 3.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (p.dark) p.faint else Color(0xFFCDD5DF))
                )
                Row(verticalAlignment = Alignment.Top) {
                    if (leadingIcon != null) {
                        Box(
                            modifier = Modifier.padding(start = 2.dp, top = 2.dp).size(40.dp).clip(RoundedCornerShape(11.dp)).background(leadingBg),
                            contentAlignment = Alignment.Center
                        ) {
                            QIcon(leadingIcon, 21.dp, leadingTint)
                        }
                        Spacer(Modifier.width(11.dp))
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = if (leadingIcon == null) 2.dp else 0.dp)) {
                        QText(title, size = 19.sp, weight = FontWeight.Bold, letterSpacing = (-0.3).sp)
                        if (!desc.isNullOrBlank()) {
                            QText(text = desc, size = 12.5.sp, color = p.sub, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    Box(modifier = Modifier.padding(start = 10.dp)) {
                        QIconButton(
                            icon = "x",
                            onClick = onDismiss,
                            size = 30.dp,
                            iconSize = 16.dp,
                            tint = p.sub,
                            bg = p.surface3,
                            borderColor = null,
                            description = "关闭"
                        )
                    }
                }
                Spacer(Modifier.height(13.dp))
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), content = content)
            }
        }
    }
}

data class QSelectOption<T>(
    val value: T,
    val label: String,
    val desc: String? = null,
    val icon: String? = null,
    val iconTint: Color = Color.Unspecified,
    val iconBg: Color = Color.Unspecified
)

@Composable
fun <T> QSelectSheet(
    title: String,
    desc: String? = null,
    options: List<QSelectOption<T>>,
    selected: T?,
    onDismiss: () -> Unit,
    onPick: (T) -> Unit
) {
    val p = LocalPalette.current
    QSheet(title = title, desc = desc, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, option ->
                val sel = option.value == selected
                val prevSel = index > 0 && options[index - 1].value == selected
                if (index > 0 && !sel && !prevSel) {
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(p.line2))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(if (sel) (if (p.dark) p.primarySoft else Color(0xFFF2F7FF)) else Color.Transparent)
                        .clickable {
                            onPick(option.value)
                            onDismiss()
                        }
                        .padding(horizontal = if (sel) 10.dp else 2.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (option.icon != null) {
                        Box(
                            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp))
                                .background(if (option.iconBg == Color.Unspecified) p.surface3 else option.iconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            QIcon(
                                name = option.icon,
                                size = 18.dp,
                                color = if (option.iconTint == Color.Unspecified) p.sub else option.iconTint
                            )
                        }
                        Spacer(Modifier.width(11.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        QText(option.label, size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1)
                        if (!option.desc.isNullOrBlank()) {
                            QText(option.desc, size = 11.5.sp, color = p.sub, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.size(20.dp).clip(CircleShape)
                            .background(if (sel) p.primary else Color.Transparent)
                            .border(1.8.dp, if (sel) p.primary else Color(0xFFB7C2CF), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (sel) QIcon("check", 13.dp, Color.White)
                    }
                }
            }
        }
    }
}

// ---------- 共享表单 / 展示组件（对齐原型 .field.flat / .notice / .byte / .search-box / .result-box） ----------

@Composable
fun QRichText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    size: TextUnit = 13.sp,
    color: Color = LocalPalette.current.text,
    lineHeight: TextUnit = TextUnit.Unspecified,
    mono: Boolean = false,
    weight: FontWeight? = null
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = size,
            lineHeight = lineHeight,
            fontFamily = if (mono) FontFamily.Monospace else null,
            fontWeight = weight
        )
    )
}

@Composable
fun QField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    mono: Boolean = false,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    minHeight: Dp = 0.dp,
    textMinHeight: Dp = 0.dp,
    textSize: TextUnit? = null,
    enabled: Boolean = true
) {
    val p = LocalPalette.current
    Column(
        modifier = modifier.clip(RoundedCornerShape(10.dp)).background(p.cardAlt)
            .defaultMinSize(minHeight = minHeight)
            .padding(horizontal = 11.dp, vertical = if (label != null) 8.dp else 10.dp)
    ) {
        if (label != null) {
            QText(
                text = label,
                size = 10.5.sp,
                color = p.faint,
                weight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
        Box(modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = textMinHeight)) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                QText(
                    text = placeholder,
                    size = textSize ?: if (mono) 13.sp else 14.sp,
                    color = p.faint,
                    maxLines = if (singleLine) 1 else 3
                )
            }
            BasicTextField(
                value = value,
                onValueChange = { if (enabled) onValueChange(it) },
                enabled = enabled,
                singleLine = singleLine,
                textStyle = TextStyle(
                    color = if (enabled) p.text else p.faint,
                    fontSize = textSize ?: if (mono) 13.sp else 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = if (mono) FontFamily.Monospace else null
                ),
                cursorBrush = SolidColor(p.primary),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

enum class QNoticeKind { PLAIN, GREEN, RED, AMBER, BLUE, TEAL }

@Composable
fun QNoticeRow(
    kind: QNoticeKind,
    icon: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val p = LocalPalette.current
    val bg = when (kind) {
        QNoticeKind.PLAIN -> p.surface3
        QNoticeKind.GREEN -> p.greenSoft
        QNoticeKind.RED -> p.dangerSoft
        QNoticeKind.AMBER -> p.amberSoft
        QNoticeKind.BLUE -> p.primarySoft
        QNoticeKind.TEAL -> p.tealSoft
    }
    val fg = when (kind) {
        QNoticeKind.PLAIN -> p.sub
        QNoticeKind.GREEN -> if (p.dark) p.green else Color(0xFF155F38)
        QNoticeKind.RED -> if (p.dark) p.danger else Color(0xFF8F252A)
        QNoticeKind.AMBER -> if (p.dark) p.amber else Color(0xFF7C4B08)
        QNoticeKind.BLUE -> if (p.dark) p.primary else Color(0xFF164F9F)
        QNoticeKind.TEAL -> if (p.dark) p.teal else Color(0xFF0D5E56)
    }
    Row(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(bg)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.Top
    ) {
        QIcon(icon, 18.dp, fg, modifier = Modifier.padding(top = 1.dp))
        Box(modifier = Modifier.weight(1f).padding(start = 10.dp)) { content() }
    }
}

@Composable
fun QNotice(
    text: String,
    modifier: Modifier = Modifier,
    kind: QNoticeKind = QNoticeKind.PLAIN,
    icon: String? = null
) {
    val p = LocalPalette.current
    val ic = icon ?: when (kind) {
        QNoticeKind.GREEN -> "check-circle"
        QNoticeKind.RED -> "x-circle"
        QNoticeKind.AMBER -> "alert"
        QNoticeKind.BLUE -> "info"
        QNoticeKind.TEAL -> "info"
        QNoticeKind.PLAIN -> "info"
    }
    val fg = when (kind) {
        QNoticeKind.PLAIN -> p.sub
        QNoticeKind.GREEN -> if (p.dark) p.green else Color(0xFF155F38)
        QNoticeKind.RED -> if (p.dark) p.danger else Color(0xFF8F252A)
        QNoticeKind.AMBER -> if (p.dark) p.amber else Color(0xFF7C4B08)
        QNoticeKind.BLUE -> if (p.dark) p.primary else Color(0xFF164F9F)
        QNoticeKind.TEAL -> if (p.dark) p.teal else Color(0xFF0D5E56)
    }
    QNoticeRow(kind = kind, icon = ic, modifier = modifier) {
        QText(text, size = 12.5.sp, color = fg, lineHeight = 19.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QBytesBar(
    data: ByteArray,
    modifier: Modifier = Modifier,
    head: ByteArray = ByteArray(0),
    crc: ByteArray = ByteArray(0),
    tail: ByteArray = ByteArray(0),
    dark: Boolean = false,
    small: Boolean = false,
    message: String? = null,
    messageRisk: Boolean = false,
    riskData: Boolean = false
) {
    val p = LocalPalette.current
    val fs = if (small) 10.8.sp else if (dark) 12.5.sp else 11.5.sp
    val px = if (small) 4.dp else if (dark) 6.dp else 5.dp
    val py = if (small) 2.dp else if (dark) 4.dp else 3.dp
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (small) 3.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(if (small) 3.dp else 4.dp)
    ) {
        if (message != null) {
            val bg = if (messageRisk) (if (dark) Color(0x38FF747A) else p.dangerSoft) else (if (dark) Color.White.copy(alpha = 0.11f) else p.surface3)
            val fg = if (messageRisk) (if (dark) Color(0xFFFFC0C2) else p.danger) else (if (dark) Color(0xFFF1F6FC) else p.text)
            Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = px, vertical = py)) {
                QText(message, size = fs, color = fg, weight = FontWeight.SemiBold, mono = true, maxLines = 1)
            }
        } else {
            val groups = listOf(head to 1, data to 0, crc to 2, tail to 1)
            for ((bytes, kind) in groups) {
                for (b in bytes) {
                    val bg = when {
                        kind == 1 -> if (dark) Color(0x4758A0FF) else p.primarySoft
                        kind == 2 -> if (dark) Color(0x33FFC456) else p.amberSoft
                        riskData -> if (dark) Color(0x38FF747A) else p.dangerSoft
                        else -> if (dark) Color.White.copy(alpha = 0.11f) else p.surface3
                    }
                    val fg = when {
                        kind == 1 -> if (dark) Color(0xFFC9E1FF) else p.primary
                        kind == 2 -> if (dark) Color(0xFFFFD58E) else Color(0xFF8D5204)
                        riskData -> if (dark) Color(0xFFFFC0C2) else p.danger
                        else -> if (dark) Color(0xFFF1F6FC) else p.text
                    }
                    Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = px, vertical = py)) {
                        QText((b.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0'), size = fs, color = fg, weight = FontWeight.SemiBold, mono = true, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun QSearchBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    Row(
        modifier = modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(10.dp))
            .background(p.card).border(1.dp, p.border, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QIcon("search", 16.dp, p.faint)
        Box(modifier = Modifier.weight(1f).padding(start = 7.dp)) {
            if (value.isEmpty()) QText(placeholder, size = 13.sp, color = p.faint, maxLines = 1)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(p.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier.size(26.dp).clip(CircleShape).clickable { onValueChange("") },
                contentAlignment = Alignment.Center
            ) {
                QIcon("x", 14.dp, p.faint)
            }
        }
    }
}

@Composable
fun QProgress(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    val p = LocalPalette.current
    Box(
        modifier = modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(999.dp))
            .background(if (p.dark) p.surface3 else Color(0xFFE8EDF2))
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                .clip(RoundedCornerShape(999.dp)).background(color)
        )
    }
}

@Composable
fun QResultBox(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0D1A2C)).padding(13.dp),
        content = content
    )
}

@Composable
fun QResultHead(title: String, trailing: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().padding(bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        QText(
            title,
            size = 11.5.sp,
            color = Color.White.copy(alpha = 0.6f),
            weight = FontWeight.SemiBold,
            letterSpacing = 0.45.sp,
            modifier = Modifier.weight(1f)
        )
        if (trailing.isNotEmpty()) {
            QText(trailing, size = 10.8.sp, color = Color.White.copy(alpha = 0.58f), mono = true, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QResultButton(
    text: String,
    icon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    light: Boolean = false,
    enabled: Boolean = true
) {
    val bg = if (light) Color.White else Color.White.copy(alpha = 0.1f)
    val fg = if (light) Color(0xFF0C2747) else Color.White
    val shape = RoundedCornerShape(9.dp)
    var m = modifier.height(34.dp).clip(shape)
        .background(if (enabled) bg else bg.copy(alpha = 0.4f))
    if (!light) m = m.border(1.dp, Color.White.copy(alpha = 0.16f), shape)
    m = m.clickable(enabled = enabled) { onClick() }
    Row(
        modifier = m.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        QIcon(icon, 15.dp, fg.copy(alpha = if (enabled) 1f else 0.45f))
        Spacer(Modifier.width(6.dp))
        BasicText(
            text = text,
            modifier = Modifier.weight(1f, fill = false),
            style = TextStyle(
                color = fg.copy(alpha = if (enabled) 1f else 0.45f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp, stepSize = 0.5.sp)
        )
    }
}

@Composable
fun QKv(key: String, value: String, modifier: Modifier = Modifier, mono: Boolean = false, valueSize: TextUnit = 13.5.sp) {
    val p = LocalPalette.current
    Column(modifier = modifier) {
        QText(key, size = 11.5.sp, color = p.faint, lineHeight = 16.sp)
        QText(value, size = valueSize, weight = FontWeight.SemiBold, mono = mono, lineHeight = 19.sp, modifier = Modifier.padding(top = 2.dp))
    }
}
