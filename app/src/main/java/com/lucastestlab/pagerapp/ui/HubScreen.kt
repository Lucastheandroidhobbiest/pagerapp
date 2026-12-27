package com.lucastestlab.pagerapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.AlertDialog
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Card
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Surface
import androidx.compose.material.Tab
import androidx.compose.material.TabRow
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lucastestlab.pagerapp.model.DeviceRole
import com.lucastestlab.pagerapp.model.PagerGroup
import com.lucastestlab.pagerapp.model.PagerPerson
import com.lucastestlab.pagerapp.model.PagerTask
import com.lucastestlab.pagerapp.model.ReactionStatus
import com.lucastestlab.pagerapp.model.TargetType
import com.lucastestlab.pagerapp.model.TaskPriority
import com.lucastestlab.pagerapp.model.TaskTarget
import com.lucastestlab.pagerapp.ui.theme.PagerPalette
import com.lucastestlab.pagerapp.viewmodel.PagerAppUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HubScreen(
    state: PagerAppUiState,
    onSwitchRole: (DeviceRole) -> Unit,
    onRefreshNetwork: () -> Unit,
    onAddGroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onAddPerson: (String, String?) -> Unit,
    onAssignPersonToGroup: (String, String?) -> Unit,
    onDeletePerson: (String) -> Unit,
    onToggleTarget: (TaskTarget) -> Unit,
    onClearTargets: () -> Unit,
    onDispatchTask: (String, String, TaskPriority) -> Boolean,
    onDeleteTask: (String) -> Unit
) {
    var showAddGroupDialog by remember { mutableStateOf(false) }
    var showAddPersonDialog by remember { mutableStateOf(false) }
    var reassigningPerson by remember { mutableStateOf<PagerPerson?>(null) }

    // Tekstfelter starter altid helt tomme ("")
    var taskTitle by rememberSaveable { mutableStateOf("") }
    var taskDescription by rememberSaveable { mutableStateOf("") }
    var taskPriority by rememberSaveable { mutableStateOf(TaskPriority.NORMAL) }

    val onlineCount = state.people.count { it.isOnline }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PagerPalette.Background)
    ) {
        HubTopBar(
            state = state,
            onlineCount = onlineCount,
            onRefreshNetwork = onRefreshNetwork,
            onSwitchToPager = { onSwitchRole(DeviceRole.PAGER) }
        )

        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val isWide = maxWidth >= 680.dp
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HubDirectoryPane(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight(),
                        groups = state.groups,
                        people = state.people,
                        selectedTargets = state.selectedTargets,
                        onOpenAddGroup = { showAddGroupDialog = true },
                        onDeleteGroup = onDeleteGroup,
                        onOpenAddPerson = { showAddPersonDialog = true },
                        onReassignPerson = { reassigningPerson = it },
                        onDeletePerson = onDeletePerson,
                        onToggleTarget = onToggleTarget
                    )
                    HubDispatchAndFeedPane(
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight(),
                        selectedTargets = state.selectedTargets,
                        taskTitle = taskTitle,
                        onTaskTitleChange = { taskTitle = it },
                        taskDescription = taskDescription,
                        onTaskDescriptionChange = { taskDescription = it },
                        taskPriority = taskPriority,
                        onTaskPriorityChange = { taskPriority = it },
                        feedbackMessage = state.hubFeedbackMessage,
                        tasks = state.hubTasks,
                        onRemoveTarget = onToggleTarget,
                        onClearTargets = onClearTargets,
                        onSendTask = {
                            if (onDispatchTask(taskTitle, taskDescription, taskPriority)) {
                                taskTitle = ""
                                taskDescription = ""
                                taskPriority = TaskPriority.NORMAL
                            }
                        },
                        onDeleteTask = onDeleteTask
                    )
                }
            } else {
                var selectedTab by rememberSaveable { mutableStateOf(0) }
                Column(modifier = Modifier.fillMaxSize()) {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        backgroundColor = PagerPalette.Surface,
                        contentColor = PagerPalette.AccentAmber
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Grupper & Personer") }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Send & Oversigt (${state.hubTasks.size})") }
                        )
                    }
                    if (selectedTab == 0) {
                        HubDirectoryPane(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            groups = state.groups,
                            people = state.people,
                            selectedTargets = state.selectedTargets,
                            onOpenAddGroup = { showAddGroupDialog = true },
                            onDeleteGroup = onDeleteGroup,
                            onOpenAddPerson = { showAddPersonDialog = true },
                            onReassignPerson = { reassigningPerson = it },
                            onDeletePerson = onDeletePerson,
                            onToggleTarget = onToggleTarget
                        )
                    } else {
                        HubDispatchAndFeedPane(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            selectedTargets = state.selectedTargets,
                            taskTitle = taskTitle,
                            onTaskTitleChange = { taskTitle = it },
                            taskDescription = taskDescription,
                            onTaskDescriptionChange = { taskDescription = it },
                            taskPriority = taskPriority,
                            onTaskPriorityChange = { taskPriority = it },
                            feedbackMessage = state.hubFeedbackMessage,
                            tasks = state.hubTasks,
                            onRemoveTarget = onToggleTarget,
                            onClearTargets = onClearTargets,
                            onSendTask = {
                                if (onDispatchTask(taskTitle, taskDescription, taskPriority)) {
                                    taskTitle = ""
                                    taskDescription = ""
                                    taskPriority = TaskPriority.NORMAL
                                }
                            },
                            onDeleteTask = onDeleteTask
                        )
                    }
                }
            }
        }
    }

    if (showAddGroupDialog) {
        AddGroupDialog(
            onDismiss = { showAddGroupDialog = false },
            onConfirm = { name ->
                onAddGroup(name)
                showAddGroupDialog = false
            }
        )
    }

    if (showAddPersonDialog) {
        AddPersonDialog(
            groups = state.groups,
            onDismiss = { showAddPersonDialog = false },
            onConfirm = { name, groupId ->
                onAddPerson(name, groupId)
                showAddPersonDialog = false
            }
        )
    }

    reassigningPerson?.let { person ->
        AssignGroupDialog(
            person = person,
            groups = state.groups,
            onDismiss = { reassigningPerson = null },
            onSelectGroup = { newGroupId ->
                onAssignPersonToGroup(person.id, newGroupId)
                reassigningPerson = null
            }
        )
    }
}

