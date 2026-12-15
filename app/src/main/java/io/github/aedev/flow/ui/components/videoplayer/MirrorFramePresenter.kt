package io.github.aedev.flow.ui.components.videoplayer

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.Log
import android.view.Choreographer
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.media3.ui.PlayerView

/**
 * Copies the decoder's texture into an [ImageView].
 *
 * Samsung Smart View and DeX capture the window buffer. A [TextureView] keeps its frames in an
 * external texture that those captures leave black, while the soundtrack keeps playing. Painting
 * the same frame into an ordinary view puts the picture in the buffer the TV actually receives.
 * Started only while a wireless mirror is active, so a TV box stays on its SurfaceView.
 */
class MirrorFramePresenter(
    private val playerView: PlayerView,
) {
    private val texture = playerView.videoSurfaceView as? TextureView
    private val image =
        ImageView(playerView.context).apply {
            scaleType = ImageView.ScaleType.FIT_XY
            layoutParams =
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                )
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
    private var bitmap: Bitmap? = null
    private var running = false
    private var frames = 0
    private var loggedSample = false

    private val callback =
        object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!running) return
                copyFrame()
                Choreographer.getInstance().postFrameCallback(this)
            }
        }

    fun start() {
        val texture = texture
        if (texture == null) {
            Log.w(TAG, "mirror frame copy skipped: player has no texture view")
            return
        }
        texture.isOpaque = false
        if (image.parent == null) {
            playerView.addView(image)
            image.bringToFront()
        }
        running = true
        Choreographer.getInstance().postFrameCallback(callback)
    }

    fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(callback)
        image.setImageDrawable(null)
        (image.parent as? ViewGroup)?.removeView(image)
        bitmap?.recycle()
        bitmap = null
    }

    private fun copyFrame() {
        val texture = texture ?: return
        val width = texture.width
        val height = texture.height
        if (!texture.isAvailable || width <= 0 || height <= 0) return
        frames++
        // The first frames show up immediately; after that every other vsync is enough for lyrics.
        if (frames > 8 && frames % 2 != 0) return
        val previous = bitmap
        val target =
            if (previous != null && previous.width == width && previous.height == height && !previous.isRecycled) {
                previous
            } else {
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap = it }
            }
        val copied =
            runCatching { texture.getBitmap(target) }.getOrNull() ?: return
        if (!loggedSample) {
            loggedSample = true
            Log.w(TAG, "mirror frame sample=${Integer.toHexString(copied.getPixel(width / 2, height / 2))}")
        }
        if ((image.drawable as? BitmapDrawable)?.bitmap !== copied) {
            image.setImageBitmap(copied)
            if (previous !== copied && previous?.isRecycled == false) previous.recycle()
        }
        image.invalidate()
    }

    private companion object {
        const val TAG = "MirrorFrame"
    }
}
