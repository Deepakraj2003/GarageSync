package com.garagesync.app

import android.app.Application
import com.garagesync.app.work.ReminderWorker

class GarageSyncApplication : Application() {
    lateinit var appGraph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        appGraph = AppGraph(this)
        ReminderWorker.schedule(this)
    }
}
