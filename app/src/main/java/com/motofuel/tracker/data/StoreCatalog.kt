package com.motofuel.tracker.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.motofuel.tracker.model.DocumentType
import com.motofuel.tracker.model.Formatters
import com.motofuel.tracker.model.FuelStats
import com.motofuel.tracker.model.MaintenanceCategory
import com.motofuel.tracker.model.MaintenanceEntry
import com.motofuel.tracker.model.VehicleDocument
import com.motofuel.tracker.model.VehicleType
import java.net.URLEncoder

enum class StoreCategory(val id: String, val label: String) {
    ALL("all", "All"),
    OIL("oil", "Oil"),
    CHAIN("chain", "Chain"),
    TYRES("tyres", "Tyres"),
    CARE("care", "Care"),
    HELMET("helmet", "Helmet"),
    ELECTRICAL("electrical", "Electrical"),
    TOOLS("tools", "Tools")
}

enum class StoreAudience { BIKE, CAR, BOTH }

data class StoreProduct(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: StoreCategory,
    val audience: StoreAudience,
    val approxPriceInr: Int,
    val rating: String,
    val badge: String? = null,
    val searchQuery: String,
    val customUrl: String? = null
)

data class SmartSuggestion(
    val id: String,
    val headline: String,
    val reason: String,
    val ctaLabel: String,
    val product: StoreProduct? = null,
    val externalUrl: String? = null,
    val isNearbyPuc: Boolean = false
)

/**
 * Zero-inventory curated catalog for MotoMechG Picks (Sample A + C).
 * Replace AFFILIATE_TAG with your Amazon Associates India tag once approved (e.g. "motomechg-21").
 */
object StoreCatalog {

    const val AFFILIATE_TAG = "motomechg-21"
    /**
     * Swap these partner URLs with your approved Acko / PolicyBazaar / Digit / RenewBuy
     * affiliate links once approved (zero app rewrite required!).
     */
    const val INSURANCE_PARTNER_BIKE_URL = ""
    const val INSURANCE_PARTNER_CAR_URL = ""

    private const val PREFS_WISHLIST = "motofuel_shop_wishlist"
    private const val KEY_WISHLIST_IDS = "saved_product_ids"
    private const val PREFS_SNOOZE = "motofuel_renewal_snooze"

    fun insuranceUrlFor(vehicleType: VehicleType): String {
        val custom = if (vehicleType == VehicleType.CAR) INSURANCE_PARTNER_CAR_URL else INSURANCE_PARTNER_BIKE_URL
        if (custom.isNotBlank()) return custom
        val q = when (vehicleType) {
            VehicleType.CAR -> "car insurance renewal online india"
            VehicleType.SCOOTER -> "scooter insurance renewal online india"
            VehicleType.BIKE -> "bike insurance renewal online india"
        }
        return "https://www.google.com/search?q=${URLEncoder.encode(q, "UTF-8")}"
    }

    fun isRenewalSnoozed(context: Context, key: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val until = context.getSharedPreferences(PREFS_SNOOZE, Context.MODE_PRIVATE).getLong(key, 0L)
        return nowMs < until
    }

    fun snoozeRenewalDays(context: Context, key: String, days: Int = 7, nowMs: Long = System.currentTimeMillis()) {
        val until = nowMs + days.toLong() * 86_400_000L
        context.getSharedPreferences(PREFS_SNOOZE, Context.MODE_PRIVATE)
            .edit()
            .putLong(key, until)
            .apply()
    }

