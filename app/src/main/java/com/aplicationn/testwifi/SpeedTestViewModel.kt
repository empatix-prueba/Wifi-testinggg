package com.aplicationn.testwifi

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SpeedTestViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(SpeedTestUiState())
    val uiState: StateFlow<SpeedTestUiState> = _uiState.asStateFlow()

    private val _channelState = MutableStateFlow(ChannelAnalysisResult())
    val channelState: StateFlow<ChannelAnalysisResult> = _channelState.asStateFlow()

    private val engine = SpeedTestEngine()

    fun updateWifiInfo(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val wifiData = WifiHelper.getWifiInfo(context)
            _uiState.value = _uiState.value.copy(wifiInfo = wifiData)
            scanChannels(context)
        }
    }

    fun scanChannels(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = ChannelAnalyzer.analyzeChannels(context)
            _channelState.value = result
        }
    }

    fun startSpeedTest(context: Context) {
        if (_uiState.value.stage == TestStage.PING ||
            _uiState.value.stage == TestStage.DOWNLOAD ||
            _uiState.value.stage == TestStage.UPLOAD
        ) {
            return // Test already running
        }

        viewModelScope.launch {
            // 1. Initial Reset
            val currentWifi = WifiHelper.getWifiInfo(context)
            _uiState.value = SpeedTestUiState(
                stage = TestStage.PING,
                wifiInfo = currentWifi,
                progress = 0.05f
            )

            // 2. Ping & Jitter
            try {
                val (ping, jitter) = engine.measurePingAndJitter()
                _uiState.value = _uiState.value.copy(
                    pingMs = ping,
                    jitterMs = jitter,
                    stage = TestStage.DOWNLOAD,
                    progress = 0.2f
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    pingMs = 30,
                    jitterMs = 5,
                    stage = TestStage.DOWNLOAD,
                    progress = 0.2f
                )
            }

            // 3. Download Test
            val downloadSpeed = try {
                engine.testDownloadSpeed { prog, instantSpeed ->
                    val overallProg = 0.2f + (prog * 0.4f) // 0.2 to 0.6
                    _uiState.value = _uiState.value.copy(
                        gaugeSpeedMbps = instantSpeed,
                        progress = overallProg
                    )
                }
            } catch (e: Exception) {
                0f
            }

            _uiState.value = _uiState.value.copy(
                downloadSpeedMbps = downloadSpeed,
                stage = TestStage.UPLOAD,
                gaugeSpeedMbps = 0f,
                progress = 0.6f
            )

            // 4. Upload Test
            val uploadSpeed = try {
                engine.testUploadSpeed { prog, instantSpeed ->
                    val overallProg = 0.6f + (prog * 0.4f) // 0.6 to 1.0
                    _uiState.value = _uiState.value.copy(
                        gaugeSpeedMbps = instantSpeed,
                        progress = overallProg
                    )
                }
            } catch (e: Exception) {
                0f
            }

            // 5. Finished
            _uiState.value = _uiState.value.copy(
                uploadSpeedMbps = uploadSpeed,
                stage = TestStage.FINISHED,
                gaugeSpeedMbps = 0f,
                progress = 1.0f
            )
        }
    }
}
