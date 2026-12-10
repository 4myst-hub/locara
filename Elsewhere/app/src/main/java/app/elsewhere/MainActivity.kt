package app.elsewhere

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.AppOpsManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.View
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
import org.osmdroid.views.overlay.TilesOverlay
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Place(val name: String, val region: String, val lat: Double, val lon: Double, val note: String = "", val persona: String = "")

class MainActivity : Activity() {
    private val BG = 0xFF171A23.toInt(); private val RAISE = 0xFF232837.toInt()
    private val TEXT = 0xFFEBE8E1.toInt(); private val MUTE = 0xFF8D93A4.toInt(); private val SIM = 0xFF9D8CF7.toInt()
    private val FEATURED = listOf(
        Place("Monte-Carlo", "Monaco", 43.7384, 7.4246, "Yacht harbor, casino square, quiet money.", "The Heir"),
        Place("Beverly Hills", "California, USA", 34.0736, -118.4004, "Palm-lined avenues and hedged estates.", "The Producer"),
        Place("Mayfair", "London, UK", 51.5094, -0.1469, "Townhouses and private members' clubs.", "The Collector"),
        Place("Ginza", "Tokyo, Japan", 35.6717, 139.7640, "Flagship boutiques under neon.", "The Night Editor"),
        Place("Oia", "Santorini, Greece", 36.4618, 25.3753, "White domes above the caldera.", "The Honeymooner"),
        Place("Ubud", "Bali, Indonesia", -8.5069, 115.2625, "Rice terraces and jungle villas.", "Digital nomad"),
        Place("Tromsø", "Norway", 69.6492, 18.9553, "Aurora country above the Arctic Circle.", "Aurora chaser"),
        Place("Palm Jumeirah", "Dubai, UAE", 25.1124, 55.1390, "A man-made island of beachfront villas.", "The Developer"))

