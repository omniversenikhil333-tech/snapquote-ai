package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiQuoteEngine
import com.example.data.local.AppDatabase
import com.example.data.model.ContractorProfileEntity
import com.example.data.model.ItemType
import com.example.data.model.QuoteEntity
import com.example.data.model.QuoteItemEntity
import com.example.data.model.QuoteStatus
import com.example.data.model.QuoteWithItems
import com.example.data.model.TradeType
import com.example.data.repository.QuoteRepository
import com.example.domain.QuoteBreakdown
import com.example.domain.QuoteCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.max

enum class ScreenTab {
    DASHBOARD,
    QUOTES,
    CATALOG,
    SETTINGS,
    NEW_QUOTE,
    QUOTE_EDITOR,
    CLIENT_PREVIEW
}

enum class TierLevel(val title: String, val multiplier: Double, val badge: String) {
    STANDARD("Standard Repair", 1.0, "Basic"),
    RECOMMENDED("Pro Upgrade", 1.25, "Most Popular"),
    PREMIUM("Turnkey Premium", 1.55, "Full Guarantee")
}

sealed class PdfExportUiState {
    object Idle : PdfExportUiState()
    object Generating : PdfExportUiState()
    data class ReadyToShare(val file: java.io.File, val quoteTitle: String) : PdfExportUiState()
    data class Error(val message: String) : PdfExportUiState()
}

data class QuoteUiState(
    val currentTab: ScreenTab = ScreenTab.DASHBOARD,
    val quotes: List<QuoteWithItems> = emptyList(),
    val contractorProfile: ContractorProfileEntity = ContractorProfileEntity(),
    val activeQuote: QuoteEntity? = null,
    val activeItems: List<QuoteItemEntity> = emptyList(),
    val activeBreakdown: QuoteBreakdown? = null,
    val selectedFilterTrade: TradeType? = null,
    val isGenerating: Boolean = false,
    val generationProgressText: String = "",
    val lastSource: String? = null,
    val selectedTier: TierLevel = TierLevel.STANDARD,
    val isCurrentQuotePersisted: Boolean = true,
    val errorMessage: String? = null,
    val isLaborRateUnresolved: Boolean = false,
    val pdfExportState: PdfExportUiState = PdfExportUiState.Idle
)

class QuoteViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: QuoteRepository = QuoteRepository(AppDatabase.getDatabase(application).quoteDao())
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(QuoteUiState())
    val uiState: StateFlow<QuoteUiState> = _uiState.asStateFlow()

    private var currentGenerationJob: kotlinx.coroutines.Job? = null
    private var currentGenerationId = 0L

    init {
        viewModelScope.launch {
            repository.seedInitialDataIfEmpty()
        }

        // Strictly reactive flow observation from Room
        viewModelScope.launch {
            repository.allQuotes.collect { quotes ->
                _uiState.update { current ->
                    val activeId = current.activeQuote?.id
                    val updatedActive = quotes.find { it.quote.id == activeId }
                    current.copy(
                        quotes = quotes,
                        activeQuote = if (current.isCurrentQuotePersisted) (updatedActive?.quote ?: current.activeQuote) else current.activeQuote,
                        activeItems = if (current.isCurrentQuotePersisted) (updatedActive?.items ?: current.activeItems) else current.activeItems,
                        activeBreakdown = if (updatedActive != null && current.isCurrentQuotePersisted) QuoteCalculator.calculate(updatedActive.quote, updatedActive.items) else current.activeBreakdown
                    )
                }
            }
        }

        viewModelScope.launch {
            repository.contractorProfile.collect { profile ->
                if (profile != null) {
                    _uiState.update { current ->
                        current.copy(contractorProfile = profile)
                    }
                }
            }
        }
    }

    fun navigateTo(tab: ScreenTab) {
        _uiState.update { it.copy(currentTab = tab, errorMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun setFilterTrade(trade: TradeType?) {
        _uiState.update { it.copy(selectedFilterTrade = trade) }
    }

    fun openQuote(quoteId: String) {
        viewModelScope.launch {
            val quoteWithItems = _uiState.value.quotes.find { it.quote.id == quoteId }
            if (quoteWithItems != null) {
                val breakdown = QuoteCalculator.calculate(quoteWithItems.quote, quoteWithItems.items)
                _uiState.update {
                    it.copy(
                        activeQuote = quoteWithItems.quote,
                        activeItems = quoteWithItems.items,
                        activeBreakdown = breakdown,
                        isCurrentQuotePersisted = true,
                        errorMessage = null,
                        currentTab = ScreenTab.QUOTE_EDITOR
                    )
                }
            }
        }
    }

    fun openClientPreview(quoteId: String) {
        openQuote(quoteId)
        _uiState.update { it.copy(currentTab = ScreenTab.CLIENT_PREVIEW) }
    }

    fun startNewQuoteIntake() {
        _uiState.update {
            it.copy(
                activeQuote = null,
                activeItems = emptyList(),
                activeBreakdown = null,
                errorMessage = null,
                currentTab = ScreenTab.NEW_QUOTE
            )
        }
    }

    /**
     * Phase 3, 4 & 5: Generates an estimate from the structured JobCaptureInput object.
     * CRITICAL: Does NOT prematurely persist to Room database. The estimate remains temporary
     * until the user explicitly saves from the QuoteEditor.
     * Hardened against cancellation, duplicate submissions, and stale responses.
     */
    fun generateEstimateFromIntake(intake: JobCaptureInput) {
        currentGenerationJob?.cancel()
        val generationId = ++currentGenerationId

        currentGenerationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    generationProgressText = "AI is analyzing job site...",
                    errorMessage = null
                )
            }

            try {
                val profile = _uiState.value.contractorProfile
                val result = GeminiQuoteEngine.generateStructuredQuote(
                    prompt = intake.workDescription,
                    selectedTrade = intake.tradeType,
                    jobPhoto = intake.mediaBitmap,
                    contractorLaborRate = if (profile.defaultLaborRate > 0) profile.defaultLaborRate else intake.tradeType.defaultHourlyRate,
                    contractorMarkup = profile.defaultMarkupPercent,
                    contractorTax = profile.defaultTaxPercent
                )

                // Stale response or superseded request check
                if (generationId != currentGenerationId || !isActive) {
                    return@launch
                }

                val targetId = UUID.randomUUID().toString()
                val preparedQuote = result.quote.copy(
                    id = targetId,
                    customer_name = intake.customerName.trim(),
                    customer_phone = intake.customerPhone.trim(),
                    customer_address = intake.customerAddress.trim(),
                    tradeType = intake.tradeType.name
                )
                val preparedItems = result.items.map {
                    it.copy(id = UUID.randomUUID().toString(), quote_id = targetId)
                }

                val breakdown = QuoteCalculator.calculate(preparedQuote, preparedItems)

                // Hand off to QuoteEditor as temporary draft WITHOUT committing to Room yet
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        generationProgressText = "",
                        activeQuote = preparedQuote,
                        activeItems = preparedItems,
                        activeBreakdown = breakdown,
                        lastSource = result.source,
                        isCurrentQuotePersisted = false,
                        isLaborRateUnresolved = result.isLaborRateUnresolved,
                        currentTab = ScreenTab.QUOTE_EDITOR
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                // Must NOT trigger fallback or navigate when cancelled by user or lifecycle
                throw e
            } catch (e: Exception) {
                if (generationId == currentGenerationId) {
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            generationProgressText = "",
                            errorMessage = "Unable to generate an estimate. Please review the job details and try again."
                        )
                    }
                }
            } finally {
                if (generationId == currentGenerationId && currentGenerationJob?.isActive != true) {
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            generationProgressText = ""
                        )
                    }
                }
            }
        }
    }

    /**
     * Cancels any in-flight AI estimate generation without side effects.
     */
    fun cancelEstimateGeneration() {
        currentGenerationJob?.cancel()
        currentGenerationJob = null
        _uiState.update {
            it.copy(
                isGenerating = false,
                generationProgressText = ""
            )
        }
    }

    /**
     * Phase 4: Atomic, validated save operation.
     * CRITICAL: Rejects saving if any required financial values are unconfirmed or negative.
     */
    fun saveCurrentQuote(navigateOnSuccess: Boolean = true): Boolean {
        val quote = _uiState.value.activeQuote ?: return false
        val items = _uiState.value.activeItems

        // Financial Safety Validation: Block saving if any item requires confirmation
        val unconfirmedItems = items.filter { it.requiresConfirmation }
        if (unconfirmedItems.isNotEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "Cannot save quote: ${unconfirmedItems.size} line item(s) require price or quantity confirmation.")
            }
            return false
        }

        // Labor Rate Validation: Block saving if labor rate is unresolved
        if (_uiState.value.isLaborRateUnresolved) {
            _uiState.update {
                it.copy(errorMessage = "Cannot save quote: Hourly labor rate requires confirmation.")
            }
            return false
        }

        // Validate all prices and quantities are non-negative
        val invalidItems = items.filter { it.quantity <= 0.0 || it.unit_price < 0.0 }
        if (invalidItems.isNotEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "Cannot save quote: Line items must have positive quantity and non-negative price.")
            }
            return false
        }

        viewModelScope.launch {
            // Recalculate authoritative total and persist atomically via Room transaction
            repository.saveQuote(quote, items)
            _uiState.update {
                it.copy(
                    isCurrentQuotePersisted = true,
                    errorMessage = null,
                    currentTab = if (navigateOnSuccess) ScreenTab.DASHBOARD else it.currentTab
                )
            }
        }
        return true
    }

    /**
     * Discards the temporary unsaved estimate without writing anything to Room.
     */
    fun discardCurrentQuote() {
        _uiState.update {
            it.copy(
                activeQuote = null,
                activeItems = emptyList(),
                activeBreakdown = null,
                isCurrentQuotePersisted = true,
                errorMessage = null,
                isLaborRateUnresolved = false,
                currentTab = ScreenTab.DASHBOARD
            )
        }
    }

    fun adjustLaborHours(delta: Double) {
        val currentQuote = _uiState.value.activeQuote ?: return
        val current = if (currentQuote.labor_hours.isNaN()) 0.0 else currentQuote.labor_hours
        val newHours = max(0.0, QuoteCalculator.roundToCents(current + delta))
        val updated = currentQuote.copy(labor_hours = newHours)
        updateActiveQuote(updated)
    }

    fun adjustLaborRate(delta: Double) {
        val currentQuote = _uiState.value.activeQuote ?: return
        val current = if (currentQuote.labor_rate.isNaN()) 0.0 else currentQuote.labor_rate
        val newRate = max(0.0, QuoteCalculator.roundToCents(current + delta))
        val updated = currentQuote.copy(labor_rate = newRate)
        updateActiveQuote(updated)
        _uiState.update { it.copy(isLaborRateUnresolved = false) }
    }

    fun flagLaborRateUnresolved(unresolved: Boolean) {
        _uiState.update { it.copy(isLaborRateUnresolved = unresolved) }
    }

    fun adjustMarkup(delta: Double) {
        val currentQuote = _uiState.value.activeQuote ?: return
        val current = if (currentQuote.markup.isNaN()) 0.0 else currentQuote.markup
        val newMarkup = max(0.0, QuoteCalculator.roundToCents(current + delta))
        val updated = currentQuote.copy(markup = newMarkup)
        updateActiveQuote(updated)
    }

    fun adjustTax(delta: Double) {
        val currentQuote = _uiState.value.activeQuote ?: return
        val current = if (currentQuote.tax_rate.isNaN()) 0.0 else currentQuote.tax_rate
        val newTax = max(0.0, QuoteCalculator.roundToCents(current + delta))
        val updated = currentQuote.copy(tax_rate = newTax)
        updateActiveQuote(updated)
    }

    fun updateClientDetails(name: String, phone: String, address: String) {
        val currentQuote = _uiState.value.activeQuote ?: return
        val updated = currentQuote.copy(
            customer_name = name,
            customer_phone = phone,
            customer_address = address
        )
        updateActiveQuote(updated)
    }

    fun updateScopeAndNotes(scope: String, notes: String) {
        val currentQuote = _uiState.value.activeQuote ?: return
        val updated = currentQuote.copy(
            scopeOfWork = scope,
            clientNotes = notes
        )
        updateActiveQuote(updated)
    }

    fun updateQuoteStatus(status: QuoteStatus) {
        val currentQuote = _uiState.value.activeQuote ?: return
        val updated = currentQuote.copy(status = status.name)
        updateActiveQuote(updated)
        if (_uiState.value.isCurrentQuotePersisted) {
            viewModelScope.launch {
                repository.updateQuoteStatus(currentQuote.id, status)
            }
        }
    }

    fun adjustItemQuantity(itemId: String, delta: Double) {
        val items = _uiState.value.activeItems.toMutableList()
        val index = items.indexOfFirst { it.id == itemId }
        if (index != -1) {
            val item = items[index]
            val currentQty = if (item.quantity.isNaN() || item.quantity <= 0.0) 1.0 else item.quantity
            val newQty = max(0.25, QuoteCalculator.roundToCents(currentQty + delta))
            val updatedItem = item.copy(
                quantity = newQty,
                isUserEdited = true,
                requiresConfirmation = false,
                unconfirmedReason = null
            )
            items[index] = updatedItem
            updateActiveItems(items)
        }
    }

    fun updateItem(updatedItem: QuoteItemEntity) {
        val items = _uiState.value.activeItems.toMutableList()
        val index = items.indexOfFirst { it.id == updatedItem.id }
        if (index != -1) {
            val isResolved = updatedItem.unit_price > 0.0 && updatedItem.quantity > 0.0 && !updatedItem.requiresConfirmation
            val confirmedItem = updatedItem.copy(
                isUserEdited = true,
                requiresConfirmation = updatedItem.requiresConfirmation,
                unconfirmedReason = updatedItem.unconfirmedReason
            )
            items[index] = confirmedItem
            updateActiveItems(items)
        }
    }

    fun addNewItem(type: ItemType, name: String, quantity: Double, unit: String, unitCost: Double) {
        val quoteId = _uiState.value.activeQuote?.id ?: return
        val newItem = QuoteItemEntity(
            quote_id = quoteId,
            type = type.name,
            description = name,
            quantity = quantity.coerceAtLeast(0.1),
            unit = unit,
            unit_price = unitCost.coerceAtLeast(0.0),
            isUserEdited = true,
            requiresConfirmation = false,
            unconfirmedReason = null
        )
        val items = _uiState.value.activeItems + newItem
        updateActiveItems(items)
    }

    fun removeItem(itemId: String) {
        val items = _uiState.value.activeItems.filterNot { it.id == itemId }
        updateActiveItems(items)
    }

    fun applyPackageTier(tier: TierLevel) {
        val quote = _uiState.value.activeQuote ?: return

        val adjustedQuote = when (tier) {
            TierLevel.STANDARD -> quote.copy(
                markup = _uiState.value.contractorProfile.defaultMarkupPercent,
                clientNotes = "Standard professional repair. 30-day labor warranty."
            )
            TierLevel.RECOMMENDED -> quote.copy(
                markup = _uiState.value.contractorProfile.defaultMarkupPercent + 10.0,
                clientNotes = "Pro Package: Includes premium heavy-duty commercial grade components and 1-Year Extended Warranty."
            )
            TierLevel.PREMIUM -> quote.copy(
                markup = _uiState.value.contractorProfile.defaultMarkupPercent + 25.0,
                clientNotes = "Turnkey Premium: Whole-system multi-point safety inspection, priority 24/7 service, and 3-Year Zero-Leak/Zero-Fault Guarantee."
            )
        }

        _uiState.update { it.copy(selectedTier = tier) }
        updateActiveQuote(adjustedQuote)
    }

    fun deleteCurrentQuote() {
        val quoteId = _uiState.value.activeQuote?.id ?: return
        viewModelScope.launch {
            if (_uiState.value.isCurrentQuotePersisted) {
                repository.deleteQuote(quoteId)
            }
            _uiState.update {
                it.copy(
                    activeQuote = null,
                    activeItems = emptyList(),
                    activeBreakdown = null,
                    isCurrentQuotePersisted = true,
                    currentTab = ScreenTab.QUOTES
                )
            }
        }
    }

    fun saveContractorProfile(profile: ContractorProfileEntity) {
        viewModelScope.launch {
            repository.saveContractorProfile(profile)
            _uiState.update { it.copy(contractorProfile = profile) }
        }
    }

    private fun updateActiveQuote(quote: QuoteEntity) {
        val items = _uiState.value.activeItems
        val breakdown = QuoteCalculator.calculate(quote, items)
        _uiState.update {
            it.copy(
                activeQuote = quote,
                activeBreakdown = breakdown
            )
        }
        if (_uiState.value.isCurrentQuotePersisted) {
            viewModelScope.launch {
                repository.saveQuote(quote, items)
            }
        }
    }

    private fun updateActiveItems(items: List<QuoteItemEntity>) {
        val quote = _uiState.value.activeQuote ?: return
        val breakdown = QuoteCalculator.calculate(quote, items)
        _uiState.update {
            it.copy(
                activeItems = items,
                activeBreakdown = breakdown
            )
        }
        if (_uiState.value.isCurrentQuotePersisted) {
            viewModelScope.launch {
                repository.saveQuote(quote, items)
            }
        }
    }

    fun exportCurrentQuotePdf(context: android.content.Context) {
        if (_uiState.value.pdfExportState is PdfExportUiState.Generating) return // Prevent duplicate taps

        val activeQuote = _uiState.value.activeQuote
        if (activeQuote == null || !_uiState.value.isCurrentQuotePersisted) {
            _uiState.update { it.copy(pdfExportState = PdfExportUiState.Error(com.example.pdf.PdfExportError.NotSaved.getUserMessage())) }
            return
        }

        val quoteId = activeQuote.id
        val quoteTitle = activeQuote.title

        _uiState.update { it.copy(pdfExportState = PdfExportUiState.Generating) }

        viewModelScope.launch {
            try {
                when (val result = com.example.pdf.QuotePdfExporter.export(context, quoteId)) {
                    is com.example.pdf.PdfExportResult.Success -> {
                        _uiState.update {
                            it.copy(pdfExportState = PdfExportUiState.ReadyToShare(result.file, quoteTitle))
                        }
                    }
                    is com.example.pdf.PdfExportResult.Failure -> {
                        _uiState.update {
                            it.copy(pdfExportState = PdfExportUiState.Error(result.reason.getUserMessage()))
                        }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                _uiState.update { it.copy(pdfExportState = PdfExportUiState.Idle) }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(pdfExportState = PdfExportUiState.Error(com.example.pdf.PdfExportError.WriteFailed.getUserMessage()))
                }
            }
        }
    }

    fun consumePdfShareEvent() {
        _uiState.update { it.copy(pdfExportState = PdfExportUiState.Idle) }
    }

    fun dismissPdfExportError() {
        _uiState.update { it.copy(pdfExportState = PdfExportUiState.Idle) }
    }
}
