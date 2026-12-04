package com.ferhat.aodeventprogress

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The launcher icon is what Samsung's Now Bar shows next to the bar, so it must be
 * monochrome: black background, light gray bar, no color anywhere.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LauncherIconTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val size = 108

    private fun render(drawable: Drawable): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    private fun icon(id: Int): AdaptiveIconDrawable =
        context.getDrawable(id) as AdaptiveIconDrawable

    @Test
    fun launcherIcons_areAdaptiveWithMonochromeLayer() {
        for (id in listOf(R.mipmap.ic_launcher, R.mipmap.ic_launcher_round)) {
            val drawable = icon(id)
            assertNotNull(drawable.background)
            assertNotNull(drawable.foreground)
            assertNotNull(drawable.monochrome)
        }
    }

    @Test
    fun background_isPureBlackEverywhere() {
        val bitmap = render(icon(R.mipmap.ic_launcher).background)
        for (x in 0 until size step 7) for (y in 0 until size step 7) {
            assertEquals("($x,$y)", Color.BLACK, bitmap.getPixel(x, y))
        }
    }

    @Test
    fun foreground_drawsHalfFilledBar() {
        val bitmap = render(icon(R.mipmap.ic_launcher).foreground)
        val gray = 0xFFE6E6E6.toInt()

        assertEquals("filled part", gray, bitmap.getPixel(44, 54))
        assertEquals("outline, left", gray, bitmap.getPixel(29, 54))
        assertEquals("outline, top", gray, bitmap.getPixel(54, 47))
        assertEquals("empty part", 0, Color.alpha(bitmap.getPixel(66, 54)))
        assertEquals("outside the bar", 0, Color.alpha(bitmap.getPixel(54, 30)))
        assertEquals("corner", 0, Color.alpha(bitmap.getPixel(2, 2)))
    }

    @Test
    fun foreground_staysInsideSafeZone() {
        val bitmap = render(icon(R.mipmap.ic_launcher).foreground)
        for (x in 0 until size) for (y in 0 until size) {
            if (Color.alpha(bitmap.getPixel(x, y)) > 0) {
                assertTrue("($x,$y) outside safe zone", x in 21..87 && y in 21..87)
            }
        }
    }

    @Test
    fun foreground_hasNoColor() {
        val bitmap = render(icon(R.mipmap.ic_launcher).foreground)
        var painted = 0
        for (x in 0 until size) for (y in 0 until size) {
            val p = bitmap.getPixel(x, y)
            if (Color.alpha(p) == 0) continue
            painted++
            assertEquals("($x,$y) red/green", Color.red(p), Color.green(p))
            assertEquals("($x,$y) green/blue", Color.green(p), Color.blue(p))
        }
        assertTrue("icon draws something", painted > 200)
    }
}
