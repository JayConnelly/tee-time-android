package com.jayconnelly.teetime.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jayconnelly.teetime.data.PhoneSettings
import com.jayconnelly.teetime.data.SettingsStore
import com.jayconnelly.teetime.data.TeeTimeApi
import com.jayconnelly.teetime.data.TeeTimeCache
import com.jayconnelly.teetime.data.TeeTimeRepository
import com.jayconnelly.teetime.model.TeeTimeSnapshot
import com.jayconnelly.teetime.voice.GeminiVoice
import com.jayconnelly.teetime.voice.ScheduleSpeaker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HomeUiState(
    val snapshot: TeeTimeSnapshot? = null,
    val settings: PhoneSettings = PhoneSettings(),
    val showSettings: Boolean = false,
    val busy: Boolean = false,
    val talking: Boolean = false,
    val message: String? = null,
)

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val settingsStore = SettingsStore(app)
    private val repository = TeeTimeRepository(TeeTimeApi(), TeeTimeCache(app), settingsStore)
    private val speaker = ScheduleSpeaker(app)
    private val voice = GeminiVoice(app, repository, viewModelScope)

    private val _state = MutableStateFlow(
        HomeUiState(
            snapshot = repository.cached(),
            settings = settingsStore.load(),
        ),
    )
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    fun showSettings(show: Boolean) {
        _state.update { it.copy(showSettings = show, settings = settingsStore.load(), message = null) }
    }

    fun saveSettings(settings: PhoneSettings) {
        settingsStore.save(settings)
        _state.update { it.copy(settings = settings, showSettings = false, message = "Saved.") }
    }

    fun testConnection() {
        launch("Checking the PC…") {
            repository.testConnection()
        }
    }

    fun sync() {
        launch("Fetching the saved snapshot…") {
            val snapshot = repository.sync()
            _state.update { it.copy(snapshot = snapshot) }
            "Saved ${snapshot.teeTimes.size} tee times on this phone."
        }
    }

    fun readAloud() {
        val snapshot = _state.value.snapshot
        val text = snapshot?.spoken() ?: "I don't have any tee times saved on this phone yet."
        speaker.speak(text)
        _state.update { it.copy(message = text) }
    }

    fun startTalking() {
        voice.start(
            onReady = { _state.update { it.copy(talking = true, message = "Listening.") } },
            onError = { message -> _state.update { it.copy(talking = false, message = message) } },
        )
    }

    fun stopTalking() {
        voice.stop()
        _state.update {
            it.copy(talking = false, snapshot = repository.cached(), message = "Stopped.")
        }
    }

    override fun onCleared() {
        voice.stop()
        speaker.shutdown()
        super.onCleared()
    }

    private fun launch(pending: String, block: suspend () -> String) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = pending) }
            val message = try {
                withContext(Dispatchers.IO) { block() }
            } catch (error: Exception) {
                error.message ?: "Something went wrong."
            }
            _state.update { it.copy(busy = false, message = message, snapshot = repository.cached() ?: it.snapshot) }
        }
    }
}
