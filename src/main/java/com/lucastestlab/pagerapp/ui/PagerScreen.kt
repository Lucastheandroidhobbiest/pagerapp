package com.lucastestlab.pagerapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
fun PagerScreen(viewModel: PagerAppViewModel, uiState: PagerAppUiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PagerPalette.Background)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = "PAGER MODE", color = Color(0xFF38BDF8), fontSize = 24.sp, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(16.dp))
        Text(text = "Forbundet til Central Hub", color = PagerPalette.TextSecondary, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = { viewModel.switchRole(DeviceRole.CENTRAL_HUB) },
            colors = ButtonDefaults.buttonColors(containerColor = PagerPalette.Primary)
        ) {
            Text(text = "Tilbage til Central Hub", color = PagerPalette.OnPrimary)
        }
    }
}
