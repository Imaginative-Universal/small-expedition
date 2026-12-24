package com.jamesashley.expedition

import android.app.Application
import com.jamesashley.expedition.kit.fuiApp
import com.jamesashley.expedition.kit.platform.FuiLaunchActivity
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.launch

fun gameApp(scope: SpatialAppScope) = fuiApp(scope) { TheGame() }

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::gameApp)
    }
}

class Launch : FuiLaunchActivity()
