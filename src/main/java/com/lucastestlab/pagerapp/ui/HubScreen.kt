package com.lucastestlab.pagerapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lucastestlab.pagerapp.model.DeviceRole
import com.lucastestlab.pagerapp.ui.theme.PagerPalette
import com.lucastestlab.pagerapp.viewmodel.PagerAppUiState
import com.lucastestlab.pagerapp.viewmodel.PagerAppViewModel

@Composable
fun HubScreen(viewModel: PagerAppViewModel, uiState: PagerAppUiState) {
    var selectedTab by remember { mutableStateOf(0) }
    var showAddGroupDialog by remember { mutableStateOf(false) }
    var showAddPersonDialog by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }
    var newPersonName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PagerPalette.Background)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = uiState.hubName, color = Color(0xFFFBBF24), fontSize = 18.sp, style = MaterialTheme.typography.titleMedium)
                Text(text = "${uiState.hubLocalIp}:${uiState.hubPort} • 0 online", color = PagerPalette.TextSecondary, fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { /* Refresh */ }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Opdater netværk", tint = Color.White)
                }
                Button(
                    onClick = { viewModel.switchRole(DeviceRole.PAGER) },
                    colors = ButtonDefaults.buttonColors(containerColor = PagerPalette.Primary)
                ) {
                    Text(text = "Pager", color = PagerPalette.OnPrimary)
                }
            }
        }

        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PagerPalette.Surface)
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Grupper & Personer") },
                modifier = Modifier.weight(1f)
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Send & Oversigt (${uiState.hubTasks.size})") },
                modifier = Modifier.weight(1f)
            )
        }

        // Content
        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "GRUPPER & INSTANSER", color = PagerPalette.TextSecondary, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showAddGroupDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Gruppe")
                            }
                            OutlinedButton(onClick = { showAddPersonDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Person")
                            }
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PagerPalette.Surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(text = "Alle enheder", color = Color.White, fontSize = 16.sp)
                            Text(text = "Send til samtlige forbundne pagere (0 online)", color = PagerPalette.TextSecondary, fontSize = 12.sp)
                        }
                    }
                }

                item {
                    Text(text = "Grupper (${uiState.groups.size})", color = PagerPalette.TextSecondary, fontSize = 12.sp)
                }

                items(uiState.groups) { group ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PagerPalette.Surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(text = group.name, color = Color.White, fontSize = 16.sp)
                                    Text(text = group.description, color = PagerPalette.TextSecondary, fontSize = 12.sp)
                                }
                                IconButton(onClick = { viewModel.removeGroup(group.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Slet gruppe", tint = Color.Red)
                                }
                            }

                            // People in this group
                            val groupPeople = uiState.people.filter { p -> p.groupId == group.id }
                            for (person in groupPeople) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(PagerPalette.Background)
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .background(if (person.online) Color.Green else Color.Gray)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(text = person.name, color = Color.White, fontSize = 14.sp)
                                            Text(text = if (person.online) "Online" else "Offline", color = PagerPalette.TextSecondary, fontSize = 11.sp)
                                        }
                                    }
                                    IconButton(onClick = { viewModel.removePerson(person.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Fjern person", tint = Color.Gray, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(text = "Enkeltpersoner & Forbundne Pagere (${uiState.people.size})", color = PagerPalette.TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "Når en telefon forbinder over Wi-Fi, dukker den automatisk op her – eller tryk '+ Person'.", color = PagerPalette.TextSecondary, fontSize = 12.sp)
                }
            }
        } else {
            // Send & Oversigt tab
            Box(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "Oversigt over opgaver og sendinger", color = PagerPalette.TextSecondary)
            }
        }
    }

    // Dialogs
    if (showAddGroupDialog) {
        AlertDialog(
            onDismissRequest = { showAddGroupDialog = false },
            title = { Text("Opret ny gruppe") },
            text = {
                OutlinedTextField(
                    value = newGroupName,
                    onValueChange = { newGroupName = it },
                    label = { Text("Gruppens navn") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newGroupName.isNotBlank()) {
                        viewModel.addGroup(newGroupName)
                        newGroupName = ""
                        showAddGroupDialog = false
                    }
                }) {
                    Text("Opret")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddGroupDialog = false }) {
                    Text("Annuller")
                }
            }
        )
    }

    if (showAddPersonDialog) {
        AlertDialog(
            onDismissRequest = { showAddPersonDialog = false },
            title = { Text("Tilføj person / pager") },
            text = {
                OutlinedTextField(
                    value = newPersonName,
                    onValueChange = { newPersonName = it },
                    label = { Text("Personens navn") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newPersonName.isNotBlank() && uiState.groups.isNotEmpty()) {
                        viewModel.addPerson(newPersonName, uiState.groups[0].id)
                        newPersonName = ""
                        showAddPersonDialog = false
                    }
                }) {
                    Text("Tilføj")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPersonDialog = false }) {
                    Text("Annuller")
                }
            }
        )
    }
}
