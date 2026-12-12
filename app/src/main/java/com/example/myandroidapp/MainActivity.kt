package com.example.myandroidapp

import android.content.Context
import android.graphics.*
import android.hardware.*
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : AppCompatActivity(), SensorEventListener {
    private lateinit var sm: SensorManager
    private var gyro: Sensor? = null
    private lateinit var view: SnowGlobeView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        view = SnowGlobeView(this)
        setContentView(view)
    }

    override fun onResume() {
        super.onResume()
        gyro?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    override fun onPause() {
        super.onPause()
        sm.unregisterListener(this)
    }

    override fun onSensorChanged(e: SensorEvent?) {
        e ?: return
        val rotX = e.values[0]
        val rotY = e.values[1]
        val rotZ = e.values[2]
        val energy = abs(rotX) + abs(rotY) + abs(rotZ)

        // Встряска поднимает снежинки вверх и закручивает вихрь
        if (energy > 0.5f) {
            view.updraft = (view.updraft + energy * 1.4f).coerceAtMost(14f)
            view.swirl = (view.swirl + rotZ * 0.25f).coerceIn(-1.5f, 1.5f)
        }
        // Наклон задает плавный снос в воде шара
        view.tiltX = (view.tiltX * 0.85f) + (-rotY * 0.45f)
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
}

private class SnowGlobeView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private var bg: Bitmap? = null
    private var phase = 0f

    // 90 снежинок: [x, y, vx, vy, radius, wobblePhase]
    private val n = 90
    private val data = FloatArray(n * 6) { i ->
        when (i % 6) {
            0 -> Random.nextFloat() * 1080f
            1 -> Random.nextFloat() * 1920f
            2 -> Random.nextFloat() * 1.2f - 0.6f
            3 -> Random.nextFloat() * 1.5f + 0.8f
            4 -> Random.nextFloat() * 6f + 3f
            else -> Random.nextFloat() * 6.28f
        }
    }

    var tiltX = 0f
    var updraft = 0f
    var swirl = 0f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w > 0 && h > 0 && bg == null) {
            val raw = BitmapFactory.decodeResource(resources, R.drawable.pong_bg)
            bg = Bitmap.createScaledBitmap(raw, w, h, true)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        bg?.let { canvas.drawBitmap(it, 0f, 0f, null) } ?: canvas.drawColor(Color.BLACK)

        phase += 0.04f
        updraft *= 0.94f // поток вверх затухает, и снег снова оседает
        swirl *= 0.95f

        val cx = width * 0.5f
        val cy = height * 0.5f

        for (k in 0 until n) {
            val idx = k * 6
            var x = data[idx]
            var y = data[idx + 1]
            var vx = data[idx + 2]
            var vy = data[idx + 3]
            val r = data[idx + 4]
            val wPhase = data[idx + 5]

            // Плавное покачивание в воде + наклон + вихрь вокруг центра
            val dx = x - cx
            val dy = y - cy
            val swirlVx = -dy * 0.002f * swirl
            val swirlVy = dx * 0.002f * swirl

            val targetVx = sin(phase + wPhase) * 0.7f + tiltX + swirlVx
            val targetVy = (0.9f + r * 0.15f) - updraft + swirlVy

            vx = vx * 0.9f + targetVx * 0.1f
            vy = vy * 0.9f + targetVy * 0.1f

            x += vx
            y += vy

            // Границы экрана (включая верх при сильном подбросе вверх)
            if (x < -r) x = width + r else if (x > width + r) x = -r
            if (y > height + r) {
                y = -r
                x = Random.nextFloat() * width
            } else if (y < -r * 2f) {
                y = height + r
            }

            data[idx] = x
            data[idx + 1] = y
            data[idx + 2] = vx
            data[idx + 3] = vy

            paint.alpha = (150 + (r * 17).toInt()).coerceIn(150, 255)
            canvas.drawCircle(x, y, r, paint)
        }

        postInvalidateOnAnimation()
    }
}
