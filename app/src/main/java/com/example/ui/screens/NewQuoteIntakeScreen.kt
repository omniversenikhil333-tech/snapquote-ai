package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.TradeType
import com.example.ui.components.MassiveActionButton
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
import com.example.ui.viewmodel.IntakeStep
import com.example.ui.viewmodel.IntakeViewModel
import com.example.ui.viewmodel.JobCaptureInput
import com.example.ui.viewmodel.QuoteUiState

data class JobPreset(
    val title: String,
    val trade: TradeType,
    val prompt: String,
    val badge: String
)

val JOB_PRESETS = listOf(
    JobPreset(
        title = "Burst 3/4\" Copper Pipe",
        trade = TradeType.PLUMBING,
        prompt = "Standing in crawlspace, 3/4 inch copper pipe cracked after freeze, active spray isolated at curb stop, needs cutback, press couplings, and insulation.",
        badge = "Plumbing Emergency"
    ),
    JobPreset(
        title = "Charred 200A Breaker Bus",
        trade = TradeType.ELECTRICAL,
        prompt = "Federal Pacific electrical panel obsolete, main bus bar burned at terminal, frequent arc trips, needs 200A panel modernization and surge suppressor.",
        badge = "Electrical Hazard"
    ),
    JobPreset(
        title = "AC Humming / Won't Start",
        trade = TradeType.HVAC,
        prompt = "Outside condenser fan hums loudly and won't turn over, thermal overload tripping, bulging dual run capacitor 45/5 uF detected.",
        badge = "AC No-Cool"
    ),
    JobPreset(
        title = "Shattered Sprinkler Solenoid",
        trade = TradeType.LANDSCAPING,
        prompt = "Zone 3 irrigation manifold cracked, 1-inch anti-siphon valve leaking continuously, water pool forming near foundation.",
        badge = "Irrigation Leak"
    ),
    JobPreset(
        title = "Valley Shingle Storm Leak",
        trade = TradeType.ROOFING,
        prompt = "Missing architectural shingles in roof valley, flashing rusted through, water stain expanding on master bedroom drywall ceiling.",
        badge = "Active Roof Leak"
    ),
    JobPreset(
        title = "Exterior Door Frame Dry Rot",
        trade = TradeType.CARPENTRY,
        prompt = "Sub-sill and lower 14 inches of exterior patio door jamb rotted from rain splash, requires Dutchman repair, treated lumber, and aluminum sill flashing.",
        badge = "Structural Rot"
    )
)

val VOICE_PHRASE_CHIPS = listOf(
    "Freeze split ruptured",
    "Burned bus bar contact",
    "Blown dual capacitor",
    "OSHA Lockout required",
    "Client requested 1-yr warranty",
    "Permit inspection required",
    "Excavation needed",
    "Lead-free brass upgrade"
)

