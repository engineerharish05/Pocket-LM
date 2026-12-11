package com.engineerharish.openpocket.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Neubrutalist design tokens, same as the Claude Design mock. */
object Neo {
    val Page = Color(0xFFF4E8CC)    // cream page
    val Card = Color(0xFFFFF6E0)    // lighter cream for cards (no white anywhere)
    val Ink = Color(0xFF111111)
    val InkSoft = Color(0xFF5A5242)
    val Line = Color(0xFFE6D6AE)
    val Yellow = Color(0xFFFFD43B)  // actions
    val Blue = Color(0xFF7AA2FF)    // your messages
    val Green = Color(0xFF8EE08E)
    val Pink = Color(0xFFFF9EC7)
    val Red = Color(0xFFFF7A6B)

    val Border = 3.dp
    val Shadow = 4.dp
    val Radius = 14.dp
}

private val AppTypography = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.Black, fontSize = 30.sp, lineHeight = 34.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = 1.sp,
    ),
)

@Composable
fun OpenPocketTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Neo.Ink,
            onPrimary = Neo.Card,
            secondary = Neo.Yellow,
            onSecondary = Neo.Ink,
            background = Neo.Page,
            onBackground = Neo.Ink,
            surface = Neo.Card,
            onSurface = Neo.Ink,
            surfaceContainerHigh = Neo.Card,
        ),
        typography = AppTypography,
        content = content,
    )
}
