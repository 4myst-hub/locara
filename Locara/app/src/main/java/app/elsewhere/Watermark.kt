package app.elsewhere

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.TextPaint
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout

/** Watermark look and position, saved between sessions. x and y are 0..1 inside the free area. */
class WmConfig(private val prefs: SharedPreferences) {
    var x = prefs.getFloat("x", 0f)
    var y = prefs.getFloat("y", 1f)
    var style = prefs.getInt("style", 0)
    var size = prefs.getInt("size", 1)
    var opacity = prefs.getInt("op", 90)
    var color = prefs.getInt("col", 0)
    var name = prefs.getBoolean("name", true)
    var coords = prefs.getBoolean("coords", true)
    var time = prefs.getBoolean("time", true)
    var grid = prefs.getBoolean("grid", false)
    var weather = prefs.getBoolean("wx", true)
    fun save() {
        prefs.edit().putFloat("x", x).putFloat("y", y).putInt("style", style).putInt("size", size).putInt("op", opacity).putInt("col", color)
            .putBoolean("name", name).putBoolean("coords", coords).putBoolean("time", time).putBoolean("grid", grid).putBoolean("wx", weather).apply()
    }
}

/** Everything the overlay shows, read from SimState at one instant. */
class Snap(val name: String, val region: String, val coords: String, val date: String, val time: String, val tz: String, val weather: String = "")

object Watermark {
    private val LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL)
    private val REG = Typeface.create("sans-serif", Typeface.NORMAL)
    private val MED = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    @Volatile var weather = ""

    fun snapshot() = Snap(SimState.name, SimState.region, SimState.coordText(), SimState.dateText(), SimState.timeText(), SimState.tzLabel(), weather)

    /** Draws the overlay for a canvas of w x h and returns the block it covered. Layout scales with width. */
    fun draw(c: Canvas, w: Float, h: Float, cfg: WmConfig, s: Snap): RectF {
        val u = w / 360f
        val k = floatArrayOf(.85f, 1f, 1.2f)[cfg.size.coerceIn(0, 2)]
        val tc = intArrayOf(0xFFF2F2F3.toInt(), 0xFFC4C5CC.toInt(), 0xFFD6B678.toInt())[cfg.color.coerceIn(0, 2)]
        val al = (cfg.opacity * 255 / 100).coerceIn(0, 255)
        class L(val t: String, val sz: Float, val tf: Typeface, val dim: Boolean)
        val ls = ArrayList<L>()
        if (cfg.name) { ls.add(L(s.name, 17f * k, LIGHT, false)); if (s.region.isNotEmpty()) ls.add(L(s.region, 10.5f * k, REG, true)) }
        if (cfg.coords) ls.add(L(s.coords, 11f * k, REG, false))
        if (cfg.time) ls.add(L(s.date + "  ·  " + s.time + "  " + s.tz, 11f * k, REG, false))
        if (cfg.weather && s.weather.isNotEmpty()) ls.add(L(s.weather, 11f * k, REG, false))
        val tag = "SIMULATED · LOCARA"
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val pad = 10f * u; val tagSz = 8f * u
        val maxW = if (cfg.style == 2) w - 2 * pad else w * .92f - 2 * pad
        val texts = ls.map { l -> p.typeface = l.tf; p.textSize = l.sz * u; TextUtils.ellipsize(l.t, TextPaint(p), maxW, TextUtils.TruncateAt.END).toString() }
        var tw = 0f; var th = 0f
        ls.forEachIndexed { i, l -> p.typeface = l.tf; p.textSize = l.sz * u; tw = maxOf(tw, p.measureText(texts[i])); th += l.sz * u * 1.32f }
        p.typeface = MED; p.textSize = tagSz; p.letterSpacing = .12f
        tw = maxOf(tw, p.measureText(tag) + tagSz * 1.4f); th += tagSz * 1.9f
        val bw = if (cfg.style == 2) w else tw + 2 * pad
        val bh = th + 2 * pad
        val m = if (cfg.style == 2) 0f else 12f * u
        val left = if (cfg.style == 2) 0f else m + cfg.x * maxOf(0f, w - bw - 2 * m)
        val top = m + cfg.y * maxOf(0f, h - bh - 2 * m)
        val r = RectF(left, top, left + bw, top + bh)
        p.letterSpacing = 0f
        if (cfg.style != 1) {
            val rad = if (cfg.style == 2) 0f else 10f * u
            p.style = Paint.Style.FILL; p.color = Color.BLACK; p.alpha = (al * .6f).toInt()
            c.drawRoundRect(r, rad, rad, p)
            if (cfg.style == 0) { p.style = Paint.Style.STROKE; p.strokeWidth = u; p.color = SILVER; p.alpha = (al * .35f).toInt(); c.drawRoundRect(r, rad, rad, p) }
            p.style = Paint.Style.FILL
        }
        var y = top + pad; val x = left + pad
        ls.forEachIndexed { i, l ->
            p.typeface = l.tf; p.textSize = l.sz * u; p.color = tc; p.alpha = if (l.dim) (al * .7f).toInt() else al
            if (cfg.style == 1) p.setShadowLayer(3f * u, 0f, 1f * u, 0xB0000000.toInt()) else p.clearShadowLayer()
            c.drawText(texts[i], x, y + l.sz * u, p)
            y += l.sz * u * 1.32f
        }
        p.typeface = MED; p.textSize = tagSz; p.letterSpacing = .12f; p.color = tc; p.alpha = (al * .85f).toInt()
        val ty = y + tagSz * 1.2f
        c.drawCircle(x + tagSz * .35f, ty - tagSz * .33f, tagSz * .28f, p)
        c.drawText(tag, x + tagSz * 1.4f, ty, p)
        p.clearShadowLayer(); p.letterSpacing = 0f
        return r
    }
}

