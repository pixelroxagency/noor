package io.pixelrox.noor.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The Noor brand palette, approved in the PDF design (2026-12-02).
 * Deep green is the default (teal) palette; the other four palettes reuse
 * the same structure with different primary / secondary colours.
 */
val NoorDeepGreen = Color(0xFF0B3D3A)
val NoorEmerald = Color(0xFF0F766E)
val NoorGold = Color(0xFFC9A227)
val NoorSand = Color(0xFFF7F3E9)
val NoorNight = Color(0xFF0A1F1D)

val NoorTealLight = Color(0xFFE6F4F1)
val NoorTealDark = Color(0xFF0F766E)

/** A colour palette the user can pick in Settings. Each has light + dark. */
data class NoorPalette(
    val id: String,
    val primaryLight: Color,
    val primaryDark: Color,
    val secondaryLight: Color,
    val secondaryDark: Color,
    val containerLight: Color,
    val containerDark: Color,
)

val NoorPalettes = listOf(
    NoorPalette(
        id = "teal",
        primaryLight = Color(0xFF0F766E),
        primaryDark = Color(0xFF2DD4BF),
        secondaryLight = Color(0xFFC9A227),
        secondaryDark = Color(0xFFC9A227),
        containerLight = Color(0xFFE6F4F1),
        containerDark = Color(0xFF0A1F1D),
    ),
    NoorPalette(
        id = "midnight",
        primaryLight = Color(0xFF1E3A8A),
        primaryDark = Color(0xFF60A5FA),
        secondaryLight = Color(0xFFC9A227),
        secondaryDark = Color(0xFFC9A227),
        containerLight = Color(0xFFE8EDFB),
        containerDark = Color(0xFF0B1220),
    ),
    NoorPalette(
        id = "royal",
        primaryLight = Color(0xFF6D28D9),
        primaryDark = Color(0xFFA78BFA),
        secondaryLight = Color(0xFFC9A227),
        secondaryDark = Color(0xFFC9A227),
        containerLight = Color(0xFFF1EAFB),
        containerDark = Color(0xFF170B2E),
    ),
    NoorPalette(
        id = "forest",
        primaryLight = Color(0xFF166534),
        primaryDark = Color(0xFF4ADE80),
        secondaryLight = Color(0xFFC9A227),
        secondaryDark = Color(0xFFC9A227),
        containerLight = Color(0xFFE8F5EC),
        containerDark = Color(0xFF0A1F0F),
    ),
    NoorPalette(
        id = "maroon",
        primaryLight = Color(0xFF7F1D1D),
        primaryDark = Color(0xFFF87171),
        secondaryLight = Color(0xFFC9A227),
        secondaryDark = Color(0xFFC9A227),
        containerLight = Color(0xFFFBEBEB),
        containerDark = Color(0xFF220A0A),
    ),
)

fun paletteById(id: String): NoorPalette =
    NoorPalettes.firstOrNull { it.id == id } ?: NoorPalettes.first()

/** Font-size steps from Settings: small / medium / large / extra-large. */
enum class NoorFontSize(val scale: Float) {
    SMALL(0.85f),
    MEDIUM(1.0f),
    LARGE(1.15f),
    XLARGE(1.3f);

    companion object {
        fun fromId(id: String): NoorFontSize = when (id) {
            "s" -> SMALL
            "m" -> MEDIUM
            "l" -> LARGE
            "xl" -> XLARGE
            else -> MEDIUM
        }
    }

    val id: String
        get() = when (this) {
            SMALL -> "s"
            MEDIUM -> "m"
            LARGE -> "l"
            XLARGE -> "xl"
        }
}
