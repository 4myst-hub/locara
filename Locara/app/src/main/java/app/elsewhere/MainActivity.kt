package app.elsewhere

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.AppOpsManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.LocationManager
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Place(val name: String, val region: String, val lat: Double, val lon: Double, val note: String = "", val persona: String = "", val tag: String = "")

class MainActivity : Activity() {
    private val OBS = 0xFF090A0C.toInt(); private val SILVER = 0xFFC4C5CC.toInt(); private val TITAN = 0xFF858791.toInt()
    private val PEARL = 0xFFF2F2F3.toInt(); private val LINE = 0xFF2C2D34.toInt()
    private val LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL)

    private fun P(n: String, r: String, la: Double, lo: Double, note: String, who: String, tag: String = "Luxury") = Place(n, r, la, lo, note, who, tag)
    private val FEATURED = listOf(
        P("Monte-Carlo", "Monaco", 43.7384, 7.4246, "Yacht harbor, casino square, quiet money.", "The Heir"),
        P("Beverly Hills", "California, USA", 34.0736, -118.4004, "Palm-lined avenues and hedged estates.", "The Producer"),
        P("Mayfair", "London, UK", 51.5094, -0.1469, "Townhouses and private members' clubs.", "The Collector"),
        P("Knightsbridge", "London, UK", 51.5014, -0.1604, "Harrods, embassies and very large doors.", "The Diplomat"),
        P("Avenue Montaigne", "Paris, France", 48.8661, 2.3050, "Haute couture houses near the Seine.", "The Couturier"),
        P("Ginza", "Tokyo, Japan", 35.6717, 139.7640, "Flagship boutiques under neon.", "The Night Editor"),
        P("Palm Jumeirah", "Dubai, UAE", 25.1124, 55.1390, "Beachfront villas on a man-made island.", "The Developer"),
        P("Downtown Dubai", "Dubai, UAE", 25.1972, 55.2744, "Penthouse life beside the tallest tower.", "The Founder"),
        P("Billionaires' Row", "New York, USA", 40.7658, -73.9760, "Supertall towers over Central Park.", "The Financier"),
        P("East Hampton", "New York, USA", 40.9634, -72.1848, "Dune-side estates and summer polo.", "The Socialite"),
        P("Star Island", "Miami Beach, USA", 25.7700, -80.1540, "Waterfront mansions on a private island.", "The Mogul"),
        P("Malibu", "California, USA", 34.0259, -118.7798, "Beach houses along the Pacific.", "The Director"),
        P("Aspen", "Colorado, USA", 39.1911, -106.8175, "Slopes by day, galleries by night.", "The Powder Baron"),
        P("Sentosa Cove", "Singapore", 1.2478, 103.8440, "Marina villas on a resort island.", "The Shipping Heir"),
        P("The Peak", "Hong Kong", 22.2759, 114.1455, "Mansions above Victoria Harbour.", "The Taipan"),
        P("Point Piper", "Sydney, Australia", -33.8652, 151.2434, "Harborfront mansions on a famous street.", "The Harbour Heir"),
        P("Camps Bay", "Cape Town, South Africa", -33.9500, 18.3770, "Beach villas under the Twelve Apostles.", "The Vintner"),
        P("St. Moritz", "Switzerland", 46.4908, 9.8355, "Champagne air and frozen-lake polo.", "The Ski Heir"),
        P("Gstaad", "Switzerland", 46.4742, 7.2860, "Chalet country, discreet by design.", "Quiet Money"),
        P("Courchevel 1850", "French Alps", 45.4147, 6.6342, "The Alps' most exclusive après-ski.", "The Chalet Owner"),
        P("Saint-Tropez", "French Riviera", 43.2727, 6.6406, "Superyachts and sunbaked terraces.", "The Yacht Owner"),
        P("Capri", "Italy", 40.5532, 14.2222, "Cliffside villas and a famous piazzetta.", "The Novelist"),
        P("Positano", "Amalfi Coast, Italy", 40.6281, 14.4850, "Pastel stairways to the Tyrrhenian.", "The Muse"),
        P("Bellagio", "Lake Como, Italy", 45.9856, 9.2626, "Lakefront villas and silent boats.", "The Film Star"),
        P("Golden Mile", "Marbella, Spain", 36.5100, -4.8860, "Palatial villas on the Costa del Sol.", "The Expat Heir"),
        P("Mykonos", "Greece", 37.4467, 25.3289, "Whitewashed lanes and sunset clubs.", "The DJ"),
        P("The Bund", "Shanghai, China", 31.2400, 121.4900, "Art Deco banks facing the Pudong skyline.", "The Banker"),
        P("Bora Bora", "French Polynesia", -16.5004, -151.7415, "Overwater bungalows on a turquoise lagoon.", "The Honeymooner", "Escape"),
        P("Baa Atoll", "Maldives", 5.2800, 73.0000, "Private-island resorts on coral atolls.", "The Castaway", "Escape"),
        P("Oia", "Santorini, Greece", 36.4618, 25.3753, "White domes above the caldera.", "The Honeymooner", "Escape"),
        P("Ubud", "Bali, Indonesia", -8.5069, 115.2625, "Rice terraces and jungle villas.", "Digital Nomad", "Escape"),
        P("Tromsø", "Norway", 69.6492, 18.9553, "Aurora country above the Arctic Circle.", "Aurora Chaser", "Escape"))

    private lateinit var map: MapView
    private lateinit var search: EditText
    private lateinit var toggle: Toggle
    private lateinit var sSmall: TextView; private lateinit var sBig: TextView
    private lateinit var tTitle: TextView; private lateinit var tSub: TextView; private lateinit var tNote: TextView
    private lateinit var accLabel: TextView; private lateinit var seek: SeekBar; private lateinit var sw: Switch
    private lateinit var controls: LinearLayout; private lateinit var settings: LinearLayout
    private lateinit var btnGo: LinearLayout; private lateinit var btnStop: LinearLayout; private lateinit var starBtn: FrameLayout
    private val navKinds = listOf("Home" to "home", "Map" to "map", "Saved" to "bookmark", "Explore" to "compass", "Profile" to "person")
    private val navCols = mutableListOf<LinearLayout>()
    private val prefs by lazy { getSharedPreferences("locara", MODE_PRIVATE) }
    private var sel: Place? = null
    private var pin: Marker? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()
    private fun tv(size: Float, color: Int) = TextView(this).apply { textSize = size; setTextColor(color) }
    private fun grad(top: Int, bot: Int, stroke: Int = LINE, r: Float = 1000f, o: GradientDrawable.Orientation = GradientDrawable.Orientation.TOP_BOTTOM) =
        GradientDrawable(o, intArrayOf(top, bot)).apply { cornerRadius = r; setStroke(dp(1), stroke) }
    private fun dark(r: Float = 1000f) = grad(0xFF1F2025.toInt(), 0xFF0F1013.toInt(), LINE, r)
    private fun ico(kind: String, color: Int, sz: Int) = ImageView(this).apply {
        setImageDrawable(IconDrawable(kind, color)); layoutParams = LinearLayout.LayoutParams(dp(sz), dp(sz))
    }
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun press(v: View) {
        v.isClickable = true
        v.setOnTouchListener { x, e -> x.alpha = if (e.action == MotionEvent.ACTION_DOWN) 0.65f else if (e.action == MotionEvent.ACTION_UP || e.action == MotionEvent.ACTION_CANCEL) 1f else x.alpha; false }
    }
    /** style 0 = dark glass, 1 = outlined, 2 = silver. */
    private fun pill(label: String, icon: String?, style: Int, chev: Boolean = false, f: () -> Unit): LinearLayout {
        val fg = when (style) { 2 -> 0xFF0B0B0D.toInt(); 1 -> SILVER; else -> PEARL }
        val bg = when (style) {
            2 -> grad(0xFFE6E6EA.toInt(), 0xFF9C9DA5.toInt(), 0xFFE6E6EA.toInt(), 1000f, GradientDrawable.Orientation.TL_BR)
            1 -> GradientDrawable().apply { cornerRadius = 1000f; setStroke(dp(1), SILVER) }
            else -> dark()
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(dp(14), 0, dp(14), 0); background = bg
            press(this); setOnClickListener { f() }
            if (icon != null) addView(ico(icon, fg, 20))
            addView(tv(14f, fg).apply { text = label; isSingleLine = true; ellipsize = TextUtils.TruncateAt.END; setPadding(dp(if (icon != null) 8 else 0), 0, 0, 0) })
            if (chev) addView(ico("chev", fg, 18).apply { (layoutParams as LinearLayout.LayoutParams).leftMargin = dp(6) })
        }
    }
    private fun setLabel(b: LinearLayout, t: String) { (b.getChildAt(1) as TextView).text = t }
    private fun roundBtn(kind: String, f: () -> Unit) = FrameLayout(this).apply {
        background = dark(); press(this); setOnClickListener { f() }
        addView(ImageView(context).apply { setImageDrawable(IconDrawable(kind, PEARL)) }, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
    }
    private fun rowLp(h: Int = 48) = LinearLayout.LayoutParams(0, dp(h), 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Configuration.getInstance().apply { userAgentValue = packageName; osmdroidBasePath = File(cacheDir, "osm"); osmdroidTileCache = File(cacheDir, "osm/tiles") }
        window.statusBarColor = OBS; window.navigationBarColor = OBS
        map = MapView(this).apply {
            setTileSource(TileSourceFactory.MAPNIK); setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            // monochrome night map: desaturate, then invert
            val g = ColorMatrix().apply { setSaturation(0f) }
            g.postConcat(ColorMatrix(floatArrayOf(-.9f, 0f, 0f, 0f, 235f, 0f, -.9f, 0f, 0f, 235f, 0f, 0f, -.9f, 0f, 235f, 0f, 0f, 0f, 1f, 0f)))
            overlayManager.tilesOverlay.setColorFilter(ColorMatrixColorFilter(g))
            minZoomLevel = 2.5; controller.setZoom(3.0); controller.setCenter(GeoPoint(20.0, 10.0))
            overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint): Boolean { pick(Place("Dropped pin", "Custom location", p.latitude, p.longitude, "A spot you picked on the map."), false); return true }
                override fun longPressHelper(p: GeoPoint) = false
            }))
        }
        val root = FrameLayout(this).apply { setBackgroundColor(OBS) }
        root.addView(map, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        // ---- top: search pill + simulation card
        val top = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(10), dp(12), 0) }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; background = dark(); setPadding(dp(8), 0, dp(14), 0) }
        bar.addView(ImageView(this).apply { setImageResource(R.drawable.ic_launcher_foreground) }, LinearLayout.LayoutParams(dp(44), dp(44)))
        search = EditText(this).apply {
            hint = "Search a place or paste lat, lon"; setHintTextColor(TITAN); setTextColor(PEARL); textSize = 14.5f; background = null
            setSingleLine(); inputType = InputType.TYPE_CLASS_TEXT; imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { _, _, _ -> runSearch(); true }
        }
        bar.addView(search, LinearLayout.LayoutParams(0, dp(50), 1f).apply { leftMargin = dp(6) })
        bar.addView(ico("globe", SILVER, 22).apply { press(this); setOnClickListener { showExplore() } })
        top.addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, dp(52)))
        val stat = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; background = grad(0xFF1D1E23.toInt(), 0xFF101114.toInt(), LINE, dp(26).toFloat()); setPadding(dp(18), dp(8), dp(16), dp(8)) }
        stat.addView(ico("arrow", SILVER, 26))
        val sc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(8), 0) }
        sSmall = tv(12f, TITAN).apply { isSingleLine = true; ellipsize = TextUtils.TruncateAt.END }
        sBig = tv(20f, PEARL).apply { typeface = LIGHT }
        sc.addView(sSmall); sc.addView(sBig)
        toggle = Toggle(this).apply { onChange = { want -> if (want) start() else stopService(Intent(this@MainActivity, MockLocationService::class.java)) } }
        stat.addView(sc, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)); stat.addView(toggle)
        top.addView(stat, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        root.addView(top, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // ---- bottom: place sheet + nav
        val sheet = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = grad(0xFF1A1B20.toInt(), 0xFF0E0F12.toInt(), LINE, dp(28).toFloat()); setPadding(dp(14), dp(16), dp(14), dp(10)) }
        tTitle = tv(22f, PEARL).apply { typeface = LIGHT; setPadding(dp(4), 0, 0, 0) }
        tSub = tv(12.5f, TITAN).apply { setPadding(dp(4), dp(2), 0, 0) }
        tNote = tv(14f, SILVER).apply { setPadding(dp(4), dp(6), 0, dp(6)) }
        sheet.addView(tTitle); sheet.addView(tSub); sheet.addView(tNote)
        val rowA = LinearLayout(this)
        rowA.addView(pill("Select Location", "pin", 2, true) { showExplore() }, rowLp())
        rowA.addView(pill("Use Current", "target", 1) { useCurrent() }, rowLp())
        sheet.addView(rowA)
        controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val rowB = LinearLayout(this)
        btnGo = pill("Start Simulation", "play", 0) { start() }
        btnStop = pill("Stop Simulation", "stop", 1) { stopService(Intent(this, MockLocationService::class.java)) }
        rowB.addView(btnGo, rowLp()); rowB.addView(btnStop, rowLp())
        controls.addView(rowB)
        val rowC = LinearLayout(this).apply { setPadding(dp(4), dp(6), 0, 0) }
        starBtn = roundBtn("star") { toggleSave() }
        rowC.addView(starBtn, LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(8) })
        rowC.addView(roundBtn("tune") { settings.visibility = if (settings.visibility == View.GONE) View.VISIBLE else View.GONE }, LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(8) })
        rowC.addView(roundBtn("arrow") { sel?.let { map.controller.animateTo(GeoPoint(it.lat, it.lon), 14.0, 1200L) } }, LinearLayout.LayoutParams(dp(44), dp(44)))
        controls.addView(rowC)
        settings = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(dp(6), dp(10), dp(6), 0) }
        accLabel = tv(13f, TITAN)
        seek = SeekBar(this).apply {
            max = 95; progress = prefs.getInt("acc", 25) - 5
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { accLabel.text = "Accuracy ±${p + 5} m"; prefs.edit().putInt("acc", p + 5).apply() }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        accLabel.text = "Accuracy ±${seek.progress + 5} m"
        sw = Switch(this).apply { text = "Natural drift"; setTextColor(TITAN); isChecked = prefs.getBoolean("drift", true); setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean("drift", c).apply() } }
        settings.addView(accLabel); settings.addView(seek); settings.addView(sw)
        settings.addView(tv(12f, TITAN).apply { text = "Settings apply the next time you start or move the simulation." })
        controls.addView(settings)
        controls.addView(tv(11.5f, TITAN).apply { setPadding(dp(4), dp(10), 0, 0); text = "Android marks mocked locations and every app on this phone will see this one. Locara does not hide that." })
        sheet.addView(controls)

        val nav = LinearLayout(this).apply { background = grad(0xFF1A1B20.toInt(), 0xFF0E0F12.toInt(), LINE, 1000f); setPadding(dp(6), dp(8), dp(6), dp(6)) }
        navKinds.forEachIndexed { i, (label, kind) ->
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; press(this); setOnClickListener { navTap(i) } }
            col.addView(ico(kind, TITAN, 22)); col.addView(tv(11f, TITAN).apply { text = label; setPadding(0, dp(2), 0, dp(2)) })
            col.addView(View(this).apply { setBackgroundColor(SILVER); visibility = View.INVISIBLE }, LinearLayout.LayoutParams(dp(26), dp(2)))
            navCols.add(col); nav.addView(col, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        setNav(0)
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        bottom.addView(sheet); bottom.addView(nav, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        root.addView(bottom, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM).apply { setMargins(dp(12), 0, dp(12), dp(12)) })

        // ---- splash
        val splash = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(OBS); isClickable = true }
        splash.addView(ImageView(this).apply { setImageResource(R.drawable.ic_launcher_foreground); background = grad(0xFF16171C.toInt(), 0xFF0B0C0E.toInt(), LINE, dp(40).toFloat()) }, LinearLayout.LayoutParams(dp(150), dp(150)))
        splash.addView(tv(30f, PEARL).apply { text = "LOCARA"; typeface = LIGHT; letterSpacing = .4f; setPadding(dp(14), dp(24), 0, 0) })
        splash.addView(tv(10.5f, TITAN).apply { text = "SIMULATE · EXPLORE · LARP"; letterSpacing = .3f; setPadding(dp(4), dp(8), 0, 0) })
        root.addView(splash, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        splash.animate().alpha(0f).setStartDelay(1200).setDuration(500).withEndAction { splash.visibility = View.GONE }.start()
        setContentView(root)
        refreshUi()
    }

    override fun onResume() {
        super.onResume(); map.onResume()
        MockLocationService.listener = { runOnUiThread { refreshUi(); if (MockLocationService.error) { MockLocationService.error = false; showSetup() } } }
        refreshUi()
    }
    override fun onPause() { MockLocationService.listener = null; map.onPause(); super.onPause() }

    private fun setNav(a: Int) = navCols.forEachIndexed { i, col ->
        val c = if (i == a) PEARL else TITAN
        (col.getChildAt(0) as ImageView).setImageDrawable(IconDrawable(navKinds[i].second, c))
        (col.getChildAt(1) as TextView).setTextColor(c)
        col.getChildAt(2).visibility = if (i == a) View.VISIBLE else View.INVISIBLE
    }
    private fun navTap(i: Int) = when (i) {
        0 -> { setNav(0); sel = null; pin?.let { map.overlays.remove(it) }; pin = null; map.invalidate()
            if (MockLocationService.active) map.controller.animateTo(GeoPoint(MockLocationService.lat, MockLocationService.lon), 12.0, 1200L)
            else map.controller.animateTo(GeoPoint(20.0, 10.0), 3.0, 1200L); refreshUi() }
        1 -> { setNav(1); sel?.let { map.controller.animateTo(GeoPoint(it.lat, it.lon), 14.0, 1200L) } ?: toast("Pick a place first"); Unit }
        2 -> showSaved()
        3 -> showExplore()
        else -> showProfiles()
    }

    private fun refreshUi() {
        val on = MockLocationService.active
        toggle.on = on
        sBig.text = if (on) "Active" else "Off"
        sSmall.text = if (on) "● Simulating ${MockLocationService.label}" else "○ Simulation"
        val p = sel
        if (p == null) { tTitle.text = "Where to?"; tSub.text = ""; tNote.text = "Search, pick a place, or tap the map to drop a pin."; controls.visibility = View.GONE; return }
        controls.visibility = View.VISIBLE
        tTitle.text = p.name; tSub.text = "${p.region}  ·  ${"%.4f, %.4f".format(p.lat, p.lon)}"; tNote.text = p.note
        setLabel(btnGo, if (on) "Move Here" else "Start Simulation")
        btnStop.visibility = if (on) View.VISIBLE else View.GONE
        val isSaved = saved().any { it.lat == p.lat && it.lon == p.lon }
        (starBtn.getChildAt(0) as ImageView).setImageDrawable(IconDrawable("star", if (isSaved) PEARL else TITAN))
    }

    private fun pick(p: Place, fly: Boolean = true) {
        sel = p
        pin?.let { map.overlays.remove(it) }
        pin = Marker(map).apply {
            position = GeoPoint(p.lat, p.lon); setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM); title = p.name
            icon = IconDrawable("pin", PEARL, dp(40))
        }
        map.overlays.add(pin)
        if (fly) map.controller.animateTo(GeoPoint(p.lat, p.lon), 14.0, 1500L)
        map.invalidate(); refreshUi()
    }

    private fun runSearch() {
        val q = search.text.toString().trim(); if (q.isEmpty()) return
        Regex("^(-?\\d+(\\.\\d+)?)[,\\s]+(-?\\d+(\\.\\d+)?)$").find(q)?.let {
            pick(Place("Custom coordinates", "Custom location", it.groupValues[1].toDouble(), it.groupValues[3].toDouble())); return
        }
        Thread {
            try {
                val c = URL("https://nominatim.openstreetmap.org/search?format=json&limit=1&q=" + URLEncoder.encode(q, "UTF-8")).openConnection() as HttpURLConnection
                c.setRequestProperty("User-Agent", "Locara/1.0 (roleplay location app)")
                val a = JSONArray(c.inputStream.bufferedReader().readText())
                runOnUiThread {
                    if (a.length() == 0) toast("No match. Try a bigger area or paste coordinates.") else {
                        val o = a.getJSONObject(0); val dn = o.getString("display_name")
                        pick(Place(dn.substringBefore(","), dn.substringAfter(", ", "").take(60), o.getString("lat").toDouble(), o.getString("lon").toDouble()))
                    }
                }
            } catch (e: Exception) { runOnUiThread { toast("Search failed. Check your connection.") } }
        }.start()
    }

    private fun useCurrent() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, "android.permission.POST_NOTIFICATIONS"), 2); return
        }
        val lm = getSystemService(LOCATION_SERVICE) as LocationManager
        val l = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { try { lm.getLastKnownLocation(it) } catch (e: Exception) { null } }.maxByOrNull { it.time }
        @Suppress("DEPRECATION")
        if (l == null) toast("No fix yet. Open a maps app outdoors for a moment, then retry.")
        else if (l.isFromMockProvider) toast("A simulation is running, so Android reports the simulated spot. Stop it to see your real position.")
        else pick(Place("My location", "Current position", l.latitude, l.longitude, "Where your phone says it is right now."))
    }

    private fun saved(): List<Place> {
        val a = JSONArray(prefs.getString("saved", "[]"))
        return (0 until a.length()).map { val o = a.getJSONObject(it); Place(o.getString("n"), o.getString("r"), o.getDouble("la"), o.getDouble("lo"), o.optString("note"), o.optString("p")) }
    }
    private fun toggleSave() {
        val p = sel ?: return
        val list = saved().toMutableList()
        if (!list.removeAll { it.lat == p.lat && it.lon == p.lon }) list.add(p)
        val a = JSONArray(); list.forEach { a.put(JSONObject().put("n", it.name).put("r", it.region).put("la", it.lat).put("lo", it.lon).put("note", it.note).put("p", it.persona)) }
        prefs.edit().putString("saved", a.toString()).apply(); refreshUi()
    }
    private fun listDialog(title: String, items: List<Place>, label: (Place) -> String, then: (Place) -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setItems(items.map(label).toTypedArray()) { _, i -> then(items[i]) }.show()
    }
    private fun showExplore() = listDialog("Explore places", FEATURED, { "${if (it.tag == "Luxury") "◆ " else "○ "}${it.name} · ${it.region}" }) { pick(it) }
    private fun showSaved() { val s = saved(); if (s.isEmpty()) toast("Nothing saved yet. Open a place and tap the star.") else listDialog("Saved", s, { "${it.name} · ${it.region}" }) { pick(it) } }
    private fun showProfiles() = listDialog("Roleplay profiles", FEATURED.filter { it.persona.isNotEmpty() }, { "${it.persona}  ·  ${it.name}" }) { pick(it); toast("${it.persona} is ready. Tap Start Simulation.") }

    @Suppress("DEPRECATION")
    private fun mockAllowed() = try {
        (getSystemService(APP_OPS_SERVICE) as AppOpsManager).checkOpNoThrow("android:mock_location", Process.myUid(), packageName) == AppOpsManager.MODE_ALLOWED
    } catch (e: Exception) { false }

    private fun showSetup() {
        AlertDialog.Builder(this).setTitle("Choose Locara as the mock location app")
            .setMessage("Android only lets one app simulate your location, and you choose it yourself:\n\n1. Turn on Developer options (Settings > About phone > tap Build number 7 times).\n2. Open Developer options > Select mock location app.\n3. Pick Locara, then come back and start again.")
            .setPositiveButton("Open Developer options") { _, _ ->
                try { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } catch (e: Exception) { toast("Open Settings > Developer options manually.") }
            }.setNegativeButton("Not now", null).show()
    }

    private fun start() {
        val p = sel ?: run { toast("Pick a place first"); refreshUi(); return }
        if (!mockAllowed()) { refreshUi(); showSetup(); return }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, "android.permission.POST_NOTIFICATIONS"), 1); return
        }
        startForegroundService(Intent(this, MockLocationService::class.java)
            .putExtra("lat", p.lat).putExtra("lon", p.lon).putExtra("name", p.name).putExtra("persona", p.persona)
            .putExtra("acc", (seek.progress + 5).toFloat()).putExtra("drift", sw.isChecked))
    }

    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(rc, p, r)
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) { if (rc == 1) start() else useCurrent() }
        else toast("Allow location access so Android can run the simulation service.")
    }
}
