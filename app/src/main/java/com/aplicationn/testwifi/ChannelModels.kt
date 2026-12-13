package com.aplicationn.testwifi

enum class CongestionLevel {
    BAJA,  // Low interference
    MEDIA, // Moderate interference
    ALTA   // High interference
}

data class ScannedNetwork(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val channel: Int,
    val band: String
)

data class ChannelOccupancy(
    val channel: Int,
    val band: String,
    val networksCount: Int,
    val avgRssiDbm: Int,
    val congestionLevel: CongestionLevel,
    val networks: List<ScannedNetwork>
)

data class ChannelAnalysisResult(
    val list2GhzChannels: List<ChannelOccupancy> = emptyList(),
    val list5GhzChannels: List<ChannelOccupancy> = emptyList(),
    val best2GhzChannel: Int = 1,
    val best5GhzChannel: Int = 36,
    val recommendationReason2Ghz: String = "Escaneando...",
    val recommendationReason5Ghz: String = "Escaneando...",
    val totalNetworksFound: Int = 0
)
