package com.mizan.budget.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.mizan.budget.R
import com.mizan.budget.data.onboarding.CountryProfiles
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

val BricolageGrotesque = FontFamily(
    Font(R.font.bricolage_grotesque_500, FontWeight.Medium),
    Font(R.font.bricolage_grotesque_600, FontWeight.SemiBold),
    Font(R.font.bricolage_grotesque_700, FontWeight.Bold),
    Font(R.font.bricolage_grotesque_800, FontWeight.ExtraBold)
)

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans_400, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_500, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_600, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_700, FontWeight.Bold)
)

const val TabularFeatureSettings = "tnum, lnum"

val MizanTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = TabularFeatureSettings
    ),
    displayMedium = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = TabularFeatureSettings
    ),
    displaySmall = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = TabularFeatureSettings
    ),
    headlineSmall = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.15.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.15.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 10.5.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.3.sp
    )
)

val MizanShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/** Android 16 Expressive segmented list corner geometry (outer 24dp, inner seams 8dp). */
fun segmentedItemShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(8.dp)
}

@Immutable
data class MizanExtendedColors(
    val income: Color,
    val incomeContainer: Color,
    val onIncomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val onExpenseContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val rentVault: Color,
    val rentVaultContainer: Color,
    val onRentVaultContainer: Color,
    val savingsVault: Color,
    val savingsVaultContainer: Color,
    val onSavingsVaultContainer: Color,
    val donutPalette: List<Color>,
    val isDark: Boolean
)

private val LightExtendedColors = MizanExtendedColors(
    income = Color(0xFF0B6B4F),
    incomeContainer = Color(0xFFC8F7DC),
    onIncomeContainer = Color(0xFF002116),
    expense = Color(0xFFB83146),
    expenseContainer = Color(0xFFFFD9DD),
    onExpenseContainer = Color(0xFF400010),
    warning = Color(0xFF8C5600),
    warningContainer = Color(0xFFFFDEA8),
    onWarningContainer = Color(0xFF2C1700),
    rentVault = Color(0xFF3E52A1),
    rentVaultContainer = Color(0xFFDCE1FF),
    onRentVaultContainer = Color(0xFF0E1D5B),
    savingsVault = Color(0xFF7D3E8A),
    savingsVaultContainer = Color(0xFFF8D8FF),
    onSavingsVaultContainer = Color(0xFF32083D),
    donutPalette = listOf(
        Color(0xFF0B6B4F),
        Color(0xFF3E52A1),
        Color(0xFFB84B1D),
        Color(0xFF7D3E8A),
        Color(0xFF9C6500),
        Color(0xFFB83146),
        Color(0xFF006874),
        Color(0xFF546524)
    ),
    isDark = false
)

private val DarkExtendedColors = MizanExtendedColors(
    income = Color(0xFF7ADBA9),
    incomeContainer = Color(0xFF0E4D37),
    onIncomeContainer = Color(0xFFC8F7DC),
    expense = Color(0xFFFFB2BC),
    expenseContainer = Color(0xFF7A182B),
    onExpenseContainer = Color(0xFFFFD9DD),
    warning = Color(0xFFFFC86B),
    warningContainer = Color(0xFF633D00),
    onWarningContainer = Color(0xFFFFDEA8),
    rentVault = Color(0xFFB6C4FF),
    rentVaultContainer = Color(0xFF283A7E),
    onRentVaultContainer = Color(0xFFDCE1FF),
    savingsVault = Color(0xFFEAB3F8),
    savingsVaultContainer = Color(0xFF5B2467),
    onSavingsVaultContainer = Color(0xFFF8D8FF),
    donutPalette = listOf(
        Color(0xFF7ADBA9),
        Color(0xFFB6C4FF),
        Color(0xFFFFB594),
        Color(0xFFEAB3F8),
        Color(0xFFFFC86B),
        Color(0xFFFFB2BC),
        Color(0xFF76D6E4),
        Color(0xFFB9CF7E)
    ),
    isDark = true
)

private val MizanLightColorScheme = lightColorScheme(
    primary = Color(0xFF0B6B4F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB3F2D2),
    onPrimaryContainer = Color(0xFF002116),
    secondary = Color(0xFF3E52A1),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE1FF),
    onSecondaryContainer = Color(0xFF0E1D5B),
    tertiary = Color(0xFFA64419),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDBCB),
    onTertiaryContainer = Color(0xFF381100),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF6F7F2),
    onBackground = Color(0xFF161D19),
    surface = Color(0xFFF6F7F2),
    onSurface = Color(0xFF161D19),
    surfaceVariant = Color(0xFFE3E6DE),
    onSurfaceVariant = Color(0xFF414A44),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F2EC),
    surfaceContainer = Color(0xFFEAECE5),
    surfaceContainerHigh = Color(0xFFE3E6DE),
    surfaceContainerHighest = Color(0xFFDCE0D7),
    outline = Color(0xFF707A73),
    outlineVariant = Color(0xFFC1C9C2),
    inverseSurface = Color(0xFF2B322D),
    inverseOnSurface = Color(0xFFEDF1EB),
    inversePrimary = Color(0xFF7ADBA9)
)

