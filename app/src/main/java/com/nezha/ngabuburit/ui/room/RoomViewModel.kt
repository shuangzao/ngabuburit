package com.nezha.ngabuburit.ui.room
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.data.model.ChatMessage
import com.nezha.ngabuburit.data.model.RoomDetailResponse
import com.nezha.ngabuburit.ui.common.UiState
import com.nezha.ngabuburit.ui.common.userMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import io.sentry.Sentry
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel class RoomViewModel @Inject constructor(private val repo: Repository) : ViewModel() {
    private val _room = MutableStateFlow<UiState<RoomDetailResponse>>(UiState.Loading)
    val room: StateFlow<UiState<RoomDetailResponse>> = _room
    private val _chat = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chat: StateFlow<List<ChatMessage>> = _chat
    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val errors: SharedFlow<String> = _errors
    /** true bila TURN Cloudflare aktif dari backend, false = STUN saja. */
    private val _turn = MutableStateFlow<Boolean?>(null)
    val turn: StateFlow<Boolean?> = _turn
    private var pollJob: Job? = null

    fun join(id: Long) {
        viewModelScope.launch {
            _room.value = UiState.Loading
            // Satu kali ulang otomatis: server VPS kadang lambat bangun.
            var last: Throwable? = null
            repeat(2) { attempt ->
                runCatching { repo.join(id) }
                    .onSuccess { detail ->
                        _room.value = UiState.Success(detail)
                        refreshChat(id)
                        startPolling(id)
                        loadIce()
                        return@launch
                    }
                    .onFailure { last = it; if (attempt == 0) delay(1500) }
            }
            last?.let { Sentry.captureException(it) }
            _room.value = UiState.Error(last?.userMessage() ?: "Tidak bisa terhubung ke server. Coba lagi.")
        }
    }

    private fun loadIce() {
        viewModelScope.launch {
            runCatching { repo.ice() }
                .onSuccess { _turn.value = it.turn_configured }
                .onFailure { _turn.value = false }
        }
    }

    private fun startPolling(id: Long) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay(4000)
                refreshChat(id)
                runCatching { repo.room(id) }.onSuccess { _room.value = UiState.Success(it) }
            }
        }
    }

    private suspend fun refreshChat(id: Long) {
        runCatching { repo.messages(id) }.onSuccess { fresh ->
            if (fresh != _chat.value) _chat.value = fresh
        }
    }

    fun send(id: Long, body: String, onFailed: () -> Unit) {
        viewModelScope.launch {
            runCatching { repo.sendMessage(id, body) }
                .onSuccess { _chat.value = it }
                .onFailure {
                    Sentry.captureException(it)
                    _errors.tryEmit(it.userMessage())
                    onFailed()
                }
        }
    }

    fun leave(id: Long) {
        pollJob?.cancel()
        viewModelScope.launch { repo.leave(id) }
    }
}
