package com.oldsoul.aichat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.oldsoul.aichat.ui.chat.ChatScreen
import com.oldsoul.aichat.ui.crorepati.CrorepatiRoute
import com.oldsoul.aichat.ui.interviewer.MockInterviewerRoute
import com.oldsoul.aichat.ui.ondevice.CanPhoneRunAiScreen
import com.oldsoul.aichat.ui.ondevice.HarnessScreen
import com.oldsoul.aichat.ui.ondevice.ModelBenchScreen
import com.oldsoul.aichat.ui.ondevice.ModelSetupScreen
import com.oldsoul.aichat.ui.ondevice.OfflineSummariserScreen
import com.oldsoul.aichat.ui.ondevice.OnDeviceChatScreen
import com.oldsoul.aichat.ui.roast.RoastScreen
import com.oldsoul.aichat.ui.router.HybridChatScreen
import com.oldsoul.aichat.ui.router.HybridRouterViewModel
import com.oldsoul.aichat.ui.router.RouteLogScreen
import com.oldsoul.aichat.ui.router.RouterSettingsScreen
import com.oldsoul.aichat.ui.sampling.SamplingPlaygroundScreen
import com.oldsoul.aichat.ui.theme.AIChatDay1Theme
import com.oldsoul.aichat.ui.yaad.MeaningLabScreen
import com.oldsoul.aichat.ui.yaad.YaadAskScreen
import com.oldsoul.aichat.ui.yaad.YaadSearchScreen
import com.oldsoul.aichat.ui.yaad.YaadSearchViewModel
import com.oldsoul.aichat.ui.yaad.YaadSnapScreen
import kotlinx.coroutines.launch

private enum class AppDestination(val label: String) {
    Chat("AI Chat"),
    SamplingPlayground("Sampling Playground"),
    Roast("Roast Code"),
    Interview("Mock Interviewer"),
    Crorepati("AI Crorepati"),
    OnDevice("Can my phone run AI?"),
    OfflineSummariser("Offline summariser"),
    OnDeviceChat("On-device chat"),
    ModelBench("Model bench"),
    ModelSetup("Model setup"),
    Harness("Harness"),
    HybridChat("Hybrid chat"),
    RouterSettings("Router settings"),
    RouteLog("Route log"),
    Yaad("Yaad (Snap)"),
    MeaningLab("Meaning lab"),
    YaadSearch("Yaad (Search)"),
    YaadAsk("Yaad (Ask)")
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
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val hybridRouterViewModel: HybridRouterViewModel = viewModel()
    val yaadSearchViewModel: YaadSearchViewModel = viewModel()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> hybridRouterViewModel.onForeground()
                Lifecycle.Event.ON_STOP -> hybridRouterViewModel.onBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "AI 31 Day Challenge",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                    )
                    AppDestination.entries.forEach { destination ->
                        NavigationDrawerItem(
                            label = { Text(destination.label) },
                            selected = selectedDestination == destination,
                            onClick = {
                                selectedDestination = destination
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                if (selectedDestination != AppDestination.Crorepati &&
                    selectedDestination != AppDestination.OnDeviceChat
                ) {
                    TopAppBar(
                        title = { Text(selectedDestination.label) },
                        navigationIcon = {
                            val iconTint = MaterialTheme.colorScheme.onSurface
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Canvas(modifier = Modifier.size(24.dp)) {
                                    val strokeWidth = 2.2.dp.toPx()
                                    val left = 3.dp.toPx()
                                    val right = size.width - 3.dp.toPx()
                                    listOf(
                                        6.dp.toPx(),
                                        size.height / 2f,
                                        size.height - 6.dp.toPx()
                                    ).forEach { y ->
                                        drawLine(
                                            color = iconTint,
                                            start = Offset(left, y),
                                            end = Offset(right, y),
                                            strokeWidth = strokeWidth,
                                            cap = StrokeCap.Round
                                        )
                                    }
                                }
                            }
                        }
                    )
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
                    AppDestination.Crorepati -> CrorepatiRoute(
                        onOpenDrawer = { scope.launch { drawerState.open() } }
                    )
                    AppDestination.OnDevice -> CanPhoneRunAiScreen()
                    AppDestination.OfflineSummariser -> OfflineSummariserScreen()
                    AppDestination.OnDeviceChat -> OnDeviceChatScreen(
                        onOpenDrawer = { scope.launch { drawerState.open() } }
                    )
                    AppDestination.ModelBench -> ModelBenchScreen(
                        onOpenDrawer = { scope.launch { drawerState.open() } }
                    )
                    AppDestination.ModelSetup -> ModelSetupScreen(
                        onReadyToChat = { selectedDestination = AppDestination.OnDeviceChat }
                    )
                    AppDestination.Harness -> HarnessScreen()
                    AppDestination.HybridChat -> HybridChatScreen(
                        viewModel = hybridRouterViewModel,
                        onOpenSettings = { selectedDestination = AppDestination.RouterSettings },
                        onOpenModelDownload = { selectedDestination = AppDestination.ModelSetup }
                    )
                    AppDestination.RouterSettings -> RouterSettingsScreen(
                        viewModel = hybridRouterViewModel
                    )
                    AppDestination.RouteLog -> RouteLogScreen(
                        viewModel = hybridRouterViewModel
                    )
                    AppDestination.Yaad -> YaadSnapScreen()
                    AppDestination.MeaningLab -> MeaningLabScreen()
                    AppDestination.YaadSearch -> YaadSearchScreen(
                        searchViewModel = yaadSearchViewModel
                    )
                    AppDestination.YaadAsk -> YaadAskScreen(
                        onSearchInstead = { query ->
                            yaadSearchViewModel.searchWithQuery(query)
                            selectedDestination = AppDestination.YaadSearch
                        }
                    )
                }
            }
        }
    }
}
