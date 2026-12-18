package ca.ilianokokoro.umihi.music.models.enums

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT;

    companion object {
        fun fromString(value: String): ThemeMode {
            return entries.first { it.name.equals(value, ignoreCase = true) }
        }
    }
}

@Composable
fun ThemeMode?.isDark(): Boolean = when (this) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    else -> isSystemInDarkTheme()
}