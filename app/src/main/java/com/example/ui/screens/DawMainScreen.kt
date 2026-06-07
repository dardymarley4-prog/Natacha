package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import com.example.audio.*
import com.example.ui.DawViewModel
import com.example.ui.components.*
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DawMainScreen(viewModel: DawViewModel) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val isPlaying by viewModel.isPlaying.collectAsState()
    val isRecordingMic by viewModel.audioRecorder.isRecording.collectAsState()
    val playTimeSec by viewModel.playTimeSec.collectAsState()
    val bpm by viewModel.bpm.collectAsState()
    val currentBar by viewModel.currentBar.collectAsState()

    // Active DSP states
    val autotune by viewModel.autotune.collectAsState()
    val reverb by viewModel.reverb.collectAsState()
    val delay by viewModel.delay.collectAsState()
    val compressor by viewModel.compressor.collectAsState()

    // AI inputs
    val promptInput by viewModel.promptInput.collectAsState()
    val isAiGenerating by viewModel.isAiGenerating.collectAsState()
    val aiLogs by viewModel.aiLogs.collectAsState()
    val showJsonModal by viewModel.showPresetJsonModal.collectAsState()
    val jsonRaw by viewModel.lastAiResponseRaw.collectAsState()

    // Audio stream levels and waveforms
    val liveRmsDb by viewModel.audioRecorder.liveRmsDb.collectAsState()
    val detectedFrequency by viewModel.audioRecorder.detectedFrequency.collectAsState()
    val detectedNote by viewModel.audioRecorder.detectedNote.collectAsState()
    
    val voiceWaveform by viewModel.audioRecorder.waveformBuffer.collectAsState()
    val beatWaveform by viewModel.beatWaveform.collectAsState()
    val backingWaveform by viewModel.backingWaveform.collectAsState()

    // Tab tracking
    var selectedDspTab by remember { mutableStateOf(0) }

    // Permission launcher for Mic Recording
    val recordPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            if (isGranted) {
                viewModel.toggleRecording()
            } else {
                Toast.makeText(context, "Mode simulation activé sans microphone.", Toast.LENGTH_SHORT).show()
                viewModel.toggleRecording()
            }
        }
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = NeonCyan.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.border(1.dp, NeonCyan, RoundedCornerShape(4.dp))
                        ) {
                            Text(
                                text = "NATACHA DAW",
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.5.sp
                                )
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "POCKET STUDIO",
                            color = MutedText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SpaceBlack,
                    titleContentColor = WhitePure
                ),
                actions = {
                    // Show raw configuration button
                    if (jsonRaw.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.toggleJsonModal() },
                            modifier = Modifier.testTag("action_view_json")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Code,
                                contentDescription = "View Preset JSON",
                                tint = NeonCyan
                            )
                        }
                    }
                    
                    // Hardware stats indicators
                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF141A22))
                            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isPlaying || isRecordingMic) SignalGreen else Color.Gray)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "LATENCE: 5.8 ms",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MutedText
                                )
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SpaceBlack)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            
            // ==========================================
            // 1. MASTER CONTROL & CHRONOMETER BAR
            // ==========================================
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CyberGrey),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Timeline Digital Counter Clock
                    Column {
                        Text(
                            text = "POSITION METRIQUE",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = MutedText, letterSpacing = 0.5.sp)
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = currentBar,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = NeonCyan,
                                    fontSize = 24.sp
                                )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "BAR.BEAT.TICK",
                                modifier = Modifier.padding(bottom = 3.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = MutedText)
                            )
                        }
                    }

                    // Playback Interactive Buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Play/Stop button
                        Button(
                            onClick = { viewModel.togglePlay() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isPlaying) NeonPink else NeonCyan
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("btn_play")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = SpaceBlack
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPlaying) "PAUSE" else "PLAY",
                                color = SpaceBlack,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        // Active microphone record button
                        Button(
                            onClick = {
                                if (viewModel.audioRecorder.hasPermission()) {
                                    viewModel.toggleRecording()
                                } else {
                                    recordPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecordingMic) NeonPink else Color(0xFF1E2430)
                            ),
                            border = BorderStroke(1.dp, if (isRecordingMic) NeonPink else Color.White.copy(alpha = 0.1f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("btn_record")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isRecordingMic) Color.White else NeonPink)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRecordingMic) "STOP REC" else "REC VOC",
                                color = if (isRecordingMic) Color.White else MutedText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Divider(color = Color.White.copy(alpha = 0.05f))

                // Transport properties (BPM / Settings)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "TEMP: $bpm BPM",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan
                        ),
                        modifier = Modifier.width(90.dp)
                    )
                    Slider(
                        value = bpm.toFloat(),
                        onValueChange = { viewModel.updateBpm(it.toInt()) },
                        valueRange = 80f..180f,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = NeonCyan,
                            inactiveTrackColor = Color(0xFF1E232E)
                        ),
                        modifier = Modifier.weight(1f).testTag("slider_bpm")
                    )
                }
            }

            // ==========================================
            // 2. MOTEUR D'INTELLIGENCE NATACHA NATIVE
            // ==========================================
            CyberCard(
                glowColor = NeonCyan,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = "AI Action",
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "CONSOLE D'INGÉNIERIE IA NATACHA",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            color = NeonCyan
                        )
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))
                
                Text(
                    text = "Formulez vos requêtes artistiques ou de style d'enregistrement :",
                    style = MaterialTheme.typography.labelSmall.copy(color = MutedText, fontSize = 11.sp),
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                // Cli retro terminal for system outputs
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF06080C))
                        .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(4.dp))
                        .padding(8.dp)
                ) {
                    val listState = rememberScrollState()
                    LaunchedEffect(aiLogs.size) {
                        listState.animateScrollTo(listState.maxValue)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(listState),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        aiLogs.forEach { log ->
                            Text(
                                text = log,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp,
                                    color = if (log.contains("Natacha:")) NeonCyan else if (log.contains("Erreur")) NeonPink else Color(0xFFC0CCD9)
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Text Field Input Prompt Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = { viewModel.setPrompt(it) },
                        placeholder = {
                            Text(
                                "ex: Vibe trap robotique spatial en Ré mineur",
                                fontSize = 11.sp,
                                color = MutedText.copy(alpha = 0.5f)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_prompt_input"),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = Color(0xFF1E232E),
                            focusedContainerColor = Color(0xFF080A0E),
                            unfocusedContainerColor = Color(0xFF040507),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                viewModel.queryNatachaAI()
                            }
                        ),
                        shape = RoundedCornerShape(8.dp)
                    )

                    Button(
                        onClick = {
                            keyboardController?.hide()
                            viewModel.queryNatachaAI()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        enabled = !isAiGenerating,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("btn_ask_natacha")
                    ) {
                        if (isAiGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = SpaceBlack,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Send,
                                contentDescription = "Query",
                                tint = SpaceBlack
                            )
                        }
                    }
                }

                // Quick presets suggestion chips
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val presets = listOf(
                        "TRAP VIBE" to "trap",
                        "GOLD VOCAL" to "studio",
                        "MONSTRE REVERB" to "cathedrale",
                        "STOP FX (BRUT)" to "brut"
                    )
                    items(presets) { (label, key) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF131A24))
                                .clickable {
                                    viewModel.applyLocalPreset(key)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeonCyan
                                )
                            )
                        }
                    }
                }
            }

            // ==========================================
            // 3. MULTIPRE-TRACK MIXING INTERFACE
            // ==========================================
            CyberCard(
                glowColor = NeonPink,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = "Mixer",
                        tint = NeonPink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "CONSOLE DE MIXPAGE MULTIPISTE",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            color = NeonPink
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Track 1: VOCAL (Live Mic Tracking)
                TrackRow(
                    trackName = "VOIX PRINCIPALE",
                    icon = Icons.Default.Mic,
                    waveColor = NeonCyan,
                    waveBuffer = voiceWaveform,
                    volumeValue = viewModel.trackVocalVol.collectAsState().value,
                    onVolumeChange = { viewModel.trackVocalVol.value = it },
                    mutedState = viewModel.trackVocalMuted.collectAsState().value,
                    onMuteToggle = { viewModel.trackVocalMuted.value = !viewModel.trackVocalMuted.value },
                    soloState = viewModel.trackVocalSolo.collectAsState().value,
                    onSoloToggle = { viewModel.trackVocalSolo.value = !viewModel.trackVocalSolo.value },
                    dbLevel = liveRmsDb,
                    extraDisplay = {
                        if (isRecordingMic) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(NeonPink)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "$detectedNote (${detectedFrequency.toInt()}Hz)",
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Text(
                                text = "MICRO ACCES REQUIS",
                                fontSize = 8.sp,
                                color = MutedText
                            )
                        }
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))
                Divider(color = Color.White.copy(alpha = 0.05f))
                Spacer(modifier = Modifier.height(10.dp))

                // Track 2: BEAT TRACK (Instrumental background)
                TrackRow(
                    trackName = "INSTRUMENTAL BEAT",
                    icon = Icons.Default.QueueMusic,
                    waveColor = HotOrange,
                    waveBuffer = beatWaveform,
                    volumeValue = viewModel.trackBeatVol.collectAsState().value,
                    onVolumeChange = { viewModel.trackBeatVol.value = it },
                    mutedState = viewModel.trackBeatMuted.collectAsState().value,
                    onMuteToggle = { viewModel.trackBeatMuted.value = !viewModel.trackBeatMuted.value },
                    soloState = viewModel.trackBeatSolo.collectAsState().value,
                    onSoloToggle = { viewModel.trackBeatSolo.value = !viewModel.trackBeatSolo.value },
                    dbLevel = if (isPlaying && !viewModel.trackBeatMuted.value) (-45f + 40f * viewModel.trackBeatVol.collectAsState().value) else -60f
                )

                Spacer(modifier = Modifier.height(10.dp))
                Divider(color = Color.White.copy(alpha = 0.05f))
                Spacer(modifier = Modifier.height(10.dp))

                // Track 3: BACKING ECHO / FX
                TrackRow(
                    trackName = "ECHO / CHŒUR SYNTH",
                    icon = Icons.Default.CloudQueue,
                    waveColor = NeonPink,
                    waveBuffer = backingWaveform,
                    volumeValue = viewModel.trackBackingVol.collectAsState().value,
                    onVolumeChange = { viewModel.trackBackingVol.value = it },
                    mutedState = viewModel.trackBackingMuted.collectAsState().value,
                    onMuteToggle = { viewModel.trackBackingMuted.value = !viewModel.trackBackingMuted.value },
                    soloState = viewModel.trackBackingSolo.collectAsState().value,
                    onSoloToggle = { viewModel.trackBackingSolo.value = !viewModel.trackBackingSolo.value },
                    dbLevel = if (isPlaying && !viewModel.trackBackingMuted.value) (-45f + 30f * viewModel.trackBackingVol.collectAsState().value) else -60f
                )
            }

            // ==========================================
            // 4. MODULES D'EFFETS DSP EN RACK
            // ==========================================
            CyberCard(
                glowColor = NeonCyan,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Header section
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "DSP rack",
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "RACK D'EFFETS NUMÉRIQUES DSP",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            color = NeonCyan
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Custom Tab buttons for 4 FXs
                TabRow(
                    selectedTabIndex = selectedDspTab,
                    containerColor = Color.Transparent,
                    contentColor = NeonCyan,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[selectedDspTab]),
                            color = NeonCyan
                        )
                    }
                ) {
                    Tab(
                        selected = selectedDspTab == 0,
                        onClick = { selectedDspTab = 0 },
                        text = { Text("AUTOTUNE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if(selectedDspTab==0) NeonCyan else MutedText) }
                    )
                    Tab(
                        selected = selectedDspTab == 1,
                        onClick = { selectedDspTab = 1 },
                        text = { Text("REVERB", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if(selectedDspTab==1) NeonCyan else MutedText) }
                    )
                    Tab(
                        selected = selectedDspTab == 2,
                        onClick = { selectedDspTab = 2 },
                        text = { Text("DELAY", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if(selectedDspTab==2) NeonCyan else MutedText) }
                    )
                    Tab(
                        selected = selectedDspTab == 3,
                        onClick = { selectedDspTab = 3 },
                        text = { Text("COMPRESS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if(selectedDspTab==3) NeonCyan else MutedText) }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // FX Sub-layouts
                when (selectedDspTab) {
                    0 -> AutoTuneLayout(
                        config = autotune,
                        onConfigChange = { viewModel.updateAutotune(it) }
                    )
                    1 -> ReverbLayout(
                        config = reverb,
                        onConfigChange = { viewModel.updateReverb(it) }
                    )
                    2 -> DelayLayout(
                        config = delay,
                        onConfigChange = { viewModel.updateDelay(it) }
                    )
                    3 -> CompressorLayout(
                        config = compressor,
                        onConfigChange = { viewModel.updateCompressor(it) }
                    )
                }
            }
        }
    }

    // Modal popup to view the JSON Preset structure
    if (showJsonModal) {
        Dialog(onDismissRequest = { viewModel.toggleJsonModal() }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .padding(10.dp),
                shape = RoundedCornerShape(12.dp),
                color = CyberGrey,
                border = BorderStroke(1.dp, NeonCyan)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "JSON DU PRESET REÇU",
                            color = NeonCyan,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        IconButton(onClick = { viewModel.toggleJsonModal() }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = MutedText)
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .background(Color(0xFF030406), RoundedCornerShape(4.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Text(
                            text = jsonRaw,
                            color = Color(0xFF00FF66),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.fillMaxWidth().testTag("json_raw_view")
                        )
                    }
                }
            }
        }
    }
}

/**
 * Nested track component displaying names, sliders, mute state and its physical VU decibel indicator
 */
@Composable
fun TrackRow(
    trackName: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    waveColor: Color,
    waveBuffer: FloatArray,
    volumeValue: Float,
    onVolumeChange: (Float) -> Unit,
    mutedState: Boolean,
    onMuteToggle: () -> Unit,
    soloState: Boolean,
    onSoloToggle: () -> Unit,
    dbLevel: Float,
    extraDisplay: @Composable (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = icon, contentDescription = trackName, tint = waveColor, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = trackName,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp
                )
            }
            extraDisplay?.invoke()
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Channel Mute/Solo controls
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (mutedState) NeonPink else Color(0xFF1B222C))
                        .clickable { onMuteToggle() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("M", color = if (mutedState) Color.White else MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }

                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (soloState) SignalGreen else Color(0xFF1B222C))
                        .clickable { onSoloToggle() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("S", color = if (soloState) Color.White else MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Real visual Waveform Renderer
            WaveformScope(
                buffer = waveBuffer,
                isActive = !mutedState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                waveColor = waveColor
            )

            // Dynamic Fader Slider
            LogarithmicFader(
                value = volumeValue,
                onValueChange = onVolumeChange,
                trackColor = waveColor,
                modifier = Modifier
                    .width(110.dp)
                    .testTag("slider_vol_${trackName.lowercase().replace(" ", "_")}")
            )

            // Led Decibel level indicators
            VUMeter(
                dbLevel = dbLevel,
                modifier = Modifier.fillMaxHeight()
            )
        }
    }
}

