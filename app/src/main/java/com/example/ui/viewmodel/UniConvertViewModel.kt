package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.uniconvert.UniConversionOption
import com.example.data.uniconvert.UniConvertCatalog
import com.example.data.uniconvert.UniConvertEngine
import com.example.data.uniconvert.UniConvertRecentStore
import com.example.data.uniconvert.UniConvertedFile
import com.example.data.uniconvert.UniPickedFile
import com.example.security.SafeLog
import com.example.security.SecurityUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UniConvertUiState(
    val pickedFile: UniPickedFile? = null,
    val availableOptions: List<UniConversionOption> = emptyList(),
    val selectedOption: UniConversionOption? = null,
    val isInspecting: Boolean = false,
    val isConverting: Boolean = false,
    val progress: Float = 0f,
    val progressMessage: String = "",
    val latestResult: UniConvertedFile? = null,
    val recentFiles: List<UniConvertedFile> = emptyList(),
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val proUnlockedForSession: Boolean = false
)

class UniConvertViewModel(application: Application) : AndroidViewModel(application) {

    private val recentStore = UniConvertRecentStore(application)
    val engine = UniConvertEngine(application, recentStore)

    private val _uiState = MutableStateFlow(UniConvertUiState())
    val uiState: StateFlow<UniConvertUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = recentStore.loadRecentFiles()
            _uiState.update { it.copy(recentFiles = loaded) }
        }
    }

    fun pickFile(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isInspecting = true,
                    errorMessage = null,
                    infoMessage = null,
                    latestResult = null
                )
            }
            try {
                val inspected = engine.inspectPickedUri(uri)
                val options = UniConvertCatalog.optionsFor(inspected.detectedFormat)
                val defaultOption = options.firstOrNull { !it.isPro } ?: options.firstOrNull()
                _uiState.update {
                    it.copy(
                        isInspecting = false,
                        pickedFile = inspected,
                        availableOptions = options,
                        selectedOption = defaultOption,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SafeLog.w("UniConvertViewModel", "File inspection failed", e)
                _uiState.update {
                    it.copy(
                        isInspecting = false,
                        pickedFile = null,
                        availableOptions = emptyList(),
                        selectedOption = null,
                        errorMessage = SecurityUtils.toSafeUserMessage(e, "Could not read selected file.")
                    )
                }
            }
        }
    }

    fun selectTargetOption(option: UniConversionOption) {
        _uiState.update {
            it.copy(
                selectedOption = option,
                errorMessage = null
            )
        }
    }

    fun startConversion(
        isProUser: Boolean,
        onRequireProOrAdUnlock: () -> Unit
    ) {
        val state = _uiState.value
        val picked = state.pickedFile ?: return
        val option = state.selectedOption ?: return
        if (state.isConverting) return

        val isUnlocked = isProUser || !option.isPro || state.proUnlockedForSession
        if (!isUnlocked) {
            if (!engine.hasActiveInternet()) {
                _uiState.update {
                    it.copy(
                        errorMessage = "Connect to the internet to watch a short video for ${option.displayTitle}, or upgrade to Paperly Pro."
                    )
                }
                return
            }
            onRequireProOrAdUnlock()
            return
        }

        executeConversion(picked, option)
    }

    fun grantProSessionUnlockAndConvert() {
        val state = _uiState.value
        _uiState.update { it.copy(proUnlockedForSession = true, errorMessage = null) }
        val picked = state.pickedFile ?: return
        val option = state.selectedOption ?: return
        if (!state.isConverting) {
            executeConversion(picked, option)
        }
    }

    private fun executeConversion(picked: UniPickedFile, option: UniConversionOption) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isConverting = true,
                    progress = 0.05f,
                    progressMessage = "Starting on-device conversion...",
                    errorMessage = null
                )
            }
            try {
                val result = engine.convert(picked, option.target) { p, msg ->
                    _uiState.update { it.copy(progress = p, progressMessage = msg) }
                }
                val updatedRecents = withContext(Dispatchers.IO) {
                    recentStore.addConvertedFile(result)
                }
                _uiState.update {
                    it.copy(
                        isConverting = false,
                        progress = 1f,
                        progressMessage = "",
                        latestResult = result,
                        recentFiles = updatedRecents,
                        infoMessage = "Converted to ${result.displayName}"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SafeLog.w("UniConvertViewModel", "Conversion failed", e)
                _uiState.update {
                    it.copy(
                        isConverting = false,
                        progress = 0f,
                        progressMessage = "",
                        errorMessage = SecurityUtils.toSafeUserMessage(e, "Conversion failed.")
                    )
                }
            }
        }
    }

    fun saveFileToUri(filePath: String, destinationUri: Uri) {
        viewModelScope.launch {
            try {
                engine.saveFileToUri(filePath, destinationUri)
                _uiState.update { it.copy(infoMessage = "Saved to device storage.") }
            } catch (e: Exception) {
                SafeLog.w("UniConvertViewModel", "Save failed", e)
                _uiState.update {
                    it.copy(errorMessage = SecurityUtils.toSafeUserMessage(e, "Could not save file."))
                }
            }
        }
    }

    fun deleteRecentItem(id: String) {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) { recentStore.removeItem(id) }
            _uiState.update { state ->
                state.copy(
                    recentFiles = updated,
                    latestResult = if (state.latestResult?.id == id) null else state.latestResult
                )
            }
        }
    }

    fun clearAllRecents() {
        viewModelScope.launch {
            val cleared = withContext(Dispatchers.IO) { recentStore.clearAll() }
            _uiState.update {
                it.copy(
                    recentFiles = cleared,
                    latestResult = null,
                    infoMessage = "Cleared UniConvert saved files."
                )
            }
        }
    }

    fun consumeMessages() {
        _uiState.update { it.copy(infoMessage = null, errorMessage = null) }
    }
}
