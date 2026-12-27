package com.lucastestlab.pagerapp.ui

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Card
import androidx.compose.material.Icon
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Surface
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lucastestlab.pagerapp.model.DeviceRole
import com.lucastestlab.pagerapp.model.PagerTask
import com.lucastestlab.pagerapp.model.ReactionStatus
import com.lucastestlab.pagerapp.model.TaskPriority
import com.lucastestlab.pagerapp.network.ClientConnectionState
import com.lucastestlab.pagerapp.ui.theme.PagerPalette
import com.lucastestlab.pagerapp.viewmodel.PagerAppUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PagerScreen(
    state: PagerAppUiState,
    onSwitchRole: (DeviceRole) -> Unit,
    onConnectToHub: (String, Int) -> Unit,
    onDisconnect: () -> Unit,
    onUpdateProfile: (String, String?) -> Unit,
    onUpdateAlertSettings: (Boolean, Boolean, Boolean) -> Unit,
    onTestAlert: () -> Unit,
    onDismissActiveAlert: () -> Unit,
    onReactToTask: (String, ReactionStatus, String) -> Unit,
    onClearInbox: () -> Unit
) {
    // Tekstfelter starter tomme eller afspejler kun det brugeren eksplicit har gemt
    var nameInput by rememberSaveable { mutableStateOf(state.pagerDisplayName) }
    var ipInput by rememberSaveable { mutableStateOf(state.manualHubIp) }
    var initializedFields by rememberSaveable { mutableStateOf(false) }
    var showConnectionPanel by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(state.isInitialized) {
        if (state.isInitialized && !initializedFields) {
            nameInput = state.pagerDisplayName
            ipInput = state.manualHubIp
            initializedFields = true
        }
    }

    val activeAlertTask = state.pagerInbox.find { it.id == state.activeAlertTaskId }
    val listState = rememberLazyListState()

    LaunchedEffect(state.activeAlertTaskId) {
        if (state.activeAlertTaskId != null) {
            listState.animateScrollToItem(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PagerPalette.Background)
    ) {
        PagerTopBar(
            connectionState = state.connectionState,
            connectedHubLabel = state.connectedHubLabel,
            onSwitchToHub = { onSwitchRole(DeviceRole.HUB) }
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeAlertTask != null) {
                item(key = "active_alert_${activeAlertTask.id}") {
                    ActivePagerAlertCard(
                        task = activeAlertTask,
                        visualFlashEnabled = state.alertSettings.visualFlashEnabled,
                        isQuietDevMode = state.alertSettings.isQuietDevMode,
                        onReact = { status, note -> onReactToTask(activeAlertTask.id, status, note) },
                        onSilence = onDismissActiveAlert
                    )
                }
            }

            item(key = "dev_alert_card") {
                AlertModeCard(
                    soundEnabled = state.alertSettings.soundEnabled,
                    vibrationEnabled = state.alertSettings.vibrationEnabled,
                    visualFlashEnabled = state.alertSettings.visualFlashEnabled,
                    onUpdateSettings = onUpdateAlertSettings,
                    onTestAlert = onTestAlert
                )
            }

            item(key = "connection_profile_card") {
                ConnectionAndProfileCard(
                    state = state,
                    expanded = showConnectionPanel,
                    onToggleExpanded = { showConnectionPanel = !showConnectionPanel },
                    nameInput = nameInput,
                    onNameChange = { nameInput = it },
                    ipInput = ipInput,
                    onIpChange = { ipInput = it },
                    onSaveProfile = { onUpdateProfile(nameInput, state.pagerGroupId) },
                    onSelectGroup = { newGroupId -> onUpdateProfile(nameInput, newGroupId) },
                    onConnectManual = { onConnectToHub(ipInput, 8765) },
                    onConnectDiscovered = { hub -> onConnectToHub(hub.host, hub.port) },
                    onDisconnect = onDisconnect
                )
            }

            item(key = "inbox_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MODTAGNE OPGAVER (${state.pagerInbox.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp,
                        color = PagerPalette.TextSecondary
                    )
                    if (state.pagerInbox.isNotEmpty()) {
                        Text(
                            text = "Ryd historik",
                            fontSize = 12.sp,
                            color = PagerPalette.TextSecondary,
                            modifier = Modifier.clickable { onClearInbox() }
                        )
                    }
                }
            }

            if (state.pagerInbox.isEmpty()) {
                item(key = "empty_inbox") {
                    Card(
                        backgroundColor = PagerPalette.Surface,
                        border = BorderStroke(1.dp, PagerPalette.Border),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Klar til opgaver.\nNår tabletten sender en opgave til dig eller din gruppe, blinker pageren her.",
                            fontSize = 13.sp,
                            color = PagerPalette.TextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(state.pagerInbox, key = { it.id }) { task ->
                    val myReaction = task.reactions[state.deviceId]
                    PagerInboxTaskCard(
                        task = task,
                        myStatus = myReaction?.status,
                        myNote = myReaction?.note.orEmpty(),
                        onReact = { status -> onReactToTask(task.id, status, myReaction?.note.orEmpty()) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PagerTopBar(
    connectionState: ClientConnectionState,
    connectedHubLabel: String?,
    onSwitchToHub: () -> Unit
) {
    val dotColor = when (connectionState) {
        ClientConnectionState.CONNECTED -> PagerPalette.OnlineGreen
        ClientConnectionState.CONNECTING -> PagerPalette.AccentAmber
        ClientConnectionState.DISCONNECTED -> Color(0xFF64748B)
    }
    val statusText = when (connectionState) {
        ClientConnectionState.CONNECTED -> connectedHubLabel ?: "Forbundet til Hub"
        ClientConnectionState.CONNECTING -> "Forbinder til Hub..."
        ClientConnectionState.DISCONNECTED -> "Søger efter Hub på Wi-Fi..."
    }

    Surface(
        color = PagerPalette.Surface,
        elevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "PAGER",
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        letterSpacing = 1.sp,
                        color = PagerPalette.AccentCyan
                    )
                    Text(
                        text = statusText,
                        fontSize = 12.sp,
                        color = PagerPalette.TextSecondary,
                        maxLines = 1
                    )
                }
            }

            OutlinedButton(
                onClick = onSwitchToHub,
                border = BorderStroke(1.dp, PagerPalette.Border),
                colors = ButtonDefaults.outlinedButtonColors(
                    backgroundColor = PagerPalette.SurfaceElevated,
                    contentColor = PagerPalette.TextPrimary
                )
            ) {
                Text("Skift til Hub", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ActivePagerAlertCard(
    task: PagerTask,
    visualFlashEnabled: Boolean,
    isQuietDevMode: Boolean,
    onReact: (ReactionStatus, String) -> Unit,
    onSilence: () -> Unit
) {
    var replyNote by rememberSaveable(task.id) { mutableStateOf("") }

    val baseAccent = if (task.priority == TaskPriority.URGENT) PagerPalette.UrgentRed else PagerPalette.AccentAmber
    val borderColor = if (visualFlashEnabled) {
        val transition = rememberInfiniteTransition()
        val animated by transition.animateColor(
            initialValue = baseAccent,
            targetValue = baseAccent.copy(alpha = 0.25f),
            animationSpec = infiniteRepeatable(
                animation = tween(550, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            )
        )
        animated
    } else {
        baseAccent
    }

    Card(
        backgroundColor = Color(0xFF1F2636),
        border = BorderStroke(3.dp, borderColor),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = null,
                        tint = baseAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (task.priority == TaskPriority.URGENT) "HASTER – NY PAGER-OPGAVE" else "NY PAGER-OPGAVE",
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = baseAccent
                    )
                }
                TextButton(onClick = onSilence) {
                    Text("Stille", color = PagerPalette.TextSecondary, fontSize = 12.sp)
                }
            }

            if (isQuietDevMode) {
                Text(
                    text = "Lydløs udviklingstilstand aktiv (visuel pager-alarm)",
                    fontSize = 11.sp,
                    color = PagerPalette.AccentCyan
                )
            }

            Text(
                text = task.title,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
                color = PagerPalette.TextPrimary
            )

            if (task.description.isNotBlank() && task.description != task.title) {
                Text(
                    text = task.description,
                    fontSize = 14.sp,
                    color = PagerPalette.TextPrimary
                )
            }

            Text(
                text = "Fra: ${task.senderName}  •  Til: ${task.targets.joinToString(", ") { it.label }}",
                fontSize = 12.sp,
                color = PagerPalette.TextSecondary
            )

            OutlinedTextField(
                value = replyNote,
                onValueChange = { replyNote = it },
                placeholder = { Text("Valgfri kort bemærkning...") },
                singleLine = true,
                colors = consoleTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReactionActionButton(
                    status = ReactionStatus.RECEIVED,
                    modifier = Modifier.weight(1f),
                    onClick = { onReact(ReactionStatus.RECEIVED, replyNote) }
                )
                ReactionActionButton(
                    status = ReactionStatus.IN_PROGRESS,
                    modifier = Modifier.weight(1f),
                    onClick = { onReact(ReactionStatus.IN_PROGRESS, replyNote) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReactionActionButton(
                    status = ReactionStatus.DONE,
                    modifier = Modifier.weight(1f),
                    onClick = { onReact(ReactionStatus.DONE, replyNote) }
                )
                ReactionActionButton(
                    status = ReactionStatus.CANNOT,
                    modifier = Modifier.weight(1f),
                    onClick = { onReact(ReactionStatus.CANNOT, replyNote) }
                )
            }
        }
    }
}

@Composable
private fun AlertModeCard(
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    visualFlashEnabled: Boolean,
    onUpdateSettings: (Boolean, Boolean, Boolean) -> Unit,
    onTestAlert: () -> Unit
) {
    var testFlashActive by remember { mutableStateOf(false) }

    LaunchedEffect(testFlashActive) {
        if (testFlashActive) {
            kotlinx.coroutines.delay(1400L)
            testFlashActive = false
        }
    }

    val borderColor = when {
        testFlashActive && visualFlashEnabled -> PagerPalette.AccentAmber
        !soundEnabled -> PagerPalette.AccentCyan.copy(alpha = 0.6f)
        else -> PagerPalette.AccentAmber
    }

    Card(
        backgroundColor = if (testFlashActive && visualFlashEnabled) Color(0xFF28241C) else PagerPalette.Surface,
        border = BorderStroke(if (testFlashActive && visualFlashEnabled) 2.5.dp else 1.dp, borderColor),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (!soundEnabled) "UDVIKLINGSTILSTAND: LYDLØS PAGER" else "PAGER-LYD AKTIVERET",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (!soundEnabled) PagerPalette.AccentCyan else PagerPalette.AccentAmber
                    )
                    Text(
                        text = when {
                            testFlashActive && !soundEnabled -> "Lydløs test aktiv – visuel blink-alarm fungerer!"
                            !soundEnabled -> "Undtagelse aktiv: Ingen høj pagerlyd, så omgivelserne ikke forstyrres."
                            else -> "Klassisk pager-bip afspilles ved nye opgaver."
                        },
                        fontSize = 11.sp,
                        color = if (testFlashActive) PagerPalette.AccentAmber else PagerPalette.TextSecondary
                    )
                }
                OutlinedButton(
                    onClick = {
                        testFlashActive = true
                        onTestAlert()
                    },
                    border = BorderStroke(1.dp, PagerPalette.Border)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Test", fontSize = 12.sp)
                }
            }

            ToggleRow(
                label = "Pager-lyd (slå til når det må larme)",
                checked = soundEnabled,
                onCheckedChange = { onUpdateSettings(it, vibrationEnabled, visualFlashEnabled) }
            )
            ToggleRow(
                label = "Vibration ved opgave",
                checked = vibrationEnabled,
                onCheckedChange = { onUpdateSettings(soundEnabled, it, visualFlashEnabled) }
            )
            ToggleRow(
                label = "Visuel blink-alarm på skærmen",
                checked = visualFlashEnabled,
                onCheckedChange = { onUpdateSettings(soundEnabled, vibrationEnabled, it) }
            )
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 13.sp, color = PagerPalette.TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PagerPalette.AccentAmber,
                checkedTrackColor = PagerPalette.AccentAmber.copy(alpha = 0.4f)
            )
        )
    }
}

@Composable
private fun ConnectionAndProfileCard(
    state: PagerAppUiState,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    nameInput: String,
    onNameChange: (String) -> Unit,
    ipInput: String,
    onIpChange: (String) -> Unit,
    onSaveProfile: () -> Unit,
    onSelectGroup: (String?) -> Unit,
    onConnectManual: () -> Unit,
    onConnectDiscovered: (com.lucastestlab.pagerapp.model.DiscoveredHub) -> Unit,
    onDisconnect: () -> Unit
) {
    Card(
        backgroundColor = PagerPalette.Surface,
        border = BorderStroke(1.dp, PagerPalette.Border),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpanded() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PROFIL & HUB-FORBINDELSE",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 1.sp,
                    color = PagerPalette.TextSecondary
                )
                Text(
                    text = if (expanded) "Skjul" else "Vis",
                    fontSize = 12.sp,
                    color = PagerPalette.AccentCyan
                )
            }

            if (expanded) {
                // Profil-navn
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = onNameChange,
                        placeholder = { Text("Dit navn på denne pager...") },
                        singleLine = true,
                        colors = consoleTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onSaveProfile,
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = PagerPalette.AccentCyan,
                            contentColor = Color(0xFF0F172A)
                        )
                    ) {
                        Text("Gem", fontWeight = FontWeight.Bold)
                    }
                }

                // Grupper synkroniseret fra Hub
                if (state.syncedGroups.isNotEmpty()) {
                    Text(
                        text = "Din gruppe (fra Tablet Hub):",
                        fontSize = 12.sp,
                        color = PagerPalette.TextSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SelectableGroupPill(
                            label = "Ingen gruppe",
                            selected = state.pagerGroupId == null,
                            onClick = { onSelectGroup(null) }
                        )
                        state.syncedGroups.forEach { group ->
                            SelectableGroupPill(
                                label = group.name,
                                selected = state.pagerGroupId == group.id,
                                onClick = { onSelectGroup(group.id) }
                            )
                        }
                    }
                }

                // Fundne Hubs på lokalt Wi-Fi
                if (state.discoveredHubs.isNotEmpty()) {
                    Text(
                        text = "Fundne Hubs på dit Wi-Fi:",
                        fontSize = 12.sp,
                        color = PagerPalette.OnlineGreen
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.discoveredHubs.forEach { hub ->
                            OutlinedButton(
                                onClick = { onConnectDiscovered(hub) },
                                border = BorderStroke(1.dp, PagerPalette.OnlineGreen)
                            ) {
                                Text("${hub.hubName} (${hub.host})", fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Manuel IP fallback (starter tom)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = ipInput,
                        onValueChange = onIpChange,
                        placeholder = { Text("Manuel Hub IP (valgfrit)...") },
                        singleLine = true,
                        colors = consoleTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    if (state.connectionState == ClientConnectionState.CONNECTED) {
                        OutlinedButton(onClick = onDisconnect) {
                            Text("Afbryd", fontSize = 12.sp)
                        }
                    } else {
                        Button(
                            onClick = onConnectManual,
                            enabled = ipInput.isNotBlank()
                        ) {
                            Text("Forbind", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableGroupPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) PagerPalette.AccentAmber.copy(alpha = 0.22f) else PagerPalette.Background,
        border = BorderStroke(1.dp, if (selected) PagerPalette.AccentAmber else PagerPalette.Border),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) PagerPalette.AccentAmber else PagerPalette.TextSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun PagerInboxTaskCard(
    task: PagerTask,
    myStatus: ReactionStatus?,
    myNote: String,
    onReact: (ReactionStatus) -> Unit
) {
    val timeText = remember(task.createdAtMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(task.createdAtMillis))
    }
    val statusColor = reactionColor(myStatus ?: ReactionStatus.SENT)

    Card(
        backgroundColor = PagerPalette.Surface,
        border = BorderStroke(1.dp, PagerPalette.Border),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$timeText  •  ${task.priority.labelDa}",
                    fontSize = 12.sp,
                    color = if (task.priority == TaskPriority.URGENT) PagerPalette.UrgentRed else PagerPalette.TextSecondary
                )
                Surface(
                    color = statusColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = (myStatus ?: ReactionStatus.SENT).labelDa,
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = task.title,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = PagerPalette.TextPrimary
            )
            if (task.description.isNotBlank() && task.description != task.title) {
                Text(
                    text = task.description,
                    fontSize = 13.sp,
                    color = PagerPalette.TextSecondary
                )
            }
            if (myNote.isNotBlank()) {
                Text(
                    text = "Dit svar: \"$myNote\"",
                    fontSize = 12.sp,
                    color = PagerPalette.AccentCyan
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    ReactionStatus.RECEIVED,
                    ReactionStatus.IN_PROGRESS,
                    ReactionStatus.DONE,
                    ReactionStatus.CANNOT
                ).forEach { status ->
                    val isCurrent = myStatus == status
                    val color = reactionColor(status)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isCurrent) color.copy(alpha = 0.25f) else PagerPalette.SurfaceElevated,
                        border = BorderStroke(1.dp, if (isCurrent) color else PagerPalette.Border),
                        modifier = Modifier.clickable { onReact(status) }
                    ) {
                        Text(
                            text = status.labelDa,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCurrent) color else PagerPalette.TextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReactionActionButton(
    status: ReactionStatus,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val color = reactionColor(status)
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            backgroundColor = color,
            contentColor = Color(0xFF0F172A)
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.height(44.dp)
    ) {
        Text(
            text = status.labelDa.uppercase(),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.sp
        )
    }
}
