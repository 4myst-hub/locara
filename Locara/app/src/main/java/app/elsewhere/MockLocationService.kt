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
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import java.util.Date

/**
 * Keeps one simulated location alive on every provider an app might read (GPS, network, fused and
 * Google Play services), so the real position can't leak back in. SimState is the only state it uses.
 * Needs Locara selected under Developer options > Select mock location app.
 */
class MockLocationService : Service() {
    companion object {
        const val STOP = "app.elsewhere.STOP"
        const val RESUME = "app.elsewhere.RESUME"
        const val PAUSE = "app.elsewhere.PAUSE"
        @Volatile var running = false
        @Volatile var error = false
    }

    private lateinit var lm: LocationManager
    private var fused: FusedLocationProviderClient? = null
    private var wake: PowerManager.WakeLock? = null
    private val h = Handler(Looper.getMainLooper())
    private var route = DoubleArray(0); private var cum = DoubleArray(0)
    private var stopIdx = IntArray(0); private var dwell = IntArray(0); private var stopNames = arrayOf<String>()
    private var speed = 0f; private var travelled = 0.0; private var seg = 0; private var bearing = 0f; private var arrived = false
    private var nextStop = 0; private var dwellLeft = 0
    private var bLat = 0.0; private var bLon = 0.0
    private var ticks = 0L
    private var pace = 1.0
    private val provs = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
    private val tick = object : Runnable { override fun run() { push(); h.postDelayed(this, 1000) } }
    private val autoStop = Runnable { stopSelf() }

