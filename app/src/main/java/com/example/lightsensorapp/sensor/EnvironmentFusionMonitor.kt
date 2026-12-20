package com.example.lightsensorapp.sensor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.example.lightsensorapp.data.model.OrientationState
import com.example.lightsensorapp.data.model.SensorCapabilities
import com.example.lightsensorapp.util.FusionAnalytics
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.sqrt

data class ProximityUpdate(
    val isCovered: Boolean,
    val distanceCm: Float
)

/**
 * Provides lifecycle-safe reactive streams for secondary hardware sensors used in sensor fusion:
 * Proximity, Orientation (Rotation Vector with Accel+Mag fallback), Linear Acceleration
 * (with Accel high-pass fallback), and Battery Temperature.
 */
class EnvironmentFusionMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val sensorManager: SensorManager? =
        appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
    private val proximitySensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val rotationVectorSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometerSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometerSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    private val linearAccelSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    val capabilities: SensorCapabilities = SensorCapabilities(
        hasLight = lightSensor != null,
        hasProximity = proximitySensor != null,
        hasOrientation = rotationVectorSensor != null || accelerometerSensor != null,
        hasCompass = rotationVectorSensor != null || (accelerometerSensor != null && magnetometerSensor != null),
        hasMotion = linearAccelSensor != null || accelerometerSensor != null,
        orientationSource = when {
            rotationVectorSensor != null -> "Rotation Vector"
            accelerometerSensor != null && magnetometerSensor != null -> "Accel + Magnetometer"
            accelerometerSensor != null -> "Accelerometer (Tilt Only)"
            else -> "Unavailable"
        },
        motionSource = when {
            linearAccelSensor != null -> "Linear Acceleration"
            accelerometerSensor != null -> "Accelerometer (Filtered)"
            else -> "Unavailable"
        }
    )

    fun observeProximity(): Flow<ProximityUpdate> = callbackFlow {
        val manager = sensorManager
        val sensor = proximitySensor
        if (manager == null || sensor == null) {
            close()
            return@callbackFlow
        }

        val maxRange = sensor.maximumRange
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event != null && event.sensor.type == Sensor.TYPE_PROXIMITY && event.values.isNotEmpty()) {
                    val distance = event.values[0]
                    if (!distance.isNaN() && distance.isFinite()) {
                        val covered = maxRange > 0f && distance < maxRange
                        trySend(ProximityUpdate(isCovered = covered, distanceCm = distance))
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        if (!registered) {
            close()
            return@callbackFlow
        }

        awaitClose { manager.unregisterListener(listener) }
    }

    fun observeOrientation(): Flow<OrientationState> = callbackFlow {
        val manager = sensorManager
        if (manager == null) {
            close()
            return@callbackFlow
        }

        val rotVec = rotationVectorSensor
        val accel = accelerometerSensor
        val mag = magnetometerSensor

        if (rotVec != null) {
            val rotationMatrix = FloatArray(9)
            val orientationAngles = FloatArray(3)
            var lastEmitMs = 0L

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    if (event == null || event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
                    val now = System.currentTimeMillis()
                    if (now - lastEmitMs < ORIENTATION_THROTTLE_MS) return
                    lastEmitMs = now

                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    SensorManager.getOrientation(rotationMatrix, orientationAngles)
                    val azimuth = ((Math.toDegrees(orientationAngles[0].toDouble()) + 360.0) % 360.0).toFloat()
                    val pitch = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
                    val roll = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
                    trySend(
                        OrientationState(
                            pitchDeg = pitch,
                            rollDeg = roll,
                            azimuthDeg = azimuth,
                            postureLabel = FusionAnalytics.classifyPosture(pitch, roll),
                            compassLabel = FusionAnalytics.azimuthToCompass(azimuth)
                        )
                    )
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            val registered = manager.registerListener(listener, rotVec, SensorManager.SENSOR_DELAY_UI)
            if (!registered) {
                close()
                return@callbackFlow
            }
            awaitClose { manager.unregisterListener(listener) }
        } else if (accel != null) {
            val gravity = FloatArray(3)
            val geomagnetic = FloatArray(3)
            var hasGravity = false
            var hasMag = false
            val rotationMatrix = FloatArray(9)
            val orientationAngles = FloatArray(3)
            var lastEmitMs = 0L

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    if (event == null) return
                    when (event.sensor.type) {
                        Sensor.TYPE_ACCELEROMETER -> {
                            System.arraycopy(event.values, 0, gravity, 0, 3)
                            hasGravity = true
                        }
                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                            hasMag = true
                        }
                    }
                    if (!hasGravity) return
                    val now = System.currentTimeMillis()
                    if (now - lastEmitMs < ORIENTATION_THROTTLE_MS) return
                    lastEmitMs = now

                    if (hasMag && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        val azimuth = ((Math.toDegrees(orientationAngles[0].toDouble()) + 360.0) % 360.0).toFloat()
                        val pitch = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
                        val roll = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
                        trySend(
                            OrientationState(
                                pitchDeg = pitch,
                                rollDeg = roll,
                                azimuthDeg = azimuth,
                                postureLabel = FusionAnalytics.classifyPosture(pitch, roll),
                                compassLabel = FusionAnalytics.azimuthToCompass(azimuth)
                            )
                        )
                    } else {
                        // Tilt-only fallback using gravity vector.
                        val gx = gravity[0].toDouble()
                        val gy = gravity[1].toDouble()
                        val gz = gravity[2].toDouble()
                        val gNorm = sqrt(gx * gx + gy * gy + gz * gz).coerceAtLeast(1e-5)
                        val pitch = Math.toDegrees(kotlin.math.asin((-gy / gNorm).coerceIn(-1.0, 1.0))).toFloat()
                        val roll = Math.toDegrees(kotlin.math.atan2(gx, gz)).toFloat()
                        trySend(
                            OrientationState(
                                pitchDeg = pitch,
                                rollDeg = roll,
                                azimuthDeg = null,
                                postureLabel = FusionAnalytics.classifyPosture(pitch, roll),
                                compassLabel = "--"
                            )
                        )
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            val accelOk = manager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            val magOk = if (mag != null) {
                manager.registerListener(listener, mag, SensorManager.SENSOR_DELAY_UI)
            } else {
                false
            }
            if (!accelOk && !magOk) {
                close()
                return@callbackFlow
            }
            awaitClose { manager.unregisterListener(listener) }
        } else {
            close()
        }
    }

    fun observeMotionScore(): Flow<Float> = callbackFlow {
        val manager = sensorManager
        val linear = linearAccelSensor
        val accel = accelerometerSensor
        if (manager == null || (linear == null && accel == null)) {
            close()
            return@callbackFlow
        }

        val gravity = FloatArray(3)
        var gravityInitialized = false
        var smoothedScore = 0f
        var lastEmitMs = 0L

        val targetSensor = linear ?: accel!!
        val useHighPass = linear == null

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null || event.values.size < 3) return
                val ax: Float
                val ay: Float
                val az: Float
                if (useHighPass) {
                    val alpha = 0.8f
                    if (!gravityInitialized) {
                        gravity[0] = event.values[0]
                        gravity[1] = event.values[1]
                        gravity[2] = event.values[2]
                        gravityInitialized = true
                    } else {
                        gravity[0] = alpha * gravity[0] + (1f - alpha) * event.values[0]
                        gravity[1] = alpha * gravity[1] + (1f - alpha) * event.values[1]
                        gravity[2] = alpha * gravity[2] + (1f - alpha) * event.values[2]
                    }
                    ax = event.values[0] - gravity[0]
                    ay = event.values[1] - gravity[1]
                    az = event.values[2] - gravity[2]
                } else {
                    ax = event.values[0]
                    ay = event.values[1]
                    az = event.values[2]
                }

                val magnitude = sqrt(ax * ax + ay * ay + az * az)
                val instantScore = FusionAnalytics.accelerationToMotionScore(magnitude)
                // Light EMA smoothing to avoid noisy single-frame spikes.
                smoothedScore = smoothedScore * 0.7f + instantScore * 0.3f

                val now = System.currentTimeMillis()
                if (now - lastEmitMs >= MOTION_THROTTLE_MS) {
                    lastEmitMs = now
                    trySend(smoothedScore)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = manager.registerListener(listener, targetSensor, SensorManager.SENSOR_DELAY_UI)
        if (!registered) {
            close()
            return@callbackFlow
        }
        awaitClose { manager.unregisterListener(listener) }
    }

    fun observeBatteryTempC(): Flow<Float?> = callbackFlow {
        fun extractTemp(intent: Intent?): Float? {
            val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                ?: return null
            if (tenths == Int.MIN_VALUE) return null
            val celsius = tenths / 10f
            return celsius.takeIf { it in -40f..120f }
        }

        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                trySend(extractTemp(intent))
            }
        }

        val initialIntent = ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        trySend(extractTemp(initialIntent))

        awaitClose {
            try {
                appContext.unregisterReceiver(receiver)
            } catch (_: IllegalArgumentException) {
                // Already unregistered
            }
        }
    }

    companion object {
        private const val ORIENTATION_THROTTLE_MS = 200L
        private const val MOTION_THROTTLE_MS = 200L
    }
}
