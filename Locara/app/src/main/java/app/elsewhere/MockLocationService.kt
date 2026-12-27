package app.elsewhere

import android.app.*
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.os.*
import android.service.quicksettings.TileService
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

/** Feeds a simulated location to Android's test providers while the user keeps it running.
 *  Requires Locara to be chosen under Developer options > Select mock location app. */
class MockLocationService : Service() {
    companion object {
        const val STOP = "app.elsewhere.STOP"
        @Volatile var active = false
        @Volatile var label = ""
        @Volatile var error = false
        @Volatile var lat = 0.0
        @Volatile var lon = 0.0
        @Volatile var endAt = 0L
        @Volatile var startedAt = 0L
        var listener: (() -> Unit)? = null
    }

    private lateinit var lm: LocationManager
    private val h = Handler(Looper.getMainLooper())
    private var bLat = 0.0; private var bLon = 0.0
    private var acc = 25f; private var drift = true
    private var route = DoubleArray(0); private var cum = DoubleArray(0)
    private var speed = 0f; private var travelled = 0.0; private var seg = 0; private var bearing = 0f; private var arrived = false
    private val provs = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
    private val tick = object : Runnable { override fun run() { push(); h.postDelayed(this, 1000) } }
    private val autoStop = Runnable { stopSelf() }

    override fun onBind(i: Intent?): IBinder? = null
    override fun onCreate() { super.onCreate(); lm = getSystemService(LOCATION_SERVICE) as LocationManager }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i == null || i.action == STOP) { stopSelf(); return START_NOT_STICKY }
        bLat = i.getDoubleExtra("lat", 0.0); bLon = i.getDoubleExtra("lon", 0.0)
        lat = bLat; lon = bLon
        acc = i.getFloatExtra("acc", 25f); drift = i.getBooleanExtra("drift", true)
        route = i.getDoubleArrayExtra("route") ?: DoubleArray(0)
        speed = i.getFloatExtra("speed", 0f)
        buildRoute()
        val mins = i.getIntExtra("mins", 0)
        h.removeCallbacks(autoStop)
        endAt = if (mins > 0) System.currentTimeMillis() + mins * 60000L else 0L
        if (mins > 0) h.postDelayed(autoStop, mins * 60000L)
        val name = i.getStringExtra("name") ?: "Somewhere"
        val persona = i.getStringExtra("persona") ?: ""
        label = if (persona.isEmpty()) name else "$name, as $persona"
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, notif(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        else startForeground(1, notif())
        if (!active) {
            if (!setup()) { error = true; listener?.invoke(); stopSelf(); return START_NOT_STICKY }
            active = true; startedAt = System.currentTimeMillis()
            h.post(tick)
        }
        refreshTile(); listener?.invoke()
        return START_NOT_STICKY
    }

    private fun setup(): Boolean = try {
        for (p in provs) {
            try { lm.removeTestProvider(p) } catch (e: Exception) {}
            lm.addTestProvider(p, false, false, false, false, true, true, true, Criteria.POWER_LOW, Criteria.ACCURACY_FINE)
            lm.setTestProviderEnabled(p, true)
        }
        true
    } catch (e: SecurityException) { false }

    private fun dist(a1: Double, o1: Double, a2: Double, o2: Double): Double {
        val p1 = Math.toRadians(a1); val p2 = Math.toRadians(a2)
        val dp = Math.sin((p2 - p1) / 2); val dl = Math.sin(Math.toRadians(o2 - o1) / 2)
        return 2 * 6371000.0 * Math.asin(Math.sqrt(dp * dp + Math.cos(p1) * Math.cos(p2) * dl * dl))
    }

    private fun buildRoute() {
        val n = route.size / 2
        cum = DoubleArray(n)
        for (k in 1 until n) cum[k] = cum[k - 1] + dist(route[2 * k - 2], route[2 * k - 1], route[2 * k], route[2 * k + 1])
        travelled = 0.0; seg = 0; arrived = false
        if (n > 0) { lat = route[0]; lon = route[1] }
    }

    private fun push() {
        val n = route.size / 2
        var moving = false
        if (n > 1 && travelled < cum[n - 1]) {
            travelled += speed
            while (seg < n - 2 && cum[seg + 1] < travelled) seg++
            val len = cum[seg + 1] - cum[seg]
            val f = if (len > 0) ((travelled - cum[seg]) / len).coerceIn(0.0, 1.0) else 1.0
            val a1 = route[2 * seg]; val o1 = route[2 * seg + 1]; val a2 = route[2 * seg + 2]; val o2 = route[2 * seg + 3]
            lat = a1 + (a2 - a1) * f; lon = o1 + (o2 - o1) * f
            val dl = Math.toRadians(o2 - o1); val r1 = Math.toRadians(a1); val r2 = Math.toRadians(a2)
            bearing = ((Math.toDegrees(Math.atan2(Math.sin(dl) * Math.cos(r2), Math.cos(r1) * Math.sin(r2) - Math.sin(r1) * Math.cos(r2) * Math.cos(dl))) + 360) % 360).toFloat()
            moving = true
        } else {
            if (n > 1 && !arrived) { bLat = lat; bLon = lon; arrived = true }
            if (drift) {
                val s = acc * .15 / 111000.0; val m = acc * .5 / 111000.0
                lat = (lat + (Math.random() - .5) * 2 * s).coerceIn(bLat - m, bLat + m)
                lon = (lon + (Math.random() - .5) * 2 * s).coerceIn(bLon - m, bLon + m)
            }
        }
        for (p in provs) try {
            val l = Location(p)
            l.latitude = lat; l.longitude = lon; l.accuracy = acc; l.altitude = 0.0
            l.speed = if (moving) speed else 0f
            if (moving) l.bearing = bearing
            l.time = System.currentTimeMillis(); l.elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            lm.setTestProviderLocation(p, l)
        } catch (e: Exception) {}
    }

    private fun refreshTile() {
        try { TileService.requestListeningState(this, ComponentName(this, SimTile::class.java)) } catch (e: Exception) {}
    }

    private fun notif(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("sim", "Locara simulation status", NotificationManager.IMPORTANCE_LOW).apply { lockscreenVisibility = Notification.VISIBILITY_PUBLIC })
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, MockLocationService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        val until = if (endAt > 0) " Stops at " + android.text.format.DateFormat.getTimeFormat(this).format(Date(endAt)) + "." else ""
        return Notification.Builder(this, "sim")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Locara is simulating a location")
            .setContentText("$label. Not your real location.$until")
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(open).setOngoing(true)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, android.R.drawable.ic_media_pause), "Stop", stop).build())
            .build()
    }

    override fun onDestroy() {
        h.removeCallbacks(tick); h.removeCallbacks(autoStop)
        for (p in provs) try { lm.removeTestProvider(p) } catch (e: Exception) {}
        if (active) try {
            val sp = getSharedPreferences("locara", MODE_PRIVATE)
            val old = JSONArray(sp.getString("hist", "[]")); val out = JSONArray()
            out.put(JSONObject().put("n", label).put("s", startedAt).put("e", System.currentTimeMillis()))
            for (k in 0 until minOf(old.length(), 19)) out.put(old.get(k))
            sp.edit().putString("hist", out.toString()).apply()
        } catch (e: Exception) {}
        active = false; endAt = 0L
        refreshTile(); listener?.invoke()
        super.onDestroy()
    }
}