@Composable
private fun HubTopBar(
    state: PagerAppUiState,
    onlineCount: Int,
    onRefreshNetwork: () -> Unit,
    onSwitchToPager: () -> Unit
) {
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
                        .background(if (state.hubServerRunning) PagerPalette.OnlineGreen else PagerPalette.UrgentRed)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CENTRAL HUB",
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp,
                        letterSpacing = 1.sp,
                        color = PagerPalette.AccentAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val ipLabel = if (state.hubLocalIp.isNotBlank()) {
                        "${state.hubLocalIp}:${state.hubPort}"
                    } else {
                        "Ingen lokal Wi-Fi IP"
                    }
                    Text(
                        text = "$ipLabel • $onlineCount online",
                        fontSize = 12.sp,
                        color = PagerPalette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRefreshNetwork, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Opdater netværk",
                        tint = PagerPalette.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                OutlinedButton(
                    onClick = onSwitchToPager,
                    border = BorderStroke(1.dp, PagerPalette.Border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        backgroundColor = PagerPalette.SurfaceElevated,
                        contentColor = PagerPalette.TextPrimary
                    )
                ) {
                    Text("Pager", fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun HubDirectoryPane(
    modifier: Modifier,
    groups: List<PagerGroup>,
    people: List<PagerPerson>,
    selectedTargets: List<TaskTarget>,
    onOpenAddGroup: () -> Unit,
    onDeleteGroup: (String) -> Unit,
    onOpenAddPerson: () -> Unit,
    onReassignPerson: (PagerPerson) -> Unit,
    onDeletePerson: (String) -> Unit,
    onToggleTarget: (TaskTarget) -> Unit
) {
    val allTarget = TaskTarget(TargetType.ALL, "ALL", "Alle enheder")
    val isAllSelected = selectedTargets.any { it.type == TargetType.ALL }
    val ungroupedPeople = people.filter { p -> p.groupId == null || groups.none { it.id == p.groupId } }

    Card(
        modifier = modifier,
        backgroundColor = PagerPalette.Surface,
        border = BorderStroke(1.dp, PagerPalette.Border),
        shape = RoundedCornerShape(12.dp)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "GRUPPER & INSTANSER",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 0.8.sp,
                        color = PagerPalette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallActionButton(label = "Gruppe", onClick = onOpenAddGroup)
                        SmallActionButton(label = "Person", onClick = onOpenAddPerson)
                    }
                }
            }

            item {
                SelectableTargetCard(
                    title = "Alle enheder",
                    subtitle = "Send til samtlige forbundne pagere (${people.count { it.isOnline }} online)",
                    selected = isAllSelected,
                    accentColor = PagerPalette.AccentAmber,
                    onClick = { onToggleTarget(allTarget) }
                )
            }

            item {
                Divider(color = PagerPalette.Border)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Grupper (${groups.size})",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = PagerPalette.AccentCyan
                )
            }

            if (groups.isEmpty()) {
                item {
                    Text(
                        text = "Ingen grupper endnu. Tryk på '+ Gruppe' for at oprette din første gruppe.",
                        fontSize = 12.sp,
                        color = PagerPalette.TextSecondary
                    )
                }
            } else {
                items(groups, key = { it.id }) { group ->
                    val members = people.filter { it.groupId == group.id }
                    val groupTarget = TaskTarget(TargetType.GROUP, group.id, "Gruppe: ${group.name}")
                    val groupSelected = selectedTargets.any { it.type == TargetType.GROUP && it.id == group.id }

                    GroupBlockCard(
                        group = group,
                        members = members,
                        groupSelected = groupSelected,
                        selectedTargets = selectedTargets,
                        onToggleGroup = { onToggleTarget(groupTarget) },
                        onDeleteGroup = { onDeleteGroup(group.id) },
                        onTogglePerson = { person ->
                            onToggleTarget(TaskTarget(TargetType.PERSON, person.id, person.name))
                        },
                        onReassignPerson = onReassignPerson,
                        onDeletePerson = onDeletePerson
                    )
                }
            }

            item {
                Divider(color = PagerPalette.Border)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Enkeltpersoner & Forbundne Pagere (${ungroupedPeople.size})",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = PagerPalette.AccentCyan
                )
            }

            if (ungroupedPeople.isEmpty()) {
                item {
                    Text(
                        text = "Når en telefon forbinder over Wi-Fi, dukker den automatisk op her – eller tryk '+ Person'.",
                        fontSize = 12.sp,
                        color = PagerPalette.TextSecondary
                    )
                }
            } else {
                items(ungroupedPeople, key = { it.id }) { person ->
                    val selected = selectedTargets.any { it.type == TargetType.PERSON && it.id == person.id }
                    PersonInstanceRow(
                        person = person,
                        selected = selected,
                        onToggle = {
                            onToggleTarget(TaskTarget(TargetType.PERSON, person.id, person.name))
                        },
                        onEditGroup = { onReassignPerson(person) },
                        onDelete = { onDeletePerson(person.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupBlockCard(
    group: PagerGroup,
    members: List<PagerPerson>,
    groupSelected: Boolean,
    selectedTargets: List<TaskTarget>,
    onToggleGroup: () -> Unit,
    onDeleteGroup: () -> Unit,
    onTogglePerson: (PagerPerson) -> Unit,
    onReassignPerson: (PagerPerson) -> Unit,
    onDeletePerson: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (groupSelected) Color(0xFF1F2D42) else PagerPalette.SurfaceElevated,
        border = BorderStroke(
            width = if (groupSelected) 2.dp else 1.dp,
            color = if (groupSelected) PagerPalette.AccentAmber else PagerPalette.Border
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleGroup() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    SelectionCheckBadge(selected = groupSelected)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = group.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = PagerPalette.TextPrimary
                        )
                        val onlineInGroup = members.count { it.isOnline }
                        Text(
                            text = "Hel gruppe • ${members.size} instans${if (members.size == 1) "" else "er"} ($onlineInGroup online)",
                            fontSize = 11.sp,
                            color = PagerPalette.TextSecondary
                        )
                    }
                }
                IconButton(onClick = onDeleteGroup, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Slet gruppe",
                        tint = PagerPalette.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (members.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier.padding(start = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    members.forEach { member ->
                        val memberSelected = selectedTargets.any {
                            it.type == TargetType.PERSON && it.id == member.id
                        }
                        PersonInstanceRow(
                            person = member,
                            selected = memberSelected,
                            onToggle = { onTogglePerson(member) },
                            onEditGroup = { onReassignPerson(member) },
                            onDelete = { onDeletePerson(member.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonInstanceRow(
    person: PagerPerson,
    selected: Boolean,
    onToggle: () -> Unit,
    onEditGroup: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) Color(0xFF263449) else PagerPalette.Background,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) PagerPalette.AccentCyan else PagerPalette.Border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (person.isOnline) PagerPalette.OnlineGreen else Color(0xFF64748B))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = if (selected) PagerPalette.AccentCyan else PagerPalette.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = person.name,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = PagerPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val statusText = if (person.isOnline) {
                        "Online${if (person.lastSeenIp.isNotBlank()) " • ${person.lastSeenIp}" else ""}"
                    } else {
                        "Offline"
                    }
                    Text(
                        text = statusText,
                        fontSize = 11.sp,
                        color = if (person.isOnline) PagerPalette.OnlineGreen else PagerPalette.TextSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onEditGroup, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Skift gruppe",
                        tint = PagerPalette.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fjern person",
                        tint = PagerPalette.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HubDispatchAndFeedPane(
    modifier: Modifier,
    selectedTargets: List<TaskTarget>,
    taskTitle: String,
    onTaskTitleChange: (String) -> Unit,
    taskDescription: String,
    onTaskDescriptionChange: (String) -> Unit,
    taskPriority: TaskPriority,
    onTaskPriorityChange: (TaskPriority) -> Unit,
    feedbackMessage: String?,
    tasks: List<PagerTask>,
    onRemoveTarget: (TaskTarget) -> Unit,
    onClearTargets: () -> Unit,
    onSendTask: () -> Unit,
    onDeleteTask: (String) -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Opgave-komponist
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NY PAGER-OPGAVE",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp,
                        color = PagerPalette.AccentAmber
                    )
                    if (selectedTargets.isNotEmpty()) {
                        Text(
                            text = "Ryd modtagere",
                            fontSize = 12.sp,
                            color = PagerPalette.TextSecondary,
                            modifier = Modifier.clickable { onClearTargets() }
                        )
                    }
                }

                // Valgte modtagere
                if (selectedTargets.isEmpty()) {
                    Surface(
                        color = PagerPalette.Background,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, PagerPalette.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Vælg en gruppe, en instans i en gruppe eller enkeltpersoner til venstre.",
                            fontSize = 12.sp,
                            color = PagerPalette.TextSecondary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        selectedTargets.forEach { target ->
                            Surface(
                                color = PagerPalette.SurfaceElevated,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, PagerPalette.AccentAmber)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clickable { onRemoveTarget(target) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = target.label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PagerPalette.TextPrimary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Fjern",
                                        tint = PagerPalette.AccentAmber,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = taskTitle,
                    onValueChange = onTaskTitleChange,
                    placeholder = { Text("Opgave-overskrift...") },
                    singleLine = true,
                    colors = consoleTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = taskDescription,
                    onValueChange = onTaskDescriptionChange,
                    placeholder = { Text("Skriv opgaven eller beskeden her...") },
                    maxLines = 4,
                    colors = consoleTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PriorityChip(
                            label = TaskPriority.NORMAL.labelDa,
                            selected = taskPriority == TaskPriority.NORMAL,
                            color = PagerPalette.AccentCyan,
                            onClick = { onTaskPriorityChange(TaskPriority.NORMAL) }
                        )
                        PriorityChip(
                            label = TaskPriority.URGENT.labelDa,
                            selected = taskPriority == TaskPriority.URGENT,
                            color = PagerPalette.UrgentRed,
                            onClick = { onTaskPriorityChange(TaskPriority.URGENT) }
                        )
                    }

                    Button(
                        onClick = onSendTask,
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = PagerPalette.AccentAmber,
                            contentColor = Color(0xFF0F172A)
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SEND OPGAVE", fontWeight = FontWeight.Black)
                    }
                }

                if (!feedbackMessage.isNullOrBlank()) {
                    Text(
                        text = feedbackMessage,
                        fontSize = 12.sp,
                        color = PagerPalette.OnlineGreen,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Live Opgave-oversigt
        Card(
            backgroundColor = PagerPalette.Surface,
            border = BorderStroke(1.dp, PagerPalette.Border),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                Text(
                    text = "LIVE OPGAVE-OVERSIGT (${tasks.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 1.sp,
                    color = PagerPalette.TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (tasks.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Ingen sendte opgaver endnu.\nNår du sender en opgave, ser du reaktioner live her.",
                            fontSize = 13.sp,
                            color = PagerPalette.TextSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(tasks, key = { it.id }) { task ->
                            HubTaskStatusCard(task = task, onDelete = { onDeleteTask(task.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HubTaskStatusCard(
    task: PagerTask,
    onDelete: () -> Unit
) {
    val timeText = remember(task.createdAtMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(task.createdAtMillis))
    }
    val priorityColor = if (task.priority == TaskPriority.URGENT) PagerPalette.UrgentRed else PagerPalette.AccentCyan

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = PagerPalette.SurfaceElevated,
        border = BorderStroke(1.dp, PagerPalette.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = priorityColor.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = task.priority.labelDa.uppercase(),
                            color = priorityColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeText,
                        fontSize = 12.sp,
                        color = PagerPalette.TextSecondary
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(26.dp)) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Slet opgave",
                        tint = PagerPalette.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = task.title,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = PagerPalette.TextPrimary
            )
            if (task.description.isNotBlank() && task.description != task.title) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = task.description,
                    fontSize = 13.sp,
                    color = PagerPalette.TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Til: ${task.targets.joinToString(", ") { it.label }}",
                fontSize = 12.sp,
                color = PagerPalette.AccentAmber
            )

            Spacer(modifier = Modifier.height(8.dp))
            if (task.reactions.isEmpty()) {
                Text(
                    text = "Status: Afventer reaktion fra pager...",
                    fontSize = 12.sp,
                    color = PagerPalette.TextSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    task.reactions.values.forEach { reaction ->
                        val statusColor = reactionColor(reaction.status)
                        Surface(
                            color = statusColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${reaction.personName}: ${reaction.status.labelDa}" +
                                        if (reaction.note.isNotBlank()) " – \"${reaction.note}\"" else "",
                                    color = statusColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableTargetCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accentColor.copy(alpha = 0.16f) else PagerPalette.SurfaceElevated,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accentColor else PagerPalette.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SelectionCheckBadge(selected = selected)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PagerPalette.TextPrimary)
                Text(subtitle, fontSize = 11.sp, color = PagerPalette.TextSecondary)
            }
        }
    }
}

@Composable
private fun SelectionCheckBadge(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(if (selected) PagerPalette.AccentAmber else PagerPalette.Background),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = Color(0xFF0F172A),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun SmallActionButton(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = PagerPalette.SurfaceElevated,
        border = BorderStroke(1.dp, PagerPalette.AccentAmber),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = PagerPalette.AccentAmber,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = PagerPalette.TextPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun PriorityChip(
    label: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) color.copy(alpha = 0.22f) else PagerPalette.Background,
        border = BorderStroke(1.dp, if (selected) color else PagerPalette.Border),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            color = if (selected) color else PagerPalette.TextSecondary,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun AddGroupDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var groupName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        backgroundColor = PagerPalette.Surface,
        title = { Text("Opret ny gruppe", color = PagerPalette.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = groupName,
                onValueChange = { groupName = it },
                placeholder = { Text("Skriv gruppenavn...") },
                singleLine = true,
                colors = consoleTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (groupName.isNotBlank()) onConfirm(groupName) },
                enabled = groupName.isNotBlank()
            ) {
                Text("Opret")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuller", color = PagerPalette.TextSecondary)
            }
        }
    )
}

@Composable
private fun AddPersonDialog(
    groups: List<PagerGroup>,
    onDismiss: () -> Unit,
    onConfirm: (String, String?) -> Unit
) {
    var personName by remember { mutableStateOf("") }
    var selectedGroupId by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        backgroundColor = PagerPalette.Surface,
        title = { Text("Tilføj person / instans", color = PagerPalette.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    placeholder = { Text("Skriv navn...") },
                    singleLine = true,
                    colors = consoleTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (groups.isNotEmpty()) {
                    Text("Valgfri gruppe:", fontSize = 12.sp, color = PagerPalette.TextSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PriorityChip(
                            label = "Ingen",
                            selected = selectedGroupId == null,
                            color = PagerPalette.AccentCyan,
                            onClick = { selectedGroupId = null }
                        )
                        groups.forEach { group ->
                            PriorityChip(
                                label = group.name,
                                selected = selectedGroupId == group.id,
                                color = PagerPalette.AccentAmber,
                                onClick = { selectedGroupId = group.id }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (personName.isNotBlank()) onConfirm(personName, selectedGroupId) },
                enabled = personName.isNotBlank()
            ) {
                Text("Tilføj")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuller", color = PagerPalette.TextSecondary)
            }
        }
    )
}

@Composable
private fun AssignGroupDialog(
    person: PagerPerson,
    groups: List<PagerGroup>,
    onDismiss: () -> Unit,
    onSelectGroup: (String?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        backgroundColor = PagerPalette.Surface,
        title = { Text("Gruppe for ${person.name}", color = PagerPalette.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onSelectGroup(null) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Ingen gruppe")
                }
                groups.forEach { group ->
                    OutlinedButton(
                        onClick = { onSelectGroup(group.id) },
                        border = BorderStroke(
                            1.dp,
                            if (person.groupId == group.id) PagerPalette.AccentAmber else PagerPalette.Border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(group.name)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Luk", color = PagerPalette.TextSecondary)
            }
        }
    )
}

@Composable
internal fun consoleTextFieldColors() = TextFieldDefaults.outlinedTextFieldColors(
    textColor = PagerPalette.TextPrimary,
    placeholderColor = PagerPalette.TextSecondary,
    cursorColor = PagerPalette.AccentAmber,
    focusedBorderColor = PagerPalette.AccentAmber,
    unfocusedBorderColor = PagerPalette.Border,
    backgroundColor = PagerPalette.Background
)

internal fun reactionColor(status: ReactionStatus): Color = when (status) {
    ReactionStatus.SENT -> PagerPalette.TextSecondary
    ReactionStatus.RECEIVED -> PagerPalette.AccentCyan
    ReactionStatus.IN_PROGRESS -> PagerPalette.InProgressBlue
    ReactionStatus.DONE -> PagerPalette.OnlineGreen
    ReactionStatus.CANNOT -> PagerPalette.DeclinedOrange
}
