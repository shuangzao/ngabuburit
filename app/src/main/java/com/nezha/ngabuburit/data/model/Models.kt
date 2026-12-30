package com.nezha.ngabuburit.data.model
data class User(val id: Long, val name: String, val username: String, val coins: Long, val level: Long)
data class AuthResponse(val token: String, val user: User)
data class MeResponse(val user: User)
data class Host(val id: Long, val name: String, val username: String)
data class Room(val id: Long, val title: String, val category: String, val description: String,
    val is_live: Boolean, val created_at: String, val host: Host, val listeners: Long,
    val locked: Boolean = false, val slow_mode_seconds: Long = 0,
    val recording: Boolean = false, val invite_code: String? = null)
data class RoomsResponse(val rooms: List<Room>)
data class Member(val id: Long, val name: String, val username: String, val role: String,
    val seat: Long?, val muted: Boolean, val hand_raised: Boolean = false,
    val requested_seat: Long? = null, val chat_muted: Boolean = false, val score: Long = 0)
data class RoomDetailResponse(val room: Room, val members: List<Member>)
data class ChatMessage(val id: Long, val body: String, val created_at: String, val user: Host)
data class MessagesResponse(val messages: List<ChatMessage>)
data class Gift(val id: Long, val name: String, val icon: String, val price: Long)
data class GiftsResponse(val gifts: List<Gift>)
data class GiftSendResponse(val ok: Boolean, val user: User)
data class LoginBody(val username: String, val password: String)
data class GoogleBody(val id_token: String)
data class RegisterBody(val name: String, val username: String, val password: String)
data class CreateRoomBody(val title: String, val category: String, val description: String)
data class MessageBody(val body: String)
data class GiftBody(val gift_id: Long, val to_user_id: Long? = null)
data class UpdateRoomBody(val title: String? = null, val category: String? = null,
    val description: String? = null, val locked: Boolean? = null,
    val slow_mode_seconds: Long? = null, val recording: Boolean? = null,
    val close: Boolean? = null, val reopen: Boolean? = null)
data class HandBody(val raised: Boolean, val seat: Long? = null)
data class MicBody(val muted: Boolean)
data class MemberActionBody(val user_id: Long, val seat: Long? = null,
    val muted: Boolean? = null, val ban: Boolean? = null)
data class JoinBody(val invite_code: String? = null)
data class RankEntry(val id: Long, val name: String, val username: String, val role: String,
    val seat: Long?, val gift_received: Long, val gift_sent: Long, val chats: Long, val score: Long)
data class RankingResponse(val ranking: List<RankEntry>)
data class HistoryEntry(val room: Room, val joined_at: String, val left_at: String?)
data class HistoryResponse(val history: List<HistoryEntry>)
data class IceServer(val urls: Any?, val username: String?, val credential: String?)
data class IceResponse(val ice_servers: List<IceServer>, val turn_configured: Boolean)
