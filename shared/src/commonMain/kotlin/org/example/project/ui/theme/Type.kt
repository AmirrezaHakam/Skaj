package org.example.project.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font
import skaj.shared.generated.resources.Res
import skaj.shared.generated.resources.Vazirmatn_Bold
import skaj.shared.generated.resources.Vazirmatn_Medium
import skaj.shared.generated.resources.Vazirmatn_Regular

private val DefaultTypography = Typography()

@Composable
internal fun cafeTypography(): Typography {
    val regular = Font(Res.font.Vazirmatn_Regular, FontWeight.Normal)
    val medium = Font(Res.font.Vazirmatn_Medium, FontWeight.Medium)
    val bold = Font(Res.font.Vazirmatn_Bold, FontWeight.Bold)

    return remember(regular, medium, bold) {
        val vazirmatn = FontFamily(regular, medium, bold)

        fun TextStyle.withVazirmatn() = copy(fontFamily = vazirmatn, letterSpacing = 0.sp, fontFeatureSettings = "tnum")

        with(DefaultTypography) {
            Typography(
                displayLarge = displayLarge.withVazirmatn(),
                displayMedium = displayMedium.withVazirmatn(),
                displaySmall = displaySmall.withVazirmatn(),
                headlineLarge = headlineLarge.withVazirmatn().copy(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
                headlineMedium = headlineMedium.withVazirmatn().copy(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
                headlineSmall = headlineSmall.withVazirmatn(),
                titleLarge = titleLarge.withVazirmatn(),
                titleMedium = titleMedium.withVazirmatn().copy(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
                titleSmall = titleSmall.withVazirmatn().copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
                bodyLarge = bodyLarge.withVazirmatn(),
                bodyMedium = bodyMedium.withVazirmatn().copy(fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                bodySmall = bodySmall.withVazirmatn(),
                labelLarge = labelLarge.withVazirmatn().copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
                labelMedium = labelMedium.withVazirmatn().copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
                labelSmall = labelSmall.withVazirmatn().copy(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
                displayLargeEmphasized = displayLargeEmphasized.withVazirmatn(),
                displayMediumEmphasized = displayMediumEmphasized.withVazirmatn(),
                displaySmallEmphasized = displaySmallEmphasized.withVazirmatn(),
                headlineLargeEmphasized = headlineLargeEmphasized.withVazirmatn(),
                headlineMediumEmphasized = headlineMediumEmphasized.withVazirmatn(),
                headlineSmallEmphasized = headlineSmallEmphasized.withVazirmatn(),
                titleLargeEmphasized = titleLargeEmphasized.withVazirmatn(),
                titleMediumEmphasized = titleMediumEmphasized.withVazirmatn(),
                titleSmallEmphasized = titleSmallEmphasized.withVazirmatn(),
                bodyLargeEmphasized = bodyLargeEmphasized.withVazirmatn(),
                bodyMediumEmphasized = bodyMediumEmphasized.withVazirmatn(),
                bodySmallEmphasized = bodySmallEmphasized.withVazirmatn(),
                labelLargeEmphasized = labelLargeEmphasized.withVazirmatn(),
                labelMediumEmphasized = labelMediumEmphasized.withVazirmatn(),
                labelSmallEmphasized = labelSmallEmphasized.withVazirmatn(),
            )
        }
    }
}
