package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieDrawable
import com.airbnb.lottie.RenderMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppLoadingTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun loadingResourceIsCompleteAndSelfContained() {
        val clip = checkNotNull(LottieCompositionFactory.fromRawResSync(context, R.raw.loading).value)
        assertEquals(4, clip.layers.size)
        assertTrue(clip.images.isEmpty())
        assertTrue(clip.duration in 950f..1100f)
        assertEquals(clip.bounds.width(), clip.bounds.height())
    }

    @Test fun animationRendersDifferentVisibleFrames() {
        val clip = checkNotNull(LottieCompositionFactory.fromRawResSync(context, R.raw.loading).value)
        val drawable = LottieDrawable().apply {
            setRenderMode(RenderMode.SOFTWARE)
            setComposition(clip)
            setBounds(0, 0, 240, 240)
        }
        fun frame(fraction: Float): IntArray {
            val bitmap = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
            drawable.progress = fraction
            drawable.draw(Canvas(bitmap))
            val pixels = IntArray(240 * 240)
            bitmap.getPixels(pixels, 0, 240, 0, 0, 240, 240)
            bitmap.recycle()
            assertTrue(pixels.count { it ushr 24 > 200 } > 3000)
            return pixels
        }
        val opening = frame(0f)
        val middle = frame(0.49f)
        assertTrue(opening.indices.count { opening[it] != middle[it] } > 3000)
    }
}
