package com.example.pikiew.v2.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val light = lightColorScheme(
    primary = Color(0xFF0E6945),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4F0DF),
    onPrimaryContainer = Color(0xFF172820),
    secondary = Color(0xFF456352),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4F0DF),
    onSecondaryContainer = Color(0xFF172820),
    background = Color(0xFFF6F7F2),
    onBackground = Color(0xFF172820),
    surface = Color.White,
    onSurface = Color(0xFF172820),
    surfaceVariant = Color(0xFFE7ECE5),
    onSurfaceVariant = Color(0xFF45574C),
    outline = Color(0xFF74877A),
    outlineVariant = Color(0xFFCCD9D0)
)

private val dark = darkColorScheme(
    primary = Color(0xFF79D6A0),
    onPrimary = Color(0xFF103C27),
    primaryContainer = Color(0xFF244C36),
    onPrimaryContainer = Color(0xFFF1F6F2),
    secondary = Color(0xFFA8C9B4),
    onSecondary = Color(0xFF172820),
    secondaryContainer = Color(0xFF244C36),
    onSecondaryContainer = Color(0xFFF1F6F2),
    background = Color(0xFF111814),
    onBackground = Color(0xFFF1F6F2),
    surface = Color(0xFF1C2922),
    onSurface = Color(0xFFF1F6F2),
    surfaceVariant = Color(0xFF2A3930),
    onSurfaceVariant = Color(0xFFB5C7BA),
    outline = Color(0xFF81968A),
    outlineVariant = Color(0xFF43584A)
)

@Composable
fun PikiewV2Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) dark else light,
        content = content
    )
}
