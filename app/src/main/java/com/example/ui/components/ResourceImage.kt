package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// The logo and sign-in artwork have fixed resources and their own display bounds.
private val artwork = object : LruCache<Int, ImageBitmap>(6 * 1024 * 1024) {
    override fun sizeOf(key: Int, value: ImageBitmap) = value.width * value.height * 4
}

@Composable
internal fun ResourceImage(id: Int, contentDescription: String?, modifier: Modifier, contentScale: ContentScale) {
    val resources = LocalContext.current.applicationContext.resources
    val bitmap by produceState(artwork.get(id), id) {
        if (value == null) value = withContext(Dispatchers.IO) {
            val maxSide = if (id == R.drawable.ic_hisabkhata_logo) 192 else 1280
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true; inScaled = false }
            BitmapFactory.decodeResource(resources, id, options)
            options.inJustDecodeBounds = false
            options.inSampleSize = 1
            while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > maxSide) {
                options.inSampleSize *= 2
            }
            BitmapFactory.decodeResource(resources, id, options)?.asImageBitmap()?.also { artwork.put(id, it) }
        }
    }
    val image = bitmap
    if (image == null) Spacer(modifier)
    else Image(bitmap = image, contentDescription = contentDescription, modifier = modifier, contentScale = contentScale)
}
