package com.lucastestlab.pagerapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import com.lucastestlab.pagerapp.model.DeviceRole
import com.lucastestlab.pagerapp.ui.HubScreen
import com.lucastestlab.pagerapp.ui.PagerScreen
import com.lucastestlab.pagerapp.ui.theme.PagerPalette
import com.lucastestlab.pagerapp.ui.theme.PagerTheme
import com.lucastestlab.pagerapp.viewmodel.PagerAppViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: PagerAppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            PagerTheme {
                Surface(
                    color = PagerPalette.Background,
                    modifier = Modifier.fillMaxSize()
                ) {
                    PagerServiceRoot(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun PagerServiceRoot(viewModel: PagerAppViewModel) {
    val configuration = LocalConfiguration.current
    val defaultRole = if (configuration.smallestScreenWidthDp >= 600) {
        DeviceRole.HUB
    } else {
        DeviceRole.PAGER
    }

    LaunchedEffect(defaultRole) {
        viewModel.initialize(defaultRole)
    }

    val state by viewModel.uiState.collectAsState()

    if (!state.isInitialized) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = PagerPalette.AccentAmber)
        }
        return
    }

    when (state.role) {
        DeviceRole.HUB -> HubScreen(
            state = state,
            onSwitchRole = viewModel::switchRole,
            onRefreshNetwork = viewModel::refreshHubNetworkInfo,
            onAddGroup = viewModel::addGroup,
            onDeleteGroup = viewModel::deleteGroup,
            onAddPerson = viewModel::addPerson,
            onAssignPersonToGroup = viewModel::assignPersonToGroup,
            onDeletePerson = viewModel::deletePerson,
            onToggleTarget = viewModel::toggleTarget,
            onClearTargets = viewModel::clearSelectedTargets,
            onDispatchTask = viewModel::dispatchTask,
            onDeleteTask = viewModel::deleteHubTask
        )
        DeviceRole.PAGER -> PagerScreen(
            state = state,
            onSwitchRole = viewModel::switchRole,
            onConnectToHub = viewModel::connectToHub,
            onDisconnect = viewModel::disconnectFromHub,
            onUpdateProfile = viewModel::updatePagerProfile,
            onUpdateAlertSettings = viewModel::updateAlertSettings,
            onTestAlert = viewModel::testPagerAlert,
            onDismissActiveAlert = viewModel::dismissActiveAlert,
            onReactToTask = viewModel::reactToTask,
            onClearInbox = viewModel::clearPagerInbox
        )
    }
}
