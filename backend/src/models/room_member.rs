use laravel::model::{BelongsTo, model};
use laravel::time::Timestamp;
use crate::models::{Room, User};
#[model(table = "room_members")]
pub struct RoomMember {
    pub id: i64,
    pub room_id: i64,
    pub user_id: i64,
    #[default]
    pub role: String,
    pub seat: Option<i64>,
    #[default]
    pub muted: bool,
    #[default]
    pub hand_raised: bool,
    pub requested_seat: Option<i64>,
    #[default]
    pub chat_muted: bool,
    #[default]
    pub banned: bool,
    pub created_at: Timestamp,
    pub updated_at: Timestamp,
    #[belongs_to]
    pub room: BelongsTo<Room>,
    #[belongs_to]
    pub user: BelongsTo<User>,
}
