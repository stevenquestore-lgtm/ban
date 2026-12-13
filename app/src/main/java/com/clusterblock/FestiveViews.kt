package com.clusterblock

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.view.View
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** Падающий снег поверх экрана (касания не перехватывает). */
class SnowView(ctx: Context) : View(ctx) {
    private class Flake(var x: Float, var y: Float, val r: Float, val speed: Float, val phase: Float)

    private val d = resources.displayMetrics.density
    private val flakes = ArrayList<Flake>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private var last = 0L

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        flakes.clear()
        repeat(90) {
            flakes.add(
                Flake(
                    Random.nextFloat() * w, Random.nextFloat() * h,
                    d * (1f + Random.nextFloat() * 3f),
                    d * (25f + Random.nextFloat() * 55f),
                    Random.nextFloat() * 6.28f
                )
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dt = if (last == 0L) 0.016f else ((now - last) / 1000f).coerceAtMost(0.05f)
        last = now
        for (f in flakes) {
            f.y += f.speed * dt
            f.x += sin(now / 1000f + f.phase) * dt * d * 25f
            if (f.y > height + f.r) { f.y = -f.r; f.x = Random.nextFloat() * width }
            paint.alpha = (110 + (f.r / (d * 4f)) * 145).toInt().coerceIn(0, 255)
            canvas.drawCircle(f.x, f.y, f.r, paint)
        }
        postInvalidateOnAnimation()
    }
}

/** Мигающая гирлянда. */
class GarlandView(ctx: Context) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val colors = intArrayOf(
        Color.parseColor("#FF4D4D"), Color.parseColor("#FFD84D"), Color.parseColor("#4DFF88"),
        Color.parseColor("#4DB8FF"), Color.parseColor("#FF7AD9")
    )
    private val wire = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#37474F"); style = Paint.Style.STROKE; strokeWidth = d * 2f
    }
    private val bulb = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(View.MeasureSpec.getSize(widthMeasureSpec), (d * 46f).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val segs = 4
        val segW = w / segs
        val top = d * 6f
        val sag = d * 14f
        path.reset()
        for (i in 0 until segs) {
            val x0 = i * segW
            if (i == 0) path.moveTo(x0, top)
            path.quadTo(x0 + segW / 2f, top + 2f * sag, x0 + segW, top)
        }
        canvas.drawPath(path, wire)

        val now = SystemClock.uptimeMillis()
        val n = max(8, (w / (d * 38f)).toInt())
        val step = w / n
        for (k in 0 until n) {
            val x = k * step + step / 2f
            val seg = (x / segW).toInt().coerceAtMost(segs - 1)
            val t = (x - seg * segW) / segW
            val y = top + 4f * sag * t * (1f - t)
            val pulse = 0.55f + 0.45f * sin(now / 260f + k * 1.4f)
            val col = colors[k % colors.size]
            bulb.color = col; bulb.alpha = (45 * pulse).toInt()
            canvas.drawCircle(x, y + d * 7f, d * 11f, bulb)
            bulb.color = col; bulb.alpha = (150 + 105 * pulse).toInt()
            canvas.drawCircle(x, y + d * 7f, d * 5f, bulb)
        }
        postInvalidateOnAnimation()
    }
}
