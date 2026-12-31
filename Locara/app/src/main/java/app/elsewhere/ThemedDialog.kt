package app.elsewhere

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout

typealias DlgClick = (DialogInterface, Int) -> Unit

/**
 * Drop-in stand-in for android.app.AlertDialog. Same builder calls, but it shows a Locara bottom sheet:
 * logo header, card rows for lists, themed text fields and pill buttons.
 */
class AlertDialog {
    class Builder(private val ctx: Context) {
        private var ttl: CharSequence? = null
        private var msg: CharSequence? = null
        private var items: Array<out CharSequence>? = null
        private var itemL: DlgClick? = null
        private var content: View? = null
        private var pos: Pair<CharSequence, DlgClick?>? = null
        private var neg: Pair<CharSequence, DlgClick?>? = null
        private var neu: Pair<CharSequence, DlgClick?>? = null

        fun setTitle(t: CharSequence?): Builder { ttl = t; return this }
        fun setMessage(m: CharSequence?): Builder { msg = m; return this }
        fun setItems(i: Array<out CharSequence>, l: DlgClick?): Builder { items = i; itemL = l; return this }
        fun setView(v: View): Builder { content = v; return this }
        fun setPositiveButton(t: CharSequence, l: DlgClick?): Builder { pos = Pair(t, l); return this }
        fun setNegativeButton(t: CharSequence, l: DlgClick?): Builder { neg = Pair(t, l); return this }
        fun setNeutralButton(t: CharSequence, l: DlgClick?): Builder { neu = Pair(t, l); return this }

        fun show(): Dialog {
            val a = ctx as Activity
            val box = a.sheetBox(ttl?.toString())
            val d = a.sheet(box)
            val m = msg
            if (!m.isNullOrEmpty()) box.addView(a.tv(14f, SILVER).apply { text = m; setLineSpacing(0f, 1.25f); setPadding(0, a.dp(12), 0, 0) })
            content?.let { v ->
                (v.parent as? ViewGroup)?.removeView(v)
                a.styleInputs(v)
                box.addView(v, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = a.dp(8) })
            }
            items?.forEachIndexed { i, label ->
                box.addView(a.listRow(label.toString()) { d.dismiss(); itemL?.invoke(d, i) }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = a.dp(4); bottomMargin = a.dp(4) })
            }
            class B(val label: CharSequence, val style: Int, val which: Int, val l: DlgClick?)
            val bs = ArrayList<B>()
            neu?.let { bs.add(B(it.first, 0, DialogInterface.BUTTON_NEUTRAL, it.second)) }
            neg?.let { bs.add(B(it.first, 1, DialogInterface.BUTTON_NEGATIVE, it.second)) }
            pos?.let { bs.add(B(it.first, 2, DialogInterface.BUTTON_POSITIVE, it.second)) }
            if (bs.isNotEmpty()) {
                val stack = bs.size > 2
                val row = LinearLayout(a).apply { orientation = if (stack) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL; setPadding(0, a.dp(14), 0, 0) }
                (if (stack) bs.reversed() else bs).forEach { b ->
                    val p = a.pill(b.label.toString(), null, b.style) { d.dismiss(); b.l?.invoke(d, b.which) }
                    row.addView(p, if (stack) LinearLayout.LayoutParams(MATCH_PARENT, a.dp(50)).apply { topMargin = a.dp(6) } else a.rowLp(50))
                }
                box.addView(row)
            }
            d.show()
            return d
        }
    }
}