/** Live overlay. Reads SimState every half second and can be dragged. */
class WatermarkView(ctx: Context, private val cfg: WmConfig) : View(ctx) {
    private var rect = RectF()
    private var dragging = false
    private var lx = 0f; private var ly = 0f
    private val h = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable { override fun run() { invalidate(); h.postDelayed(this, 500) } }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); h.post(ticker) }
    override fun onDetachedFromWindow() { h.removeCallbacks(ticker); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        if (!SimState.active) { rect = RectF(); return }
        rect = Watermark.draw(c, width.toFloat(), height.toFloat(), cfg, Watermark.snapshot())
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                if (!SimState.active || !rect.contains(e.x, e.y)) return false
                dragging = true; lx = e.x; ly = e.y; return true
            }
            MotionEvent.ACTION_MOVE -> if (dragging) {
                val m = if (cfg.style == 2) 0f else 12f * (width / 360f)
                val rx = maxOf(1f, width - rect.width() - 2 * m); val ry = maxOf(1f, height - rect.height() - 2 * m)
                if (cfg.style != 2) cfg.x = (cfg.x + (e.x - lx) / rx).coerceIn(0f, 1f)
                cfg.y = (cfg.y + (e.y - ly) / ry).coerceIn(0f, 1f)
                lx = e.x; ly = e.y; invalidate(); return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (dragging) { dragging = false; cfg.save(); return true }
        }
        return false
    }
}

/** Rule-of-thirds grid. */
class ThirdsView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFFFFF; strokeWidth = 1f * resources.displayMetrics.density }
    override fun onDraw(c: Canvas) {
        for (i in 1..2) {
            c.drawLine(width * i / 3f, 0f, width * i / 3f, height.toFloat(), p)
            c.drawLine(0f, height * i / 3f, width.toFloat(), height * i / 3f, p)
        }
    }
}

/** Keeps the viewfinder at 3:4 and as large as the space allows, like a real camera. */
class RatioFrame(ctx: Context) : FrameLayout(ctx) {
    override fun onMeasure(w: Int, h: Int) {
        val mw = MeasureSpec.getSize(w); val mh = MeasureSpec.getSize(h)
        var ww = mw; var hh = mw * 4 / 3
        if (hh > mh) { hh = mh; ww = mh * 3 / 4 }
        super.onMeasure(MeasureSpec.makeMeasureSpec(ww, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(hh, MeasureSpec.EXACTLY))
    }
}

/** Shutter button: silver ring with a pearl core. */
class ShutterView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density
    override fun onDraw(c: Canvas) {
        val r = width / 2f
        p.style = Paint.Style.STROKE; p.strokeWidth = 4f * d; p.color = SILVER
        c.drawCircle(r, r, r - 3f * d, p)
        p.style = Paint.Style.FILL; p.color = PEARL
        c.drawCircle(r, r, r - 11f * d, p)
    }
}
