package com.kubukubukuku.shalatguard.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF7C5836),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEADCCB),
    onPrimaryContainer = Color(0xFF2D1C0B),
    secondary = Color(0xFF4F6F52),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6E6D7),
    onSecondaryContainer = Color(0xFF132615),
    tertiary = Color(0xFFA06D3B),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFAF6F0),
    onBackground = Color(0xFF2B2118),
    surface = Color(0xFFFAF6F0),
    onSurface = Color(0xFF2B2118),
    surfaceVariant = Color(0xFFF1E8DC),
    onSurfaceVariant = Color(0xFF6B5B4D),
    outline = Color(0xFFD8CBB9),
    outlineVariant = Color(0xFFE8DDD0),
    error = Color(0xFFA54A32),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF7E1DA),
    onErrorContainer = Color(0xFF561B0D),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFD4B08C),
    onPrimary = Color(0xFF392512),
    primaryContainer = Color(0xFF4B3420),
    onPrimaryContainer = Color(0xFFF5E3CF),
    secondary = Color(0xFF86B38B),
    onSecondary = Color(0xFF142A17),
    secondaryContainer = Color(0xFF263E29),
    onSecondaryContainer = Color(0xFFD7ECD9),
    tertiary = Color(0xFFE2B98A),
    onTertiary = Color(0xFF3D2710),
    background = Color(0xFF1A1511),
    onBackground = Color(0xFFF4EDE3),
    surface = Color(0xFF1A1511),
    onSurface = Color(0xFFF4EDE3),
    surfaceVariant = Color(0xFF28211B),
    onSurfaceVariant = Color(0xFFC5B6A5),
    outline = Color(0xFF4D4034),
    outlineVariant = Color(0xFF362C23),
    error = Color(0xFFF09D84),
    onError = Color(0xFF4A180B),
    errorContainer = Color(0xFF5A2719),
    onErrorContainer = Color(0xFFFCDFD6),
)

private val ShalatTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
)

private val ShalatShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
)

object ShalatSemanticColors {
    @Composable
    fun successColor(): Color =
        if (isSystemInDarkTheme()) Color(0xFF7CC485) else Color(0xFF2E6F40)

    @Composable
    fun successContainerColor(): Color =
        if (isSystemInDarkTheme()) Color(0xFF203424) else Color(0xFFE3F0E5)

    @Composable
    fun warningColor(): Color =
        if (isSystemInDarkTheme()) Color(0xFFE8B474) else Color(0xFF9C5D1A)

    @Composable
    fun warningContainerColor(): Color =
        if (isSystemInDarkTheme()) Color(0xFF3A2A17) else Color(0xFFFAECDA)
}

@Composable
fun ShalatGuardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = ShalatTypography,
        shapes = ShalatShapes,
        content = content,
    )
}
