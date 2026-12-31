package app.elsewhere

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.*

val OBS = 0xFF090A0C.toInt()
val SILVER = 0xFFC4C5CC.toInt()
val TITAN = 0xFF858791.toInt()
val PEARL = 0xFFF2F2F3.toInt()
val LINE = 0xFF2C2D34.toInt()

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
fun Context.toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()
fun Context.tv(size: Float, color: Int) = TextView(this).apply { textSize = size; setTextColor(color) }
fun Context.lp(w: Int, h: Int) = LinearLayout.LayoutParams(w, h)
fun Context.grad(top: Int, bot: Int, stroke: Int = LINE, r: Float = 1000f, o: GradientDrawable.Orientation = GradientDrawable.Orientation.TOP_BOTTOM) =
    GradientDrawable(o, intArrayOf(top, bot)).apply { cornerRadius = r; setStroke(dp(1), stroke) }
fun Context.dark(r: Float = 1000f) = grad(0xFF1F2025.toInt(), 0xFF0F1013.toInt(), LINE, r)
fun Context.panel(r: Int = 28) = grad(0xFF1A1B20.toInt(), 0xFF0E0F12.toInt(), LINE, dp(r).toFloat())
fun Context.silverBg() = grad(0xFFE6E6EA.toInt(), 0xFF9C9DA5.toInt(), 0xFFE6E6EA.toInt(), 1000f, GradientDrawable.Orientation.TL_BR)
fun Context.ico(kind: String, color: Int, sz: Int) = ImageView(this).apply { setImageDrawable(IconDrawable(kind, color)); layoutParams = lp(dp(sz), dp(sz)) }
fun Context.head(t: String) = tv(11.5f, TITAN).apply { text = t.uppercase(); letterSpacing = .15f; setPadding(0, dp(16), 0, dp(8)) }
fun Context.rowLp(h: Int = 48) = lp(0, dp(h)).apply { weight = 1f; setMargins(dp(4), dp(4), dp(4), dp(4)) }

@android.annotation.SuppressLint("ClickableViewAccessibility")
fun press(v: View) {
    v.isClickable = true
    v.setOnTouchListener { x, e -> x.alpha = if (e.action == MotionEvent.ACTION_DOWN) 0.65f else if (e.action == MotionEvent.ACTION_UP || e.action == MotionEvent.ACTION_CANCEL) 1f else x.alpha; false }
}

/** style 0 = dark glass, 1 = outlined, 2 = silver. */
fun Context.pill(label: String, icon: String?, style: Int, chev: Boolean = false, f: () -> Unit): LinearLayout {
    val fg = when (style) { 2 -> 0xFF0B0B0D.toInt(); 1 -> SILVER; else -> PEARL }
    val bg = when (style) { 2 -> silverBg(); 1 -> GradientDrawable().apply { cornerRadius = 1000f; setStroke(dp(1), SILVER) }; else -> dark() }
    return LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(dp(14), 0, dp(14), 0); background = bg
        contentDescription = label
        press(this); setOnClickListener { f() }
        if (icon != null) addView(ico(icon, fg, 20))
        addView(tv(14f, fg).apply { text = label; isSingleLine = true; ellipsize = TextUtils.TruncateAt.END; setPadding(dp(if (icon != null) 8 else 0), 0, 0, 0) })
        if (chev) addView(ico("chev", fg, 18).apply { (layoutParams as LinearLayout.LayoutParams).leftMargin = dp(6) })
    }
}
fun setLabel(b: LinearLayout, t: String) { (b.getChildAt(1) as TextView).text = t }

