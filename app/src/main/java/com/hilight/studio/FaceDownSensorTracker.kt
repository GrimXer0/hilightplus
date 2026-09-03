package com.hilight.studio

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.SystemClock

/** Sensor-framework adapter owned by [ForegroundWatcher]; classification itself stays JVM-testable. */
internal class FaceDownSensorTracker(
    context: Context,
    private val handler: Handler,
    private val onReading: (FaceDownState, Long) -> Unit,
) : SensorEventListener {
    private val manager = context.getSystemService(SensorManager::class.java)
    private val gravitySensor = findGravitySensor(manager)
    private val proximitySensor = findProximitySensor(manager)
    private val detector = FaceDownDetector()
    @Volatile private var running = false
    private var watchStartedElapsedMs = 0L
    private var lastSampleElapsedMs = 0L

    private val staleWatch = object : Runnable {
        override fun run() {
            if (!running) return
            val now = SystemClock.elapsedRealtime()
            if (isFaceDownWatchdogStale(watchStartedElapsedMs, lastSampleElapsedMs, now)) {
                watchStartedElapsedMs = 0L
                lastSampleElapsedMs = 0L
                detector.reset()
                onReading(FaceDownState.STALE, now)
            }
            handler.postDelayed(this, STALE_CHECK_MS)
        }
    }

    @Synchronized
    fun start() {
        if (running) return
        detector.reset()
        watchStartedElapsedMs = 0L
        lastSampleElapsedMs = 0L
        val grav = gravitySensor
        val prox = proximitySensor
        if (manager == null || grav == null || prox == null) {
            onReading(FaceDownState.UNAVAILABLE, SystemClock.elapsedRealtime())
            return
        }
        val gravOk = manager.registerListener(
            this,
            grav,
            SensorManager.SENSOR_DELAY_NORMAL,
            0,
            handler,
        )
        val proxOk = manager.registerListener(
            this,
            prox,
            SensorManager.SENSOR_DELAY_NORMAL,
            0,
            handler,
        )
        if (!gravOk || !proxOk) {
            manager.unregisterListener(this)
            onReading(FaceDownState.UNAVAILABLE, SystemClock.elapsedRealtime())
            return
        }
        running = true
        val now = SystemClock.elapsedRealtime()
        watchStartedElapsedMs = now
        onReading(FaceDownState.CHECKING, now)
        handler.postDelayed(staleWatch, STALE_CHECK_MS)
    }

    /** Unregister before the owner quits [handler]'s looper. */
    @Synchronized
    fun stop() {
        running = false
        manager?.unregisterListener(this)
        handler.removeCallbacks(staleWatch)
        detector.reset()
        watchStartedElapsedMs = 0L
        lastSampleElapsedMs = 0L
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!running) return
        val now = SystemClock.elapsedRealtime()
        when {
            event.sensor.type == Sensor.TYPE_PROXIMITY || event.sensor == proximitySensor -> {
                val distance = event.values.firstOrNull() ?: return
                val maxRange = proximitySensor?.maximumRange ?: return
                val isNear = isProximityNear(distance, maxRange)
                lastSampleElapsedMs = now
                onReading(detector.updateProximity(isNear, now), now)
            }
            event.sensor.type == Sensor.TYPE_GRAVITY ||
            event.sensor.type == Sensor.TYPE_ACCELEROMETER ||
            event.sensor == gravitySensor -> {
                if (event.values.size < 3) return
                lastSampleElapsedMs = now
                onReading(
                    detector.updateGravity(event.values[0], event.values[1], event.values[2], now),
                    now,
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        private const val STALE_CHECK_MS = 1_000L

        fun hasSensor(context: Context): Boolean {
            val sm = context.getSystemService(SensorManager::class.java)
            return findGravitySensor(sm) != null && findProximitySensor(sm) != null
        }

        /** Prefer wake-up sensors so a screen-off orientation change can reach the foreground service. */
        private fun findGravitySensor(manager: SensorManager?): Sensor? = manager?.let {
            it.getDefaultSensor(Sensor.TYPE_GRAVITY, true)
                ?: it.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true)
                ?: it.getDefaultSensor(Sensor.TYPE_GRAVITY, false)
                ?: it.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, false)
        }

        private fun findProximitySensor(manager: SensorManager?): Sensor? = manager?.let {
            it.getDefaultSensor(Sensor.TYPE_PROXIMITY, true)
                ?: it.getDefaultSensor(Sensor.TYPE_PROXIMITY, false)
        }
    }
}
