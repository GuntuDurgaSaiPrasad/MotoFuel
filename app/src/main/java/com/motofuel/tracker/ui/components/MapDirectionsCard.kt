package com.motofuel.tracker.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.Build
import com.motofuel.tracker.data.ShareCardExporter
import com.motofuel.tracker.model.AppTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.motofuel.tracker.data.MapHelper
import com.motofuel.tracker.data.PlaceSuggestion
import com.motofuel.tracker.data.RouteInfo
import com.motofuel.tracker.data.SavedPlace
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.rounded.Bolt
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.FuelStats
import com.motofuel.tracker.model.FuelType
import com.motofuel.tracker.ui.theme.MotoFuelColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import kotlin.math.max
import kotlin.math.min

private val INDIA_CENTER = GeoPoint(17.3850, 78.4867) // Hyderabad fallback before GPS fix

@Composable
fun MapDirectionsCard(
    stats: FuelStats,
    currencySymbol: String,
    theme: AppTheme = AppTheme.TITANIUM,
    defaultFuelType: FuelType = FuelType.PETROL,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null
) {
    val c = MotoFuelColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        Configuration.getInstance().userAgentValue = context.packageName
    }

    var hasLocationPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    var currentLoc by remember {
        mutableStateOf(if (hasLocationPerm) MapHelper.getLastKnownLocation(context) else null)
    }
    LaunchedEffect(hasLocationPerm) {
        if (hasLocationPerm) {
            val fresh = MapHelper.requestFreshLocation(context)
            if (fresh != null) currentLoc = fresh
        }
    }
    var searchText by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
    var suppressSuggest by remember { mutableStateOf(false) }
    var isSuggesting by remember { mutableStateOf(false) }
    var isRouting by remember { mutableStateOf(false) }
    var activeRoute by remember { mutableStateOf<RouteInfo?>(null) }
    var manualDistText by remember { mutableStateOf("") }
    var showFullMap by remember { mutableStateOf(false) }
    var savedPlaces by remember { mutableStateOf(MapHelper.loadSavedPlaces(context)) }
    var showAddPlace by remember { mutableStateOf(false) }
    var ridersCount by remember { mutableStateOf(1) }
    var customMileageText by remember(defaultFuelType) {
        mutableStateOf(
            when (defaultFuelType) {
                FuelType.EV -> "35"
                FuelType.CNG -> "22"
                else -> "40"
            }
        )
    }
    var customPriceText by remember(defaultFuelType) {
        mutableStateOf(
            when (defaultFuelType) {
                FuelType.EV -> "8"
                FuelType.CNG -> "88"
                else -> "105"
            }
        )
    }

    // Debounced live destination autocomplete
    LaunchedEffect(searchText, currentLoc, activeRoute) {
        if (suppressSuggest) {
            suppressSuggest = false
            return@LaunchedEffect
        }
        val q = searchText.trim()
        if (activeRoute != null && q.equals(activeRoute!!.destinationLabel.trim(), ignoreCase = true)) {
            suggestions = emptyList()
            isSuggesting = false
            return@LaunchedEffect
        }
        if (q.length < 3 || q.replace(",", ".").toDoubleOrNull() != null) {
            suggestions = emptyList()
            isSuggesting = false
            return@LaunchedEffect
        }
        isSuggesting = true
        delay(320L)
        val res = MapHelper.searchSuggestions(q, currentLoc)
        suggestions = res
        isSuggesting = false
    }

    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPerm = granted
        if (granted) {
            currentLoc = MapHelper.getLastKnownLocation(context)
            scope.launch {
                val fresh = MapHelper.requestFreshLocation(context)
                if (fresh != null) currentLoc = fresh
            }
            Toast.makeText(context, "GPS enabled for directions!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Allow location to route from your position", Toast.LENGTH_SHORT).show()
        }
    }

    fun routeToDestination(queryOrLabel: String, presetPoint: GeoPoint? = null) {
        val trimmed = queryOrLabel.trim()
        if (trimmed.isBlank() && presetPoint == null) return
        keyboard?.hide()
        focusManager.clearFocus()
        // If user typed a pure number like "120", treat as manual trip km estimator!
        val asKm = trimmed.replace(",", ".").toDoubleOrNull()
        if (presetPoint == null && asKm != null && asKm > 0.0) {
            manualDistText = Formatters.cleanNumberInput(asKm)
            activeRoute = null
            return
        }
        scope.launch {
            isRouting = true
            val start = currentLoc ?: if (hasLocationPerm) {
                MapHelper.requestFreshLocation(context).also { if (it != null) currentLoc = it }
            } else {
                null
            } ?: INDIA_CENTER
            val destPair = if (presetPoint != null) {
                presetPoint to trimmed.ifBlank { "Pinned Spot" }
            } else {
                MapHelper.geocode(trimmed, bias = if (hasLocationPerm || currentLoc != null) start else null)
            }
            if (destPair == null) {
                isRouting = false
                Toast.makeText(context, "Place not found — opening Google Maps", Toast.LENGTH_SHORT).show()
                MapHelper.openGoogleMapsDirections(context, trimmed)
                return@launch
            }
            activeRoute = MapHelper.fetchRoute(start, destPair.first, destPair.second)
            suppressSuggest = true
            searchText = destPair.second
            manualDistText = ""
            isRouting = false
        }
    }

    val isReadyToStart = activeRoute != null &&
        searchText.trim().equals(activeRoute!!.destinationLabel.trim(), ignoreCase = true)

    fun handlePrimaryAction() {
        suggestions = emptyList()
        keyboard?.hide()
        focusManager.clearFocus()
        val r = activeRoute
        if (isReadyToStart && r != null) {
            MapHelper.openGoogleMapsDirections(context, r.destinationLabel, r.end.latitude, r.end.longitude)
        } else {
            routeToDestination(searchText)
        }
    }

    val effectiveDistanceKm = activeRoute?.distanceKm ?: manualDistText.replace(",", ".").toDoubleOrNull()
    val loggedMileage = stats.overallAvgMileageKmPerL ?: stats.lastTankMileageKmPerL
    val effectiveMileage = loggedMileage ?: customMileageText.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0.0 }
    val effectivePrice = stats.lastPricePerLiter ?: stats.avgPricePerLiter ?: customPriceText.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0.0 } ?: 105.0
    val tripEstimate = if (effectiveDistanceKm != null && effectiveDistanceKm > 0.0 && effectiveMileage != null && effectiveMileage > 0.0) {
        val base = MapHelper.estimateTripFuel(effectiveDistanceKm, stats)
        if (base != null) base else {
            val liters = effectiveDistanceKm / effectiveMileage
            com.motofuel.tracker.data.TripFuelEstimate(
                distanceKm = effectiveDistanceKm,
                litersNeeded = liters,
                costInr = liters * effectivePrice,
                tankOk = null,
                shortfallKm = 0.0
            )
        }
    } else null

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.primary,
        unfocusedBorderColor = c.cardBorder,
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedLabelColor = c.primary,
        unfocusedLabelColor = c.textSecondary,
        focusedContainerColor = c.cardElevated,
        unfocusedContainerColor = c.cardElevated
    )

    if (showAddPlace) {
        var placeLabel by remember { mutableStateOf(if (savedPlaces.isEmpty()) "Home" else if (savedPlaces.size == 1) "Work" else "") }
        var placeQuery by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddPlace = false },
            containerColor = c.card,
            title = { Text("Save a Place", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = placeLabel,
                        onValueChange = { placeLabel = it },
                        label = { Text("Label (e.g. Home, Work)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = placeQuery,
                        onValueChange = { placeQuery = it },
                        label = { Text("Address / Area / Landmark") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (placeLabel.isNotBlank() && placeQuery.isNotBlank()) {
                            val updated = savedPlaces + SavedPlace(label = placeLabel.trim(), query = placeQuery.trim())
                            savedPlaces = updated
                            MapHelper.savePlaces(context, updated)
                            showAddPlace = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPlace = false }) {
                    Text("Cancel", color = c.textSecondary)
                }
            }
        )
    }

    if (showFullMap) {
        Dialog(
            onDismissRequest = { showFullMap = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.bg)
                    .safeDrawingPadding()
            ) {
                OsmMapContainer(
                    center = currentLoc ?: activeRoute?.end ?: INDIA_CENTER,
                    userLoc = currentLoc,
                    route = activeRoute,
                    primaryColor = c.primary.toArgb(),
                    interactive = true,
                    onTapPoint = { pt ->
                        routeToDestination("Pinned Spot", presetPoint = pt)
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Top floating bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.card.copy(alpha = 0.94f))
                        .border(1.dp, c.cardBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Live Map & Directions", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Tap anywhere on the map to drop a pin", color = c.textSecondary, fontSize = 11.sp)
                    }
                    if (!hasLocationPerm) {
                        TextButton(onClick = {
                            locPermLauncher.launch(
                                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                            )
                        }) {
                            Text("GPS", color = c.primary, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        IconButton(onClick = { currentLoc = MapHelper.getLastKnownLocation(context) }) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = "Locate", tint = c.secondary)
                        }
                    }
                    IconButton(onClick = { showFullMap = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.textPrimary)
                    }
                }

                // Bottom route + fuel summary bar
                if (activeRoute != null) {
                    val r = activeRoute!!
                    val est = MapHelper.estimateTripFuel(r.distanceKm, stats) ?: if (effectiveMileage != null && effectiveMileage > 0.0) {
                        val qty = r.distanceKm / effectiveMileage
                        com.motofuel.tracker.data.TripFuelEstimate(
                            distanceKm = r.distanceKm,
                            litersNeeded = qty,
                            costInr = qty * effectivePrice,
                            tankOk = null,
                            shortfallKm = 0.0
                        )
                    } else null
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(14.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.card.copy(alpha = 0.96f))
                            .border(1.dp, c.cardBorder, RoundedCornerShape(20.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.destinationLabel, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${"%.1f".format(r.distanceKm)} km" +
                                        (r.durationMin?.let { " • ~$it min" } ?: "") +
                                        (if (r.isEstimated) " (est.)" else ""),
                                    color = c.secondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (est != null) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("${Formatters.quantity(est.litersNeeded, defaultFuelType.quantityUnit)} • ${Formatters.money(est.costInr, currencySymbol)}", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    if (est.tankOk != null) {
                                        Text(
                                            text = if (est.tankOk) {
                                                if (defaultFuelType.isElectric) "Battery OK" else "Tank OK"
                                            } else {
                                                if (defaultFuelType.isElectric) "Charge +${Formatters.km(est.shortfallKm)}" else "Refuel +${Formatters.km(est.shortfallKm)}"
                                            },
                                            color = if (est.tankOk) c.good else c.alert,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = {
                                MapHelper.openGoogleMapsDirections(context, r.destinationLabel, r.end.latitude, r.end.longitude)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp)
                        ) {
                            Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start Navigation in Google Maps", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Inline Home Card (Option 2 + 3 combined!)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(c.card)
            .border(1.dp, c.cardBorder, RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Directions, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Map & Directions", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (!hasLocationPerm) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.primarySoft)
                        .clickable {
                            locPermLauncher.launch(
                                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Enable GPS", color = c.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.secondarySoft)
                    .clickable { showFullMap = true }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.OpenInFull, contentDescription = null, tint = c.secondary, modifier = Modifier.size(12.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Expand", color = c.secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            if (onDismiss != null) {
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close map", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }

        // "Where to?" search OR trip distance input — placed ABOVE the map so keyboard never hides suggestions!
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = { Text("Destination or km (e.g. 120)", color = c.textMuted, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (isSuggesting) {
                        CircularProgressIndicator(color = c.primary, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                    } else if (searchText.isNotEmpty()) {
                        IconButton(
                            onClick = { searchText = ""; suggestions = emptyList(); activeRoute = null },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = c.textMuted, modifier = Modifier.size(15.dp))
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { handlePrimaryAction() }),
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { handlePrimaryAction() },
                enabled = !isRouting && searchText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = if (isReadyToStart) 12.dp else 14.dp, vertical = 0.dp),
                modifier = Modifier.height(52.dp)
            ) {
                if (isRouting) {
                    CircularProgressIndicator(color = c.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                } else if (isReadyToStart) {
                    Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Start", fontWeight = FontWeight.Bold)
                } else {
                    Text("Go", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Live nearby place suggestions dropdown (directly below search box, above map)
        if (suggestions.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.cardElevated)
                    .border(1.dp, c.cardBorder, RoundedCornerShape(14.dp))
            ) {
                suggestions.forEachIndexed { idx, s ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                suppressSuggest = true
                                searchText = s.title
                                suggestions = emptyList()
                                routeToDestination(s.title, presetPoint = s.point)
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Directions,
                            contentDescription = null,
                            tint = c.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.title,
                                color = c.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            if (s.subtitle.isNotBlank()) {
                                Text(
                                    text = s.subtitle,
                                    color = c.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                        if (s.distanceKm != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = MapHelper.formatDistanceShort(s.distanceKm),
                                color = c.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (idx < suggestions.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(c.cardBorder)
                        )
                    }
                }
            }
        }

        // Embedded compact OSMDroid Live Map Preview
        if (suggestions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (onDismiss != null) 220.dp else 148.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, c.cardBorder, RoundedCornerShape(16.dp))
                    .clickable { showFullMap = true }
            ) {
                OsmMapContainer(
                    center = activeRoute?.end ?: currentLoc ?: INDIA_CENTER,
                    userLoc = currentLoc,
                    route = activeRoute,
                    primaryColor = c.primary.toArgb(),
                    interactive = false,
                    onTapPoint = { showFullMap = true },
                    modifier = Modifier.fillMaxSize()
                )
                // Expand pill overlay
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.card.copy(alpha = 0.90f))
                        .border(1.dp, c.cardBorder, RoundedCornerShape(999.dp))
                        .clickable { showFullMap = true }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Tap to pin route", color = c.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Active Route / Trip Fuel Estimate + Split Calculator & Share Card
        if (tripEstimate != null || activeRoute != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.cardElevated)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeRoute?.let {
                                "${it.destinationLabel} • ${"%.1f".format(it.distanceKm)} km" +
                                    (it.durationMin?.let { m -> " (~${m}m)" } ?: "")
                            } ?: "Est. for ${Formatters.km(tripEstimate!!.distanceKm)} trip",
                            color = c.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (tripEstimate != null) {
                            Text(
                                text = "${Formatters.quantity(tripEstimate.litersNeeded, defaultFuelType.quantityUnit)} • ${Formatters.money(tripEstimate.costInr, currencySymbol)}",
                                color = c.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (tripEstimate?.tankOk != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (tripEstimate.tankOk) c.goodSoft else c.alertSoft)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (tripEstimate.tankOk) {
                                    if (defaultFuelType.isElectric) "Battery OK" else "Tank OK"
                                } else {
                                    if (defaultFuelType.isElectric) "Charge" else "Refuel"
                                },
                                color = if (tripEstimate.tankOk) c.good else c.alert,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (activeRoute != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.primary)
                                .clickable {
                                    val r = activeRoute!!
                                    MapHelper.openGoogleMapsDirections(context, r.destinationLabel, r.end.latitude, r.end.longitude)
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("Start", color = c.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Zero-setup mileage & fuel price inputs for brand-new users (no fill-ups yet)
                if (loggedMileage == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customMileageText,
                            onValueChange = { customMileageText = it },
                            label = { Text(defaultFuelType.efficiencyUnit, fontSize = 10.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(10.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customPriceText,
                            onValueChange = { customPriceText = it },
                            label = { Text("$currencySymbol/${defaultFuelType.quantityUnit}", fontSize = 10.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(10.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Split fuel between friends + 1-tap share card
                if (tripEstimate != null && effectiveMileage != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Split:", color = c.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            listOf(1, 2, 3, 4, 5).forEach { n ->
                                val active = ridersCount == n
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) c.secondary else c.card)
                                        .border(1.dp, if (active) c.secondary else c.cardBorder, RoundedCornerShape(8.dp))
                                        .clickable { ridersCount = n }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (n == 1) "Solo" else "$n",
                                        color = if (active) c.onPrimary else c.textPrimary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.primarySoft)
                                .clickable {
                                    ShareCardExporter.shareTripSplitCard(
                                        context = context,
                                        destination = activeRoute?.destinationLabel ?: "Road Trip",
                                        distanceKm = tripEstimate.distanceKm,
                                        litersNeeded = tripEstimate.litersNeeded,
                                        totalCostInr = tripEstimate.costInr,
                                        riders = ridersCount,
                                        mileageKmPerL = effectiveMileage,
                                        pricePerL = effectivePrice,
                                        tankOk = tripEstimate.tankOk,
                                        theme = theme,
                                        currencySymbol = currencySymbol,
                                        fuelType = defaultFuelType
                                    )
                                }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = c.primary, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share", color = c.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (ridersCount > 1) {
                        val each = ShareCardExporter.calculateSplitPerPerson(tripEstimate.costInr, ridersCount)
                        Text(
                            text = "${Formatters.money(each, currencySymbol)} per person ($ridersCount riders)",
                            color = c.secondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Nearby 1-tap Finder chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val stationChip = when (defaultFuelType) {
                FuelType.EV -> Triple("EV Charging", "ev charging station near me", Icons.Rounded.Bolt)
                FuelType.CNG -> Triple("CNG", "cng station near me", Icons.Rounded.LocalGasStation)
                else -> Triple("Petrol", "petrol pump near me", Icons.Rounded.LocalGasStation)
            }
            listOf(
                stationChip,
                Triple("Service", "bike car service center near me", Icons.Rounded.Build),
                Triple("Puncture", "tyre puncture shop near me", Icons.Rounded.TireRepair),
                Triple("Parking", "parking near me", Icons.Rounded.LocalParking)
            ).forEach { (label, query, icon) ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.cardElevated)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(999.dp))
                        .clickable { MapHelper.openNearbySearch(context, query, currentLoc) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, contentDescription = null, tint = c.secondary, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(label, color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Saved Places row (Home, Work, + Add)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Saved:", color = c.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            savedPlaces.forEach { place ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.secondarySoft)
                        .clickable {
                            suggestions = emptyList()
                            routeToDestination(place.query)
                        }
                        .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(place.label, color = c.secondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                val updated = savedPlaces.filterNot { it == place }
                                savedPlaces = updated
                                MapHelper.savePlaces(context, updated)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove place",
                            tint = c.secondary.copy(alpha = 0.75f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.cardElevated)
                    .border(1.dp, c.cardBorder, RoundedCornerShape(999.dp))
                    .clickable { showAddPlace = true }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = c.primary, modifier = Modifier.size(12.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text("Add Place", color = c.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun OsmMapContainer(
    center: GeoPoint,
    userLoc: GeoPoint?,
    route: RouteInfo?,
    primaryColor: Int,
    interactive: Boolean,
    onTapPoint: (GeoPoint) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(interactive)
            controller.setZoom(if (userLoc != null) 14.0 else 5.5)
            controller.setCenter(center)
        }
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }

    val routeKey = route?.let { "${it.destinationLabel}_${it.start.latitude}_${it.end.latitude}_${it.end.longitude}" } ?: "none_${userLoc != null}"
    LaunchedEffect(routeKey, mapView) {
        if (route != null && route.points.size >= 2) {
            val minLat = route.points.minOf { it.latitude }
            val maxLat = route.points.maxOf { it.latitude }
            val minLon = route.points.minOf { it.longitude }
            val maxLon = route.points.maxOf { it.longitude }
            val padLat = max(0.004, (maxLat - minLat) * 0.25)
            val padLon = max(0.004, (maxLon - minLon) * 0.25)
            val box = BoundingBox(
                min(85.0, maxLat + padLat),
                min(180.0, maxLon + padLon),
                max(-85.0, minLat - padLat),
                max(-180.0, minLon - padLon)
            )
            mapView.post { mapView.zoomToBoundingBox(box, true) }
        } else {
            mapView.controller.setCenter(userLoc ?: center)
            mapView.controller.setZoom(if (userLoc != null) 14.0 else 5.5)
        }
    }

    AndroidView(
        factory = { mapView },
        update = { mv ->
            mv.setMultiTouchControls(interactive)
            mv.overlays.clear()

            val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                    if (p != null) onTapPoint(p)
                    return true
                }
                override fun longPressHelper(p: GeoPoint?): Boolean = false
            })
            mv.overlays.add(eventsOverlay)

            if (userLoc != null) {
                mv.overlays.add(
                    Marker(mv).apply {
                        position = userLoc
                        title = "You"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    }
                )
            }

            if (route != null && route.points.size >= 2) {
                val poly = Polyline(mv).apply {
                    setPoints(route.points)
                    outlinePaint.color = primaryColor
                    outlinePaint.strokeWidth = 10f
                }
                mv.overlays.add(poly)
                mv.overlays.add(
                    Marker(mv).apply {
                        position = route.end
                        title = route.destinationLabel
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    }
                )
            }
            mv.invalidate()
        },
        modifier = modifier
    )
}
