package com.taem.carbrowser

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.car.app.CarContext
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.Speed
import androidx.core.content.ContextCompat

/**
 * Decides whether the car is parked. Uses the car's own speed sensor when Android Auto provides it,
 * otherwise the phone's GPS speed. With no speed data at all, it stays locked (fail-safe).
 *
 * Moving  = speed above 1.5 m/s (~5 km/h)  -> lock immediately.
 * Parked  = speed at or below 0.5 m/s for 3 seconds -> unlock.
 */
class DrivingMonitor(
    private val carContext: CarContext,
    private val onChange: (parked: Boolean, reason: String) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())

    private var carSpeed: Float? = null
    private var gpsSpeed: Float? = null
    private var gpsTime = 0L
    private var slowSince = 0L
    private var parked = false
    private var running = false

    private val carSpeedListener = OnCarDataAvailableListener<Speed> { speed ->
        val v = speed.rawSpeedMetersPerSecond
        if (v.status == CarValue.STATUS_SUCCESS && v.value != null) {
            main.post {
                carSpeed = kotlin.math.abs(v.value!!)
                evaluate()
            }
        }
    }

    private val gpsListener = object : LocationListener {
        override fun onLocationChanged(loc: Location) {
            if (loc.hasSpeed()) {
                gpsSpeed = loc.speed
                gpsTime = SystemClock.elapsedRealtime()
                evaluate()
            }
        }

        // Explicit overrides: these were abstract before Android 11.
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
    }

    private val tick = object : Runnable {
        override fun run() {
            evaluate()
            if (running) main.postDelayed(this, 1000)
        }
    }

    fun start() {
        running = true
        if (carContext.carAppApiLevel >= 3) {
            try {
                carContext.getCarService(CarHardwareManager::class.java)
                    .carInfo.addSpeedListener(ContextCompat.getMainExecutor(carContext), carSpeedListener)
            } catch (e: Exception) {
                Log.w(SurfaceRenderer.TAG, "Car speed not available", e)
            }
        }
        if (ContextCompat.checkSelfPermission(carContext, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED
        ) {
            try {
                carContext.getSystemService(LocationManager::class.java)
                    .requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, gpsListener, Looper.getMainLooper())
            } catch (e: Exception) {
                Log.w(SurfaceRenderer.TAG, "GPS not available", e)
            }
        }
        main.post(tick)
    }

    fun stop() {
        running = false
        main.removeCallbacks(tick)
        try {
            carContext.getCarService(CarHardwareManager::class.java).carInfo.removeSpeedListener(carSpeedListener)
        } catch (_: Exception) {
        }
        try {
            carContext.getSystemService(LocationManager::class.java).removeUpdates(gpsListener)
        } catch (_: Exception) {
        }
    }

    private fun currentSpeed(): Float? {
        carSpeed?.let { return it }
        if (gpsSpeed != null && SystemClock.elapsedRealtime() - gpsTime < 15_000) return gpsSpeed
        return null
    }

    private fun evaluate() {
        val speed = currentSpeed()
        val now = SystemClock.elapsedRealtime()
        val reason: String
        if (speed == null) {
            parked = false
            slowSince = 0
            reason = "ยังไม่มีข้อมูลความเร็ว — เปิดแอป CarBrowser บนมือถือแล้วกดอนุญาตตำแหน่ง"
        } else if (speed > 1.5f) {
            parked = false
            slowSince = 0
            reason = "รถกำลังเคลื่อนที่"
        } else {
            if (speed <= 0.5f) {
                if (slowSince == 0L) slowSince = now
                if (now - slowSince >= 3000) parked = true
            } else {
                slowSince = 0
            }
            reason = "รอให้รถหยุดนิ่งสักครู่…"
        }
        onChange(parked, reason)
    }
}
