package com.music.bitchord.ui.theme

import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.music.bitchord.R

/** docs/NCHORD_DESIGN_LANGUAGE.md §2. */
object NColor {
    val Black = Color(0xFF000000)
    val White = Color(0xFFFFFFFF)
    val TextDark = Color(0xFFF5F5F7)
    val Paper = Color(0xFFF5F5F2)
    val Ink = Color(0xFF0A0A0C)
    val Carbon = Color(0xFF121214)
    val CarbonElevated = Color(0xFF1C1C20)
    val BorderDark = Color(0xFF26262A)
    val BorderLight = Color(0xFFD4D4CE)
    val PaperElevated = Color(0xFFE9E9E5)
    val MutedDark = Color(0xFF8E8E93)
    val MutedLight = Color(0xFF5C5C60)
    val Accent = Color(0xFFD71921)
    val AccentContainerDark = Color(0xFF36080B)
    val AccentContainerLight = Color(0xFFFFD9DB)
}

/** §5 radii: small 12, card 20, sheet 24, large 28. */
val NShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Body and UI face. Static instances of the OFL variable font. */
val NGrotesk = FontFamily(
    Font(R.font.space_grotesk_regular, FontWeight.W400),
    Font(R.font.space_grotesk_medium, FontWeight.W500),
    Font(R.font.space_grotesk_semibold, FontWeight.W600),
    Font(R.font.space_grotesk_bold, FontWeight.W700),
)

/** Dot matrix: display and screen titles only (§4). */
val NDoto = FontFamily(Font(R.font.doto_bold, FontWeight.W700))
