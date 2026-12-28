package app.elsewhere

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Quick Settings tile: shows the current mode and stops the simulation with one tap. */
class SimTile : TileService() {
    override fun onStartListening() = refresh()

    private fun refresh() {
        val t = qsTile ?: return
        val on = SimState.active
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = "Locara"
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = if (on) "Simulation Mode" else "Real Location"
        t.updateTile()
    }

    @Suppress("DEPRECATION")
    override fun onClick() {
        if (SimState.active) {
            stopService(Intent(this, MockLocationService::class.java))
        } else {
            val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE))
            else startActivityAndCollapse(i)
        }
    }
}
