package com.example.gpsspeedlogger

import android.app.Application

class GpsSpeedLoggerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
        com.example.gpsspeedlogger.export.SessionExportManager.purgeExportCache(this)
    }
}