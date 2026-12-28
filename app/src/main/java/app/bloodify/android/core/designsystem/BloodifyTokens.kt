package app.bloodify.android.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Semantic design tokens inspired by Astryx & interface-design system.md.
 * Zero hardcoded colors in feature screens — every surface references BloodifyTokens.
 */
object BloodifyTokens {
    val Canvas = Color(0xFF0A0809)
    val CanvasGlow = Color(0xFF2B0A10)
    val CanvasDeep = Color(0xFF060405)

    val Surface1 = Color(0xFF141012)
    val Surface2 = Color(0xFF1E181B)
    val Surface3 = Color(0xFF2A2125)
    val Glass = Color(0xD9151013)
    val GlassStrong = Color(0xEB120D10)
    val BorderSubtle = Color(0x24FFFFFF)
    val BorderActive = Color(0x66FB7185)

    val Crimson = Color(0xFFE11D48)
    val CrimsonDim = Color(0xFF881337)
    val CrimsonSoft = Color(0xFFFB7185)
    val CrimsonWash = Color(0x2BE11D48)

    val InkPrimary = Color(0xFFF8F4F5)
    val InkSecondary = Color(0xFFB7ACB0)
    val InkMuted = Color(0xFF7E7276)

    val Positive = Color(0xFF34D399)
    val Warning = Color(0xFFFBBF24)
    val Danger = Color(0xFFF87171)

    val Gutter = 16.dp
    val CardGap = 12.dp
    val RadiusSmall = 10.dp
    val RadiusCard = 14.dp
    val RadiusSheet = 22.dp
    val RadiusStage = 26.dp
    val MinTouch = 48.dp
}
