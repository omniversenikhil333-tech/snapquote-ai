package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.QuoteStatus
import com.example.domain.QuoteCalculator
import com.example.ui.components.MassiveActionButton
import com.example.ui.components.triggerHapticFeedback
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.IndustrialAmber
import com.example.ui.theme.IndustrialCardBorder
import com.example.ui.theme.IndustrialGreen
import com.example.ui.theme.IndustrialSurface
import com.example.ui.theme.IndustrialSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.QuoteUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ClientViewQuoteScreen(
    state: QuoteUiState,
    onBack: () -> Unit,
    onAcceptQuote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val quote = state.activeQuote ?: return
    val profile = state.contractorProfile
    val breakdown = state.activeBreakdown ?: QuoteCalculator.calculate(quote, state.activeItems)

    val dateFormat = SimpleDateFormat("MMMM d, yyyy", Locale.US)
    val quoteDate = dateFormat.format(Date(quote.updatedAt))

    var clientSigned by remember { mutableStateOf(quote.status == QuoteStatus.ACCEPTED.name) }

    fun shareQuoteViaIntent() {
        val shareText = buildString {
            appendLine("📋 OFFICIAL QUOTE: ${quote.title}")
            appendLine("From: ${profile.businessName} (${profile.phone})")
            appendLine("License: ${profile.licenseNumber}")
            appendLine("--------------------------------")
            if (quote.clientName.isNotBlank()) appendLine("Client: ${quote.clientName}")
            if (quote.clientAddress.isNotBlank()) appendLine("Site: ${quote.clientAddress}")
            appendLine("Date: $quoteDate")
            appendLine("--------------------------------")
            appendLine("SCOPE OF WORK:")
            appendLine(quote.scopeOfWork)
            appendLine("--------------------------------")
            appendLine("FINANCIAL BREAKDOWN:")
            appendLine("• Materials: ${breakdown.formattedMaterials}")
            appendLine("• Labor (${quote.laborHours}h): ${breakdown.formattedLabor}")
            if (breakdown.equipmentSubtotal > 0) appendLine("• Equipment: ${breakdown.formattedEquipment}")
            appendLine("• Tax: ${breakdown.formattedTax}")
            appendLine("TOTAL INVESTMENT: ${breakdown.formattedGrandTotal}")
            appendLine("--------------------------------")
            appendLine("Terms: ${profile.paymentTerms}")
        }

        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, shareText)
            type = "text/plain"
        }
        val shareIntent = Intent.createChooser(sendIntent, "Send Quote to Client")
        context.startActivity(shareIntent)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Action Bar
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            triggerHapticFeedback(context)
                            onBack()
                        },
                        modifier = Modifier.testTag("preview_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "CLIENT PROPOSAL",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            color = ElectricBlue
                        )
                    )
                }

                IconButton(
                    onClick = {
                        triggerHapticFeedback(context)
                        shareQuoteViaIntent()
                    },
                    modifier = Modifier.testTag("share_quote_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share Quote",
                        tint = ElectricBlue
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Document Header Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, IndustrialCardBorder, RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        // Company Info
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.businessName.uppercase(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.sp,
                                        color = ElectricBlue
                                    )
                                )
                                Text(
                                    text = profile.ownerName,
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                )
                                Text(
                                    text = profile.phone,
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                )
                                Text(
                                    text = profile.licenseNumber,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = IndustrialAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }

                            // Quote Number & Date
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "ESTIMATE #SQ-${quote.id.take(8).uppercase()}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Black,
                                        color = TextPrimary
                                    )
                                )
                                Text(
                                    text = quoteDate,
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 16.dp),
                            color = IndustrialCardBorder
                        )

                        // Client Info
                        Text(
                            text = "PREPARED FOR:",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextMuted
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = quote.clientName.ifBlank { "Property Owner / Client" },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                        if (quote.clientAddress.isNotBlank()) {
                            Text(
                                text = quote.clientAddress,
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                        }
                        if (quote.clientPhone.isNotBlank()) {
                            Text(
                                text = quote.clientPhone,
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                        }
                    }
                }
            }

            // Scope of Work Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, IndustrialCardBorder, RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "SPECIFIED SCOPE OF WORK",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                color = ElectricBlue
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = quote.scopeOfWork.ifBlank { "Complete trade diagnosis and on-site restoration to municipal code." },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = TextPrimary,
                                lineHeight = 22.sp
                            )
                        )
                    }
                }
            }

            // Itemized Materials & Services Table
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, IndustrialCardBorder, RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "ITEMIZED BREAKDOWN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                color = ElectricBlue
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Materials items
                        state.activeItems.forEach { item ->
                            val itemTotal = QuoteCalculator.roundToCents(item.quantity * item.unitCost)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${item.name} (${item.quantity} ${item.unit})",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = QuoteCalculator.formatCurrency(itemTotal),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                )
                            }
                        }

                        // Labor row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Certified Journeyman Labor (${quote.laborHours} hrs)",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = breakdown.formattedLabor,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = IndustrialCardBorder
                        )

                        // Financial totals
                        SummaryLine(label = "Materials Subtotal", amount = breakdown.formattedMaterials)
                        SummaryLine(label = "Direct Labor Subtotal", amount = breakdown.formattedLabor)
                        if (breakdown.equipmentSubtotal > 0) {
                            SummaryLine(label = "Equipment & Tooling", amount = breakdown.formattedEquipment)
                        }
                        SummaryLine(label = "Markup & Overhead (${breakdown.markupPercent}%)", amount = breakdown.formattedMarkup)
                        SummaryLine(label = "Sales Tax (${breakdown.taxPercent}%)", amount = breakdown.formattedTax)

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = ElectricBlue
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TOTAL INVESTMENT",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    color = TextPrimary,
                                    letterSpacing = 0.5.sp
                                )
                            )
                            Text(
                                text = breakdown.formattedGrandTotal,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    color = ElectricBlue
                                )
                            )
                        }
                    }
                }
            }

            // Guarantee & Terms
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, IndustrialCardBorder, RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "TERMS & WARRANTY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                color = IndustrialAmber,
                                letterSpacing = 1.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = profile.paymentTerms,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextSecondary,
                                lineHeight = 18.sp
                            )
                        )
                        if (quote.clientNotes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Note: ${quote.clientNotes}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = ElectricBlue,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                }
            }

            // Customer Acceptance Section
            item {
                if (clientSigned) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(2.dp, IndustrialGreen, RoundedCornerShape(16.dp)),
                        colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = IndustrialGreen,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "QUOTE ACCEPTED & WON",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Black,
                                        color = IndustrialGreen
                                    )
                                )
                                Text(
                                    text = "Ready for job scheduling & materials procurement.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                )
                            }
                        }
                    }
                } else {
                    MassiveActionButton(
                        text = "✍️ ACCEPT & AUTHORIZE QUOTE",
                        onClick = {
                            clientSigned = true
                            onAcceptQuote()
                        },
                        height = 64.dp,
                        testTag = "accept_quote_btn"
                    )
                }
            }

            // Share via SMS / Messaging
            item {
                MassiveActionButton(
                    text = "📤 SEND QUOTE TO CLIENT (SMS / SHARE)",
                    onClick = { shareQuoteViaIntent() },
                    isSecondary = true,
                    height = 58.dp,
                    testTag = "send_quote_sms_btn"
                )
            }
        }
    }
}

@Composable
private fun SummaryLine(label: String, amount: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)
        )
        Text(
            text = amount,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary
            )
        )
    }
}
