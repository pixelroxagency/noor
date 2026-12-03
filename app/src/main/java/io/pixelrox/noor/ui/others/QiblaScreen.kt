package io.pixelrox.noor.ui.others

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.pixelrox.noor.R
import io.pixelrox.noor.data.NoorDeps
import io.pixelrox.noor.ui.components.NoorTopBar
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private const val KAABA_LAT = 21.4225
private const val KAABA_LON = 39.8262

/** Bearing in degrees (0 = North, clockwise) from [lat]/[lon] to the Kaaba. */
fun qiblaBearing(lat: Double, lon: Double): Double {
    val lat1 = Math.toRadians(lat)
    val lat2 = Math.toRadians(KAABA_LAT)
    val dLon = Math.toRadians(KAABA_LON - lon)
    val y = sin(dLon) * cos(lat2)
    val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
    return (Math.toDegrees(atan2(y, x)) + 360) % 360
}

fun cardinalDirection(degrees: Double): String = when (((degrees + 22.5) % 360).toInt() / 45) {
    0 -> "N"
    1 -> "NE"
    2 -> "E"
    3 -> "SE"
    4 -> "S"
    5 -> "SW"
    6 -> "W"
    else -> "NW"
}

/**
 * Qibla compass. The dial rotates with the phone using SensorManager
 * (accelerometer + magnetometer); the gold arrow points at the qibla
 * bearing, so turning until it is under the fixed triangle at the top
 * faces the Kaaba.
 *
 * NOTE: sensor accuracy must be verified on a real phone — magnetometer
 * readings vary by device and nearby metal, and the dial should be
 * calibrated by moving the phone in a figure-8.
 */
@Composable
fun QiblaScreen(navController: NavController) {
    val context = LocalContext.current
    val settings by NoorDeps.settingsRepository.settings
        .collectAsState(initial = NoorDeps.settingsRepository.defaultSettings)
    var azimuth by remember { mutableStateOf<Float?>(null) }
    var hasCompass by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (accelerometer == null || magnetometer == null) {
            hasCompass = false
            return@DisposableEffect onDispose {}
        }
        var gravity: FloatArray? = null
        var geomagnetic: FloatArray? = null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> gravity = event.values.clone()
                    Sensor.TYPE_MAGNETIC_FIELD -> geomagnetic = event.values.clone()
                }
                val g = gravity ?: return
                val m = geomagnetic ?: return
                val r = FloatArray(9)
                val orientation = FloatArray(3)
                if (SensorManager.getRotationMatrix(r, null, g, m)) {
                    SensorManager.getOrientation(r, orientation)
                    azimuth = Math.toDegrees(orientation[0].toDouble()).toFloat()
                }
            }
            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
        sensorManager.registerListener(listener, magnetometer, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensorManager.unregisterListener(listener) }
    }

    val bearing = qiblaBearing(settings.latitude, settings.longitude)
    val heading = azimuth ?: 0f
    val relative = ((bearing - heading) % 360 + 360) % 360
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface

    Column(modifier = Modifier.fillMaxSize()) {
        NoorTopBar(stringResource(R.string.qibla_title), navController)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.qibla_degrees, "%.0f".format(bearing)),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                cardinalDirection(bearing),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                Canvas(modifier = Modifier.size(280.dp)) {
                    val center = Offset(size.width / 2, size.height / 2)
                    val radius = size.minDimension / 2 - 8.dp.toPx()
                    // Outer ring.
                    drawCircle(color = onSurface, radius = radius, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
                    // North tick + Kaaba arrow, rotated so the dial follows the phone.
                    rotate(degrees = -heading) {
                        // North marker.
                        drawLine(
                            color = primary,
                            start = center + Offset(0f, -radius),
                            end = center + Offset(0f, -radius + 24.dp.toPx()),
                            strokeWidth = 6.dp.toPx(),
                        )
                        // Kaaba arrow: a long needle pointing at the qibla
                        // bearing — a gold triangle from near the centre to
                        // the ring, with a short tail on the opposite side.
                        // (The old gold dot was easy to miss; the arrow
                        // shows the direction at a glance.)
                        val angle = Math.toRadians(bearing)
                        val dir = Offset(
                            sin(angle).toFloat(),
                            (-cos(angle)).toFloat(),
                        )
                        val perp = Offset(dir.y, -dir.x)
                        val tip = center + dir * (radius - 18.dp.toPx())
                        val base = center + dir * 30.dp.toPx()
                        val halfWidth = 13.dp.toPx()
                        val arrow = androidx.compose.ui.graphics.Path().apply {
                            moveTo(tip.x, tip.y)
                            lineTo((base + perp * halfWidth).x, (base + perp * halfWidth).y)
                            lineTo((base - perp * halfWidth).x, (base - perp * halfWidth).y)
                            close()
                        }
                        drawPath(arrow, color = Color(0xFFC9A227))
                        // Tail: short dark triangle pointing the other way.
                        val tailTip = center - dir * (radius * 0.38f)
                        val tail = androidx.compose.ui.graphics.Path().apply {
                            moveTo(tailTip.x, tailTip.y)
                            lineTo((center + perp * 8.dp.toPx()).x, (center + perp * 8.dp.toPx()).y)
                            lineTo((center - perp * 8.dp.toPx()).x, (center - perp * 8.dp.toPx()).y)
                            close()
                        }
                        drawPath(tail, color = onSurface.copy(alpha = 0.55f))
                        drawCircle(color = onSurface, radius = 6.dp.toPx(), center = center)
                    }
                    // Fixed triangle pointer at the top: turn the phone
                    // until the gold arrow points at it.
                    val pointer = androidx.compose.ui.graphics.Path().apply {
                        moveTo(center.x, center.y - radius + 4.dp.toPx())
                        lineTo(center.x - 11.dp.toPx(), center.y - radius - 16.dp.toPx())
                        lineTo(center.x + 11.dp.toPx(), center.y - radius - 16.dp.toPx())
                        close()
                    }
                    drawPath(pointer, color = Color(0xFFC9A227))
                }
            }
            Text(
                stringResource(R.string.qibla_kaaba) + " — ${"%.0f".format(relative)}° " +
                    if (relative < 180) "→" else "←",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            if (!hasCompass) {
                Text(
                    stringResource(R.string.qibla_no_sensor),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
            Text(
                stringResource(R.string.qibla_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(
                    R.string.qibla_your_location,
                    "%.4f".format(settings.latitude),
                    "%.4f".format(settings.longitude),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
