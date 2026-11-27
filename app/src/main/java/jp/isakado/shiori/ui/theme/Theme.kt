package jp.isakado.shiori.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val ShioriColors = lightColorScheme()

@Composable
fun ShioriTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ShioriColors,
        content = content,
    )
}
