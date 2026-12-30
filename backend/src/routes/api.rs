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
}