    override fun onBind(i: Intent?): IBinder? = null
    override fun onCreate() { super.onCreate(); lm = getSystemService(LOCATION_SERVICE) as LocationManager }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val a = i?.action
        if (a == STOP) { stopSelf(); return START_NOT_STICKY }
        if (a == PAUSE) {
            if (!running) { stopSelf(); return START_NOT_STICKY }
            SimState.paused = !SimState.paused; SimState.changed(); notifyNow(); return START_STICKY
        }
        var ok = true
        if (i != null && a != RESUME) {
            route = i.getDoubleArrayExtra("route") ?: DoubleArray(0)
            stopIdx = i.getIntArrayExtra("stopIdx") ?: IntArray(0)
            dwell = i.getIntArrayExtra("dwell") ?: IntArray(0)
            stopNames = i.getStringArrayExtra("stopNames") ?: arrayOf<String>()
            speed = i.getFloatExtra("speed", 0f)
            SimState.begin(this, i.getStringExtra("name") ?: "Somewhere", i.getStringExtra("region") ?: "", i.getStringExtra("persona") ?: "",
                i.getDoubleExtra("lat", 0.0), i.getDoubleExtra("lon", 0.0), i.getFloatExtra("acc", 25f), i.getBooleanExtra("drift", true),
                i.getStringExtra("tz") ?: "GMT+00:00", i.getLongExtra("wall", -1L), i.getIntExtra("mins", 0))
            buildRoute()
        } else if (!running) {
            ok = SimState.restore(this)
            route = DoubleArray(0); stopIdx = IntArray(0); dwell = IntArray(0); stopNames = arrayOf<String>(); speed = 0f
            buildRoute(); bLat = SimState.lat; bLon = SimState.lon
        }
        val fgOk = try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(1, notif(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION) else startForeground(1, notif())
            true
        } catch (e: Exception) { false }
        if (!ok || !fgOk) { stopSelf(); return START_NOT_STICKY }
        h.removeCallbacks(autoStop)
        if (SimState.endAt > 0) {
            val left = SimState.endAt - System.currentTimeMillis()
            if (left <= 0) { stopSelf(); return START_NOT_STICKY }
            h.postDelayed(autoStop, left)
        }
        if (!running) {
            if (!setup()) { error = true; stopSelf(); return START_NOT_STICKY }
            running = true
            try { wake = (getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "locara:sim").apply { setReferenceCounted(false); acquire(24 * 3600 * 1000L) } } catch (e: Exception) {}
            h.post(tick)
        }
        SimState.changed()
        return START_STICKY
    }

    private fun addTest(p: String) {
        try { lm.removeTestProvider(p) } catch (e: Exception) {}
        lm.addTestProvider(p, false, false, false, false, true, true, true, Criteria.POWER_LOW, Criteria.ACCURACY_FINE)
        lm.setTestProviderEnabled(p, true)
    }

    private fun setup(): Boolean {
        try { for (p in provs) addTest(p) } catch (e: SecurityException) { return false }
        if (Build.VERSION.SDK_INT >= 31) try { addTest("fused") } catch (e: Exception) {}
        try { val c = LocationServices.getFusedLocationProviderClient(this); fused = c; c.setMockMode(true).addOnSuccessListener { SimState.fusedMode = true }.addOnFailureListener { SimState.fusedErr = it.message ?: "mock mode failed" } } catch (e: Exception) { fused = null }
        return true
    }

    private fun dist(a1: Double, o1: Double, a2: Double, o2: Double): Double {
        val p1 = Math.toRadians(a1); val p2 = Math.toRadians(a2)
        val dp = Math.sin((p2 - p1) / 2); val dl = Math.sin(Math.toRadians(o2 - o1) / 2)
        return 2 * 6371000.0 * Math.asin(Math.sqrt(dp * dp + Math.cos(p1) * Math.cos(p2) * dl * dl))
    }

    private fun buildRoute() {
        val n = route.size / 2
        cum = DoubleArray(n)
        for (k in 1 until n) cum[k] = cum[k - 1] + dist(route[2 * k - 2], route[2 * k - 1], route[2 * k], route[2 * k + 1])
        travelled = 0.0; seg = 0; arrived = false; nextStop = 0; dwellLeft = 0
        bLat = SimState.baseLat; bLon = SimState.baseLon
        if (n > 0) { SimState.lat = route[0]; SimState.lon = route[1]; bLat = route[0]; bLon = route[1] }
        SimState.hasRoute = n > 1
        SimState.routeTotal = if (n > 0) cum[n - 1] else 0.0; SimState.routeSeg = 0; SimState.routeDone = 0.0; pace = 1.0
    }

    private fun placeAt(d: Double) {
        val n = route.size / 2
        while (seg < n - 2 && cum[seg + 1] < d) seg++
        val len = cum[seg + 1] - cum[seg]
        val f = if (len > 0) ((d - cum[seg]) / len).coerceIn(0.0, 1.0) else 1.0
        val a1 = route[2 * seg]; val o1 = route[2 * seg + 1]; val a2 = route[2 * seg + 2]; val o2 = route[2 * seg + 3]
        SimState.lat = a1 + (a2 - a1) * f; SimState.lon = o1 + (o2 - o1) * f
        val dl = Math.toRadians(o2 - o1); val r1 = Math.toRadians(a1); val r2 = Math.toRadians(a2)
        bearing = ((Math.toDegrees(Math.atan2(Math.sin(dl) * Math.cos(r2), Math.cos(r1) * Math.sin(r2) - Math.sin(r1) * Math.cos(r2) * Math.cos(dl))) + 360) % 360).toFloat()
    }

    private fun driftStep() {
        if (!SimState.drift) return
        val s = SimState.acc * .15 / 111000.0; val m = SimState.acc * .5 / 111000.0
        SimState.lat = (SimState.lat + (Math.random() - .5) * 2 * s).coerceIn(bLat - m, bLat + m)
        SimState.lon = (SimState.lon + (Math.random() - .5) * 2 * s).coerceIn(bLon - m, bLon + m)
    }

    private fun mk(p: String): Location {
        val l = Location(p)
        l.latitude = SimState.lat; l.longitude = SimState.lon; l.accuracy = SimState.acc; l.altitude = 0.0
        l.speed = if (SimState.moving) (speed * pace).toFloat() else 0f
        l.bearing = bearing
        l.verticalAccuracyMeters = 8f; l.speedAccuracyMetersPerSecond = 1f; l.bearingAccuracyDegrees = 15f
        l.time = System.currentTimeMillis(); l.elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        return l
    }

    private fun push() {
        ticks++
        val n = route.size / 2
        var moving = false
        if (!SimState.paused && dwellLeft <= 0 && n > 1 && travelled < cum[n - 1]) {
            pace = (pace + (Math.random() - .5) * .08).coerceIn(.8, 1.2)
            travelled += speed * pace
            if (nextStop < stopIdx.size && travelled >= cum[stopIdx[nextStop]]) {
                travelled = cum[stopIdx[nextStop]]
                placeAt(travelled)
                if (nextStop < stopNames.size) SimState.name = stopNames[nextStop]
                dwellLeft = if (nextStop < dwell.size) dwell[nextStop] else 0
                nextStop++
                bLat = SimState.lat; bLon = SimState.lon
            } else {
                placeAt(travelled); moving = true
                if (nextStop < stopNames.size) SimState.name = "En route to " + stopNames[nextStop]
            }
            if (travelled >= cum[n - 1]) { arrived = true; bLat = SimState.lat; bLon = SimState.lon }
        } else {
            if (dwellLeft > 0 && !SimState.paused) dwellLeft--
            if (n > 1 && !arrived && travelled >= cum[n - 1]) { arrived = true; bLat = SimState.lat; bLon = SimState.lon }
            driftStep()
        }
        SimState.moving = moving
        SimState.routeSeg = seg; SimState.routeDone = travelled
        var fatal = false; var again = false
        for (p in provs) try { lm.setTestProviderLocation(p, mk(p)) } catch (e: SecurityException) { fatal = true } catch (e: IllegalArgumentException) { again = true } catch (e: Exception) {}
        if (Build.VERSION.SDK_INT >= 31) try { lm.setTestProviderLocation("fused", mk("fused")) } catch (e: Exception) {}
        try { fused?.setMockLocation(mk("fused"))?.addOnFailureListener { SimState.fusedErr = it.message ?: "failed" } } catch (e: Exception) {}
        SimState.lastPush = System.currentTimeMillis(); SimState.pushCount++
        if (fatal) { error = true; stopSelf(); return }
        if (again) setup()
        if (ticks % 15 == 0L) SimState.persist(this)
        if (ticks % 30 == 0L) notifyNow()
        if (ticks % 3600 == 0L) remind()
    }

    private fun notifyNow() { try { getSystemService(NotificationManager::class.java).notify(1, notif()) } catch (e: Exception) {} }

    private fun open() = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    private fun act(code: Int, action: String) = PendingIntent.getService(this, code, Intent(this, MockLocationService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE)

    private fun notif(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("sim", "Locara simulation status", NotificationManager.IMPORTANCE_LOW).apply { lockscreenVisibility = Notification.VISIBILITY_PUBLIC })
        val until = if (SimState.endAt > 0) " Stops at " + android.text.format.DateFormat.getTimeFormat(this).format(Date(SimState.endAt)) + "." else ""
        val b = Notification.Builder(this, "sim")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Simulation Mode is on")
            .setContentText("${SimState.name}. Not your real location.$until")
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(open()).setOngoing(true)
        if (SimState.hasRoute) b.addAction(Notification.Action.Builder(Icon.createWithResource(this, android.R.drawable.ic_media_pause), if (SimState.paused) "Resume" else "Pause", act(2, PAUSE)).build())
        b.addAction(Notification.Action.Builder(Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel), "Stop", act(1, STOP)).build())
        return b.build()
    }

    private fun remind() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("remind", "Simulation reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val hrs = (System.currentTimeMillis() - SimState.startedAt) / 3600000
        nm.notify(2, Notification.Builder(this, "remind").setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Simulation Mode is still on")
            .setContentText("Locara has been simulating ${SimState.placeName} for about $hrs h. Tap to review or stop.")
            .setContentIntent(open()).setAutoCancel(true).build())
    }

    override fun onDestroy() {
        h.removeCallbacks(tick); h.removeCallbacks(autoStop)
        for (p in provs) try { lm.removeTestProvider(p) } catch (e: Exception) {}
        if (Build.VERSION.SDK_INT >= 31) try { lm.removeTestProvider("fused") } catch (e: Exception) {}
        try { fused?.setMockMode(false) } catch (e: Exception) {}
        try { wake?.let { if (it.isHeld) it.release() } } catch (e: Exception) {}
        running = false
        SimState.end(this)
        try { TileService.requestListeningState(this, ComponentName(this, SimTile::class.java)) } catch (e: Exception) {}
        super.onDestroy()
    }
}
