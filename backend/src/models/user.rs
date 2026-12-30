use laravel::model::{HasMany, model};
use laravel::time::Timestamp;
use crate::models::{Message, Room, Token};
#[model]
pub struct User {
    pub id: i64,
    pub name: String,
    pub username: String,
    pub password_hash: String,
    pub google_sub: Option<String>,
    pub email: Option<String>,
    #[default]
    pub coins: i64,
    #[default]
    pub level: i64,
    pub created_at: Timestamp,
    pub updated_at: Timestamp,
    #[has_many(foreign_key = "host_id")]
    pub rooms: HasMany<Room>,
    #[has_many]
    pub messages: HasMany<Message>,
    #[has_many]
    pub tokens: HasMany<Token>,
}
