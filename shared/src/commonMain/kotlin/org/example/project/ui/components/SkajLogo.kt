package org.example.project.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.example.project.ui.theme.CafeTheme
import org.example.project.ui.theme.LocalCafeColors

@Composable
fun SkajLogo(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    emblemProgress: Float = 1f,
) {
    val scheme = MaterialTheme.colorScheme
    val cafe = LocalCafeColors.current
    val cornerRadius = size * 0.28f
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .shadow(4.dp, shape)
            .clip(shape)
            .background(scheme.primary)
            .border(1.5.dp, cafe.selectedTileBorder.copy(alpha = 0.35f), shape),
        contentAlignment = Alignment.Center,
    ) {
        SkajEmblemGlyph(
            tint = scheme.onPrimary,
            accent = cafe.warningAccent,
            emblemProgress = emblemProgress,
            modifier = Modifier.size(size * 0.62f),
        )
    }
}

@Composable
private fun SkajEmblemGlyph(
    tint: Color,
    accent: Color,
    emblemProgress: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = (w * 0.085f).coerceAtLeast(2f)

        // Outer arched cafe door / calendar frame
        val framePath = Path().apply {
            moveTo(w * 0.18f, h * 0.86f)
            lineTo(w * 0.18f, h * 0.44f)
            cubicTo(
                w * 0.18f, h * 0.18f,
                w * 0.82f, h * 0.18f,
                w * 0.82f, h * 0.44f,
            )
            lineTo(w * 0.82f, h * 0.86f)
            close()
        }
        drawPath(
            path = framePath,
            color = tint,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Subtle inner door swing / shift bars animated by emblemProgress
        val barWidth = w * 0.30f * (0.85f + 0.15f * emblemProgress)
        val barLeft = (w - barWidth) / 2f
        drawRoundRect(
            color = accent,
            topLeft = Offset(barLeft, h * 0.43f),
            size = Size(barWidth, strokeWidth * 1.15f),
            cornerRadius = CornerRadius(strokeWidth, strokeWidth),
        )
        drawRoundRect(
            color = tint.copy(alpha = 0.88f),
            topLeft = Offset(w * 0.33f, h * 0.61f),
            size = Size(w * 0.34f, strokeWidth),
            cornerRadius = CornerRadius(strokeWidth, strokeWidth),
        )

        // Top crown dot (coffee bean / beacon)
        drawCircle(
            color = accent,
            radius = strokeWidth * (0.55f + 0.12f * emblemProgress),
            center = Offset(w * 0.5f, h * 0.12f),
        )
    }
}

@Preview(name = "Skaj Logo · Light")
@Composable
private fun SkajLogoLightPreview() {
    CafeTheme(darkTheme = false) {
        Box(Modifier.padding(16.dp)) {
            SkajLogo(size = 72.dp)
        }
    }
}
