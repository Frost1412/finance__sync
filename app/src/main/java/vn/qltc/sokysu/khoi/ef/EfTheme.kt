package vn.qltc.sokysu.khoi.ef

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import vn.qltc.sokysu.LocalAppMotion
import vn.qltc.sokysu.LocalScenery
import vn.qltc.sokysu.R
import vn.qltc.sokysu.khoi.BlockScenery

/**
 * Endfield UI Kit for Compose. Values come from `endfield-ds-v2/css/tokens.css`; names follow its `--ef-*` roles.
 *
 * Wrap the app in [EfTheme] once, then read [Ef].colors, [Ef].motion and [Ef].strings; type and sizes are the plain
 * objects [EfType], [EfFill] and [EfSpace] because they are the same on both surfaces.
 */
@Composable
fun EfTheme(dark: Boolean, strings: EfStrings = EfStrings.Vietnamese, content: @Composable () -> Unit) {
    val context = LocalContext.current
    // The system setting that removes animations. Compose already shortens its own tweens by it; loops and sweeps ask here.
    fun animationsOff() = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    var still by remember { mutableStateOf(animationsOff()) }
    LifecycleResumeEffect(context) {
        still = animationsOff()
        onPauseOrDispose {}
    }
    val motion = if (LocalAppMotion.current?.let { it.scaleFactor == 0f } ?: still) EfMotion.Still else EfMotion.Normal
    CompositionLocalProvider(LocalEfMotion provides motion, LocalEfStrings provides strings, LocalScenery provides BlockScenery) {
        EfSurface(dark, content)
    }
}

/** Switches only the surface: a dark sheet on a light screen, a paper dialog on a dark one. */
@Composable
fun EfSurface(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) EfColors.Dark else EfColors.Light
    MaterialTheme(colorScheme = remember(colors) { colors.material() }) {
        CompositionLocalProvider(
            LocalEfColors provides colors, LocalContentColor provides colors.text, LocalTextStyle provides EfType.ui, content = content,
        )
    }
}

object Ef {
    val colors: EfColors @Composable @ReadOnlyComposable get() = LocalEfColors.current
    val motion: EfMotion @Composable @ReadOnlyComposable get() = LocalEfMotion.current
    val strings: EfStrings @Composable @ReadOnlyComposable get() = LocalEfStrings.current
}

private val LocalEfColors = staticCompositionLocalOf { EfColors.Dark }
private val LocalEfMotion = staticCompositionLocalOf { EfMotion.Normal }
private val LocalEfStrings = staticCompositionLocalOf { EfStrings.Vietnamese }

