package com.lucastestlab.pagerapp.model

import java.util.UUID

enum class DeviceRole {
    HUB,
    PAGER
}

enum class TaskPriority(val labelDa: String) {
    NORMAL("Normal"),
    URGENT("Haster")
}

enum class ReactionStatus(val labelDa: String) {
    SENT("Afventer"),
    RECEIVED("Modtaget"),
    IN_PROGRESS("I gang"),
    DONE("Færdig"),
    CANNOT("Kan ikke")
}

enum class TargetType {
    ALL,
    GROUP,
    PERSON
}

data class PagerGroup(
    val id: String = UUID.randomUUID().toString(),
    val name: String
)

data class PagerPerson(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val groupId: String? = null,
    val isOnline: Boolean = false,
    val lastSeenIp: String = ""
)

data class TaskTarget(
    val type: TargetType,
    val id: String,
    val label: String
)

data class TaskReaction(
    val personId: String,
    val personName: String,
    val status: ReactionStatus,
    val note: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class PagerTask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val targets: List<TaskTarget> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val senderName: String = "Central Hub",
    val reactions: Map<String, TaskReaction> = emptyMap()
) {
    fun matchesRecipient(personId: String, groupId: String?): Boolean {
        if (targets.isEmpty()) return false
        return targets.any { target ->
            when (target.type) {
                TargetType.ALL -> true
                TargetType.PERSON -> target.id == personId
                TargetType.GROUP -> groupId != null && target.id == groupId
            }
        }
    }
}

data class DiscoveredHub(
    val hubName: String,
    val host: String,
    val port: Int,
    val lastSeenMillis: Long = System.currentTimeMillis()
)

/**
 * Alarmindstillinger på Pager-enheden.
 * Under udvikling er [soundEnabled] og [vibrationEnabled] slået FRA som standard,
 * så omgivelserne ikke forstyrres – mens [visualFlashEnabled] giver tydelig visuel alarm.
 */
data class PagerAlertSettings(
    val soundEnabled: Boolean = false,
    val vibrationEnabled: Boolean = false,
    val visualFlashEnabled: Boolean = true
) {
    val isQuietDevMode: Boolean
        get() = !soundEnabled
}

data class HubPersistedState(
    val hubName: String = "",
    val groups: List<PagerGroup> = emptyList(),
    val people: List<PagerPerson> = emptyList(),
    val tasks: List<PagerTask> = emptyList()
)

data class PagerProfileState(
    val deviceId: String = "",
    val displayName: String = "",
    val selectedGroupId: String? = null,
    val manualHubIp: String = "",
    val alertSettings: PagerAlertSettings = PagerAlertSettings(),
    val inboxTasks: List<PagerTask> = emptyList()
)
