use laravel::model::{BelongsTo, model};
use laravel::time::Timestamp;
use crate::models::{Gift, Room, User};
#[model(table = "gift_events")]
pub struct GiftEvent {
    pub id: i64,
    pub room_id: i64,
    pub from_user_id: i64,
    pub gift_id: i64,
    pub created_at: Timestamp,
    pub updated_at: Timestamp,
    #[belongs_to]
    pub room: BelongsTo<Room>,
    #[belongs_to(foreign_key = "from_user_id")]
    pub from_user: BelongsTo<User>,
    #[belongs_to]
    pub gift: BelongsTo<Gift>,
}
