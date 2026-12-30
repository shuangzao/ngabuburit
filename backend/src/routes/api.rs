use laravel::prelude::*;
use crate::http::handlers;

pub fn routes(route: &mut Router) {
    route.get("/api/health", handlers::health);
    route.post("/api/auth/register", handlers::register);
    route.post("/api/auth/login", handlers::login);
    route.post("/api/auth/google", handlers::google_login);
    route.get("/api/me", handlers::me);
    route.get("/api/rooms", handlers::rooms);
    route.post("/api/rooms", handlers::create_room);
    route.get("/api/rooms/{id}", handlers::room_detail);
    route.post("/api/rooms/{id}/join", handlers::join_room);
    route.post("/api/rooms/{id}/leave", handlers::leave_room);
    route.get("/api/rooms/{id}/messages", handlers::messages);
    route.post("/api/rooms/{id}/messages", handlers::send_message);
    route.get("/api/gifts", handlers::gifts);
    route.post("/api/rooms/{id}/gifts", handlers::send_gift);
    route.get("/api/ice", handlers::ice);
    route.get("/api/me/history", handlers::my_history);
    route.post("/api/rooms/join-code", handlers::join_by_code);
    route.post("/api/rooms/{id}/update", handlers::update_room);
    route.post("/api/rooms/{id}/hand", handlers::raise_hand);
    route.post("/api/rooms/{id}/mic", handlers::set_mic);
    route.get("/api/rooms/{id}/ranking", handlers::ranking);
    route.post("/api/rooms/{id}/members/seat", handlers::member_seat);
    route.post("/api/rooms/{id}/members/mute", handlers::member_mute);
    route.post("/api/rooms/{id}/members/chat-mute", handlers::member_chat_mute);
    route.post("/api/rooms/{id}/members/kick", handlers::member_kick);
}
