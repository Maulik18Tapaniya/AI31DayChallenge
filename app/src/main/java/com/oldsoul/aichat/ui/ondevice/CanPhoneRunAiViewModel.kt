package com.oldsoul.aichat.ui.ondevice

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CanPhoneRunAiViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(CanPhoneRunAiUiState())
    val uiState: StateFlow<CanPhoneRunAiUiState> = _uiState.asStateFlow()

    init {
        loadDeviceAndNano()
    }

    private fun loadDeviceAndNano() {
        val context = getApplication<Application>()
        viewModelScope.launch {
            val facts = withContext(Dispatchers.IO) {
                readDeviceFacts(context)
            }
            val fits = catalogue.map { model ->
                ModelFitItem(model = model, fit = fitOf(model, facts))
            }
            val biggestFit = fits
                .filter { it.fit == Fit.FITS }
                .maxByOrNull { it.model.fileGb }
                ?.model

            _uiState.update {
                it.copy(
                    device = facts,
                    modelFits = fits,
                    biggestFittingModel = biggestFit
                )
            }

            val status = withContext(Dispatchers.IO) {
                checkNano(context)
            }
            _uiState.update {
                it.copy(
                    nanoStatus = status,
                    isCheckingNano = false
                )
            }
        }
    }
}
