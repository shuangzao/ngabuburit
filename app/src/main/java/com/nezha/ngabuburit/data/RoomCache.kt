package com.nezha.ngabuburit.data
import android.content.Context
import com.google.gson.Gson
import com.nezha.ngabuburit.data.model.ChatMessage
import com.nezha.ngabuburit.data.model.RoomDetailResponse
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
/** Cache room terakhir: tampil seketika saat masuk lagi, lalu disegarkan dari server. */
@Singleton class RoomCache @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("room_cache", Context.MODE_PRIVATE)
    private val gson = Gson()
    fun saveDetail(detail: RoomDetailResponse) {
        prefs.edit().putString("room_${detail.room.id}", gson.toJson(detail)).apply()
    }
    fun detail(id: Long): RoomDetailResponse? = runCatching {
        prefs.getString("room_$id", null)?.let { gson.fromJson(it, RoomDetailResponse::class.java) }
    }.getOrNull()
    fun saveChat(id: Long, chat: List<ChatMessage>) {
        prefs.edit().putString("chat_$id", gson.toJson(chat.takeLast(50))).apply()
    }
    fun chat(id: Long): List<ChatMessage> = runCatching {
        val json = prefs.getString("chat_$id", null) ?: return emptyList()
        gson.fromJson(json, Array<ChatMessage>::class.java).toList()
    }.getOrDefault(emptyList())
}
