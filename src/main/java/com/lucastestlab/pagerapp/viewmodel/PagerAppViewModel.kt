package com.lucastestlab.pagerapp.viewmodel

import androidx.lifecycle.ViewModel
import com.lucastestlab.pagerapp.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class PagerAppViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(PagerAppUiState())
    val uiState: StateFlow<PagerAppUiState> = _uiState.asStateFlow()

    fun switchRole(role: DeviceRole) {
        _uiState.update { it.copy(role = role) }
    }

    fun addGroup(name: String) {
        val newGroup = PagerGroup(System.currentTimeMillis().toString(), name, "Hel gruppe • 0 instanser")
        _uiState.update { it.copy(groups = it.groups + newGroup) }
    }

    fun addPerson(name: String, groupId: String) {
        val newPerson = PagerPerson(System.currentTimeMillis().toString(), name, groupId, false)
        _uiState.update { it.copy(people = it.people + newPerson) }
    }

    fun removeGroup(groupId: String) {
        _uiState.update { it.copy(groups = it.groups.filter { g -> g.id != groupId }) }
    }

    fun removePerson(personId: String) {
        _uiState.update { it.copy(people = it.people.filter { p -> p.id != personId }) }
    }
}
