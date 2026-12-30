package com.nezha.ngabuburit.ui.room
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.data.RoomCache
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

@HiltViewModel class RoomViewModel @Inject constructor(
    private val repo: Repository, private val cache: RoomCache
) : ViewModel() {
    private val _room = MutableStateFlow<UiState<RoomDetailResponse>>(UiState.Loading)
    val room: StateFlow<UiState<RoomDetailResponse>> = _room
    private val _chat = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chat: StateFlow<List<ChatMessage>> = _chat
    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val errors: SharedFlow<String> = _errors
    private val _turn = MutableStateFlow<Boolean?>(null)
    val turn: StateFlow<Boolean?> = _turn
    // State sesi room: mic, angkat tangan, siapa yang bicara.
    private val _micOn = MutableStateFlow(false)
    val micOn: StateFlow<Boolean> = _micOn
    private val _handRaised = MutableStateFlow(false)
    val handRaised: StateFlow<Boolean> = _handRaised
    private val _speakingId = MutableStateFlow<Long?>(null)
    val speakingId: StateFlow<Long?> = _speakingId
    private var pollJob: Job? = null
    private var joinedId: Long? = null

    fun setMic(on: Boolean) { _micOn.value = on }
    fun toggleHand(): Boolean { _handRaised.value = !_handRaised.value; return _handRaised.value }
    fun setSpeaking(id: Long?) { _speakingId.value = id }

    fun join(id: Long) {
        if (joinedId == id && _room.value is UiState.Success) return
        joinedId = id
        // Cache dulu: room tampil seketika, skeleton hanya bila belum pernah dibuka.
        cache.detail(id)?.let { _room.value = UiState.Success(it) }
        cache.chat(id).takeIf { it.isNotEmpty() }?.let { _chat.value = it }
        if (_room.value !is UiState.Success) _room.value = UiState.Loading
        viewModelScope.launch {
            var last: Throwable? = null
            repeat(2) { attempt ->
                runCatching { repo.join(id) }
                    .onSuccess { detail ->
                        _room.value = UiState.Success(detail)
                        cache.saveDetail(detail)
                        refreshChat(id)
                        startPolling(id)
                        loadIce()
                        return@launch
                    }
                    .onFailure { last = it; if (attempt == 0) delay(1500) }
            }
            last?.let { Sentry.captureException(it) }
            if (_room.value !is UiState.Success) {
                _room.value = UiState.Error(last?.userMessage() ?: "Tidak bisa terhubung ke server. Coba lagi.")
            } else {
                _errors.tryEmit(last?.userMessage() ?: "Tidak bisa terhubung ke server. Coba lagi.")
            }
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
                runCatching { repo.room(id) }.onSuccess {
                    _room.value = UiState.Success(it); cache.saveDetail(it)
                }
            }
        }
    }

    private suspend fun refreshChat(id: Long) {
        runCatching { repo.messages(id) }.onSuccess { fresh ->
            if (fresh != _chat.value) { _chat.value = fresh; cache.saveChat(id, fresh) }
        }
    }

    fun send(id: Long, body: String, onFailed: () -> Unit) {
        viewModelScope.launch {
            runCatching { repo.sendMessage(id, body) }
                .onSuccess { _chat.value = it; cache.saveChat(id, it) }
                .onFailure {
                    Sentry.captureException(it)
                    _errors.tryEmit(it.userMessage())
                    onFailed()
                }
        }
    }

    fun leave(id: Long) {
        pollJob?.cancel(); joinedId = null
        _micOn.value = false; _handRaised.value = false; _speakingId.value = null
        viewModelScope.launch { repo.leave(id) }
    }
}
