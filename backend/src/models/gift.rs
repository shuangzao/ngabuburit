use laravel::model::{HasMany, model};
use laravel::time::Timestamp;
use crate::models::GiftEvent;
#[model]
pub struct Gift {
    pub id: i64,
    pub name: String,
    pub icon: String,
    pub price: i64,
    pub created_at: Timestamp,
    pub updated_at: Timestamp,
    #[has_many]
    pub events: HasMany<GiftEvent>,
}
