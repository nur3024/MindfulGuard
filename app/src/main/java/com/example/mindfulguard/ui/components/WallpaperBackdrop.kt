package com.example.mindfulguard.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.mindfulguard.data.PopupBackground
import com.example.mindfulguard.data.PopupCardStyle
import com.example.mindfulguard.data.ThemeConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads a downsampled ImageBitmap from a persisted content URI without blocking the main thread.
 */
@Composable
fun rememberWallpaperBitmap(uriString: String?): ImageBitmap? {
    val context = LocalContext.current
    val state = produceState<ImageBitmap?>(initialValue = null, key1 = uriString) {
        value = if (uriString.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                decodeSampledBitmap(context, uriString, maxDim = 1080)
            }
        }
    }
    return state.value
}

private fun decodeSampledBitmap(context: Context, uriString: String, maxDim: Int): ImageBitmap? {
    return runCatching {
        val uri = Uri.parse(uriString)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (maxSide > 0 && maxSide / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)?.asImageBitmap()
        }
    }.getOrNull()
}

@Composable
fun ThemeBackdropBox(
    theme: ThemeConfig,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val wallpaperBitmap = if (theme.background == PopupBackground.CUSTOM_GALLERY) {
        rememberWallpaperBitmap(theme.customWallpaperUri)
    } else {
        null
    }

    Box(modifier = modifier.background(themeBackdropBrush(theme))) {
        if (wallpaperBitmap != null) {
            Image(
                bitmap = wallpaperBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.45f))
            )
        }
        content()
    }
}

@Composable
fun themeBackdropBrush(theme: ThemeConfig): Brush = when (theme.background) {
    PopupBackground.MATERIAL_YOU -> Brush.verticalGradient(
        listOf(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), MaterialTheme.colorScheme.background)
    )
    PopupBackground.OLED_BLACK -> Brush.verticalGradient(listOf(Color.Black, Color(0xFF060606)))
    PopupBackground.FROSTED_BLUR -> Brush.verticalGradient(
        listOf(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.surfaceContainerHigh)
    )
    PopupBackground.CUSTOM_GALLERY -> Brush.verticalGradient(listOf(Color(0xFF28423B), Color(0xFF141E1B)))
}

fun ThemeConfig.cardShape(): Shape = when (card) {
    PopupCardStyle.MINIMAL_FLAT -> RoundedCornerShape(16.dp)
    PopupCardStyle.ELEVATED_PILL -> RoundedCornerShape(30.dp)
    PopupCardStyle.OUTLINED_GLASS -> RoundedCornerShape(22.dp)
}

@Composable
fun ThemeConfig.cardContainerColor(isDarkBackdrop: Boolean): Color = when (card) {
    PopupCardStyle.OUTLINED_GLASS -> if (isDarkBackdrop) {
        Color(0xCC181C1A)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
    }
    PopupCardStyle.MINIMAL_FLAT -> if (isDarkBackdrop) Color(0xFF141615) else MaterialTheme.colorScheme.surface
    PopupCardStyle.ELEVATED_PILL -> if (isDarkBackdrop) Color(0xFF1B1F1D) else MaterialTheme.colorScheme.surfaceContainerHigh
}

@Composable
fun ThemeConfig.cardBorder(isDarkBackdrop: Boolean): BorderStroke? = when (card) {
    PopupCardStyle.OUTLINED_GLASS -> BorderStroke(
        width = 1.dp,
        color = if (isDarkBackdrop) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.outlineVariant
    )
    else -> null
}
