package com.gyanrout.p.skydive.service

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.gyanrout.p.skydive.data.PIslandState
import com.gyanrout.p.skydive.data.PPreferences
import com.gyanrout.p.skydive.island.OriginIslandController
import com.gyanrout.p.skydive.overlay.POverlayManager

class SkydiveQuickSettingsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        if (PPreferences.isArrowActive.value) {
            POverlayManager.hideOverlays()
            stopService(Intent(this, PAgentForegroundService::class.java))
        } else {
            val intent = Intent(this, PAgentForegroundService::class.java).apply {
                action = PAgentForegroundService.ACTION_SUMMON
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
            OriginIslandController.updateStatus(this, PIslandState.SUMMONING, "Py Skydive active")
        }
        syncTile()
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val active = PPreferences.isArrowActive.value
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Py Skydive"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) "Active" else "Tap to Summon"
        }
        tile.updateTile()
    }
}
