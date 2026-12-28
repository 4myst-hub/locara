package app.elsewhere

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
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
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class Place(val name: String, val region: String, val lat: Double, val lon: Double, val note: String = "", val persona: String = "", val tag: String = "")
class Scene(val name: String, val stops: List<Place>, val dwell: List<Int>)
class Plan(val route: DoubleArray, val idx: IntArray, val dwell: IntArray, val names: Array<String>, val speed: Float)

class MainActivity : Activity() {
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
    private val TZ = mapOf("Monte-Carlo" to "Europe/Monaco", "Beverly Hills" to "America/Los_Angeles", "Mayfair" to "Europe/London", "Knightsbridge" to "Europe/London",
        "Avenue Montaigne" to "Europe/Paris", "Ginza" to "Asia/Tokyo", "Palm Jumeirah" to "Asia/Dubai", "Downtown Dubai" to "Asia/Dubai",
        "Billionaires' Row" to "America/New_York", "East Hampton" to "America/New_York", "Star Island" to "America/New_York", "Malibu" to "America/Los_Angeles",
        "Aspen" to "America/Denver", "Sentosa Cove" to "Asia/Singapore", "The Peak" to "Asia/Hong_Kong", "Point Piper" to "Australia/Sydney",
        "Camps Bay" to "Africa/Johannesburg", "St. Moritz" to "Europe/Zurich", "Gstaad" to "Europe/Zurich", "Courchevel 1850" to "Europe/Paris",
        "Saint-Tropez" to "Europe/Paris", "Capri" to "Europe/Rome", "Positano" to "Europe/Rome", "Bellagio" to "Europe/Rome", "Golden Mile" to "Europe/Madrid",
        "Mykonos" to "Europe/Athens", "The Bund" to "Asia/Shanghai", "Bora Bora" to "Pacific/Tahiti", "Baa Atoll" to "Indian/Maldives",
        "Oia" to "Europe/Athens", "Ubud" to "Asia/Makassar", "Tromsø" to "Europe/Oslo")
    private val MODES = listOf("Stay", "Walk", "Jog", "Cycle", "Drive", "Train")
    private val SPEEDS = floatArrayOf(0f, 1.4f, 2.8f, 5f, 13f, 30f)

    private lateinit var map: MapView
    private lateinit var search: EditText
    private lateinit var toggle: Toggle
    private lateinit var frame: View
    private lateinit var sSmall: TextView; private lateinit var sBig: TextView
    private lateinit var tTitle: TextView; private lateinit var tSub: TextView; private lateinit var tNote: TextView
    private lateinit var btnSelect: LinearLayout; private lateinit var controlsRow: LinearLayout
    private lateinit var btnGo: LinearLayout; private lateinit var btnStop: LinearLayout; private lateinit var btnPause: LinearLayout
    private lateinit var starBtn: FrameLayout
    private val navKinds = listOf("Home" to "home", "Camera" to "camera", "Saved" to "bookmark", "Explore" to "compass", "Profile" to "person")
    private val navCols = mutableListOf<LinearLayout>()
    private val prefs by lazy { getSharedPreferences("locara", MODE_PRIVATE) }
    private var sel: Place? = null
    private var pin: Marker? = null
    private var dest: GeoPoint? = null
    private var destPin: Marker? = null
    private var pickingDest = false
    private var pendingScene: Scene? = null
    private val obs: () -> Unit = { refreshUi(); if (MockLocationService.error) { MockLocationService.error = false; showSetup() } }

    private fun tzFor(p: Place): String = TZ[p.name] ?: run {
        val h = Math.round(p.lon / 15.0).toInt()
        "GMT" + (if (h >= 0) "+" else "-") + Math.abs(h).toString().padStart(2, '0') + ":00"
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

        // top: search + mode card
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
        root.addView(bottom, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM).apply { setMargins(dp(12), 0, dp(12), dp(12)) })

