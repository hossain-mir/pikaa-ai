package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

// VDPAI Signature Royal Blue & Sky Cyan Accents
val VdpaiRoyalBlue = Color(0xFF0D6EFD)
val VdpaiRoyalBlueDeep = Color(0xFF0A53C7)
val VdpaiSkyCyan = Color(0xFF00A8FF)
val VdpaiSoftBlueTint = Color(0xFFEBF2FF)
val VdpaiFollowUpPill = Color(0xFFDCE8FF)
val VdpaiNavyText = Color(0xFF0F1B3D)
val VdpaiSlateText = Color(0xFF5B6B8A)
val VdpaiIceWhite = Color(0xFFF6F9FF)
val VdpaiIceMist = Color(0xFFEEF4FF)
val VdpaiOnlineGreen = Color(0xFF16A34A)

// Clean, Professional Accent Colors (Backward-compatible aliases mapped to VDPAI palette)
val PikaaCyan = Color(0xFF0D6EFD)
val PikaaCyanGlow = Color(0xFF38BDF8)
val PikaaBlue = Color(0xFF0D6EFD)
val PikaaMint = Color(0xFF00A8FF)

val PikaaOnlineGreen = Color(0xFF16A34A)
val PikaaListeningPulse = Color(0xFF0D6EFD)

val RawDarkBackground = Color(0xFF0B1020)
val RawDarkSurface = Color(0xFF131B31)
val RawWhite = Color(0xFFFFFFFF)
val RawBlack = Color(0xFF000000)

// Dynamic Theme Adaptive Colors:
val PikaaTextPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.primaryText

val PikaaTextSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.secondaryText

val PikaaTextDim: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.hintText

val PikaaPrimaryText: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.primaryText

val PikaaSecondaryText: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.secondaryText

val PikaaHintText: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.hintText

val PikaaIconColor: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.iconColor

val PikaaInputText: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.inputText

val PikaaInputHint: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.inputHint

val PikaaCardText: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.cardText

val PikaaButtonText: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.buttonText

val PikaaBgDark: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.background

val PikaaSurfaceDark: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.surface

val PikaaCardDark: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.card

val PikaaBubbleUser: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.bubbleUser

val PikaaBubblePikaa: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.bubblePikaa

val PikaaBorderDark: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.border

val PikaaBorderCyan: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.borderCyan

// Light Theme Specific Palettes
val PikaaCyanLight = Color(0xFF0D6EFD)
val PikaaBlueLight = Color(0xFF0A53C7)
val PikaaMintLight = Color(0xFF00A8FF)

val PikaaBgLight = Color(0xFFF6F9FF)
val PikaaSurfaceLight = Color(0xFFFFFFFF)
val PikaaCardLight = Color(0xFFFFFFFF)
val PikaaBubbleUserLight = Color(0xFF0D6EFD)
val PikaaBubblePikaaLight = Color(0xFFEEF1F7)
val PikaaBorderLight = Color(0xFFE4ECF7)
val PikaaBorderCyanLight = Color(0xFF0D6EFD)

val PikaaTextPrimaryLight = Color(0xFF0F1B3D)
val PikaaTextSecondaryLight = Color(0xFF475569)
val PikaaTextDimLight = Color(0xFF64748B)

// Backward-compatible Aliases mapped cleanly to VDPAI Royal Blue system
val HumeiraCyan = Color(0xFF0D6EFD)
val HumeiraCyanGlow = Color(0xFF38BDF8)
val HumeiraBlue = Color(0xFF0D6EFD)
val HumeiraMint = Color(0xFF00A8FF)
val HumeiraOnlineGreen = Color(0xFF16A34A)
val HumeiraListeningPulse = Color(0xFF0D6EFD)

val HumeiraPurple = Color(0xFF0D6EFD)
val HumeiraPurpleNeon = Color(0xFF0D6EFD)
val HumeiraPurpleLight = Color(0xFF3B82F6)
val HumeiraPurpleGlow = Color(0xFF0D6EFD)
val HumeiraPurpleDeep = Color(0xFF0A53C7)
val HumeiraVioletNeon = Color(0xFF0D6EFD)
val HumeiraAmber = Color(0xFFF59E0B)

// Theme-Adaptive Container & Border Aliases (Prevent dark-on-dark or white-on-white bleed)
val VdpaiInsetSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.insetSurface

val VdpaiAccentText: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.accentText

val HumeiraPurpleDark: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.insetSurface

val HumeiraPurpleGlassBg: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.insetSurface

val HumeiraPurpleBorder: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.border

val HumeiraBlackDeep: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.background

val HumeiraSurfaceGlass: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.surface

val HumeiraTextPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.primaryText

val HumeiraTextSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.secondaryText

val HumeiraTextDim: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.hintText

val HumeiraPrimaryText: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.primaryText

val HumeiraSecondaryText: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.secondaryText

val HumeiraHintText: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.hintText

val HumeiraIconColor: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.iconColor

val HumeiraInputText: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.inputText

val HumeiraInputHint: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.inputHint

val HumeiraCardText: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.cardText

val HumeiraButtonText: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.buttonText

val HumeiraBgDark: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.background

val HumeiraSurfaceDark: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.surface

val HumeiraCardDark: Color
    @Composable
    @ReadOnlyComposable
    get() = PikaaTheme.colors.card
