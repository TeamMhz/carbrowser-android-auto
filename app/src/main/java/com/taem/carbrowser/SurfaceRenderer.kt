package com.taem.carbrowser

import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer

/**
 * Receives the car's drawing surface from Android Auto, wraps it in a private VirtualDisplay and
 * shows a [BrowserPresentation] (a WebView) on it. Touch events from the head unit are forwarded.
 */
class SurfaceRenderer(private val carContext: CarContext) : SurfaceCallback {

    private val main = Handler(Looper.getMainLooper())
    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: BrowserPresentation? = null
    private var visibleArea: Rect? = null
    private var lockReason: String? = "กำลังตรวจสอบความเร็วรถ…"
    private var currentUrl: String = HOME_URL

    fun start() {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
    }

    fun stop() {
        teardown()
    }

    override fun onSurfaceAvailable(container: SurfaceContainer) {
        val surface = container.surface ?: return
        main.post {
            teardown()
            val dm = carContext.getSystemService(DisplayManager::class.java)
            // Flags 0 = private display, owned by this app only; needs no special permission.
            val vd = dm.createVirtualDisplay(
                "CarBrowser", container.width, container.height, container.dpi, surface, 0
            )
            virtualDisplay = vd
            try {
                val p = BrowserPresentation(carContext, vd.display, currentUrl) { url -> currentUrl = url }
                p.show()
                visibleArea?.let { p.setVisibleArea(it) }
                p.setLocked(lockReason)
                presentation = p
            } catch (e: Exception) {
                Log.e(TAG, "Could not show presentation on car surface", e)
            }
        }
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        this.visibleArea = visibleArea
        main.post { presentation?.setVisibleArea(visibleArea) }
    }

    override fun onStableAreaChanged(stableArea: Rect) {}

    override fun onSurfaceDestroyed(container: SurfaceContainer) {
        main.post { teardown() }
    }

    override fun onClick(x: Float, y: Float) {
        main.post { presentation?.tap(x, y) }
    }

    override fun onScroll(distanceX: Float, distanceY: Float) {
        main.post { presentation?.drag(distanceX, distanceY) }
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        main.post { presentation?.fling(velocityX, velocityY) }
    }

    override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) {}

    fun loadUrl(url: String) {
        currentUrl = url
        main.post { presentation?.loadUrl(url) }
    }

    fun goBack() = main.post { presentation?.goBack() }
    fun reload() = main.post { presentation?.reload() }
    fun scrollPage(up: Boolean) = main.post { presentation?.scrollPage(up) }

    fun setLocked(reason: String?) {
        lockReason = reason
        main.post { presentation?.setLocked(reason) }
    }

    private fun teardown() {
        presentation?.let {
            currentUrl = it.currentUrl() ?: currentUrl
            it.destroy()
        }
        presentation = null
        virtualDisplay?.release()
        virtualDisplay = null
    }

    companion object {
        const val TAG = "CarBrowser"
        const val HOME_URL = "file:///android_asset/home.html"
    }
}