        // a silver frame around the screen while Simulation Mode is on
        frame = View(this).apply { background = GradientDrawable().apply { setStroke(dp(3), SILVER); setColor(0) }; visibility = View.GONE }
        root.addView(frame, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        val splash = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(OBS); isClickable = true }
        splash.addView(ImageView(this).apply { setImageResource(R.drawable.ic_launcher_foreground); background = grad(0xFF16171C.toInt(), 0xFF0B0C0E.toInt(), LINE, dp(40).toFloat()) }, lp(dp(150), dp(150)))
        splash.addView(tv(30f, PEARL).apply { text = "LOCARA"; typeface = LIGHT; letterSpacing = .4f; setPadding(dp(14), dp(24), 0, 0) })
        splash.addView(tv(10.5f, TITAN).apply { text = "SIMULATE · EXPLORE · LARP"; letterSpacing = .3f; setPadding(dp(4), dp(8), 0, 0) })
        root.addView(splash, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        splash.animate().alpha(0f).setStartDelay(1200).setDuration(500).withEndAction { splash.visibility = View.GONE }.start()
        setContentView(root)

        // pick up a simulation that is already running, or resume one the system stopped
        if (SimState.active && !MockLocationService.running) try { startForegroundService(Intent(this, MockLocationService::class.java).setAction(MockLocationService.RESUME)) } catch (e: Exception) {}
        if (SimState.active) pick(Place(SimState.placeName, SimState.region, SimState.baseLat, SimState.baseLon, "", SimState.persona), true) else refreshUi()
    }

