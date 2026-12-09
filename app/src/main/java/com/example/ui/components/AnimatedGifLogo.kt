package com.example.ui.components

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Hardware-accelerated looping animated GIF badge using Android's native ImageDecoder
 * & AnimatedImageDrawable (API 28+), with zero per-frame Compose recompositions and an
 * instant static drawable fallback for API 24-27 or while the first frame decodes.
 */
@Composable
fun AnimatedGifLogo(
    @RawRes gifResId: Int,
    @DrawableRes fallbackResId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var decodedDrawable by remember(gifResId) { mutableStateOf<Drawable?>(null) }

    LaunchedEffect(gifResId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val source = ImageDecoder.createSource(context.resources, gifResId)
                    ImageDecoder.decodeDrawable(source)
                }.getOrNull()
            }
            if (loaded is AnimatedImageDrawable) {
                loaded.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
            }
            decodedDrawable = loaded
        }
    }

    DisposableEffect(decodedDrawable) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            (decodedDrawable as? AnimatedImageDrawable)?.start()
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                (decodedDrawable as? AnimatedImageDrawable)?.stop()
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                adjustViewBounds = false
                clipToOutline = true
                this.contentDescription = contentDescription
                setImageResource(fallbackResId)
            }
        },
        update = { imageView ->
            imageView.contentDescription = contentDescription
            val drawable = decodedDrawable
            if (drawable != null) {
                if (imageView.drawable !== drawable) {
                    imageView.setImageDrawable(drawable)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drawable is AnimatedImageDrawable) {
                    if (!drawable.isRunning) {
                        drawable.start()
                    }
                }
            } else {
                imageView.setImageResource(fallbackResId)
            }
        }
    )
}
