package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.QuoteBreakdown
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.IndustrialAmber
import com.example.ui.theme.IndustrialCardBorder
import com.example.ui.theme.IndustrialGreen
import com.example.ui.theme.IndustrialSurface
import com.example.ui.theme.IndustrialSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.TierLevel

fun triggerHapticFeedback(context: Context) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator?.vibrate(
                VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
            )
        } else {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(30)
            }
        }
    } catch (_: Exception) {}
}

/**
 * Massive tap-target button (min 56dp height) engineered for outdoor dirty hands / glove use.
 */
@Composable
fun MassiveActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isSecondary: Boolean = false,
    height: Dp = 58.dp,
    testTag: String = "massive_action_btn"
) {
    val context = LocalContext.current
    if (isSecondary) {
        OutlinedButton(
            onClick = {
                triggerHapticFeedback(context)
                onClick()
            },
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .testTag(testTag),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(2.dp, IndustrialCardBorder),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = TextPrimary,
                containerColor = IndustrialSurfaceElevated
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(12.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    letterSpacing = 0.5.sp
                )
            )
        }
    } else {
        Button(
            onClick = {
                triggerHapticFeedback(context)
                onClick()
            },
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .testTag(testTag),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElectricBlue,
                contentColor = Color(0xFF001B24)
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = Color(0xFF001B24), modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(12.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 17.sp,
                    letterSpacing = 0.5.sp
                )
            )
        }
    }
}

/**
 * Large glove-friendly stepper for fast on-site increment/decrement without keyboard typing.
 */
@Composable
fun GloveFriendlyStepper(
    label: String,
    valueText: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier,
    unit: String = "",
    sublabel: String? = null
) {
    val context = LocalContext.current

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, IndustrialCardBorder, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary
                    )
                )
                if (sublabel != null) {
                    Text(
                        text = sublabel,
                        style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Large minus button
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            triggerHapticFeedback(context)
                            onDecrease()
                        }
                        .border(1.5.dp, ElectricBlue.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                    color = IndustrialSurface
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease $label",
                            tint = ElectricBlue,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .width(76.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = valueText,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Black,
                                color = TextPrimary,
                                fontSize = 20.sp
                            )
                        )
                        if (unit.isNotBlank()) {
                            Text(
                                text = unit,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = ElectricBlue
                                )
                            )
                        }
                    }
                }

                // Large plus button
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            triggerHapticFeedback(context)
                            onIncrease()
                        }
                        .border(1.5.dp, ElectricBlue, RoundedCornerShape(10.dp)),
                    color = ElectricBlue
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase $label",
                            tint = Color(0xFF001B24),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Real-time deterministic math calculation breakdown card.
 */
@Composable
fun LiveDeterministicMathCard(
    breakdown: QuoteBreakdown,
    laborHours: Double,
    laborRate: Double,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, ElectricBlue, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = IndustrialSurfaceElevated),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(IndustrialGreen)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "DETERMINISTIC TOTAL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            color = ElectricBlue
                        )
                    )
                }

                Text(
                    text = "${breakdown.grossProfitMarginPercent}% Est. Margin",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = IndustrialGreen
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = breakdown.formattedGrandTotal,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 38.sp,
                    color = TextPrimary
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Formula itemization bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(IndustrialSurface, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MathComponentColumn(label = "Materials", amount = breakdown.formattedMaterials)
                Text("+", color = TextMuted, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterVertically))
                MathComponentColumn(label = "Labor (${laborHours}h)", amount = breakdown.formattedLabor)
                if (breakdown.equipmentSubtotal > 0) {
                    Text("+", color = TextMuted, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterVertically))
                    MathComponentColumn(label = "Equip", amount = breakdown.formattedEquipment)
                }
                Text("+", color = TextMuted, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterVertically))
                MathComponentColumn(label = "Markup (${breakdown.markupPercent}%)", amount = breakdown.formattedMarkup)
                Text("+", color = TextMuted, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterVertically))
                MathComponentColumn(label = "Tax (${breakdown.taxPercent}%)", amount = breakdown.formattedTax)
            }
        }
    }
}

@Composable
private fun MathComponentColumn(label: String, amount: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.sp,
                color = TextSecondary
            )
        )
        Text(
            text = amount,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = TextPrimary
            )
        )
    }
}

/**
 * Three-tier pricing package selector (Standard, Pro Recommended, Turnkey Premium).
 */
@Composable
fun TierPackageCard(
    currentTier: TierLevel,
    onSelectTier: (TierLevel) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "PACKAGE TIERS (ONE-TAP SELECTION)",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = TextSecondary
            ),
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TierLevel.values().forEach { tier ->
                val isSelected = currentTier == tier
                val borderColor = if (isSelected) ElectricBlue else IndustrialCardBorder
                val bgColor = if (isSelected) ElectricBlue.copy(alpha = 0.15f) else IndustrialSurfaceElevated

                Card(
                    modifier = Modifier
                        .weight(1f)
                        .height(92.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            triggerHapticFeedback(context)
                            onSelectTier(tier)
                        }
                        .border(if (isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(12.dp)),
                    colors = CardDefaults.cardColors(containerColor = bgColor)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = tier.badge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                color = if (isSelected) ElectricBlue else IndustrialAmber
                            )
                        )
                        Text(
                            text = tier.title,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 12.sp
                            )
                        )
                        Text(
                            text = if (tier == TierLevel.STANDARD) "Base Margin" else "+${((tier.multiplier - 1.0) * 100).toInt()}% Markup",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isSelected) TextPrimary else TextMuted,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }
        }
    }
}