@Composable
fun NewQuoteIntakeScreen(
    state: QuoteUiState,
    intakeViewModel: IntakeViewModel,
    onBack: () -> Unit,
    onGenerate: (JobCaptureInput) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentStep by intakeViewModel.currentStep.collectAsStateWithLifecycle()
    val captureInput by intakeViewModel.captureInput.collectAsStateWithLifecycle()

    // Android BackHandler: Steps back through the intake workflow without losing hoisted state
    BackHandler {
        if (!intakeViewModel.goToPreviousStep()) {
            onBack()
        }
    }

    // Camera launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            triggerHapticFeedback(context)
            intakeViewModel.setMediaBitmap(bitmap)
        }
    }

    // Photo picker launcher
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            triggerHapticFeedback(context)
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bitmap = BitmapFactory.decodeStream(stream)
                    if (bitmap != null) {
                        intakeViewModel.setMediaBitmap(bitmap)
                    } else {
                        intakeViewModel.setMediaUri(uri)
                    }
                }
            } catch (e: Exception) {
                intakeViewModel.setMediaUri(uri)
            }
        }
    }

    // Full Screen Loading UI when generating
    if (state.isGenerating) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0C1017)),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .border(2.dp, ElectricBlue, RoundedCornerShape(20.dp)),
                colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(
                        color = ElectricBlue,
                        strokeWidth = 4.dp,
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "AI is analyzing job site...",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            color = TextPrimary,
                            fontSize = 18.sp
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = state.generationProgressText.ifBlank { "Identifying trade items & estimating labor..." },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = ElectricBlue,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Calculations will run deterministically on-device.",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return
    }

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
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        triggerHapticFeedback(context)
                        if (!intakeViewModel.goToPreviousStep()) {
                            onBack()
                        }
                    },
                    modifier = Modifier.testTag("intake_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }

                Text(
                    text = "NEW ESTIMATE",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        color = TextPrimary
                    )
                )

                Spacer(modifier = Modifier.weight(1f))

                // Step Counter Badge
                Box(
                    modifier = Modifier
                        .background(ElectricBlue.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "STEP ${currentStep.stepNumber} OF 3",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Black,
                            color = ElectricBlue,
                            letterSpacing = 0.5.sp
                        )
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
        }

        // Stepper Progress Breadcrumbs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(IndustrialSurface)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IntakeStep.values().forEach { step ->
                val isCurrent = step == currentStep
                val isCompleted = step.stepNumber < currentStep.stepNumber

                val barColor = when {
                    isCurrent -> ElectricBlue
                    isCompleted -> IndustrialGreen
                    else -> IndustrialCardBorder
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(barColor)
                )
            }
        }

        // Error message banner if generation failed
        if (state.errorMessage != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = IndustrialRed.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, IndustrialRed),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Step Content
        when (currentStep) {
            IntakeStep.CUSTOMER_DETAILS -> {
                CustomerDetailsStep(
                    captureInput = captureInput,
                    onUpdateCustomer = { name, phone, address ->
                        intakeViewModel.updateCustomerDetails(name, phone, address)
                    },
                    onNext = {
                        triggerHapticFeedback(context)
                        intakeViewModel.goToNextStep()
                    }
                )
            }

            IntakeStep.CAPTURE_JOB -> {
                CaptureJobStep(
                    captureInput = captureInput,
                    onTakePhoto = {
                        triggerHapticFeedback(context)
                        cameraLauncher.launch(null)
                    },
                    onUploadPhoto = {
                        triggerHapticFeedback(context)
                        photoPickerLauncher.launch(
                            androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onClearMedia = {
                        triggerHapticFeedback(context)
                        intakeViewModel.clearMedia()
                    },
                    onNext = {
                        triggerHapticFeedback(context)
                        intakeViewModel.goToNextStep()
                    }
                )
            }

            IntakeStep.DESCRIBE_WORK -> {
                DescribeWorkStep(
                    captureInput = captureInput,
                    onTradeSelect = { trade ->
                        triggerHapticFeedback(context)
                        intakeViewModel.setTrade(trade)
                    },
                    onUpdateDescription = { desc ->
                        intakeViewModel.updateWorkDescription(desc)
                    },
                    onSelectPreset = { preset ->
                        triggerHapticFeedback(context)
                        intakeViewModel.applyPreset(preset.title, preset.trade, preset.prompt)
                    },
                    onToggleVoiceChip = { chip ->
                        triggerHapticFeedback(context)
                        intakeViewModel.toggleVoiceChip(chip)
                    },
                    onGenerate = {
                        triggerHapticFeedback(context)
                        onGenerate(captureInput)
                    }
                )
            }
        }
    }
}

