package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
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
        assertEquals(20, clip.layers.size)
        assertEquals(19, clip.layers.count { it.name.startsWith("upload_719ee161-") })
        assertEquals(1, clip.layers.count { it.name == "canvas_fit" })
        assertTrue(clip.images.isEmpty())
        assertEquals(30f, clip.frameRate, 0.01f)
        assertEquals(90f, clip.durationFrames, 0.1f)
        assertTrue(clip.duration in 2990f..3000f)
        assertEquals(500, clip.bounds.width())
        assertEquals(500, clip.bounds.height())
    }

    private fun pixelsOf(draw: (Canvas) -> Unit): IntArray {
        val bitmap = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
        draw(Canvas(bitmap))
        val pixels = IntArray(240 * 240)
        bitmap.getPixels(pixels, 0, 240, 0, 0, 240, 240)
        bitmap.recycle()
        assertTrue(pixels.count { Color.alpha(it) > 200 } > 3000)
        return pixels
    }

    private fun checkBook(pixels: IntArray) {
        val blue = pixels.count { Color.red(it) < 80 && Color.green(it) > 100 && Color.blue(it) > 140 }
        val green = pixels.count { Color.red(it) < 80 && Color.green(it) > 130 && Color.blue(it) < 115 }
        assertTrue("Left page has $blue cyan pixels", blue > 500)
        assertTrue("Right page has $green green pixels", green > 500)
    }

    @Test fun animationRendersDifferentVisibleFrames() {
        val clip = checkNotNull(LottieCompositionFactory.fromRawResSync(context, R.raw.loading).value)
        val drawable = LottieDrawable().apply {
            setRenderMode(RenderMode.SOFTWARE)
            setComposition(clip)
            setBounds(0, 0, 240, 240)
        }
        fun frame(fraction: Float): IntArray {
            drawable.progress = fraction
            return pixelsOf { drawable.draw(it) }
        }
        val opening = frame(0f)
        val middle = frame(48f / 90)
        val pulse = frame(62f / 90)
        val settled = frame(85f / 90)
        checkBook(middle)
        checkBook(settled)
        assertTrue(opening.indices.count { opening[it] != middle[it] } > 3000)
        assertTrue(pulse.indices.count { pulse[it] != settled[it] } > 1000)
    }

    @Test fun logoAndBothAdaptiveLaunchersIncludeTheBookAndBadge() {
        for (id in listOf(R.drawable.ic_hisabkhata_logo, R.mipmap.ic_launcher, R.mipmap.ic_launcher_round)) {
            val logo = checkNotNull(context.getDrawable(id))
            if (id != R.drawable.ic_hisabkhata_logo) assertTrue(logo is AdaptiveIconDrawable)
            logo.setBounds(0, 0, 240, 240)
            val pixels = pixelsOf { logo.draw(it) }
            checkBook(pixels)
            val badge = pixels.indices.filter { it % 240 > 120 && it / 240 in 95..170 }
            assertTrue(badge.count {
                val p = pixels[it]
                Color.red(p) > 210 && Color.green(p) in 100..225 && Color.blue(p) < 95
            } > 350)
            assertTrue(badge.count {
                val p = pixels[it]
                Color.red(p) > 215 && Color.green(p) > 215 && Color.blue(p) > 215
            } > 50)
        }
    }
}
