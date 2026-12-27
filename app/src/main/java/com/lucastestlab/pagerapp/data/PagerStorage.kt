package com.lucastestlab.pagerapp.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lucastestlab.pagerapp.model.DeviceRole
import com.lucastestlab.pagerapp.model.HubPersistedState
import com.lucastestlab.pagerapp.model.PagerAlertSettings
import com.lucastestlab.pagerapp.model.PagerGroup
import com.lucastestlab.pagerapp.model.PagerPerson
import com.lucastestlab.pagerapp.model.PagerProfileState
import com.lucastestlab.pagerapp.model.PagerProtocol
import com.lucastestlab.pagerapp.model.PagerTask
import kotlinx.coroutines.flow.first
import java.util.UUID

private val Context.pagerDataStore: DataStore<Preferences> by preferencesDataStore(name = "pager_service_store")

class PagerStorage(private val context: Context) {

    companion object {
        private val KEY_DEVICE_ROLE = stringPreferencesKey("device_role")
        private val KEY_DEVICE_ID = stringPreferencesKey("device_id")

        // Hub keys
        private val KEY_HUB_NAME = stringPreferencesKey("hub_name")
        private val KEY_HUB_GROUPS = stringPreferencesKey("hub_groups_json")
        private val KEY_HUB_PEOPLE = stringPreferencesKey("hub_people_json")
        private val KEY_HUB_TASKS = stringPreferencesKey("hub_tasks_json")

        // Pager keys
        private val KEY_PAGER_NAME = stringPreferencesKey("pager_display_name")
        private val KEY_PAGER_GROUP_ID = stringPreferencesKey("pager_group_id")
        private val KEY_PAGER_MANUAL_IP = stringPreferencesKey("pager_manual_ip")
        private val KEY_ALERT_SOUND = booleanPreferencesKey("alert_sound_enabled")
        private val KEY_ALERT_VIBRATION = booleanPreferencesKey("alert_vibration_enabled")
        private val KEY_ALERT_FLASH = booleanPreferencesKey("alert_flash_enabled")
        private val KEY_PAGER_INBOX = stringPreferencesKey("pager_inbox_json")
    }

    suspend fun getSavedRole(): DeviceRole? {
        val prefs = context.pagerDataStore.data.first()
        val raw = prefs[KEY_DEVICE_ROLE] ?: return null
        return runCatching { DeviceRole.valueOf(raw) }.getOrNull()
    }

    suspend fun saveRole(role: DeviceRole) {
        context.pagerDataStore.edit { it[KEY_DEVICE_ROLE] = role.name }
    }

    suspend fun getOrCreateDeviceId(): String {
        val prefs = context.pagerDataStore.data.first()
        val existing = prefs[KEY_DEVICE_ID]
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        context.pagerDataStore.edit { it[KEY_DEVICE_ID] = created }
        return created
    }

    suspend fun loadHubState(): HubPersistedState {
        val prefs = context.pagerDataStore.data.first()
        return HubPersistedState(
            hubName = prefs[KEY_HUB_NAME] ?: "",
            groups = PagerProtocol.decodeGroups(prefs[KEY_HUB_GROUPS] ?: ""),
            people = PagerProtocol.decodePeople(prefs[KEY_HUB_PEOPLE] ?: ""),
            tasks = PagerProtocol.decodeTasks(prefs[KEY_HUB_TASKS] ?: "")
        )
    }

    suspend fun saveHubState(
        hubName: String,
        groups: List<PagerGroup>,
        people: List<PagerPerson>,
        tasks: List<PagerTask>
    ) {
        context.pagerDataStore.edit { prefs ->
            prefs[KEY_HUB_NAME] = hubName
            prefs[KEY_HUB_GROUPS] = PagerProtocol.encodeGroups(groups)
            prefs[KEY_HUB_PEOPLE] = PagerProtocol.encodePeople(people)
            prefs[KEY_HUB_TASKS] = PagerProtocol.encodeTasks(tasks.take(100))
        }
    }

    suspend fun loadPagerProfile(): PagerProfileState {
        val deviceId = getOrCreateDeviceId()
        val prefs = context.pagerDataStore.data.first()
        return PagerProfileState(
            deviceId = deviceId,
            displayName = prefs[KEY_PAGER_NAME] ?: "",
            selectedGroupId = prefs[KEY_PAGER_GROUP_ID]?.takeIf { it.isNotBlank() },
            manualHubIp = prefs[KEY_PAGER_MANUAL_IP] ?: "",
            alertSettings = PagerAlertSettings(
                // Lydløs udviklingstilstand er standard: lyd og vibration starter FRA
                soundEnabled = prefs[KEY_ALERT_SOUND] ?: false,
                vibrationEnabled = prefs[KEY_ALERT_VIBRATION] ?: false,
                visualFlashEnabled = prefs[KEY_ALERT_FLASH] ?: true
            ),
            inboxTasks = PagerProtocol.decodeTasks(prefs[KEY_PAGER_INBOX] ?: "")
        )
    }

    suspend fun savePagerProfile(
        displayName: String,
        selectedGroupId: String?,
        manualHubIp: String,
        alertSettings: PagerAlertSettings,
        inboxTasks: List<PagerTask>
    ) {
        context.pagerDataStore.edit { prefs ->
            prefs[KEY_PAGER_NAME] = displayName
            prefs[KEY_PAGER_GROUP_ID] = selectedGroupId ?: ""
            prefs[KEY_PAGER_MANUAL_IP] = manualHubIp
            prefs[KEY_ALERT_SOUND] = alertSettings.soundEnabled
            prefs[KEY_ALERT_VIBRATION] = alertSettings.vibrationEnabled
            prefs[KEY_ALERT_FLASH] = alertSettings.visualFlashEnabled
            prefs[KEY_PAGER_INBOX] = PagerProtocol.encodeTasks(inboxTasks.take(100))
        }
    }
}
