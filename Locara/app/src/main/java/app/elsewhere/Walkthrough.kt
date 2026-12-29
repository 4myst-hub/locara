package app.elsewhere

import android.app.Activity
import android.app.Dialog
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView

class Check(val label: String, val ok: () -> Boolean, val btn: String, val act: () -> Unit)
class Step(val icon: String, val title: String, val body: String, val checks: List<Check> = emptyList(), val btn: String? = null, val act: (() -> Unit)? = null)

/** Full-screen first-run guide. Setup pages show live ticks that refresh when the user comes back from Settings. */
class Walkthrough(private val a: Activity, private val steps: List<Step>, private val onDone: () -> Unit) {
    private val d = Dialog(a, android.R.style.Theme_Material_NoActionBar_Fullscreen)
    private val page = LinearLayout(a)
    private val dots = LinearLayout(a)
    private val light = Typeface.create("sans-serif-light", Typeface.NORMAL)
    private lateinit var back: LinearLayout
    private lateinit var next: LinearLayout
    private var i = 0

    fun show() {
        with(a) {
            val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(OBS); setPadding(dp(24), dp(36), dp(24), dp(20)) }
            val top = LinearLayout(this).apply { gravity = Gravity.END }
            top.addView(tv(14f, TITAN).apply { text = "Skip"; setPadding(dp(12), dp(8), dp(4), dp(8)); contentDescription = "Skip the guide"; press(this); setOnClickListener { complete() } })
            root.addView(top, lp(MATCH_PARENT, WRAP_CONTENT))
            page.orientation = LinearLayout.VERTICAL
            root.addView(ScrollView(this).apply { addView(page) }, lp(MATCH_PARENT, 0).apply { weight = 1f })
            dots.gravity = Gravity.CENTER
            root.addView(dots, lp(MATCH_PARENT, dp(28)))
            val row = LinearLayout(this)
            back = pill("Back", null, 1) { if (i > 0) { i--; render() } }
            next = pill("Next", "chev", 2) { if (i == steps.size - 1) complete() else { i++; render() } }
            row.addView(back, rowLp(52)); row.addView(next, rowLp(52))
            root.addView(row, lp(MATCH_PARENT, WRAP_CONTENT))
            d.setContentView(root)
            d.window?.setBackgroundDrawable(ColorDrawable(OBS))
            d.setCancelable(false)
            render(); d.show()
        }
    }

    fun refresh() { if (d.isShowing) render() }
    private fun complete() { d.dismiss(); onDone() }

    private fun render() {
        with(a) {
            val s = steps[i]
            page.removeAllViews()
            val badge = FrameLayout(this).apply { background = grad(0xFF16171C.toInt(), 0xFF0B0C0E.toInt(), LINE, dp(30).toFloat()) }
            badge.addView(ico(s.icon, SILVER, 38), FrameLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER))
            page.addView(badge, lp(dp(88), dp(88)).apply { topMargin = dp(12) })
            page.addView(tv(11f, TITAN).apply { text = "STEP ${i + 1} OF ${steps.size}"; letterSpacing = .2f; setPadding(0, dp(24), 0, 0) })
            page.addView(tv(26f, PEARL).apply { typeface = light; text = s.title; setPadding(0, dp(6), 0, 0) })
            page.addView(tv(15f, SILVER).apply { text = s.body; setLineSpacing(0f, 1.25f); setPadding(0, dp(14), 0, 0) })
            s.checks.forEach { c ->
                val ok = c.ok()
                val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, dp(4)) }
                r.addView(tv(14f, if (ok) SILVER else PEARL).apply { text = (if (ok) "✓  " else "✕  ") + c.label }, lp(0, WRAP_CONTENT).apply { weight = 1f })
                if (!ok) r.addView(pill(c.btn, null, 1, false, c.act), lp(dp(96), dp(38)))
                page.addView(r)
            }
            if (s.btn != null && s.act != null) page.addView(pill(s.btn, null, 1, false, s.act), lp(MATCH_PARENT, dp(48)).apply { topMargin = dp(20) })
            dots.removeAllViews()
            for (k in steps.indices) dots.addView(View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (k == i) PEARL else LINE) } }, lp(dp(7), dp(7)).apply { setMargins(dp(4), 0, dp(4), 0) })
            back.visibility = if (i == 0) View.INVISIBLE else View.VISIBLE
            setLabel(next, if (i == steps.size - 1) "Get started" else "Next")
        }
    }
}
