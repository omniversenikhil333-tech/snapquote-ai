package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.example.data.model.TradeType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class IntakeStep(val title: String, val stepNumber: Int) {
    CUSTOMER_DETAILS("Customer Details", 1),
    CAPTURE_JOB("Capture Job Site", 2),
    DESCRIBE_WORK("Describe Work", 3)
}

data class JobCaptureInput(
    val customerName: String = "",
    val customerPhone: String = "",
    val customerAddress: String = "",
    val tradeType: TradeType = TradeType.PLUMBING,
    val mediaUri: Uri? = null,
    val mediaBitmap: Bitmap? = null,
    val workDescription: String = "",
    val selectedPresetTitle: String? = null,
    val selectedVoiceChips: Set<String> = emptySet(),
    val nameValidationError: String? = null
)

class IntakeViewModel : ViewModel() {

    private val _currentStep = MutableStateFlow(IntakeStep.CUSTOMER_DETAILS)
    val currentStep: StateFlow<IntakeStep> = _currentStep.asStateFlow()

    private val _captureInput = MutableStateFlow(JobCaptureInput())
    val captureInput: StateFlow<JobCaptureInput> = _captureInput.asStateFlow()

    fun updateCustomerDetails(name: String, phone: String, address: String) {
        _captureInput.update {
            it.copy(
                customerName = name,
                customerPhone = phone,
                customerAddress = address,
                nameValidationError = if (name.isNotBlank()) null else it.nameValidationError
            )
        }
    }

    fun setTrade(trade: TradeType) {
        _captureInput.update { it.copy(tradeType = trade) }
    }

    fun setMediaBitmap(bitmap: Bitmap?) {
        _captureInput.update { it.copy(mediaBitmap = bitmap, mediaUri = null) }
    }

    fun setMediaUri(uri: Uri?) {
        _captureInput.update { it.copy(mediaUri = uri, mediaBitmap = null) }
    }

    fun clearMedia() {
        _captureInput.update { it.copy(mediaBitmap = null, mediaUri = null) }
    }

    fun updateWorkDescription(description: String) {
        _captureInput.update { it.copy(workDescription = description) }
    }

    fun applyPreset(presetTitle: String, trade: TradeType, presetPrompt: String) {
        _captureInput.update {
            it.copy(
                tradeType = trade,
                workDescription = presetPrompt,
                selectedPresetTitle = presetTitle
            )
        }
    }

    fun toggleVoiceChip(chipText: String) {
        _captureInput.update { current ->
            val chips = current.selectedVoiceChips.toMutableSet()
            if (chips.contains(chipText)) {
                chips.remove(chipText)
            } else {
                chips.add(chipText)
            }
            // Append or sync with work description
            val baseDesc = current.workDescription
            val newDesc = if (chips.contains(chipText)) {
                if (baseDesc.isBlank()) chipText else "$baseDesc. $chipText"
            } else {
                baseDesc
            }
            current.copy(
                selectedVoiceChips = chips,
                workDescription = newDesc
            )
        }
    }

    /**
     * Validates and advances to the next step.
     * Enforces that customerName cannot be blank before proceeding to Step 2.
     * Returns true if transition succeeded, false if validation blocked progression.
     */
    fun goToNextStep(): Boolean {
        when (_currentStep.value) {
            IntakeStep.CUSTOMER_DETAILS -> {
                if (_captureInput.value.customerName.trim().isBlank()) {
                    _captureInput.update { it.copy(nameValidationError = "Customer Name is required to proceed.") }
                    return false
                }
                _captureInput.update { it.copy(nameValidationError = null) }
                _currentStep.value = IntakeStep.CAPTURE_JOB
                return true
            }
            IntakeStep.CAPTURE_JOB -> {
                _currentStep.value = IntakeStep.DESCRIBE_WORK
                return true
            }
            IntakeStep.DESCRIBE_WORK -> {
                return true
            }
        }
    }

    /**
     * Handles step regression. Returns false if already at Step 1, letting system BackHandler exit.
     */
    fun goToPreviousStep(): Boolean {
        return when (_currentStep.value) {
            IntakeStep.DESCRIBE_WORK -> {
                _currentStep.value = IntakeStep.CAPTURE_JOB
                true
            }
            IntakeStep.CAPTURE_JOB -> {
                _currentStep.value = IntakeStep.CUSTOMER_DETAILS
                true
            }
            IntakeStep.CUSTOMER_DETAILS -> {
                false
            }
        }
    }

    fun setStep(step: IntakeStep) {
        _currentStep.value = step
    }

    fun reset() {
        _currentStep.value = IntakeStep.CUSTOMER_DETAILS
        _captureInput.value = JobCaptureInput()
    }
}