private val MizanDarkColorScheme = darkColorScheme(
    primary = Color(0xFF7ADBA9),
    onPrimary = Color(0xFF003826),
    primaryContainer = Color(0xFF0A503B),
    onPrimaryContainer = Color(0xFFB3F2D2),
    secondary = Color(0xFFB6C4FF),
    onSecondary = Color(0xFF12266E),
    secondaryContainer = Color(0xFF283A7E),
    onSecondaryContainer = Color(0xFFDCE1FF),
    tertiary = Color(0xFFFFB594),
    onTertiary = Color(0xFF541D00),
    tertiaryContainer = Color(0xFF772D09),
    onTertiaryContainer = Color(0xFFFFDBCB),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF101412),
    onBackground = Color(0xFFE3E9E4),
    surface = Color(0xFF101412),
    onSurface = Color(0xFFE3E9E4),
    surfaceVariant = Color(0xFF252C28),
    onSurfaceVariant = Color(0xFFBFC9C2),
    surfaceContainerLowest = Color(0xFF0B0F0D),
    surfaceContainerLow = Color(0xFF171C19),
    surfaceContainer = Color(0xFF1C221F),
    surfaceContainerHigh = Color(0xFF252C28),
    surfaceContainerHighest = Color(0xFF303833),
    outline = Color(0xFF8A948D),
    outlineVariant = Color(0xFF3E4742),
    inverseSurface = Color(0xFFE3E9E4),
    inverseOnSurface = Color(0xFF161D19),
    inversePrimary = Color(0xFF0B6B4F)
)

val LocalMizanColors = staticCompositionLocalOf { LightExtendedColors }

val MaterialTheme.mizanColors: MizanExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalMizanColors.current

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MizanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> MizanDarkColorScheme
        else -> MizanLightColorScheme
    }
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalMizanColors provides extended) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = MizanShapes,
            typography = MizanTypography,
            content = content
        )
    }
}

/** Curated swatch palette for user-created spaces and categories (WCAG-safe container pairing). */
val MizanAccentSwatches: List<Long> = listOf(
    0xFF0B6B4F,
    0xFF3E52A1,
    0xFFA64419,
    0xFF7D3E8A,
    0xFF9C6500,
    0xFFB83146,
    0xFF006874,
    0xFF546524
)

fun formatEgpNumber(amount: Double): String {
    val safe = if (amount.isFinite()) amount else 0.0
    val hasFraction = abs(safe - floor(safe)) > 0.005
    val nf = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = if (hasFraction) 2 else 0
        maximumFractionDigits = if (hasFraction) 2 else 0
    }
    return nf.format(safe)
}

fun formatEgp(amount: Double, includeSign: Boolean = false): String {
    val safe = if (amount.isFinite()) amount else 0.0
    val prefix = when {
        safe < -0.005 -> "-EGP "
        includeSign && safe > 0.005 -> "+EGP "
        else -> "EGP "
    }
    return "$prefix${formatEgpNumber(abs(safe))}"
}

data class CurrencyDisplay(
    val code: String = "EGP",
    val symbol: String = "EGP",
    val isPrefix: Boolean = false
)

val LocalCurrency = staticCompositionLocalOf { CurrencyDisplay() }

fun formatMoney(
    amount: Double,
    currencyCode: String = "EGP",
    currencySymbol: String = currencyCode,
    includeSign: Boolean = false
): String {
    val safe = if (amount.isFinite()) amount else 0.0
    val code = currencyCode.trim().ifBlank { "EGP" }
    val sym = currencySymbol.trim().ifBlank { code }
    val isPrefix = CountryProfiles.isPrefixSymbol(code, sym)
    val sign = when {
        safe < -0.005 -> "-"
        includeSign && safe > 0.005 -> "+"
        else -> ""
    }
    val formatted = formatEgpNumber(abs(safe))
    return if (isPrefix && !sym.all { it.isLetter() }) {
        "$sign$sym$formatted"
    } else {
        "$sign$sym $formatted"
    }
}

@Composable
@ReadOnlyComposable
fun formatCurrency(amount: Double, includeSign: Boolean = false): String {
    val cur = LocalCurrency.current
    return formatMoney(amount, cur.code, cur.symbol, includeSign)
}

@Composable
@ReadOnlyComposable
fun activeCurrencySymbol(): String = LocalCurrency.current.symbol

@Composable
@ReadOnlyComposable
fun activeCurrencyCode(): String = LocalCurrency.current.code
