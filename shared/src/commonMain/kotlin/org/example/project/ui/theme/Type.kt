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

        fun TextStyle.withVazirmatn() = copy(fontFamily = vazirmatn, letterSpacing = 0.sp)

        with(DefaultTypography) {
            Typography(
                displayLarge = displayLarge.withVazirmatn(),
                displayMedium = displayMedium.withVazirmatn(),
                displaySmall = displaySmall.withVazirmatn(),
                headlineLarge = headlineLarge.withVazirmatn(),
                headlineMedium = headlineMedium.withVazirmatn(),
                headlineSmall = headlineSmall.withVazirmatn(),
                titleLarge = titleLarge.withVazirmatn(),
                titleMedium = titleMedium.withVazirmatn(),
                titleSmall = titleSmall.withVazirmatn(),
                bodyLarge = bodyLarge.withVazirmatn(),
                bodyMedium = bodyMedium.withVazirmatn(),
                bodySmall = bodySmall.withVazirmatn(),
                labelLarge = labelLarge.withVazirmatn(),
                labelMedium = labelMedium.withVazirmatn(),
                labelSmall = labelSmall.withVazirmatn(),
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
