package app.bloodify.android.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.bloodify.android.R

val InstrumentSerifFamily = FontFamily(
    Font(R.font.serif_title, FontWeight.Normal),
    Font(R.font.serif_title, FontWeight.Medium)
)

val GeistFamily = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal),
    Font(R.font.geist_medium, FontWeight.Medium),
    Font(R.font.geist_bold, FontWeight.Bold)
)

private val BloodifyColorScheme = darkColorScheme(
    primary = BloodifyTokens.Crimson,
    onPrimary = BloodifyTokens.InkPrimary,
    primaryContainer = BloodifyTokens.CrimsonDim,
    onPrimaryContainer = BloodifyTokens.InkPrimary,
    secondary = BloodifyTokens.CrimsonSoft,
    onSecondary = BloodifyTokens.Canvas,
    background = BloodifyTokens.Canvas,
    onBackground = BloodifyTokens.InkPrimary,
    surface = BloodifyTokens.Surface1,
    onSurface = BloodifyTokens.InkPrimary,
    surfaceVariant = BloodifyTokens.Surface2,
    onSurfaceVariant = BloodifyTokens.InkSecondary,
    outline = BloodifyTokens.BorderSubtle,
    error = BloodifyTokens.Danger
)

val BloodifyTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = InstrumentSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = InstrumentSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 30.sp,
        lineHeight = 34.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = GeistFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun BloodifyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BloodifyColorScheme,
        typography = BloodifyTypography,
        content = content
    )
}
