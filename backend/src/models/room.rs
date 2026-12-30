use laravel::model::{BelongsTo, HasMany, model};
use laravel::time::Timestamp;
use crate::models::{Message, RoomMember, User};
#[model]
pub struct Room {
    pub id: i64,
    pub host_id: i64,
    pub title: String,
    #[default]
    pub category: String,
    #[default]
    pub description: String,
    #[default]
    pub is_live: bool,
    #[default]
    pub locked: bool,
    #[default]
    pub slow_mode_seconds: i64,
    #[default]
    pub recording: bool,
    pub invite_code: Option<String>,
    pub created_at: Timestamp,
    pub updated_at: Timestamp,
    #[belongs_to(foreign_key = "host_id")]
    pub host: BelongsTo<User>,
    #[has_many]
    pub members: HasMany<RoomMember>,
    #[has_many]
    pub messages: HasMany<Message>,
}
