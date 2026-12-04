package com.gridaveli.wordsearch

import android.app.Application
import android.util.Log
import com.google.android.gms.games.PlayGamesSdk
import com.gridaveli.wordsearch.games.GamesConfig

class GridaveliApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val config = GamesConfig(this)
        if (config.isConfigured) {
            PlayGamesSdk.initialize(this)
        } else {
            Log.i("Gridaveli", "Play Games not configured (missing: ${config.missing}); running offline only.")
        }
    }
}
