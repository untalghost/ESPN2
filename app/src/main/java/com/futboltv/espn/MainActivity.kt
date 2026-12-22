package com.futboltv.espn

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.futboltv.espn.data.repository.IPTVRepository
import com.futboltv.espn.server.EmbeddedWebServer
import com.futboltv.espn.ui.theme.ESPNTheme
import com.futboltv.espn.ui.tv.TVScreen
import com.futboltv.espn.ui.viewmodel.ChannelsViewModel
import com.futboltv.espn.ui.viewmodel.MatchViewModel
import com.futboltv.espn.ui.viewmodel.SettingsViewModel
import com.futboltv.espn.ui.viewmodel.TVMainViewModel
import com.futboltv.espn.ui.viewmodel.TVPlayerViewModel

class MainActivity : ComponentActivity() {

    private lateinit var repository: IPTVRepository
    private lateinit var embeddedWebServer: EmbeddedWebServer

    private val mainViewModel: TVMainViewModel by viewModels {
        TVMainViewModel.Factory(applicationContext, repository, embeddedWebServer)
    }

    private val matchViewModel: MatchViewModel by viewModels {
        MatchViewModel.Factory(repository)
    }

    private val channelsViewModel: ChannelsViewModel by viewModels {
        ChannelsViewModel.Factory(repository)
    }

    private val settingsViewModel: SettingsViewModel by viewModels {
        SettingsViewModel.Factory(applicationContext, repository, embeddedWebServer)
    }

    private val playerViewModel: TVPlayerViewModel by viewModels {
        TVPlayerViewModel.Factory(application, repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repository = IPTVRepository(applicationContext)
        embeddedWebServer = EmbeddedWebServer(applicationContext)

        setContent {
            ESPNTheme {
                TVScreen(
                    mainViewModel = mainViewModel,
                    matchViewModel = matchViewModel,
                    channelsViewModel = channelsViewModel,
                    settingsViewModel = settingsViewModel,
                    playerViewModel = playerViewModel
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        mainViewModel.onAppResumed()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::embeddedWebServer.isInitialized) {
            embeddedWebServer.stopServer()
        }
    }
}
