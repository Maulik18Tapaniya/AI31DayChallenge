package com.oldsoul.aichat.ui.ondevice

data class ModelFitItem(
    val model: LocalModel,
    val fit: Fit
)

data class CanPhoneRunAiUiState(
    val device: DeviceFacts? = null,
    val nanoStatus: NanoStatus? = null,
    val isCheckingNano: Boolean = true,
    val modelFits: List<ModelFitItem> = emptyList(),
    val biggestFittingModel: LocalModel? = null
)