/**
 * Auto-Tune layout with dial selectors
 */
@Composable
fun AutoTuneLayout(config: AutoTuneConfig, onConfigChange: (AutoTuneConfig) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(
                checked = config.enabled,
                onCheckedChange = { onConfigChange(config.copy(enabled = it)) },
                colors = SwitchDefaults.colors(checkedThumbColor = NeonCyan)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("MODULE ACTIF", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = Color.White))
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            // Tuning Speed (retune speed) knob
            AudioKnob(
                value = config.speed_ms,
                onValueChange = { onConfigChange(config.copy(speed_ms = it)) },
                range = 0f..100f,
                label = "RETUNE SPEED",
                valueDisplay = "${config.speed_ms.toInt()} ms"
            )

            // Scale humanizer knob
            AudioKnob(
                value = config.humanize,
                onValueChange = { onConfigChange(config.copy(humanize = it)) },
                range = 0f..1f,
                label = "HUMANIZE",
                valueDisplay = String.format("%.2f", config.humanize)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Selected Musical key selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("CLEF / SCALE ASSIGNÉE :", style = MaterialTheme.typography.labelSmall.copy(color = MutedText))
            
            val keys = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
            ScrollableRowList(
                items = keys,
                selectedItem = config.key,
                onItemSelected = { onConfigChange(config.copy(key = it)) }
            )

            val scales = listOf("major" to "MAJEUR", "minor" to "MINEUR")
            scales.forEach { (key, display) ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (config.scale == key) NeonCyan else Color(0xFF151922))
                        .clickable { onConfigChange(config.copy(scale = key)) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(display, color = if (config.scale == key) SpaceBlack else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        EquationBlock(
            mathText = "r_yy(τ) = ∑ [x(t) · x(t-τ)]   =>   Phase Vocoder Pitch correction Shift factor s(t) = f_target / f_detected",
            desc = "Calcul d'autocorrélation YIN à pas glissant avec interpolation parabolique pour détection sub-échantillon."
        )
    }
}

/**
 * Reverb configuration panel
 */
@Composable
fun ReverbLayout(config: ReverbConfig, onConfigChange: (ReverbConfig) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(
                checked = config.enabled,
                onCheckedChange = { onConfigChange(config.copy(enabled = it)) },
                colors = SwitchDefaults.colors(checkedThumbColor = NeonCyan)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("MODULE ACTIF", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = Color.White))
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            AudioKnob(
                value = config.room_size,
                onValueChange = { onConfigChange(config.copy(room_size = it)) },
                range = 0f..1f,
                label = "ROOM SIZE",
                valueDisplay = String.format("%.2f", config.room_size),
                glowColor = HotOrange
            )

            AudioKnob(
                value = config.damping,
                onValueChange = { onConfigChange(config.copy(damping = it)) },
                range = 0f..1f,
                label = "DAMPING",
                valueDisplay = String.format("%.2f", config.damping),
                glowColor = HotOrange
            )

            AudioKnob(
                value = config.wet,
                onValueChange = { onConfigChange(config.copy(wet = it)) },
                range = 0f..1f,
                label = "MIX WET/DRY",
                valueDisplay = "${(config.wet * 100).toInt()}%",
                glowColor = HotOrange
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        EquationBlock(
            mathText = "y[n] = x[n] + g · s_out[n - D]   |   Damping Filter: H(z) = (1 - d) / (1 - d · z⁻¹)",
            desc = "Réseau de lignes de Retard (Feedback Delay Network) à 8 structures interconnectées orthogonales (Schroeder reverb)."
        )
    }
}

/**
 * Delay Layout configuration
 */
@Composable
fun DelayLayout(config: DelayConfig, onConfigChange: (DelayConfig) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(
                checked = config.enabled,
                onCheckedChange = { onConfigChange(config.copy(enabled = it)) },
                colors = SwitchDefaults.colors(checkedThumbColor = NeonCyan)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("MODULE ACTIF", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = Color.White))
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            AudioKnob(
                value = config.time_ms.toFloat(),
                onValueChange = { onConfigChange(config.copy(time_ms = it.toInt())) },
                range = 50f..1000f,
                label = "DELAY TIME",
                valueDisplay = "${config.time_ms} ms",
                glowColor = NeonPink
            )

            AudioKnob(
                value = config.feedback,
                onValueChange = { onConfigChange(config.copy(feedback = it)) },
                range = 0f..0.95f,
                label = "FEEDBACK",
                valueDisplay = "${(config.feedback * 100).toInt()}%",
                glowColor = NeonPink
            )

            AudioKnob(
                value = config.wet,
                onValueChange = { onConfigChange(config.copy(wet = it)) },
                range = 0f..1f,
                label = "MIX WET/DRY",
                valueDisplay = "${(config.wet * 100).toInt()}%",
                glowColor = NeonPink
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        EquationBlock(
            mathText = "Ping-Pong Path: Left[n] = x_L[n] + g · Right[n - D] | Right[n] = x_R[n] + g · Left[n - D]",
            desc = "Ligne de retard avec interpolation fractionnaire d'échantillons pour modulation du timing sans artefacts."
        )
    }
}

/**
 * Compressor configuration
 */
@Composable
fun CompressorLayout(config: CompressorConfig, onConfigChange: (CompressorConfig) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(
                checked = config.enabled,
                onCheckedChange = { onConfigChange(config.copy(enabled = it)) },
                colors = SwitchDefaults.colors(checkedThumbColor = NeonCyan)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("MODULE ACTIF", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = Color.White))
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            AudioKnob(
                value = config.threshold_db,
                onValueChange = { onConfigChange(config.copy(threshold_db = it)) },
                range = -40f..0f,
                label = "THRESHOLD",
                valueDisplay = String.format("%.1f dB", config.threshold_db),
                glowColor = SignalGreen
            )

            AudioKnob(
                value = config.ratio,
                onValueChange = { onConfigChange(config.copy(ratio = it)) },
                range = 1f..20f,
                label = "RATIO",
                valueDisplay = String.format("%.1f : 1", config.ratio),
                glowColor = SignalGreen
            )

            AudioKnob(
                value = config.attack_ms,
                onValueChange = { onConfigChange(config.copy(attack_ms = it)) },
                range = 0.1f..100f,
                label = "ATTACK",
                valueDisplay = String.format("%.1f ms", config.attack_ms),
                glowColor = SignalGreen
            )

            AudioKnob(
                value = config.makeup_gain_db,
                onValueChange = { onConfigChange(config.copy(makeup_gain_db = it)) },
                range = 0f..12f,
                label = "MAKEUP GAIN",
                valueDisplay = String.format("%.1f dB", config.makeup_gain_db),
                glowColor = SignalGreen
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        EquationBlock(
            mathText = "Level Detection X_dB = 20 · log10(Y_rms) => Gain Reduction G_R(dB) = (X_dB - T) · (1/R - 1) if X_dB > T else 0",
            desc = "Compresseur à détection RMS à double enveloppe d'intégration (Attack/Release) avec lissage adaptatif des transitoires."
        )
    }
}

/**
 * Scrollable musical keys helper row
 */
@Composable
fun ScrollableRowList(
    items: List<String>,
    selectedItem: String,
    onItemSelected: (String) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .width(130.dp)
            .height(34.dp)
            .background(Color(0xFF07090C), RoundedCornerShape(4.dp))
            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(4.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(items) { item ->
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(26.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (selectedItem == item) NeonCyan else Color.Transparent)
                    .clickable { onItemSelected(item) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item,
                    color = if (selectedItem == item) SpaceBlack else Color.White,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Technical mathematical layout box
 */
@Composable
fun EquationBlock(mathText: String, desc: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF040608))
            .border(1.dp, Color.White.copy(alpha = 0.04f), RoundedCornerShape(4.dp))
            .padding(8.dp)
    ) {
        Column {
            Text(
                text = "LOGIQUE MATHÉMATIQUE DSP :",
                fontSize = 8.sp,
                color = MutedText,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = mathText,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = SignalGreen,
                fontWeight = FontWeight.Bold,
                lineHeight = 12.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = desc,
                fontSize = 9.sp,
                color = MutedText,
                lineHeight = 11.sp
            )
        }
    }
}
