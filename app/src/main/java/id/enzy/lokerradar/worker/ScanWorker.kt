package id.enzy.lokerradar.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import id.enzy.lokerradar.search.SearchCoordinator

class ScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = try {
        val result = SearchCoordinator(applicationContext).runSearch()
        if (result.newJobs > 0) NotificationHelper.showNewJobs(applicationContext, result.newJobs)
        Result.success()
    } catch (exception: IllegalStateException) {
        Result.failure()
    } catch (exception: Exception) {
        Result.retry()
    }
}
