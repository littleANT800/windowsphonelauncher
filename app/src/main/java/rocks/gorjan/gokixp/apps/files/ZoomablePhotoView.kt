package rocks.gorjan.gokixp.apps.files

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.drawable.Drawable
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import kotlin.math.hypot

/** Pinch around the fingers and keep the same image point when the full decode arrives. */
internal class ZoomablePhotoView(
    context: Context,
    private val requestDetail: (ZoomablePhotoView) -> Unit
) : ImageView(context) {
    private val transform = Matrix()
    private var zoom = 1f
    // Normalized image coordinates under the centre of the viewport.
    private var centerX = .5f
    private var centerY = .5f
    var fitWidth = 0f
        private set
    var fitHeight = 0f
        private set
    private var lastX = 0f
    private var lastY = 0f
    private var span = 0f
    private var anchorX = .5f
    private var anchorY = .5f
    private var fittedBitmap: Bitmap? = null
    private var canReadDetail = false
    private var detailRequested = false
    private var displayingDetail = false

    private var zoomAnimation: ValueAnimator? = null
    val canDragToClose: Boolean
        get() = zoom == 1f && zoomAnimation == null && fitWidth > 0f && fitHeight > 0f

    private val taps = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onDoubleTapEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_DOWN) toggleZoom(e.x, e.y)
            return true
        }
    }).apply { setIsLongpressEnabled(false) }

    private fun stopZoomAnimation() {
        zoomAnimation?.removeAllListeners()
        zoomAnimation?.cancel()
        zoomAnimation = null
    }

    private fun toggleZoom(x: Float, y: Float) {
        if (fitWidth <= 0f || fitHeight <= 0f) return
        parent.requestDisallowInterceptTouchEvent(true)
        val start = zoom
        val end = if (start > 1f) 1f else 2f
        val dx = x - width * .5f
        val dy = y - height * .5f
        val atX = centerX + dx / (fitWidth * start)
        val atY = centerY + dy / (fitHeight * start)
        zoomAnimation = ValueAnimator.ofFloat(start, end).apply {
            duration = 210
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                zoom = it.animatedValue as Float
                centerX = atX - dx / (fitWidth * zoom)
                centerY = atY - dy / (fitHeight * zoom)
                updateTransform()
                loadDetailIfNeeded()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    zoomAnimation = null
                    if (end == 1f) resetZoom()
                }
            })
        }
        zoomAnimation?.start()
    }

    override fun onDetachedFromWindow() {
        stopZoomAnimation()
        super.onDetachedFromWindow()
    }

    init {
        scaleType = ScaleType.MATRIX
    }

    fun showFitted(bitmap: Bitmap, hasMoreDetail: Boolean) {
        fittedBitmap = bitmap
        canReadDetail = hasMoreDetail
        if (!displayingDetail) setImageBitmap(bitmap)
        loadDetailIfNeeded()
    }

    fun showDetail(bitmap: Bitmap) {
        if (!detailRequested || zoom <= 1f) return
        displayingDetail = true
        setImageBitmap(bitmap)
    }

    private fun loadDetailIfNeeded() {
        if (canReadDetail && zoom > 1.05f && !detailRequested) {
            detailRequested = true
            requestDetail(this)
        }
    }

    fun resetZoom() {
        stopZoomAnimation()
        zoom = 1f
        centerX = .5f
        centerY = .5f
        detailRequested = false
        if (displayingDetail) {
            displayingDetail = false
            setImageBitmap(fittedBitmap)
        }
        updateTransform()
    }

    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        updateTransform()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateTransform()
    }

    private fun updateTransform() {
        val image = drawable ?: return
        if (width <= 0 || height <= 0 || image.intrinsicWidth <= 0 || image.intrinsicHeight <= 0) return
        val fit = minOf(width.toFloat() / image.intrinsicWidth, height.toFloat() / image.intrinsicHeight)
        fitWidth = fit * image.intrinsicWidth
        fitHeight = fit * image.intrinsicHeight
        val scaledW = fitWidth * zoom
        val scaledH = fitHeight * zoom
        val boundX = minOf(.5f, width * .5f / scaledW)
        val boundY = minOf(.5f, height * .5f / scaledH)
        centerX = centerX.coerceIn(boundX, 1f - boundX)
        centerY = centerY.coerceIn(boundY, 1f - boundY)
        transform.setScale(fit * zoom, fit * zoom)
        transform.postTranslate(width * .5f - centerX * scaledW, height * .5f - centerY * scaledH)
        imageMatrix = transform
    }

    private fun trackFingers(event: MotionEvent, applyScale: Boolean, skip: Int = -1) {
        // Pointer indices keep their relative order when the lifted finger is removed.
        val a = if (skip == 0) 1 else 0
        var b = a + 1
        if (b == skip) b++
        if (b >= event.pointerCount) {
            span = 0f
            lastX = event.getX(a)
            lastY = event.getY(a)
            return
        }
        val x = (event.getX(a) + event.getX(b)) * .5f
        val y = (event.getY(a) + event.getY(b)) * .5f
        val distance = hypot(event.getX(a) - event.getX(b), event.getY(a) - event.getY(b))
        if (fitWidth > 0f && fitHeight > 0f) {
            val dx = x - width * .5f
            val dy = y - height * .5f
            if (applyScale && span >= 1f && distance >= 1f) {
                zoom = (zoom * distance / span).coerceIn(1f, MAX_ZOOM)
                centerX = anchorX - dx / (fitWidth * zoom)
                centerY = anchorY - dy / (fitHeight * zoom)
                updateTransform()
                loadDetailIfNeeded()
            } else {
                anchorX = centerX + dx / (fitWidth * zoom)
                anchorY = centerY + dy / (fitHeight * zoom)
            }
        } else {
            span = 0f
            return
        }
        span = distance
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
            stopZoomAnimation()
        }
        taps.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                span = 0f
                if (zoom > 1f) parent.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                parent.requestDisallowInterceptTouchEvent(true)
                trackFingers(event, applyScale = false)
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2) {
                    trackFingers(event, applyScale = true)
                } else if (zoomAnimation == null && zoom > 1f && fitWidth > 0f && fitHeight > 0f) {
                    centerX -= (event.x - lastX) / (fitWidth * zoom)
                    centerY -= (event.y - lastY) / (fitHeight * zoom)
                    lastX = event.x
                    lastY = event.y
                    updateTransform()
                }
            }
            MotionEvent.ACTION_POINTER_UP -> trackFingers(event, applyScale = false, skip = event.actionIndex)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (zoomAnimation == null && zoom < 1.02f) resetZoom()
                parent.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    companion object {
        const val MAX_ZOOM = 4f
    }
}
