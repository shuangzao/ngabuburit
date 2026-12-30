package com.nezha.ngabuburit.data.remote
import com.nezha.ngabuburit.data.model.*
import retrofit2.http.*
interface Api {
    @POST("api/auth/login") suspend fun login(@Body body: LoginBody): AuthResponse
    @POST("api/auth/register") suspend fun register(@Body body: RegisterBody): AuthResponse
    @POST("api/auth/google") suspend fun google(@Body body: GoogleBody): AuthResponse
    @GET("api/me") suspend fun me(): MeResponse
    @GET("api/rooms") suspend fun rooms(): RoomsResponse
    @POST("api/rooms") suspend fun createRoom(@Body body: CreateRoomBody): RoomDetailResponse
    @GET("api/rooms/{id}") suspend fun room(@Path("id") id: Long): RoomDetailResponse
    @POST("api/rooms/{id}/join") suspend fun join(@Path("id") id: Long): RoomDetailResponse
    @POST("api/rooms/{id}/leave") suspend fun leave(@Path("id") id: Long): Map<String, Boolean>
    @GET("api/rooms/{id}/messages") suspend fun messages(@Path("id") id: Long): MessagesResponse
    @POST("api/rooms/{id}/messages") suspend fun sendMessage(@Path("id") id: Long, @Body body: MessageBody): MessagesResponse
    @GET("api/gifts") suspend fun gifts(): GiftsResponse
    @GET("api/ice") suspend fun ice(): IceResponse
    @POST("api/rooms/{id}/gifts") suspend fun sendGift(@Path("id") id: Long, @Body body: GiftBody): GiftSendResponse
}
