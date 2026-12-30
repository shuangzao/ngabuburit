package com.nezha.ngabuburit.ui.explore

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

/** Explore: cari + filter kategori atas room asli backend, urut pendengar terbanyak. */
@HiltViewModel class ExploreViewModel @Inject constructor(private val repo: Repository) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<Room>>>(UiState.Loading)
    val state: StateFlow<UiState<List<Room>>> = _state
    private var all: List<Room> = emptyList()
    private var query = ""
    private var category: String? = null

    init { load() }

    fun setQuery(value: String) { query = value.trim(); publish() }
    fun setCategory(value: String?) { category = value; publish() }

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
        val filtered = all.filter { room ->
            val categoryOk = category == null ||
                room.category.equals(category, ignoreCase = true)
            val queryOk = query.isBlank() ||
                room.title.contains(query, ignoreCase = true) ||
                room.description.contains(query, ignoreCase = true) ||
                room.category.contains(query, ignoreCase = true) ||
                room.host.name.contains(query, ignoreCase = true) ||
                room.host.username.contains(query, ignoreCase = true)
            categoryOk && queryOk
        }.sortedByDescending { it.listeners }
        _state.value = UiState.Success(filtered)
    }
}
