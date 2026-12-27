package com.lucastestlab.pagerapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lucastestlab.pagerapp.model.DeviceRole
import com.lucastestlab.pagerapp.ui.HubScreen
import com.lucastestlab.pagerapp.ui.PagerScreen
import com.lucastestlab.pagerapp.ui.theme.PagerPalette
import com.lucastestlab.pagerapp.ui.theme.PagerTheme
import com.lucastestlab.pagerapp.viewmodel.PagerAppViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PagerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = PagerPalette.Background
                ) {
                    val pagerViewModel: PagerAppViewModel = viewModel()
                    val uiState by pagerViewModel.uiState.collectAsState()

                    if (uiState.role == DeviceRole.CENTRAL_HUB) {
                        HubScreen(viewModel = pagerViewModel, uiState = uiState)
                    } else {
                        PagerScreen(viewModel = pagerViewModel, uiState = uiState)
                    }
                }
            }
        }
    }
}
