package com.lucastestlab.pagerapp.viewmodel

import com.lucastestlab.pagerapp.model.*

data class PagerAppUiState(
    val isInitialized: Boolean = true,
    val role: DeviceRole = DeviceRole.CENTRAL_HUB,
    val hubName: String = "CENTRAL HUB",
    val hubServerRunning: Boolean = true,
    val hubLocalIp: String = "192.168.32.22",
    val hubPort: Int = 8765,
    val groups: List<PagerGroup> = listOf(PagerGroup("1", "Sikkerhedsvagterne", "Hel gruppe • 1 instans (0 online)")),
    val people: List<PagerPerson> = listOf(PagerPerson("1", "Lucas Holving", "1", false)),
    val hubTasks: List<PagerTask> = emptyList(),
    val hubHelperCalls: List<HelperCall> = emptyList(),
    val hubFeedbackMessage: String = "",
    val deviceId: String = "device-001",
    val pagerDisplayName: String = "Pager 1",
    val connectionState: ClientConnectionState = ClientConnectionState.DISCONNECTED,
    val connectedHubLabel: String = "",
    val alertSettings: PagerAlertSettings = PagerAlertSettings(),
    val pagerInbox: List<PagerTask> = emptyList()
)
