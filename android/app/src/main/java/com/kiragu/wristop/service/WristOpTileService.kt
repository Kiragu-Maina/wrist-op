package com.kiragu.wristop.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.kiragu.wristop.WristOpApp
import com.kiragu.wristop.model.WristMode

/**
 * Pixel Quick Settings Tile: 1-tap cycle between Normal -> Focus -> Sleep -> Normal
 * right from the notification shade without opening WristOp.
 */
class WristOpTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        val store = (application as WristOpApp).store
        val next = when (store.getConfig().mode) {
            WristMode.NORMAL -> WristMode.FOCUS
            WristMode.FOCUS -> WristMode.SLEEP
            WristMode.SLEEP -> WristMode.NORMAL
        }
        store.setMode(next)
        syncTile()
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val mode = (application as WristOpApp).store.getConfig().mode
        tile.label = "WristOp"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when (mode) {
                WristMode.NORMAL -> "Normal"
                WristMode.FOCUS -> "Focus"
                WristMode.SLEEP -> "Sleep"
            }
        }
        tile.state = when (mode) {
            WristMode.SLEEP -> Tile.STATE_INACTIVE
            WristMode.NORMAL, WristMode.FOCUS -> Tile.STATE_ACTIVE
        }
        tile.updateTile()
    }
}
