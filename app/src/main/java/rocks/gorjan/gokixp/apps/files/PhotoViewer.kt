package rocks.gorjan.gokixp.apps.files

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Toast
import androidx.viewpager.widget.PagerAdapter
import androidx.viewpager.widget.ViewPager
import rocks.gorjan.gokixp.R
import rocks.gorjan.gokixp.wp81.MetroAppBar
import rocks.gorjan.gokixp.wp81.MetroPageTransition
import rocks.gorjan.gokixp.wp81.WP81Palette
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.Future

/** The gallery shares one pager for photographs and video previews. */
class PhotoViewer(
    private val context: Context,
    palette: WP81Palette,
    private val thumbnail: (File) -> Bitmap?,
    private val thumbnailView: (File) -> View?,
    private val onShare: (File) -> Unit,
    private val onDelete: (File) -> Unit,
    private val onOpenWith: (File) -> Unit
) {
    private val darkPalette = WP81Palette.of(palette.accent, isDark = true)
    private val pager = ViewPager(context)
    private val barSlot = FrameLayout(context)
    private val layer = PhotoDismissLayout(context, pager, barSlot,
        photo = { pages[current] as? ZoomablePhotoView },
        thumbnail = { current?.let(thumbnailView) },
        dismissed = {
            current = null
            readJob?.cancel(false)
            clearPages()
        })
    private val turn = MetroPageTransition(layer)
    private val main = Handler(Looper.getMainLooper())
    private val decoder = Executors.newSingleThreadExecutor()
    private var readJob: Future<*>? = null
    private var released = false
    private var current: File? = null
    private var bar: MetroAppBar? = null
    private val pages = mutableMapOf<File, View>()

    fun view(): View {
        layer.isClickable = true
        layer.visibility = View.GONE
        layer.addView(pager, FrameLayout.LayoutParams(MATCH, MATCH).apply {
            bottomMargin = (MetroAppBar.HEIGHT_DP * context.resources.displayMetrics.density).toInt()
        })
        layer.addView(barSlot, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM))
        pager.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) {
                val file = (pager.adapter as? MediaPages)?.files?.getOrNull(position) ?: return
                select(file)
            }
            override fun onPageScrollStateChanged(state: Int) {
                if (state == ViewPager.SCROLL_STATE_DRAGGING) currentVideo()?.pause()
            }
        })
        return layer
    }

    fun showing(): File? = current

    fun show(file: File, media: List<File>) {
        if (released) return
        layer.resetGesture()
        val index = media.indexOf(file)
        val files = if (index >= 0) media else listOf(file)
        pager.adapter = MediaPages(files)
        pager.setCurrentItem(index.coerceAtLeast(0), false)
        select(file)
        layer.alpha = 0f
        layer.visibility = View.VISIBLE
        layer.post { if (!released && current != null) turn.playIn() }
    }

    private fun currentVideo() = pages[current] as? AlbumVideoPreview

    private fun select(file: File) {
        if (current == file) return
        currentVideo()?.stop()
        (pages[current] as? ZoomablePhotoView)?.resetZoom()
        readJob?.cancel(false)
        current = file
        fillBar(file)
        (pages[file] as? ZoomablePhotoView)?.let { readPhoto(file, it) }
    }

    fun hide() {
        if (current == null) return
        currentVideo()?.stop()
        current = null
        readJob?.cancel(false)
        layer.resetGesture()
        turn.playOut(::clearPages)
    }

    private fun clearPages() {
        pager.adapter = null
        barSlot.removeAllViews()
        bar = null
    }

    fun handleBack(): Boolean {
        if (bar?.closeMenu() == true) return true
        if (current == null) return false
        hide()
        return true
    }

    fun release() {
        released = true
        layer.resetGesture()
        current = null
        pager.adapter = null
        decoder.shutdownNow()
        main.removeCallbacksAndMessages(null)
    }

    private inner class MediaPages(val files: List<File>) : PagerAdapter() {
        override fun getCount() = files.size
        override fun isViewFromObject(view: View, item: Any) = view === item

        override fun instantiateItem(container: ViewGroup, position: Int): Any {
            val file = files[position]
            val video = FileThumbnails.kindOf(file) == FileThumbnails.Kind.VIDEO
            val poster = if (video) ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
                else ZoomablePhotoView(context) { image -> readPhoto(file, image, detail = true) }
            poster.contentDescription = file.name
            val page = if (video) AlbumVideoPreview(context, file, poster, darkPalette.accent) else poster
            pages[file] = page
            container.addView(page)
            val held = thumbnail(file)
            if (held != null) poster.setImageBitmap(held)
            else {
                val kind = if (video) FileThumbnails.Kind.VIDEO else FileThumbnails.Kind.IMAGE
                FileThumbnails.load(file, kind, 320) { bmp ->
                    if (pages[file] === page && poster.drawable == null && bmp != null) poster.setImageBitmap(bmp)
                }
            }
            if (poster is ZoomablePhotoView && file == current) readPhoto(file, poster)
            return page
        }

        override fun destroyItem(container: ViewGroup, position: Int, item: Any) {
            val page = item as View
            (page as? AlbumVideoPreview)?.stop()
            pages.remove(files[position])
            container.removeView(page)
        }
    }

    private fun fillBar(file: File) {
        barSlot.removeAllViews()
        val strip = MetroAppBar(context, darkPalette)
        strip.addCommand("custom_icons_8/appbar.share.svg") { onShare(file) }
        val remove = strip.addCommand("custom_icons_8/appbar.delete.svg") { onDelete(file) }
        strip.setCommandEnabled(remove, file.parentFile?.canWrite() == true)
        strip.addCommand("custom_icons_8/appbar.new.window.svg") { onOpenWith(file) }
        bar = strip
        barSlot.addView(strip, FrameLayout.LayoutParams(MATCH, WRAP))
    }

    private fun readPhoto(file: File, image: ZoomablePhotoView, detail: Boolean = false) {
        val bounds = context.resources.displayMetrics
        readJob = decoder.submit {
            var hasMoreDetail = false
            val bitmap = try {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                    val w = info.size.width
                    val h = info.size.height
                    val fit = minOf(bounds.widthPixels.toFloat() / w, bounds.heightPixels.toFloat() / h, 1f)
                    // Read extra source pixels only when zoomed. Limit a detailed bitmap to 32 MiB in ARGB.
                    val detailScale = minOf(1f, fit * ZoomablePhotoView.MAX_ZOOM, 4096f / maxOf(w, h),
                        kotlin.math.sqrt(8_000_000f / (w.toFloat() * h)))
                    hasMoreDetail = detailScale > fit * 1.05f
                    val scale = if (detail) detailScale else fit
                    decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1))
                }
            } catch (e: Exception) {
                Log.w("MetroPhotoViewer", "Photo decode failed", e)
                null
            } catch (_: OutOfMemoryError) {
                null
            }
            main.post {
                if (released || current != file || pages[file] !== image) return@post
                if (bitmap != null) {
                    if (detail) image.showDetail(bitmap) else image.showFitted(bitmap, hasMoreDetail)
                } else if (!detail) Toast.makeText(context, R.string.album_image_error, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private companion object {
        const val MATCH = FrameLayout.LayoutParams.MATCH_PARENT
        const val WRAP = FrameLayout.LayoutParams.WRAP_CONTENT
    }
}
