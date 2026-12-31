package app.elsewhere

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The single source of truth for the simulation. The service writes it, and the map screen,
 * the camera, the tile and the notification only read it. It also owns the simulated clock.
 */
object SimState {
    @Volatile var active = false
    @Volatile var placeName = ""
    @Volatile var name = ""
    @Volatile var region = ""
    @Volatile var persona = ""
    @Volatile var baseLat = 0.0
    @Volatile var baseLon = 0.0
    @Volatile var lat = 0.0
    @Volatile var lon = 0.0
    @Volatile var acc = 25f
    @Volatile var drift = true
    @Volatile var tz = "GMT+00:00"
    @Volatile var startedAt = 0L
    @Volatile var endAt = 0L
    @Volatile var paused = false
    @Volatile var moving = false
    @Volatile var hasRoute = false
    @Volatile var routeSeg = 0
    @Volatile var routeDone = 0.0
    @Volatile var routeTotal = 0.0
    @Volatile var customClock = false
    @Volatile var lastPush = 0L
    @Volatile var pushCount = 0L
    @Volatile var fusedMode = false
    @Volatile var fusedErr = ""
    @Volatile private var wallBase = 0L
    @Volatile private var elapsedBase = 0L

    private val observers = CopyOnWriteArrayList<() -> Unit>()
    private val main = Handler(Looper.getMainLooper())
    fun observe(f: () -> Unit) { if (!observers.contains(f)) observers.add(f) }
    fun unobserve(f: () -> Unit) { observers.remove(f) }
    fun changed() { main.post { observers.forEach { it() } } }

    fun begin(c: Context, n: String, r: String, p: String, la: Double, lo: Double, a: Float, d: Boolean, zone: String, customWall: Long, mins: Int) {
        val now = System.currentTimeMillis()
        placeName = n; name = n; region = r; persona = p
        baseLat = la; baseLon = lo; lat = la; lon = lo; acc = a; drift = d; tz = zone
        wallBase = if (customWall >= 0) customWall else now + TimeZone.getTimeZone(zone).getOffset(now)
        elapsedBase = SystemClock.elapsedRealtime()
        customClock = customWall >= 0
        if (!active) startedAt = now
        endAt = if (mins > 0) now + mins * 60000L else 0L
        paused = false; moving = false; hasRoute = false
        routeSeg = 0; routeDone = 0.0; routeTotal = 0.0; pushCount = 0L; fusedErr = ""; fusedMode = false
        active = true
        persist(c); changed()
    }

    /** The simulated wall clock, encoded as if it were UTC. It runs on the monotonic clock after it is seeded. */
    fun simNow() = wallBase + (SystemClock.elapsedRealtime() - elapsedBase)
    private fun utc(p: String) = SimpleDateFormat(p, Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(simNow()))
    fun timeText() = utc("HH:mm:ss")
    fun dateText() = utc("EEE, d MMM yyyy")
    fun tzLabel(): String {
        val t = TimeZone.getTimeZone(tz); val off = t.getOffset(simNow() - t.rawOffset); val m = Math.abs(off / 60000)
        return "GMT" + (if (off < 0) "-" else "+") + (m / 60).toString().padStart(2, '0') + ":" + (m % 60).toString().padStart(2, '0')
    }
    fun coordText(): String = String.format(Locale.US, "%.5f° %s   %.5f° %s", Math.abs(lat), if (lat >= 0) "N" else "S", Math.abs(lon), if (lon >= 0) "E" else "W")

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("locara_sim", Context.MODE_PRIVATE)
    private fun boot(c: Context) = try { Settings.Global.getInt(c.contentResolver, Settings.Global.BOOT_COUNT, -1) } catch (e: Exception) { -1 }

    fun persist(c: Context) {
        sp(c).edit().putBoolean("on", active).putString("pn", placeName).putString("n", name).putString("r", region).putString("p", persona)
            .putString("bla", baseLat.toString()).putString("blo", baseLon.toString()).putString("la", lat.toString()).putString("lo", lon.toString())
            .putBoolean("cc", customClock).putFloat("acc", acc).putBoolean("dr", drift).putString("tz", tz).putLong("st", startedAt).putLong("end", endAt)
            .putLong("wall", simNow()).putLong("at", System.currentTimeMillis()).putInt("boot", boot(c)).apply()
    }

    /** Reloads the last session after the process was killed. Returns false if there is nothing valid to resume. */
    fun restore(c: Context): Boolean {
        if (active) return true
        val s = sp(c)
        if (!s.getBoolean("on", false)) return false
        val now = System.currentTimeMillis()
        if (s.getInt("boot", -1) != boot(c) || (s.getLong("end", 0L) in 1 until now)) { s.edit().putBoolean("on", false).apply(); return false }
        placeName = s.getString("pn", "") ?: ""; name = s.getString("n", "") ?: ""; region = s.getString("r", "") ?: ""; persona = s.getString("p", "") ?: ""
        baseLat = (s.getString("bla", "0") ?: "0").toDouble(); baseLon = (s.getString("blo", "0") ?: "0").toDouble()
        lat = (s.getString("la", "0") ?: "0").toDouble(); lon = (s.getString("lo", "0") ?: "0").toDouble()
        customClock = s.getBoolean("cc", false); acc = s.getFloat("acc", 25f); drift = s.getBoolean("dr", true); tz = s.getString("tz", "GMT+00:00") ?: "GMT+00:00"
        startedAt = s.getLong("st", now); endAt = s.getLong("end", 0L)
        wallBase = s.getLong("wall", now) + (now - s.getLong("at", now)); elapsedBase = SystemClock.elapsedRealtime()
        paused = false; moving = false; hasRoute = false; active = true
        changed(); return true
    }

    /** Forgets everything, in memory and on disk. Used by "Delete all my data". */
    fun wipe(c: Context) {
        active = false; placeName = ""; name = ""; region = ""; persona = ""
        baseLat = 0.0; baseLon = 0.0; lat = 0.0; lon = 0.0; endAt = 0L; startedAt = 0L
        paused = false; moving = false; hasRoute = false
        sp(c).edit().clear().apply()
    }

    fun end(c: Context) {
        if (active) try {
            val sp = c.applicationContext.getSharedPreferences("locara", Context.MODE_PRIVATE)
            val old = JSONArray(sp.getString("hist", "[]")); val out = JSONArray()
            out.put(JSONObject().put("n", placeName + (if (persona.isEmpty()) "" else ", as $persona")).put("s", startedAt).put("e", System.currentTimeMillis()))
            for (k in 0 until minOf(old.length(), 19)) out.put(old.get(k))
            sp.edit().putString("hist", out.toString()).apply()
        } catch (e: Exception) {}
        active = false; paused = false; moving = false; hasRoute = false; endAt = 0L
        persist(c); changed()
    }
}