@Composable
private fun CustomerDetailsStep(
    captureInput: JobCaptureInput,
    onUpdateCustomer: (String, String, String) -> Unit,
    onNext: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "1. CUSTOMER INFORMATION",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp,
                    color = ElectricBlue
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Enter client details for this estimate.",
                style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)
            )
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, IndustrialCardBorder, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Customer Name (Required)
                    Column {
                        OutlinedTextField(
                            value = captureInput.customerName,
                            onValueChange = {
                                onUpdateCustomer(it, captureInput.customerPhone, captureInput.customerAddress)
                            },
                            label = { Text("Customer Name * (Required)") },
                            placeholder = { Text("e.g. John Miller") },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = null, tint = ElectricBlue)
                            },
                            singleLine = true,
                            isError = captureInput.nameValidationError != null,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedBorderColor = ElectricBlue,
                                unfocusedBorderColor = IndustrialCardBorder,
                                focusedContainerColor = IndustrialSurface,
                                unfocusedContainerColor = IndustrialSurface,
                                errorBorderColor = IndustrialRed
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customer_name_input")
                        )

                        if (captureInput.nameValidationError != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = captureInput.nameValidationError,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = IndustrialRed,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.testTag("customer_name_error_text")
                            )
                        }
                    }

                    // Customer Phone
                    OutlinedTextField(
                        value = captureInput.customerPhone,
                        onValueChange = {
                            onUpdateCustomer(captureInput.customerName, it, captureInput.customerAddress)
                        },
                        label = { Text("Phone Number (Optional)") },
                        placeholder = { Text("e.g. (555) 782-9912") },
                        leadingIcon = {
                            Icon(Icons.Default.Phone, contentDescription = null, tint = TextSecondary)
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = IndustrialCardBorder,
                            focusedContainerColor = IndustrialSurface,
                            unfocusedContainerColor = IndustrialSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_phone_input")
                    )

                    // Customer Address
                    OutlinedTextField(
                        value = captureInput.customerAddress,
                        onValueChange = {
                            onUpdateCustomer(captureInput.customerName, captureInput.customerPhone, it)
                        },
                        label = { Text("Job Site Address (Optional)") },
                        placeholder = { Text("e.g. 1420 Evergreen Terrace") },
                        leadingIcon = {
                            Icon(Icons.Default.Place, contentDescription = null, tint = TextSecondary)
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = IndustrialCardBorder,
                            focusedContainerColor = IndustrialSurface,
                            unfocusedContainerColor = IndustrialSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_address_input")
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            MassiveActionButton(
                text = "NEXT: CAPTURE JOB ➔",
                onClick = onNext,
                height = 58.dp,
                testTag = "next_to_capture_btn"
            )
        }
    }
}