/** Roles that differ between the two surfaces. */
@Immutable
class EfColors internal constructor(
    val dark: Boolean,
    val canvas: Color, val surface: Color, val surfaceInset: Color,
    val text: Color, val textMuted: Color, val textDisabled: Color, val textLink: Color,
    val border: Color, val borderControl: Color, val focus: Color,
    /** Edge that keeps paper-white and yellow controls apart from a light page; transparent on dark. */
    val controlRim: Color,
    /** Thin gap inside a button's rim. */
    val fillRing: Color,
    val track: Color, val scrim: Color,
    /** One-line bars: a gradient, its hairline, the darker cell at its head and the pressed state. */
    internal val barTop: Color, internal val barBottom: Color, val barRim: Color, val barLead: Color, val barPress: Color,
    /** The one inverted item on a screen: white on dark, black on light. */
    internal val selectedTop: Color, internal val selectedBottom: Color, val selectedText: Color, val selectedMuted: Color,
    val hatch: Color, val contourInk: Color, internal val shadow: Float,
    val successBg: Color, val successText: Color, val warningBg: Color, val warningText: Color,
    val dangerBg: Color, val dangerText: Color, val infoBg: Color, val infoText: Color,
) {
    val bar: Brush = Brush.verticalGradient(listOf(barTop, barBottom))
    val selected: Brush = Brush.verticalGradient(listOf(selectedTop, selectedBottom))

    /** For the few Material parts still in use, such as the date and time pickers. */
    internal fun material() = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = if (dark) EfFill.accent else EfFill.ink, onPrimary = if (dark) EfFill.ink else EfFill.white,
        primaryContainer = EfFill.accent, onPrimaryContainer = EfFill.ink,
        secondary = textMuted, onSecondary = canvas, secondaryContainer = EfFill.accent, onSecondaryContainer = EfFill.ink,
        tertiary = textMuted, tertiaryContainer = EfFill.accent, onTertiaryContainer = EfFill.ink,
        background = canvas, onBackground = text, surface = surface, onSurface = text,
        surfaceVariant = surface, onSurfaceVariant = textMuted, surfaceTint = Color.Transparent,
        surfaceContainerLowest = surface, surfaceContainerLow = surface, surfaceContainer = surface,
        surfaceContainerHigh = surface, surfaceContainerHighest = barTop,
        outline = borderControl, outlineVariant = border, error = dangerText, scrim = Color.Black,
    )

    companion object {
        val Dark = EfColors(
            dark = true,
            canvas = Color(0xFF16191B), surface = Color(0xFF232323), surfaceInset = Color(0xFF131212),
            text = Color(0xFFF2F0F0), textMuted = Color(0xFFB1B1B1), textDisabled = Color(0xFF7D7C7C), textLink = Color(0xFF33C2FF),
            border = Color(0xFF3C3C3C), borderControl = Color(0xFF8F8E8E), focus = Color(0xFFFFFDFD),
            controlRim = Color.Transparent, fillRing = Color(0xFF222222),
            track = Color(0xFF5F5E5E), scrim = Color.Black.copy(.6f),
            barTop = Color(0xFF383B3D), barBottom = Color(0xFF303335), barRim = Color.White.copy(.13f),
            barLead = Color.Black.copy(.3f), barPress = Color(0xFF2C2C2D),
            selectedTop = Color(0xFFFFFDFD), selectedBottom = Color(0xFFEEECEC),
            selectedText = Color(0xFF222222), selectedMuted = Color(0xFF5F5E5E),
            hatch = Color.White.copy(.07f), contourInk = Color.White.copy(.1f), shadow = .3f,
            successBg = Color(0xFF2A3212), successText = Color(0xFFB4D744), warningBg = Color(0xFF3A2C08), warningText = Color(0xFFFFBA03),
            dangerBg = Color(0xFF3D1A1C), dangerText = Color(0xFFFF9494), infoBg = Color(0xFF0F2C3A), infoText = Color(0xFF33C2FF),
        )
        val Light = EfColors(
            dark = false,
            canvas = Color(0xFFDCDADA), surface = Color(0xFFFFFDFD), surfaceInset = Color(0xFFFFFDFD),
            text = Color(0xFF222222), textMuted = Color(0xFF5F5E5E), textDisabled = Color(0xFF8F8E8E), textLink = Color(0xFF00577C),
            border = Color(0xFFD4D2D2), borderControl = Color(0xFF767575), focus = Color(0xFF222222),
            controlRim = Color(0xFF767575), fillRing = Color(0xFF767575),
            track = Color(0xFFA7A6A6), scrim = Color.Black.copy(.5f),
            barTop = Color(0xFFFFFDFD), barBottom = Color(0xFFFFFDFD), barRim = Color.Black.copy(.12f),
            barLead = Color(0xFFEFEDED), barPress = Color(0xFFE0DEDE),
            selectedTop = Color(0xFF2C2C2D), selectedBottom = Color(0xFF2C2C2D),
            selectedText = Color(0xFFF2F0F0), selectedMuted = Color(0xFFB1B1B1),
            hatch = Color.Black.copy(.06f), contourInk = Color.Black.copy(.09f), shadow = .16f,
            successBg = Color(0xFFEEF5D3), successText = Color(0xFF3F5800), warningBg = Color(0xFFFFF1CC), warningText = Color(0xFF7A4D00),
            dangerBg = Color(0xFFFBE3E3), dangerText = Color(0xFF871E24), infoBg = Color(0xFFDFF2FB), infoText = Color(0xFF00577C),
        )
    }
}

/** Fills that stay the same on both surfaces. */
object EfFill {
    val accent = Color(0xFFFFEF00)
    val accentPress = Color(0xFFA89F18)
    /** The large slanted slab: a touch deeper than [accent] so a third of the screen does not glare. */
    val slab = Color(0xFFFFE600)
    val paper = Color(0xFFEEECEC)
    val paperPress = Color(0xFF8C8C8C)
    val grey = Color(0xFF444444)
    val greyPress = Color(0xFF2F2F2F)
    val danger = Color(0xFFDA3538)
    val dangerPress = Color(0xFFAE383A)
    /** Label under a number that has gone over. */
    val dangerDeep = Color(0xFF883030)
    val success = Color(0xFF00D774)
    val warning = Color(0xFFFF9D20)
    val info = Color(0xFF33C2FF)
    val groove = Color(0xFF545353)
    val groovePress = Color(0xFF454444)
    val onGroove = Color(0xFFDCDADA)
    /** Text on yellow and on paper. */
    val ink = Color(0xFF222222)
    val inkMuted = Color(0xFF5F5E5E)
    val white = Color(0xFFFFFDFD)
    val slate = Color(0xFF2C2C2D)
    /** Bottom bar and footers. */
    val band = Color(0xFF0B0C0C)
}

