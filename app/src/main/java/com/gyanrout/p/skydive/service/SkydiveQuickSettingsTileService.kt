package com.gyanrout.p.skydive.service

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.gyanrout.p.skydive.data.PPreferences

class SkydiveQuickSettingsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        PPreferences.init(this)
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        PPreferences.init(this)
        if (PPreferences.isArrowActive.value) {
            val stop = Intent(this, PAgentForegroundService::class.java).apply {
                action = PAgentForegroundService.ACTION_STOP
            }
            runCatching { startService(stop) }
            stopService(Intent(this, PAgentForegroundService::class.java))
        } else {
            val intent = Intent(this, PAgentForegroundService::class.java).apply {
                action = PAgentForegroundService.ACTION_LISTEN
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
            else startService(intent)
        }
        syncTile()
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val active = PPreferences.isArrowActive.value
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Py"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) "Listening ready" else "Tap to talk"
        }
        tile.updateTile()
    }
}
