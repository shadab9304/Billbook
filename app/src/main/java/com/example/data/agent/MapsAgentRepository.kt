package com.example.data.agent

import com.example.data.model.CustomerSummary
import com.example.util.FormatUtils

data class MapsPlaceCard(
    val name: String,
    val address: String,
    val category: String,
    val etaOrDistance: String,
    val mapQuery: String
)

data class MapsRouteStop(
    val order: Int,
    val title: String,
    val area: String,
    val detail: String,
    val mapQuery: String
)

data class MapsAgentReply(
    val summary: String,
    val places: List<MapsPlaceCard> = emptyList(),
    val routeStops: List<MapsRouteStop> = emptyList(),
    val fullRouteQuery: String? = null,
    val isPlaceholder: Boolean = true
)

/**
 * Single repository interface for the Google Maps Places, Routes & Directions Agent.
 * Currently backed by [PlaceholderMapsAgentRepository] because Firebase AI Logic was declined.
 * Swap in a Firebase AI Logic implementation when Firebase is enabled.
 */
interface MapsAgentRepository {
    suspend fun queryMapsAgent(
        userPrompt: String,
        customers: List<CustomerSummary>,
        businessAddress: String
    ): MapsAgentReply
}

class PlaceholderMapsAgentRepository : MapsAgentRepository {

    override suspend fun queryMapsAgent(
        userPrompt: String,
        customers: List<CustomerSummary>,
        businessAddress: String
    ): MapsAgentReply {
        val q = userPrompt.lowercase()
        val dueCustomers = customers.filter { it.balance > 0.005 }.sortedByDescending { it.balance }
        val uniqueAreas = customers.map { it.customer.area.trim() }.filter { it.isNotBlank() }.distinct()
        val origin = businessAddress.ifBlank { "My Location" }

        return when {
            q.contains("route") || q.contains("collection") || q.contains("due") || q.contains("visit") -> {
                if (dueCustomers.isNotEmpty()) {
                    val stops = dueCustomers.take(6).mapIndexed { index, summary ->
                        val area = summary.customer.area.ifBlank { "Customer Location" }
                        val stb = summary.stbs.firstOrNull()?.stbNumber?.takeIf { it.isNotBlank() }?.let { " • STB: $it" }.orEmpty()
                        MapsRouteStop(
                            order = index + 1,
                            title = summary.customer.name,
                            area = area,
                            detail = "${FormatUtils.formatRupees(summary.balance)} Due$stb",
                            mapQuery = area
                        )
                    }
                    val firstDest = stops.first().area
                    MapsAgentReply(
                        summary = "[Sample Route Preview] Ordered ${stops.size} pending-due stops from your local Khancable Billing book ledger starting from $origin. Tap any stop to launch turn-by-turn directions in Google Maps. Enable Firebase AI Logic for real-time traffic and live route optimization.",
                        routeStops = stops,
                        fullRouteQuery = firstDest,
                        isPlaceholder = true
                    )
                } else {
                    val sampleStops = listOf(
                        MapsRouteStop(1, "Shastri Nagar Block A (Sample)", "Shastri Nagar", "Sample stop • ~1.4 km • 6 min", "Shastri Nagar"),
                        MapsRouteStop(2, "Gandhi Colony Main Rd (Sample)", "Gandhi Colony", "Sample stop • ~2.8 km • 11 min", "Gandhi Colony"),
                        MapsRouteStop(3, "Station Road Market (Sample)", "Station Road", "Sample stop • ~4.1 km • 16 min", "Station Road Market")
                    )
                    MapsAgentReply(
                        summary = "[Sample Route Preview] No pending-due customers with saved areas yet, so here is a sample Cable TV collection route. Add customer areas in Khata to build routes from your own customers, or enable Firebase AI Logic for real-time Google Maps routing.",
                        routeStops = sampleStops,
                        fullRouteQuery = sampleStops.first().mapQuery,
                        isPlaceholder = true
                    )
                }
            }

            q.contains("shop") || q.contains("cable") || q.contains("electronics") || q.contains("service") || q.contains("dth") || q.contains("nearby") -> {
                val samplePlaces = listOf(
                    MapsPlaceCard(
                        name = "City Cable & Set-Top Box Spares (Sample)",
                        address = "Main Electronics Market • Coaxial, LNB & Adapters",
                        category = "Cable Hardware",
                        etaOrDistance = "~1.8 km • 7 min",
                        mapQuery = "electronics cable tv spares shop near me"
                    ),
                    MapsPlaceCard(
                        name = "Authorized DTH & Dish Service Point (Sample)",
                        address = "Commercial Complex • Smart Cards & Signal Meters",
                        category = "DTH Service",
                        etaOrDistance = "~2.9 km • 11 min",
                        mapQuery = "DTH set top box service center near me"
                    ),
                    MapsPlaceCard(
                        name = "Digital Dish & Fiber Hub (Sample)",
                        address = "Station Road • Optical Nodes & Splitters",
                        category = "Hardware Supply",
                        etaOrDistance = "~3.6 km • 14 min",
                        mapQuery = "satellite dish antenna shop near me"
                    )
                )
                MapsAgentReply(
                    summary = "[Sample Places Preview] Showing sample cable & DTH hardware locations. Tap \"Open in Maps\" on any card to search live nearby places in the Google Maps app, or enable Firebase AI Logic for real-time AI place lookups inside Khancable Billing book.",
                    places = samplePlaces,
                    isPlaceholder = true
                )
            }

            q.contains("area") || q.contains("direction") || q.contains("navigate") -> {
                val areaStops = if (uniqueAreas.isNotEmpty()) {
                    uniqueAreas.take(6).mapIndexed { index, areaName ->
                        val count = customers.count { it.customer.area.equals(areaName, ignoreCase = true) }
                        val areaDue = customers
                            .filter { it.customer.area.equals(areaName, ignoreCase = true) && it.balance > 0.0 }
                            .sumOf { it.balance }
                        MapsRouteStop(
                            order = index + 1,
                            title = areaName,
                            area = "$count customer(s)",
                            detail = if (areaDue > 0.0) "${FormatUtils.formatRupees(areaDue)} total due" else "All settled",
                            mapQuery = areaName
                        )
                    }
                } else {
                    listOf(
                        MapsRouteStop(1, "Sector 4 Residential (Sample)", "Sample Area", "Tap Directions to test Google Maps", "Sector 4"),
                        MapsRouteStop(2, "Civil Lines Market (Sample)", "Sample Area", "Tap Directions to test Google Maps", "Civil Lines")
                    )
                }
                MapsAgentReply(
                    summary = "[Sample Directions Preview] Here are the service areas ready for navigation from $origin. Tap any area to open live Google Maps directions. Enable Firebase AI Logic for live ETA and traffic-aware summaries.",
                    routeStops = areaStops,
                    fullRouteQuery = areaStops.firstOrNull()?.mapQuery,
                    isPlaceholder = true
                )
            }

            else -> {
                val cleanTarget = userPrompt.trim().take(60)
                MapsAgentReply(
                    summary = "[Sample Response] Live Google Maps AI answers require Firebase AI Logic. You can still launch Google Maps directly below for \"$cleanTarget\", or use the quick route buttons above to organize your saved customer areas.",
                    places = listOf(
                        MapsPlaceCard(
                            name = "Search \"$cleanTarget\" in Google Maps",
                            address = "Opens native Google Maps search & live directions",
                            category = "Direct Maps Link",
                            etaOrDistance = "Live Maps",
                            mapQuery = cleanTarget
                        )
                    ),
                    fullRouteQuery = cleanTarget,
                    isPlaceholder = true
                )
            }
        }
    }
}
