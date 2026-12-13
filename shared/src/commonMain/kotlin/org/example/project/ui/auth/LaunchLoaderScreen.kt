package org.example.project.ui.auth

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.example.project.ui.components.SkajLogo
import org.example.project.ui.theme.CafeTheme
import org.example.project.ui.theme.LocalCafeColors

@Composable
fun LaunchLoaderScreen(
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val cafe = LocalCafeColors.current
    val transition = rememberInfiniteTransition(label = "skaj_launch_loader")

    val logoScale by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "logo_scale",
    )
    val haloScale by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "halo_scale",
    )
    val haloAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "halo_alpha",
    )
    val emblemPulse by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "emblem_pulse",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
            .padding(24.dp)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = "اسکج، در حال بارگذاری"
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.size(116.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .scale(haloScale)
                        .alpha(haloAlpha)
                        .background(scheme.primaryContainer, RoundedCornerShape(24.dp))
                        .border(1.dp, cafe.selectedTileBorder.copy(alpha = 0.4f), RoundedCornerShape(24.dp)),
                )
                SkajLogo(
                    size = 76.dp,
                    emblemProgress = emblemPulse,
                    modifier = Modifier.scale(logoScale),
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "اسکج",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = scheme.onBackground,
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "در حال بارگذاری...",
                style = MaterialTheme.typography.bodyMedium,
                color = cafe.mutedForeground,
            )
        }
    }
}

@Preview(name = "Launch Loader · Light")
@Composable
private fun LaunchLoaderLightPreview() {
    CafeTheme(darkTheme = false) {
        LaunchLoaderScreen()
    }
}

@Preview(name = "Launch Loader · Dark")
@Composable
private fun LaunchLoaderDarkPreview() {
    CafeTheme(darkTheme = true) {
        LaunchLoaderScreen()
    }
}
