package io.github.carrisma1978.carpibtmusic

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.media.audiofx.Visualizer
import android.os.SystemClock
import android.util.Log
import android.view.View
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/**
 * Spectrum analyser in the album-art space. Reads what is playing through Android's
 * Visualizer on the output mix (session 0), which includes the Bluetooth music.
 * Four styles: 0 classic bars, 1 LED segments, 2 mirrored, 3 smooth line.
 */
class SpectrumView(context: Context) : View(context) {
    companion object {
        const val BANDS = 24
        val STYLE_NAMES = arrayOf("Classic bars", "LED segments", "Mirrored", "Smooth line")
    }

    var style = 0
        set(v) { if (v != field) { field = v; labelUntil = SystemClock.uptimeMillis() + 1500; invalidate() } }

    private val target = FloatArray(BANDS)
    private val level = FloatArray(BANDS)
    private val peak = FloatArray(BANDS)
    private var visualizer: Visualizer? = null
    private var problem: String? = null
    private var labelUntil = 0L

    /** Graph colour, chosen by long-pressing the analyser. */
    var colour = context.getColor(R.color.accent)
        set(v) { field = v; invalidate() }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 20f; textAlign = Paint.Align.CENTER
    }
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.bar) }
    private val rect = RectF()
    private val path = Path()

    /** Start reading the sound (needs the RECORD_AUDIO permission). */
    fun startCapture() {
        if (visualizer != null) return
        try {
            val v = Visualizer(0)
            v.enabled = false
            v.captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
            val rateHz = v.samplingRate / 1000f
            v.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(vis: Visualizer?, w: ByteArray?, rate: Int) {}
                override fun onFftDataCapture(vis: Visualizer?, fft: ByteArray?, rate: Int) {
                    if (fft != null) bands(fft, rateHz)
                }
            }, Visualizer.getMaxCaptureRate(), false, true)
            v.enabled = true
            visualizer = v
            problem = null
            Log.i(BtMusic.TAG, "visualizer on: ${v.captureSize} samples at $rateHz Hz")
        } catch (e: Exception) {
            problem = "Spectrum analyser not available"
            Log.w(BtMusic.TAG, "visualizer: ${e.message}")
        }
        invalidate()
    }

    fun stopCapture() {
        visualizer?.let { try { it.enabled = false; it.release() } catch (_: Exception) {} }
        visualizer = null
        target.fill(0f)
    }

    fun setProblem(s: String?) { problem = s; invalidate() }

    /** FFT bytes → 24 bands spaced evenly in pitch, 50 Hz to 16 kHz. */
    private fun bands(fft: ByteArray, rateHz: Float) {
        val bins = fft.size / 2
        val hzPerBin = rateHz / fft.size
        for (b in 0 until BANDS) {
            val lo = 50f * (16000f / 50f).pow(b / BANDS.toFloat())
            val hi = 50f * (16000f / 50f).pow((b + 1) / BANDS.toFloat())
            val k0 = (lo / hzPerBin).toInt().coerceIn(1, bins - 1)
            val k1 = (hi / hzPerBin).toInt().coerceIn(k0, bins - 1)
            var m = 0.0
            for (k in k0..k1) m = max(m, hypot(fft[2 * k].toDouble(), fft[2 * k + 1].toDouble()))
            // ~0..45 dB → 0..1
            target[b] = (20 * log10(m + 1) / 42.0).toFloat().coerceIn(0f, 1f)
        }
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        rect.set(0f, 0f, w, h)
        c.drawRoundRect(rect, 16f, 16f, bg)

        for (i in 0 until BANDS) {
            level[i] = if (target[i] > level[i]) level[i] + (target[i] - level[i]) * 0.6f
                       else max(target[i], level[i] - 0.025f)
            peak[i] = if (level[i] > peak[i]) level[i] else max(0f, peak[i] - 0.008f)
        }

        val pad = 20f
        val l = pad; val r = w - pad; val t = pad; val b = h - pad
        when (style) {
            0 -> drawBars(c, l, r, t, b)
            1 -> drawLeds(c, l, r, t, b)
            2 -> drawMirrored(c, l, r, t, b)
            else -> drawLine(c, l, r, t, b)
        }

        problem?.let { c.drawText(it, w / 2, h / 2, textPaint) }
        if (SystemClock.uptimeMillis() < labelUntil) c.drawText(STYLE_NAMES[style], w / 2, t + 24f, textPaint)
        postInvalidateOnAnimation()
    }

    private fun drawBars(c: Canvas, l: Float, r: Float, t: Float, b: Float) {
        val gap = 4f
        val bw = (r - l - gap * (BANDS - 1)) / BANDS
        fill.color = colour
        for (i in 0 until BANDS) {
            val x = l + i * (bw + gap)
            val top = b - level[i] * (b - t)
            c.drawRect(x, top, x + bw, b, fill)
            val py = b - peak[i] * (b - t)
            c.drawRect(x, py - 4f, x + bw, py, fill)
        }
    }

    private fun drawLeds(c: Canvas, l: Float, r: Float, t: Float, b: Float) {
        val rows = 16; val gap = 4f
        val bw = (r - l - gap * (BANDS - 1)) / BANDS
        val sh = (b - t - gap * (rows - 1)) / rows
        for (i in 0 until BANDS) {
            val x = l + i * (bw + gap)
            val lit = Math.round(level[i] * rows)
            val pk = (peak[i] * rows).toInt().coerceAtMost(rows - 1)
            for (row in 0 until rows) {
                val y = b - row * (sh + gap)
                val on = row < lit || (row == pk && peak[i] > 0.05f)
                // The chosen colour, darker at the bottom and full brightness at the top.
                fill.color = if (on) shade(colour, 0.5f + 0.5f * row / (rows - 1)) else 0xFF262626.toInt()
                c.drawRect(x, y - sh, x + bw, y, fill)
            }
        }
    }

    private fun shade(c: Int, f: Float) = Color.rgb(
        (Color.red(c) * f).toInt(), (Color.green(c) * f).toInt(), (Color.blue(c) * f).toInt()
    )

    private fun drawMirrored(c: Canvas, l: Float, r: Float, t: Float, b: Float) {
        val gap = 4f
        val bw = (r - l - gap * (BANDS - 1)) / BANDS
        val mid = (t + b) / 2
        fill.color = colour
        for (i in 0 until BANDS) {
            val x = l + i * (bw + gap)
            val hh = max(1.5f, level[i] * (b - t) / 2)
            rect.set(x, mid - hh, x + bw, mid + hh)
            c.drawRoundRect(rect, bw / 2, bw / 2, fill)
        }
    }

    private fun drawLine(c: Canvas, l: Float, r: Float, t: Float, b: Float) {
        val step = (r - l) / (BANDS - 1)
        fun y(i: Int) = b - level[i] * (b - t)
        path.reset()
        path.moveTo(l, y(0))
        for (i in 1 until BANDS) {
            val x0 = l + (i - 1) * step; val x1 = l + i * step
            val xm = (x0 + x1) / 2
            path.cubicTo(xm, y(i - 1), xm, y(i), x1, y(i))
        }
        stroke.color = colour
        c.drawPath(path, stroke)
        path.lineTo(r, b); path.lineTo(l, b); path.close()
        fill.color = (colour and 0x00FFFFFF) or 0x66000000
        c.drawPath(path, fill)
    }
}
