package rocks.gorjan.gokixp.wp81

/** Bounds of the visible artwork (exclusive right and bottom) and whether it survives tint. */
internal data class GlyphMask(
    val left: Int, val top: Int, val right: Int, val bottom: Int, val tintable: Boolean
) {
    companion object {
        fun inspect(pixels: IntArray, width: Int, height: Int): GlyphMask? {
            var left = width
            var top = height
            var right = 0
            var bottom = 0
            var alphaSum = 0L
            var peak = 0
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val alpha = pixels[y * width + x] ushr 24
                    if (alpha <= 8) continue
                    left = minOf(left, x)
                    right = maxOf(right, x + 1)
                    top = minOf(top, y)
                    bottom = maxOf(bottom, y + 1)
                    alphaSum += alpha
                    peak = maxOf(peak, alpha)
                }
            }
            if (peak == 0) return null

            val w = right - left
            val h = bottom - top
            // Tint erases all color detail. Ignore outer padding and allow rounded corners.
            val nearlySquare = minOf(w, h) >= .85f * maxOf(w, h)
            val coverage = alphaSum.toFloat() / (peak.toLong() * w * h)
            var tintable = peak >= 32
            if (tintable && nearlySquare && coverage >= .92f) {
                // A letter punched out of a dense square is still legible after tinting.
                val insetX = maxOf(1, w / 6)
                val insetY = maxOf(1, h / 6)
                val minimum = maxOf(2, w * h / 200)
                var holes = 0
                tintable = false
                search@ for (y in top + insetY until bottom - insetY) {
                    for (x in left + insetX until right - insetX) {
                        if ((pixels[y * width + x] ushr 24) < peak / 2) holes++
                        if (holes >= minimum) {
                            tintable = true
                            break@search
                        }
                    }
                }
            }
            return GlyphMask(left, top, right, bottom, tintable)
        }
    }
}
