package com.taem.carbrowser

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.view.Gravity
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView

/** A WebView shown on the car's virtual display, plus a "locked while driving" overlay. */
@SuppressLint("SetJavaScriptEnabled")
class BrowserPresentation(
    context: Context,
    display: Display,
    private val initialUrl: String,
    private val onUrlChanged: (String) -> Unit,
) : Presentation(context, display) {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var root: FrameLayout
    private lateinit var content: FrameLayout
    private lateinit var webView: WebView
    private lateinit var lockOverlay: TextView
    private var fullscreenView: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private var locked = true

    // Synthetic drag state, used to turn car scroll events into finger drags on the page.
    private var dragDownTime = 0L
    private var dragX = 0f
    private var dragY = 0f
    private val endDrag = Runnable { finishDrag() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(context).apply { setBackgroundColor(Color.BLACK) }
        content = FrameLayout(context)
        root.addView(content, FrameLayout.LayoutParams(MATCH, MATCH))

        webView = WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = false
            // Drop the "; wv" WebView marker so sites serve their normal mobile pages.
            settings.userAgentString = settings.userAgentString.replace("; wv", "")
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val scheme = request.url.scheme ?: return true
                    // Keep http(s) inside; block intent:// / app links that would open apps on the phone.
                    return scheme != "http" && scheme != "https" && scheme != "file"
                }

                override fun onPageFinished(view: WebView, url: String) {
                    onUrlChanged(url)
                    if (locked) pauseMedia()
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                    exitFullscreen()
                    fullscreenView = view
                    fullscreenCallback = callback
                    content.addView(view, FrameLayout.LayoutParams(MATCH, MATCH))
                }

                override fun onHideCustomView() = exitFullscreen()
            }
        }
        content.addView(webView, FrameLayout.LayoutParams(MATCH, MATCH))

        lockOverlay = TextView(context).apply {
            setBackgroundColor(Color.rgb(15, 15, 20))
            setTextColor(Color.WHITE)
            textSize = 26f
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            isClickable = true
        }
        root.addView(lockOverlay, FrameLayout.LayoutParams(MATCH, MATCH))

        setContentView(root)
        webView.loadUrl(initialUrl)
        applyLock(null, initial = true)
    }

    fun currentUrl(): String? = if (::webView.isInitialized) webView.url else null

    fun setVisibleArea(area: Rect) {
        if (!::content.isInitialized) return
        val lp = content.layoutParams as FrameLayout.LayoutParams
        val w = display.mode.physicalWidth
        val h = display.mode.physicalHeight
        lp.setMargins(area.left, area.top, (w - area.right).coerceAtLeast(0), (h - area.bottom).coerceAtLeast(0))
        content.layoutParams = lp
    }

    fun setLocked(reason: String?) {
        if (!::lockOverlay.isInitialized) {
            locked = reason != null
            return
        }
        applyLock(reason, initial = false)
    }

    private fun applyLock(reason: String?, initial: Boolean) {
        val wasLocked = locked
        locked = reason != null || (initial && locked)
        if (locked) {
            lockOverlay.text = "🚗  ดูวิดีโอ/เว็บได้เฉพาะตอนจอดรถ\n\n${reason ?: "กำลังตรวจสอบความเร็วรถ…"}"
            lockOverlay.visibility = View.VISIBLE
            finishDrag()
            exitFullscreen()
            pauseMedia()
            webView.onPause()
        } else {
            lockOverlay.visibility = View.GONE
            if (wasLocked) webView.onResume()
        }
    }

    private fun pauseMedia() {
        webView.evaluateJavascript(
            "document.querySelectorAll('video,audio').forEach(function(m){m.pause();});", null
        )
    }

    // ---- Input from the head unit ----

    fun tap(x: Float, y: Float) {
        if (locked) return
        finishDrag()
        val down = SystemClock.uptimeMillis()
        inject(MotionEvent.ACTION_DOWN, down, down, x, y)
        handler.postDelayed({ inject(MotionEvent.ACTION_UP, down, SystemClock.uptimeMillis(), x, y) }, 60)
    }

    fun drag(distanceX: Float, distanceY: Float) {
        if (locked) return
        val now = SystemClock.uptimeMillis()
        if (dragDownTime == 0L) {
            dragX = root.width / 2f
            dragY = root.height / 2f
            dragDownTime = now
            inject(MotionEvent.ACTION_DOWN, now, now, dragX, dragY)
        }
        // Car reports distance as (previous - current); move the virtual finger the same way.
        dragX = (dragX - distanceX).coerceIn(1f, root.width - 1f)
        dragY = (dragY - distanceY).coerceIn(1f, root.height - 1f)
        inject(MotionEvent.ACTION_MOVE, dragDownTime, now, dragX, dragY)
        handler.removeCallbacks(endDrag)
        handler.postDelayed(endDrag, 150)
    }

    fun fling(velocityX: Float, velocityY: Float) {
        if (locked) return
        finishDrag()
        webView.flingScroll(-velocityX.toInt(), -velocityY.toInt())
    }

    private fun finishDrag() {
        handler.removeCallbacks(endDrag)
        if (dragDownTime != 0L) {
            inject(MotionEvent.ACTION_UP, dragDownTime, SystemClock.uptimeMillis(), dragX, dragY)
            dragDownTime = 0L
        }
    }

    private fun inject(action: Int, downTime: Long, time: Long, x: Float, y: Float) {
        if (!::root.isInitialized) return
        val ev = MotionEvent.obtain(downTime, time, action, x, y, 0)
        ev.source = InputDevice.SOURCE_TOUCHSCREEN
        root.dispatchTouchEvent(ev)
        ev.recycle()
    }

    // ---- Browser actions ----

    fun loadUrl(url: String) {
        if (!::webView.isInitialized) return
        exitFullscreen()
        webView.loadUrl(url)
    }

    fun goBack() {
        if (!::webView.isInitialized) return
        when {
            fullscreenView != null -> exitFullscreen()
            webView.canGoBack() -> webView.goBack()
        }
    }

    fun reload() {
        if (::webView.isInitialized) webView.reload()
    }

    fun scrollPage(up: Boolean) {
        if (locked || !::webView.isInitialized) return
        val amount = (webView.height * 0.7f / context.resources.displayMetrics.density).toInt()
        // Scroll the page via JS so it also works on sites that scroll an inner element.
        webView.evaluateJavascript("window.scrollBy({top:${if (up) -amount else amount},behavior:'smooth'});", null)
    }

    private fun exitFullscreen() {
        fullscreenView?.let { content.removeView(it) }
        fullscreenView = null
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
    }

    fun destroy() {
        handler.removeCallbacksAndMessages(null)
        if (::webView.isInitialized) {
            exitFullscreen()
            webView.stopLoading()
            webView.destroy()
        }
        dismiss()
    }

    private companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    }
}
