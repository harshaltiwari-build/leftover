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
    // Nor GitHub: nothing newer, unless a test says so.
    init {
        updateSource = object : app.leftover.update.UpdateSource {
            override suspend fun latest() = null
            override suspend fun download(info: app.leftover.update.ReleaseInfo, dir: java.io.File, onProgress: (Long, Long) -> Unit) = throw app.leftover.update.UpdateException("Not in tests")
        }
    }

    override fun onCreate() {
        WorkManagerTestInitHelper.initializeTestWorkManager(this, Configuration.Builder().setMinimumLoggingLevel(Log.WARN).setExecutor(SynchronousExecutor()).build())
        super.onCreate()
    }

    companion object { @Volatile var syncServer = "http://127.0.0.1:9" }
}
