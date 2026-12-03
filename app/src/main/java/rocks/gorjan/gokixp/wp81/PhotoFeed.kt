package rocks.gorjan.gokixp.wp81

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Environment
import android.os.storage.StorageManager
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.util.Log
import android.util.LruCache
import rocks.gorjan.gokixp.apps.files.FileThumbnails
import java.io.File
import java.util.PriorityQueue
import java.util.concurrent.Executors

/** Media directly inside the folder the user selected for the Start tile. */
object PhotoFeed {
    private const val RECENT = 20
    private const val DECODE_PX = 720
    private val executor = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())

    data class Shot(val uri: String, val isVideo: Boolean, val modified: Long)
    data class Folder(val uri: Uri, val label: String)

    fun folder(context: Context): Folder? {
        val prefs = context.getSharedPreferences("wp81_photo_source", Context.MODE_PRIVATE)
        val uri = prefs.getString("tree", null) ?: return null
        return Folder(Uri.parse(uri), prefs.getString("label", null).orEmpty())
    }

    fun saveFolder(context: Context, folder: Folder?) {
        context.getSharedPreferences("wp81_photo_source", Context.MODE_PRIVATE).edit().apply {
            if (folder == null) clear() else putString("tree", folder.uri.toString()).putString("label", folder.label)
        }.apply()
    }

    /** Old releases stored a SAF tree. Keep reading provider-backed trees and recognize local ones. */
    fun localDirectory(context: Context, uri: Uri): File? {
        if (uri.scheme == "file") return uri.path?.let(::File)
        if (uri.authority != "com.android.externalstorage.documents" || !DocumentsContract.isTreeUri(uri)) return null
        val id = DocumentsContract.getTreeDocumentId(uri)
        val volume = id.substringBefore(':')
        val relative = id.substringAfter(':', "")
        if (relative.startsWith('/') || ".." in relative.split('/')) return null
        val root = if (volume.equals("primary", true)) Environment.getExternalStorageDirectory()
        else if (android.os.Build.VERSION.SDK_INT >= 30) {
            context.getSystemService(StorageManager::class.java).storageVolumes
                .firstOrNull { it.uuid.equals(volume, true) }?.directory
        } else null
        return root?.let { File(it, relative) }
    }

    /** A null result means the chosen folder could not be read. An empty list is a readable empty album. */
    fun recent(context: Context, tree: Uri, includeVideo: Boolean, onReady: (List<Shot>?) -> Unit) {
        val resolver = context.applicationContext.contentResolver
        executor.execute {
            val shots = try {
                val directory = localDirectory(context, tree)
                if (directory != null && (tree.scheme == "file" ||
                        (android.os.Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager() && directory.canRead()))) {
                    recentFiles(directory, includeVideo)
                } else {
                    recentDocuments(resolver, tree, includeVideo)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not read the selected photo folder", e)
                null
            }
            main.post { onReady(shots) }
        }
    }

    private val order = compareBy<Shot> { it.modified }.thenBy { it.uri }

    private fun recentFiles(directory: File, includeVideo: Boolean): List<Shot>? {
        val newest = PriorityQueue(RECENT, order)
        val entries = directory.listFiles() ?: return null
        for (entry in entries) {
            if (entry.isHidden) continue
            val video = when (FileThumbnails.kindOf(entry)) {
                FileThumbnails.Kind.IMAGE -> false
                FileThumbnails.Kind.VIDEO -> if (includeVideo) true else continue
                else -> continue
            }
            newest.add(Shot(Uri.fromFile(entry).toString(), video, entry.lastModified()))
            if (newest.size > RECENT) newest.remove()
        }
        return newest.sortedWith(order.reversed())
    }

    private fun recentDocuments(resolver: android.content.ContentResolver, tree: Uri, includeVideo: Boolean): List<Shot>? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val newest = PriorityQueue(RECENT, order)
        return resolver.query(children, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE,
            Document.COLUMN_LAST_MODIFIED), null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val mime = cursor.getString(1) ?: continue
                val video = mime.startsWith("video/")
                if (!mime.startsWith("image/") && !(includeVideo && video)) continue
                val child = DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0))
                newest.add(Shot(child.toString(), video, cursor.getLong(2)))
                if (newest.size > RECENT) newest.remove()
            }
            newest.sortedWith(order.reversed())
        }
    }

    /** A tenth of the heap. Evicting a picture only costs a re-decode. */
    private val cache = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024) / 10).toInt().coerceAtLeast(2048)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    /** Pictures already tried and found unreadable, so a dead URI is not decoded twice. */
    private val failed = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /**
     * Hands [onReady] the picture at [uri], now if it is already held and later if not.
     *
     * The callback runs on the main thread, and may hand back null: a picture can be
     * deleted between the query that found it and the tile that comes round to it.
     */
    fun load(context: Context, uri: String, onReady: (Bitmap?) -> Unit) {
        if (uri.isBlank() || uri in failed) {
            onReady(null)
            return
        }
        cache.get(uri)?.let {
            onReady(it)
            return
        }
        val app = context.applicationContext
        executor.execute {
            val bitmap = decode(app, uri)
            if (bitmap == null) failed.add(uri) else cache.put(uri, bitmap)
            main.post { onReady(bitmap) }
        }
    }

    /** Forgets what has been read, so the next look starts from the library as it is now. */
    fun clear() {
        cache.evictAll()
        failed.clear()
    }

    private fun decode(context: Context, uri: String): Bitmap? = try {
        val parsed = Uri.parse(uri)
        val file = if (parsed.scheme == "file") parsed.path?.let(::File) else null
        if (file != null && FileThumbnails.kindOf(file) == FileThumbnails.Kind.VIDEO) {
            android.media.ThumbnailUtils.createVideoThumbnail(file, android.util.Size(DECODE_PX, DECODE_PX), null)
        } else if (context.contentResolver.getType(parsed)?.startsWith("video/") == true) {
            // A clip has no still to decode. MediaStore's thumbnailer pulls a frame out of
            // it, and is also the only thing on the phone that knows how.
            context.contentResolver.loadThumbnail(
                parsed, android.util.Size(DECODE_PX, DECODE_PX), null)
        } else {
            decodeImage(context, parsed)
        }
    } catch (e: Exception) {
        Log.w(TAG, "Could not read a picture", e)
        null
    }

    private fun decodeImage(context: Context, uri: Uri): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            // Software rather than hardware: the tile draws its backdrop into a Rect on a
            // canvas it also washes and clips, and a hardware bitmap is not welcome
            // everywhere that happens.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > DECODE_PX) {
                val scale = DECODE_PX.toFloat() / longest
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1)
                )
            }
        }
    }

    private const val TAG = "WP81Photos"
}
