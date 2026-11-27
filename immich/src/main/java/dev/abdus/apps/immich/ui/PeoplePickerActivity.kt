package dev.abdus.apps.immich.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.abdus.apps.immich.ui.screens.PeoplePickerScreen

class PeoplePickerActivity : ComponentActivity() {
    private val viewModel: PeoplePickerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Refresh people from API when picker is opened
        viewModel.refreshFromApi()

        setContent {
            ImmichTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                val imageLoader = ImmichImageLoader.get(this)
                PeoplePickerScreen(
                    state = state,
                    imageLoader = imageLoader,
                    onPersonClick = viewModel::togglePerson,
                    onRefresh = viewModel::refreshFromApi,
                    onBack = { finish() }
                )
            }
        }
    }
}
