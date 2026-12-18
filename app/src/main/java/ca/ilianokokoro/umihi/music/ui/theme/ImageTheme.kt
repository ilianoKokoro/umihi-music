package ca.ilianokokoro.umihi.music.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import ca.ilianokokoro.umihi.music.core.Constants
import ca.ilianokokoro.umihi.music.core.cache.CoilImageLoader
import ca.ilianokokoro.umihi.music.models.enums.ThemeMode
import ca.ilianokokoro.umihi.music.models.enums.isDark
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.kmpalette.generatePalette
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.DynamicMaterialTheme
import com.materialkolor.palette.themeColorOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val ARTWORK_SAMPLE_SIZE = 96


@Composable
fun AdaptivePlayerTheme(
    color: Color?,
    theme: ThemeMode,
    content: @Composable () -> Unit
) {
    val base = MaterialTheme.colorScheme

    DynamicMaterialTheme(
        seedColor = color ?: base.primary,
        isDark = theme.isDark(),
        style = PaletteStyle.TonalSpot, // TODO try Vibrant or Expressive
        animate = true,
        animationSpec = tween(
            Constants.Animation.COLOR_FADE_DURATION,
            easing = FastOutSlowInEasing
        ),
        content = content,
    )
}

@Composable
fun rememberArtworkColor(artworkUri: String?): Color? {
    val context = LocalContext.current.applicationContext

    val seed by produceState<Color?>(initialValue = null, key1 = artworkUri) {
        value = if (artworkUri.isNullOrBlank()) {
            null
        } else {
            val request = ImageRequest.Builder(context)
                .data(artworkUri)
                .size(ARTWORK_SAMPLE_SIZE)
                .allowHardware(false)
                .build()

            val result = CoilImageLoader.get(context).execute(request) as? SuccessResult
            val image = result?.image?.toBitmap()?.asImageBitmap()

            withContext(Dispatchers.Default) {
                image?.generatePalette()?.themeColorOrNull()
            }
        }
    }

    return seed
}

fun getAdaptiveBackground(scheme: ColorScheme): Brush =
// TODO play around to see what looks good
//    Brush.verticalGradient(
//        0f to scheme.surfaceContainerHighest,
//        0.45f to scheme.surfaceContainerLow,
//        1f to scheme.surface,
//    )
    SolidColor(scheme.surface)
