package app.leftover.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.leftover.LeftoverApp
import java.util.concurrent.TimeUnit

/** Catches up while Leftover is closed. Scheduled only while sync is on, and only runs with a connection. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = if ((applicationContext as LeftoverApp).sync.run()) Result.success() else if (runAttemptCount < 3) Result.retry() else Result.failure()

    companion object {
        private const val REGULAR = "sync"; private const val SOON = "sync-soon"
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        fun keep(context: Context, on: Boolean) {
            val work = WorkManager.getInstance(context)
            if (on) work.enqueueUniquePeriodicWork(REGULAR, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.HOURS).setConstraints(online).build())
            else { work.cancelUniqueWork(REGULAR); work.cancelUniqueWork(SOON) }
        }
        fun whenOnline(context: Context) { WorkManager.getInstance(context).enqueueUniqueWork(SOON, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(online).build()) }
    }
}
