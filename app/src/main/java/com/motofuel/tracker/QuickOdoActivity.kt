package com.motofuel.tracker

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motofuel.tracker.data.FuelRepository
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.ui.theme.MotoFuelColors
import com.motofuel.tracker.ui.theme.MotoFuelTheme

/**
 * Floating quick-odometer dialog launched straight from the 4×2 home-screen widget's "Odo" button.
 */
class QuickOdoActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = FuelRepository.getInstance(this)
        repository.refresh(updateWidgets = false)

        setContent {
            val settings by repository.settings.collectAsState()
            val stats by repository.stats.collectAsState()

            MotoFuelTheme(appTheme = settings.theme, isTranslucentWindow = true) {
                val c = MotoFuelColors.current
                var odoText by remember(stats.currentOdometerKm) {
                    mutableStateOf(Formatters.cleanNumberInput(stats.currentOdometerKm))
                }
                val parsed = odoText.replace(",", ".").toDoubleOrNull()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { finish() }
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(c.card)
                            .border(1.dp, c.cardBorder, RoundedCornerShape(24.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.secondarySoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, tint = c.secondary, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Quick Odometer", color = c.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text(settings.bikeName, color = c.textSecondary, fontSize = 12.sp)
                            }
                            IconButton(onClick = { finish() }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.textSecondary)
                            }
                        }

                        Text(
                            "Updates your estimated fuel range, service countdown, and triggers alerts right away.",
                            color = c.textSecondary,
                            fontSize = 12.sp
                        )

                        OutlinedTextField(
                            value = odoText,
                            onValueChange = { odoText = it },
                            label = { Text("Current Odometer (km)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = c.primary,
                                unfocusedBorderColor = c.cardBorder,
                                focusedTextColor = c.textPrimary,
                                unfocusedTextColor = c.textPrimary,
                                focusedLabelColor = c.primary,
                                unfocusedLabelColor = c.textSecondary,
                                focusedContainerColor = c.cardElevated,
                                unfocusedContainerColor = c.cardElevated
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Quick +km nudge chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(10, 25, 50, 100).forEach { addKm ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(c.cardElevated)
                                        .border(1.dp, c.cardBorder, RoundedCornerShape(10.dp))
                                        .clickable {
                                            val base = odoText.replace(",", ".").toDoubleOrNull() ?: stats.currentOdometerKm
                                            odoText = Formatters.cleanNumberInput(base + addKm)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+$addKm", color = c.secondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { finish() }, modifier = Modifier.weight(0.4f)) {
                                Text("Cancel", color = c.textSecondary, fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = {
                                    if (parsed != null && parsed >= 0.0) {
                                        repository.updateCurrentOdometer(parsed)
                                        Toast.makeText(this@QuickOdoActivity, "Odometer & widget updated!", Toast.LENGTH_SHORT).show()
                                        finish()
                                    }
                                },
                                enabled = parsed != null && parsed >= 0.0,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.primary,
                                    contentColor = c.onPrimary
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(0.6f)
                                    .height(46.dp)
                            ) {
                                Text("Update", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
