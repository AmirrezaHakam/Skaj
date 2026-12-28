package org.example.project.ui.components

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import org.example.project.ui.theme.LightForeground

internal object CafeIcons {
    val Matrix = outline("Matrix", "M3 4h18v16H3Z M3 9h18 M3 14h18 M9 4v16 M15 4v16")
    val DayList = outline("DayList", "M4 5h16 M4 12h16 M4 19h16")
    val BackRight = outline("BackRight", "M4 12h16 M13 5l7 7-7 7")
    val Info = outline("Info", "M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0Z M12 11v6 M12 7h.01")
    val Sunrise = outline("Sunrise", "M3 16h18 M5 20h14 M7 16a5 5 0 0 1 10 0 M12 3v4 M3.5 9l2 2 M20.5 9l-2 2")
    val Sun = outline("Sun", "M16.5 12a4.5 4.5 0 1 1 -9 0a4.5 4.5 0 1 1 9 0 M12 2v2 M12 20v2 M2 12h2 M20 12h2 M5 5l1.5 1.5 M17.5 17.5L19 19 M19 5l-1.5 1.5 M6.5 17.5L5 19")
    val Moon = outline("Moon", "M20.5 14.5A9 9 0 0 1 9.5 3.5a8 8 0 0 0 11 11Z")
    val CheckCircle = outline("CheckCircle", "M21 12a9 9 0 1 1 -18 0a9 9 0 1 1 18 0 M8 12l3 3 5-6")
    val Lock = outline("Lock", "M7 10V8a5 5 0 0 1 10 0v2 M6 10h12q1 0 1 1v9H5v-9q0-1 1-1Z M12 14v2")
    val Note = outline("Note", "M5 3h14v12l-6 6H5Z M13 21v-6h6 M8 8h8 M8 11h5")
    val Clock = outline("Clock", "M21 12a9 9 0 1 1 -18 0a9 9 0 1 1 18 0 M12 6v6l4 2")
    val Logout = outline("Logout", "M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4 M10 17l5-5-5-5 M15 12H3")
    val Person = outline("Person", "M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2 M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8Z")
    val Shield = outline("Shield", "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10Z M9.5 12l2 2 3.5-3.5")
    val Eye = outline("Eye", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z")
    val EyeOff = outline("EyeOff", "M17.94 17.94A10.94 10.94 0 0 1 12 19c-6.5 0-10-7-10-7a18.45 18.45 0 0 1 5.06-5.94 M9.9 4.24A9.12 9.12 0 0 1 12 4c6.5 0 10 7 10 7a18.5 18.5 0 0 1-2.16 3.19 M1 1l22 22")
    val AlertCircle = outline("AlertCircle", "M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0Z M12 8v4 M12 16h.01")
    val Bolt = outline("Bolt", "M13 2L4 14h7l-1 8 9-12h-7l1-8Z")
    val PowerOff = outline("PowerOff", "M12 2v10 M18.36 6.64a9 9 0 1 1-12.73 0")
    val SleepRest = outline("SleepRest", "M20.5 14.5A9 9 0 0 1 9.5 3.5a8 8 0 0 0 11 11Z M16 3h4l-4 4h4")
    val Close = outline("Close", "M6 6l12 12 M18 6L6 18")

    private fun outline(name: String, data: String): ImageVector =
        ImageVector.Builder(name, 20.dp, 20.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString(data).toNodes(),
                stroke = SolidColor(LightForeground),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ).build()
}