@Composable
private fun CaptureJobStep(
    captureInput: JobCaptureInput,
    onTakePhoto: () -> Unit,
    onUploadPhoto: () -> Unit,
    onClearMedia: () -> Unit,
    onNext: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "2. CAPTURE JOB SITE",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp,
                    color = ElectricBlue
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Take a photo of the repair area or select from gallery.",
                style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)
            )
        }

        // Photo Action Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onTakePhoto() }
                        .border(1.dp, IndustrialCardBorder, RoundedCornerShape(16.dp))
                        .testTag("take_photo_btn"),
                    colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Take Photo",
                            tint = ElectricBlue,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Take Photo",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = "Live camera",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                        )
                    }
                }

                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onUploadPhoto() }
                        .border(1.dp, IndustrialCardBorder, RoundedCornerShape(16.dp))
                        .testTag("upload_photo_btn"),
                    colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Upload Photo",
                            tint = IndustrialAmber,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Upload Photo",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = "Device gallery",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                        )
                    }
                }
            }
        }

        // Media Preview if selected
        if (captureInput.mediaBitmap != null || captureInput.mediaUri != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, IndustrialGreen, RoundedCornerShape(16.dp))
                        .testTag("media_preview_card"),
                    colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = IndustrialGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Job Photo Attached",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = IndustrialGreen
                                    )
                                )
                            }

                            IconButton(
                                onClick = onClearMedia,
                                modifier = Modifier.testTag("remove_media_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Remove Media",
                                    tint = IndustrialRed
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (captureInput.mediaBitmap != null) {
                            Image(
                                bitmap = captureInput.mediaBitmap.asImageBitmap(),
                                contentDescription = "Captured site photo",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .background(IndustrialSurface, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Selected Photo URI ready for analysis",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            MassiveActionButton(
                text = "NEXT: DESCRIBE WORK ➔",
                onClick = onNext,
                height = 58.dp,
                testTag = "next_to_describe_btn"
            )
        }
    }
}

@Composable
private fun DescribeWorkStep(
    captureInput: JobCaptureInput,
    onTradeSelect: (TradeType) -> Unit,
    onUpdateDescription: (String) -> Unit,
    onSelectPreset: (JobPreset) -> Unit,
    onToggleVoiceChip: (String) -> Unit,
    onGenerate: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "3. DESCRIBE WORK & TRADE",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp,
                    color = ElectricBlue
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Select trade, tap presets, or type issue details.",
                style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)
            )
        }

        // Trade Selection Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TradeType.values().forEach { trade ->
                    val isSelected = captureInput.tradeType == trade
                    val borderColor = if (isSelected) ElectricBlue else IndustrialCardBorder
                    val bgColor = if (isSelected) ElectricBlue else IndustrialSurfaceElevated
                    val textColor = if (isSelected) Color(0xFF001F29) else TextPrimary

                    Card(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onTradeSelect(trade) }
                            .border(if (isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(12.dp)),
                        colors = CardDefaults.cardColors(containerColor = bgColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = trade.displayName,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Black,
                                    color = textColor
                                )
                            )
                            Text(
                                text = "$${trade.defaultHourlyRate.toInt()}/hr base",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isSelected) Color(0xFF003848) else TextMuted
                                )
                            )
                        }
                    }
                }
            }
        }

        // Quick Job Presets
        item {
            Text(
                text = "QUICK JOB PRESETS (TAP TO POPULATE)",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                    letterSpacing = 0.5.sp
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                JOB_PRESETS.forEach { preset ->
                    val isSelected = captureInput.selectedPresetTitle == preset.title
                    Card(
                        modifier = Modifier
                            .width(220.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectPreset(preset) }
                            .border(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) ElectricBlue else IndustrialCardBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .testTag("preset_${preset.title.replace(" ", "_")}"),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) IndustrialSurfaceElevated else IndustrialSurface
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Box(
                                modifier = Modifier
                                    .background(ElectricBlue.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = preset.badge.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = ElectricBlue,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            )
                        }
                    }
                }
            }
        }

        // Voice Phrase Chips
        item {
            Text(
                text = "QUICK OBSERVATION CHIPS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                    letterSpacing = 0.5.sp
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VOICE_PHRASE_CHIPS.forEach { chip ->
                    val isSelected = captureInput.selectedVoiceChips.contains(chip)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) ElectricBlue else IndustrialSurfaceElevated)
                            .clickable { onToggleVoiceChip(chip) }
                            .border(
                                1.dp,
                                if (isSelected) ElectricBlue else IndustrialCardBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = null,
                                tint = if (isSelected) Color(0xFF001F29) else TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = chip,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isSelected) Color(0xFF001F29) else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }

        // Large Input Area: "What needs to be done?"
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, IndustrialCardBorder, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "What needs to be done?",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = captureInput.workDescription,
                        onValueChange = onUpdateDescription,
                        placeholder = {
                            Text(
                                text = "e.g. Fix leaking 2-inch PVC pipe under kitchen sink. Replace P-trap and supply lines.",
                                color = TextMuted
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = IndustrialCardBorder,
                            focusedContainerColor = IndustrialSurface,
                            unfocusedContainerColor = IndustrialSurface
                        ),
                        minLines = 4,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("work_description_input")
                    )
                }
            }
        }

        // Primary Action: "Generate Estimate"
        item {
            Spacer(modifier = Modifier.height(8.dp))
            MassiveActionButton(
                text = "⚡ GENERATE ESTIMATE",
                onClick = onGenerate,
                height = 64.dp,
                testTag = "generate_estimate_btn"
            )
        }
    }
}