    private lateinit var map: MapView
    private lateinit var search: EditText
    private lateinit var status: TextView
    private lateinit var tTitle: TextView; private lateinit var tSub: TextView; private lateinit var tNote: TextView
    private lateinit var accLabel: TextView; private lateinit var seek: SeekBar; private lateinit var sw: Switch
    private lateinit var controls: LinearLayout; private lateinit var btnGo: Button; private lateinit var btnStop: Button; private lateinit var btnSave: Button
    private val prefs by lazy { getSharedPreferences("el", MODE_PRIVATE) }
    private var sel: Place? = null
    private var pin: Marker? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(c: Int, r: Int) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }
    private fun tv(size: Float, color: Int) = TextView(this).apply { textSize = size; setTextColor(color) }
    private fun btn(t: String, c: Int = TEXT, bg: Int = RAISE, f: () -> Unit) = Button(this).apply {
        text = t; isAllCaps = false; setTextColor(c); background = rounded(bg, 12); setOnClickListener { f() }
    }
    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = File(cacheDir, "osm"); osmdroidTileCache = File(cacheDir, "osm/tiles")
        }
        window.statusBarColor = BG
        map = MapView(this).apply {
            setTileSource(TileSourceFactory.MAPNIK); setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            overlayManager.tilesOverlay.setColorFilter(TilesOverlay.INVERT_COLORS)
            minZoomLevel = 2.5
            controller.setZoom(3.0); controller.setCenter(GeoPoint(20.0, 10.0))
            overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                    pick(Place("Dropped pin", "Custom location", p.latitude, p.longitude, "A spot you picked on the map."), false); return true
                }
                override fun longPressHelper(p: GeoPoint) = false
            }))
        }
        val root = FrameLayout(this)
        root.addView(map, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        val top = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(12), dp(12), 0) }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; background = rounded(BG, 14); setPadding(dp(16), 0, dp(6), 0) }
        search = EditText(this).apply {
            hint = "Search a place or paste lat, lon"; setHintTextColor(MUTE); setTextColor(TEXT); background = null
            setSingleLine(); inputType = InputType.TYPE_CLASS_TEXT; imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { _, _, _ -> runSearch(); true }
        }
        bar.addView(search, LinearLayout.LayoutParams(0, dp(50), 1f))
        bar.addView(Button(this).apply { text = "Places"; isAllCaps = false; setTextColor(0xFFD6B678.toInt()); background = null; setOnClickListener { showPlaces() } })
        top.addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        status = tv(13f, TEXT).apply { setPadding(dp(14), dp(8), dp(14), dp(8)) }
        top.addView(status, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        root.addView(top, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = rounded(BG, 20); setPadding(dp(18), dp(16), dp(18), dp(14)) }
        tTitle = tv(24f, TEXT).apply { typeface = Typeface.SERIF }
        tSub = tv(12.5f, MUTE); tNote = tv(14f, 0xFFB9BDC9.toInt()).apply { setPadding(0, dp(6), 0, dp(8)) }
        card.addView(tTitle); card.addView(tSub); card.addView(tNote)
        controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        accLabel = tv(13f, MUTE)
        seek = SeekBar(this).apply {
            max = 95; progress = prefs.getInt("acc", 25) - 5
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { accLabel.text = "Accuracy ±${p + 5} m"; prefs.edit().putInt("acc", p + 5).apply() }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        accLabel.text = "Accuracy ±${seek.progress + 5} m"
        sw = Switch(this).apply { text = "Natural drift"; setTextColor(MUTE); isChecked = prefs.getBoolean("drift", true); setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean("drift", c).apply() } }
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        btnGo = btn("Start simulating here", 0xFF14122A.toInt(), SIM) { start() }
        btnStop = btn("Stop", 0xFFFFC9D8.toInt(), 0xFF3A2430.toInt()) { stopService(Intent(this, MockLocationService::class.java)) }
        btnSave = btn("Save") { toggleSave() }
        row.addView(btnGo); row.addView(btnStop); row.addView(btnSave)
        controls.addView(accLabel); controls.addView(seek); controls.addView(sw); controls.addView(row)
        controls.addView(tv(11.5f, MUTE).apply { setPadding(0, dp(10), 0, 0); text = "Android marks mocked locations and every app on this phone will see this one. Elsewhere does not hide that." })
        card.addView(controls)
        root.addView(card, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM).apply { setMargins(dp(12), 0, dp(12), dp(12)) })
        setContentView(root)
        refreshUi()
    }

    override fun onResume() {
        super.onResume(); map.onResume()
        MockLocationService.listener = {
            runOnUiThread {
                refreshUi()
                if (MockLocationService.error) { MockLocationService.error = false; showSetup() }
            }
        }
        refreshUi()
    }
    override fun onPause() { MockLocationService.listener = null; map.onPause(); super.onPause() }

    private fun refreshUi() {
        val on = MockLocationService.active
        status.text = if (on) "Simulated: ${MockLocationService.label}. Not your real location." else "Real location (simulation off)"
        status.setTextColor(if (on) 0xFF14122A.toInt() else TEXT)
        status.background = rounded(if (on) SIM else BG, 99)
        val p = sel
        if (p == null) { tTitle.text = "Where to?"; tSub.text = ""; tNote.text = "Search, open Places, or tap the map to drop a pin."; controls.visibility = View.GONE; return }
        controls.visibility = View.VISIBLE
        tTitle.text = p.name; tSub.text = "${p.region}  ·  ${"%.4f, %.4f".format(p.lat, p.lon)}"; tNote.text = p.note
        btnGo.text = if (on) "Move simulation here" else "Start simulating here"
        btnStop.visibility = if (on) View.VISIBLE else View.GONE
        btnSave.text = if (saved().any { it.lat == p.lat && it.lon == p.lon }) "Saved ✓" else "Save"
    }

    private fun pick(p: Place, fly: Boolean = true) {
        sel = p
        pin?.let { map.overlays.remove(it) }
        pin = Marker(map).apply { position = GeoPoint(p.lat, p.lon); setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM); title = p.name }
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
                c.setRequestProperty("User-Agent", "Elsewhere/1.0 (roleplay location app)")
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
    private fun showPlaces() {
        val all = saved() + FEATURED
        AlertDialog.Builder(this).setTitle("Saved and featured places")
            .setItems(all.mapIndexed { i, p -> (if (i < all.size - FEATURED.size) "★ " else "") + p.name + "  ·  " + p.region }.toTypedArray()) { _, i -> pick(all[i]) }
            .show()
    }

    @Suppress("DEPRECATION")
    private fun mockAllowed() = try {
        (getSystemService(APP_OPS_SERVICE) as AppOpsManager).checkOpNoThrow("android:mock_location", Process.myUid(), packageName) == AppOpsManager.MODE_ALLOWED
    } catch (e: Exception) { false }

    private fun showSetup() {
        AlertDialog.Builder(this).setTitle("Choose Elsewhere as the mock location app")
            .setMessage("Android only lets one app simulate your location, and you choose it yourself:\n\n1. Turn on Developer options (Settings > About phone > tap Build number 7 times).\n2. Open Developer options > Select mock location app.\n3. Pick Elsewhere, then come back and start again.")
            .setPositiveButton("Open Developer options") { _, _ ->
                try { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } catch (e: Exception) { toast("Open Settings > Developer options manually.") }
            }.setNegativeButton("Not now", null).show()
    }

    private fun start() {
        val p = sel ?: return
        if (!mockAllowed()) { showSetup(); return }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, "android.permission.POST_NOTIFICATIONS"), 1); return
        }
        startForegroundService(Intent(this, MockLocationService::class.java)
            .putExtra("lat", p.lat).putExtra("lon", p.lon).putExtra("name", p.name).putExtra("persona", p.persona)
            .putExtra("acc", (seek.progress + 5).toFloat()).putExtra("drift", sw.isChecked))
    }

    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(rc, p, r)
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) start()
        else toast("Allow location access so Android can run the simulation service.")
    }
}
