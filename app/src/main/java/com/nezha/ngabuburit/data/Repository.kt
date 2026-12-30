package com.nezha.ngabuburit.data
import com.nezha.ngabuburit.data.model.*
import com.nezha.ngabuburit.data.remote.Api
import javax.inject.Inject
import javax.inject.Singleton
@Singleton class Repository @Inject constructor(
    private val api: Api, private val session: SessionStore
) {
    suspend fun login(username: String, password: String): User {
        val res = api.login(LoginBody(username, password)); session.save(res.token); return res.user
    }
    suspend fun register(name: String, username: String, password: String): User {
        val res = api.register(RegisterBody(name, username, password)); session.save(res.token); return res.user
    }
    suspend fun googleLogin(idToken: String): User {
        val res = api.google(GoogleBody(idToken)); session.save(res.token); return res.user
    }
    suspend fun me(): User = api.me().user
    suspend fun rooms(): List<Room> = api.rooms().rooms
    suspend fun createRoom(title: String, category: String, desc: String): Room =
        api.createRoom(CreateRoomBody(title, category, desc)).room
    suspend fun join(id: Long): RoomDetailResponse = api.join(id)
    suspend fun room(id: Long): RoomDetailResponse = api.room(id)
    suspend fun leave(id: Long) { runCatching { api.leave(id) } }
    suspend fun messages(id: Long): List<ChatMessage> = api.messages(id).messages
    suspend fun sendMessage(id: Long, body: String): List<ChatMessage> =
        api.sendMessage(id, MessageBody(body)).messages
    suspend fun gifts(): List<Gift> = api.gifts().gifts
    suspend fun sendGift(roomId: Long, giftId: Long): User =
        api.sendGift(roomId, GiftBody(giftId)).user
    suspend fun ice(): IceResponse = api.ice()
    suspend fun updateRoom(id: Long, body: UpdateRoomBody) = api.updateRoom(id, body)
    suspend fun hand(id: Long, raised: Boolean, seat: Long? = null) = api.hand(id, HandBody(raised, seat))
    suspend fun mic(id: Long, muted: Boolean) = api.mic(id, MicBody(muted))
    suspend fun ranking(id: Long) = api.ranking(id).ranking
    suspend fun memberSeat(id: Long, userId: Long, seat: Long?) =
        api.memberSeat(id, MemberActionBody(userId, seat = seat))
    suspend fun memberMute(id: Long, userId: Long, muted: Boolean) =
        api.memberMute(id, MemberActionBody(userId, muted = muted))
    suspend fun memberChatMute(id: Long, userId: Long, muted: Boolean) =
        api.memberChatMute(id, MemberActionBody(userId, muted = muted))
    suspend fun memberKick(id: Long, userId: Long, ban: Boolean) =
        api.memberKick(id, MemberActionBody(userId, ban = ban))
    suspend fun history() = api.history().history
    suspend fun joinByCode(code: String) = api.joinByCode(JoinBody(code))
    suspend fun logout() = session.clear()
}