    fun loadWishlistIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS_WISHLIST, Context.MODE_PRIVATE)
            .getStringSet(KEY_WISHLIST_IDS, emptySet())
            .orEmpty()
            .toSet()

    fun saveWishlistIds(context: Context, ids: Set<String>) {
        context.getSharedPreferences(PREFS_WISHLIST, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_WISHLIST_IDS, ids)
            .apply()
    }

    fun toggleWishlist(context: Context, productId: String): Set<String> {
        val current = loadWishlistIds(context).toMutableSet()
        if (!current.add(productId)) current.remove(productId)
        saveWishlistIds(context, current)
        return current
    }

    val products: List<StoreProduct> = listOf(
        StoreProduct(
            id = "chain_combo",
            title = "Chain Lube + Brush Kit",
            subtitle = "Anti-fling formula · 3-sided brush",
            category = StoreCategory.CHAIN,
            audience = StoreAudience.BIKE,
            approxPriceInr = 349,
            rating = "4.5 ★",
            badge = "TOP PICK",
            searchQuery = "motorcycle chain lube cleaner brush combo"
        ),
        StoreProduct(
            id = "bike_oil_10w40",
            title = "10W-40 Full Synth Oil",
            subtitle = "1L · JASO MA2 · Smooth shifts",
            category = StoreCategory.OIL,
            audience = StoreAudience.BIKE,
            approxPriceInr = 699,
            rating = "4.6 ★",
            badge = "POPULAR",
            searchQuery = "10w40 fully synthetic bike engine oil 1l jaso ma2"
        ),
        StoreProduct(
            id = "car_oil_5w30",
            title = "5W-30 Synth Engine Oil",
            subtitle = "3.5L · Petrol/Diesel cars",
            category = StoreCategory.OIL,
            audience = StoreAudience.CAR,
            approxPriceInr = 1899,
            rating = "4.5 ★",
            badge = "POPULAR",
            searchQuery = "5w30 fully synthetic car engine oil"
        ),
        StoreProduct(
            id = "tyre_inflator",
            title = "Digital Tyre Inflator",
            subtitle = "Auto cut-off · USB-C / 12V",
            category = StoreCategory.TYRES,
            audience = StoreAudience.BOTH,
            approxPriceInr = 1499,
            rating = "4.4 ★",
            badge = "ESSENTIAL",
            searchQuery = "portable digital tyre inflator bike car"
        ),
        StoreProduct(
            id = "puncture_kit",
            title = "Tubeless Puncture Kit",
            subtitle = "Plug tool + strips · Pocket size",
            category = StoreCategory.TYRES,
            audience = StoreAudience.BOTH,
            approxPriceInr = 299,
            rating = "4.3 ★",
            searchQuery = "tubeless tyre puncture repair kit bike car"
        ),
        StoreProduct(
            id = "microfiber_kit",
            title = "Microfiber Wash Kit",
            subtitle = "4 thick towels · Scratch-free",
            category = StoreCategory.CARE,
            audience = StoreAudience.BOTH,
            approxPriceInr = 399,
            rating = "4.5 ★",
            searchQuery = "microfiber cloth car bike cleaning pack of 4"
        ),
        StoreProduct(
            id = "visor_cleaner",
            title = "Helmet & Visor Cleaner",
            subtitle = "Anti-fog mist + cloth",
            category = StoreCategory.HELMET,
            audience = StoreAudience.BIKE,
            approxPriceInr = 249,
            rating = "4.4 ★",
            searchQuery = "helmet visor anti fog cleaner spray"
        ),
        StoreProduct(
            id = "riding_gloves",
            title = "Breathable Riding Gloves",
            subtitle = "Knuckle guard · Touchscreen",
            category = StoreCategory.HELMET,
            audience = StoreAudience.BIKE,
            approxPriceInr = 649,
            rating = "4.3 ★",
            searchQuery = "half full finger riding gloves knuckle guard bike"
        ),
        StoreProduct(
            id = "usb_charger",
            title = "Waterproof USB Charger",
            subtitle = "Fast PD/QC · Bike & Car",
            category = StoreCategory.ELECTRICAL,
            audience = StoreAudience.BOTH,
            approxPriceInr = 499,
            rating = "4.2 ★",
            searchQuery = "waterproof bike car fast usb mobile charger"
        ),
        StoreProduct(
            id = "car_dashcam",
            title = "Full HD Car Dashcam",
            subtitle = "Loop recording · Night vision",
            category = StoreCategory.ELECTRICAL,
            audience = StoreAudience.CAR,
            approxPriceInr = 2999,
            rating = "4.4 ★",
            badge = "SAFETY",
            searchQuery = "full hd car dash camera india"
        ),
        StoreProduct(
            id = "phone_mount",
            title = "Vibration-Safe Mount",
            subtitle = "Handlebar / mirror grip",
            category = StoreCategory.TOOLS,
            audience = StoreAudience.BIKE,
            approxPriceInr = 599,
            rating = "4.3 ★",
            searchQuery = "metal motorcycle mobile phone holder mount"
        ),
        StoreProduct(
            id = "car_vacuum",
            title = "Compact Car Vacuum",
            subtitle = "Cordless · Dust & seat crevices",
            category = StoreCategory.CARE,
            audience = StoreAudience.CAR,
            approxPriceInr = 1199,
            rating = "4.2 ★",
            searchQuery = "cordless handheld car vacuum cleaner"
        ),
        StoreProduct(
            id = "tool_roll",
            title = "Compact Multi-Tool Kit",
            subtitle = "Allen keys + sockets + pliers",
            category = StoreCategory.TOOLS,
            audience = StoreAudience.BOTH,
            approxPriceInr = 499,
            rating = "4.3 ★",
            searchQuery = "compact bike car emergency tool kit"
        ),
        StoreProduct(
            id = "fuel_additive",
            title = "Injector Fuel Cleaner",
            subtitle = "Helps restore throttle & mileage",
            category = StoreCategory.OIL,
            audience = StoreAudience.BOTH,
            approxPriceInr = 329,
            rating = "4.2 ★",
            searchQuery = "petrol fuel system injector cleaner additive india"
        ),
        StoreProduct(
            id = "brake_cleaner",
            title = "Brake & Disc Cleaner",
            subtitle = "Quick-dry degreasing spray",
            category = StoreCategory.CHAIN,
            audience = StoreAudience.BOTH,
            approxPriceInr = 279,
            rating = "4.4 ★",
            searchQuery = "brake disc cleaner spray bike car"
        )
    )

    fun filterProducts(
        audienceFilter: StoreAudience,
        category: StoreCategory,
        isElectric: Boolean = false,
        vehicleType: VehicleType? = null
    ): List<StoreProduct> = products.filter { p ->
        val audienceOk = when (audienceFilter) {
            StoreAudience.BOTH -> true
            StoreAudience.BIKE -> p.audience == StoreAudience.BIKE || p.audience == StoreAudience.BOTH
            StoreAudience.CAR -> p.audience == StoreAudience.CAR || p.audience == StoreAudience.BOTH
        }
        val catOk = category == StoreCategory.ALL || p.category == category
        val evOk = !isElectric || (p.category != StoreCategory.OIL && p.id != "fuel_additive" && p.category != StoreCategory.CHAIN)
        val scooterOk = vehicleType != VehicleType.SCOOTER || (p.id != "chain_combo" && p.id != "bike_oil_10w40")
        audienceOk && catOk && evOk && scooterOk
    }

    fun buildPartnerUrl(product: StoreProduct): String {
        if (!product.customUrl.isNullOrBlank()) return product.customUrl
        val encoded = URLEncoder.encode(product.searchQuery, "UTF-8")
        val tagParam = if (AFFILIATE_TAG.isNotBlank()) "&tag=${URLEncoder.encode(AFFILIATE_TAG, "UTF-8")}" else ""
        return "https://www.amazon.in/s?k=$encoded$tagParam"
    }

    fun openUrl(context: Context, url: String): Boolean = runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    /**
     * Sample C: picks ONE high-relevance contextual buying suggestion from live vehicle data.
     */
    fun contextualSuggestion(
        stats: FuelStats,
        maintenance: List<MaintenanceEntry>,
        documents: List<VehicleDocument>,
        vehicleType: VehicleType,
        isElectric: Boolean = false,
        vehicleId: Long = 1L,
        isSnoozed: (String) -> Boolean = { false }
    ): SmartSuggestion? {
        // 1. Insurance expiring within 30 days or expired
        val expiringIns = documents.firstOrNull { d ->
            d.type == DocumentType.INSURANCE && d.expiryDateMs != null && Formatters.daysUntil(d.expiryDateMs) <= 30L
        }
        if (expiringIns != null) {
            val days = Formatters.daysUntil(expiringIns.expiryDateMs!!)
            val snoozed = days >= 0L && isSnoozed("ins_soon_$vehicleId")
            if (!snoozed) {
                val status = if (days < 0) "Expired ${-days}d ago" else if (days == 0L) "Expires today" else "Expires in ${days}d"
                return SmartSuggestion(
                    id = "ins_${expiringIns.id}",
                    headline = "Insurance Renewal",
                    reason = "$status — compare zero-dep & 3rd party quotes",
                    ctaLabel = "Compare",
                    externalUrl = insuranceUrlFor(vehicleType)
                )
            }
        }

        // 2. PUC expiring within 30 days or expired (skip for EVs — exempt in India)
        val expiringPuc = if (isElectric) null else documents.firstOrNull { d ->
            d.type == DocumentType.PUC && d.expiryDateMs != null && Formatters.daysUntil(d.expiryDateMs) <= 30L
        }
        if (expiringPuc != null && !isSnoozed("puc_$vehicleId")) {
            val days = Formatters.daysUntil(expiringPuc.expiryDateMs!!)
            val status = if (days < 0) "Expired ${-days}d ago" else if (days == 0L) "Expires today" else "Expires in ${days}d"
            return SmartSuggestion(
                id = "puc_${expiringPuc.id}",
                headline = "PUC Check Reminder",
                reason = "$status — avoid a traffic challan",
                ctaLabel = "Nearby",
                isNearbyPuc = true
            )
        }

        // 3. Chain Lube overdue/due soon (petrol bikes only — skip cars/scooters/EVs)
        if (vehicleType == VehicleType.BIKE && !isElectric) {
            val chainDue = maintenance.firstOrNull { item ->
                item.category == MaintenanceCategory.CHAIN && (
                    (item.nextDueKm != null && item.nextDueKm - stats.currentOdometerKm <= 250.0) ||
                        (item.nextDueDateMs != null && Formatters.daysUntil(item.nextDueDateMs) <= 14L)
                    )
            }
            if (chainDue != null) {
                val prod = products.first { it.id == "chain_combo" }
                return SmartSuggestion(
                    id = "chain_${chainDue.id}",
                    headline = "Chain Care Due",
                    reason = "Stock up before your next ride — approx. ₹${prod.approxPriceInr}",
                    ctaLabel = "Buy",
                    product = prod
                )
            }
        }

        // 4. General service / Oil change due or overdue (skip engine oil for EVs!)
        val oilOrSvcDue = !isElectric && (stats.isServiceOverdue || stats.isServiceDueSoon || maintenance.any { item ->
            (item.category == MaintenanceCategory.OIL || item.category == MaintenanceCategory.SERVICE) && (
                (item.nextDueKm != null && item.nextDueKm - stats.currentOdometerKm <= 250.0) ||
                    (item.nextDueDateMs != null && Formatters.daysUntil(item.nextDueDateMs) <= 14L)
                )
        })
        if (oilOrSvcDue) {
            val targetId = if (vehicleType == VehicleType.CAR) "car_oil_5w30" else "bike_oil_10w40"
            val prod = products.first { it.id == targetId }
            return SmartSuggestion(
                id = "oil_${vehicleType.id}",
                headline = if (stats.isServiceOverdue) "Service Overdue — Engine Oil" else "Service Soon — Engine Oil",
                reason = "${prod.title} (${prod.subtitle}) · ₹${prod.approxPriceInr}",
                ctaLabel = "View",
                product = prod
            )
        }

        // 5. Tyre / low range safety suggestion
        val tyresDue = maintenance.any { item ->
            item.category == MaintenanceCategory.TIRES && (
                (item.nextDueKm != null && item.nextDueKm - stats.currentOdometerKm <= 500.0)
                )
        }
        if (tyresDue) {
            val prod = products.first { it.id == "tyre_inflator" }
            return SmartSuggestion(
                id = "tyre_inflator",
                headline = "Keep Tyre Pressure Accurate",
                reason = "Proper pressure boosts mileage — ${prod.title} · ₹${prod.approxPriceInr}",
                ctaLabel = "View",
                product = prod
            )
        }

        return null
    }
}
