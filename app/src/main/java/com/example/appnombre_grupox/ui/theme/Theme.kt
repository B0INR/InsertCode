package com.example.appnombre_grupox.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun InsertCodeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF98BFFF), onPrimary = Color(0xFF002B5D),
            secondary = Color(0xFF4CDEAD), surface = Color(0xFF101A30),
            background = Color(0xFF080E20), surfaceVariant = Color(0xFF1B2C45),
            onSurface = Color(0xFFF1F5FF), onBackground = Color(0xFFF1F5FF),
            error = Color(0xFFFFABA8)
        ), typography = Typography, content = content
    )
}
