package com.nezha.ngabuburit.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.data.model.Room
import com.nezha.ngabuburit.ui.common.UiState
import com.nezha.ngabuburit.ui.common.userMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel class HomeViewModel @Inject constructor(private val repo: Repository) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<Room>>>(UiState.Loading)
    val state: StateFlow<UiState<List<Room>>> = _state
    private var all: List<Room> = emptyList()
    private var liveOnly = false

    init { load() }

    fun setLiveOnly(value: Boolean) {
        liveOnly = value
        publish()
    }

    fun load() {
        viewModelScope.launch {
            if (all.isEmpty()) _state.value = UiState.Loading
            runCatching { repo.rooms() }
                .onSuccess { all = it; publish() }
                .onFailure {
                    if (all.isEmpty()) _state.value = UiState.Error(it.userMessage())
                    else publish()
                }
        }
    }

    private fun publish() {
        _state.value = UiState.Success(if (liveOnly) all.filter { it.is_live } else all)
    }
}
