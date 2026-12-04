package id.mybuku.app.rak

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import id.mybuku.app.R

/** Colors of the Rak screen (palettes Gambut Terang and Gambut Pekat from the rak_v3 mockup). */
@Immutable
data class RakColors(
    val bg: Color,
    val card: Color,
    val accent: Color,
    val text: Color,
    val muted: Color,
    val line: Color,
    val track: Color,
    val error: Color,
    val navBg: Color,
    val navText: Color,
    val navIcon: Color,
    val buttonBg: Color,
    val buttonText: Color,
    val glow: Color,
    val highlight: Color,
    val chip: Color,
)

val RakLightColors = RakColors(
    bg = Color(0xFFF4E6D3),
    card = Color(0xFFE8D2B6),
    accent = Color(0xFFC65A12),
    text = Color(0xFF3A2415),
    muted = Color(0xFF6B4E37),
    line = Color(0xFFDCC6A6),
    track = Color(0xFFE0C9AA),
    error = Color(0xFFA32D2D),
    navBg = Color(0xFF3A2415),
    navText = Color(0xFFF4E6D3),
    navIcon = Color(0xFFDCC6A6),
    buttonBg = Color(0xFF3A2415),
    buttonText = Color(0xFFF4E6D3),
    glow = Color.White.copy(alpha = 0.4f),
    highlight = Color.White.copy(alpha = 0.5f),
    chip = Color.White.copy(alpha = 0.14f),
)

val RakDarkColors = RakColors(
    bg = Color(0xFF1C120B),
    card = Color(0xFF2A1B11),
    accent = Color(0xFFE2711D),
    text = Color(0xFFF3E3D0),
    muted = Color(0xFFA58B72),
    line = Color(0xFF3A281B),
    track = Color(0xFF3A281B),
    error = Color(0xFFF09595),
    navBg = Color(0xFFF3E3D0),
    navText = Color(0xFF1C120B),
    navIcon = Color(0xFF7A5F47),
    buttonBg = Color(0xFFE2711D),
    buttonText = Color(0xFF1C120B),
    glow = Color.White.copy(alpha = 0.05f),
    highlight = Color.White.copy(alpha = 0.07f),
    chip = Color.Black.copy(alpha = 0.10f),
)

val LocalRakColors = staticCompositionLocalOf { RakLightColors }

// Titles use Newsreader Medium (bundled in res/font, Latin letters). Letters outside that set,
// such as Arabic, fall back to the system font automatically.
// Small labels should use IBM Plex Mono like the mockup, but that font file is not bundled yet,
// so system monospace is used. To switch: add the file to res/font and change RakMono.
val RakSerif: FontFamily = FontFamily(Font(R.font.newsreader_medium, FontWeight.Medium))
val RakMono: FontFamily = FontFamily.Monospace

val CoverTextColor = Color(0xFFF4E6D3)

private val coverPalette = listOf(
    Color(0xFF2F78A8),
    Color(0xFFC9805E),
    Color(0xFF3A2A20),
    Color(0xFF7FA0C8),
    Color(0xFF8C3F10),
    Color(0xFFB8863F),
    Color(0xFF4A3A2C),
    Color(0xFF6F7F5B),
)

/** A stable plain cover color for a book, based on its title. */
fun coverColorFor(title: String): Color {
    val index = (title.hashCode() and 0x7FFFFFFF) % coverPalette.size
    return coverPalette[index]
}

/** The big letter shown on a plain cover. */
fun coverLetter(title: String): String {
    val letter = title.firstOrNull { it.isLetterOrDigit() } ?: return "?"
    return letter.uppercaseChar().toString()
}
