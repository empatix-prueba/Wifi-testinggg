package com.aplicationn.testwifi

import android.Manifest
import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedTestScreen(
    viewModel: SpeedTestViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val channelState by viewModel.channelState.collectAsState()

    var selectedTabIndex by remember { mutableIntStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.updateWifiInfo(context)
        viewModel.scanChannels(context)
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
        viewModel.updateWifiInfo(context)
        viewModel.scanChannels(context)
    }

    // Auto-refresh spectrum graph & channels live every 3.5 seconds when viewing tab 1 or 2
    LaunchedEffect(selectedTabIndex) {
        if (selectedTabIndex == 1 || selectedTabIndex == 2) {
            while (isActive) {
                viewModel.scanChannels(context)
                delay(3500)
            }
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "WI-FI Testingg",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        IconButton(onClick = {
                            viewModel.updateWifiInfo(context)
                            viewModel.scanChannels(context)
                        }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Actualizar datos Wi-Fi"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                TabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Tab(
                        selected = selectedTabIndex == 0,
                        onClick = { selectedTabIndex = 0 },
                        text = { Text("Velocidad", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.Speed, contentDescription = null) }
                    )
                    Tab(
                        selected = selectedTabIndex == 1,
                        onClick = {
                            selectedTabIndex = 1
                            viewModel.scanChannels(context)
                        },
                        text = { Text("Canales", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.CellTower, contentDescription = null) }
                    )
                    Tab(
                        selected = selectedTabIndex == 2,
                        onClick = {
                            selectedTabIndex = 2
                            viewModel.scanChannels(context)
                        },
                        text = { Text("Gráfico", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.ShowChart, contentDescription = null) }
                    )
                    Tab(
                        selected = selectedTabIndex == 3,
                        onClick = { selectedTabIndex = 3 },
                        text = { Text("Privacidad", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.Security, contentDescription = null) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            when (selectedTabIndex) {
                0 -> SpeedTestTabContent(
                    uiState = uiState,
                    onStartTest = { viewModel.startSpeedTest(context) }
                )
                1 -> ChannelAnalyzerTabContent(
                    channelState = channelState,
                    onRefresh = { viewModel.scanChannels(context) }
                )
                2 -> SpectrumGraphTabContent(
                    channelState = channelState,
                    onRefresh = { viewModel.scanChannels(context) }
                )
                3 -> PrivacyPolicyTabContent()
            }
        }
    }
}

@Composable
fun SpeedTestTabContent(
    uiState: SpeedTestUiState,
    onStartTest: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        WifiDetailsCard(wifiInfo = uiState.wifiInfo)

        SpeedometerGauge(
            speedMbps = uiState.gaugeSpeedMbps,
            stage = uiState.stage,
            progress = uiState.progress
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricResultCard(
                title = "Descarga",
                value = uiState.downloadSpeedMbps?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                unit = "Mbps",
                icon = Icons.Default.ArrowDownward,
                iconColor = Color(0xFF00E676),
                modifier = Modifier.weight(1f)
            )

            MetricResultCard(
                title = "Subida",
                value = uiState.uploadSpeedMbps?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                unit = "Mbps",
                icon = Icons.Default.ArrowUpward,
                iconColor = Color(0xFF2979FF),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SmallMetricCard(
                title = "Ping",
                value = uiState.pingMs?.let { "$it ms" } ?: "--",
                modifier = Modifier.weight(1f)
            )
            SmallMetricCard(
                title = "Jitter",
                value = uiState.jitterMs?.let { "$it ms" } ?: "--",
                modifier = Modifier.weight(1f)
            )
        }

        if (uiState.stage == TestStage.FINISHED) {
            QualityAssessmentCard(
                downloadMbps = uiState.downloadSpeedMbps ?: 0f,
                uploadMbps = uiState.uploadSpeedMbps ?: 0f,
                pingMs = uiState.pingMs ?: 999
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        val isTesting = (uiState.stage == TestStage.PING ||
                uiState.stage == TestStage.DOWNLOAD ||
                uiState.stage == TestStage.UPLOAD)

        Button(
            onClick = onStartTest,
            enabled = !isTesting,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            if (isTesting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(text = "Analizando Red...", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            } else {
                Text(
                    text = if (uiState.stage == TestStage.FINISHED) "Repetir Prueba" else "Iniciar Test de Velocidad",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun ChannelAnalyzerTabContent(
    channelState: ChannelAnalysisResult,
    onRefresh: () -> Unit
) {
    var selectedBandFilter by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Canales Libres Recomendados",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Banda 2.4 GHz",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = channelState.recommendationReason2Ghz,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Badge(
                        containerColor = Color(0xFF00E676),
                        contentColor = Color.Black,
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Text(
                            text = "Canal ${channelState.best2GhzChannel}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Banda 5 GHz",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = channelState.recommendationReason5Ghz,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Badge(
                        containerColor = Color(0xFF00B0FF),
                        contentColor = Color.White,
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Text(
                            text = "Canal ${channelState.best5GhzChannel}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth()
        ) {
            SegmentedButton(
                selected = selectedBandFilter == 0,
                onClick = { selectedBandFilter = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
            ) {
                Text(text = "2.4 GHz (${channelState.list2GhzChannels.sumOf { it.networksCount }} redes)")
            }
            SegmentedButton(
                selected = selectedBandFilter == 1,
                onClick = { selectedBandFilter = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
            ) {
                Text(text = "5 GHz (${channelState.list5GhzChannels.sumOf { it.networksCount }} redes)")
            }
        }

        val activeChannelList = if (selectedBandFilter == 0) channelState.list2GhzChannels else channelState.list5GhzChannels

        if (activeChannelList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No se encontraron redes en esta banda.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            activeChannelList.forEach { occupancy ->
                ChannelOccupancyCard(occupancy = occupancy)
            }
        }
    }
}

@Composable
fun SpectrumGraphTabContent(
    channelState: ChannelAnalysisResult,
    onRefresh: () -> Unit
) {
    var selectedBandFilter by remember { mutableIntStateOf(0) }

    val networksIn2Ghz = channelState.list2GhzChannels.flatMap { it.networks }.distinctBy { it.bssid }
    val networksIn5Ghz = channelState.list5GhzChannels.flatMap { it.networks }.distinctBy { it.bssid }

    val activeNetworks = if (selectedBandFilter == 0) networksIn2Ghz else networksIn5Ghz

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth()
        ) {
            SegmentedButton(
                selected = selectedBandFilter == 0,
                onClick = { selectedBandFilter = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
            ) {
                Text(text = "Gráfico 2.4 GHz")
            }
            SegmentedButton(
                selected = selectedBandFilter == 1,
                onClick = { selectedBandFilter = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
            ) {
                Text(text = "Gráfico 5 GHz")
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF111827)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedBandFilter == 0) "Gráfico 2.4 GHz (En Vivo)" else "Gráfico 5 GHz (En Vivo)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Badge(
                        containerColor = Color(0xFF00E676).copy(alpha = 0.2f),
                        contentColor = Color(0xFF00E676)
                    ) {
                        Text(
                            text = "● En Vivo",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                WifiSpectrumCanvas(
                    is2Ghz = selectedBandFilter == 0,
                    networks = activeNetworks,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                )
            }
        }

        if (activeNetworks.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Redes Detectadas (${activeNetworks.size})",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )

                    activeNetworks.forEach { net ->
                        val netColor = getNetworkColor(net.bssid)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(netColor)
                            )
                            Text(
                                text = net.ssid,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Canal ${net.channel} (${net.rssiDbm} dBm)",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WifiSpectrumCanvas(
    is2Ghz: Boolean,
    networks: List<ScannedNetwork>,
    modifier: Modifier = Modifier
) {
    val channelsList = if (is2Ghz) {
        listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14)
    } else {
        listOf(36, 40, 44, 48, 52, 56, 60, 64, 100, 116, 132, 149, 165)
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        val paddingLeft = 45.dp.toPx()
        val paddingBottom = 28.dp.toPx()
        val paddingTop = 15.dp.toPx()
        val paddingRight = 15.dp.toPx()

        val chartWidth = width - paddingLeft - paddingRight
        val chartHeight = height - paddingTop - paddingBottom

        val minRssi = -100f
        val maxRssi = -20f

        val ySteps = listOf(-20, -40, -60, -80, -100)
        ySteps.forEach { rssi ->
            val normY = (maxRssi - rssi) / (maxRssi - minRssi)
            val y = paddingTop + (normY * chartHeight)

            drawLine(
                color = Color.Gray.copy(alpha = 0.25f),
                start = Offset(paddingLeft, y),
                end = Offset(width - paddingRight, y),
                strokeWidth = 1.dp.toPx()
            )

            drawContext.canvas.nativeCanvas.apply {
                val paint = Paint().apply {
                    color = android.graphics.Color.GRAY
                    textSize = 10.sp.toPx()
                    textAlign = Paint.Align.RIGHT
                }
                drawText("$rssi", paddingLeft - 8.dp.toPx(), y + 4.dp.toPx(), paint)
            }
        }

        val channelSpacing = chartWidth / (channelsList.size - 1).coerceAtLeast(1)

        channelsList.forEachIndexed { index, ch ->
            val x = paddingLeft + (index * channelSpacing)

            drawLine(
                color = Color.Gray.copy(alpha = 0.15f),
                start = Offset(x, paddingTop),
                end = Offset(x, height - paddingBottom),
                strokeWidth = 1.dp.toPx()
            )

            drawContext.canvas.nativeCanvas.apply {
                val paint = Paint().apply {
                    color = android.graphics.Color.LTGRAY
                    textSize = 10.sp.toPx()
                    textAlign = Paint.Align.CENTER
                }
                drawText("$ch", x, height - 6.dp.toPx(), paint)
            }
        }

        fun getXForChannel(ch: Float): Float {
            if (channelsList.isEmpty()) return paddingLeft
            if (is2Ghz) {
                val normX = ((ch - 1f) / 13f).coerceIn(0f, 1f)
                return paddingLeft + (normX * chartWidth)
            } else {
                val first = channelsList.first().toFloat()
                val last = channelsList.last().toFloat()
                val normX = ((ch - first) / (last - first)).coerceIn(0f, 1f)
                return paddingLeft + (normX * chartWidth)
            }
        }

        fun getYForRssi(rssiDbm: Float): Float {
            val clampedRssi = rssiDbm.coerceIn(minRssi, maxRssi)
            val normY = (maxRssi - clampedRssi) / (maxRssi - minRssi)
            return paddingTop + (normY * chartHeight)
        }

        val yBase = getYForRssi(-100f)

        networks.forEach { net ->
            val color = getNetworkColor(net.bssid)
            val channelCenter = net.channel.toFloat()
            val peakRssi = net.rssiDbm.toFloat()

            val channelSpan = if (is2Ghz) 2.2f else 3.5f

            val xCenter = getXForChannel(channelCenter)
            val xLeft = getXForChannel(channelCenter - channelSpan)
            val xRight = getXForChannel(channelCenter + channelSpan)
            val yPeak = getYForRssi(peakRssi)

            val curvePath = Path().apply {
                moveTo(xLeft, yBase)
                cubicTo(
                    xLeft + (xCenter - xLeft) * 0.45f, yPeak,
                    xCenter + (xRight - xCenter) * 0.55f, yPeak,
                    xRight, yBase
                )
                lineTo(xLeft, yBase)
                close()
            }

            drawPath(
                path = curvePath,
                color = color.copy(alpha = 0.35f)
            )

            drawPath(
                path = curvePath,
                color = color,
                style = Stroke(width = 2.dp.toPx())
            )

            drawContext.canvas.nativeCanvas.apply {
                val paint = Paint().apply {
                    this.color = color.hashCode()
                    textSize = 10.sp.toPx()
                    isFakeBoldText = true
                    textAlign = Paint.Align.CENTER
                }
                val labelY = (yPeak - 6.dp.toPx()).coerceAtLeast(paddingTop)
                drawText(net.ssid, xCenter, labelY, paint)
            }
        }
    }
}

fun getNetworkColor(bssid: String): Color {
    val colors = listOf(
        Color(0xFFFF1744),
        Color(0xFF00E676),
        Color(0xFF00B0FF),
        Color(0xFFFFD600),
        Color(0xFFD500F9),
        Color(0xFFFF6D00),
        Color(0xFF1DE9B6),
        Color(0xFF651FFF)
    )
    val hash = abs(bssid.hashCode())
    return colors[hash % colors.size]
}

@Composable
fun PrivacyPolicyTabContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Política de Privacidad",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "WI-FI Testingg App",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f))

                PrivacySection(
                    title = "1. Compromiso de Privacidad",
                    content = "En WI-FI Testingg nos tomamos muy en serio la privacidad de los usuarios. Esta aplicación no recopila, vende ni rastrea información personal de ningún tipo."
                )

                PrivacySection(
                    title = "2. Permiso de Ubicación (Location)",
                    content = "Android requiere permisos de Ubicación (ACCESS_FINE_LOCATION) para poder leer el nombre de la red Wi-Fi (SSID) y realizar el escaneo de canales Wi-Fi cercanos. Este permiso se utiliza EXCLUSIVAMENTE de forma local en el dispositivo. En ningún momento se rastrea, guarda ni envía tu ubicación física a servidores externos."
                )

                PrivacySection(
                    title = "3. Pruebas de Velocidad de Internet",
                    content = "Las pruebas de velocidad (Ping, Descarga y Subida) realizan peticiones HTTP seguras a los servidores globales de la red Cloudflare CDN (speed.cloudflare.com). Ninguna información personal o de identificación del usuario es transmitida en estos análisis."
                )

                PrivacySection(
                    title = "4. Permisos de Red y Wi-Fi",
                    content = "La aplicación utiliza permisos estándar de red (INTERNET, ACCESS_WIFI_STATE, CHANGE_WIFI_STATE) únicamente para medir la potencia del router, la frecuencia en MHz y diagnosticar el rendimiento de la conexión."
                )

                PrivacySection(
                    title = "5. Contacto y Soporte",
                    content = "Si tienes dudas o preguntas sobre el funcionamiento de WI-FI Testingg, puedes contactarnos directamente."
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Última actualización: 2026 • WI-FI Testingg",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun PrivacySection(title: String, content: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = content,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun ChannelOccupancyCard(occupancy: ChannelOccupancy) {
    val (statusText, badgeColor) = when (occupancy.congestionLevel) {
        CongestionLevel.BAJA -> "Libre / Poco usado" to Color(0xFF00E676)
        CongestionLevel.MEDIA -> "Uso Moderado" to Color(0xFFFFD600)
        CongestionLevel.ALTA -> "Saturado" to Color(0xFFFF1744)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${occupancy.channel}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Canal ${occupancy.channel}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Badge(
                    containerColor = badgeColor.copy(alpha = 0.2f),
                    contentColor = badgeColor
                ) {
                    Text(
                        text = statusText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            if (occupancy.networks.isNotEmpty()) {
                Column(
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    occupancy.networks.forEach { net ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "• ${net.ssid}",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${net.rssiDbm} dBm",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "Sin redes ocupando este canal",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }
    }
}

@Composable
fun SpeedometerGauge(
    speedMbps: Float,
    stage: TestStage,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val animatedSpeed by animateFloatAsState(
        targetValue = speedMbps,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "gaugeSpeed"
    )

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 300),
        label = "testProgress"
    )

    val sweepAngle = 240f
    val startAngle = 150f

    val maxSpeed = 1000f
    val normalizedSpeed = if (animatedSpeed <= 0f) 0f else {
        (log10(1f + animatedSpeed) / log10(1f + maxSpeed)).coerceIn(0f, 1f)
    }
    val currentAngle = normalizedSpeed * sweepAngle

    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(260.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(210.dp)) {
                val strokeWidth = 18.dp.toPx()
                val radius = (size.minDimension - strokeWidth) / 2
                val center = Offset(size.width / 2, size.height / 2)

                if (animatedProgress > 0f) {
                    drawArc(
                        color = Color(0x3300E676),
                        startAngle = -90f,
                        sweepAngle = animatedProgress * 360f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius - 8.dp.toPx(), center.y - radius - 8.dp.toPx()),
                        size = Size((radius + 8.dp.toPx()) * 2, (radius + 8.dp.toPx()) * 2),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                drawArc(
                    color = Color.LightGray.copy(alpha = 0.3f),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                if (currentAngle > 0f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color(0xFF00E676),
                                Color(0xFF00B0FF),
                                Color(0xFF651FFF)
                            )
                        ),
                        startAngle = startAngle,
                        sweepAngle = currentAngle,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2, radius * 2),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                val tickCount = 10
                for (i in 0..tickCount) {
                    val angleDeg = startAngle + (i.toFloat() / tickCount) * sweepAngle
                    val angleRad = Math.toRadians(angleDeg.toDouble())
                    val innerR = radius - strokeWidth / 2 - 8.dp.toPx()
                    val outerR = radius - strokeWidth / 2 - 2.dp.toPx()

                    val startPt = Offset(
                        (center.x + innerR * cos(angleRad)).toFloat(),
                        (center.y + innerR * sin(angleRad)).toFloat()
                    )
                    val endPt = Offset(
                        (center.x + outerR * cos(angleRad)).toFloat(),
                        (center.y + outerR * sin(angleRad)).toFloat()
                    )

                    drawLine(
                        color = Color.Gray.copy(alpha = 0.5f),
                        start = startPt,
                        end = endPt,
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val stageText = when (stage) {
                    TestStage.IDLE -> "Listo"
                    TestStage.PING -> "Midiendo Latencia..."
                    TestStage.DOWNLOAD -> "Midiendo Descarga..."
                    TestStage.UPLOAD -> "Midiendo Subida..."
                    TestStage.FINISHED -> "Completado"
                    TestStage.ERROR -> "Error"
                }

                Text(
                    text = stageText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = String.format(Locale.US, "%.1f", animatedSpeed),
                    fontSize = 46.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "Mbps",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun WifiDetailsCard(wifiInfo: WifiInfoData) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = wifiInfo.ssid,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = wifiInfo.wifiStandardLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                InfoTag(
                    label = "CANAL",
                    value = wifiInfo.channelLabel
                )
                InfoTag(
                    label = "FRECUENCIA",
                    value = "${wifiInfo.frequencyMhz} MHz"
                )
                InfoTag(
                    label = "SEÑAL",
                    value = "${wifiInfo.signalPercent}% (${wifiInfo.rssiDbm} dBm)"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                InfoTag(
                    label = "ENLACE ROUTER",
                    value = "${wifiInfo.linkSpeedMbps} Mbps"
                )
                InfoTag(
                    label = "DIRECCIÓN IP",
                    value = wifiInfo.ipAddress
                )
            }
        }
    }
}

@Composable
fun InfoTag(label: String, value: String) {
    Column {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun QualityAssessmentCard(
    downloadMbps: Float,
    uploadMbps: Float,
    pingMs: Int
) {
    val streamingQuality = when {
        downloadMbps >= 25f -> "Excelente (4K Ultra HD)"
        downloadMbps >= 10f -> "Buena (Full HD 1080p)"
        else -> "Básica (HD 720p)"
    }

    val gamingQuality = when {
        pingMs < 30 -> "Excelente (Ping ultrabajo)"
        pingMs < 60 -> "Aceptable para juegos"
        else -> "Latencia alta (Posible Lag)"
    }

    val callsQuality = when {
        downloadMbps >= 5f && uploadMbps >= 3f && pingMs < 80 -> "Excelente (HD Vídeo)"
        else -> "Regular (Llamadas de voz)"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Diagnóstico de Uso",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "🎬 Streaming: ", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(text = streamingQuality, fontSize = 13.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "🎮 Juegos en Línea: ", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(text = gamingQuality, fontSize = 13.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "📞 Videollamadas: ", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(text = callsQuality, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun MetricResultCard(
    title: String,
    value: String,
    unit: String,
    icon: ImageVector,
    iconColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = value,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = unit,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }
    }
}

@Composable
fun SmallMetricCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
    }
}
