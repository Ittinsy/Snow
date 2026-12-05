package com.snow.night

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context

class CleanupService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        Profiles.purge(applicationContext)
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean = false

    companion object {
        private const val JOB_ID = 1

        fun schedule(context: Context) {
            val job = JobInfo.Builder(JOB_ID, ComponentName(context, CleanupService::class.java))
                .setRequiresDeviceIdle(true)
                .build()
            context.getSystemService(JobScheduler::class.java).schedule(job)
        }
    }
}
