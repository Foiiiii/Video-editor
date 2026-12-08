package com.example.ui.theme

import android.content.Context
import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium)
)

val BebasNeueFamily = FontFamily(Font(R.font.bebas_neue, FontWeight.Normal))
val PacificoFamily = FontFamily(Font(R.font.pacifico, FontWeight.Normal))
val PlayfairDisplayFamily = FontFamily(Font(R.font.playfair_display, FontWeight.Bold))
val MontserratFamily = FontFamily(Font(R.font.montserrat, FontWeight.Bold))

data class StudioFontOption(
    val id: String,
    val label: String,
    val resId: Int,
    val composeFamily: FontFamily
)

object VideoFontCatalog {
    val fonts: List<StudioFontOption> = listOf(
        StudioFontOption("jakarta", "Modern Sans", R.font.plus_jakarta_sans, PlusJakartaSansFamily),
        StudioFontOption("space", "Studio Grotesk", R.font.space_grotesk, SpaceGroteskFamily),
        StudioFontOption("bebas", "Cinema Bold", R.font.bebas_neue, BebasNeueFamily),
        StudioFontOption("montserrat", "Montserrat", R.font.montserrat, MontserratFamily),
        StudioFontOption("playfair", "Editorial Serif", R.font.playfair_display, PlayfairDisplayFamily),
        StudioFontOption("pacifico", "Script Brush", R.font.pacifico, PacificoFamily),
        StudioFontOption("mono", "Tech Mono", R.font.jetbrains_mono, JetBrainsMonoFamily)
    )

    fun byId(id: String): StudioFontOption = fonts.firstOrNull { it.id == id } ?: fonts.first()

    fun getTypeface(context: Context, id: String): Typeface {
        val option = byId(id)
        return runCatching { ResourcesCompat.getFont(context, option.resId) }.getOrNull()
            ?: Typeface.DEFAULT_BOLD
    }
}

val ClipForgeTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp
    )
)
