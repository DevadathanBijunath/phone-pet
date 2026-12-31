package dev.phonepet.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dev.phonepet.ui.Motion
import kotlin.math.abs
import kotlin.math.sqrt

/** Feels how the phone is held, only while the pet is on the screen. This needs no permission. */
class MotionSensor(context: Context, private val motion: Motion) : SensorEventListener {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var jolts = 0
    private var firstJolt = 0L
    private var quietUntil = 0L

    fun start() {
        sensor?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sensors.unregisterListener(this)
        motion.tilt = 0f
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        // Lying flat on a table, small leanings mean nothing.
        val now = -x / SensorManager.GRAVITY_EARTH
        motion.tilt += (now.coerceIn(-1f, 1f) - motion.tilt) * .2f
        val force = sqrt(x * x + y * y + z * z)
        if (abs(force - SensorManager.GRAVITY_EARTH) < SHAKE || event.timestamp < quietUntil) return
        // A shake is a few jolts in a short time, not one knock.
        if (event.timestamp - firstJolt > SHAKE_TIME) {
            firstJolt = event.timestamp
            jolts = 0
        }
        if (++jolts >= JOLTS) {
            motion.shaken()
            jolts = 0
            quietUntil = event.timestamp + REST
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit

    private companion object {
        /** How much stronger or weaker than lying still a jolt is, in m/s². */
        const val SHAKE = 9f
        const val JOLTS = 4

        /** In nanoseconds. All jolts of one shake come in this time, and then there is a rest. */
        const val SHAKE_TIME = 700_000_000L
        const val REST = 1_500_000_000L
    }
}
