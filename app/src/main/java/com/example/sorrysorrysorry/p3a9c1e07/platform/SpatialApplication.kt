package com.example.sorrysorrysorry.p3a9c1e07.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.example.sorrysorrysorry.p3a9c1e07.game.Progress
import com.example.sorrysorrysorry.p3a9c1e07.game.Settings
import com.example.sorrysorrysorry.p3a9c1e07.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Settings.load(this)
        Progress.load(this)
        launch(::mainApp)
    }
}
