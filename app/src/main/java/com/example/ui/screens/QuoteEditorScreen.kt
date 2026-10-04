package com.example.ui.screens

import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ItemType
import com.example.data.model.QuoteItemEntity
import com.example.data.model.QuoteStatus
import com.example.domain.QuoteCalculator
import com.example.ui.components.GloveFriendlyStepper
import com.example.ui.components.LiveDeterministicMathCard
import com.example.ui.components.MassiveActionButton
import com.example.ui.components.TierPackageCard
import com.example.ui.components.triggerHapticFeedback
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.IndustrialAmber
import com.example.ui.theme.IndustrialCardBorder
import com.example.ui.theme.IndustrialGreen
import com.example.ui.theme.IndustrialRed
import com.example.ui.theme.IndustrialSurface
import com.example.ui.theme.IndustrialSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.QuoteUiState
import com.example.ui.viewmodel.TierLevel

@Composable
fun QuoteEditorScreen(
    state: QuoteUiState,
    onBack: () -> Unit,
    onClientPreview: () -> Unit,
    onAdjustLaborHours: (Double) -> Unit,
    onAdjustLaborRate: (Double) -> Unit,
    onAdjustMarkup: (Double) -> Unit,
    onAdjustTax: (Double) -> Unit,
    onAdjustItemQty: (itemId: String, delta: Double) -> Unit,
    onDeleteItem: (itemId: String) -> Unit,
    onUpdateItem: (QuoteItemEntity) -> Unit = {},
    onAddNewItem: (ItemType, String, Double, String, Double) -> Unit,
    onUpdateClientDetails: (name: String, phone: String, address: String) -> Unit,
    onUpdateStatus: (QuoteStatus) -> Unit,
    onApplyTier: (TierLevel) -> Unit,
    onDeleteQuote: () -> Unit,
    onSaveQuote: () -> Unit = {},
    onDiscard: () -> Unit = {},
    onExportPdf: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val quote = state.activeQuote ?: return
    val breakdown = state.activeBreakdown ?: QuoteCalculator.calculate(quote, state.activeItems)
    val isQuoteSavedInDb = state.quotes.any { it.quote.id == quote.id }
    val isExportGenerating = state.pdfExportState is com.example.ui.viewmodel.PdfExportUiState.Generating
    val isExportEnabled = isQuoteSavedInDb && state.isCurrentQuotePersisted && !isExportGenerating

    var showAddItemDialog by remember { mutableStateOf(false) }
    var itemToEdit by remember { mutableStateOf<QuoteItemEntity?>(null) }
    var showEditClientDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showDiscardConfirmDialog by remember { mutableStateOf(false) }

    // Intercept Back button when draft is unpersisted to show Discard dialog
    BackHandler {
        if (!state.isCurrentQuotePersisted) {
            showDiscardConfirmDialog = true
        } else {
            onBack()
        }
    }

    // Identify items requiring confirmation
    val unconfirmedItems = state.activeItems.filter { it.requiresConfirmation }
    val isLaborRateUnresolved = state.isLaborRateUnresolved
    val hasUnresolvedValues = unconfirmedItems.isNotEmpty() || isLaborRateUnresolved

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top App Bar
        Surface(
            color = IndustrialSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = {
                            triggerHapticFeedback(context)
                            if (!state.isCurrentQuotePersisted) {
                                showDiscardConfirmDialog = true
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("editor_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Column {
                        Text(
                            text = quote.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${quote.tradeType} • ${quote.urgency}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = ElectricBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            triggerHapticFeedback(context)
                            showDeleteConfirmDialog = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Quote",
                            tint = IndustrialRed
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                triggerHapticFeedback(context)
                                onClientPreview()
                            }
                            .border(1.dp, ElectricBlue, RoundedCornerShape(10.dp)),
                        color = ElectricBlue.copy(alpha = 0.15f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Receipt,
                                contentDescription = null,
                                tint = ElectricBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Preview",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = ElectricBlue
                                )
                            )
                        }
                    }

                    // Share PDF Action (shown for saved quotes; disabled if unsaved edits; loading when generating)
                    if (isQuoteSavedInDb) {
                        Surface(
                            modifier = Modifier
                                .testTag("share_pdf_button")
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = isExportEnabled) {
                                    triggerHapticFeedback(context)
                                    onExportPdf()
                                }
                                .border(
                                    1.dp,
                                    if (isExportEnabled) IndustrialGreen else IndustrialGreen.copy(alpha = 0.3f),
                                    RoundedCornerShape(10.dp)
                                ),
                            color = if (isExportEnabled) IndustrialGreen.copy(alpha = 0.15f) else IndustrialGreen.copy(alpha = 0.05f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isExportGenerating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = IndustrialGreen
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Share quote as PDF",
                                        tint = if (isExportEnabled) IndustrialGreen else IndustrialGreen.copy(alpha = 0.4f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isExportGenerating) "Exporting..." else "Share PDF",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (isExportEnabled) IndustrialGreen else IndustrialGreen.copy(alpha = 0.4f)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Warning banner if any values require confirmation
        if (hasUnresolvedValues) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = IndustrialAmber.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, IndustrialAmber),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = IndustrialAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isLaborRateUnresolved && unconfirmedItems.isEmpty()) {
                            "Set hourly labor rate before saving."
                        } else if (isLaborRateUnresolved) {
                            "Resolve ${unconfirmedItems.size} item(s) and set hourly labor rate before saving."
                        } else {
                            "Resolve ${unconfirmedItems.size} item(s) requiring price/quantity confirmation before saving."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }

        // Global Error Banner if ViewModel emitted an error
        if (state.errorMessage != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = IndustrialRed.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, IndustrialRed),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Client Contact Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, IndustrialCardBorder, RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(ElectricBlue.copy(alpha = 0.15f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = ElectricBlue
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = quote.clientName.ifBlank { "Unassigned Client" },
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                )
                                Text(
                                    text = listOfNotNull(
                                        quote.clientPhone.ifBlank { null },
                                        quote.clientAddress.ifBlank { null }
                                    ).joinToString(" • ").ifBlank { "Tap edit to add contact details" },
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                triggerHapticFeedback(context)
                                showEditClientDialog = true
                            },
                            modifier = Modifier.testTag("edit_client_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Client Details",
                                tint = TextSecondary
                            )
                        }
                    }
                }
            }

            // Section 1: Materials & Line Items
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MATERIALS & PARTS (${state.activeItems.count { it.itemType == ItemType.MATERIAL.name }})",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Black,
                            color = TextSecondary,
                            letterSpacing = 0.5.sp
                        )
                    )

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                triggerHapticFeedback(context)
                                showAddItemDialog = true
                            }
                            .border(1.dp, ElectricBlue, RoundedCornerShape(8.dp)),
                        color = ElectricBlue.copy(alpha = 0.1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = ElectricBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Add Item",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = ElectricBlue,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }

            val materialItems = state.activeItems.filter { it.itemType == ItemType.MATERIAL.name }
            if (materialItems.isEmpty()) {
                item {
                    Text(
                        text = "No material items listed. Tap 'Add Item' to include supplies.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextMuted),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            } else {
                items(materialItems) { item ->
                    QuoteLineItemCard(
                        item = item,
                        onIncreaseQty = { onAdjustItemQty(item.id, 1.0) },
                        onDecreaseQty = { onAdjustItemQty(item.id, -1.0) },
                        onEdit = { itemToEdit = item },
                        onDelete = { onDeleteItem(item.id) }
                    )
                }
            }

            // Section 2: Custom Items & Equipment
            val otherItems = state.activeItems.filter { it.itemType != ItemType.MATERIAL.name && it.itemType != ItemType.LABOR.name }
            if (otherItems.isNotEmpty()) {
                item {
                    Text(
                        text = "CUSTOM ITEMS & EQUIPMENT (${otherItems.size})",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Black,
                            color = TextSecondary,
                            letterSpacing = 0.5.sp
                        )
                    )
                }

                items(otherItems) { item ->
                    QuoteLineItemCard(
                        item = item,
                        onIncreaseQty = { onAdjustItemQty(item.id, 1.0) },
                        onDecreaseQty = { onAdjustItemQty(item.id, -1.0) },
                        onEdit = { itemToEdit = item },
                        onDelete = { onDeleteItem(item.id) }
                    )
                }
            }

            // Section 3: Labor Calculation Stepper
            item {
                Text(
                    text = "LABOR & FIELD WORK",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Black,
                        color = TextSecondary,
                        letterSpacing = 0.5.sp
                    )
                )
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, IndustrialCardBorder, RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        GloveFriendlyStepper(
                            label = "Estimated Labor Hours",
                            valueText = "${quote.laborHours}",
                            unit = "hrs",
                            sublabel = "= ${QuoteCalculator.formatCurrency(breakdown.laborSubtotal)} labor direct cost",
                            onDecrease = { onAdjustLaborHours(-0.5) },
                            onIncrease = { onAdjustLaborHours(0.5) }
                        )

                        HorizontalDivider(color = IndustrialCardBorder)

                        GloveFriendlyStepper(
                            label = "Journeyman Hourly Rate",
                            valueText = "${QuoteCalculator.formatCurrency(quote.laborRate)}",
                            unit = "/hr",
                            sublabel = "Applied to site diagnosis, teardown, and installation",
                            onDecrease = { onAdjustLaborRate(-5.0) },
                            onIncrease = { onAdjustLaborRate(5.0) }
                        )
                    }
                }
            }

            // Section 4: Live Deterministic Calculation Card
            item {
                LiveDeterministicMathCard(
                    breakdown = breakdown,
                    laborHours = quote.laborHours,
                    laborRate = quote.laborRate
                )
            }

            // Section 5: Good / Better / Best Packaging Tiers
            item {
                TierPackageCard(
                    currentTier = state.selectedTier,
                    onSelectTier = onApplyTier
                )
            }

            // Primary Save Action: "Save Quote"
            item {
                Spacer(modifier = Modifier.height(8.dp))
                MassiveActionButton(
                    text = if (hasUnresolvedValues) "⚠️ CONFIRM REQUIRED VALUES TO SAVE" else "💾 SAVE QUOTE",
                    onClick = {
                        if (!hasUnresolvedValues) {
                            onSaveQuote()
                        }
                    },
                    height = 64.dp,
                    isSecondary = hasUnresolvedValues,
                    testTag = "save_quote_btn"
                )
            }

            // Secondary Client View Action
            item {
                MassiveActionButton(
                    text = "📄 REVIEW CLIENT-READY QUOTE",
                    onClick = onClientPreview,
                    height = 56.dp,
                    testTag = "review_client_quote_btn"
                )
            }
        }
    }

    // Add Item Dialog
    if (showAddItemDialog) {
        AddItemDialog(
            onDismiss = { showAddItemDialog = false },
            onConfirm = { type, name, qty, unit, cost ->
                onAddNewItem(type, name, qty, unit, cost)
                showAddItemDialog = false
            }
        )
    }

    // Edit Item Dialog
    if (itemToEdit != null) {
        EditItemDialog(
            item = itemToEdit!!,
            onDismiss = { itemToEdit = null },
            onConfirm = { updated ->
                onUpdateItem(updated)
                itemToEdit = null
            }
        )
    }

    // Edit Client Dialog
    if (showEditClientDialog) {
        EditClientDialog(
            currentName = quote.clientName,
            currentPhone = quote.clientPhone,
            currentAddress = quote.clientAddress,
            onDismiss = { showEditClientDialog = false },
            onConfirm = { name, phone, address ->
                onUpdateClientDetails(name, phone, address)
                showEditClientDialog = false
            }
        )
    }

    // Discard Confirmation Dialog (Requirement 1)
    if (showDiscardConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirmDialog = false },
            containerColor = IndustrialSurfaceElevated,
            title = {
                Text("Discard this estimate?", color = TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "You have unsaved changes. Exiting now will discard this estimate without creating a saved quote.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirmDialog = false
                        onDiscard()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndustrialRed),
                    modifier = Modifier.testTag("discard_confirm_btn")
                ) {
                    Text("Discard", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardConfirmDialog = false },
                    modifier = Modifier.testTag("discard_cancel_btn")
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    // Delete Confirm Dialog
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = IndustrialSurfaceElevated,
            title = {
                Text("Delete Quote?", color = TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Are you sure you want to delete this quote? This cannot be undone.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteQuote()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndustrialRed)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun QuoteLineItemCard(
    item: QuoteItemEntity,
    onIncreaseQty: () -> Unit,
    onDecreaseQty: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val total = QuoteCalculator.roundToCents(item.quantity * item.unitCost)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (item.requiresConfirmation) IndustrialAmber else IndustrialCardBorder,
                RoundedCornerShape(12.dp)
            ),
        colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            // Header with Uncertainty / AI Suggested / User Edited Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.requiresConfirmation) {
                    Box(
                        modifier = Modifier
                            .background(IndustrialAmber.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "⚠️ ${item.unconfirmedReason ?: "REQUIRES CONFIRMATION"}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = IndustrialAmber,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            )
                        )
                    }
                } else if (item.isUserEdited) {
                    Box(
                        modifier = Modifier
                            .background(IndustrialGreen.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "USER EDITED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = IndustrialGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            )
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .background(ElectricBlue.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "AI SUGGESTED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = ElectricBlue,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        )
                    }
                }

                Row {
                    IconButton(
                        onClick = {
                            triggerHapticFeedback(context)
                            onEdit()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Item",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            triggerHapticFeedback(context)
                            onDelete()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Item",
                            tint = IndustrialRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "${QuoteCalculator.formatCurrency(item.unitCost)} / ${item.unit} • ${item.itemType}",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)
                    )
                    Text(
                        text = "= ${QuoteCalculator.formatCurrency(total)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = ElectricBlue,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                // Stepper for quick quantity adjustments
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                triggerHapticFeedback(context)
                                onDecreaseQty()
                            }
                            .border(1.dp, IndustrialCardBorder, RoundedCornerShape(8.dp)),
                        color = IndustrialSurface
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("-", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 20.sp)
                        }
                    }

                    Text(
                        text = if (item.quantity % 1.0 == 0.0) "${item.quantity.toInt()}" else "${item.quantity}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )

                    Surface(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                triggerHapticFeedback(context)
                                onIncreaseQty()
                            }
                            .border(1.dp, ElectricBlue, RoundedCornerShape(8.dp)),
                        color = ElectricBlue
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("+", color = Color(0xFF001F29), fontWeight = FontWeight.Black, fontSize = 20.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditItemDialog(
    item: QuoteItemEntity,
    onDismiss: () -> Unit,
    onConfirm: (QuoteItemEntity) -> Unit
) {
    var name by remember { mutableStateOf(item.name) }
    var quantityText by remember { mutableStateOf(item.quantity.toString()) }
    var unitPriceText by remember { mutableStateOf(item.unitCost.toString()) }
    var unit by remember { mutableStateOf(item.unit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = IndustrialSurfaceElevated,
        title = {
            Text("Edit Item", color = TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Description") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = IndustrialCardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it },
                        label = { Text("Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = IndustrialCardBorder
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unit") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = IndustrialCardBorder
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = unitPriceText,
                    onValueChange = { unitPriceText = it },
                    label = { Text("Unit Price ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = IndustrialCardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = quantityText.toDoubleOrNull() ?: 1.0
                    val cost = unitPriceText.toDoubleOrNull() ?: 0.0
                    val updated = item.copy(
                        description = name.trim().ifBlank { item.name },
                        quantity = qty.coerceAtLeast(0.1),
                        unit_price = cost.coerceAtLeast(0.0),
                        unit = unit.trim().ifBlank { "ea" },
                        isUserEdited = true,
                        requiresConfirmation = false,
                        unconfirmedReason = null
                    )
                    onConfirm(updated)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
            ) {
                Text("Update", color = Color(0xFF001F29), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun AddItemDialog(
    onDismiss: () -> Unit,
    onConfirm: (ItemType, String, Double, String, Double) -> Unit
) {
    var selectedType by remember { mutableStateOf(ItemType.MATERIAL) }
    var name by remember { mutableStateOf("") }
    var quantityText by remember { mutableStateOf("1.0") }
    var unitPriceText by remember { mutableStateOf("25.0") }
    var unit by remember { mutableStateOf("ea") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = IndustrialSurfaceElevated,
        title = {
            Text("Add Line Item", color = TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Type selection chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(ItemType.MATERIAL, ItemType.LABOR, ItemType.CUSTOM, ItemType.EQUIPMENT).forEach { type ->
                        val isSelected = selectedType == type
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedType = type }
                                .border(
                                    1.dp,
                                    if (isSelected) ElectricBlue else IndustrialCardBorder,
                                    RoundedCornerShape(8.dp)
                                ),
                            color = if (isSelected) ElectricBlue else IndustrialSurface
                        ) {
                            Text(
                                text = type.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isSelected) Color(0xFF001F29) else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name / Description") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = IndustrialCardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it },
                        label = { Text("Quantity") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = IndustrialCardBorder
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unit (ea, ft, kit)") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = IndustrialCardBorder
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = unitPriceText,
                    onValueChange = { unitPriceText = it },
                    label = { Text("Unit Price ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = IndustrialCardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = quantityText.toDoubleOrNull() ?: 1.0
                    val cost = unitPriceText.toDoubleOrNull() ?: 0.0
                    if (name.isNotBlank()) {
                        onConfirm(selectedType, name.trim(), qty, unit.trim().ifBlank { "ea" }, cost)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
            ) {
                Text("Add", color = Color(0xFF001F29), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun EditClientDialog(
    currentName: String,
    currentPhone: String,
    currentAddress: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, phone: String, address: String) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var phone by remember { mutableStateOf(currentPhone) }
    var address by remember { mutableStateOf(currentAddress) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = IndustrialSurfaceElevated,
        title = {
            Text("Edit Client Details", color = TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Client Name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = IndustrialCardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = IndustrialCardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Job Site Address") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = IndustrialCardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, phone, address) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
            ) {
                Text("Save", color = Color(0xFF001F29), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
