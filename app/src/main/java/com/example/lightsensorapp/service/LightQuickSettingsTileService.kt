package com.example.lightsensorapp.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi

@RequiresApi(Build.VERSION_CODES.N)
class LightQuickSettingsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val isRunning = LightRecordingService.isRunning.value
        if (isRunning) {
            LightRecordingService.stop(this)
        } else {
            LightRecordingService.start(this)
        }
        // Small pause to allow service state update
        updateTileState()
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val isRunning = LightRecordingService.isRunning.value
        tile.state = if (isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Light Logger"
        tile.updateTile()
    }
}
