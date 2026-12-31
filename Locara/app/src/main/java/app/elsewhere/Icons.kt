package app.elsewhere

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.View

/** Thin monochrome icons drawn in code on a 24x24 grid. */
class IconDrawable(private val kind: String, private val color: Int, private val px: Int = -1) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun getIntrinsicWidth() = px
    override fun getIntrinsicHeight() = px
    override fun setAlpha(a: Int) { p.alpha = a }
    override fun setColorFilter(f: ColorFilter?) { p.colorFilter = f }
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    override fun draw(c: Canvas) {
        val b = bounds; val s = minOf(b.width(), b.height()).toFloat()
        c.save(); c.translate(b.left + (b.width() - s) / 2, b.top + (b.height() - s) / 2); c.scale(s / 24f, s / 24f)
        p.color = color; p.strokeWidth = 1.8f; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        val fill = { pa: Path -> p.style = Paint.Style.FILL; c.drawPath(pa, p) }
        val line = { pa: Path -> p.style = Paint.Style.STROKE; c.drawPath(pa, p) }
        fun pl(vararg v: Float): Path { val pa = Path(); pa.moveTo(v[0], v[1]); var i = 2; while (i < v.size) { pa.lineTo(v[i], v[i + 1]); i += 2 }; return pa }
        when (kind) {
            "pin" -> { val pa = Path(); pa.fillType = Path.FillType.EVEN_ODD; pa.moveTo(12f, 2.5f)
                pa.cubicTo(7.8f, 2.5f, 4.5f, 5.8f, 4.5f, 10f); pa.cubicTo(4.5f, 15.5f, 12f, 21.5f, 12f, 21.5f)
                pa.cubicTo(12f, 21.5f, 19.5f, 15.5f, 19.5f, 10f); pa.cubicTo(19.5f, 5.8f, 16.2f, 2.5f, 12f, 2.5f)
                pa.close(); pa.addCircle(12f, 10f, 3f, Path.Direction.CW); fill(pa) }
            "play" -> fill(pl(7f, 4.5f, 19f, 12f, 7f, 19.5f).apply { close() })
            "stop" -> { p.style = Paint.Style.FILL; c.drawRoundRect(6f, 6f, 18f, 18f, 2.5f, 2.5f, p) }
            "target" -> { p.style = Paint.Style.STROKE; c.drawCircle(12f, 12f, 6.5f, p)
                line(pl(12f, 2.5f, 12f, 6f)); line(pl(12f, 18f, 12f, 21.5f)); line(pl(2.5f, 12f, 6f, 12f)); line(pl(18f, 12f, 21.5f, 12f))
                p.style = Paint.Style.FILL; c.drawCircle(12f, 12f, 1.8f, p) }
            "arrow" -> fill(pl(3f, 11f, 21f, 3f, 13f, 21f, 11f, 13f).apply { close() })
            "star" -> { val pa = Path(); for (i in 0 until 10) { val r = if (i % 2 == 0) 9.5f else 4.2f; val a = -Math.PI / 2 + i * Math.PI / 5
                val x = (12 + r * Math.cos(a)).toFloat(); val y = (12.5 + r * Math.sin(a)).toFloat(); if (i == 0) pa.moveTo(x, y) else pa.lineTo(x, y) }
                pa.close(); fill(pa) }
            "search" -> { p.style = Paint.Style.STROKE; c.drawCircle(10.5f, 10.5f, 6.5f, p); line(pl(15.5f, 15.5f, 21f, 21f)) }
            "globe" -> { p.style = Paint.Style.STROKE; c.drawCircle(12f, 12f, 9f, p); line(pl(3f, 12f, 21f, 12f)); c.drawOval(RectF(7.5f, 3f, 16.5f, 21f), p) }
            "chev" -> line(pl(9f, 6f, 15f, 12f, 9f, 18f))
            "home" -> fill(pl(12f, 3.5f, 21f, 11.5f, 18.5f, 11.5f, 18.5f, 20f, 14f, 20f, 14f, 14.5f, 10f, 14.5f, 10f, 20f, 5.5f, 20f, 5.5f, 11.5f, 3f, 11.5f).apply { close() })
            "map" -> { line(pl(3f, 6f, 9f, 4f, 15f, 6f, 21f, 4f, 21f, 18f, 15f, 20f, 9f, 18f, 3f, 20f).apply { close() }); line(pl(9f, 4f, 9f, 18f)); line(pl(15f, 6f, 15f, 20f)) }
            "bookmark" -> line(pl(6f, 3.5f, 18f, 3.5f, 18f, 21f, 12f, 17f, 6f, 21f).apply { close() })
            "compass" -> { p.style = Paint.Style.STROKE; c.drawCircle(12f, 12f, 9f, p); fill(pl(15.8f, 8.2f, 13f, 13f, 8.2f, 15.8f, 11f, 11f).apply { close() }) }
            "person" -> { p.style = Paint.Style.STROKE; c.drawCircle(12f, 8f, 4f, p)
                val pa = Path(); pa.moveTo(4.5f, 20.5f); pa.cubicTo(4.5f, 15.5f, 19.5f, 15.5f, 19.5f, 20.5f); line(pa) }
            "camera" -> { p.style = Paint.Style.STROKE; c.drawRoundRect(3f, 7f, 21f, 20f, 3f, 3f, p); line(pl(8f, 7f, 9.5f, 4.5f, 14.5f, 4.5f, 16f, 7f)); c.drawCircle(12f, 13.5f, 3.8f, p) }
            "flip" -> { line(pl(5f, 9f, 19f, 9f)); line(pl(15f, 5f, 19f, 9f, 15f, 13f)); line(pl(19f, 15f, 5f, 15f)); line(pl(9f, 11f, 5f, 15f, 9f, 19f)) }
            "bolt" -> fill(pl(13f, 2f, 5f, 13.5f, 11f, 13.5f, 10f, 22f, 19f, 10f, 13f, 10f).apply { close() })
            "boltoff" -> { fill(pl(13f, 2f, 5f, 13.5f, 11f, 13.5f, 10f, 22f, 19f, 10f, 13f, 10f).apply { close() }); line(pl(4f, 4f, 20f, 20f)) }
            "share" -> { p.style = Paint.Style.FILL; c.drawCircle(6f, 12f, 2.6f, p); c.drawCircle(18f, 6f, 2.6f, p); c.drawCircle(18f, 18f, 2.6f, p)
                line(pl(8f, 11f, 16f, 7f)); line(pl(8f, 13f, 16f, 17f)) }
            "download" -> { line(pl(12f, 3f, 12f, 15f)); line(pl(7f, 10f, 12f, 15f, 17f, 10f)); line(pl(4f, 20f, 20f, 20f)) }
            "close" -> { line(pl(5f, 5f, 19f, 19f)); line(pl(19f, 5f, 5f, 19f)) }
            "check" -> line(pl(5f, 12.5f, 10f, 17.5f, 19f, 7f))
            "grid" -> { line(pl(9f, 3f, 9f, 21f)); line(pl(15f, 3f, 15f, 21f)); line(pl(3f, 9f, 21f, 9f)); line(pl(3f, 15f, 21f, 15f)) }
            "pause" -> { p.style = Paint.Style.FILL; c.drawRoundRect(6f, 5f, 10f, 19f, 1.5f, 1.5f, p); c.drawRoundRect(14f, 5f, 18f, 19f, 1.5f, 1.5f, p) }
            "plus" -> { line(pl(12f, 5f, 12f, 19f)); line(pl(5f, 12f, 19f, 12f)) }
            "route" -> { p.style = Paint.Style.STROKE; c.drawCircle(6f, 18f, 2.5f, p); c.drawCircle(18f, 6f, 2.5f, p)
                val pa = Path(); pa.moveTo(8.5f, 18f); pa.cubicTo(15f, 18f, 9f, 6f, 15.5f, 6f); line(pa) }
            "clock" -> { p.style = Paint.Style.STROKE; c.drawCircle(12f, 12f, 9f, p); line(pl(12f, 7f, 12f, 12f, 15.5f, 14f)) }
            "pulse" -> line(pl(2f, 12f, 7f, 12f, 9.5f, 5f, 13f, 19f, 15.5f, 12f, 22f, 12f))
            "help" -> { p.style = Paint.Style.STROKE; c.drawCircle(12f, 12f, 9f, p)
                val pa = Path(); pa.moveTo(9.5f, 9.5f); pa.cubicTo(9.5f, 6.5f, 14.5f, 6.5f, 14.5f, 9.5f); pa.cubicTo(14.5f, 11.5f, 12f, 11.5f, 12f, 14f); line(pa)
                p.style = Paint.Style.FILL; c.drawCircle(12f, 17.2f, 1.1f, p) }
            "shield" -> { val pa = Path(); pa.moveTo(12f, 3f); pa.lineTo(19f, 6f); pa.lineTo(19f, 12f); pa.cubicTo(19f, 16.5f, 15.5f, 19.5f, 12f, 21f)
                pa.cubicTo(8.5f, 19.5f, 5f, 16.5f, 5f, 12f); pa.lineTo(5f, 6f); pa.close(); line(pa) }
            "info" -> { p.style = Paint.Style.STROKE; c.drawCircle(12f, 12f, 9f, p); line(pl(12f, 11f, 12f, 16.5f)); p.style = Paint.Style.FILL; c.drawCircle(12f, 7.8f, 1.1f, p) }
            "trash" -> { line(pl(4f, 7f, 20f, 7f)); line(pl(9f, 7f, 9f, 4.5f, 15f, 4.5f, 15f, 7f)); line(pl(6.5f, 7f, 7.5f, 20f, 16.5f, 20f, 17.5f, 7f)); line(pl(10f, 11f, 10f, 16f)); line(pl(14f, 11f, 14f, 16f)) }
            "tune" -> { line(pl(4f, 6f, 20f, 6f)); line(pl(4f, 12f, 20f, 12f)); line(pl(4f, 18f, 20f, 18f))
                p.style = Paint.Style.FILL; c.drawCircle(9f, 6f, 2.4f, p); c.drawCircle(15f, 12f, 2.4f, p); c.drawCircle(8f, 18f, 2.4f, p) }
        }
        c.restore()
    }
}

/** Pill toggle in the Locara style: dark track, silver thumb. */
class Toggle(ctx: Context) : View(ctx) {
    var on = false
        set(v) { field = v; invalidate() }
    var onChange: ((Boolean) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density
    init { setOnClickListener { onChange?.invoke(!on) } }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension((54 * d).toInt(), (32 * d).toInt())
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        p.color = 0xFF2A2B31.toInt(); c.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, p)
        p.color = if (on) 0xFFE6E6EA.toInt() else 0xFF858791.toInt()
        c.drawCircle(if (on) w - h / 2 else h / 2, h / 2, h / 2 - 4 * d, p)
    }
}
