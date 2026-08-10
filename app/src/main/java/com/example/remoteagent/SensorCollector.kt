package com.example.remoteagent

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * SensorCollector: Lists all device sensors
 * No permission required
 */
object SensorCollector {

    private const val TAG = "SensorCollector"

    suspend fun collect(context: Context): JsonObject {
        return try {
            val sensorManager =
                context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

            val result = JsonObject()
            val sensorsArray = JsonArray()

            val sensors = sensorManager.getSensorList(Sensor.TYPE_ALL)
            result.addProperty("count", sensors.size)

            sensors.forEach { sensor ->
                val sensorObj = JsonObject()
                sensorObj.addProperty("name", sensor.name)
                sensorObj.addProperty("type", getSensorTypeName(sensor.type))
                sensorObj.addProperty("type_id", sensor.type)
                sensorObj.addProperty("vendor", sensor.vendor)
                sensorObj.addProperty("power", sensor.power)
                sensorObj.addProperty("resolution", sensor.resolution)
                sensorObj.addProperty("max_range", sensor.maximumRange)
                sensorObj.addProperty("min_delay", sensor.minDelay)
                sensorObj.addProperty("max_delay", sensor.maxDelay)
                sensorObj.addProperty("version", sensor.version)

                sensorsArray.add(sensorObj)
            }

            result.add("sensors", sensorsArray)
            result
        } catch (e: Exception) {
            Log.e(TAG, "Error collecting sensors", e)
            JsonObject().apply {
                addProperty("error", e.message)
            }
        }
    }

    private fun getSensorTypeName(type: Int): String {
        return when (type) {
            Sensor.TYPE_ACCELEROMETER -> "accelerometer"
            Sensor.TYPE_MAGNETIC_FIELD -> "magnetic_field"
            Sensor.TYPE_ORIENTATION -> "orientation"
            Sensor.TYPE_GYROSCOPE -> "gyroscope"
            Sensor.TYPE_LIGHT -> "light"
            Sensor.TYPE_PRESSURE -> "pressure"
            Sensor.TYPE_TEMPERATURE -> "temperature"
            Sensor.TYPE_PROXIMITY -> "proximity"
            Sensor.TYPE_GRAVITY -> "gravity"
            Sensor.TYPE_LINEAR_ACCELERATION -> "linear_acceleration"
            Sensor.TYPE_ROTATION_VECTOR -> "rotation_vector"
            Sensor.TYPE_RELATIVE_HUMIDITY -> "relative_humidity"
            Sensor.TYPE_AMBIENT_TEMPERATURE -> "ambient_temperature"
            Sensor.TYPE_STEP_COUNTER -> "step_counter"
            Sensor.TYPE_STEP_DETECTOR -> "step_detector"
            Sensor.TYPE_HEART_RATE -> "heart_rate"
            5 -> "tilt_detector"
            6 -> "wake_gesture"
            7 -> "glance_gesture"
            8 -> "pick_up_gesture"
            else -> "unknown_$type"
        }
    }
}
