package com.motofuel.tracker.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.motofuel.tracker.data.CloudVisionScanner
import com.motofuel.tracker.data.FeatureFlags
import com.motofuel.tracker.model.AppTheme
import com.motofuel.tracker.model.BikeSettings
import com.motofuel.tracker.ui.theme.CyberNeonPalette
import com.motofuel.tracker.ui.theme.MotoFuelColors
import com.motofuel.tracker.ui.theme.RallyDakarPalette
import com.motofuel.tracker.ui.theme.StealthMattePalette
import com.motofuel.tracker.ui.theme.TitaniumFrostPalette

/**
 * Full-screen global App Settings modal opened from the top-left gear icon on Home.
 * Houses Theme, Home-Screen Widgets, Notifications & Automation, Backup & Restore, and App Updates.
 */
@Composable
fun AppSettingsDialog(
    settings: BikeSettings,
    appVersionName: String,
    onSelectTheme: (AppTheme) -> Unit,
    onChangeWidgetOpacity: (Int) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSendTestAlert: () -> Unit,
    onBackupZip: () -> Unit,
    onRestoreBackup: () -> Unit,
    onCheckUpdates: () -> Unit,
    onShareApp: () -> Unit,
    onReplayIntro: () -> Unit,
    onPinDashboardWidget: () -> Unit,
    onPinCompactWidget: () -> Unit,
    defaultFuelType: com.motofuel.tracker.model.FuelType = com.motofuel.tracker.model.FuelType.PETROL,
    onDismiss: () -> Unit
) {
    val c = MotoFuelColors.current
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
                .safeDrawingPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = c.textPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Settings",
                    color = c.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Theme Picker
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.card)
                            .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Theme (App & Widgets)", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text("Tap a theme to apply instantly everywhere", color = c.textSecondary, fontSize = 11.sp)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppTheme.entries.forEach { theme ->
                                ThemeSwatchCard(
                                    theme = theme,
                                    selected = settings.theme == theme,
                                    onClick = { onSelectTheme(theme) }
                                )
                            }
                        }
                    }
                }

                // 2. Home-Screen Widgets (polished with live opacity preview + card pickers)
                item {
                    var sliderVal by remember(settings.widgetOpacityPercent) {
                        mutableStateOf(settings.widgetOpacityPercent.toFloat())
                    }
                    val previewAlpha = (sliderVal / 100f).coerceIn(0.25f, 1f)
                    val (wBg, wAccent, wSecondary) = when (settings.theme) {
                        AppTheme.TITANIUM -> Triple(TitaniumFrostPalette.bg, TitaniumFrostPalette.primary, TitaniumFrostPalette.secondary)
                        AppTheme.RALLY -> Triple(RallyDakarPalette.bg, RallyDakarPalette.primary, RallyDakarPalette.secondary)
                        AppTheme.CYBER -> Triple(CyberNeonPalette.bg, CyberNeonPalette.primary, CyberNeonPalette.secondary)
                        AppTheme.STEALTH -> Triple(StealthMattePalette.bg, StealthMattePalette.primary, StealthMattePalette.secondary)
                    }
                    val wText = if (settings.theme == AppTheme.TITANIUM) Color(0xFF111827) else Color.White
                    val wMuted = if (settings.theme == AppTheme.TITANIUM) Color(0xFF6B7280) else Color(0xFF9CA3AF)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.card)
                            .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.primarySoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Widgets, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Home-Screen Widgets", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text("Syncs live with your theme, opacity & active vehicle", color = c.textSecondary, fontSize = 11.sp)
                            }
                        }

                        // Live miniature preview reflecting selected theme & Glass / Opacity slider
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(c.cardElevated)
                                .border(1.dp, c.cardBorder, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "LIVE PREVIEW • ${settings.theme.label.uppercase()}",
                                    color = c.textMuted,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${sliderVal.toInt()}%",
                                    color = c.textMuted,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(wBg.copy(alpha = previewAlpha))
                                    .border(1.dp, wSecondary.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = settings.bikeName,
                                        color = wText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(wAccent.copy(alpha = 0.18f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("GOOD", color = wAccent, fontSize = 8.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            text = "42.5",
                                            color = wText,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = defaultFuelType.efficiencyUnit,
                                            color = wMuted,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(bottom = 3.dp)
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(wSecondary.copy(alpha = 0.16f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text("Odo", color = wText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(wAccent)
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                defaultFuelType.actionLabel,
                                                color = if (settings.theme == AppTheme.TITANIUM) Color.White else Color(0xFF0A0D12),
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(wMuted.copy(alpha = 0.25f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.68f)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(wAccent)
                                    )
                                }
                            }
                        }

                        // Side-by-side widget picker cards
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(c.cardElevated)
                                    .border(1.dp, c.cardBorder, RoundedCornerShape(14.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Dashboard", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(c.primarySoft)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("4×2", color = c.primary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    "Odo & ${defaultFuelType.actionLabel}, range & spend. Resizes to 4×4.",
                                    color = c.textSecondary,
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp
                                )
                                Button(
                                    onClick = onPinDashboardWidget,
                                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Pin Widget", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(c.cardElevated)
                                    .border(1.dp, c.cardBorder, RoundedCornerShape(14.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Compact", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(c.secondarySoft)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("2×2", color = c.secondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    "Quick ${defaultFuelType.efficiencyUnit}, month spend & + button.",
                                    color = c.textSecondary,
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp
                                )
                                OutlinedButton(
                                    onClick = onPinCompactWidget,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Pin 2×2", color = c.secondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }

                        // Glass / Opacity slider
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Opacity, contentDescription = null, tint = c.secondary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Glass / Opacity", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(c.primarySoft)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("${sliderVal.toInt()}%", color = c.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Slider(
                                value = sliderVal,
                                onValueChange = { sliderVal = it },
                                onValueChangeFinished = { onChangeWidgetOpacity(sliderVal.toInt().coerceIn(25, 100)) },
                                valueRange = 25f..100f,
                                colors = SliderDefaults.colors(
                                    thumbColor = c.primary,
                                    activeTrackColor = c.primary,
                                    inactiveTrackColor = c.cardElevated
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("25% glass", color = c.textMuted, fontSize = 10.sp)
                                Text("100% solid", color = c.textMuted, fontSize = 10.sp)
                            }
                        }

                        Text(
                            text = "Tip: Long-press any MotoFuel widget on your home screen to resize it (up to 4×4).",
                            color = c.textMuted,
                            fontSize = 10.sp
                        )
                    }
                }

                // 3. Notifications & Automation
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.card)
                            .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Notifications & Automation", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text("Daily checks for low fuel, service & due dates", color = c.textSecondary, fontSize = 11.sp)
                            }
                            Switch(
                                checked = settings.notificationsEnabled,
                                onCheckedChange = onToggleNotifications,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = c.onPrimary,
                                    checkedTrackColor = c.primary,
                                    uncheckedThumbColor = c.textSecondary,
                                    uncheckedTrackColor = c.cardBorder
                                )
                            )
                        }
                        OutlinedButton(
                            onClick = onSendTestAlert,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Send Test Alert", color = c.secondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 4. Full Backup & Restore (ZIP)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.card)
                            .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Full Backup & Restore (ZIP)", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = buildString {
                                append("Saves ALL vehicles, fill-ups, service logs, docs, theme & attached PDFs/photos in one file.")
                                settings.lastBackupMs?.let {
                                    val daysAgo = -com.motofuel.tracker.model.Formatters.daysUntil(it)
                                    append(if (daysAgo <= 0L) " Last backup: today." else " Last backup: ${daysAgo}d ago.")
                                }
                            },
                            color = c.textSecondary,
                            fontSize = 12.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onBackupZip,
                                colors = ButtonDefaults.buttonColors(containerColor = c.secondary, contentColor = c.onPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Backup ZIP", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onRestoreBackup,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restore", color = c.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Optional AI Display Scanner (kept hidden while FeatureFlags.ENABLE_DISPLAY_SCANNER is false)
                if (FeatureFlags.ENABLE_DISPLAY_SCANNER) {
                    item {
                        var hasKey by remember { mutableStateOf(CloudVisionScanner.hasApiKey(context)) }
                        var showKeyDialog by remember { mutableStateOf(false) }
                        if (showKeyDialog) {
                            var keyInput by remember { mutableStateOf(CloudVisionScanner.getApiKey(context)) }
                            AlertDialog(
                                onDismissRequest = { showKeyDialog = false },
                                containerColor = c.card,
                                title = { Text("AI Display Scan Key", color = c.textPrimary, fontWeight = FontWeight.Bold) },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            "Used only when mobile data/Wi-Fi is ON to scan petrol pump & bike/car meter photos accurately. Stored locally on your phone (never backed up).",
                                            color = c.textSecondary,
                                            fontSize = 12.sp
                                        )
                                        OutlinedTextField(
                                            value = keyInput,
                                            onValueChange = { keyInput = it },
                                            label = { Text("Gemini API Key") },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = c.primary,
                                                unfocusedBorderColor = c.cardBorder,
                                                focusedTextColor = c.textPrimary,
                                                unfocusedTextColor = c.textPrimary
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            text = "Get a free key at aistudio.google.com/apikey →",
                                            color = c.primary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(CloudVisionScanner.API_KEY_HELP_URL))
                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }
                                            }
                                        )
                                    }
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            CloudVisionScanner.saveApiKey(context, keyInput)
                                            hasKey = CloudVisionScanner.hasApiKey(context)
                                            showKeyDialog = false
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                                    ) {
                                        Text("Save", fontWeight = FontWeight.Bold)
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showKeyDialog = false }) {
                                        Text("Cancel", color = c.textSecondary)
                                    }
                                }
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(c.card)
                                .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("AI Display Scanner", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (hasKey) "ACTIVE" else "NOT SET",
                                    color = if (hasKey) c.good else c.textMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            OutlinedButton(
                                onClick = { showKeyDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (hasKey) "Update / Clear Gemini API Key" else "Add Free Gemini API Key",
                                    color = c.secondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // 5. App Updates & Share
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.card)
                            .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("MotoFuel Updates", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("v$appVersionName", color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onCheckUpdates,
                                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Check Updates", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = onShareApp,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, tint = c.secondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share App", color = c.secondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        TextButton(
                            onClick = {
                                onDismiss()
                                onReplayIntro()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            Text("Replay App Intro", color = c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // 6. About & Privacy (Play Store ready)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.card)
                            .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("About MotoFuel", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Built by MotoMechG — Moto Mechanic Garage Pvt. Ltd.",
                            color = c.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "100% on-device storage • Zero ads • No account required. Shop partner links may earn MotoMechG a small commission at ₹0 extra cost.",
                            color = c.textMuted,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                    }
                }

                item {
                    com.motofuel.tracker.ui.components.MotoMechGFooter()
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchCard(
    theme: AppTheme,
    selected: Boolean,
    onClick: () -> Unit
) {
    val c = MotoFuelColors.current
    val (bgColor, accentColor, secondaryColor) = when (theme) {
        AppTheme.TITANIUM -> Triple(TitaniumFrostPalette.bg, TitaniumFrostPalette.primary, TitaniumFrostPalette.secondary)
        AppTheme.RALLY -> Triple(RallyDakarPalette.bg, RallyDakarPalette.primary, RallyDakarPalette.secondary)
        AppTheme.CYBER -> Triple(CyberNeonPalette.bg, CyberNeonPalette.primary, CyberNeonPalette.secondary)
        AppTheme.STEALTH -> Triple(StealthMattePalette.bg, StealthMattePalette.primary, StealthMattePalette.secondary)
    }

    Column(
        modifier = Modifier
            .width(102.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) c.primarySoft else c.cardElevated)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) c.primary else c.cardBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(bgColor)
                .border(1.dp, Color.Gray.copy(alpha = 0.25f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(accentColor))
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(secondaryColor))
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(c.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(10.dp))
                }
            }
        }
        Text(
            text = theme.label,
            color = if (selected) c.primary else c.textPrimary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
