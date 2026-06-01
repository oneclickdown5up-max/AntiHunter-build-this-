package com.deadman.security

import android.content.Context
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters

class DeadmanWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    override fun doWork(): Result {
        Log.i("DeadmanWorker", "Checking deadman timer...")
        DeadmanTimerManager.checkTimerAndWipeIfNeeded(applicationContext)
        return Result.success()
    }
}
