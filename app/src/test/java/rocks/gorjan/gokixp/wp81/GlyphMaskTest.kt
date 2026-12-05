package rocks.gorjan.gokixp.wp81

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlyphMaskTest {
    private fun inspect(pixel: (Int, Int) -> Int): GlyphMask? =
        GlyphMask.inspect(IntArray(32 * 32) { pixel(it % 32, it / 32) }, 32, 32)

    @Test fun emptyAndNearlyInvisibleArtIsRejected() {
        assertNull(inspect { _, _ -> 0x00ffffff })
        assertFalse(inspect { x, y -> if (x == y) 0x12000000 else 0 }!!.tintable)
    }

    @Test fun opaqueColoredArtworkWithPaddingLosesItsLogoOnTint() {
        val artwork = inspect { x, y ->
            when {
                x !in 4..27 || y !in 4..27 -> 0
                x == y -> -1
                else -> 0xffff4411.toInt()
            }
        }
        assertEquals(GlyphMask(4, 4, 28, 28, false), artwork)
    }

    @Test fun transparentCornersAloneDoNotMakeARoundedBadgeUsable() {
        val mask = inspect { x, y ->
            val corner = minOf(x, 31 - x) + minOf(y, 31 - y) < 4
            if (corner) 0 else 0xaaff8833.toInt()
        }
        assertFalse(mask!!.tintable)
    }

    @Test fun realSilhouettesAndInteriorCutoutsArePreserved() {
        assertTrue(inspect { x, y -> if (x >= y) -1 else 0 }!!.tintable)
        assertTrue(inspect { x, y -> if (x in 15..16 && y in 9..23) 0 else -1 }!!.tintable)
        assertTrue(inspect { x, _ -> if (x in 12..17) -1 else 0 }!!.tintable)
    }
}
