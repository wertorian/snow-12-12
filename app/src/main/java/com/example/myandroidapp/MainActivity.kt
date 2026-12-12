package com.example.myandroidapp

import android.content.Context
import android.graphics.*
import android.hardware.*
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : AppCompatActivity(), SensorEventListener {
    private lateinit var sm: SensorManager
    private var gyro: Sensor? = null
    private lateinit var view: SnowPileView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        view = SnowPileView(this)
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
        val rx = e.values[0]
        val ry = e.values[1]
        val rz = e.values[2]
        val energy = abs(rx) + abs(ry) + abs(rz)

        // Наклон сдвигает снежинки и кучку
        view.tiltX = (view.tiltX * 0.85f) + (-ry * 0.6f)

        // Встряска трясет кучку и подбрасывает снег вверх
        if (energy > 0.6f) {
            view.shake = (view.shake + energy * 2.2f).coerceAtMost(28f)
            view.liftForce = (view.liftForce + energy * 1.3f).coerceAtMost(13f)
        }
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
}

private class SnowPileView(context: Context) : View(context) {
    private val flakePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val pilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val pilePath = Path()

    private var bg: Bitmap? = null
    private var phase = 0f

    // Высота кучки по столбцам экрана (заполняется при onSizeChanged)
    private var pileHeights = FloatArray(0)
    private val cols = 64

    // 80 снежинок: [x, y, vx, vy, radius, wobble]
    private val n = 80
    private val flakes = FloatArray(n * 6) { i ->
        when (i % 6) {
            0 -> Random.nextFloat() * 1080f
            1 -> Random.nextFloat() * 1600f
            2 -> Random.nextFloat() * 1.2f - 0.6f
            3 -> Random.nextFloat() * 1.5f + 1.0f
            4 -> Random.nextFloat() * 6f + 3f
            else -> Random.nextFloat() * 6.28f
        }
    }

    var tiltX = 0f
    var shake = 0f
    var liftForce = 0f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w <= 0 || h <= 0) return

        if (bg == null) {
            val raw = BitmapFactory.decodeResource(resources, R.drawable.pong_bg)
            bg = Bitmap.createScaledBitmap(raw, w, h, true)
        }
        if (pileHeights.size != cols) {
            pileHeights = FloatArray(cols) { idx ->
                val norm = (idx.toFloat() / (cols - 1)) * 2f - 1f
                // Холм внизу: выше в центре, ниже по краям
                (1f - norm * norm * 0.55f) * 90f
            }
        }
    }

    private fun pileYAt(x: Float): Float {
        if (pileHeights.isEmpty() || width <= 0) return height.toFloat()
        val c = ((x / width) * (cols - 1)).toInt().coerceIn(0, cols - 1)
        return height - pileHeights[c]
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0 || pileHeights.isEmpty()) return

        bg?.let { canvas.drawBitmap(it, 0f, 0f, null) } ?: canvas.drawColor(Color.BLACK)

        phase += 0.05f
        shake *= 0.90f
        liftForce *= 0.93f

        // При сильной встряске часть сугроба поднимается вверх в виде снежинок
        if (liftForce > 3.5f) {
            for (c in 0 until cols) {
                if (pileHeights[c] > 25f && Random.nextFloat() < 0.25f) {
                    pileHeights[c] = (pileHeights[c] - 4f).coerceAtLeast(20f)
                }
            }
        }

        // Сглаживаем профиль кучки, чтобы снег не торчал острыми пиками
        val copy = pileHeights.copyOf()
        for (c in 1 until cols - 1) {
            pileHeights[c] = (copy[c - 1] + copy[c] * 2f + copy[c + 1]) * 0.25f
        }

        val jitterX = if (shake > 0.4f) (Random.nextFloat() - 0.5f) * shake else 0f
        val jitterY = if (shake > 0.4f) (Random.nextFloat() - 0.5f) * shake * 0.6f else 0f

        // 1. Движение снежинок и попадание в кучку
        for (k in 0 until n) {
            val idx = k * 6
            var x = flakes[idx]
            var y = flakes[idx + 1]
            var vx = flakes[idx + 2]
            var vy = flakes[idx + 3]
            val r = flakes[idx + 4]
            val wob = flakes[idx + 5]

            val targetVx = sin(phase + wob) * 0.8f + tiltX
            val targetVy = (1.1f + r * 0.18f) - liftForce

            vx = vx * 0.9f + targetVx * 0.1f + jitterX * 0.08f
            vy = vy * 0.9f + targetVy * 0.1f + jitterY * 0.08f

            x += vx
            y += vy

            if (x < 0f) x += width.toFloat() else if (x > width) x -= width.toFloat()
            if (y < -r * 2f) {
                y = height * 0.4f
                vy = -liftForce * 0.5f
            }

            val surfaceY = pileYAt(x)
            if (y + r >= surfaceY && vy >= 0f) {
                val c = ((x / width) * (cols - 1)).toInt().coerceIn(0, cols - 1)
                pileHeights[c] = (pileHeights[c] + r * 0.35f).coerceAtMost(height * 0.35f)
                x = Random.nextFloat() * width
                y = -r * 2f
                vx = tiltX * 0.4f
                vy = 1.5f
            }

            flakes[idx] = x
            flakes[idx + 1] = y
            flakes[idx + 2] = vx
            flakes[idx + 3] = vy

            flakePaint.alpha = 230
            canvas.drawCircle(x + jitterX * 0.4f, y + jitterY * 0.4f, r, flakePaint)
        }

        // 2. Отрисовка трясущейся кучки снега внизу
        pilePath.reset()
        val step = width.toFloat() / (cols - 1)
        val firstY = height - pileHeights[0] + jitterY
        pilePath.moveTo(0f + jitterX, firstY)
        for (c in 1 until cols) {
            val px = c * step + jitterX
            val py = height - pileHeights[c] + jitterY
            pilePath.lineTo(px, py)
        }
        pilePath.lineTo(width.toFloat(), height.toFloat())
        pilePath.lineTo(0f, height.toFloat())
        pilePath.close()

        canvas.drawPath(pilePath, pilePaint)

        postInvalidateOnAnimation()
    }
}
