package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Immutable
data class GuardhouseColors(
  val allowed: Color,
  val allowedContainer: Color,
  val onAllowedContainer: Color,
  val alert: Color,
  val alertContainer: Color,
  val onAlertContainer: Color,
  val vip: Color,
  val vipContainer: Color,
  val onVipContainer: Color,
  val guest: Color,
  val guestContainer: Color,
  val onGuestContainer: Color,
  val iranFlagBlue: Color,
  val iranFlagGreen: Color,
  val iranFlagRed: Color,
  val plateBorder: Color,
)

private val DefaultGuardhouseColors =
  GuardhouseColors(
    allowed = AllowedEmerald,
    allowedContainer = AllowedEmeraldContainer,
    onAllowedContainer = AllowedEmeraldOnContainer,
    alert = AlertCrimson,
    alertContainer = AlertCrimsonContainer,
    onAlertContainer = AlertCrimsonOnContainer,
    vip = VipViolet,
    vipContainer = VipVioletContainer,
    onVipContainer = VipVioletOnContainer,
    guest = GuestAmber,
    guestContainer = GuestAmberContainer,
    onGuestContainer = GuestAmberOnContainer,
    iranFlagBlue = IranFlagBlue,
    iranFlagGreen = IranFlagGreen,
    iranFlagRed = IranFlagRed,
    plateBorder = PlateBorderDark,
  )

val LocalGuardhouseColors = staticCompositionLocalOf { DefaultGuardhouseColors }

private val DarkGuardhouseScheme =
  darkColorScheme(
    primary = ScanCyan,
    onPrimary = Color(0xFF041C2B),
    primaryContainer = ScanCyanContainer,
    onPrimaryContainer = ScanCyanOnContainer,
    secondary = AllowedEmerald,
    onSecondary = Color(0xFF022C22),
    secondaryContainer = AllowedEmeraldContainer,
    onSecondaryContainer = AllowedEmeraldOnContainer,
    tertiary = GuestAmber,
    onTertiary = Color(0xFF2B1700),
    tertiaryContainer = GuestAmberContainer,
    onTertiaryContainer = GuestAmberOnContainer,
    error = AlertCrimson,
    onError = Color(0xFFFFFFFF),
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = AlertCrimsonOnContainer,
    background = GuardObsidian,
    onBackground = TextPrimary,
    surface = GuardSlate,
    onSurface = TextPrimary,
    surfaceVariant = GuardSlateElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = GuardObsidian,
    surfaceContainerLow = GuardSlate,
    surfaceContainer = GuardSlateElevated,
    surfaceContainerHigh = GuardSlateHighest,
    outline = GuardOutline,
    outlineVariant = GuardOutlineSubtle,
  )

private val AppShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

object PelakYarThemeTokens {
  val colors: GuardhouseColors
    @Composable get() = LocalGuardhouseColors.current
}

@Composable
fun PelakYarTheme(content: @Composable () -> Unit) {
  CompositionLocalProvider(
    LocalGuardhouseColors provides DefaultGuardhouseColors,
    LocalLayoutDirection provides LayoutDirection.Rtl,
  ) {
    MaterialTheme(
      colorScheme = DarkGuardhouseScheme,
      typography = Typography,
      shapes = AppShapes,
      content = content,
    )
  }
}
