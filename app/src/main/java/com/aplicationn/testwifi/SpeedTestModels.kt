package com.aplicationn.testwifi

enum class TestStage {
    IDLE,
    PING,
    DOWNLOAD,
    UPLOAD,
    FINISHED,
    ERROR
}

data class WifiInfoData(
    val ssid: String = "No conectado",
    val rssiDbm: Int = -100,
    val signalPercent: Int = 0,
    val linkSpeedMbps: Int = 0,
    val frequencyMhz: Int = 0,
    val channelNumber: Int = 0,
    val wifiStandardLabel: String = "Wi-Fi Desconocido",
    val bssid: String = "00:00:00:00:00:00",
    val ipAddress: String = "0.0.0.0"
) {
    val frequencyLabel: String
        get() = when {
            frequencyMhz >= 5925 -> "Wi-Fi 6E/7 (6 GHz)"
            frequencyMhz >= 4900 -> "Wi-Fi 5 GHz"
            frequencyMhz in 2400..2500 -> "Wi-Fi 2.4 GHz"
            else -> if (ssid != "No conectado" && ssid != "Desconocido") "Wi-Fi" else "Sin conexión"
        }

    val channelLabel: String
        get() = if (channelNumber > 0) "Canal $channelNumber" else "Canal N/A"
}

data class SpeedTestUiState(
    val stage: TestStage = TestStage.IDLE,
    val gaugeSpeedMbps: Float = 0f,
    val pingMs: Int? = null,
    val jitterMs: Int? = null,
    val downloadSpeedMbps: Float? = null,
    val uploadSpeedMbps: Float? = null,
    val wifiInfo: WifiInfoData = WifiInfoData(),
    val progress: Float = 0f,
    val errorMessage: String? = null
)
