package com.oldsoul.aichat.ui.ondevice

data class ModelSetupUiState(
    val modelState: ModelState = ModelState.NotDownloaded,
    val wifiOnly: Boolean = true,
    val isEngineLoading: Boolean = false,
    val engineLoadError: String? = null
)
