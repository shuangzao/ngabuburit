package com.nezha.ngabuburit.ui.auth
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.data.model.User
import com.nezha.ngabuburit.ui.common.UiState
import com.nezha.ngabuburit.ui.common.userMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
@HiltViewModel class AuthViewModel @Inject constructor(private val repo: Repository) : ViewModel() {
    private val _state = MutableStateFlow<UiState<User>?>(null)
    val state: StateFlow<UiState<User>?> = _state
    fun login(username: String, password: String) = run { repo.login(username, password) }
    fun google(idToken: String) = run { repo.googleLogin(idToken) }
    fun register(name: String, username: String, password: String) =
        run { repo.register(name, username, password) }
    private fun run(block: suspend () -> User) { viewModelScope.launch {
        _state.value = UiState.Loading
        _state.value = runCatching { UiState.Success(block()) }
            .getOrElse { UiState.Error(it.userMessage()) }
    } }
}
