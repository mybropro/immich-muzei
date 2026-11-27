package dev.abdus.apps.immich.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.abdus.apps.immich.api.ImmichClient
import dev.abdus.apps.immich.data.AppPreferences
import dev.abdus.apps.immich.data.ImmichConfig
import dev.abdus.apps.immich.data.ImmichPersonUiModel
import dev.abdus.apps.immich.data.ImmichRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PeoplePickerUiState(
    val config: ImmichConfig,
    val people: List<ImmichPersonUiModel>,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class PeoplePickerViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AppPreferences(application)

    private val _state = MutableStateFlow(PeoplePickerUiState(prefs.current(), prefs.getCachedPeople()))
    val state: StateFlow<PeoplePickerUiState> = _state

    private var loadJob: Job? = null

    companion object {
        private const val TAG = "PeoplePickerVM"
    }

    init {
        viewModelScope.launch {
            prefs.configFlow.collect { config -> _state.update { it.copy(config = config) } }
        }
    }

    fun refreshFromApi() {
        val client = ImmichClient.fromConfig(prefs.current()) ?: return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val people = ImmichRepository(client).fetchPeople()
                prefs.saveCachedPeople(people)
                _state.update { it.copy(people = people, isLoading = false) }
            } catch (e: Exception) {
                Log.e(TAG, "Error loading people", e)
                _state.update { it.copy(isLoading = false, errorMessage = e.message) }
            }
        }
    }

    fun togglePerson(id: String) {
        val selection = _state.value.config.selectedPersonIds
        prefs.updateSelectedPeople(if (id in selection) selection - id else selection + id)
    }
}
