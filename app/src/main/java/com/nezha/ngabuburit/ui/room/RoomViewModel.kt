package com.nezha.ngabuburit.ui.room
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.data.model.ChatMessage
import com.nezha.ngabuburit.data.model.RoomDetailResponse
import com.nezha.ngabuburit.ui.common.UiState
import com.nezha.ngabuburit.ui.common.userMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
@HiltViewModel class RoomViewModel @Inject constructor(private val repo: Repository) : ViewModel() {
    private val _room = MutableStateFlow<UiState<RoomDetailResponse>>(UiState.Loading)
    val room: StateFlow<UiState<RoomDetailResponse>> = _room
    private val _chat = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chat: StateFlow<List<ChatMessage>> = _chat
    fun join(id: Long) { viewModelScope.launch {
        _room.value = runCatching { UiState.Success(repo.join(id)) }
            .getOrElse { UiState.Error(it.userMessage()) }
        runCatching { _chat.value = repo.messages(id) }
    } }
    fun send(id: Long, body: String) { viewModelScope.launch {
        runCatching { _chat.value = repo.sendMessage(id, body) }
    } }
    fun leave(id: Long) { viewModelScope.launch { repo.leave(id) } }
}
