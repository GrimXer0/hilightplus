package com.hilight.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        val store = Store.get(this)
        store.shizuku.requestPermissionIfNeeded()
        setContent {
            HiLightTheme {
                App(store)
            }
        }
    }

    /** Without this the app's own notifications are dropped, including the Setup self test. */
    private fun requestNotificationPermissionIfNeeded() {
        val perm = android.Manifest.permission.POST_NOTIFICATIONS
        if (checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(perm), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        Store.get(this).apply {
            shizuku.requestPermissionIfNeeded()
            syncForegroundWatcher()
            refreshStatus()
        }
    }

    /** A test the user started by hand must not outlive the screen they started it from. */
    override fun onStop() {
        super.onStop()
        Store.get(this).stopPreview()
    }
}

private enum class AppScreen {
    DASHBOARD,
    SETUP,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun App(store: Store) {
    var screen by rememberSaveable { mutableStateOf(AppScreen.DASHBOARD) }
    val status by store.status.collectAsStateWithLifecycle()
    val active by store.activeTransport.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    BackHandler(enabled = screen != AppScreen.DASHBOARD) {
        screen = AppScreen.DASHBOARD
    }

    // Tied to the lifecycle, not just the composition: a plain LaunchedEffect keeps its coroutine
    // running once the activity stops, so this polled the helper over binder and file I/O every 1.5s
    // in the background, for a screen nobody was looking at.
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                store.refreshStatus()
                delay(1500)
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (screen == AppScreen.SETUP) {
                        IconButton(onClick = { screen = AppScreen.DASHBOARD }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.dashboard_back_content_desc),
                            )
                        }
                    }
                },
                title = {
                    if (screen == AppScreen.SETUP) {
                        Text(
                            text = stringResource(R.string.tab_setup),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = "HiLight Studio logo",
                                modifier = Modifier.size(32.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                    }
                },
                actions = {
                    val rendererConnected = store.isRendererConnectedForUi(status)
                    LivePill(
                        text = if (rendererConnected) {
                            stringResource(
                                R.string.main_connected_pill,
                                status.ledCount,
                                stringResource(active.labelRes),
                            )
                        } else {
                            stringResource(R.string.main_not_connected)
                        },
                        ok = rendererConnected,
                        modifier = Modifier.padding(end = 4.dp),
                    )

                    if (screen == AppScreen.DASHBOARD) {
                        IconButton(onClick = { screen = AppScreen.SETUP }) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.dashboard_settings_content_desc),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { pad ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = pad.calculateTopPadding()),
        ) {
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    val forward = targetState == AppScreen.SETUP
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally(tween(300)) { w -> dir * w / 6 } + fadeIn(tween(200)))
                        .togetherWith(
                            slideOutHorizontally(tween(300)) { w -> -dir * w / 6 } + fadeOut(tween(150))
                        )
                },
                label = "screenTransition",
                modifier = Modifier.fillMaxSize(),
            ) { currentScreen ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    when (currentScreen) {
                        AppScreen.DASHBOARD -> DashboardScreen(store)
                        AppScreen.SETUP -> SetupScreen(store)
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}
