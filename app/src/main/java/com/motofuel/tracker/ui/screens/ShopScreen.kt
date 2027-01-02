package com.motofuel.tracker.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motofuel.tracker.data.MapHelper
import com.motofuel.tracker.data.SmartSuggestion
import com.motofuel.tracker.data.StoreAudience
import com.motofuel.tracker.data.StoreCatalog
import com.motofuel.tracker.data.StoreCategory
import com.motofuel.tracker.data.StoreProduct
import com.motofuel.tracker.model.VehicleType
import com.motofuel.tracker.ui.theme.MotoFuelColors

@Composable
fun ShopScreen(
    activeVehicleName: String,
    activeVehicleType: VehicleType,
    isElectric: Boolean = false,
    smartSuggestion: SmartSuggestion?
) {
    val c = MotoFuelColors.current
    val context = LocalContext.current

    var audience by remember(activeVehicleType) {
        mutableStateOf(if (activeVehicleType == VehicleType.CAR) StoreAudience.CAR else StoreAudience.BIKE)
    }
    var category by remember { mutableStateOf(StoreCategory.ALL) }
    var savedOnly by remember { mutableStateOf(false) }
    var wishlistIds by remember { mutableStateOf(StoreCatalog.loadWishlistIds(context)) }

    val filtered = remember(audience, category, savedOnly, wishlistIds, isElectric, activeVehicleType) {
        val base = StoreCatalog.filterProducts(
            audienceFilter = audience,
            category = category,
            isElectric = isElectric,
            vehicleType = activeVehicleType
        )
        if (savedOnly) base.filter { it.id in wishlistIds } else base
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MotoMechG Picks",
                        color = c.textPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Curated essentials for $activeVehicleName",
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.secondarySoft)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "STORE",
                        color = c.secondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        // Sample C contextual smart pick right inside Shop when active
        if (smartSuggestion != null) {
            item {
                SmartSuggestionBanner(
                    suggestion = smartSuggestion,
                    onBrowseShop = null,
                    onDismiss = null
                )
            }
        }

        // Vehicle audience switcher
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.card)
                    .border(1.dp, c.cardBorder, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    StoreAudience.BIKE to "Bike",
                    StoreAudience.CAR to "Car",
                    StoreAudience.BOTH to "All"
                ).forEach { (aud, label) ->
                    val selected = audience == aud
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) c.primary else c.card)
                            .clickable { audience = aud }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) c.onPrimary else c.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Category filter chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (savedOnly) c.primary else c.cardElevated)
                        .border(1.dp, if (savedOnly) c.primary else c.cardBorder, RoundedCornerShape(999.dp))
                        .clickable { savedOnly = !savedOnly }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "♥ Saved (${wishlistIds.size})",
                        color = if (savedOnly) c.onPrimary else c.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                StoreCategory.entries.forEach { cat ->
                    val selected = category == cat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) c.primarySoft else c.cardElevated)
                            .border(1.dp, if (selected) c.primary else c.cardBorder, RoundedCornerShape(999.dp))
                            .clickable { category = cat }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = cat.label,
                            color = if (selected) c.primary else c.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Empty state for Saved / filtered views
        if (filtered.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.card)
                        .border(1.dp, c.cardBorder, RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (savedOnly) "No saved picks here yet" else "No matching items",
                        color = c.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (savedOnly) "Tap the heart on any item to save it for later." else "Try switching category or audience filter.",
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                    Button(
                        onClick = {
                            savedOnly = false
                            category = StoreCategory.ALL
                            audience = StoreAudience.BOTH
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.primarySoft, contentColor = c.primary),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text("Show all", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // 2-column Product Grid
        items(filtered.chunked(2), key = { row -> row.joinToString("_") { it.id } }) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { product ->
                    val isSaved = product.id in wishlistIds
                    ProductGridCard(
                        product = product,
                        isSaved = isSaved,
                        onToggleSave = {
                            wishlistIds = StoreCatalog.toggleWishlist(context, product.id)
                        },
                        onBuy = {
                            StoreCatalog.openUrl(context, StoreCatalog.buildPartnerUrl(product))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // Affiliate disclosure footer (Play Store & Amazon Associates compliance)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.card)
                    .border(1.dp, c.cardBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "About MotoMechG Picks",
                    color = c.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Prices shown are approximate in ₹ INR and open on partner stores. Partner links may earn MotoMechG a small commission at ₹0 extra cost to you.",
                    color = c.textMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }

        item {
            com.motofuel.tracker.ui.components.MotoMechGFooter()
        }
    }
}

@Composable
private fun ProductGridCard(
    product: StoreProduct,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MotoFuelColors.current
    val icon: ImageVector = when (product.category) {
        StoreCategory.OIL -> Icons.Rounded.LocalGasStation
        StoreCategory.CHAIN -> Icons.Rounded.Settings
        StoreCategory.TYRES -> Icons.Rounded.TireRepair
        StoreCategory.CARE -> Icons.Rounded.CleaningServices
        StoreCategory.HELMET -> Icons.Rounded.Shield
        StoreCategory.ELECTRICAL -> Icons.Rounded.Bolt
        StoreCategory.TOOLS -> Icons.Rounded.Build
        StoreCategory.ALL -> Icons.Rounded.ShoppingBag
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(c.card)
            .border(1.dp, c.cardBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onBuy)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.cardElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.primary,
                modifier = Modifier.size(30.dp)
            )
            if (!product.badge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.secondarySoft)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = product.badge,
                        color = c.secondary,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
            IconButton(
                onClick = onToggleSave,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(34.dp)
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isSaved) "Remove saved" else "Save item",
                    tint = if (isSaved) c.alert else c.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = when (product.audience) {
                    StoreAudience.BIKE -> "BIKE"
                    StoreAudience.CAR -> "CAR"
                    StoreAudience.BOTH -> "ALL"
                },
                color = c.textMuted,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 7.dp, vertical = 5.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = product.title,
                color = c.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp
            )
            Text(
                text = "${product.rating} • ${product.subtitle}",
                color = c.textMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "₹${product.approxPriceInr}",
                color = c.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black
            )
            Button(
                onClick = onBuy,
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                shape = RoundedCornerShape(9.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Text("Buy", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(3.dp))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(11.dp))
            }
        }
    }
}

/**
 * Reusable Sample C contextual recommendation card (used on Home, Service, and Shop).
 */
@Composable
fun SmartSuggestionBanner(
    suggestion: SmartSuggestion,
    onBrowseShop: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = MotoFuelColors.current
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.card)
            .border(1.dp, c.secondary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(c.secondarySoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = c.secondary,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = suggestion.headline,
                    color = c.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = suggestion.reason,
                    color = c.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = c.textMuted, modifier = Modifier.size(15.dp))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    when {
                        suggestion.isNearbyPuc -> MapHelper.openNearbySearch(context, "PUC emission testing center near me")
                        suggestion.product != null -> StoreCatalog.openUrl(context, StoreCatalog.buildPartnerUrl(suggestion.product))
                        !suggestion.externalUrl.isNullOrBlank() -> StoreCatalog.openUrl(context, suggestion.externalUrl)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text(suggestion.ctaLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(12.dp))
            }
            if (onBrowseShop != null) {
                Text(
                    text = "Browse Shop →",
                    color = c.secondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable(onClick = onBrowseShop)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }
    }
}
