package rocks.gorjan.gokixp.apps.files

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import kotlin.math.abs
import kotlin.math.roundToInt

/** A stationary touch surface around the moving photo, with the actual album underneath. */
internal class PhotoDismissLayout(
    context: Context,
    private val pager: View,
    private val bar: View,
    private val photo: () -> ZoomablePhotoView?,
    private val thumbnail: () -> View?,
    private val dismissed: () -> Unit
) : FrameLayout(context) {
    private val shade = ColorDrawable(Color.BLACK)
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val flingSpeed = 800f * resources.displayMetrics.density
    private var downX = 0f
    private var downY = 0f
    private var eligible = false
    private var dragging = false
    private var velocity: VelocityTracker? = null
    private var animation: ValueAnimator? = null
    private var hiddenTile: View? = null
    private var tileAlpha = 1f

    init { background = shade }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (animation != null) return true
        return super.dispatchTouchEvent(event)
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                eligible = photo()?.canDragToClose == true && downY < bar.top && abs(rotationY) < 1f
                velocity?.recycle()
                velocity = if (eligible) VelocityTracker.obtain().apply { addMovement(event) } else null
            }
            MotionEvent.ACTION_MOVE -> if (eligible) {
                val dx = event.x - downX
                val dy = event.y - downY
                velocity?.addMovement(event)
                if (photo()?.canDragToClose != true || (abs(dx) > slop && abs(dx) >= abs(dy)) || dy < -slop) {
                    eligible = false
                } else if (dy > slop && dy > abs(dx) * 1.15f) {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    hiddenTile = thumbnail()?.takeIf { it.getLocalVisibleRect(Rect()) }
                    hiddenTile?.let {
                        tileAlpha = it.alpha
                        it.alpha = 0f
                    }
                    follow(dx, dy)
                    return true
                }
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_UP -> eligible = false
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!dragging) return true
        velocity?.addMovement(event)
        val dy = (event.y - downY).coerceAtLeast(0f)
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> follow(event.x - downX, dy)
            MotionEvent.ACTION_UP -> {
                velocity?.computeCurrentVelocity(1000)
                val fling = dy >= slop * 2 && (velocity?.yVelocity ?: 0f) >= flingSpeed
                settle(close = dy >= height / 6f || fling)
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> settle(close = false)
        }
        return true
    }

    private fun follow(dx: Float, dy: Float) {
        val progress = (dy / height.coerceAtLeast(1)).coerceIn(0f, 1f)
        pager.translationX = dx * .35f
        pager.translationY = dy
        pager.scaleX = 1f - .24f * progress
        pager.scaleY = pager.scaleX
        shade.alpha = (255 * (1f - 2.4f * progress).coerceAtLeast(0f)).roundToInt()
        bar.alpha = (1f - progress * 4f).coerceAtLeast(0f)
    }

    private fun settle(close: Boolean) {
        dragging = false
        eligible = false
        parent?.requestDisallowInterceptTouchEvent(false)
        val x = pager.translationX
        val y = pager.translationY
        val scale = pager.scaleX
        val shadeAlpha = shade.alpha
        val barAlpha = bar.alpha
        var endX = 0f
        var endY = 0f
        var endScale = 1f
        val full = Rect(0, 0, pager.width, pager.height)
        val endClip = Rect(full)
        val clip = Rect()
        val tile = hiddenTile
        val image = photo()
        val visible = Rect()
        val landOnTile = close && tile != null && image != null && tile.isAttachedToWindow &&
            tile.getLocalVisibleRect(visible) && image.fitWidth > 0f && image.fitHeight > 0f
        if (landOnTile) {
            val origin = IntArray(2)
            val position = IntArray(2)
            getLocationOnScreen(origin)
            tile.getLocationOnScreen(position)
            endX = position[0] - origin[0] + tile.width * .5f - pager.width * .5f
            endY = position[1] - origin[1] + tile.height * .5f - pager.height * .5f
            endScale = maxOf(tile.width / image.fitWidth, tile.height / image.fitHeight)
            // The grid centre-crops. Clip the fitted photograph to the same visible pixels.
            fun localX(v: Int) = (pager.width * .5f + (v - tile.width * .5f) / endScale).roundToInt()
            fun localY(v: Int) = (pager.height * .5f + (v - tile.height * .5f) / endScale).roundToInt()
            endClip.set(localX(visible.left), localY(visible.top), localX(visible.right), localY(visible.bottom))
        } else if (close) {
            endX = x
            endY = y + height * .12f
            endScale = scale * .92f
        }

        animation = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (close) 220 else 190
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val t = it.animatedFraction
                pager.translationX = x + (endX - x) * t
                pager.translationY = y + (endY - y) * t
                pager.scaleX = scale + (endScale - scale) * t
                pager.scaleY = pager.scaleX
                val targetShade = if (close) 0 else 255
                shade.alpha = (shadeAlpha + (targetShade - shadeAlpha) * t).roundToInt()
                bar.alpha = barAlpha + ((if (close) 0f else 1f) - barAlpha) * t
                if (landOnTile) {
                    clip.set((endClip.left * t).roundToInt(), (endClip.top * t).roundToInt(),
                        (full.right + (endClip.right - full.right) * t).roundToInt(),
                        (full.bottom + (endClip.bottom - full.bottom) * t).roundToInt())
                    pager.clipBounds = clip
                } else if (close) pager.alpha = 1f - t
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    this@PhotoDismissLayout.animation = null
                    if (close) visibility = GONE
                    resetGesture()
                    if (close) dismissed()
                }
            })
        }
        animation?.start()
    }

    fun resetGesture() {
        animation?.removeAllListeners()
        animation?.cancel()
        animation = null
        velocity?.recycle()
        velocity = null
        eligible = false
        dragging = false
        parent?.requestDisallowInterceptTouchEvent(false)
        hiddenTile?.alpha = tileAlpha
        hiddenTile = null
        pager.clipBounds = null
        pager.translationX = 0f
        pager.translationY = 0f
        pager.scaleX = 1f
        pager.scaleY = 1f
        pager.alpha = 1f
        bar.alpha = 1f
        shade.alpha = 255
    }

    override fun onDetachedFromWindow() {
        resetGesture()
        super.onDetachedFromWindow()
    }
}
