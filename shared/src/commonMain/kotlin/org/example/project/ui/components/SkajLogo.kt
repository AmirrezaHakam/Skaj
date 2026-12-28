package org.example.project.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.example.project.ui.theme.CafeTheme
import org.example.project.ui.theme.LocalCafeColors
import org.example.project.ui.theme.SkajLogoBean
import org.example.project.ui.theme.SkajLogoContainer
import org.example.project.ui.theme.SkajLogoCream

@Composable
fun SkajLogo(modifier: Modifier = Modifier, size: Dp = 64.dp) {
    val shape = RoundedCornerShape(size * (28f / 120f))
    Image(
        imageVector = CupCalendar,
        contentDescription = null, // The adjacent Persian title names the app.
        modifier = modifier
            .size(size)
            .background(SkajLogoContainer, shape)
            .border(1.dp, LocalCafeColors.current.selectedTileBorder.copy(alpha = 0.35f), shape),
    )
}

@Composable
fun SkajWordmark(modifier: Modifier = Modifier) {
    Image(
        imageVector = Wordmark,
        contentDescription = "اسکج",
        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
        modifier = modifier,
    )
}

private fun nodes(data: String) = PathParser().parsePathString(data).toNodes()

private val CupCalendar by lazy {
    val cream = SolidColor(SkajLogoCream)
    ImageVector.Builder("CupCalendar", 64.dp, 64.dp, 120f, 120f)
        .addGroup(translationX = 3f, translationY = 11f)
        .addPath(
            pathData = nodes(
                "M78 43h7a10 10 0 0 1 0 20h-8M22 37h56M37 15v14m26-14v14" +
                    "M22 27a5 5 0 0 1 5-5h46a5 5 0 0 1 5 5v31a24 24 0 0 1-24 24h-8a24 24 0 0 1-24-24Z",
            ),
            stroke = cream,
            strokeLineWidth = 5.5f,
            strokeLineCap = StrokeCap.Round,
        )
        .addPath(
            pathData = nodes(
                "M37.6 51a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0-6.8 0Z " +
                    "M54.6 51a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0-6.8 0Z " +
                    "M37.6 65a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0-6.8 0Z",
            ),
            fill = cream,
        )
        .addPath(
            pathData = nodes("M54.7 68.6c-2-1.8-1.8-4.7.2-6.7 2.1-2.2 5.2-2.5 7-1 1.8 1.7 1.5 4.7-.5 6.7-2.1 2.2-4.9 2.7-6.7 1Z"),
            fill = SolidColor(SkajLogoBean),
        )
        .clearGroup()
        .build()
}

private val Wordmark by lazy {
    val ink = SolidColor(Color.Black)
    ImageVector.Builder("Skaj", 164.dp, 76.dp, 164f, 76f)
        .addGroup(translationY = -5f)
        .addPath(
            pathData = nodes(
                "M41 19c-4-4-9.5-6-16-6-9 0-15 5.2-15 12 0 16.7 33 8.2 33 23 0 8-7 13-17 13-7.6 0-14-2.6-19-7.5" +
                    "M60 60V12m0 34 26-18M72 38l17 22" +
                    "M134 44c0 10-6.8 17-16 17s-16-7-16-17 6.8-17 16-17 16 7 16 17Zm0 16V28" +
                    "M155 29v34c0 8.2-4.4 12.4-12 12.4",
            ),
            stroke = ink,
            strokeLineWidth = 8.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .addPath(
            pathData = nodes("M150.2 14a4.8 4.8 0 1 0 9.6 0a4.8 4.8 0 1 0-9.6 0Z"),
            fill = ink,
        )
        .clearGroup()
        .build()
}

@Preview
@Composable
private fun SkajLogoPreview() {
    Column {
        LogoSample(false)
        LogoSample(true)
    }
}

@Composable
private fun LogoSample(dark: Boolean) {
    CafeTheme(darkTheme = dark) {
        Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
            SkajLogo()
            SkajWordmark()
        }
    }
}
