package com.aplicationn.testwifi

import android.content.Context
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import kotlin.math.abs

object ChannelAnalyzer {

    fun analyzeChannels(context: Context): ChannelAnalysisResult {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return ChannelAnalysisResult(
                recommendationReason2Ghz = "Servicio de Wi-Fi no disponible",
                recommendationReason5Ghz = "Servicio de Wi-Fi no disponible"
            )

        @Suppress("DEPRECATION")
        val scanResults: List<ScanResult> = try {
            wifiManager.scanResults ?: emptyList()
        } catch (e: SecurityException) {
            emptyList()
        }

        if (scanResults.isEmpty()) {
            return ChannelAnalysisResult(
                recommendationReason2Ghz = "Otorga permiso de ubicación para escanear redes cercanas",
                recommendationReason5Ghz = "Otorga permiso de ubicación para escanear redes cercanas"
            )
        }

        val scannedNetworks = scanResults.mapNotNull { result ->
            val ssid = if (result.SSID.isNull_or_empty()) "Red Oculta" else result.SSID
            val frequency = result.frequency
            val channel = calculateChannel(frequency)
            if (channel == 0) return@mapNotNull null

            val band = if (frequency >= 4900) "5 GHz" else "2.4 GHz"
            ScannedNetwork(
                ssid = ssid,
                bssid = result.BSSID ?: "00:00:00:00:00:00",
                rssiDbm = result.level,
                frequencyMhz = frequency,
                channel = channel,
                band = band
            )
        }

        val net2Ghz = scannedNetworks.filter { it.band == "2.4 GHz" }
        val net5Ghz = scannedNetworks.filter { it.band == "5 GHz" }

        // --- 2.4 GHz Analysis ---
        val std2GhzChannels = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13)
        val occupancy2Ghz = std2GhzChannels.map { ch ->
            val onCh = net2Ghz.filter { it.channel == ch }
            val avgRssi = if (onCh.isNotEmpty()) onCh.map { it.rssiDbm }.average().toInt() else -100
            val congestion = when {
                onCh.size >= 4 -> CongestionLevel.ALTA
                onCh.size in 2..3 -> CongestionLevel.MEDIA
                else -> CongestionLevel.BAJA
            }
            ChannelOccupancy(
                channel = ch,
                band = "2.4 GHz",
                networksCount = onCh.size,
                avgRssiDbm = avgRssi,
                congestionLevel = congestion,
                networks = onCh
            )
        }

        // Evaluate primary non-overlapping 2.4 GHz channels: 1, 6, 11
        val primary2Ghz = listOf(1, 6, 11)
        val best2Ghz = primary2Ghz.minByOrNull { primaryCh ->
            // Weighted interference from same channel and adjacent channels
            net2Ghz.sumOf { net ->
                val diff = abs(net.channel - primaryCh)
                when {
                    diff == 0 -> 3 // Direct co-channel interference
                    diff <= 2 -> 2 // Heavy adjacent interference
                    diff <= 4 -> 1 // Light adjacent interference
                    else -> 0
                }
            }
        } ?: 1

        val netCount2GhzOnBest = net2Ghz.count { abs(it.channel - best2Ghz) <= 2 }
        val reason2Ghz = if (netCount2GhzOnBest == 0) {
            "Canal $best2Ghz totalmente libre y sin interferencias"
        } else {
            "Canal $best2Ghz recomendado (menor saturación: $netCount2GhzOnBest redes cerca)"
        }

        // --- 5 GHz Analysis ---
        val std5GhzChannels = listOf(36, 40, 44, 48, 149, 153, 157, 161)
        val occupancy5Ghz = std5GhzChannels.map { ch ->
            val onCh = net5Ghz.filter { it.channel == ch }
            val avgRssi = if (onCh.isNotEmpty()) onCh.map { it.rssiDbm }.average().toInt() else -100
            val congestion = when {
                onCh.size >= 3 -> CongestionLevel.ALTA
                onCh.size in 1..2 -> CongestionLevel.MEDIA
                else -> CongestionLevel.BAJA
            }
            ChannelOccupancy(
                channel = ch,
                band = "5 GHz",
                networksCount = onCh.size,
                avgRssiDbm = avgRssi,
                congestionLevel = congestion,
                networks = onCh
            )
        }

        val best5Ghz = std5GhzChannels.minByOrNull { ch ->
            net5Ghz.count { it.channel == ch }
        } ?: 36

        val netCount5GhzOnBest = net5Ghz.count { it.channel == best5Ghz }
        val reason5Ghz = if (netCount5GhzOnBest == 0) {
            "Canal $best5Ghz (5 GHz) libre sin interferencias"
        } else {
            "Canal $best5Ghz (5 GHz) recomendado ($netCount5GhzOnBest redes cerca)"
        }

        return ChannelAnalysisResult(
            list2GhzChannels = occupancy2Ghz,
            list5GhzChannels = occupancy5Ghz,
            best2GhzChannel = best2Ghz,
            best5GhzChannel = best5Ghz,
            recommendationReason2Ghz = reason2Ghz,
            recommendationReason5Ghz = reason5Ghz,
            totalNetworksFound = scannedNetworks.size
        )
    }

    private fun calculateChannel(freqMhz: Int): Int {
        return when {
            freqMhz == 2484 -> 14
            freqMhz in 2412..2472 -> (freqMhz - 2407) / 5
            freqMhz in 5170..5825 -> (freqMhz - 5000) / 5
            freqMhz in 5955..7115 -> (freqMhz - 5950) / 5
            else -> 0
        }
    }

    private fun String?.isNull_or_empty(): Boolean = this.isNullOrEmpty()
}