fun Context.roundBtn(kind: String, desc: String, f: () -> Unit) = FrameLayout(this).apply {
    background = dark(); press(this); contentDescription = desc; setOnClickListener { f() }
    addView(ImageView(context).apply { setImageDrawable(IconDrawable(kind, PEARL)) }, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
}

fun Context.segStyle(v: TextView, on: Boolean) {
    v.setTextColor(if (on) 0xFF0B0B0D.toInt() else SILVER); v.background = if (on) silverBg() else dark()
}
fun Context.seg(opts: List<String>, cur: Int, onSel: (Int) -> Unit): LinearLayout {
    val row = LinearLayout(this); val vs = mutableListOf<TextView>()
    opts.forEachIndexed { i, o ->
        val t = tv(13f, SILVER).apply { text = o; gravity = Gravity.CENTER; press(this) }
        vs.add(t); row.addView(t, lp(0, dp(40)).apply { weight = 1f; setMargins(dp(2), 0, dp(2), 0) })
        t.setOnClickListener { onSel(i); vs.forEachIndexed { j, v -> segStyle(v, j == i) } }
    }
    vs.forEachIndexed { j, v -> segStyle(v, j == cur) }
    return row
}

/** A bottom sheet that wraps [box] in a scroll view, with side margins and a slide-up animation. */
fun Activity.sheet(box: View): Dialog {
    val d = Dialog(this, android.R.style.Theme_Material_Dialog_NoActionBar)
    val wrap = FrameLayout(this).apply { setPadding(dp(12), dp(12), dp(12), dp(12)); addView(ScrollView(this@sheet).apply { addView(box) }) }
    d.setContentView(wrap)
    d.window?.apply {
        setBackgroundDrawable(ColorDrawable(0)); setGravity(Gravity.BOTTOM)
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setWindowAnimations(android.R.style.Animation_InputMethod)
        setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }
    return d
}

fun Context.grabber(): View = View(this).apply { background = GradientDrawable().apply { cornerRadius = 99f; setColor(LINE) } }

/** Rounded panel with a grab handle and a header (logo mark, title, optional subtitle). */
fun Activity.sheetBox(title: String?, sub: String? = null): LinearLayout {
    val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = panel(); setPadding(dp(18), dp(10), dp(18), dp(16)) }
    box.addView(grabber(), lp(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12) })
    if (title != null) {
        val hdr = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        hdr.addView(ImageView(this).apply { setImageResource(R.drawable.ic_launcher_foreground); background = grad(0xFF16171C.toInt(), 0xFF0B0C0E.toInt(), LINE, dp(16).toFloat()) }, lp(dp(48), dp(48)))
        val ht = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0) }
        ht.addView(tv(22f, PEARL).apply { typeface = Typeface.create("sans-serif-light", Typeface.NORMAL); text = title })
        if (sub != null) ht.addView(tv(12.5f, TITAN).apply { text = sub; setPadding(0, dp(2), 0, 0) })
        hdr.addView(ht, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT).apply { weight = 1f })
        box.addView(hdr)
    }
    return box
}

/** A tappable card row. A second line (after a newline) becomes a quiet subtitle. */
fun Activity.listRow(label: String, onClick: () -> Unit): View {
    val parts = label.split("\n", limit = 2)
    return LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL; background = dark(dp(16).toFloat()); setPadding(dp(16), dp(12), dp(12), dp(12))
        press(this); setOnClickListener { onClick() }
        val col = LinearLayout(this@listRow).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(15f, PEARL).apply { text = parts[0] })
        if (parts.size > 1) col.addView(tv(12f, TITAN).apply { text = parts[1]; setPadding(0, dp(2), 0, 0) })
        addView(col, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT).apply { weight = 1f })
        addView(ico("chev", TITAN, 18))
    }
}

/** Restyles any text fields inside a view so they match the theme. */
fun Activity.styleInputs(v: View) {
    if (v is EditText) {
        v.setTextColor(PEARL); v.setHintTextColor(TITAN); v.textSize = 15f; v.background = dark(dp(14).toFloat()); v.setPadding(dp(14), dp(10), dp(14), dp(10))
        (v.layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(8)
    } else if (v is ViewGroup) {
        v.setPadding(0, 0, 0, 0)
        for (i in 0 until v.childCount) styleInputs(v.getChildAt(i))
    }
}

fun distM(a1: Double, o1: Double, a2: Double, o2: Double): Double {
    val p1 = Math.toRadians(a1); val p2 = Math.toRadians(a2)
    val dp = Math.sin((p2 - p1) / 2); val dl = Math.sin(Math.toRadians(o2 - o1) / 2)
    return 2 * 6371000.0 * Math.asin(Math.sqrt(dp * dp + Math.cos(p1) * Math.cos(p2) * dl * dl))
}
fun routeLen(r: DoubleArray): Double { var s = 0.0; var i = 2; while (i + 1 < r.size) { s += distM(r[i - 2], r[i - 1], r[i], r[i + 1]); i += 2 }; return s }
fun fmtDist(m: Double): String = if (m >= 1000) String.format(java.util.Locale.US, "%.1f km", m / 1000) else "${m.toInt()} m"
