package com.oldsoul.aichat.ui.ondevice

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

const val WORK = "model-download"

fun startModelDownload(context: Context, wifiOnly: Boolean, replace: Boolean = true) {
    val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
        .setInputData(workDataOf("wifiOnly" to wifiOnly))
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
        .build()

    WorkManager.getInstance(context).enqueueUniqueWork(
        WORK,
        if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
        request
    )
}

sealed interface ModelState {
    data object NotDownloaded : ModelState
    data object Waiting : ModelState
    data class Downloading(val doneMb: Long, val totalMb: Long) : ModelState
    data object Checking : ModelState
    data object Ready : ModelState
    data class Failed(val reason: String) : ModelState
}

fun modelState(context: Context): Flow<ModelState> =
    WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(WORK).map { infos ->
        val info = infos.firstOrNull()
        val stage = info?.progress?.getString("stage")
        when {
            modelFile(context).exists() -> ModelState.Ready
            info == null -> ModelState.NotDownloaded
            info.state == WorkInfo.State.ENQUEUED || info.state == WorkInfo.State.BLOCKED || stage == "waiting_wifi" -> ModelState.Waiting
            info.state == WorkInfo.State.RUNNING ->
                if (stage == "checking") ModelState.Checking
                else ModelState.Downloading(
                    info.progress.getLong("done", 0) / 1_000_000,
                    MODEL.sizeBytes / 1_000_000
                )
            info.state == WorkInfo.State.FAILED ->
                ModelState.Failed(info.outputData.getString("error") ?: "Unknown error")
            else -> ModelState.NotDownloaded // cancelled
        }
    }
