package com.lucastestlab.pagerapp.viewmodel

import android.app.Application
import android.content.Context
import android.net.wifi.WifiManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lucastestlab.pagerapp.alert.PagerAlertEngine
import com.lucastestlab.pagerapp.data.PagerStorage
import com.lucastestlab.pagerapp.model.DeviceRole
import com.lucastestlab.pagerapp.model.DiscoveredHub
import com.lucastestlab.pagerapp.model.PagerAlertSettings
import com.lucastestlab.pagerapp.model.PagerGroup
import com.lucastestlab.pagerapp.model.PagerPerson
import com.lucastestlab.pagerapp.model.PagerProtocol
import com.lucastestlab.pagerapp.model.PagerTask
import com.lucastestlab.pagerapp.model.ReactionStatus
import com.lucastestlab.pagerapp.model.TargetType
import com.lucastestlab.pagerapp.model.TaskPriority
import com.lucastestlab.pagerapp.model.TaskReaction
import com.lucastestlab.pagerapp.model.TaskTarget
import com.lucastestlab.pagerapp.network.ClientConnectionState
import com.lucastestlab.pagerapp.network.LocalNetworkUtils
import com.lucastestlab.pagerapp.network.PagerClient
import com.lucastestlab.pagerapp.network.PagerHubServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PagerAppUiState(
    val isInitialized: Boolean = false,
    val role: DeviceRole = DeviceRole.PAGER,

    // Central Hub (Tablet) state
    val hubName: String = "",
    val hubServerRunning: Boolean = false,
    val hubLocalIp: String = "",
    val hubPort: Int = PagerProtocol.HUB_TCP_PORT,
    val groups: List<PagerGroup> = emptyList(),
    val people: List<PagerPerson> = emptyList(),
    val selectedTargets: List<TaskTarget> = emptyList(),
    val hubTasks: List<PagerTask> = emptyList(),
    val hubFeedbackMessage: String? = null,

    // Pager Receiver (Phone) state
    val deviceId: String = "",
    val pagerDisplayName: String = "",
    val pagerGroupId: String? = null,
    val syncedGroups: List<PagerGroup> = emptyList(),
    val discoveredHubs: List<DiscoveredHub> = emptyList(),
    val manualHubIp: String = "",
    val connectionState: ClientConnectionState = ClientConnectionState.DISCONNECTED,
    val connectedHubLabel: String? = null,
    val alertSettings: PagerAlertSettings = PagerAlertSettings(),
    val activeAlertTaskId: String? = null,
    val pagerInbox: List<PagerTask> = emptyList()
)

class PagerAppViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val storage = PagerStorage(appContext)
    private val alertEngine = PagerAlertEngine(appContext)

    private val _uiState = MutableStateFlow(PagerAppUiState())
    val uiState: StateFlow<PagerAppUiState> = _uiState.asStateFlow()

    private var hubServer: PagerHubServer? = null
    private var pagerClient: PagerClient? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var userManuallyDisconnected = false

    fun initialize(defaultRoleForScreen: DeviceRole) {
        if (_uiState.value.isInitialized) return
        viewModelScope.launch {
            val savedRole = storage.getSavedRole() ?: defaultRoleForScreen
            val hubState = storage.loadHubState()
            val pagerState = storage.loadPagerProfile()
            val localIp = LocalNetworkUtils.getLocalIpv4Address()

            _uiState.update {
                it.copy(
                    isInitialized = true,
                    role = savedRole,
                    hubName = hubState.hubName,
                    hubLocalIp = localIp,
                    groups = hubState.groups,
                    people = hubState.people.map { person -> person.copy(isOnline = false) },
                    hubTasks = hubState.tasks,
                    deviceId = pagerState.deviceId,
                    pagerDisplayName = pagerState.displayName,
                    pagerGroupId = pagerState.selectedGroupId,
                    manualHubIp = pagerState.manualHubIp,
                    alertSettings = pagerState.alertSettings,
                    pagerInbox = pagerState.inboxTasks
                )
            }
            activateRoleNetworking(savedRole)
        }
    }

    fun switchRole(newRole: DeviceRole) {
        if (_uiState.value.role == newRole && _uiState.value.isInitialized) return
        stopAllNetworking()
        alertEngine.stopAlert()
        _uiState.update {
            it.copy(
                role = newRole,
                hubLocalIp = LocalNetworkUtils.getLocalIpv4Address(),
                hubFeedbackMessage = null,
                activeAlertTaskId = null
            )
        }
        viewModelScope.launch {
            storage.saveRole(newRole)
            activateRoleNetworking(newRole)
        }
    }

    private fun activateRoleNetworking(role: DeviceRole) {
        when (role) {
            DeviceRole.HUB -> startHubServer()
            DeviceRole.PAGER -> startPagerClient()
        }
    }

    private fun stopAllNetworking() {
        hubServer?.stop()
        hubServer = null
        pagerClient?.shutdown()
        pagerClient = null
        releaseMulticastLock()
        _uiState.update {
            it.copy(
                hubServerRunning = false,
                connectionState = ClientConnectionState.DISCONNECTED,
                connectedHubLabel = null
            )
        }
    }

    // ==================== HUB (TABLET) LOGIK ====================

    private fun startHubServer() {
        hubServer?.stop()
        val server = PagerHubServer(
            requestedPort = PagerProtocol.HUB_TCP_PORT,
            discoveryPort = PagerProtocol.DISCOVERY_UDP_PORT,
            enableUdpBeacon = true,
            hubNameProvider = { _uiState.value.hubName.ifBlank { "Central Hub" } },
            onClientRegistered = { deviceId, name, groupId, remoteIp ->
                handleClientRegistered(deviceId, name, groupId, remoteIp)
            },
            onClientDisconnected = { deviceId ->
                handleClientDisconnected(deviceId)
            },
            onReactionReceived = { taskId, reaction ->
                handleReactionReceivedOnHub(taskId, reaction)
            },
            directorySyncProvider = { deviceId ->
                buildDirectorySyncFor(deviceId)
            }
        )
        hubServer = server
        viewModelScope.launch(Dispatchers.IO) {
            val port = runCatching { server.start(viewModelScope) }.getOrDefault(-1)
            val ip = LocalNetworkUtils.getLocalIpv4Address()
            _uiState.update {
                it.copy(
                    hubServerRunning = port > 0,
                    hubPort = if (port > 0) port else PagerProtocol.HUB_TCP_PORT,
                    hubLocalIp = ip
                )
            }
        }
    }

    fun refreshHubNetworkInfo() {
        _uiState.update { it.copy(hubLocalIp = LocalNetworkUtils.getLocalIpv4Address()) }
    }

    private fun handleClientRegistered(
        deviceId: String,
        name: String,
        groupId: String?,
        remoteIp: String
    ) {
        _uiState.update { state ->
            val existing = state.people.find { it.id == deviceId }
            val validGroupId = groupId?.takeIf { id -> state.groups.any { it.id == id } }
            val updatedPeople = if (existing != null) {
                state.people.map { person ->
                    if (person.id == deviceId) {
                        person.copy(
                            name = name.ifBlank { person.name },
                            groupId = validGroupId ?: person.groupId,
                            isOnline = true,
                            lastSeenIp = remoteIp
                        )
                    } else {
                        person
                    }
                }
            } else {
                val resolvedName = name.ifBlank { "Pager ($remoteIp)" }
                state.people + PagerPerson(
                    id = deviceId,
                    name = resolvedName,
                    groupId = validGroupId,
                    isOnline = true,
                    lastSeenIp = remoteIp
                )
            }
            state.copy(people = updatedPeople)
        }
        persistHubState()
    }

    private fun handleClientDisconnected(deviceId: String) {
        _uiState.update { state ->
            state.copy(
                people = state.people.map { person ->
                    if (person.id == deviceId) person.copy(isOnline = false) else person
                }
            )
        }
    }

    private fun buildDirectorySyncFor(deviceId: String): PagerProtocol.WireMessage.DirectorySync {
        val state = _uiState.value
        val person = state.people.find { it.id == deviceId }
        val relevantTasks = state.hubTasks
            .filter { it.matchesRecipient(deviceId, person?.groupId) }
            .take(25)
        return PagerProtocol.WireMessage.DirectorySync(
            hubName = state.hubName.ifBlank { "Central Hub" },
            groups = state.groups,
            assignedGroupId = person?.groupId,
            assignedName = person?.name,
            pendingTasks = relevantTasks
        )
    }

    private fun handleReactionReceivedOnHub(taskId: String, reaction: TaskReaction) {
        _uiState.update { state ->
            val updatedTasks = state.hubTasks.map { task ->
                if (task.id == taskId) {
                    task.copy(reactions = task.reactions + (reaction.personId to reaction))
                } else {
                    task
                }
            }
            state.copy(
                hubTasks = updatedTasks,
                hubFeedbackMessage = "${reaction.personName}: ${reaction.status.labelDa}"
            )
        }
        persistHubState()
    }

    fun updateHubName(name: String) {
        _uiState.update { it.copy(hubName = name) }
        persistHubState()
    }

    fun addGroup(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val group = PagerGroup(name = trimmed)
        _uiState.update { it.copy(groups = it.groups + group) }
        persistHubState()
        syncDirectoryToClients()
    }

    fun deleteGroup(groupId: String) {
        _uiState.update { state ->
            state.copy(
                groups = state.groups.filterNot { it.id == groupId },
                people = state.people.map { if (it.groupId == groupId) it.copy(groupId = null) else it },
                selectedTargets = state.selectedTargets.filterNot { it.type == TargetType.GROUP && it.id == groupId }
            )
        }
        persistHubState()
        syncDirectoryToClients()
    }

    fun addPerson(name: String, groupId: String?) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val person = PagerPerson(name = trimmed, groupId = groupId)
        _uiState.update { it.copy(people = it.people + person) }
        persistHubState()
        syncDirectoryToClients()
    }

    fun assignPersonToGroup(personId: String, groupId: String?) {
        _uiState.update { state ->
            state.copy(
                people = state.people.map { person ->
                    if (person.id == personId) person.copy(groupId = groupId) else person
                }
            )
        }
        val updatedPerson = _uiState.value.people.find { it.id == personId }
        hubServer?.updateClientMetadata(personId, updatedPerson?.name, groupId)
        persistHubState()
        syncDirectoryToClients()
    }

    fun deletePerson(personId: String) {
        _uiState.update { state ->
            state.copy(
                people = state.people.filterNot { it.id == personId },
                selectedTargets = state.selectedTargets.filterNot { it.type == TargetType.PERSON && it.id == personId }
            )
        }
        persistHubState()
    }

    fun toggleTarget(target: TaskTarget) {
        _uiState.update { state ->
            val exists = state.selectedTargets.any { it.type == target.type && it.id == target.id }
            val updated = if (exists) {
                state.selectedTargets.filterNot { it.type == target.type && it.id == target.id }
            } else {
                if (target.type == TargetType.ALL) {
                    listOf(target)
                } else {
                    state.selectedTargets.filterNot { it.type == TargetType.ALL } + target
                }
            }
            state.copy(selectedTargets = updated, hubFeedbackMessage = null)
        }
    }

    fun clearSelectedTargets() {
        _uiState.update { it.copy(selectedTargets = emptyList()) }
    }

    fun dispatchTask(title: String, description: String, priority: TaskPriority): Boolean {
        val state = _uiState.value
        val cleanTitle = title.trim()
        val cleanDesc = description.trim()
        if (cleanTitle.isEmpty() && cleanDesc.isEmpty()) {
            _uiState.update { it.copy(hubFeedbackMessage = "Skriv en opgave før afsendelse.") }
            return false
        }
        if (state.selectedTargets.isEmpty()) {
            _uiState.update { it.copy(hubFeedbackMessage = "Vælg mindst én gruppe eller person.") }
            return false
        }

        val resolvedTitle = cleanTitle.ifEmpty { cleanDesc.take(40) }
        val task = PagerTask(
            title = resolvedTitle,
            description = cleanDesc,
            priority = priority,
            targets = state.selectedTargets,
            createdAtMillis = System.currentTimeMillis(),
            senderName = state.hubName.ifBlank { "Central Hub" }
        )

        _uiState.update {
            it.copy(
                hubTasks = listOf(task) + it.hubTasks,
                hubFeedbackMessage = "Sender opgave..."
            )
        }
        persistHubState()

        viewModelScope.launch(Dispatchers.IO) {
            val onlineReached = hubServer?.dispatchTask(task) ?: 0
            val feedback = if (onlineReached > 0) {
                "Sendt live til $onlineReached aktiv${if (onlineReached == 1) "" else "e"} pager${if (onlineReached == 1) "" else "e"}."
            } else {
                "Opgave oprettet – leveres så snart modtager-pager forbinder."
            }
            _uiState.update { it.copy(hubFeedbackMessage = feedback) }
        }
        return true
    }

    fun deleteHubTask(taskId: String) {
        _uiState.update { it.copy(hubTasks = it.hubTasks.filterNot { task -> task.id == taskId }) }
        persistHubState()
    }

    private fun syncDirectoryToClients() {
        viewModelScope.launch(Dispatchers.IO) {
            hubServer?.broadcastDirectorySync()
        }
    }

    private fun persistHubState() {
        val state = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            storage.saveHubState(
                hubName = state.hubName,
                groups = state.groups,
                people = state.people,
                tasks = state.hubTasks
            )
        }
    }

    // ==================== PAGER (TELEFON) LOGIK ====================

    private fun startPagerClient() {
        pagerClient?.shutdown()
        acquireMulticastLock()
        userManuallyDisconnected = false

        val client = PagerClient(
            discoveryPort = PagerProtocol.DISCOVERY_UDP_PORT,
            registrationProvider = {
                val s = _uiState.value
                PagerProtocol.WireMessage.Register(
                    deviceId = s.deviceId,
                    name = s.pagerDisplayName,
                    groupId = s.pagerGroupId
                )
            },
            onHubDiscovered = { hub ->
                handleHubDiscovered(hub)
            },
            onConnectionStateChanged = { connState, label ->
                _uiState.update {
                    it.copy(
                        connectionState = connState,
                        connectedHubLabel = label
                    )
                }
            },
            onDirectorySynced = { sync ->
                handleDirectorySyncedOnPager(sync)
            },
            onTaskReceived = { task ->
                handleIncomingTaskOnPager(task)
            }
        )
        pagerClient = client
        client.startDiscovery(viewModelScope)

        val savedIp = _uiState.value.manualHubIp.trim()
        if (savedIp.isNotEmpty()) {
            client.connect(savedIp, PagerProtocol.HUB_TCP_PORT, viewModelScope)
        }
    }

    private fun handleHubDiscovered(hub: DiscoveredHub) {
        _uiState.update { state ->
            val updatedHubs = (state.discoveredHubs.filterNot { it.host == hub.host && it.port == hub.port } + hub)
                .sortedByDescending { it.lastSeenMillis }
            state.copy(discoveredHubs = updatedHubs)
        }
        val state = _uiState.value
        if (!userManuallyDisconnected && state.connectionState == ClientConnectionState.DISCONNECTED) {
            pagerClient?.connect(hub.host, hub.port, viewModelScope)
        }
    }

    private fun handleDirectorySyncedOnPager(sync: PagerProtocol.WireMessage.DirectorySync) {
        var newestUnseenTask: PagerTask? = null
        _uiState.update { state ->
            val existingIds = state.pagerInbox.map { it.id }.toSet()
            val unseen = sync.pendingTasks.filter { it.id !in existingIds }
            newestUnseenTask = unseen.maxByOrNull { it.createdAtMillis }

            val mergedById = linkedMapOf<String, PagerTask>()
            for (t in sync.pendingTasks) mergedById[t.id] = t
            for (t in state.pagerInbox) {
                val existing = mergedById[t.id]
                if (existing == null) {
                    mergedById[t.id] = t
                } else {
                    // Bevar lokale reaktioner, hvis de er nyere
                    val mergedReactions = existing.reactions + t.reactions
                    mergedById[t.id] = existing.copy(reactions = mergedReactions)
                }
            }
            val sortedInbox = mergedById.values.sortedByDescending { it.createdAtMillis }
            state.copy(
                syncedGroups = sync.groups,
                pagerGroupId = sync.assignedGroupId ?: state.pagerGroupId,
                connectedHubLabel = "${sync.hubName} (${state.connectedHubLabel ?: "Wi-Fi"})",
                pagerInbox = sortedInbox
            )
        }
        persistPagerProfile()

        val unseenTask = newestUnseenTask
        if (unseenTask != null && unseenTask.reactions[_uiState.value.deviceId] == null) {
            triggerPagerAlertForTask(unseenTask)
        }
    }

    private fun handleIncomingTaskOnPager(task: PagerTask) {
        _uiState.update { state ->
            val filtered = state.pagerInbox.filterNot { it.id == task.id }
            state.copy(pagerInbox = listOf(task) + filtered)
        }
        persistPagerProfile()
        triggerPagerAlertForTask(task)
    }

    private fun triggerPagerAlertForTask(task: PagerTask) {
        val settings = _uiState.value.alertSettings
        _uiState.update { it.copy(activeAlertTaskId = task.id) }
        alertEngine.triggerAlert(task.priority, settings, viewModelScope)
    }

    fun dismissActiveAlert() {
        alertEngine.stopAlert()
        _uiState.update { it.copy(activeAlertTaskId = null) }
    }

    fun connectToHub(host: String, port: Int = PagerProtocol.HUB_TCP_PORT) {
        val cleanHost = host.trim()
        if (cleanHost.isEmpty()) return
        userManuallyDisconnected = false
        _uiState.update { it.copy(manualHubIp = cleanHost) }
        persistPagerProfile()
        pagerClient?.connect(cleanHost, port, viewModelScope)
    }

    fun disconnectFromHub() {
        userManuallyDisconnected = true
        pagerClient?.disconnect()
    }

    fun updatePagerProfile(displayName: String, groupId: String?) {
        _uiState.update {
            it.copy(
                pagerDisplayName = displayName,
                pagerGroupId = groupId
            )
        }
        persistPagerProfile()
        pagerClient?.sendRegistrationUpdate(viewModelScope)
    }

    fun updateAlertSettings(soundEnabled: Boolean, vibrationEnabled: Boolean, visualFlashEnabled: Boolean) {
        val updated = PagerAlertSettings(
            soundEnabled = soundEnabled,
            vibrationEnabled = vibrationEnabled,
            visualFlashEnabled = visualFlashEnabled
        )
        _uiState.update { it.copy(alertSettings = updated) }
        persistPagerProfile()
    }

    fun testPagerAlert() {
        alertEngine.triggerAlert(TaskPriority.NORMAL, _uiState.value.alertSettings, viewModelScope)
    }

    fun reactToTask(taskId: String, status: ReactionStatus, note: String = "") {
        val state = _uiState.value
        val personName = state.pagerDisplayName.trim().ifEmpty { "Pager" }
        val reaction = TaskReaction(
            personId = state.deviceId,
            personName = personName,
            status = status,
            note = note.trim(),
            updatedAtMillis = System.currentTimeMillis()
        )
        alertEngine.stopAlert()
        _uiState.update { current ->
            val updatedInbox = current.pagerInbox.map { task ->
                if (task.id == taskId) {
                    task.copy(reactions = task.reactions + (reaction.personId to reaction))
                } else {
                    task
                }
            }
            current.copy(
                pagerInbox = updatedInbox,
                activeAlertTaskId = if (current.activeAlertTaskId == taskId) null else current.activeAlertTaskId
            )
        }
        persistPagerProfile()
        pagerClient?.sendReaction(taskId, reaction, viewModelScope)
    }

    fun clearPagerInbox() {
        alertEngine.stopAlert()
        _uiState.update { it.copy(pagerInbox = emptyList(), activeAlertTaskId = null) }
        persistPagerProfile()
    }

    private fun persistPagerProfile() {
        val state = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            storage.savePagerProfile(
                displayName = state.pagerDisplayName,
                selectedGroupId = state.pagerGroupId,
                manualHubIp = state.manualHubIp,
                alertSettings = state.alertSettings,
                inboxTasks = state.pagerInbox
            )
        }
    }

    private fun acquireMulticastLock() {
        runCatching {
            val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (multicastLock == null) {
                multicastLock = wifiManager?.createMulticastLock("PagerDiscoveryLock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopAllNetworking()
        alertEngine.stopAlert()
    }
}