object EfSpace {
    val half = 2.dp; val x1 = 4.dp; val x2 = 8.dp; val x3 = 12.dp; val x4 = 16.dp; val x5 = 24.dp; val x6 = 32.dp; val x7 = 48.dp; val x8 = 64.dp
    /** Side margin of every screen. */
    val gutter = 16.dp
    /** Gap between one-line bars. */
    val bars = 5.dp
    /** Smallest touch target. */
    val touch = 48.dp
}

object EfRadius { val small = 2.dp; val medium = 4.dp }

/** Old things are cut at once, new ones arrive quickly. All zero when the system has animations off. */
@Immutable
class EfMotion private constructor(val press: Int, val move: Int, val frame: Int) {
    val still get() = move == 0

    companion object {
        val EaseOut = CubicBezierEasing(.16f, 1f, .3f, 1f)
        val Normal = EfMotion(80, 180, 320)
        val Still = EfMotion(0, 0, 0)
    }
}

/** The few words components say by themselves, mostly to a screen reader. */
@Immutable
class EfStrings(
    val close: String, val busy: String, val backspace: String, val required: String, val choose: String, val clear: String,
    val info: String, val success: String, val warning: String, val danger: String, val done: String, val today: String,
) {
    companion object {
        val Vietnamese = EfStrings(
            close = "Đóng", busy = "Đang xử lý", backspace = "Xóa một số", required = "Bắt buộc", choose = "Chọn", clear = "Xóa chữ",
            info = "Thông tin", success = "Thành công", warning = "Cảnh báo", danger = "Lỗi", done = "Đã xong", today = "Hôm nay",
        )
        val English = EfStrings(
            close = "Close", busy = "Working", backspace = "Delete a digit", required = "Required", choose = "Choose", clear = "Clear text",
            info = "Information", success = "Success", warning = "Warning", danger = "Error", done = "Done", today = "Today",
        )
    }
}

val EfFont = FontFamily(
    Font(R.font.harmonyos_sans_regular, FontWeight.Normal), Font(R.font.harmonyos_sans_medium, FontWeight.Medium),
    Font(R.font.harmonyos_sans_bold, FontWeight.Bold), Font(R.font.harmonyos_sans_black, FontWeight.Black),
)

/** Where a browser puts the baseline below the middle of a line, in em. Slightly low, which leaves room for Ể and Ỗ. */
internal const val BASELINE_DROP = .3925f

/** One line of HarmonyOS Sans of [size] in a box of [line], both in sp. */
internal fun efStyle(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, spacing: TextUnit = TextUnit.Unspecified): TextStyle {
    val ascent = .928f
    val descent = .244f
    val top = (line / 2f + (BASELINE_DROP - ascent) * size) / (line - (ascent + descent) * size)
    return TextStyle(
        fontFamily = EfFont, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment(top.coerceIn(0f, 1f)), LineHeightStyle.Trim.None),
    )
}

object EfType {
    val caption = efStyle(12, 16)
    val captionStrong = efStyle(12, 16, FontWeight.Medium)
    /** Labels under icons in the bottom bar and the tab rail. */
    val tiny = efStyle(11, 16, FontWeight.Medium)
    /** Default for controls and side notes. */
    val ui = efStyle(14, 20)
    val uiStrong = efStyle(14, 20, FontWeight.Medium)
    /** Name on a one-line bar, and its amount. */
    val bar = efStyle(15, 22)
    val barStrong = efStyle(15, 22, FontWeight.Medium)
    val body = efStyle(16, 24)
    val section = efStyle(16, 24, FontWeight.Medium)
    val subtitle = efStyle(16, 24, FontWeight.Bold)
    /** Screen and sheet names, set in capitals after "//". */
    val screen = efStyle(19, 28, spacing = .02.em)
    val name = efStyle(20, 28)
    val title = efStyle(20, 28, FontWeight.Bold)
    val heading = efStyle(24, 32, FontWeight.Bold)
    val display = efStyle(32, 40, FontWeight.Bold)
    val numeral = efStyle(48, 56, FontWeight.Medium)
    /** Second number of a screen, in the corner of the slab. */
    val figure = efStyle(28, 32, FontWeight.Black, (-.03).em)
}

/** Digits of equal width, for amounts that stand under each other or change in place. */
fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")