    override fun onResume() { super.onResume(); map.onResume(); SimState.observe(obs); refreshUi() }
    override fun onPause() { SimState.unobserve(obs); map.onPause(); super.onPause() }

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
        if (p == null) { tTitle.text = "Where to?"; tSub.text = "Search, pick a place, or tap the map."; tNote.visibility = View.GONE; return }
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
        map.overlays.add(destPin); map.invalidate(); toast("Destination set. Open settings to choose how to travel.")
    }
    private fun clearDest() { dest = null; destPin?.let { map.overlays.remove(it) }; destPin = null; map.invalidate() }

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
                c.setRequestProperty("User-Agent", "Locara/2.0 (roleplay location app)")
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
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, "android.permission.POST_NOTIFICATIONS"), 2); return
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
    private fun showSaved() { val s = loadPlaces("saved"); if (s.isEmpty()) toast("Nothing saved yet. Open a place and tap the star.") else listDialog("Saved", s, { "${it.name} · ${it.region}" }) { pick(it) } }

    private fun showExplore() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = panel(); setPadding(dp(16), dp(18), dp(16), dp(12)) }
        val d = sheet(box)
        box.addView(tv(20f, PEARL).apply { typeface = LIGHT; text = "Explore" })
        val lv = ListView(this).apply { divider = null }
        var cur: List<Place> = FEATURED
        var recent = false
        val tabs = listOf("All", "Luxury", "Escape", "Recent")
        fun fill(tag: String) {
            recent = tag == "Recent"
            cur = if (tag == "All") FEATURED else FEATURED.filter { it.tag == tag }
            val items: List<String> = if (recent) recents() else cur.map { it.name + " · " + it.region }
            lv.adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_list_item_1, items)
        }
        lv.setOnItemClickListener { _, _, i, _ -> d.dismiss(); if (recent) { search.setText(recents()[i]); runSearch() } else pick(cur[i]) }
        box.addView(seg(tabs, 0) { fill(tabs[it]) }, lp(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) })
        box.addView(lv, lp(MATCH_PARENT, dp(340)).apply { topMargin = dp(8) })
        fill("All"); d.show()
    }

    // ---------- profiles, scenes, history, backup, safety
    private fun showProfileMenu() {
        AlertDialog.Builder(this).setTitle("Profile")
            .setItems(arrayOf("Roleplay profiles", "Create profile at selected place", "Scenes", "Session history", "Backup & restore", "Safety notes")) { _, i ->
                when (i) { 0 -> showProfiles(); 1 -> newProfile(); 2 -> showScenes(); 3 -> showHistory(); 4 -> showBackup(); else -> showSafety() }
            }.show()
    }
    private fun showProfiles() {
        val mine = loadPlaces("profiles"); val all = mine + FEATURED.filter { it.persona.isNotEmpty() }
        listDialog("Roleplay profiles", all, { (if (mine.contains(it)) "★ " else "") + "${it.persona}  ·  ${it.name}" }) { pick(it); toast("${it.persona} is ready. Tap Start Simulation.") }
    }
    private fun newProfile() {
        val p = sel ?: run { toast("Pick a place first"); return }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        val n = EditText(this).apply { hint = "Character name"; setSingleLine() }
        val s = EditText(this).apply { hint = "One-line backstory"; setSingleLine() }
        box.addView(n); box.addView(s)
        AlertDialog.Builder(this).setTitle("New profile at ${p.name}").setView(box)
            .setPositiveButton("Save") { _, _ ->
                val name = n.text.toString().trim()
                if (name.isEmpty()) toast("Give the character a name")
                else { savePlaces("profiles", loadPlaces("profiles") + p.copy(persona = name, note = s.text.toString().trim().ifEmpty { p.note })); toast("Profile saved") }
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
        val sc = loadScenes()
        val names = (sc.map { "▶  " + it.name + "  ·  " + it.stops.size + " stops" } + "＋  New scene").toTypedArray()
        AlertDialog.Builder(this).setTitle("Scenes").setItems(names) { _, i ->
            if (i == sc.size) newScene()
            else AlertDialog.Builder(this).setTitle(sc[i].name).setMessage(sc[i].stops.joinToString("  →  ") { it.name })
                .setPositiveButton("Play") { _, _ -> start(sc[i]) }
                .setNegativeButton("Delete") { _, _ -> storeScenes(sc.filterIndexed { j, _ -> j != i }) }
                .setNeutralButton("Close", null).show()
        }.show()
    }
    private fun newScene() {
        val et = EditText(this).apply { hint = "Scene name"; setSingleLine() }
        AlertDialog.Builder(this).setTitle("New scene").setView(et)
            .setPositiveButton("Next") { _, _ -> sceneAdd(et.text.toString().trim().ifEmpty { "Scene" }, ArrayList(), ArrayList()) }
            .setNegativeButton("Cancel", null).show()
    }
    private fun sceneAdd(nm: String, stops: ArrayList<Place>, dw: ArrayList<Int>) {
        val pool = (sel?.let { listOf(it) } ?: emptyList()) + loadPlaces("saved") + FEATURED
        listDialog("Stop ${stops.size + 1}: choose a place", pool, { it.name + " · " + it.region }) { p ->
            AlertDialog.Builder(this).setTitle("Stay at ${p.name} for…").setItems(arrayOf("Not at all", "5 min", "15 min", "30 min", "1 hour")) { _, i ->
                stops.add(p); dw.add(intArrayOf(0, 5, 15, 30, 60)[i])
                AlertDialog.Builder(this).setTitle("${stops.size} stop(s) added").setMessage(stops.joinToString("  →  ") { it.name })
                    .setPositiveButton("Add another") { _, _ -> sceneAdd(nm, stops, dw) }
                    .setNeutralButton("Save scene") { _, _ ->
                        if (stops.size < 2) toast("A scene needs at least two stops")
                        else { storeScenes(loadScenes() + Scene(nm, ArrayList(stops), ArrayList(dw))); toast("Scene saved") }
                    }.setNegativeButton("Cancel", null).show()
            }.show()
        }
    }

    private fun showHistory() {
        val a = JSONArray(prefs.getString("hist", "[]"))
        if (a.length() == 0) { toast("No sessions yet."); return }
        val f = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())
        val rows = (0 until a.length()).map { val o = a.getJSONObject(it); "${o.getString("n")}\n${f.format(Date(o.getLong("s")))} · ${maxOf(1, (o.getLong("e") - o.getLong("s")) / 60000)} min" }
        AlertDialog.Builder(this).setTitle("Session history").setItems(rows.toTypedArray(), null).setPositiveButton("Close", null)
            .setNeutralButton("Clear") { _, _ -> prefs.edit().remove("hist").apply() }.show()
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

    private val safetyText = "Locara uses Android's mock location feature. While Simulation Mode is on, every app on this phone receives the simulated location, including apps that share your position with other people, and apps can see that it is mocked.\n\nUse it for roleplay and privacy on your own phone, with people who know it's a game. Don't use it for work check-ins, deliveries, exams, games that forbid it, or to deceive anyone. Photos from the LARP Camera carry a visible Simulated tag.\n\nYou can stop anytime: the Stop button, the notification (also on the lock screen), the Quick Settings tile, or the toggle."
    private fun showSafety() { AlertDialog.Builder(this).setTitle("Safety notes").setMessage(safetyText).setPositiveButton("OK", null).show() }

    // ---------- settings sheet
    private fun fmtWall(w: Long) = SimpleDateFormat("EEE, d MMM yyyy · HH:mm", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(w))

    private fun pickDateTime(done: () -> Unit) {
        val c = Calendar.getInstance()
        DatePickerDialog(this, { _, y, m, d ->
            TimePickerDialog(this, { _, h, mi ->
                val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(y, m, d, h, mi, 0) }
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
        val destTxt = tv(13f, SILVER).apply { setPadding(dp(4), dp(6), 0, 0); text = if (dest == null) noDest else "Destination set. Start the simulation to begin moving." }
        val destRow = LinearLayout(this)
        destRow.addView(pill("Set on map", "target", 1) { pickingDest = true; d.dismiss(); toast("Tap the map to set your destination") }, rowLp(44))
        destRow.addView(pill("Clear", null, 0) { clearDest(); destTxt.text = noDest }, rowLp(44))
        destBox.addView(destRow); destBox.addView(destTxt)
        box.addView(seg(MODES, prefs.getInt("mode", 0)) { prefs.edit().putInt("mode", it).apply(); destBox.visibility = if (it == 0) View.GONE else View.VISIBLE })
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

    private fun start(scene: Scene? = null) {
        val p = scene?.stops?.first() ?: sel ?: run { toast("Pick a place first"); refreshUi(); return }
        if (!prefs.getBoolean("ack", false)) {
            refreshUi()
            AlertDialog.Builder(this).setTitle("Before you simulate").setMessage(safetyText)
                .setPositiveButton("I understand") { _, _ -> prefs.edit().putBoolean("ack", true).apply(); start(scene) }
                .setNegativeButton("Cancel", null).show(); return
        }
        if (!mockAllowed()) { refreshUi(); showSetup(); return }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            pendingScene = scene
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, "android.permission.POST_NOTIFICATIONS"), 1); return
        }
        if (scene != null) pick(p, false)
        val mode = prefs.getInt("mode", 0); val d = dest
        when {
            scene != null -> {
                toast("Planning scene…")
                planScene(scene.stops, scene.dwell, if (mode == 0) 1 else mode) { plan, fell -> if (fell) toast("Some legs use a straight line."); launch(p, plan) }
            }
            mode == 0 -> launch(p, null)
            d == null -> { refreshUi(); toast("Set a destination first, or switch Movement to Stay."); openSettings() }
            else -> {
                toast("Finding a route…")
                planScene(listOf(p, Place("Destination", "Custom location", d.latitude, d.longitude)), listOf(0, 0), mode) { plan, fell ->
                    if (fell) toast("Route service unavailable. Using a straight line."); launch(p, plan)
                }
            }
        }
    }

    private fun launch(p: Place, plan: Plan?) {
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
                c.setRequestProperty("User-Agent", "Locara/2.0 (roleplay location app)"); c.connectTimeout = 10000; c.readTimeout = 15000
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
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) { if (rc == 1) { val s = pendingScene; pendingScene = null; start(s) } else useCurrent() }
        else toast("Allow location access so Android can run the simulation service.")
    }
}
