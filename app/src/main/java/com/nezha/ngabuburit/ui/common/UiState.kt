package com.nezha.ngabuburit.ui.common
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
fun Throwable.userMessage(): String {
    // Pesan jujur dari backend (slow mode, room terkunci, moderasi, dsb).
    if (this is retrofit2.HttpException) {
        val body = runCatching { response()?.errorBody()?.string() }.getOrNull()
        val serverMessage = body?.let {
            runCatching { org.json.JSONObject(it).optString("message") }.getOrNull()
        }
        if (!serverMessage.isNullOrBlank()) return serverMessage
    }
    return when {
        message?.contains("401") == true -> "Username atau kata sandi salah."
        message?.contains("409") == true -> "Username sudah dipakai."
        message?.contains("402") == true -> "Koin tidak cukup."
        message?.contains("500") == true -> "Server bermasalah. Coba lagi sebentar."
        else -> "Tidak bisa terhubung ke server. Coba lagi."
    }
}
