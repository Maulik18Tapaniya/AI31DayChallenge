package com.oldsoul.aichat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.oldsoul.aichat.ui.chat.ChatScreen
import com.oldsoul.aichat.ui.interviewer.MockInterviewerRoute
import com.oldsoul.aichat.ui.roast.RoastScreen
import com.oldsoul.aichat.ui.sampling.SamplingPlaygroundScreen
import com.oldsoul.aichat.ui.theme.AIChatDay1Theme

private enum class AppDestination(val label: String) {
    Chat("Chat"),
    SamplingPlayground("Sampling"),
    Roast("Roast"),
    Interview("Interview")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AIChatDay1Theme {
                AIChatApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AIChatApp() {
    var selectedDestination by rememberSaveable { mutableStateOf(AppDestination.Chat) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            PrimaryTabRow(
                selectedTabIndex = selectedDestination.ordinal,
                modifier = Modifier.statusBarsPadding()
            ) {
                AppDestination.entries.forEach { destination ->
                    Tab(
                        selected = selectedDestination == destination,
                        onClick = { selectedDestination = destination },
                        text = { Text(text = destination.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            when (selectedDestination) {
                AppDestination.Chat -> ChatScreen()
                AppDestination.SamplingPlayground -> SamplingPlaygroundScreen()
                AppDestination.Roast -> RoastScreen()
                AppDestination.Interview -> MockInterviewerRoute()
            }
        }
    }
}
