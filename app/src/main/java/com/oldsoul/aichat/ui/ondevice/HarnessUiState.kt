package com.oldsoul.aichat.ui.ondevice

import java.io.File

data class DeviceModelOption(
    val file: File,
    val sizeMb: Long,
    val isChecked: Boolean = true
)

data class HarnessUiState(
    val deviceModels: List<DeviceModelOption> = emptyList(),
    val isCloudChecked: Boolean = true,
    val runsPerTask: Int = 5,
    val isRunning: Boolean = false,
    val currentStepText: String? = null,
    val reports: List<EngineReport> = emptyList(),
    val errorMessage: String? = null,
    val copiedMessage: String? = null
) {
    val selectedEngineCount: Int
        get() = deviceModels.count { it.isChecked } + if (isCloudChecked) 1 else 0
}
