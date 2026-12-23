package ntu.ntth.grandsoniq.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import ntu.ntth.grandsoniq.R

val MontserratFontFamily = FontFamily(
    Font(resId = R.font.montserrat_regular, weight = FontWeight.Normal),
    Font(resId = R.font.montserrat_medium, weight = FontWeight.Medium),
    Font(resId = R.font.montserrat_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.montserrat_bold, weight = FontWeight.Bold),
    Font(resId = R.font.montserrat_extrabold, weight = FontWeight.ExtraBold)
)

private val DefaultMaterialTypography = Typography()

val Typography = Typography(
    displayLarge = DefaultMaterialTypography.displayLarge.copy(fontFamily = MontserratFontFamily),
    displayMedium = DefaultMaterialTypography.displayMedium.copy(fontFamily = MontserratFontFamily),
    displaySmall = DefaultMaterialTypography.displaySmall.copy(fontFamily = MontserratFontFamily),
    headlineLarge = DefaultMaterialTypography.headlineLarge.copy(fontFamily = MontserratFontFamily),
    headlineMedium = DefaultMaterialTypography.headlineMedium.copy(fontFamily = MontserratFontFamily),
    headlineSmall = DefaultMaterialTypography.headlineSmall.copy(fontFamily = MontserratFontFamily),
    titleLarge = DefaultMaterialTypography.titleLarge.copy(fontFamily = MontserratFontFamily),
    titleMedium = DefaultMaterialTypography.titleMedium.copy(fontFamily = MontserratFontFamily),
    titleSmall = DefaultMaterialTypography.titleSmall.copy(fontFamily = MontserratFontFamily),
    bodyLarge = DefaultMaterialTypography.bodyLarge.copy(fontFamily = MontserratFontFamily),
    bodyMedium = DefaultMaterialTypography.bodyMedium.copy(fontFamily = MontserratFontFamily),
    bodySmall = DefaultMaterialTypography.bodySmall.copy(fontFamily = MontserratFontFamily),
    labelLarge = DefaultMaterialTypography.labelLarge.copy(fontFamily = MontserratFontFamily),
    labelMedium = DefaultMaterialTypography.labelMedium.copy(fontFamily = MontserratFontFamily),
    labelSmall = DefaultMaterialTypography.labelSmall.copy(fontFamily = MontserratFontFamily)
)