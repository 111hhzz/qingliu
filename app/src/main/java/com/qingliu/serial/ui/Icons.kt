package com.qingliu.serial.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 线性图标，数据取自原型 prototype/assets/proto.js 的 ICONS（24x24 viewBox，描边 1.8，圆头圆角）。 */
@Composable
fun QIcon(
    name: String,
    size: Dp = 20.dp,
    color: Color = LocalPalette.current.text,
    modifier: Modifier = Modifier,
    description: String? = null
) {
    val image = remember(name) { QIcons.get(name) }
    Image(
        painter = rememberVectorPainter(image),
        contentDescription = description,
        modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(color)
    )
}

object QIcons {
    private val cache = HashMap<String, ImageVector>()

    fun get(name: String): ImageVector = cache.getOrPut(name) { build(name) }

    private fun build(name: String): ImageVector {
        val spec = SPECS[name] ?: SPECS.getValue("circle")
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        )
        for (item in spec) {
            val nodes = PathParser().parsePathString(item.second).toNodes()
            if (item.first) {
                builder.addPath(nodes, fill = SolidColor(Color.Black))
            } else {
                builder.addPath(
                    nodes,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round
                )
            }
        }
        return builder.build()
    }

    private val SPECS: Map<String, List<Pair<Boolean, String>>> = mapOf(
        "bluetooth" to listOf(false to "M7 7l10 10-5 5V2l5 5L7 17"),
        "bluetooth-off" to listOf(false to "M3 3l18 18M7 7l10 10-5 5V2l5 5-4 4"),
        "ble" to listOf(false to "M 10 12 a 2 2 0 1 0 4 0 a 2 2 0 1 0 -4 0", false to "M7.8 7.8a6 6 0 0 0 0 8.4M16.2 7.8a6 6 0 0 1 0 8.4M4.9 4.9a10 10 0 0 0 0 14.2M19.1 4.9a10 10 0 0 1 0 14.2"),
        "radio" to listOf(false to "M 10 12 a 2 2 0 1 0 4 0 a 2 2 0 1 0 -4 0", false to "M7.8 7.8a6 6 0 0 0 0 8.4M16.2 7.8a6 6 0 0 1 0 8.4M4.9 4.9a10 10 0 0 0 0 14.2M19.1 4.9a10 10 0 0 1 0 14.2"),
        "search" to listOf(false to "M 4 11 a 7 7 0 1 0 14 0 a 7 7 0 1 0 -14 0", false to "M16.6 16.6 21 21"),
        "scan" to listOf(false to "M4 8V5a1 1 0 0 1 1-1h3M16 4h3a1 1 0 0 1 1 1v3M20 16v3a1 1 0 0 1-1 1h-3M8 20H5a1 1 0 0 1-1-1v-3M4 12h16"),
        "sliders" to listOf(false to "M4 6h9M17 6h3M4 12h3M11 12h9M4 18h11M19 18h1", false to "M 13 6 a 2 2 0 1 0 4 0 a 2 2 0 1 0 -4 0", false to "M 6 12 a 2 2 0 1 0 4 0 a 2 2 0 1 0 -4 0", false to "M 14 18 a 2 2 0 1 0 4 0 a 2 2 0 1 0 -4 0"),
        "chevron-right" to listOf(false to "m9 5 7 7-7 7"),
        "chevron-left" to listOf(false to "m15 5-7 7 7 7"),
        "chevron-down" to listOf(false to "m5 9 7 7 7-7"),
        "chevron-up" to listOf(false to "m5 15 7-7 7 7"),
        "more" to listOf(true to "M 3.6 12 a 1.4 1.4 0 1 0 2.8 0 a 1.4 1.4 0 1 0 -2.8 0", true to "M 10.6 12 a 1.4 1.4 0 1 0 2.8 0 a 1.4 1.4 0 1 0 -2.8 0", true to "M 17.6 12 a 1.4 1.4 0 1 0 2.8 0 a 1.4 1.4 0 1 0 -2.8 0"),
        "more-vertical" to listOf(true to "M 10.6 5 a 1.4 1.4 0 1 0 2.8 0 a 1.4 1.4 0 1 0 -2.8 0", true to "M 10.6 12 a 1.4 1.4 0 1 0 2.8 0 a 1.4 1.4 0 1 0 -2.8 0", true to "M 10.6 19 a 1.4 1.4 0 1 0 2.8 0 a 1.4 1.4 0 1 0 -2.8 0"),
        "star" to listOf(false to "M12 3.6l2.55 5.17 5.7.83-4.13 4.02.98 5.68L12 16.62 6.9 19.3l.98-5.68L3.75 9.6l5.7-.83z"),
        "star-filled" to listOf(true to "M12 3.6l2.55 5.17 5.7.83-4.13 4.02.98 5.68L12 16.62 6.9 19.3l.98-5.68L3.75 9.6l5.7-.83z"),
        "send" to listOf(false to "M21 3 10.5 13.5M21 3l-6.5 18-4-7.5L3 9.5z"),
        "stop" to listOf(true to "M 8.2 6 H 15.8 A 2.2 2.2 0 0 1 18 8.2 V 15.8 A 2.2 2.2 0 0 1 15.8 18 H 8.2 A 2.2 2.2 0 0 1 6 15.8 V 8.2 A 2.2 2.2 0 0 1 8.2 6 Z"),
        "play" to listOf(true to "M8 5v14l11-7z"),
        "pause" to listOf(true to "M 8 5 H 9.5 A 1 1 0 0 1 10.5 6 V 18 A 1 1 0 0 1 9.5 19 H 8 A 1 1 0 0 1 7 18 V 6 A 1 1 0 0 1 8 5 Z", true to "M 14.5 5 H 16 A 1 1 0 0 1 17 6 V 18 A 1 1 0 0 1 16 19 H 14.5 A 1 1 0 0 1 13.5 18 V 6 A 1 1 0 0 1 14.5 5 Z"),
        "trash" to listOf(false to "M4 7h16M10 11v6M14 11v6M6 7l1 12a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2l1-12M9 7V4h6v3"),
        "shield" to listOf(false to "M12 3l7 3v5c0 4.6-2.9 8.3-7 10-4.1-1.7-7-5.4-7-10V6z"),
        "shield-check" to listOf(false to "M12 3l7 3v5c0 4.6-2.9 8.3-7 10-4.1-1.7-7-5.4-7-10V6z", false to "m9 12 2 2 4-4"),
        "alert" to listOf(false to "M10.3 4.2 2.9 17a2 2 0 0 0 1.7 3h14.8a2 2 0 0 0 1.7-3L13.7 4.2a2 2 0 0 0-3.4 0zM12 9v4M12 17h.01"),
        "info" to listOf(false to "M 3 12 a 9 9 0 1 0 18 0 a 9 9 0 1 0 -18 0", false to "M12 11v5M12 7.8h.01"),
        "check" to listOf(false to "m5 12.5 4.5 4.5L19 7.5"),
        "x" to listOf(false to "M6 6l12 12M18 6 6 18"),
        "plus" to listOf(false to "M12 5v14M5 12h14"),
        "minus" to listOf(false to "M5 12h14"),
        "edit" to listOf(false to "M4 20h4l11-11a2.8 2.8 0 0 0-4-4L4 16zM13.5 6.5l4 4"),
        "download" to listOf(false to "M12 3v12m0 0 4.5-4.5M12 15l-4.5-4.5M4 19v1a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-1"),
        "upload" to listOf(false to "M12 16V4m0 0 4.5 4.5M12 4 7.5 8.5M4 19v1a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-1"),
        "share" to listOf(false to "M 15.5 5 a 2.5 2.5 0 1 0 5 0 a 2.5 2.5 0 1 0 -5 0", false to "M 3.5 12 a 2.5 2.5 0 1 0 5 0 a 2.5 2.5 0 1 0 -5 0", false to "M 15.5 19 a 2.5 2.5 0 1 0 5 0 a 2.5 2.5 0 1 0 -5 0", false to "m8.2 10.8 7.6-4.4M8.2 13.2l7.6 4.4"),
        "file-text" to listOf(false to "M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8zM14 3v5h5M9 13h6M9 17h6"),
        "file-code" to listOf(false to "M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8zM14 3v5h5M10 12l-2 2.5 2 2.5M14 12l2 2.5-2 2.5"),
        "clock" to listOf(false to "M 3 12 a 9 9 0 1 0 18 0 a 9 9 0 1 0 -18 0", false to "M12 7v5l3 2"),
        "timer" to listOf(false to "M 4 13 a 8 8 0 1 0 16 0 a 8 8 0 1 0 -16 0", false to "M12 9v4l2.5 1.5M9 2h6M12 2v3"),
        "repeat" to listOf(false to "M17 2l3 3-3 3M4 11V9a4 4 0 0 1 4-4h12M7 22l-3-3 3-3M20 13v2a4 4 0 0 1-4 4H4"),
        "cpu" to listOf(false to "M 9 7 H 15 A 2 2 0 0 1 17 9 V 15 A 2 2 0 0 1 15 17 H 9 A 2 2 0 0 1 7 15 V 9 A 2 2 0 0 1 9 7 Z", false to "M 10 10 H 14 V 14 H 10 Z", false to "M9 3v4M15 3v4M9 17v4M15 17v4M3 9h4M3 15h4M17 9h4M17 15h4"),
        "wifi-off" to listOf(false to "M3 3l18 18M8.5 16.5a5 5 0 0 1 7 0M5.5 13.2a10 10 0 0 1 3.6-2.3M2.5 9.4a15 15 0 0 1 5-3.1M18.5 10.2a15 15 0 0 0-3.6-2.5M21.5 9.4a18 18 0 0 0-2.6-2M12 20h.01"),
        "lock" to listOf(false to "M 7 10.5 H 17 A 2.5 2.5 0 0 1 19.5 13 V 18 A 2.5 2.5 0 0 1 17 20.5 H 7 A 2.5 2.5 0 0 1 4.5 18 V 13 A 2.5 2.5 0 0 1 7 10.5 Z", false to "M8 10.5V7.5a4 4 0 0 1 8 0v3"),
        "copy" to listOf(false to "M 11 9 H 18 A 2 2 0 0 1 20 11 V 18 A 2 2 0 0 1 18 20 H 11 A 2 2 0 0 1 9 18 V 11 A 2 2 0 0 1 11 9 Z", false to "M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"),
        "refresh" to listOf(false to "M20 11a8 8 0 0 0-14.3-4.3L4 8.5M4 4v4.5h4.5M4 13a8 8 0 0 0 14.3 4.3L20 15.5M20 20v-4.5h-4.5"),
        "link" to listOf(false to "M10 13.5a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1.2 1.2M14 10.5a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1.2-1.2"),
        "unlink" to listOf(false to "M9 15l-2.5 2.5a4 4 0 0 1-5.7-5.7L3.5 9M15 9l2.5-2.5a4 4 0 0 1 5.7 5.7L20.5 15M4 4l16 16"),
        "filter" to listOf(false to "M4 6h16M7 12h10M10 18h4"),
        "book" to listOf(false to "M4 5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2zM4 19a2 2 0 0 0 2 2h13v-2M8 7h7M8 11h5"),
        "tag" to listOf(false to "M3 12V4a1 1 0 0 1 1-1h8l9 9-9 9z", false to "M 6.1 7.5 a 1.4 1.4 0 1 0 2.8 0 a 1.4 1.4 0 1 0 -2.8 0"),
        "user" to listOf(false to "M 8 8 a 4 4 0 1 0 8 0 a 4 4 0 1 0 -8 0", false to "M4.5 21a7.5 7.5 0 0 1 15 0"),
        "map-pin" to listOf(false to "M12 21s7-6.2 7-11.5a7 7 0 1 0-14 0C5 14.8 12 21 12 21z", false to "M 9.5 9.5 a 2.5 2.5 0 1 0 5 0 a 2.5 2.5 0 1 0 -5 0"),
        "flask" to listOf(false to "M9 3h6M10 3v6.5L4.8 18.6A2 2 0 0 0 6.5 21h11a2 2 0 0 0 1.7-2.4L14 9.5V3M7.5 15h9"),
        "history" to listOf(false to "M3.5 12a8.5 8.5 0 1 0 2.6-6.1L3.5 8.5M3.5 4v4.5H8M12 7.5V12l3 2"),
        "folder" to listOf(false to "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"),
        "activity" to listOf(false to "M3 12h4l2.5-7 5 14 2.5-7h4"),
        "zap" to listOf(false to "M13 2 4 14h7l-1 8 9-12h-7z"),
        "siren" to listOf(false to "M7 18v-6a5 5 0 0 1 10 0v6M4 18h16v3H4zM12 2v2M4.9 5.9l1.5 1.5M19.1 5.9l-1.5 1.5M12 11v3"),
        "grid" to listOf(false to "M 6 4 H 9 A 2 2 0 0 1 11 6 V 9 A 2 2 0 0 1 9 11 H 6 A 2 2 0 0 1 4 9 V 6 A 2 2 0 0 1 6 4 Z", false to "M 15 4 H 18 A 2 2 0 0 1 20 6 V 9 A 2 2 0 0 1 18 11 H 15 A 2 2 0 0 1 13 9 V 6 A 2 2 0 0 1 15 4 Z", false to "M 6 13 H 9 A 2 2 0 0 1 11 15 V 18 A 2 2 0 0 1 9 20 H 6 A 2 2 0 0 1 4 18 V 15 A 2 2 0 0 1 6 13 Z", false to "M 15 13 H 18 A 2 2 0 0 1 20 15 V 18 A 2 2 0 0 1 18 20 H 15 A 2 2 0 0 1 13 18 V 15 A 2 2 0 0 1 15 13 Z"),
        "arrow-right" to listOf(false to "M4 12h16m0 0-6-6m6 6-6 6"),
        "arrow-left" to listOf(false to "M20 12H4m0 0 6-6m-6 6 6 6"),
        "check-circle" to listOf(false to "M 3 12 a 9 9 0 1 0 18 0 a 9 9 0 1 0 -18 0", false to "m8 12.3 2.6 2.6L16 9.5"),
        "x-circle" to listOf(false to "M 3 12 a 9 9 0 1 0 18 0 a 9 9 0 1 0 -18 0", false to "m9 9 6 6M15 9l-6 6"),
        "eye" to listOf(false to "M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7-10-7-10-7z", false to "M 9 12 a 3 3 0 1 0 6 0 a 3 3 0 1 0 -6 0"),
        "layers" to listOf(false to "m12 2 9 5-9 5-9-5zM3 12l9 5 9-5M3 17l9 5 9-5"),
        "gauge" to listOf(false to "M12 14l4-4M4.5 19a9 9 0 1 1 15 0", true to "M 10.8 14 a 1.2 1.2 0 1 0 2.4 0 a 1.2 1.2 0 1 0 -2.4 0"),
        "droplet" to listOf(false to "M12 2.8s6.5 7.2 6.5 11.7a6.5 6.5 0 0 1-13 0C5.5 10 12 2.8 12 2.8z"),
        "plug" to listOf(false to "M9 2v6M15 2v6M6 8h12v3a6 6 0 0 1-12 0zM12 17v5"),
        "power" to listOf(false to "M12 3v9M6.3 6.3a8 8 0 1 0 11.4 0"),
        "signal" to listOf(false to "M5 20v-4M10 20v-7M15 20V9M20 20V4"),
        "hash" to listOf(false to "M5 9h14M5 15h14M10 3 8 21M16 3l-2 18"),
        "terminal" to listOf(false to "m4 17 6-5-6-5M12 19h8"),
        "list" to listOf(false to "M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01"),
        "settings" to listOf(false to "M 8.8 12 a 3.2 3.2 0 1 0 6.4 0 a 3.2 3.2 0 1 0 -6.4 0", false to "M19.4 15a1.6 1.6 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.6 1.6 0 0 0-1.8-.3 1.6 1.6 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.2a1.6 1.6 0 0 0-1-1.5 1.6 1.6 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.6 1.6 0 0 0 .3-1.8 1.6 1.6 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.2a1.6 1.6 0 0 0 1.5-1 1.6 1.6 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.6 1.6 0 0 0 1.8.3h.1a1.6 1.6 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.2a1.6 1.6 0 0 0 1 1.5 1.6 1.6 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.6 1.6 0 0 0-.3 1.8v.1a1.6 1.6 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.2a1.6 1.6 0 0 0-1.4 1z"),
        "clipboard" to listOf(false to "M 7.5 4 H 16.5 A 2.5 2.5 0 0 1 19 6.5 V 18.5 A 2.5 2.5 0 0 1 16.5 21 H 7.5 A 2.5 2.5 0 0 1 5 18.5 V 6.5 A 2.5 2.5 0 0 1 7.5 4 Z", false to "M9 4V3h6v1M9 10h6M9 14h6M9 18h3"),
        "save" to listOf(false to "M5 3h11l3 3v13a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM7 3v6h8V3M7 21v-7h10v7"),
        "external" to listOf(false to "M14 4h6v6M20 4l-9 9M10 5H6a2 2 0 0 0-2 2v11a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2v-4"),
        "circle" to listOf(false to "M 3.5 12 a 8.5 8.5 0 1 0 17 0 a 8.5 8.5 0 1 0 -17 0"),
        "circle-dot" to listOf(false to "M 3.5 12 a 8.5 8.5 0 1 0 17 0 a 8.5 8.5 0 1 0 -17 0", true to "M 10 12 a 2 2 0 1 0 4 0 a 2 2 0 1 0 -4 0"),
        "flask-check" to listOf(false to "M9 3h6M10 3v6.5L4.8 18.6A2 2 0 0 0 6.5 21h11a2 2 0 0 0 1.7-2.4L14 9.5V3M8.5 16l2.2 2.2L15 14"),
        "rotate-ccw" to listOf(false to "M3 4v6h6M3.5 10a9 9 0 1 1 1.4 8"),
        "navigation" to listOf(false to "M3 11l18-8-8 18-2.5-7.5z"),
        "help" to listOf(false to "M 3 12 a 9 9 0 1 0 18 0 a 9 9 0 1 0 -18 0", false to "M9.4 9.2a2.8 2.8 0 1 1 4.4 2.3c-.9.6-1.8 1.2-1.8 2.5M12 17.2h.01"),
        "radar-none" to listOf(false to "M 4 11 a 7 7 0 1 0 14 0 a 7 7 0 1 0 -14 0", false to "M16.6 16.6 21 21M8.5 11h5")
    )
}
