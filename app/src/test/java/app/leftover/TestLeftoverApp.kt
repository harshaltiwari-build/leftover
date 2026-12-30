package app.leftover

import android.util.Log
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper

/**
 * The app as Robolectric runs it. Phones start WorkManager through androidx.startup, which Robolectric skips, so it's
 * started in test mode here before the app schedules its reminders. Set in robolectric.properties; never shipped.
 */
class TestLeftoverApp : LeftoverApp() {
    // Never the real service: nowhere at all, unless a test runs a server of its own.
    override val syncAddress get() = syncServer
    override fun onCreate() {
        WorkManagerTestInitHelper.initializeTestWorkManager(this, Configuration.Builder().setMinimumLoggingLevel(Log.WARN).setExecutor(SynchronousExecutor()).build())
        super.onCreate()
    }

    companion object { @Volatile var syncServer = "http://127.0.0.1:9" }
}
