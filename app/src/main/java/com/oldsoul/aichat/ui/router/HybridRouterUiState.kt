package com.oldsoul.aichat.ui.router

import com.oldsoul.aichat.ui.ondevice.ModelState

data class HybridRouterUiState(
    val cloudPolicy: CloudPolicy = CloudPolicy.WIFI_ONLY,
    val modelState: ModelState = ModelState.NotDownloaded,
    val devicePrepared: Boolean = false,
    val isPreparingDevice: Boolean = false,
    val selectedKind: Kind = Kind.SHORT,
    val promptInput: String = "",
    val isPrivate: Boolean = false,
    val isSending: Boolean = false,
    val sourceLabel: String? = null,
    val replyText: String = "",
    val blockedReason: String? = null,
    val errorMessage: String? = null,
    val decisions: List<Decision> = emptyList()
)
