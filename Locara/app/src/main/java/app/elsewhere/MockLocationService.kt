package app.elsewhere

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.os.*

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
        var listener: (() -> Unit)? = null
    }

    private lateinit var lm: LocationManager
    private val h = Handler(Looper.getMainLooper())
        private var bLat = 0.0; private var bLon = 0.0
    private var acc = 25f; private var drift = true
    private val provs = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
    private val tick = object : Runnable { override fun run() { push(); h.postDelayed(this, 1000) } }

    override fun onBind(i: Intent?): IBinder? = null
    override fun onCreate() { super.onCreate(); lm = getSystemService(LOCATION_SERVICE) as LocationManager }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i == null || i.action == STOP) { stopSelf(); return START_NOT_STICKY }
        bLat = i.getDoubleExtra("lat", 0.0); bLon = i.getDoubleExtra("lon", 0.0)
        Companion.lat = bLat; Companion.lon = bLon
        acc = i.getFloatExtra("acc", 25f); drift = i.getBooleanExtra("drift", true)
        val name = i.getStringExtra("name") ?: "Somewhere"
        val persona = i.getStringExtra("persona") ?: ""
        label = if (persona.isEmpty()) name else "$name, as $persona"
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, notif(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        else startForeground(1, notif())
        if (!active) {
            if (!setup()) { error = true; listener?.invoke(); stopSelf(); return START_NOT_STICKY }
            active = true
            h.post(tick)
        }
        listener?.invoke()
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

    private fun push() {
        if (drift) {
            val s = acc * .15 / 111000.0; val m = acc * .5 / 111000.0
            Companion.lat = (Companion.lat + (Math.random() - .5) * 2 * s).coerceIn(bLat - m, bLat + m)
            Companion.lon = (Companion.lon + (Math.random() - .5) * 2 * s).coerceIn(bLon - m, bLon + m)
        }
        for (p in provs) try {
            val l = Location(p)
            l.latitude = Companion.lat; l.longitude = Companion.lon; l.accuracy = acc; l.altitude = 0.0; l.speed = 0f
            l.time = System.currentTimeMillis(); l.elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            lm.setTestProviderLocation(p, l)
        } catch (e: Exception) {}
    }

    private fun notif(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("sim", "Locara simulation status", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, MockLocationService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, "sim")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Locara is simulating a location")
            .setContentText("$label. Not your real location.")
            .setContentIntent(open).setOngoing(true)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, android.R.drawable.ic_media_pause), "Stop", stop).build())
            .build()
    }

    override fun onDestroy() {
        h.removeCallbacks(tick)
        for (p in provs) try { lm.removeTestProvider(p) } catch (e: Exception) {}
        active = false
        listener?.invoke()
        super.onDestroy()
    }
}
