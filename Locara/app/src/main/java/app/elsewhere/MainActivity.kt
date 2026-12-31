package app.elsewhere

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.Xml
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class Place(val name: String, val region: String, val lat: Double, val lon: Double, val note: String = "", val persona: String = "", val tag: String = "")
class Scene(val name: String, val stops: List<Place>, val dwell: List<Int>, val mode: Int = 0)
class Plan(val route: DoubleArray, val idx: IntArray, val dwell: IntArray, val names: Array<String>, val speed: Float)

class MainActivity : Activity() {
    private val LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL)
    private val REPO = "4myst-hub/larp"   // change if you rename the GitHub repo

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
    private val TZ = mapOf("Monte-Carlo" to "Europe/Monaco", "Beverly Hills" to "America/Los_Angeles", "Mayfair" to "Europe/London", "Knightsbridge" to "Europe/London",
        "Avenue Montaigne" to "Europe/Paris", "Ginza" to "Asia/Tokyo", "Palm Jumeirah" to "Asia/Dubai", "Downtown Dubai" to "Asia/Dubai",
        "Billionaires' Row" to "America/New_York", "East Hampton" to "America/New_York", "Star Island" to "America/New_York", "Malibu" to "America/Los_Angeles",
        "Aspen" to "America/Denver", "Sentosa Cove" to "Asia/Singapore", "The Peak" to "Asia/Hong_Kong", "Point Piper" to "Australia/Sydney",
        "Camps Bay" to "Africa/Johannesburg", "St. Moritz" to "Europe/Zurich", "Gstaad" to "Europe/Zurich", "Courchevel 1850" to "Europe/Paris",
        "Saint-Tropez" to "Europe/Paris", "Capri" to "Europe/Rome", "Positano" to "Europe/Rome", "Bellagio" to "Europe/Rome", "Golden Mile" to "Europe/Madrid",
        "Mykonos" to "Europe/Athens", "The Bund" to "Asia/Shanghai", "Bora Bora" to "Pacific/Tahiti", "Baa Atoll" to "Indian/Maldives",
        "Oia" to "Europe/Athens", "Ubud" to "Asia/Makassar", "Tromsø" to "Europe/Oslo")
    private val BUILTIN = listOf(
        Scene("Monaco grand evening", listOf(Place("Casino de Monte-Carlo", "Monaco", 43.7392, 7.4277, "", "The Heir"), Place("Port Hercule", "Monaco", 43.7352, 7.4210), Place("Prince's Palace", "Monaco", 43.7311, 7.4200)), listOf(10, 15, 10), 1),
        Scene("Paris couture stroll", listOf(Place("Place Vendôme", "Paris, France", 48.8675, 2.3294, "", "The Couturier"), Place("Avenue Montaigne", "Paris, France", 48.8661, 2.3050), Place("Eiffel Tower", "Paris, France", 48.8584, 2.2945)), listOf(10, 20, 10), 1),
        Scene("Tokyo night out", listOf(Place("Ginza", "Tokyo, Japan", 35.6717, 139.7640, "", "The Night Editor"), Place("Tokyo Station", "Tokyo, Japan", 35.6812, 139.7671), Place("Shibuya Crossing", "Tokyo, Japan", 35.6595, 139.7005)), listOf(10, 5, 20), 4))
    private val MODES = listOf("Stay", "Walk", "Jog", "Cycle", "Drive", "Train")
    private val SPEEDS = floatArrayOf(0f, 1.4f, 2.8f, 5f, 13f, 30f)

    private lateinit var map: MapView
    private lateinit var search: EditText
    private lateinit var toggle: Toggle
    private lateinit var frame: View
    private lateinit var sSmall: TextView; private lateinit var sBig: TextView
    private lateinit var tTitle: TextView; private lateinit var tSub: TextView; private lateinit var tNote: TextView
    private lateinit var routeBar: LinearLayout; private lateinit var routeTxt: TextView; private lateinit var routeStart: LinearLayout
    private lateinit var btnSelect: LinearLayout; private lateinit var controlsRow: LinearLayout
    private lateinit var btnGo: LinearLayout; private lateinit var btnStop: LinearLayout; private lateinit var btnPause: LinearLayout
    private lateinit var starBtn: FrameLayout
    private val navKinds = listOf("Home" to "home", "Camera" to "camera", "Saved" to "bookmark", "Explore" to "compass", "Profile" to "person")
    private val navCols = mutableListOf<LinearLayout>()
    private val prefs by lazy { getSharedPreferences("locara", MODE_PRIVATE) }
    private val h = Handler(Looper.getMainLooper())
    private var sel: Place? = null
    private var pin: Marker? = null
    private var dest: GeoPoint? = null
    private var destPin: Marker? = null
    private var pickingDest = false
    private var pendingGo: (() -> Unit)? = null
    private var walk: Walkthrough? = null
    // the route shown on the map
    private var curPlan: Plan? = null
    private var plannedStart: Place? = null
    private var planKey = ""
    private var routeLabel = ""
    private var routeLaunched = false
    private var routeSawActive = false
    private var routePts: List<GeoPoint> = emptyList()
    private var routeAhead: Polyline? = null
    private var routeDoneLine: Polyline? = null
    private val obs: () -> Unit = { refreshUi(); updateRoute(); if (MockLocationService.error) { MockLocationService.error = false; showSetup() } }
    private val routeTick = object : Runnable { override fun run() { updateRoute(); h.postDelayed(this, 1000) } }

    private fun tzFor(p: Place): String {
        TZ[p.name]?.let { return it }
        val near = FEATURED.minByOrNull { distM(p.lat, p.lon, it.lat, it.lon) }
        if (near != null && distM(p.lat, p.lon, near.lat, near.lon) < 300000.0) TZ[near.name]?.let { return it }
        val hh = Math.round(p.lon / 15.0).toInt()
        return "GMT" + (if (hh >= 0) "+" else "-") + Math.abs(hh).toString().padStart(2, '0') + ":00"
    }

    // ---------- screen
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        SimState.restore(this)
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = File(filesDir, "osm"); osmdroidTileCache = File(filesDir, "osm/tiles")
            tileFileSystemCacheMaxBytes = 300L * 1024 * 1024; tileFileSystemCacheTrimBytes = 240L * 1024 * 1024
        }
        window.statusBarColor = OBS; window.navigationBarColor = OBS
        map = MapView(this).apply {
            setTileSource(TileSourceFactory.MAPNIK); setMultiTouchControls(true); setTilesScaledToDpi(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            setScrollableAreaLimitDouble(BoundingBox(85.05, 180.0, -85.05, -180.0))
            isHorizontalMapRepetitionEnabled = false; isVerticalMapRepetitionEnabled = false
            minZoomLevel = 3.0; maxZoomLevel = 19.0
            val g = ColorMatrix().apply { setSaturation(0f) }
            g.postConcat(ColorMatrix(floatArrayOf(-.9f, 0f, 0f, 0f, 235f, 0f, -.9f, 0f, 0f, 235f, 0f, 0f, -.9f, 0f, 235f, 0f, 0f, 0f, 1f, 0f)))
            overlayManager.tilesOverlay.setColorFilter(ColorMatrixColorFilter(g))
            controller.setZoom(3.0); controller.setCenter(GeoPoint(20.0, 10.0))
            overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                    if (pickingDest) setDest(p) else pick(Place("Dropped pin", "Custom location", p.latitude, p.longitude, "A spot you picked on the map."), false)
                    return true
                }
                override fun longPressHelper(p: GeoPoint) = false
            }))
        }
        val root = FrameLayout(this).apply { setBackgroundColor(OBS) }
        root.addView(map, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        // top: search + mode card + route bar
        val top = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(10), dp(12), 0) }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; background = dark(); setPadding(dp(8), 0, dp(16), 0) }
        bar.addView(ImageView(this).apply { setImageResource(R.drawable.ic_launcher_foreground) }, lp(dp(44), dp(44)))
        search = EditText(this).apply {
            hint = "Search a place or paste lat, lon"; setHintTextColor(TITAN); setTextColor(PEARL); textSize = 14.5f; background = null
            setSingleLine(); inputType = InputType.TYPE_CLASS_TEXT; imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { _, _, _ -> runSearch(); true }
        }
        bar.addView(search, lp(0, dp(50)).apply { weight = 1f; leftMargin = dp(6) })
        bar.addView(ico("globe", SILVER, 22).apply { press(this); contentDescription = "Explore places"; setOnClickListener { showExplore() } })
        top.addView(bar, lp(MATCH_PARENT, dp(52)))
        val stat = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; background = grad(0xFF1D1E23.toInt(), 0xFF101114.toInt(), LINE, dp(26).toFloat()); setPadding(dp(18), dp(8), dp(16), dp(8)) }
        stat.addView(ico("arrow", SILVER, 26))
        val sc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(8), 0) }
        sSmall = tv(12f, TITAN).apply { isSingleLine = true; ellipsize = TextUtils.TruncateAt.END }
        sBig = tv(18f, PEARL).apply { typeface = LIGHT }
        sc.addView(sSmall); sc.addView(sBig)
        toggle = Toggle(this).apply { contentDescription = "Simulation on or off"; onChange = { want -> if (want) start() else stopService(Intent(this@MainActivity, MockLocationService::class.java)) } }
        stat.addView(sc, lp(0, WRAP_CONTENT).apply { weight = 1f }); stat.addView(toggle)
        top.addView(stat, lp(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        routeBar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; background = dark(); setPadding(dp(16), dp(6), dp(6), dp(6)); visibility = View.GONE }
        routeTxt = tv(12.5f, PEARL).apply { isSingleLine = true; ellipsize = TextUtils.TruncateAt.END }
        routeStart = pill("Start", "play", 2) { startPlanned() }
        routeBar.addView(routeTxt, lp(0, WRAP_CONTENT).apply { weight = 1f })
        routeBar.addView(routeStart, lp(dp(92), dp(38)).apply { setMargins(dp(6), 0, dp(6), 0) })
        routeBar.addView(roundBtn("close", "Hide route") { clearRoute() }, lp(dp(38), dp(38)))
        top.addView(routeBar, lp(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        root.addView(top, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // bottom: quick buttons, sheet, nav
        val quick = LinearLayout(this).apply { gravity = Gravity.END; setPadding(0, 0, 0, dp(10)) }
        quick.addView(roundBtn("target", "Use my current location") { useCurrent() }, lp(dp(46), dp(46)).apply { rightMargin = dp(8) })
        starBtn = roundBtn("star", "Save this place") { toggleSave() }
        quick.addView(starBtn, lp(dp(46), dp(46)))

        val sheet = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = panel(); setPadding(dp(16), dp(16), dp(16), dp(12)) }
        tTitle = tv(22f, PEARL).apply { typeface = LIGHT }
        tSub = tv(12.5f, TITAN).apply { setPadding(0, dp(2), 0, 0) }
        tNote = tv(14f, SILVER).apply { setPadding(0, dp(6), 0, 0); maxLines = 2; ellipsize = TextUtils.TruncateAt.END }
        sheet.addView(tTitle); sheet.addView(tSub); sheet.addView(tNote)
        btnSelect = pill("Select Location", "pin", 2, true) { showExplore() }
        sheet.addView(btnSelect, lp(MATCH_PARENT, dp(50)).apply { topMargin = dp(12) })
        controlsRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, 0) }
        btnGo = pill("Start Simulation", "play", 2) { start() }
        btnStop = pill("Stop", "stop", 1) { stopService(Intent(this, MockLocationService::class.java)) }
        btnPause = pill("Pause", "pause", 0) { startService(Intent(this, MockLocationService::class.java).setAction(MockLocationService.PAUSE)) }
        controlsRow.addView(btnGo, rowLp()); controlsRow.addView(btnStop, rowLp()); controlsRow.addView(btnPause, rowLp())
        controlsRow.addView(roundBtn("tune", "Simulation settings") { openSettings() }, lp(dp(48), dp(48)).apply { setMargins(dp(4), 0, 0, 0) })
        sheet.addView(controlsRow)

        val nav = LinearLayout(this).apply { background = panel(40); setPadding(dp(6), dp(8), dp(6), dp(6)) }
        navKinds.forEachIndexed { i, (label, kind) ->
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; contentDescription = label; press(this); setOnClickListener { navTap(i) } }
            col.addView(ico(kind, TITAN, 22)); col.addView(tv(11f, TITAN).apply { text = label; setPadding(0, dp(2), 0, dp(2)) })
            col.addView(View(this).apply { setBackgroundColor(SILVER); visibility = View.INVISIBLE }, lp(dp(26), dp(2)))
            navCols.add(col); nav.addView(col, lp(0, WRAP_CONTENT).apply { weight = 1f })
        }
        setNav(0)
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        bottom.addView(quick, lp(MATCH_PARENT, WRAP_CONTENT)); bottom.addView(sheet); bottom.addView(nav, lp(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        bottom.addView(tv(10f, TITAN).apply { text = "© OpenStreetMap contributors  ·  Open-Meteo.com  ·  About"; gravity = Gravity.CENTER; setPadding(0, dp(8), 0, 0); contentDescription = "Credits and about"; press(this); setOnClickListener { showAbout() } }, lp(MATCH_PARENT, WRAP_CONTENT))
        root.addView(bottom, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM).apply { setMargins(dp(12), 0, dp(12), dp(12)) })

        frame = View(this).apply { background = GradientDrawable().apply { setStroke(dp(3), SILVER); setColor(0) }; visibility = View.GONE }
        root.addView(frame, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        val splash = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(OBS); isClickable = true }
        splash.addView(ImageView(this).apply { setImageResource(R.drawable.ic_launcher_foreground); background = grad(0xFF16171C.toInt(), 0xFF0B0C0E.toInt(), LINE, dp(40).toFloat()) }, lp(dp(150), dp(150)))
        splash.addView(tv(30f, PEARL).apply { text = "LOCARA"; typeface = LIGHT; letterSpacing = .4f; setPadding(dp(14), dp(24), 0, 0) })
        splash.addView(tv(10.5f, TITAN).apply { text = "SIMULATE · EXPLORE · LARP"; letterSpacing = .3f; setPadding(dp(4), dp(8), 0, 0) })
        root.addView(splash, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        splash.animate().alpha(0f).setStartDelay(1200).setDuration(500).withEndAction { splash.visibility = View.GONE }.start()
        setContentView(root)

        if (SimState.active && !MockLocationService.running) try { startForegroundService(Intent(this, MockLocationService::class.java).setAction(MockLocationService.RESUME)) } catch (e: Exception) {}
        if (SimState.active) pick(Place(SimState.placeName, SimState.region, SimState.baseLat, SimState.baseLon, "", SimState.persona), true) else refreshUi()
        if (!prefs.getBoolean("walk", false)) root.postDelayed({ showWalkthrough() }, 1800)
    }

    override fun onResume() { super.onResume(); map.onResume(); SimState.observe(obs); refreshUi(); h.post(routeTick); walk?.refresh() }
    override fun onPause() { h.removeCallbacks(routeTick); SimState.unobserve(obs); map.onPause(); super.onPause() }

    private fun setNav(a: Int) = navCols.forEachIndexed { i, col ->
        val c = if (i == a) PEARL else TITAN
        (col.getChildAt(0) as ImageView).setImageDrawable(IconDrawable(navKinds[i].second, c))
        (col.getChildAt(1) as TextView).setTextColor(c)
        col.getChildAt(2).visibility = if (i == a) View.VISIBLE else View.INVISIBLE
    }
    private fun navTap(i: Int) {
        when (i) {
            0 -> {
                setNav(0); sel = null; pin?.let { map.overlays.remove(it) }; pin = null; map.invalidate()
                if (SimState.active) map.controller.animateTo(GeoPoint(SimState.lat, SimState.lon), 12.0, 1200L)
                else map.controller.animateTo(GeoPoint(20.0, 10.0), 3.0, 1200L)
                refreshUi()
            }
            1 -> startActivity(Intent(this, CameraActivity::class.java))
            2 -> showSaved()
            3 -> showExplore()
            else -> showProfileMenu()
        }
    }

    private fun refreshUi() {
        val on = SimState.active
        toggle.on = on
        frame.visibility = if (on) View.VISIBLE else View.GONE
        sBig.text = if (on) "Simulation Mode" else "Real Location Mode"
        val until = if (on && SimState.endAt > 0) " · stops " + android.text.format.DateFormat.getTimeFormat(this).format(Date(SimState.endAt)) else ""
        sSmall.text = if (on) "● " + SimState.name + (if (SimState.persona.isEmpty()) "" else ", as " + SimState.persona) + " · not your real location" + until else "○ Using your device GPS"
        val p = sel
        btnSelect.visibility = if (p == null) View.VISIBLE else View.GONE
        controlsRow.visibility = if (p == null) View.GONE else View.VISIBLE
        starBtn.visibility = if (p == null) View.GONE else View.VISIBLE
        if (p == null) { tTitle.text = "Where to?"; tSub.text = "Search, pick a place, tap the map, or open Profile to start a character."; tNote.visibility = View.GONE; return }
        tTitle.text = p.name; tSub.text = "${p.region}  ·  ${"%.4f, %.4f".format(p.lat, p.lon)}"
        tNote.text = p.note; tNote.visibility = if (p.note.isEmpty()) View.GONE else View.VISIBLE
        setLabel(btnGo, if (on) "Move Here" else "Start Simulation")
        btnStop.visibility = if (on) View.VISIBLE else View.GONE
        val showPause = on && SimState.hasRoute
        btnPause.visibility = if (showPause) View.VISIBLE else View.GONE
        if (showPause) { setLabel(btnPause, if (SimState.paused) "Resume" else "Pause"); (btnPause.getChildAt(0) as ImageView).setImageDrawable(IconDrawable(if (SimState.paused) "play" else "pause", PEARL)) }
        val isSaved = loadPlaces("saved").any { it.lat == p.lat && it.lon == p.lon }
        (starBtn.getChildAt(0) as ImageView).setImageDrawable(IconDrawable("star", if (isSaved) PEARL else TITAN))
    }

    private fun pick(p: Place, fly: Boolean = true) {
        if (!routeLaunched) clearRoute()
        sel = p
        pin?.let { map.overlays.remove(it) }
        pin = Marker(map).apply { position = GeoPoint(p.lat, p.lon); setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM); title = p.name; icon = IconDrawable("pin", PEARL, dp(40)) }
        map.overlays.add(pin)
        if (fly) map.controller.animateTo(GeoPoint(p.lat, p.lon), 14.0, 1500L)
        map.invalidate(); refreshUi()
    }
    private fun setDest(p: GeoPoint) {
        pickingDest = false; dest = p
        destPin?.let { map.overlays.remove(it) }
        destPin = Marker(map).apply { position = p; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER); title = "Destination"; icon = IconDrawable("target", SILVER, dp(34)) }
        map.overlays.add(destPin); map.invalidate()
        if (prefs.getInt("mode", 0) == 0) toast("Destination set. Open settings and choose Walk, Cycle, Drive…") else previewDest()
    }
    private fun clearDest() { dest = null; destPin?.let { map.overlays.remove(it) }; destPin = null; if (!routeLaunched) clearRoute(); map.invalidate() }

    // ---------- route line on the map
    private fun keyFor(p: Place, d: GeoPoint, mode: Int) = "${p.lat},${p.lon}>${d.latitude},${d.longitude}|$mode|${prefs.getInt("mult", 10)}"

    /** Plans the trip to the chosen destination and shows it as a dashed line before anything starts. */
    private fun previewDest() {
        val p = sel; val d = dest; val mode = prefs.getInt("mode", 0)
        if (p == null || d == null || mode == 0 || routeLaunched) return
        val key = keyFor(p, d, mode)
        toast("Planning route…")
        planScene(listOf(p, Place("Destination", "Custom location", d.latitude, d.longitude)), listOf(0, 0), mode) { plan, fell ->
            if (!routeLaunched && sel === p && dest === d) {
                planKey = key; plannedStart = p
                showPlan(plan, MODES[mode], false, true)
                if (fell) toast("Route service unavailable. Showing a straight line.")
            }
        }
    }

    private fun removeRouteLines() {
        routeAhead?.let { map.overlays.remove(it) }; routeDoneLine?.let { map.overlays.remove(it) }
        routeAhead = null; routeDoneLine = null
    }
    private fun clearRoute() {
        removeRouteLines(); curPlan = null; routePts = emptyList(); routeLaunched = false; routeSawActive = false; planKey = ""
        if (::routeBar.isInitialized) routeBar.visibility = View.GONE
        if (::map.isInitialized) map.invalidate()
    }

    /** Draws a plan: dashed while only planned, solid once running (with the finished part dimmed). */
    private fun showPlan(plan: Plan, label: String, launched: Boolean, zoom: Boolean) {
        removeRouteLines()
        curPlan = plan; routeLabel = label; routeLaunched = launched; routeSawActive = false
        val pts = ArrayList<GeoPoint>(); var i = 0
        while (i + 1 < plan.route.size) { pts.add(GeoPoint(plan.route[i], plan.route[i + 1])); i += 2 }
        routePts = pts
        val done = Polyline(map).apply {
            outlinePaint.color = TITAN; outlinePaint.strokeWidth = dp(4).toFloat(); outlinePaint.strokeCap = Paint.Cap.ROUND
            setOnClickListener { _, _, _ -> false }
        }
        val ahead = Polyline(map).apply {
            setPoints(pts)
            outlinePaint.color = if (launched) PEARL else SILVER; outlinePaint.strokeWidth = dp(if (launched) 5 else 4).toFloat(); outlinePaint.strokeCap = Paint.Cap.ROUND
            if (!launched) outlinePaint.pathEffect = DashPathEffect(floatArrayOf(dp(10).toFloat(), dp(8).toFloat()), 0f)
            setOnClickListener { _, _, _ -> false }
        }
        routeDoneLine = done; routeAhead = ahead
        map.overlays.add(1, done); map.overlays.add(1, ahead)
        if (zoom && pts.size > 1) {
            val bb = BoundingBox.fromGeoPoints(pts)
            if (bb.latitudeSpan > 1e-4 || bb.longitudeSpan > 1e-4) map.zoomToBoundingBox(bb, true, dp(90))
        }
        map.invalidate(); updateRoute()
    }

    private fun updateRoute() {
        val pl = curPlan
        if (pl == null || routePts.size < 2) { routeBar.visibility = View.GONE; return }
        val active = SimState.active
        if (routeLaunched && active) routeSawActive = true
        if (routeLaunched && routeSawActive && !active) { clearRoute(); return }
        routeBar.visibility = View.VISIBLE
        routeStart.visibility = if (routeLaunched) View.GONE else View.VISIBLE
        if (!routeLaunched) { routeTxt.text = routeLabel + " · " + fmtDist(routeLen(pl.route)) + " · planned, not started"; return }
        if (!active || !SimState.hasRoute) { routeTxt.text = "$routeLabel · starting…"; return }
        val total = if (SimState.routeTotal > 0) SimState.routeTotal else routeLen(pl.route)
        val done = SimState.routeDone.coerceIn(0.0, total)
        val pct = if (total > 0) (done / total * 100).toInt() else 0
        val state = if (SimState.paused) "⏸ Paused" else if (done >= total - 1) "● Arrived" else "▶ Running"
        routeTxt.text = state + " · " + pct + "% · " + fmtDist(total - done) + " left · " + SimState.name
        val seg = SimState.routeSeg.coerceIn(0, routePts.size - 2)
        val cur = GeoPoint(SimState.lat, SimState.lon)
        routeDoneLine?.setPoints(routePts.subList(0, seg + 1) + cur)
        routeAhead?.setPoints(listOf(cur) + routePts.subList(seg + 1, routePts.size))
        map.invalidate()
    }

    private fun startPlanned() {
        val pl = curPlan ?: return
        val p = plannedStart ?: sel ?: return
        gate { launch(p, pl, routeLabel) }
    }

    // ---------- search, recents, places
    private fun recents(): List<String> { val a = JSONArray(prefs.getString("recent", "[]")); return (0 until a.length()).map { a.getString(it) } }
    private fun rememberSearch(q: String) {
        val l = ArrayList(recents()); l.remove(q); l.add(0, q)
        prefs.edit().putString("recent", JSONArray(l.take(8)).toString()).apply()
    }

    private fun runSearch() {
        val q = search.text.toString().trim(); if (q.isEmpty()) return
        rememberSearch(q)
        Regex("^(-?\\d+(\\.\\d+)?)[,\\s]+(-?\\d+(\\.\\d+)?)$").find(q)?.let {
            pick(Place("Custom coordinates", "Custom location", it.groupValues[1].toDouble(), it.groupValues[3].toDouble())); return
        }
        Thread {
            try {
                val c = URL("https://nominatim.openstreetmap.org/search?format=json&limit=5&q=" + URLEncoder.encode(q, "UTF-8")).openConnection() as HttpURLConnection
                c.setRequestProperty("User-Agent", "Locara/2.1 (roleplay location app)")
                val a = JSONArray(c.inputStream.bufferedReader().readText())
                runOnUiThread {
                    if (a.length() == 0) toast("No match. Try a bigger area or paste coordinates.") else {
                        val list = (0 until a.length()).map {
                            val o = a.getJSONObject(it); val dn = o.getString("display_name")
                            Place(dn.substringBefore(","), dn.substringAfter(", ", "").take(60), o.getString("lat").toDouble(), o.getString("lon").toDouble())
                        }
                        if (list.size == 1) pick(list[0]) else listDialog("Results for “$q”", list, { it.name + " · " + it.region }) { pick(it) }
                    }
                }
            } catch (e: Exception) { runOnUiThread { toast("Search failed. Check your connection.") } }
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun useCurrent() {
        if (SimState.active) { toast("Simulation Mode is on, so Android reports the simulated spot. Turn it off to see your real position."); return }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 2); return
        }
        val lm = getSystemService(LOCATION_SERVICE) as LocationManager
        val l = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { try { lm.getLastKnownLocation(it) } catch (e: Exception) { null } }.maxByOrNull { it.time }
        if (l == null) toast("No fix yet. Open a maps app outdoors for a moment, then retry.")
        else if (l.isFromMockProvider) toast("Android is still reporting a mocked position. Wait a few seconds after stopping, then retry.")
        else pick(Place("My location", "Current position", l.latitude, l.longitude, "Where your phone says it is right now."))
    }

    private fun loadPlaces(key: String): List<Place> {
        val a = JSONArray(prefs.getString(key, "[]"))
        return (0 until a.length()).map { val o = a.getJSONObject(it); Place(o.getString("n"), o.getString("r"), o.getDouble("la"), o.getDouble("lo"), o.optString("note"), o.optString("p")) }
    }
    private fun savePlaces(key: String, list: List<Place>) {
        val a = JSONArray(); list.forEach { a.put(JSONObject().put("n", it.name).put("r", it.region).put("la", it.lat).put("lo", it.lon).put("note", it.note).put("p", it.persona)) }
        prefs.edit().putString(key, a.toString()).apply()
    }
    private fun toggleSave() {
        val p = sel ?: return
        val list = loadPlaces("saved").toMutableList()
        if (!list.removeAll { it.lat == p.lat && it.lon == p.lon }) list.add(p)
        savePlaces("saved", list); refreshUi()
    }
    private fun listDialog(title: String, items: List<Place>, label: (Place) -> String, then: (Place) -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setItems(items.map(label).toTypedArray()) { _, i -> then(items[i]) }.show()
    }
    private fun listSheet(title: String, hint: String, items: List<String>, onLong: ((Int) -> Unit)? = null, onTap: (Int) -> Unit) {
        val box = sheetBox(title, if (hint.isEmpty()) null else hint)
        val d = sheet(box)
        items.forEachIndexed { i, label ->
            val r = listRow(label) { d.dismiss(); onTap(i) }
            if (onLong != null) r.setOnLongClickListener { d.dismiss(); onLong(i); true }
            box.addView(r, lp(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4); bottomMargin = dp(4) })
        }
        d.show()
    }
    private fun showSaved() { val s = loadPlaces("saved"); if (s.isEmpty()) toast("Nothing saved yet. Open a place and tap the star.") else listDialog("Saved", s, { "${it.name} · ${it.region}" }) { pick(it) } }

    private fun showExplore() {
        val box = sheetBox("Explore", "Luxury stays, escapes and your recent searches")
        val d = sheet(box)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var cur: List<Place> = FEATURED
        val tabs = listOf("All", "Luxury", "Escape", "Recent")
        fun fill(tag: String) {
            list.removeAllViews()
            val recent = tag == "Recent"
            cur = if (tag == "All") FEATURED else FEATURED.filter { it.tag == tag }
            val labels: List<String> = if (recent) recents() else cur.map { it.name + "\n" + it.region }
            if (labels.isEmpty()) list.addView(tv(13f, TITAN).apply { text = "Nothing here yet. Your recent searches show up here."; setPadding(dp(4), dp(12), 0, dp(4)) })
            labels.forEachIndexed { i, l ->
                list.addView(listRow(l) { d.dismiss(); if (recent) { search.setText(l); runSearch() } else pick(cur[i]) }, lp(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4); bottomMargin = dp(4) })
            }
        }
        box.addView(seg(tabs, 0) { fill(tabs[it]) }, lp(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })
        box.addView(list, lp(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(6) })
        fill("All"); d.show()
    }

    // ---------- characters and journeys
    /** A short, believable day for any character: leave, wander three stops, come home. */
    private fun journeyFor(p: Place): Scene {
        val seed = (p.name + p.persona).hashCode() and 0x7fffffff
        val b0 = (seed % 360).toDouble()
        val acts = listOf("Morning stroll", "Coffee stop", "Boutique visit", "Viewpoint", "Lunch spot", "Evening walk")
        val i0 = seed % 6
        fun off(m: Double, bear: Double, nm: String): Place {
            val r = Math.toRadians(bear)
            return Place(nm, p.region, p.lat + m * Math.cos(r) / 111320.0, p.lon + m * Math.sin(r) / (111320.0 * Math.cos(Math.toRadians(p.lat))))
        }
        val stops = listOf(p, off(450.0, b0, acts[i0]), off(800.0, b0 + 110, acts[(i0 + 2) % 6]), off(600.0, b0 + 220, acts[(i0 + 4) % 6]), Place(p.name, p.region, p.lat, p.lon))
        return Scene((if (p.persona.isEmpty()) p.name else p.persona) + "'s day", stops, listOf(2, 5, 10, 5, 10))
    }
    private fun startCharacter(p: Place) { toast((if (p.persona.isEmpty()) "Starting" else p.persona + " starts their day") + " in " + p.name + "…"); start(journeyFor(p)) }

    private fun showProfileMenu() {
        val box = sheetBox("Profile", if (SimState.active) "● " + SimState.name + (if (SimState.persona.isEmpty()) "" else ", as " + SimState.persona) else "○ Real Location Mode  ·  v" + appVersion())
        val d = sheet(box)
        fun tile(icon: String, t: String, s: String, f: () -> Unit): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = grad(0xFF1F2025.toInt(), 0xFF111216.toInt(), LINE, dp(20).toFloat()); setPadding(dp(14), dp(14), dp(14), dp(14))
            contentDescription = t; press(this); setOnClickListener { d.dismiss(); f() }
            val badge = FrameLayout(this@MainActivity).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(1), TITAN); setColor(0x14FFFFFF) } }
            badge.addView(ico(icon, SILVER, 20), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
            addView(badge, lp(dp(40), dp(40)))
            addView(tv(14.5f, PEARL).apply { text = t; setPadding(0, dp(12), 0, 0) })
            addView(tv(11.5f, TITAN).apply { text = s; setPadding(0, dp(2), 0, 0) })
        }
        fun grid(vararg tiles: LinearLayout) {
            var i = 0
            while (i < tiles.size) {
                val r = LinearLayout(this)
                r.addView(tiles[i], lp(0, MATCH_PARENT).apply { weight = 1f; setMargins(0, dp(4), dp(4), dp(4)) })
                if (i + 1 < tiles.size) r.addView(tiles[i + 1], lp(0, MATCH_PARENT).apply { weight = 1f; setMargins(dp(4), dp(4), 0, dp(4)) })
                else r.addView(View(this), lp(0, 1).apply { weight = 1f })
                box.addView(r); i += 2
            }
        }
        fun row(icon: String, t: String, danger: Boolean = false, f: () -> Unit) {
            val c = if (danger) 0xFFE8A0A8.toInt() else PEARL
            box.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; background = dark(dp(16).toFloat()); setPadding(dp(16), dp(13), dp(14), dp(13)); contentDescription = t
                press(this); setOnClickListener { d.dismiss(); f() }
                addView(ico(icon, if (danger) c else SILVER, 20))
                addView(tv(14.5f, c).apply { text = t; setPadding(dp(14), 0, 0, 0) }, lp(0, WRAP_CONTENT).apply { weight = 1f })
                addView(ico("chev", TITAN, 18))
            }, lp(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4); bottomMargin = dp(4) })
        }
        box.addView(head("Play"))
        grid(
            tile("person", "Characters", "Tap one to start their day") { showProfiles() },
            tile("route", "Journeys", "Scripted trips with stops") { showScenes() },
            tile("plus", "New character", "At the selected place") { newProfile() },
            tile("arrow", "Day journey", "Start one right here") { val p = sel; if (p == null) toast("Pick a place first") else start(journeyFor(p)) },
            tile("map", "GPX route", "Import a file and run it") { pickGpx() },
            tile("share", "Character card", "Share it as an image") { shareCard() })
        box.addView(head("Records and tools"))
        row("clock", "Session history") { showHistory() }
        row("pulse", "Diagnostics") { showDiagnostics() }
        row("download", "Backup and restore") { showBackup() }
        box.addView(head("App"))
        row("help", "How Locara works") { showWalkthrough() }
        row("shield", "Safety notes") { showSafety() }
        row("info", "About and licenses") { showAbout() }
        row("trash", "Delete all my data", true) { confirmDelete() }
        d.show()
    }
    private fun showProfiles() {
        val mine = loadPlaces("profiles"); val all = mine + FEATURED.filter { it.persona.isNotEmpty() }
        listSheet("Roleplay characters", "Tap a character and their day starts by itself. They leave, wander, and come back, and you can watch the route on the map.",
            all.map { (if (mine.contains(it)) "★  " else "") + it.persona + "  ·  " + it.name }) { startCharacter(all[it]) }
    }
    private fun newProfile() {
        val p = sel ?: run { toast("Pick a place first"); return }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        val n = EditText(this).apply { hint = "Character name"; setSingleLine() }
        val s = EditText(this).apply { hint = "One-line backstory"; setSingleLine() }
        box.addView(n); box.addView(s)
        AlertDialog.Builder(this).setTitle("New character at ${p.name}").setView(box)
            .setPositiveButton("Save") { _, _ ->
                val name = n.text.toString().trim()
                if (name.isEmpty()) toast("Give the character a name")
                else { savePlaces("profiles", loadPlaces("profiles") + p.copy(persona = name, note = s.text.toString().trim().ifEmpty { p.note })); toast("Character saved. Find it under Roleplay characters.") }
            }.setNegativeButton("Cancel", null).show()
    }

    private fun loadScenes(): List<Scene> {
        val a = JSONArray(prefs.getString("scenes", "[]"))
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i); val st = o.getJSONArray("s")
            val stops = ArrayList<Place>(); val dw = ArrayList<Int>()
            for (k in 0 until st.length()) { val x = st.getJSONObject(k); stops.add(Place(x.getString("n"), x.getString("r"), x.getDouble("la"), x.getDouble("lo"))); dw.add(x.getInt("d")) }
            Scene(o.getString("name"), stops, dw)
        }
    }
    private fun storeScenes(l: List<Scene>) {
        val a = JSONArray()
        l.forEach { sc ->
            val st = JSONArray()
            sc.stops.forEachIndexed { i, p -> st.put(JSONObject().put("n", p.name).put("r", p.region).put("la", p.lat).put("lo", p.lon).put("d", sc.dwell[i])) }
            a.put(JSONObject().put("name", sc.name).put("s", st))
        }
        prefs.edit().putString("scenes", a.toString()).apply()
    }
    private fun showScenes() {
        val mine = loadScenes(); val all = BUILTIN + mine
        val items = all.mapIndexed { i, s -> (if (i < BUILTIN.size) "◆  " else "▶  ") + s.name + "  ·  " + s.stops.size + " stops" } + "＋  New scripted journey"
        listSheet("Scripted journeys", "Tap one and the trip starts automatically. Long-press one of yours to delete it.", items, { i ->
            if (i < BUILTIN.size) toast("Built-in journeys can't be deleted.")
            else if (i < all.size) AlertDialog.Builder(this).setTitle("Delete “" + all[i].name + "”?")
                .setPositiveButton("Delete") { _, _ -> storeScenes(mine.filterIndexed { j, _ -> j != i - BUILTIN.size }) }.setNegativeButton("Cancel", null).show()
            else toast("Tap to create a journey.")
        }) { i -> if (i == all.size) newScene() else start(all[i]) }
    }
    private fun newScene() {
        val et = EditText(this).apply { hint = "Journey name"; setSingleLine() }
        AlertDialog.Builder(this).setTitle("New scripted journey").setView(et)
            .setPositiveButton("Next") { _, _ -> sceneAdd(et.text.toString().trim().ifEmpty { "My journey" }, ArrayList(), ArrayList()) }
            .setNegativeButton("Cancel", null).show()
    }
    private fun sceneAdd(nm: String, stops: ArrayList<Place>, dw: ArrayList<Int>) {
        val pool = (sel?.let { listOf(it) } ?: emptyList()) + loadPlaces("saved") + FEATURED
        listDialog("Stop ${stops.size + 1}: choose a place", pool, { it.name + " · " + it.region }) { p ->
            AlertDialog.Builder(this).setTitle("Stay at ${p.name} for…").setItems(arrayOf("Not at all", "5 min", "15 min", "30 min", "1 hour")) { _, i ->
                stops.add(p); dw.add(intArrayOf(0, 5, 15, 30, 60)[i])
                AlertDialog.Builder(this).setTitle("${stops.size} stop(s) added").setMessage(stops.joinToString("  →  ") { it.name })
                    .setPositiveButton("Add another") { _, _ -> sceneAdd(nm, stops, dw) }
                    .setNeutralButton("Save journey") { _, _ ->
                        if (stops.size < 2) toast("A journey needs at least two stops")
                        else { storeScenes(loadScenes() + Scene(nm, ArrayList(stops), ArrayList(dw))); toast("Journey saved") }
                    }.setNegativeButton("Cancel", null).show()
            }.show()
        }
    }

    // ---------- GPX import
    private fun pickGpx() {
        try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 20) } catch (e: Exception) { toast("No file picker available.") }
    }
    @Suppress("DEPRECATION")
    override fun onActivityResult(rq: Int, rs: Int, data: Intent?) {
        super.onActivityResult(rq, rs, data)
        if (rq == 20 && rs == RESULT_OK) data?.data?.let { importGpx(it) }
    }
    private fun parseGpx(ins: InputStream): Pair<String, DoubleArray>? {
        val xp = Xml.newPullParser(); xp.setInput(ins, null)
        var name = ""; val pts = ArrayList<Double>(); val wpts = ArrayList<Double>()
        var ev = xp.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                when (xp.name) {
                    "trkpt", "rtept" -> { val la = xp.getAttributeValue(null, "lat"); val lo = xp.getAttributeValue(null, "lon"); if (la != null && lo != null) { pts.add(la.toDouble()); pts.add(lo.toDouble()) } }
                    "wpt" -> { val la = xp.getAttributeValue(null, "lat"); val lo = xp.getAttributeValue(null, "lon"); if (la != null && lo != null) { wpts.add(la.toDouble()); wpts.add(lo.toDouble()) } }
                    "name" -> if (name.isEmpty() && pts.isEmpty()) name = xp.nextText().trim()
                }
            }
            ev = xp.next()
        }
        val src = if (pts.size >= 4) pts else wpts
        if (src.size < 4) return null
        val n = src.size / 2; val step = maxOf(1, n / 2000)
        val out = ArrayList<Double>(); var k = 0
        while (k < n) { out.add(src[2 * k]); out.add(src[2 * k + 1]); k += step }
        if ((n - 1) % step != 0) { out.add(src[2 * n - 2]); out.add(src[2 * n - 1]) }
        return Pair(name, out.toDoubleArray())
    }
    private fun importGpx(uri: Uri) {
        toast("Reading route…")
        Thread {
            val r = try { contentResolver.openInputStream(uri)?.use { parseGpx(it) } } catch (e: Exception) { null }
            runOnUiThread {
                if (r == null) toast("Couldn't read a route from that file.")
                else {
                    val (nm, route) = r
                    val mode = prefs.getInt("mode", 0); val m = if (mode == 0) 1 else mode
                    val label = nm.ifEmpty { "GPX route" }
                    val plan = Plan(route, intArrayOf(0, route.size / 2 - 1), intArrayOf(0, 0), arrayOf(label + " · start", label), SPEEDS[m] * prefs.getInt("mult", 10) / 10f)
                    val gp = Place(label, "GPX route", route[0], route[1], "Imported route")
                    pick(gp, false); plannedStart = gp; planKey = "gpx"
                    showPlan(plan, "GPX · " + label, false, true)
                    toast("Route loaded. Tap Start on the route bar to run it.")
                }
            }
        }.start()
    }

    // ---------- history, diagnostics, card, backup, safety
    private fun showHistory() {
        val a = JSONArray(prefs.getString("hist", "[]"))
        if (a.length() == 0) { toast("No sessions yet."); return }
        val f = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())
        val rows = (0 until a.length()).map { val o = a.getJSONObject(it); "${o.getString("n")}\n${f.format(Date(o.getLong("s")))} · ${maxOf(1, (o.getLong("e") - o.getLong("s")) / 60000)} min" }
        AlertDialog.Builder(this).setTitle("Session history").setItems(rows.toTypedArray(), null).setPositiveButton("Close", null)
            .setNeutralButton("Clear") { _, _ -> prefs.edit().remove("hist").apply() }.show()
    }

    private fun diagText(): String {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val ago = if (SimState.lastPush > 0) ((System.currentTimeMillis() - SimState.lastPush) / 1000).toString() + " s ago" else "never"
        return listOf(
            "Mode: " + (if (SimState.active) "Simulation Mode" else "Real Location Mode"),
            "Service running: " + MockLocationService.running,
            "Mock location app selected: " + mockAllowed(),
            "Battery unrestricted: " + pm.isIgnoringBatteryOptimizations(packageName),
            "Place: " + SimState.name + " (" + SimState.region + ")",
            "Position: " + "%.5f, %.5f".format(SimState.lat, SimState.lon) + "  ±" + SimState.acc.toInt() + " m",
            "Updates sent: " + SimState.pushCount + ", last " + ago,
            "Providers: gps, network" + (if (Build.VERSION.SDK_INT >= 31) ", fused" else ""),
            "Play services client: " + (if (SimState.fusedMode) "mock mode on" else "not confirmed") + (if (SimState.fusedErr.isNotEmpty()) " (" + SimState.fusedErr + ")" else ""),
            "Clock: " + SimState.dateText() + " " + SimState.timeText() + " " + SimState.tzLabel() + (if (SimState.customClock) " (custom)" else " (auto)"),
            "Route: " + (if (SimState.hasRoute) fmtDist(SimState.routeDone) + " of " + fmtDist(SimState.routeTotal) + (if (SimState.paused) ", paused" else "") else "none"),
            "Device: " + Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"
        ).joinToString("\n")
    }
    private fun showDiagnostics() {
        val t = diagText()
        AlertDialog.Builder(this).setTitle("Diagnostics").setMessage(t)
            .setPositiveButton("Copy") { _, _ -> (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Locara diagnostics", t)); toast("Copied") }
            .setNegativeButton("Close", null).show()
    }

    /** A shareable character card with a clear Simulated badge. */
    private fun shareCard() {
        val persona = sel?.persona?.takeIf { it.isNotEmpty() } ?: SimState.persona
        if (persona.isEmpty()) { toast("Pick a character first: Profile > Roleplay characters."); return }
        val live = SimState.active && SimState.persona == persona
        val place = if (live) SimState.placeName else sel?.name ?: ""
        val region = if (live) SimState.region else sel?.region ?: ""
        val note = sel?.takeIf { it.persona == persona }?.note ?: ""
        val w = 1080; val hh = 1350
        val bmp = Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888); val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, hh.toFloat(), 0xFF1D1E23.toInt(), OBS, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w.toFloat(), hh.toFloat(), p); p.shader = null
        getDrawable(R.drawable.ic_launcher_foreground)?.let { it.setBounds(w / 2 - 190, 110, w / 2 + 190, 490); it.draw(c) }
        p.textAlign = Paint.Align.CENTER
        p.color = PEARL; p.typeface = LIGHT; p.textSize = 96f; c.drawText(persona, w / 2f, 640f, p)
        if (note.isNotEmpty()) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = SILVER; textSize = 40f; typeface = Typeface.create("sans-serif", Typeface.NORMAL) }
            val sl = StaticLayout.Builder.obtain(note, 0, note.length, tp, 860).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
            c.save(); c.translate((w - 860) / 2f, 690f); sl.draw(c); c.restore()
        }
        p.typeface = Typeface.create("sans-serif", Typeface.NORMAL); p.color = SILVER; p.textSize = 44f
        c.drawText(place + (if (region.isEmpty()) "" else "  ·  " + region), w / 2f, 960f, p)
        if (SimState.active) { p.color = TITAN; p.textSize = 34f; c.drawText(SimState.dateText() + "  ·  " + SimState.timeText() + "  " + SimState.tzLabel(), w / 2f, 1020f, p) }
        p.color = PEARL; p.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); p.textSize = 30f; p.letterSpacing = .15f
        c.drawText("SIMULATED · LOCARA", w / 2f, 1240f, p)
        p.letterSpacing = 0f; p.color = TITAN; p.textSize = 28f; p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        c.drawText("A roleplay character. Not a real location.", w / 2f, 1290f, p)
        try {
            val f = File(File(cacheDir, "shared").apply { mkdirs() }, "CARD_" + System.currentTimeMillis() + ".png")
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share character card"))
        } catch (e: Exception) { toast("Couldn't create the card.") }
    }

    private fun backupJson(): String = JSONObject().put("saved", JSONArray(prefs.getString("saved", "[]"))).put("profiles", JSONArray(prefs.getString("profiles", "[]"))).put("scenes", JSONArray(prefs.getString("scenes", "[]"))).toString()
    private fun showBackup() {
        AlertDialog.Builder(this).setTitle("Backup & restore").setItems(arrayOf("Copy backup to clipboard", "Share backup as text", "Restore from clipboard")) { _, i ->
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            when (i) {
                0 -> { cm.setPrimaryClip(ClipData.newPlainText("Locara backup", backupJson())); toast("Backup copied") }
                1 -> startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, backupJson()), "Share backup"))
                else -> try {
                    val o = JSONObject(cm.primaryClip?.getItemAt(0)?.text?.toString() ?: "")
                    prefs.edit().putString("saved", o.getJSONArray("saved").toString()).putString("profiles", o.getJSONArray("profiles").toString()).putString("scenes", o.getJSONArray("scenes").toString()).apply()
                    toast("Restored"); refreshUi()
                } catch (e: Exception) { toast("The clipboard doesn't hold a Locara backup.") }
            }
        }.show()
    }

    private val safetyText = "Locara uses Android's mock location feature. While Simulation Mode is on, every app on this phone receives the simulated location, including apps that share your position with other people, and apps can see that it is mocked.\n\nUse it for roleplay and privacy on your own phone, with people who know it's a game. Don't use it for work check-ins, deliveries, exams, games that forbid it, or to deceive anyone. Photos from the LARP Camera carry a visible Simulated tag.\n\nIn an emergency, turn Simulation Mode off first so apps and people who need your real position can find you.\n\nYou can stop anytime: the Stop button, the notification (also on the lock screen), the Quick Settings tile, or the toggle."
    private fun showSafety() { AlertDialog.Builder(this).setTitle("Safety notes").setMessage(safetyText).setPositiveButton("OK", null).show() }

    // ---------- about, updates, delete data
    private fun appVersion(): String = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" }
    private fun openUrl(u: String) { try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } catch (e: Exception) { toast("No browser available.") } }

    private fun showAbout() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = panel(); setPadding(dp(20), dp(18), dp(20), dp(18)) }
        val d = sheet(box)
        box.addView(tv(20f, PEARL).apply { typeface = LIGHT; text = "Locara " + appVersion() })
        box.addView(tv(13f, SILVER).apply { setPadding(0, dp(8), 0, 0); text = "Simulate. Explore. LARP. Free and open source under the MIT license. Locara is an independent project and is not affiliated with or endorsed by Google, OpenStreetMap, or any map, weather or location service." })
        box.addView(head("Credits"))
        box.addView(tv(12.5f, SILVER).apply {
            setLineSpacing(0f, 1.2f)
            text = "Map data © OpenStreetMap contributors (ODbL). Tiles are served by the OpenStreetMap Foundation.\nSearch: Nominatim. Routes: routing.openstreetmap.de (FOSSGIS).\nWeather: Open-Meteo.com (CC BY 4.0).\nMap library: osmdroid (Apache 2.0). Camera: AndroidX CameraX (Apache 2.0). Location services: Google Play services (Google APIs Terms of Service). AndroidX libraries (Apache 2.0)."
        })
        box.addView(head("Links"))
        val r1 = LinearLayout(this); val r2 = LinearLayout(this)
        r1.addView(pill("Privacy policy", null, 1) { openUrl("https://github.com/$REPO/blob/HEAD/PRIVACY.md") }, rowLp(44))
        r1.addView(pill("Terms of use", null, 1) { openUrl("https://github.com/$REPO/blob/HEAD/TERMS.md") }, rowLp(44))
        r2.addView(pill("Source code", null, 1) { openUrl("https://github.com/$REPO") }, rowLp(44))
        r2.addView(pill("Check for updates", null, 2) { d.dismiss(); checkUpdate() }, rowLp(44))
        box.addView(r1); box.addView(r2)
        d.show()
    }

    private fun newer(tag: String, cur: String): Boolean {
        fun parts(s: String) = s.trimStart('v', 'V').split(".").map { it.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
        val a = parts(tag); val b = parts(cur)
        for (i in 0 until maxOf(a.size, b.size)) { val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }; if (x != y) return x > y }
        return false
    }

    /** Asks GitHub for the latest release. Nothing is downloaded or installed automatically. */
    private fun checkUpdate() {
        toast("Checking for updates…")
        Thread {
            try {
                val c = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
                c.setRequestProperty("User-Agent", "Locara-update-check"); c.setRequestProperty("Accept", "application/vnd.github+json")
                c.connectTimeout = 8000; c.readTimeout = 8000
                val o = JSONObject(c.inputStream.bufferedReader().readText())
                val tag = o.getString("tag_name"); val url = o.getString("html_url")
                runOnUiThread {
                    if (newer(tag, appVersion())) AlertDialog.Builder(this).setTitle("Update available")
                        .setMessage("Version " + tag + " is out. You have " + appVersion() + ".")
                        .setPositiveButton("Open release page") { _, _ -> openUrl(url) }.setNegativeButton("Later", null).show()
                    else toast("You're on the latest version.")
                }
            } catch (e: Exception) { runOnUiThread { toast("Couldn't check for updates.") } }
        }.start()
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this).setTitle("Delete all my data?")
            .setMessage("This stops any simulation and erases saved places, characters, journeys, history, camera settings, cached map tiles and temporary photos on this phone. Photos you saved to your gallery are not touched.")
            .setPositiveButton("Delete") { _, _ -> deleteAll() }.setNegativeButton("Cancel", null).show()
    }
    private fun deleteAll() {
        stopService(Intent(this, MockLocationService::class.java))
        listOf("locara", "locara_sim", "locara_cam").forEach { getSharedPreferences(it, MODE_PRIVATE).edit().clear().apply() }
        SimState.wipe(this)
        try { File(cacheDir, "shared").deleteRecursively(); File(filesDir, "osm").deleteRecursively() } catch (e: Exception) {}
        toast("All Locara data deleted"); recreate()
    }

    // ---------- first-run walkthrough
    private fun notifOk() = Build.VERSION.SDK_INT < 33 || checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED
    private fun showWalkthrough() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val checks = listOf(
            Check("Locara is the mock location app", { mockAllowed() }, "Fix") { showSetup() },
            Check("Location permission", { checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED }, "Allow") { requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 3) },
            Check("Notifications (for the Stop button)", { notifOk() }, "Allow") { if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 3) },
            Check("Battery: unrestricted background use", { pm.isIgnoringBatteryOptimizations(packageName) }, "Allow") {
                try { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(Uri.parse("package:$packageName"))) } catch (e: Exception) { toast("Open Settings > Battery and allow Locara.") }
            },
            Check("Camera (for the LARP Camera)", { checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED }, "Allow") { requestPermissions(arrayOf(Manifest.permission.CAMERA), 3) })
        val steps = listOf(
            Step("pin", "Welcome to Locara", "Play a character anywhere on Earth. Locara changes the location your phone reports while Simulation Mode is on, and it always tells you when that is. This short guide covers everything you need."),
            Step("compass", "Pick a place or a character", "Search, browse Explore or tap the map, then press Start Simulation.\n\nOr open Profile > Roleplay characters and tap one: their day starts by itself. They leave, wander, and come back, and you watch the route as a line on the map."),
            Step("tune", "Choose Locara as the mock location app", "Android only lets you pick this yourself, once.\n\n1. Settings > About phone > tap Build number 7 times to turn on Developer options.\n2. Settings > System > Developer options > Select mock location app.\n3. Choose Locara.", btn = "Open Developer options", act = {
                try { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } catch (e: Exception) { toast("Open Settings > Developer options manually.") }
            }),
            Step("check", "Allow the basics", "Tap Allow on anything marked with a cross. Locara needs these to keep working while the screen is off. The ticks update when you come back.", checks = checks),
            Step("arrow", "Routes, speeds and journeys", "The sliders button next to Start opens settings: Walk, Jog, Cycle, Drive or Train, speed, a stop timer, and a simulated date and time.\n\nSet a destination and the route shows as a dashed line. It turns solid once the trip is running and shows how far you've got. Scripted journeys chain stops with waiting time, and Profile > Import GPX route runs a route from a file."),
            Step("camera", "LARP Camera", "Open Camera in the bottom bar. It is a real camera with zoom, flash and front and rear lenses. It stamps the simulated place, coordinates, time and weather on your photos. Drag the stamp anywhere. A small Simulated tag always stays on."),
            Step("star", "Stay safe and honest", "While Simulation Mode is on, every app on your phone sees the simulated location, and apps can tell it is mocked. Use it for roleplay with people who know it's a game, not for work check-ins, deliveries, exams, or to deceive anyone.\n\nStop any time from the toggle, the notification (also on the lock screen) or the Quick Settings tile. A 2-hour auto-stop is on by default.\n\nIn an emergency, turn Simulation Mode off first."))
        walk = Walkthrough(this, steps) { prefs.edit().putBoolean("walk", true).apply() }
        walk?.show()
    }

    // ---------- settings sheet
    private fun fmtWall(w: Long) = SimpleDateFormat("EEE, d MMM yyyy · HH:mm", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(w))

    private fun pickDateTime(done: () -> Unit) {
        val c = Calendar.getInstance()
        DatePickerDialog(this, { _, y, m, d ->
            TimePickerDialog(this, { _, hh, mi ->
                val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(y, m, d, hh, mi, 0) }
                prefs.edit().putLong("customWall", u.timeInMillis).putInt("timeMode", 1).apply(); done()
            }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun openSettings() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = panel(); setPadding(dp(20), dp(18), dp(20), dp(18)) }
        val d = sheet(box)
        box.addView(tv(20f, PEARL).apply { typeface = LIGHT; text = "Simulation settings" })

        box.addView(head("Movement"))
        val destBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = if (prefs.getInt("mode", 0) == 0) View.GONE else View.VISIBLE }
        val noDest = "No destination yet. Tap Set on map, then tap where you want to go."
        val destTxt = tv(13f, SILVER).apply { setPadding(dp(4), dp(6), 0, 0); text = if (dest == null) noDest else "Destination set. The planned route is shown on the map." }
        val destRow = LinearLayout(this)
        destRow.addView(pill("Set on map", "target", 1) { pickingDest = true; d.dismiss(); toast("Tap the map to set your destination") }, rowLp(44))
        destRow.addView(pill("Clear", null, 0) { clearDest(); destTxt.text = noDest }, rowLp(44))
        destBox.addView(destRow); destBox.addView(destTxt)
        box.addView(seg(MODES, prefs.getInt("mode", 0)) {
            prefs.edit().putInt("mode", it).apply(); destBox.visibility = if (it == 0) View.GONE else View.VISIBLE
            if (it == 0) { if (!routeLaunched) clearRoute() } else if (dest != null) { if (!routeLaunched) clearRoute(); previewDest() }
        })
        box.addView(destBox)
        val mt = tv(13f, SILVER).apply { setPadding(dp(4), dp(10), 0, 0); text = "Speed ×" + "%.1f".format(prefs.getInt("mult", 10) / 10f) }
        box.addView(mt)
        box.addView(SeekBar(this).apply {
            max = 25; progress = prefs.getInt("mult", 10) - 5
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { mt.text = "Speed ×" + "%.1f".format((p + 5) / 10f); prefs.edit().putInt("mult", p + 5).apply() }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })

        box.addView(head("Auto-stop"))
        box.addView(seg(listOf("Off", "30m", "1h", "2h", "4h"), prefs.getInt("timer", 3)) { prefs.edit().putInt("timer", it).apply() })

        box.addView(head("Simulated date & time"))
        val timeTxt = tv(13f, SILVER).apply { setPadding(dp(4), dp(8), 0, 0) }
        fun timeNote() { timeTxt.text = if (prefs.getInt("timeMode", 0) == 0) "Local time at the simulated place, then running on its own clock." else "Custom start: " + fmtWall(prefs.getLong("customWall", 0L)) }
        val pickBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = if (prefs.getInt("timeMode", 0) == 1) View.VISIBLE else View.GONE }
        pickBox.addView(pill("Pick date & time", null, 1) { pickDateTime { timeNote() } }, lp(MATCH_PARENT, dp(44)).apply { topMargin = dp(8) })
        box.addView(seg(listOf("Auto", "Custom"), prefs.getInt("timeMode", 0)) {
            prefs.edit().putInt("timeMode", it).apply(); pickBox.visibility = if (it == 1) View.VISIBLE else View.GONE
            if (it == 1 && prefs.getLong("customWall", -1L) < 0) pickDateTime { timeNote() } else timeNote()
        })
        box.addView(pickBox); box.addView(timeTxt); timeNote()

        box.addView(head("Accuracy"))
        val acc = tv(13f, SILVER).apply { text = "±${prefs.getInt("acc", 25)} m" }
        box.addView(acc)
        box.addView(SeekBar(this).apply {
            max = 95; progress = prefs.getInt("acc", 25) - 5
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { acc.text = "±${p + 5} m"; prefs.edit().putInt("acc", p + 5).apply() }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
        box.addView(Switch(this).apply { text = "Natural drift"; setTextColor(SILVER); isChecked = prefs.getBoolean("drift", true); setPadding(0, dp(12), 0, 0); setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean("drift", c).apply() } })

        box.addView(head("Stability"))
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        fun row(t: String, ok: Boolean?, btn: String, f: () -> Unit) = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(4), 0, dp(4))
            addView(tv(13f, if (ok == false) PEARL else SILVER).apply { text = (if (ok == true) "✓  " else if (ok == false) "✕  " else "•  ") + t }, lp(0, WRAP_CONTENT).apply { weight = 1f })
            addView(pill(btn, null, 1, false, f), lp(dp(92), dp(36)))
        }
        box.addView(row("Locara is the mock location app", mockAllowed(), "Fix") { d.dismiss(); showSetup() })
        box.addView(row("Battery: unrestricted background use", pm.isIgnoringBatteryOptimizations(packageName), "Allow") {
            try { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(Uri.parse("package:$packageName"))) } catch (e: Exception) { toast("Open Settings > Battery and allow Locara.") }
        })
        box.addView(row("Location mode: “GPS only” or “Device only” is steadiest", null, "Open") {
            try { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) } catch (e: Exception) { toast("Open Settings > Location.") }
        })
        box.addView(tv(11.5f, TITAN).apply { setPadding(0, dp(14), 0, 0); text = "Settings apply the next time you start or move the simulation. Routes come from a public routing server; if it is unreachable Locara uses a straight line." })
        d.show()
    }

    // ---------- starting the simulation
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

    /** Runs [go] once the safety notice, mock-location setup and permissions are all in place. */
    private fun gate(go: () -> Unit) {
        if (!prefs.getBoolean("ack", false)) {
            refreshUi()
            AlertDialog.Builder(this).setTitle("Before you simulate").setMessage(safetyText)
                .setPositiveButton("I understand") { _, _ -> prefs.edit().putBoolean("ack", true).apply(); gate(go) }
                .setNegativeButton("Cancel", null).show(); return
        }
        if (!mockAllowed()) { refreshUi(); showSetup(); return }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            pendingGo = go
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, "android.permission.POST_NOTIFICATIONS"), 1); return
        }
        go()
    }

    private fun start(scene: Scene? = null) {
        val p = scene?.stops?.first() ?: sel ?: run { toast("Pick a place first"); refreshUi(); return }
        gate {
            val mode = prefs.getInt("mode", 0); val d = dest
            if (scene != null) {
                pick(p, false)
                val m = if (scene.mode != 0) scene.mode else if (mode == 0) 1 else mode
                toast("Planning " + scene.name + "…")
                planScene(scene.stops, scene.dwell, m) { plan, fell -> if (fell) toast("Some legs use a straight line."); launch(p, plan, scene.name) }
            } else if (mode == 0) {
                launch(p, null, "")
            } else if (d == null) {
                refreshUi(); toast("Set a destination first, or switch Movement to Stay."); openSettings()
            } else {
                val cached = curPlan
                if (cached != null && !routeLaunched && planKey == keyFor(p, d, mode)) launch(p, cached, MODES[mode])
                else {
                    toast("Finding a route…")
                    planScene(listOf(p, Place("Destination", "Custom location", d.latitude, d.longitude)), listOf(0, 0), mode) { plan, fell ->
                        if (fell) toast("Route service unavailable. Using a straight line."); launch(p, plan, MODES[mode])
                    }
                }
            }
        }
    }

    private fun launch(p: Place, plan: Plan?, label: String) {
        if (plan != null) showPlan(plan, label, true, true) else { routeLaunched = false; clearRoute() }
        val mins = intArrayOf(0, 30, 60, 120, 240)[prefs.getInt("timer", 3).coerceIn(0, 4)]
        val wall = if (prefs.getInt("timeMode", 0) == 1) prefs.getLong("customWall", -1L) else -1L
        val i = Intent(this, MockLocationService::class.java)
            .putExtra("lat", p.lat).putExtra("lon", p.lon).putExtra("name", p.name).putExtra("region", p.region).putExtra("persona", p.persona)
            .putExtra("acc", prefs.getInt("acc", 25).toFloat()).putExtra("drift", prefs.getBoolean("drift", true))
            .putExtra("mins", mins).putExtra("tz", tzFor(p)).putExtra("wall", wall)
        if (plan != null) i.putExtra("route", plan.route).putExtra("stopIdx", plan.idx).putExtra("dwell", plan.dwell).putExtra("stopNames", plan.names).putExtra("speed", plan.speed)
        startForegroundService(i)
    }

    private fun planScene(stops: List<Place>, dwellMin: List<Int>, mode: Int, done: (Plan, Boolean) -> Unit) {
        val pts = ArrayList<Double>(); val idx = ArrayList<Int>(); var fell = false
        pts.add(stops[0].lat); pts.add(stops[0].lon); idx.add(0)
        val sp = SPEEDS[mode] * prefs.getInt("mult", 10) / 10f
        fun leg(k: Int) {
            if (k >= stops.size) {
                done(Plan(pts.toDoubleArray(), idx.toIntArray(), IntArray(stops.size) { dwellMin[it] * 60 }, stops.map { it.name }.toTypedArray(), sp), fell); return
            }
            fetchRoute(stops[k - 1].lat, stops[k - 1].lon, stops[k].lat, stops[k].lon, mode) { r, fb ->
                if (fb) fell = true
                var i = 2
                while (i < r.size) { pts.add(r[i]); pts.add(r[i + 1]); i += 2 }
                idx.add(pts.size / 2 - 1)
                leg(k + 1)
            }
        }
        leg(1)
    }

    /** Fetches a road route, or falls back to a straight line. Always calls back on the UI thread. */
    private fun fetchRoute(a1: Double, o1: Double, a2: Double, o2: Double, mode: Int, done: (DoubleArray, Boolean) -> Unit) {
        val straight = doubleArrayOf(a1, o1, a2, o2)
        if (mode == 5) { done(straight, false); return }
        Thread {
            val res = try {
                val svc = when (mode) { 1, 2 -> "routed-foot"; 3 -> "routed-bike"; else -> "routed-car" }
                val u = "https://routing.openstreetmap.de/$svc/route/v1/driving/$o1,$a1;$o2,$a2?overview=full&geometries=geojson"
                val c = URL(u).openConnection() as HttpURLConnection
                c.setRequestProperty("User-Agent", "Locara/2.1 (roleplay location app)"); c.connectTimeout = 10000; c.readTimeout = 15000
                val co = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("routes").getJSONObject(0).getJSONObject("geometry").getJSONArray("coordinates")
                val step = maxOf(1, co.length() / 1500); val out = ArrayList<Double>(); var i = 0
                while (i < co.length()) { val pt = co.getJSONArray(i); out.add(pt.getDouble(1)); out.add(pt.getDouble(0)); i += step }
                val last = co.getJSONArray(co.length() - 1)
                if ((co.length() - 1) % step != 0) { out.add(last.getDouble(1)); out.add(last.getDouble(0)) }
                out.toDoubleArray()
            } catch (e: Exception) { null }
            runOnUiThread { if (res == null) done(straight, true) else done(res, false) }
        }.start()
    }

    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(rc, p, r)
        if (rc == 3) { walk?.refresh(); return }
        val ok = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (rc == 2) { if (ok) useCurrent() else toast("Allow location access to use your current position."); return }
        if (ok) { val g = pendingGo; pendingGo = null; g?.invoke() } else toast("Allow location access so Android can run the simulation service.")
    }
}
