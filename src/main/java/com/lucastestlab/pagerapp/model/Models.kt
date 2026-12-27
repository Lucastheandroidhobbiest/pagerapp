package com.lucastestlab.pagerapp.model

enum class DeviceRole { CENTRAL_HUB, PAGER }
enum class ClientConnectionState { DISCONNECTED, CONNECTING, CONNECTED }

data class PagerAlertSettings(
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val visualFlashEnabled: Boolean = true,
    val buttonTonesEnabled: Boolean = true
)

data class PagerGroup(
    val id: String,
    val name: String,
    val description: String = ""
)

data class PagerPerson(
    val id: String,
    val name: String,
    val groupId: String = "",
    val online: Boolean = false
)

data class HelperCall(
    val id: String,
    val title: String,
    val status: String = "PENDING",
    val timestamp: Long = System.currentTimeMillis()
)

data class PagerTask(
    val id: String,
    val title: String,
    val target: String = "Alle",
    val priority: String = "Normal",
    val status: String = "Active"
)

data class DiscoveredHub(
    val name: String,
    val ip: String,
    val port: Int
)
