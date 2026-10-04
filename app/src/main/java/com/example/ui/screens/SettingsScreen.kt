package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.BuildConfig
import com.example.data.model.ContractorProfileEntity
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

@Composable
fun SettingsScreen(
    state: QuoteUiState,
    onBack: () -> Unit,
    onSaveProfile: (ContractorProfileEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentProfile = state.contractorProfile

    var businessName by remember { mutableStateOf(currentProfile.businessName) }
    var ownerName by remember { mutableStateOf(currentProfile.ownerName) }
    var phone by remember { mutableStateOf(currentProfile.phone) }
    var email by remember { mutableStateOf(currentProfile.email) }
    var licenseNumber by remember { mutableStateOf(currentProfile.licenseNumber) }
    var laborRateText by remember { mutableStateOf("${currentProfile.defaultLaborRate.toInt()}") }
    var markupText by remember { mutableStateOf("${currentProfile.defaultMarkupPercent.toInt()}") }
    var taxText by remember { mutableStateOf("${currentProfile.defaultTaxPercent}") }
    var paymentTerms by remember { mutableStateOf(currentProfile.paymentTerms) }
    var savedSuccess by remember { mutableStateOf(false) }

    val hasGeminiKey = BuildConfig.GEMINI_API_KEY.isNotBlank() && !BuildConfig.GEMINI_API_KEY.contains("MY_GEMINI_API_KEY")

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
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        triggerHapticFeedback(context)
                        onBack()
                    },
                    modifier = Modifier.testTag("settings_back_btn")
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
                        text = "CONTRACTOR PROFILE",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            color = ElectricBlue
                        )
                    )
                    Text(
                        text = "Branding & Default Pricing Settings",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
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
            // Engine Status Card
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
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (hasGeminiKey) IndustrialGreen else IndustrialAmber)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasGeminiKey) "GEMINI 3.5 FLASH ACTIVE" else "ON-DEVICE INTELLIGENCE ACTIVE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.sp,
                                    color = if (hasGeminiKey) IndustrialGreen else IndustrialAmber
                                )
                            )
                            Text(
                                text = if (hasGeminiKey)
                                    "Connected via Gemini 3.5 Flash multimodal vision & JSON schema."
                                else
                                    "Offline-ready intelligent trade estimator running. Add key in AI Studio Secrets for live cloud model.",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                        }
                    }
                }
            }

            // Company Info Section
            item {
                Text(
                    text = "COMPANY BRANDING & CREDENTIALS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        color = TextSecondary
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = businessName,
                        onValueChange = {
                            businessName = it
                            savedSuccess = false
                        },
                        label = { Text("Business / Trade Name") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = IndustrialCardBorder
                        )
                    )

                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = {
                            ownerName = it
                            savedSuccess = false
                        },
                        label = { Text("Owner / Master Tradesperson Name") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = IndustrialCardBorder
                        )
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = {
                                phone = it
                                savedSuccess = false
                            },
                            label = { Text("Phone Number") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedBorderColor = ElectricBlue,
                                unfocusedBorderColor = IndustrialCardBorder
                            )
                        )

                        OutlinedTextField(
                            value = licenseNumber,
                            onValueChange = {
                                licenseNumber = it
                                savedSuccess = false
                            },
                            label = { Text("License / Reg #") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedBorderColor = ElectricBlue,
                                unfocusedBorderColor = IndustrialCardBorder
                            )
                        )
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            savedSuccess = false
                        },
                        label = { Text("Business Email") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = IndustrialCardBorder
                        )
                    )
                }
            }

            // Default Pricing Parameters
            item {
                Text(
                    text = "DETERMINISTIC DEFAULT RATES",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        color = TextSecondary
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = laborRateText,
                        onValueChange = {
                            laborRateText = it
                            savedSuccess = false
                        },
                        label = { Text("Labor ($/hr)") },
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = IndustrialCardBorder
                        )
                    )

                    OutlinedTextField(
                        value = markupText,
                        onValueChange = {
                            markupText = it
                            savedSuccess = false
                        },
                        label = { Text("Markup (%)") },
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = IndustrialCardBorder
                        )
                    )

                    OutlinedTextField(
                        value = taxText,
                        onValueChange = {
                            taxText = it
                            savedSuccess = false
                        },
                        label = { Text("Sales Tax (%)") },
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = IndustrialCardBorder
                        )
                    )
                }
            }

            // Default Payment Terms & Warranty
            item {
                Text(
                    text = "DEFAULT TERMS & GUARANTEE CLAUSE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        color = TextSecondary
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = paymentTerms,
                    onValueChange = {
                        paymentTerms = it
                        savedSuccess = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = IndustrialCardBorder
                    )
                )
            }

            // Save Action Button
            item {
                Spacer(modifier = Modifier.height(6.dp))

                MassiveActionButton(
                    text = if (savedSuccess) "✓ PROFILE SAVED!" else "SAVE CONTRACTOR SETTINGS",
                    onClick = {
                        val rate = laborRateText.toDoubleOrNull() ?: currentProfile.defaultLaborRate
                        val markup = markupText.toDoubleOrNull() ?: currentProfile.defaultMarkupPercent
                        val tax = taxText.toDoubleOrNull() ?: currentProfile.defaultTaxPercent

                        val updated = currentProfile.copy(
                            businessName = businessName,
                            ownerName = ownerName,
                            phone = phone,
                            email = email,
                            licenseNumber = licenseNumber,
                            defaultLaborRate = rate,
                            defaultMarkupPercent = markup,
                            defaultTaxPercent = tax,
                            paymentTerms = paymentTerms
                        )
                        onSaveProfile(updated)
                        savedSuccess = true
                    },
                    height = 60.dp,
                    testTag = "save_profile_btn"
                )
            }
        }
    }
}
