package com.motofuel.tracker

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.motofuel.tracker.data.FuelRepository
import com.motofuel.tracker.ui.components.FillUpFormCard
import com.motofuel.tracker.ui.theme.MotoFuelTheme

/**
 * Lightweight transparent overlay launched directly from the home-screen widget's "+ Fill" button.
 * Saves straight to SQLite, triggers instant widget refresh, and returns the user to their home screen.
 */
class QuickLogActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = FuelRepository.getInstance(this)
        repository.refresh(updateWidgets = false)

        setContent {
            val entries by repository.entries.collectAsState()
            val settings by repository.settings.collectAsState()
            val stats by repository.stats.collectAsState()
            val activeVehicle by repository.activeVehicle.collectAsState()

            MotoFuelTheme(appTheme = settings.theme, isTranslucentWindow = true) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { finish() }
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    FillUpFormCard(
                        title = "${if (activeVehicle.defaultFuelType.isElectric) "Quick Charge" else "Quick Fill"} • ${settings.bikeName}",
                        currencySymbol = settings.currencySymbol,
                        existingEntries = entries,
                        suggestedOdometerKm = stats.currentOdometerKm,
                        vehicleId = activeVehicle.id,
                        vehicleType = activeVehicle.type,
                        defaultFuelType = activeVehicle.defaultFuelType,
                        onSave = { entry ->
                            repository.saveEntry(entry)
                            Toast.makeText(
                                this@QuickLogActivity,
                                "${if (entry.fuelType.isElectric) "Charge" else "Fill"} logged & widget updated!",
                                Toast.LENGTH_SHORT
                            ).show()
                            finish()
                        },
                        onDismiss = { finish() },
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    )
                }
            }
        }
    }
}
