package com.oldsoul.aichat.ui.ondevice

import java.io.File

data class ModelFileItem(
    val file: File,
    val sizeMb: Long,
    val isChecked: Boolean = true
)

data class ModelBenchUiState(
    val modelFiles: List<ModelFileItem> = emptyList(),
    val isRunning: Boolean = false,
    val currentProgressText: String? = null,
    val results: List<Bench> = emptyList(),
    val comparisonSummary: String? = null,
    val copiedMessage: String? = null,
    val packageName: String = ""
) {
    val checkedCount: Int
        get() = modelFiles.count { it.isChecked }
}
