package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.domain.model.AccentPalette
import com.example.domain.model.AppThemeMode

data class SemanticColors(
    val income: Color,
    val incomeBg: Color,
    val expense: Color,
    val expenseBg: Color,
    val transfer: Color,
    val transferBg: Color,
    val warning: Color,
    val warningBg: Color
)

val LocalSemanticColors = staticCompositionLocalOf {
    SemanticColors(
        income = IncomeGreenLight,
        incomeBg = IncomeGreenBgLight,
        expense = ExpenseRedLight,
        expenseBg = ExpenseRedBgLight,
        transfer = TransferBlueLight,
        transferBg = TransferBlueBgLight,
        warning = WarningOrangeLight,
        warningBg = WarningOrangeBgLight
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HamedNoteTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    accentPalette: AccentPalette = AccentPalette.DEEP_TEAL,
    fontScaleMultiplier: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val primary = Color(accentPalette.primaryHex)
    val secondary = Color(accentPalette.secondaryHex)

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = secondary,
            onPrimary = Color(0xFF062028),
            primaryContainer = primary.copy(alpha = 0.32f),
            onPrimaryContainer = Color(0xFFD5EFF5),
            secondary = Color(0xFFE09F3E),
            onSecondary = Color(0xFF281800),
            background = DeepBackgroundDark,
            onBackground = Color(0xFFEAF0F2),
            surface = DeepSurfaceDark,
            onSurface = Color(0xFFEAF0F2),
            surfaceVariant = DeepSurfaceVariantDark,
            onSurfaceVariant = Color(0xFFADC0C6),
            outline = Color(0xFF3E5058),
            error = ExpenseRedDark
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.12f),
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondary.copy(alpha = 0.13f),
            onSecondaryContainer = secondary,
            tertiary = Color(0xFFC87D32),
            background = WarmBackgroundLight,
            onBackground = Color(0xFF172429),
            surface = WarmSurfaceLight,
            onSurface = Color(0xFF172429),
            surfaceVariant = WarmSurfaceVariantLight,
            onSurfaceVariant = Color(0xFF4F6268),
            outline = Color(0xFFCFD8DC),
            error = ExpenseRedLight
        )
    }

    val semantic = if (isDark) {
        SemanticColors(
            income = IncomeGreenDark,
            incomeBg = IncomeGreenBgDark,
            expense = ExpenseRedDark,
            expenseBg = ExpenseRedBgDark,
            transfer = TransferBlueDark,
            transferBg = TransferBlueBgDark,
            warning = WarningOrangeDark,
            warningBg = WarningOrangeBgDark
        )
    } else {
        SemanticColors(
            income = IncomeGreenLight,
            incomeBg = IncomeGreenBgLight,
            expense = ExpenseRedLight,
            expenseBg = ExpenseRedBgLight,
            transfer = TransferBlueLight,
            transferBg = TransferBlueBgLight,
            warning = WarningOrangeLight,
            warningBg = WarningOrangeBgLight
        )
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalSemanticColors provides semantic
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildHamedNoteTypography(fontScaleMultiplier),
            shapes = AppShapes,
            content = content
        )
    }
}
