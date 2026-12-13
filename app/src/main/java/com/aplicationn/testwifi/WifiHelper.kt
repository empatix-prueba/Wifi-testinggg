package com.aplicationn.testwifi

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import java.util.Locale

object WifiHelper {

    fun getWifiInfo(context: Context): WifiInfoData {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return WifiInfoData()

        val connectivityManager = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return WifiInfoData()

        val activeNetwork = connectivityManager.activeNetwork
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)

        val isWifiConnected = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        if (!isWifiConnected) {
            return WifiInfoData(ssid = "No conectado a Wi-Fi")
        }

        val connectionInfo: WifiInfo? = wifiManager.connectionInfo
        if (connectionInfo == null) {
            return WifiInfoData(ssid = "Wi-Fi activo")
        }

        var ssid = connectionInfo.ssid ?: "Wi-Fi Red"
        if (ssid.startsWith("\"") && ssid.endsWith("\"") && ssid.length > 2) {
            ssid = ssid.substring(1, ssid.length - 1)
        }
        if (ssid == "<unknown ssid>") {
            ssid = "Red Wi-Fi Conectada"
        }

        val bssid = connectionInfo.bssid ?: "Desconocido"

        val rssi = connectionInfo.rssi
        val signalPercent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            wifiManager.calculateSignalLevel(rssi) * 25 // 0-4 to %
        } else {
            @Suppress("DEPRECATION")
            WifiManager.calculateSignalLevel(rssi, 100)
        }

        val linkSpeedMbps = connectionInfo.linkSpeed
        val frequencyMhz = connectionInfo.frequency
        val channelNumber = calculateChannelFromFrequency(frequencyMhz)
        val wifiStandard = getWifiStandardName(connectionInfo)
        val ipInt = connectionInfo.ipAddress
        val ipAddress = formatIpAddress(ipInt)

        return WifiInfoData(
            ssid = ssid,
            rssiDbm = rssi,
            signalPercent = signalPercent.coerceIn(0, 100),
            linkSpeedMbps = linkSpeedMbps.coerceAtLeast(0),
            frequencyMhz = frequencyMhz.coerceAtLeast(0),
            channelNumber = channelNumber,
            wifiStandardLabel = wifiStandard,
            bssid = bssid,
            ipAddress = ipAddress
        )
    }

    private fun calculateChannelFromFrequency(freqMhz: Int): Int {
        return when {
            freqMhz == 2484 -> 14
            freqMhz in 2412..2472 -> (freqMhz - 2407) / 5
            freqMhz in 5170..5825 -> (freqMhz - 5000) / 5
            freqMhz in 5955..7115 -> (freqMhz - 5950) / 5
            else -> 0
        }
    }

    private fun getWifiStandardName(connectionInfo: WifiInfo): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return when (connectionInfo.wifiStandard) {
                ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4 (802.11n)"
                ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5 (802.11ac)"
                ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6 (802.11ax)"
                ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7 (802.11be)"
                ScanResult.WIFI_STANDARD_LEGACY -> "Wi-Fi Legacy"
                else -> "Wi-Fi Estándar"
            }
        }
        val freq = connectionInfo.frequency
        val speed = connectionInfo.linkSpeed
        return when {
            freq >= 5925 -> "Wi-Fi 6E (802.11ax)"
            freq >= 4900 -> if (speed > 433) "Wi-Fi 6 (802.11ax)" else "Wi-Fi 5 (802.11ac)"
            else -> "Wi-Fi 4 (802.11n)"
        }
    }

    private fun formatIpAddress(ip: Int): String {
        if (ip == 0) return "0.0.0.0"
        return String.format(
            Locale.US,
            "%d.%d.%d.%d",
            ip and 0xFF,
            (ip shr 8) and 0xFF,
            (ip shr 16) and 0xFF,
            (ip shr 24) and 0xFF
        )
    }
}
