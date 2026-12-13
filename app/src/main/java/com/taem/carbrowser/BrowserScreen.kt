package com.taem.carbrowser

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MessageInfo
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/**
 * The single car screen. The web content itself is drawn on the car surface by [SurfaceRenderer];
 * this template only supplies the button strips (home, back, search/URL, reload, scroll).
 */
class BrowserScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver {

    private val renderer = SurfaceRenderer(carContext)
    private var lockReason: String? = "กำลังตรวจสอบความเร็วรถ…"

    private val drivingMonitor = DrivingMonitor(carContext) { parked, reason ->
        val newReason = if (parked) null else reason
        if (newReason != lockReason) {
            lockReason = newReason
            renderer.setLocked(newReason)
            invalidate()
        }
    }

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        renderer.start()
        drivingMonitor.start()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        drivingMonitor.stop()
        renderer.stop()
    }

    private fun icon(res: Int) = CarIcon.Builder(IconCompat.createWithResource(carContext, res)).build()

    private fun action(res: Int, onClick: () -> Unit) =
        Action.Builder().setIcon(icon(res)).setOnClickListener { onClick() }.build()

    override fun onGetTemplate(): Template {
        val locked = lockReason != null

        val actionStrip = ActionStrip.Builder()
            .addAction(action(R.drawable.ic_home) { renderer.loadUrl(SurfaceRenderer.HOME_URL) })
            .addAction(action(R.drawable.ic_back) { renderer.goBack() })
            .addAction(
                Action.Builder()
                    .setIcon(icon(R.drawable.ic_search))
                    .setTitle("ค้นหา / URL")
                    .setOnClickListener {
                        if (lockReason == null) {
                            screenManager.push(SearchScreen(carContext) { url -> renderer.loadUrl(url) })
                        }
                    }
                    .build()
            )
            .addAction(action(R.drawable.ic_refresh) { renderer.reload() })
            .build()

        val mapActionStrip = ActionStrip.Builder()
            .addAction(Action.PAN)
            .addAction(action(R.drawable.ic_up) { renderer.scrollPage(up = true) })
            .addAction(action(R.drawable.ic_down) { renderer.scrollPage(up = false) })
            .build()

        val builder = NavigationTemplate.Builder()
            .setActionStrip(actionStrip)
            .setMapActionStrip(mapActionStrip)
            .setPanModeListener { }

        if (locked) {
            builder.setNavigationInfo(
                MessageInfo.Builder("ล็อกขณะรถเคลื่อนที่")
                    .setText(lockReason ?: "")
                    .build()
            )
        }
        return builder.build()
    }
}
